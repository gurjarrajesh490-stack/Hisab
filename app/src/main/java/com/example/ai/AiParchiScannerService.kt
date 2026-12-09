package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.CollectionTypes
import com.example.util.AppLanguage
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.LivePhotoStampHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

private const val TAG = "AiParchiScanner"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ScannedExpenseDraft(
    val id: String,
    val codeNumber: Int,
    val canonicalExpenseName: String,
    val amount: Double,
    val dateIso: String,
    val note: String,
    val rawLine: String,
    val selected: Boolean = true
)

data class ScannedBhadaDraft(
    val id: String,
    val partyName: String,
    val materialType: String = "",
    val loadingLocation: String = "",
    val unloadingLocation: String = "",
    val routeNote: String,
    val weightTons: Double,
    val ratePerTon: Double,
    val amount: Double,
    val collectionType: String,
    val dateIso: String,
    val rawLine: String,
    val selected: Boolean = true
)

data class ScannedPaymentDraft(
    val id: String,
    val partyName: String,
    val amount: Double,
    val mode: String, // Cash / Bank / UPI
    val dateIso: String,
    val note: String,
    val rawLine: String,
    val selected: Boolean = true
)

data class AiPageScanResult(
    val entries: List<ScannedExpenseDraft>,
    val bhadaEntries: List<ScannedBhadaDraft> = emptyList(),
    val paymentsReceived: List<ScannedPaymentDraft> = emptyList(),
    val detectedPartyName: String = "",
    val detectedRouteLocation: String = "",
    val detectedRatePerTon: Double = 0.0,
    val detectedTruckNumber: String = "",
    val summaryNote: String = ""
) {
    val totalBilledAmount: Double get() = bhadaEntries.sumOf { it.amount }
    val totalReceivedAmount: Double get() = paymentsReceived.sumOf { it.amount }
    val totalExpenseAmount: Double get() = entries.sumOf { it.amount }
    val hasAnyRecords: Boolean get() = entries.isNotEmpty() || bhadaEntries.isNotEmpty() || paymentsReceived.isNotEmpty()
}

/**
 * Multimodal Gemini AI scanner powered by Firebase AI Logic (`Firebase.ai`).
 * Reads:
 *  1) Old Party Hisab / Handwritten Diary / Register pages — auto-detects Party Name,
 *     Trips/Bhada (including tons x rate/ton), Payments Received ("कितना आया / जमा"),
 *     and Expenses, ready to auto-create the Party and save the complete ledger.
 *  2) Quick Driver Code-Shorthand notes (e.g. "1 - 500rs" -> Diesel, "4 120" -> Toll).
 */
class AiParchiScannerService {

    private val scanSchema = Schema.obj(
        properties = mapOf(
            "detectedPartyName" to Schema.string(
                description = "Main Party / Client / Crusher / Supplier name found at the top or in the hisab page (e.g. 'AR Tender', 'Shree Balaji Crusher'), or empty string if none"
            ),
            "detectedRouteLocation" to Schema.string(
                description = "Primary route, village, plant, or city written on the page (e.g. 'Neemrana', 'Kotputli-Jaipur'), or empty string"
            ),
            "detectedRatePerTon" to Schema.double(
                description = "Rate per ton in INR if mentioned on the page (e.g. 320), or 0"
            ),
            "detectedTruckNumber" to Schema.string(
                description = "Indian truck registration number if written on the page (e.g. RJ32GE9192), or empty string"
            ),
            "summaryNote" to Schema.string(
                description = "Short 1-line Hindi/Hinglish summary of the entire hisab page (e.g. 'AR Tender ka purana hisab: 4 trip, Rs 45,000 aaya')"
            ),
            "bhadaEntries" to Schema.array(
                description = "List of all Trips / Freight / Maal / Billing / Bhada lines (e.g. 25 ton x 300 = 7500, or trip bhada 12000)",
                items = Schema.obj(
                    properties = mapOf(
                        "partyName" to Schema.string(
                            description = "Party name for this trip (use detectedPartyName if not repeated on the line)"
                        ),
                        "materialType" to Schema.string(
                            description = "Material / Saman loaded for the party, e.g. 'Dust', 'Nili Dust', 'Safed Dust', '20mm', '10mm', '40mm / Gitti', 'Bajri / Reta', or any other material name written"
                        ),
                        "loadingLocation" to Schema.string(
                            description = "Loading place / crusher / plant ('लोडिंग स्थान') if written in the table or note, else empty string"
                        ),
                        "unloadingLocation" to Schema.string(
                            description = "Unloading place / delivery site / city ('अनलोडिंग स्थान') if written in the table or note, else empty string"
                        ),
                        "routeNote" to Schema.string(
                            description = "Route, challan no, or trip detail"
                        ),
                        "weightTons" to Schema.double(
                            description = "Weight in metric tons if written (e.g. 28.5), else 0"
                        ),
                        "ratePerTon" to Schema.double(
                            description = "Rate per ton in INR if written (e.g. 350), else 0"
                        ),
                        "amount" to Schema.double(
                            description = "Total trip freight / bhada amount in INR (> 0). If weightTons and ratePerTon are written without total, compute weightTons * ratePerTon."
                        ),
                        "collectionType" to Schema.string(
                            description = "Use 'NAGAD_CASH' if cash/nagad collected on spot, otherwise 'BANK_CREDIT' for party billing / khata / udhari"
                        ),
                        "dateIso" to Schema.string(
                            description = "Trip date in YYYY-MM-DD if clearly written, else empty string"
                        ),
                        "rawLine" to Schema.string(
                            description = "Original handwritten/printed line text"
                        )
                    ),
                    optionalProperties = listOf(
                        "partyName", "materialType", "loadingLocation", "unloadingLocation",
                        "routeNote", "weightTons", "ratePerTon", "collectionType", "dateIso", "rawLine"
                    )
                )
            ),
            "paymentsReceived" to Schema.array(
                description = "List of all money RECEIVED / JAMA / AAYA / PAID / MILA entries from the party ('कितना आया', 'जमा', 'कैश मिला', 'बैंक आया', 'PhonePe/UPI aaya', 'advance mila')",
                items = Schema.obj(
                    properties = mapOf(
                        "partyName" to Schema.string(
                            description = "Party name who paid (use detectedPartyName if not repeated)"
                        ),
                        "amount" to Schema.double(
                            description = "Received payment amount in INR, strictly > 0"
                        ),
                        "mode" to Schema.string(
                            description = "Payment mode: 'Cash', 'Bank', or 'UPI'"
                        ),
                        "dateIso" to Schema.string(
                            description = "Payment date in YYYY-MM-DD if written, else empty string"
                        ),
                        "note" to Schema.string(
                            description = "Short note (e.g. 'जमा / कैश आया', 'PhonePe mila', 'Bank RTGS')"
                        ),
                        "rawLine" to Schema.string(
                            description = "Original handwritten/printed line text"
                        )
                    ),
                    optionalProperties = listOf("partyName", "mode", "dateIso", "note", "rawLine")
                )
            ),
            "entries" to Schema.array(
                description = "List of all individual truck EXPENSE / KHARCHA lines (Diesel, Toll, Tyre, Bhatta, Repair, etc.)",
                items = Schema.obj(
                    properties = mapOf(
                        "codeNumber" to Schema.integer(
                            description = "1-based expense code number from the provided code table (e.g. 1 for Diesel, 4 for Toll). Use 0 only if unknown."
                        ),
                        "expenseName" to Schema.string(
                            description = "Exact canonical English expense name from the provided code table"
                        ),
                        "amount" to Schema.double(
                            description = "Numeric expense amount in Indian Rupees (INR), strictly > 0"
                        ),
                        "dateIso" to Schema.string(
                            description = "Expense date in YYYY-MM-DD if written, otherwise empty string"
                        ),
                        "note" to Schema.string(
                            description = "Short helpful note or detail from that line"
                        ),
                        "rawLine" to Schema.string(
                            description = "Original handwritten or typed text seen on that line"
                        )
                    ),
                    optionalProperties = listOf("dateIso", "note", "rawLine")
                )
            )
        ),
        optionalProperties = listOf(
            "detectedPartyName",
            "detectedRouteLocation",
            "detectedRatePerTon",
            "detectedTruckNumber",
            "summaryNote",
            "bhadaEntries",
            "paymentsReceived"
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildPromptText(
        expenseItems: List<String>,
        extraNoteOrText: String
    ): String {
        val codeTable = buildString {
            expenseItems.forEachIndexed { idx, canonical ->
                val code = idx + 1
                val hiLabel = ExpenseCodeHelper.localizedName(canonical, AppLanguage.HI)
                append("Code $code = \"$canonical\" (Hindi: $hiLabel)\n")
            }
        }

        val today = DateUtils.todayIso()
        return buildString {
            appendLine("You are an expert Indian truck transport Munim & handwritten ledger OCR accountant.")
            appendLine("Carefully read the handwritten old register / diary / parchi / bill photo (and/or typed text below) and extract the COMPLETE account:")
            appendLine("  A. PARTY DETAILS: Party / Client / Crusher / Supplier name -> detectedPartyName, Route/City -> detectedRouteLocation, Rate/Ton -> detectedRatePerTon, Truck No -> detectedTruckNumber.")
            appendLine("  B. TRIPS / BHADA / MAAL (bhadaEntries): Every trip, freight, material/saman (e.g. Dust, Nili Dust, Safed Dust, 20mm, 10mm, 40mm / Gitti, Bajri / Reta -> materialType), maal weight (tons/MT/quintal -> convert to tons), rate per ton, and total freight amount. Use BANK_CREDIT for party khata/billing or NAGAD_CASH if marked nagad/cash.")
            appendLine("  C. KITNA AAYA / PAYMENTS RECEIVED (paymentsReceived): Every payment received, Jama (जमा), Aaya (आया), Mila (मिला), Advance received, Cash/Bank/PhonePe/UPI/RTGS received from party. Never put money RECEIVED into expenses!")
            appendLine("  D. TRUCK EXPENSES / KHARCHA (entries): Every truck expense mapped to the exact 1-based code table below.")
            appendLine()
            appendLine("OFFICIAL NUMBERED EXPENSE CODE TABLE (1-based):")
            append(codeTable)
            appendLine()
            appendLine("CRITICAL RULES:")
            appendLine("1. CODE SHORTHAND FOR EXPENSES: Drivers often write ONLY a code number followed by amount, e.g.:")
            appendLine("   - '1 - 500rs' or '1 500' or '१ - ५००' => codeNumber=1, expenseName=\"Diesel\", amount=500")
            appendLine("   - '4 120rs' => codeNumber=4, expenseName=\"Toll\", amount=120")
            appendLine("2. OLD PARTY HISAB / REGISTER PAGES:")
            appendLine("   - Distinguish carefully between: (i) Trips/Maal/Bill/Bhada -> bhadaEntries, (ii) Jama/Aaya/Mila/Received/Paid by party -> paymentsReceived, (iii) Truck Kharcha (Diesel, Toll, Bhatta, Tyre, Repair, Kanta, Loading, etc.) -> entries.")
            appendLine("   - If a line has weight in tons & rate (e.g. '24.5 ton @ 320' or '25t x 400'), put weightTons=24.5, ratePerTon=320, amount=7840 (or the written total).")
            appendLine("   - TABULAR PARTY LEDGER STATEMENTS / PDFs (e.g. 'खाता विवरण — राकेश'):")
            appendLine("     * ALWAYS extract the exact Party Name from title/footer like 'खाता विवरण — राकेश' or 'राकेश — खाता विवरण' into detectedPartyName (e.g. 'राकेश'). NEVER use 'Old Hisab Party' if a party name is visible.")
            appendLine("     * A SINGLE table row often has BOTH a Trip on the left (e.g. '4-11-2026 | सफेद डस्ट | 44.710 × 700 | 31,297') AND multiple stacked Payments on the right (e.g. 'Cash (नकद) ₹ 16,500' AND 'PhonePe ₹ 7'; or 'PhonePe ₹ 5,000', 'Cash (नकद) ₹ 21,700', 'Cash (नकद) ₹ 37,000'). Extract EVERY single payment line as a separate item in paymentsReceived (even small amounts like ₹ 7!).")
            appendLine("     * CRITICAL: If a row's material column says 'जमा प्राप्त' (or weight × rate & total amount are '—' / empty), it is a PAYMENT-ONLY row — do NOT add any entry to bhadaEntries for it; put ONLY its payments in paymentsReceived!")
            appendLine("     * Keep trips in exact chronological order from top to bottom. Continuation rows below a date with no repeated date belong to the same date above (e.g. a second trip on '30-11-2026' or extra Cash/PhonePe lines).")
            appendLine("     * Map 'सफेद डस्ट' -> 'Safed Dust', 'निला डस्ट'/'नीली डस्ट' -> 'Nili Dust', 'डस्ट' -> 'Dust', '20 mm' -> '20mm', '10 mm' -> '10mm', '40 mm'/'गिट्टी' -> '40mm / Gitti', 'बजरी'/'रेता' -> 'Bajri / Reta'.")
            appendLine("   - If only a total Jama / Total Received line exists without individual payment lines (e.g. 'कुल जमा 50000' or 'आया 40000'), include THAT as 1 entry in paymentsReceived so we never miss 'कितना आया'!")
            appendLine("   - NEVER extract numbers from the bottom summary box ('कुल माल राशि', 'कुल जमा (PhonePe/UPI: ... + Cash: ...)', 'एडवांस जमा', 'शेष बकाया', 'बकाया राशि', 'कुल योग') as trips or payments.")
            appendLine("3. DATES: Convert any date like 07/12/26 or 4-11-2026 to YYYY-MM-DD. If no date is written on a line, carry forward the date of the row above, else leave dateIso empty (today is $today).")
            appendLine("4. HINDI / HINGLISH / ENGLISH: Support Devanagari numerals (०-९) and Hindi transport words (भाड़ा, टन, रेट, जमा, आया, मिला, नकद, बाकी, डीजल, टोल, कांटा, खर्चा, भत्ता, डस्ट, सफेद डस्ट, निला डस्ट, लोडिंग स्थान, अनलोडिंग स्थान).")
            if (extraNoteOrText.isNotBlank()) {
                appendLine()
                appendLine("USER TYPED / EXTRA HISAB TEXT:")
                appendLine(extraNoteOrText.trim())
            }
        }
    }

    suspend fun scanPageAndExtract(
        context: Context,
        imageUri: Uri?,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val bitmaps = if (imageUri != null) {
            loadBitmapsFromUri(context, imageUri, maxDimension = 2400, maxPages = 5).also { list ->
                if (list.isEmpty()) {
                    throw IllegalArgumentException("Photo ya PDF read nahi ho payi. Dubara clear photo ya PDF file select karein.")
                }
            }
        } else {
            emptyList()
        }

        if (bitmaps.isEmpty() && typedText.isBlank()) {
            throw IllegalArgumentException("Pehle purane hisab ki photo ya PDF chunein ya text likhein.")
        }

        try {
            // Verify App Check token health up front. On AI Studio Preview & Google Play builds,
            // Firebase AI Logic (Gemini) runs as the primary multimodal reader.
            // On sideloaded APKs where Google App Check rejects attestation (HTTP 403), seamlessly
            // switch to real on-device Google ML Kit Devanagari+Latin OCR so photo & PDF scanning still works!
            val preflight = com.example.util.ensureAppCheckReadyForAi(context, forceRefresh = false)
            if (!preflight.ok) {
                Log.w(
                    TAG,
                    "App Check unavailable (${preflight.buildType}/${preflight.providerMode}); running on-device ML Kit OCR on ${bitmaps.size} page(s)."
                )
                return OnDeviceLedgerOcrParser.scanAndParsePages(
                    bitmaps = bitmaps,
                    typedText = typedText,
                    expenseItems = expenseItems
                )
            }

            val promptText = buildPromptText(expenseItems, typedText)
            val inputContent = content {
                bitmaps.forEach { bmp ->
                    image(bmp)
                }
                text(promptText)
            }

            val jsonString = try {
                runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(inputContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }
            } catch (e: Exception) {
                val lower = e.message.orEmpty().lowercase()
                if ("app check" in lower || "attestation" in lower || "403" in lower) {
                    Log.w(TAG, "Gemini rejected App Check token; forcing fresh token retry once.", e)
                    val refreshed = com.example.util.ensureAppCheckReadyForAi(context, forceRefresh = true)
                    if (!refreshed.ok) {
                        Log.w(TAG, "Refreshed App Check still rejected; running on-device ML Kit OCR.")
                        return OnDeviceLedgerOcrParser.scanAndParsePages(
                            bitmaps = bitmaps,
                            typedText = typedText,
                            expenseItems = expenseItems
                        )
                    }
                    try {
                        runWithFallback { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(inputContent).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    buffer.append(delta)
                                }
                            }
                            buffer.toString()
                        }
                    } catch (retryEx: Exception) {
                        Log.w(TAG, "Gemini retry failed after App Check refresh; running on-device ML Kit OCR.", retryEx)
                        return OnDeviceLedgerOcrParser.scanAndParsePages(
                            bitmaps = bitmaps,
                            typedText = typedText,
                            expenseItems = expenseItems
                        )
                    }
                } else {
                    throw e
                }
            }

            if (jsonString.isBlank()) {
                return OnDeviceLedgerOcrParser.scanAndParsePages(
                    bitmaps = bitmaps,
                    typedText = typedText,
                    expenseItems = expenseItems
                )
            }

            return parseStructuredResponse(jsonString, expenseItems)
        } finally {
            bitmaps.forEach { bmp ->
                if (!bmp.isRecycled) runCatching { bmp.recycle() }
            }
        }
    }

    private fun parseStructuredResponse(
        jsonString: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val root = JSONObject(jsonString)
        val detectedParty = root.optString("detectedPartyName", "").trim().take(60)
        val detectedRoute = root.optString("detectedRouteLocation", "").trim().take(100)
        val detectedRate = root.optDouble("detectedRatePerTon", 0.0).let {
            if (it.isNaN() || it.isInfinite() || it < 0.0) 0.0 else it
        }
        val detectedTruck = root.optString("detectedTruckNumber", "").trim().uppercase()
        val summaryNote = root.optString("summaryNote", "").trim()
        val today = DateUtils.todayIso()
        val nowMs = System.currentTimeMillis()

        // 1. Parse Expenses
        val expArr = root.optJSONArray("entries")
        val expenseList = mutableListOf<ScannedExpenseDraft>()
        if (expArr != null) {
            for (i in 0 until expArr.length()) {
                val obj = expArr.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) continue

                val rawCode = obj.optInt("codeNumber", 0)
                val rawName = obj.optString("expenseName", "").trim()

                val resolvedPair: Pair<Int, String> = when {
                    rawCode in 1..expenseItems.size -> rawCode to expenseItems[rawCode - 1]
                    rawName.isNotBlank() -> {
                        val exactIdx = expenseItems.indexOfFirst { it.equals(rawName, ignoreCase = true) }
                        if (exactIdx >= 0) {
                            (exactIdx + 1) to expenseItems[exactIdx]
                        } else {
                            val partialIdx = expenseItems.indexOfFirst {
                                it.contains(rawName, ignoreCase = true) || rawName.contains(it, ignoreCase = true)
                            }
                            if (partialIdx >= 0) {
                                (partialIdx + 1) to expenseItems[partialIdx]
                            } else {
                                1 to (expenseItems.firstOrNull() ?: "Diesel")
                            }
                        }
                    }
                    else -> 1 to (expenseItems.firstOrNull() ?: "Diesel")
                }

                val parsedDate = parseDateOrToday(obj.optString("dateIso", ""), today)
                val rawLine = obj.optString("rawLine", "").trim()
                val note = obj.optString("note", "").trim().ifBlank { rawLine }

                expenseList += ScannedExpenseDraft(
                    id = "exp_${i}_$nowMs",
                    codeNumber = resolvedPair.first,
                    canonicalExpenseName = resolvedPair.second,
                    amount = amount,
                    dateIso = parsedDate,
                    note = note.take(240),
                    rawLine = rawLine.take(120),
                    selected = true
                )
            }
        }

        // 2. Parse Trips / Bhada
        val bhadaArr = root.optJSONArray("bhadaEntries")
        val bhadaList = mutableListOf<ScannedBhadaDraft>()
        if (bhadaArr != null) {
            for (i in 0 until bhadaArr.length()) {
                val obj = bhadaArr.optJSONObject(i) ?: continue
                val weightTons = obj.optDouble("weightTons", 0.0).takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 } ?: 0.0
                val ratePerTon = obj.optDouble("ratePerTon", 0.0).takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 } ?: 0.0
                val rawAmount = obj.optDouble("amount", 0.0).takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 } ?: 0.0
                val effectiveAmount = if (rawAmount > 0.0) rawAmount else (weightTons * ratePerTon).roundToLong().toDouble()
                if (effectiveAmount <= 0.0) continue

                val party = obj.optString("partyName", "").trim().ifBlank { detectedParty }.ifBlank { "Old Hisab Party" }
                val materialType = obj.optString("materialType", "").trim().take(60)
                val loadingLoc = obj.optString("loadingLocation", "").trim().take(60)
                val unloadingLoc = obj.optString("unloadingLocation", "").trim().take(60)
                val routeNote = obj.optString("routeNote", "").trim().ifBlank { detectedRoute }
                val rawType = obj.optString("collectionType", "").trim().uppercase()
                val collectionType = if (rawType == CollectionTypes.NAGAD_CASH) CollectionTypes.NAGAD_CASH else CollectionTypes.BANK_CREDIT
                val parsedDate = parseDateOrToday(obj.optString("dateIso", ""), today)
                val rawLine = obj.optString("rawLine", "").trim()

                bhadaList += ScannedBhadaDraft(
                    id = "bhada_${i}_$nowMs",
                    partyName = party.take(80),
                    materialType = materialType,
                    loadingLocation = loadingLoc,
                    unloadingLocation = unloadingLoc,
                    routeNote = routeNote.take(160),
                    weightTons = weightTons,
                    ratePerTon = ratePerTon,
                    amount = effectiveAmount,
                    collectionType = collectionType,
                    dateIso = parsedDate,
                    rawLine = rawLine.take(120),
                    selected = true
                )
            }
        }

        // 3. Parse Payments Received ("कितना आया / जमा")
        val payArr = root.optJSONArray("paymentsReceived")
        val paymentList = mutableListOf<ScannedPaymentDraft>()
        if (payArr != null) {
            for (i in 0 until payArr.length()) {
                val obj = payArr.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) continue

                val party = obj.optString("partyName", "").trim().ifBlank { detectedParty }.ifBlank { "Old Hisab Party" }
                val rawMode = obj.optString("mode", "").trim()
                val mode = when {
                    rawMode.contains("upi", ignoreCase = true) || rawMode.contains("phonepe", ignoreCase = true) -> "UPI"
                    rawMode.contains("bank", ignoreCase = true) || rawMode.contains("rtgs", ignoreCase = true) || rawMode.contains("neft", ignoreCase = true) -> "Bank"
                    else -> "Cash"
                }
                val parsedDate = parseDateOrToday(obj.optString("dateIso", ""), today)
                val rawLine = obj.optString("rawLine", "").trim()
                val note = obj.optString("note", "").trim().ifBlank { rawLine.ifBlank { "पुराना हिसाब जमा ($mode)" } }

                paymentList += ScannedPaymentDraft(
                    id = "pay_${i}_$nowMs",
                    partyName = party.take(80),
                    amount = amount,
                    mode = mode,
                    dateIso = parsedDate,
                    note = note.take(200),
                    rawLine = rawLine.take(120),
                    selected = true
                )
            }
        }

        // Infer top-level party if only present inside bhada/payments
        val finalParty = detectedParty.ifBlank {
            bhadaList.firstOrNull { it.partyName != "Old Hisab Party" }?.partyName
                ?: paymentList.firstOrNull { it.partyName != "Old Hisab Party" }?.partyName
                ?: ""
        }
        val finalRate = if (detectedRate > 0.0) {
            detectedRate
        } else {
            bhadaList.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
        }

        return AiPageScanResult(
            entries = expenseList,
            bhadaEntries = bhadaList,
            paymentsReceived = paymentList,
            detectedPartyName = finalParty,
            detectedRouteLocation = detectedRoute,
            detectedRatePerTon = finalRate,
            detectedTruckNumber = detectedTruck,
            summaryNote = summaryNote
        )
    }

    private fun parseDateOrToday(raw: String, today: String): String {
        val clean = raw.trim()
        return if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) clean else today
    }

    private suspend fun loadBitmapsFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        maxPages: Int
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (isPdfUri(context, uri)) {
            renderPdfPages(context, uri, maxDimension = maxDimension, maxPages = maxPages)
        } else {
            listOfNotNull(decodeScaledBitmap(context, uri, maxDimension))
        }
    }

    private fun isPdfUri(context: Context, uri: Uri): Boolean {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        if (mime.equals("application/pdf", ignoreCase = true)) return true
        val uriStr = uri.toString().lowercase()
        if (uriStr.endsWith(".pdf")) return true
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty()
        return displayName.lowercase().endsWith(".pdf")
    }

    private fun renderPdfPages(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        maxPages: Int
    ): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = maxDimension.toFloat() / max(page.width, page.height).coerceAtLeast(1).toFloat()
                            val targetW = (page.width * scale).toInt().coerceAtLeast(1)
                            val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            result += bmp
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render PDF pages for AI/OCR scan", e)
        }
        return result
    }

    private suspend fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@withContext null

            val oriented = LivePhotoStampHelper.applyExifOrientation(context, uri, decoded)
            val maxSide = max(oriented.width, oriented.height)
            if (maxSide <= maxDimension) {
                oriented
            } else {
                val scale = maxDimension.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * scale).toInt().coerceAtLeast(1),
                    (oriented.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== oriented) oriented.recycle()
                scaled
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap for AI scan", e)
            null
        }
    }
}
