package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CollectionTypes
import com.example.model.MaterialTypes
import com.example.util.DateUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.roundToLong

private const val OCR_TAG = "OnDeviceLedgerOcr"

/**
 * Real on-device OCR engine backed by Google ML Kit Text Recognition (Devanagari + Latin).
 * Runs 100% locally on Android devices (including sideloaded APKs and offline mode) when
 * Cloud Gemini AI via Firebase App Check cannot verify attestation.
 *
 * Supports:
 * - Tabular Hindi/English Party Ledger PDFs & statements ("खाता विवरण — <Party>")
 *   where a single row contains BOTH a trip (Material + Weight x Rate + Amount) AND a payment (PhonePe / Cash)
 * - Continuation payment rows stacked under the same date
 * - Handwritten registers, bills, and driver coded expense shorthand ("1 - 500rs")
 */
object OnDeviceLedgerOcrParser {

    private val TRUCK_REGEX = Regex("\\b([A-Z]{2})\\s*[-]?\\s*(\\d{1,2})\\s*[-]?\\s*([A-Z]{1,3})\\s*[-]?\\s*(\\d{3,4})\\b")
    private val DATE_DMY_REGEX = Regex("\\b(\\d{1,2})[./-](\\d{1,2})[./-](\\d{2,4})\\b")
    private val DATE_ISO_REGEX = Regex("\\b(20\\d{2})-(\\d{1,2})-(\\d{1,2})\\b")
    private val CODE_EXPENSE_REGEX = Regex(
        "^\\s*(\\d{1,2})\\s*[-:=.\\s]+(?:₹|rs\\.?|inr)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|₹|/-)?\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val TON_RATE_REGEX = Regex(
        "(\\d+(?:\\.\\d{1,3})?)\\s*(?:ton|tons|mt|t|टन)\\s*(?:[x×*@]|के\\s*भाव|रेट|rate)?\\s*(?:₹|rs\\.?)?\\s*(\\d+(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val GENERIC_MULT_REGEX = Regex(
        "(\\d+(?:\\.\\d{1,3})?)\\s*[x×*@]\\s*(\\d+(?:\\.\\d{1,2})?)"
    )
    private val AMOUNT_TOKEN_REGEX = Regex(
        "(?:₹|rs\\.?\\s*)?(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|₹|/-)?",
        RegexOption.IGNORE_CASE
    )
    private val PHONE_LIKE_REGEX = Regex("\\b[6-9]\\d{9}\\b")

    /**
     * Matches an inline or standalone payment segment like:
     * "PhonePe ₹ 14,000", "Cash (नकद) ₹ 16,500", "जमा 5000", "UPI 10,000", "Bank RTGS ₹ 25,000"
     */
    private val PAYMENT_SEGMENT_REGEX = Regex(
        "(?i)(phone\\s*pe|gpay|google\\s*pay|paytm|upi|cash\\s*\\([^)]{0,20}\\)|cash|bank\\s*(?:rtgs|neft|imps)?|rtgs|neft|imps|नकद\\s*(?:मिला)?|बैंक\\s*(?:आया|जमा)?|जमा|आया|मिला|एडवांस|jama|aaya|aya|mila|received|paid|advance)\\s*[:\\-]?\\s*(?:₹|rs\\.?|inr)?\\s*(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)(?:\\s*(?:rs\\.?|₹|/-))?"
    )

    private val SUMMARY_COMPACT_KEYWORDS = listOf(
        "grandtotal", "subtotal", "netpayable", "balance", "remaining",
        "baki", "baaki", "शेष", "बाकी", "बकाया", "कुलयोग", "कुलमालराशि",
        "कुलजमा", "कुलबिल", "totalbill", "totalamount", "total:", "page1of", "page2of", "page3of"
    )

    private val TABLE_HEADER_COMPACT_KEYWORDS = listOf(
        "मालकाविवरण", "जमाविवरण", "मालआपूर्ति", "वजन×भाव", "कुलराशि", "माध्यमएवंराशि",
        "particular", "description", "sr.no", "s.no"
    )

    private val PAYMENT_KEYWORDS = listOf(
        "jama", "aaya", "aya", "mila", "received", "rec.", "rec ", "paid", "advance",
        "phonepe", "phone pe", "gpay", "google pay", "paytm", "upi", "rtgs", "neft", "imps",
        "cash", "नकद", "जमा", "आया", "मिला", "एडवांस", "पैसा आया", "कैश मिला", "बैंक आया"
    )

    private val HEADER_NOISE_WORDS = listOf(
        "cash memo", "tax invoice", "invoice", "estimate", "challan", "bill", "receipt",
        "gstin", "gst", "mobile", "mob", "phone", "ph:", "date", "dated", "sr.", "s.no",
        "particular", "description", "qty", "rate", "amount", "truck hisab", "hisab",
        "हिसाब", "बिल", "तारीख", "दिनांक", "मो.", "मोबाइल", "रसीद", "चालान", "माल आपूर्ति"
    )

    private val EXPENSE_SYNONYMS: List<Pair<List<String>, List<String>>> = listOf(
        listOf("diesel", "डीजल", "डिजल", "fuel", "pump", "पंप", "oil pump") to listOf("Diesel"),
        listOf("tyre", "tire", "टायर") to listOf("Tyre"),
        listOf("puncture", "panchar", "पंक्चर", "पंचर") to listOf("Puncture"),
        listOf("fastag", "fast tag", "फास्टैग") to listOf("FASTag"),
        listOf("toll", "टोल", "नाका", "naka") to listOf("Toll"),
        listOf("bhatta", "bhata", "भत्ता") to listOf("Driver Bhatta"),
        listOf("khuraki", "khurak", "खुराकी", "खाना", "khana", "chai", "चाय") to listOf("Khuraki"),
        listOf("salary", "सैलरी", "पगार", "pagar", "tankhwah") to listOf("Driver Salary"),
        listOf("kanta", "कांटा", "weigh", "dharamkanta", "धर्मकांटा", "tulai", "तुलाई") to listOf("Kanta", "Weighbridge", "Kanta Parchi"),
        listOf("repair", "mistri", "मिस्त्री", "रिपेयर", "workshop", "welding", "वेल्डिंग", "mechanic") to listOf("Repair", "Maintenance", "Mistri"),
        listOf("loading", "unloading", "लोडिंग", "उतराई", "भराई", "labour", "मजदूरी", "palledari") to listOf("Loading", "Unloading", "Labour"),
        listOf("police", "challan", "rto", "पुलिस", "एंट्री", "entry") to listOf("Police / RTO", "RTO", "Entry"),
        listOf("urea", "यूरिया", "adblue", "def") to listOf("Urea", "AdBlue"),
        listOf("grease", "ग्रीस", "service", "सर्विस", "mobil", "मोबिल") to listOf("Service", "Grease", "Oil")
    )

    /**
     * Single-bitmap entry point (backwards compatible).
     */
    suspend fun scanAndParse(
        bitmap: Bitmap?,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        return scanAndParsePages(
            bitmaps = listOfNotNull(bitmap),
            typedText = typedText,
            expenseItems = expenseItems
        )
    }

    /**
     * Multi-page entry point for PDFs and photos. Runs Google ML Kit Devanagari+Latin OCR
     * on every bitmap page, merges with [typedText], and extracts structured Party, Material,
     * Trips/Bhada, Payments Received, and Expenses.
     */
    suspend fun scanAndParsePages(
        bitmaps: List<Bitmap>,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val ocrLines = mutableListOf<String>()
        bitmaps.forEach { bmp ->
            ocrLines += recognizeBitmapLines(bmp)
        }

        val typedLines = typedText
            .split('\n', ';')
            .flatMap { line ->
                if (line.contains(',') && !line.contains(Regex("\\d,\\d{2,3}"))) {
                    line.split(',')
                } else if (line.contains(", ")) {
                    line.split(", ")
                } else {
                    listOf(line)
                }
            }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val combinedLines = (ocrLines + typedLines)
            .map { cleanLine(it) }
            .filter { it.isNotBlank() }

        return parseLines(combinedLines, expenseItems, hadBitmap = bitmaps.isNotEmpty())
    }

    private suspend fun recognizeBitmapLines(bitmap: Bitmap): List<String> {
        val recognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText: Text = suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { ex ->
                        if (cont.isActive) cont.resumeWithException(ex)
                    }
            }
            groupVisionLinesIntoLogicalRows(visionText)
        } catch (e: Exception) {
            Log.e(OCR_TAG, "ML Kit Devanagari OCR failed", e)
            emptyList()
        } finally {
            runCatching { recognizer.close() }
        }
    }

    /**
     * Groups ML Kit text lines that sit on the same horizontal row (by vertical boundingBox centerY)
     * and sorts them left-to-right so ledger columns ("Date | Material | Tons x Rate | Amount | Payment") stay together.
     */
    private fun groupVisionLinesIntoLogicalRows(visionText: Text): List<String> {
        val allLines = visionText.textBlocks.flatMap { it.lines }
            .filter { it.text.isNotBlank() }
        if (allLines.isEmpty()) return emptyList()

        val sorted = allLines.sortedWith(
            compareBy<Text.Line> { it.boundingBox?.centerY() ?: 0 }
                .thenBy { it.boundingBox?.left ?: 0 }
        )

        val rows = mutableListOf<MutableList<Text.Line>>()
        for (line in sorted) {
            val box = line.boundingBox
            if (box == null) {
                rows.add(mutableListOf(line))
                continue
            }
            val cy = box.centerY()
            val height = box.height().coerceAtLeast(16)
            val matchingRow = rows.lastOrNull { row ->
                val refBox = row.firstOrNull()?.boundingBox ?: return@lastOrNull false
                val tol = (maxOf(height, refBox.height()) * 0.60f).toInt().coerceAtLeast(12)
                abs(cy - refBox.centerY()) <= tol
            }
            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        return rows.map { row ->
            row.sortedBy { it.boundingBox?.left ?: 0 }
                .joinToString("  ") { it.text.trim() }
                .trim()
        }.filter { it.isNotBlank() }
    }

    internal fun parseLines(
        rawLines: List<String>,
        expenseItems: List<String>,
        hadBitmap: Boolean
    ): AiPageScanResult {
        val today = DateUtils.todayIso()
        val nowMs = System.currentTimeMillis()
        var detectedTruck = ""
        var detectedParty = ""
        var activeDate = today
        var activeMaterial = ""
        var fallbackTotalJama: Pair<Double, String>? = null
        var inFooterSummaryZone = false

        val bhadaList = mutableListOf<ScannedBhadaDraft>()
        val paymentList = mutableListOf<ScannedPaymentDraft>()
        val expenseList = mutableListOf<ScannedExpenseDraft>()

        // Pass 1: detect Truck Number and Party Name (including "खाता विवरण — <Party>" / "<Party> — खाता विवरण")
        rawLines.forEachIndexed { _, line ->
            val normalized = normalizeIndicDigits(line)
            if (detectedTruck.isBlank()) {
                TRUCK_REGEX.find(normalized.uppercase(Locale.US))?.let { m ->
                    detectedTruck = "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}${m.groupValues[4]}"
                }
            }
            if (detectedParty.isBlank()) {
                extractStatementPartyHeader(normalized)?.let { cand ->
                    detectedParty = cand
                }
            }
        }
        if (detectedParty.isBlank()) {
            rawLines.take(6).forEach { line ->
                if (detectedParty.isBlank()) {
                    extractPartyCandidate(normalizeIndicDigits(line))?.let { cand ->
                        detectedParty = cand
                    }
                }
            }
        }

        // Pass 2: parse every line — supporting combined Trip + Payment rows on tabular statements
        rawLines.forEachIndexed { idx, originalLine ->
            val line = normalizeIndicDigits(originalLine).trim()
            if (line.isBlank()) return@forEachIndexed
            val lower = line.lowercase(Locale.US)
            val compact = compactForKeywordMatch(lower)

            // Skip page footer ("राकेश — खाता विवरण Page 1 of 1") and table header/subtitle rows
            if (isTableHeaderOrFooterLine(compact, lower)) {
                return@forEachIndexed
            }

            // Detect footer summary zone (bottom box: "कुल माल राशि", "कुल जमा (PhonePe: ...)", "शेष बकाया")
            if (isFooterSummaryStart(compact)) {
                inFooterSummaryZone = true
                // Still capture fallback "कुल जमा" if no individual payments exist in a simple handwritten note
                if (compact.contains("कुलजमा") && fallbackTotalJama == null) {
                    val amt = extractPrimaryAmount(PHONE_LIKE_REGEX.replace(line, " "))
                    if (amt > 0.0) fallbackTotalJama = amt to line
                }
                return@forEachIndexed
            }

            // Detect inline subtotal / balance rows ("कुल योग (2-12-26 तक) ₹ 3,61,434 कुल जमा: ₹ 3,30,200", "बकाया राशि (Balance): ₹ 31,234")
            if (isSummaryOrSubtotalLine(compact)) {
                if (compact.contains("कुलजमा") && fallbackTotalJama == null) {
                    val jamaAfter = Regex("कुल\\s*ज\\s*मा\\s*[:\\-]?\\s*(?:₹|rs\\.?)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
                        ?: extractPrimaryAmount(PHONE_LIKE_REGEX.replace(line, " "))
                    if (jamaAfter > 0.0) fallbackTotalJama = jamaAfter to line
                }
                return@forEachIndexed
            }

            // If we're inside the bottom summary box, skip continuation fragments ("26 सहित)", "₹", "3,96,483", "Cash: ₹ 2,38,200)", "बकाया")
            if (inFooterSummaryZone) {
                // Only exit footer summary zone if a fresh dated trip row with multiplication appears (multi-page PDF)
                val looksLikeFreshPageTrip = extractDateIso(line) != null && GENERIC_MULT_REGEX.containsMatchIn(line)
                if (!looksLikeFreshPageTrip) {
                    return@forEachIndexed
                } else {
                    inFooterSummaryZone = false
                }
            }

            // Track running date & material context
            val dateOnLine = extractDateIso(line)
            if (dateOnLine != null) activeDate = dateOnLine
            val lineMaterial = detectMaterial(line)
            if (lineMaterial.isNotBlank()) activeMaterial = lineMaterial

            val withoutPhones = PHONE_LIKE_REGEX.replace(line, " ")

            // A) Check if line has a Trip multiplication (Weight x Rate) — may ALSO have a Payment in the right column!
            val tonRateMatch = TON_RATE_REGEX.find(withoutPhones)
                ?: GENERIC_MULT_REGEX.find(withoutPhones)

            if (tonRateMatch != null) {
                val tons = tonRateMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val rate = tonRateMatch.groupValues[2].toDoubleOrNull() ?: 0.0
                if (tons > 0.0 && tons <= 250.0 && rate >= 10.0) {
                    // Extract any inline Payment segment(s) on the right side of this same row FIRST,
                    // and strip them before looking for the Trip's total amount!
                    val paymentMatches = PAYMENT_SEGMENT_REGEX.findAll(withoutPhones).toList()
                    var tripOnlySegment = withoutPhones
                    paymentMatches.forEachIndexed { pIdx, pm ->
                        val labelRaw = pm.groupValues[1].trim()
                        val payAmt = pm.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                        if (payAmt > 0.0) {
                            val mode = resolvePaymentMode(labelRaw)
                            paymentList += ScannedPaymentDraft(
                                id = "ocr_pay_${idx}_${pIdx}_$nowMs",
                                partyName = detectedParty.ifBlank { "Old Hisab Party" },
                                amount = payAmt,
                                mode = mode,
                                dateIso = activeDate,
                                note = cleanPaymentNote(labelRaw, mode),
                                rawLine = pm.value.trim().take(120),
                                selected = true
                            )
                        }
                        tripOnlySegment = tripOnlySegment.replace(pm.value, " ")
                    }

                    val computed = (tons * rate).roundToLong().toDouble()
                    // Look for explicit written total near computed (within 15% or exact) in tripOnlySegment after the rate
                    val afterMult = tripOnlySegment.substring(
                        (tonRateMatch.range.last + 1).coerceAtMost(tripOnlySegment.length)
                    )
                    val explicitTotal = findMatchingTripTotal(afterMult, computed)
                    val finalAmt = explicitTotal ?: computed

                    // If payment was in its own column (e.g. "Cash (नकद) ₹ 37,000"), the trip itself is Party Khata (BANK_CREDIT)
                    val tripLower = tripOnlySegment.lowercase(Locale.US)
                    val colType = if (paymentMatches.isEmpty() &&
                        (tripLower.contains("nagad") || tripLower.contains("cash") || tripLower.contains("नकद"))
                    ) {
                        CollectionTypes.NAGAD_CASH
                    } else {
                        CollectionTypes.BANK_CREDIT
                    }

                    bhadaList += ScannedBhadaDraft(
                        id = "ocr_bhada_${idx}_$nowMs",
                        partyName = detectedParty.ifBlank { "Old Hisab Party" },
                        materialType = lineMaterial.ifBlank { activeMaterial },
                        routeNote = buildTripRouteNote(lineMaterial.ifBlank { activeMaterial }, tons, rate, originalLine, detectedParty),
                        weightTons = tons,
                        ratePerTon = rate,
                        amount = finalAmt,
                        collectionType = colType,
                        dateIso = activeDate,
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                    return@forEachIndexed
                }
            }

            // B) Check Payment segments on standalone or continuation rows (e.g. "Cash (नकद) ₹ 16,500", "PhonePe ₹ 5,000", "35,049 PhonePe ₹ 30,000")
            val inlinePayments = PAYMENT_SEGMENT_REGEX.findAll(withoutPhones).toList()
            if (inlinePayments.isNotEmpty()) {
                var addedAnyPayment = false
                inlinePayments.forEachIndexed { pIdx, pm ->
                    val labelRaw = pm.groupValues[1].trim()
                    val payAmt = pm.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                    if (payAmt > 0.0) {
                        val mode = resolvePaymentMode(labelRaw)
                        paymentList += ScannedPaymentDraft(
                            id = "ocr_pay_${idx}_${pIdx}_$nowMs",
                            partyName = detectedParty.ifBlank { "Old Hisab Party" },
                            amount = payAmt,
                            mode = mode,
                            dateIso = activeDate,
                            note = cleanPaymentNote(labelRaw, mode),
                            rawLine = pm.value.trim().take(120),
                            selected = true
                        )
                        addedAnyPayment = true
                    }
                }
                if (addedAnyPayment) {
                    return@forEachIndexed
                }
            }

            // C) Fallback Payment keyword check (when keyword and amount are separated by words, e.g. "पैसा आज मिला 5000")
            val isPaymentLine = PAYMENT_KEYWORDS.any { lower.contains(it) }
            if (isPaymentLine) {
                val amt = extractPrimaryAmount(withoutPhones)
                if (amt > 0.0) {
                    val mode = resolvePaymentMode(lower)
                    paymentList += ScannedPaymentDraft(
                        id = "ocr_pay_${idx}_$nowMs",
                        partyName = detectedParty.ifBlank { "Old Hisab Party" },
                        amount = amt,
                        mode = mode,
                        dateIso = activeDate,
                        note = line.take(180),
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                    return@forEachIndexed
                }
            }

            // D) Check Driver Code Shorthand Expense (e.g., "1 - 500rs", "4 120")
            val codeMatch = CODE_EXPENSE_REGEX.matchEntire(withoutPhones)
            if (codeMatch != null) {
                val code = codeMatch.groupValues[1].toIntOrNull() ?: 0
                val amt = codeMatch.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                if (code in 1..expenseItems.size && amt > 0.0) {
                    expenseList += ScannedExpenseDraft(
                        id = "ocr_exp_${idx}_$nowMs",
                        codeNumber = code,
                        canonicalExpenseName = expenseItems[code - 1],
                        amount = amt,
                        dateIso = activeDate,
                        note = originalLine.take(200),
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                    return@forEachIndexed
                }
            }

            // E) Check Named Truck Expense (Diesel, Toll, Tyre, Bhatta, Repair, etc.)
            val matchedExp = matchNamedExpense(lower, expenseItems)
            if (matchedExp != null) {
                val amt = extractPrimaryAmount(withoutPhones)
                if (amt > 0.0) {
                    expenseList += ScannedExpenseDraft(
                        id = "ocr_exp_${idx}_$nowMs",
                        codeNumber = matchedExp.first,
                        canonicalExpenseName = matchedExp.second,
                        amount = amt,
                        dateIso = activeDate,
                        note = originalLine.take(200),
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                    return@forEachIndexed
                }
            }

            // F) Check Fixed Trip / Material / Bill row with amount (avoid duplicate if amount matches immediately preceding trip)
            val looksLikeTripOrBill = lineMaterial.isNotBlank() ||
                lower.contains("trip") || lower.contains("ट्रिप") ||
                lower.contains("bhada") || lower.contains("भाड़ा") ||
                lower.contains("challan") || lower.contains("चालान") ||
                lower.contains("load") || lower.contains("गाड़ी") ||
                dateOnLine != null

            if (looksLikeTripOrBill) {
                val amt = extractPrimaryAmount(withoutPhones)
                val lastBhada = bhadaList.lastOrNull()
                val isDuplicateOfLast = lastBhada != null &&
                    lastBhada.dateIso == activeDate &&
                    abs(lastBhada.amount - amt) <= 2.0
                if (amt >= 50.0 && !isDuplicateOfLast) {
                    val colType = if (lower.contains("nagad") || lower.contains("cash") || lower.contains("नकद")) {
                        CollectionTypes.NAGAD_CASH
                    } else {
                        CollectionTypes.BANK_CREDIT
                    }
                    bhadaList += ScannedBhadaDraft(
                        id = "ocr_bhada_${idx}_$nowMs",
                        partyName = detectedParty.ifBlank { "Old Hisab Party" },
                        materialType = lineMaterial.ifBlank { activeMaterial },
                        routeNote = buildRouteNote(originalLine, detectedParty),
                        weightTons = 0.0,
                        ratePerTon = 0.0,
                        amount = amt,
                        collectionType = colType,
                        dateIso = activeDate,
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                }
            }
        }

        // If no individual payment lines existed (e.g. handwritten note with only "कुल जमा 50000"), add that fallback
        val fallbackJama = fallbackTotalJama
        if (paymentList.isEmpty() && fallbackJama != null) {
            val (amt, noteLine) = fallbackJama
            paymentList += ScannedPaymentDraft(
                id = "ocr_pay_total_$nowMs",
                partyName = detectedParty.ifBlank { "Old Hisab Party" },
                amount = amt,
                mode = resolvePaymentMode(noteLine),
                dateIso = activeDate,
                note = noteLine.take(180),
                rawLine = noteLine.take(120),
                selected = true
            )
        }

        val finalRate = bhadaList.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
        val totalFound = bhadaList.size + paymentList.size + expenseList.size

        val summaryNote = when {
            totalFound > 0 -> {
                val modeTag = if (hadBitmap) "ऑन-डिवाइस OCR रीडर" else "क्विक टेक्स्ट रीडर"
                val partyPrefix = if (detectedParty.isNotBlank()) "$detectedParty • " else ""
                "$partyPrefix$modeTag: ${bhadaList.size} ट्रिप/बिल, ${paymentList.size} जमा, ${expenseList.size} खर्चे मिले — सेव करने से पहले एक बार रकम मिला लें।"
            }
            rawLines.isNotEmpty() -> {
                val preview = rawLines.take(3).joinToString(" | ").take(120)
                "पन्ने पर यह टेक्स्ट पढ़ा गया: \"$preview\" — स्पष्ट रकम नहीं मिली, 'सीधे बिल लिखें' टैब से तुरंत सेव करें।"
            }
            else -> ""
        }

        return AiPageScanResult(
            entries = expenseList,
            bhadaEntries = bhadaList,
            paymentsReceived = paymentList,
            detectedPartyName = detectedParty.take(60),
            detectedRouteLocation = "",
            detectedRatePerTon = finalRate,
            detectedTruckNumber = detectedTruck,
            summaryNote = summaryNote
        )
    }

    private fun compactForKeywordMatch(s: String): String {
        return s.replace(Regex("\\s+"), "")
    }

    private fun isTableHeaderOrFooterLine(compact: String, lower: String): Boolean {
        if (Regex("page\\s*\\d+\\s*of\\s*\\d+", RegexOption.IGNORE_CASE).containsMatchIn(lower)) return true
        if (compact.contains("खाताविवरण")) return true
        if (TABLE_HEADER_COMPACT_KEYWORDS.any { compact.contains(it) }) return true
        return false
    }

    private fun isFooterSummaryStart(compact: String): Boolean {
        return compact.contains("कुलमालराशि") ||
            compact.contains("कुलजमा(") ||
            compact.contains("शेषबकाया") ||
            compact == "शेष"
    }

    private fun isSummaryOrSubtotalLine(compact: String): Boolean {
        return SUMMARY_COMPACT_KEYWORDS.any { compact.contains(it) }
    }

    private fun resolvePaymentMode(text: String): String {
        val lower = text.lowercase(Locale.US)
        return when {
            lower.contains("upi") || lower.contains("phonepe") || lower.contains("phone pe") ||
                lower.contains("gpay") || lower.contains("google pay") || lower.contains("paytm") -> "UPI"
            lower.contains("bank") || lower.contains("rtgs") || lower.contains("neft") ||
                lower.contains("imps") || lower.contains("बैंक") -> "Bank"
            else -> "Cash"
        }
    }

    private fun cleanPaymentNote(rawLabel: String, mode: String): String {
        val lower = rawLabel.lowercase(Locale.US)
        return when {
            lower.contains("phonepe") || lower.contains("phone pe") -> "PhonePe जमा"
            lower.contains("gpay") || lower.contains("google pay") -> "GPay जमा"
            lower.contains("paytm") -> "Paytm जमा"
            mode == "UPI" -> "UPI जमा"
            mode == "Bank" -> "Bank जमा"
            else -> "Cash (नकद) जमा"
        }
    }

    private fun findMatchingTripTotal(afterMult: String, computed: Double): Double? {
        if (afterMult.isBlank()) return null
        // Strip parenthetical side notes like "(नीचे 750 अंकित)" before finding the written trip total
        val cleaned = afterMult.replace(Regex("\\([^)]*\\)"), " ")
        val candidates = AMOUNT_TOKEN_REGEX.findAll(cleaned)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it >= 50.0 }
            .toList()
        if (candidates.isEmpty()) return null
        // Prefer a candidate that is reasonably close to tons * rate (within 20%), else computed
        return candidates.firstOrNull { cand ->
            val diffRatio = abs(cand - computed) / computed.coerceAtLeast(1.0)
            diffRatio <= 0.20
        }
    }

    private fun extractStatementPartyHeader(line: String): String? {
        val compact = compactForKeywordMatch(line)
        if (!compact.contains("खाताविवरण") && !compact.lowercase(Locale.US).contains("ledger")) return null
        // Split around em-dash, en-dash, hyphen, or colon
        val parts = line.split(Regex("[—–\\-:]"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val candidate = parts.firstOrNull { part ->
            val cp = compactForKeywordMatch(part).lowercase(Locale.US)
            !cp.contains("खाताविवरण") &&
                !cp.contains("ledger") &&
                !cp.contains("statement") &&
                !Regex("page\\d+of\\d+").containsMatchIn(cp)
        } ?: return null

        val withoutPage = candidate.replace(Regex("Page\\s*\\d+\\s*of\\s*\\d+.*", RegexOption.IGNORE_CASE), "").trim()
        return cleanDevanagariOcrName(withoutPage).take(50).takeIf { it.length >= 2 }
    }

    /**
     * Fixes PDF-OCR split Devanagari words like "रा केश" -> "राकेश" when a 1-akshara syllable
     * is split from its continuation inside a single party name.
     */
    private fun cleanDevanagariOcrName(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s{2,}"), " ")
        val tokens = trimmed.split(" ")
        if (tokens.size == 2 &&
            tokens.all { tok -> tok.any { it in '\u0900'..'\u097F' } } &&
            (tokens[0].length <= 2 || tokens[1].length <= 2)
        ) {
            return tokens.joinToString("")
        }
        return trimmed
    }

    private fun detectMaterial(line: String): String {
        val lower = line.lowercase(Locale.US)
        val compact = compactForKeywordMatch(lower)
        return when {
            lower.contains("nili dust") || lower.contains("neeli dust") ||
                compact.contains("नीलीडस्ट") || compact.contains("नीलाडस्ट") ||
                compact.contains("निलाडस्ट") || compact.contains("निलीडस्ट") -> MaterialTypes.NILI_DUST
            lower.contains("safed dust") || lower.contains("white dust") ||
                compact.contains("सफेदडस्ट") || compact.contains("सफ़ेदडस्ट") -> MaterialTypes.SAFED_DUST
            lower.contains("dust") || compact.contains("डस्ट") || compact.contains("दस्त") -> MaterialTypes.DUST
            Regex("\\b20\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) || compact.contains("20एमएम") -> MaterialTypes.MM_20
            Regex("\\b10\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) || compact.contains("10एमएम") -> MaterialTypes.MM_10
            Regex("\\b40\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) ||
                lower.contains("gitti") || compact.contains("गिट्टी") ||
                lower.contains("rodi") || compact.contains("रोड़ी") -> MaterialTypes.MM_40
            lower.contains("bajri") || lower.contains("reta") || lower.contains("sand") ||
                compact.contains("बजरी") || compact.contains("रेता") || compact.contains("रेत") -> MaterialTypes.BAJRI
            lower.contains("cement") || compact.contains("सीमेंट") -> "Cement"
            else -> ""
        }
    }

    private fun extractPartyCandidate(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.length < 3) return null
        val lower = trimmed.lowercase(Locale.US)
        val compact = compactForKeywordMatch(lower)

        val labeled = Regex("(?:party|client|supplier|name|m/s|पार्टी|नाम)\\s*[:\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.get(1)?.trim()
        if (!labeled.isNullOrBlank() && labeled.length >= 2) {
            return labeled.replace(Regex("\\s+\\d.*$"), "").trim().take(50).takeIf { it.length >= 2 }
        }

        if (HEADER_NOISE_WORDS.any { lower.contains(it) }) return null
        if (TABLE_HEADER_COMPACT_KEYWORDS.any { compact.contains(it) }) return null
        if (TRUCK_REGEX.containsMatchIn(trimmed.uppercase(Locale.US))) return null
        if (CODE_EXPENSE_REGEX.matches(trimmed)) return null

        val beforeNumbers = trimmed
            .replace(DATE_DMY_REGEX, "")
            .replace(DATE_ISO_REGEX, "")
            .split(Regex("\\s+\\d"))
            .firstOrNull()
            ?.trim()
            ?.trim('-', ':', ',')
            .orEmpty()

        val letterCount = beforeNumbers.count { it.isLetter() }
        if (letterCount >= 3 && beforeNumbers.length in 3..45) {
            val bl = beforeNumbers.lowercase(Locale.US)
            if (PAYMENT_KEYWORDS.none { bl.contains(it) } &&
                detectMaterial(beforeNumbers).isBlank() &&
                EXPENSE_SYNONYMS.none { (syns, _) -> syns.any { bl.contains(it) } }
            ) {
                return beforeNumbers
            }
        }
        return null
    }

    private fun matchNamedExpense(lowerLine: String, expenseItems: List<String>): Pair<Int, String>? {
        expenseItems.forEachIndexed { idx, item ->
            if (item.length >= 3 && lowerLine.contains(item.lowercase(Locale.US))) {
                return (idx + 1) to item
            }
        }
        for ((synonyms, targets) in EXPENSE_SYNONYMS) {
            if (synonyms.any { lowerLine.contains(it) }) {
                for (target in targets) {
                    val foundIdx = expenseItems.indexOfFirst {
                        it.equals(target, ignoreCase = true) || it.contains(target, ignoreCase = true)
                    }
                    if (foundIdx >= 0) return (foundIdx + 1) to expenseItems[foundIdx]
                }
                return 1 to (expenseItems.firstOrNull() ?: "Diesel")
            }
        }
        return null
    }

    private fun extractDateIso(line: String): String? {
        DATE_ISO_REGEX.find(line)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            if (mo in 1..12 && d in 1..31 && y in 2015..2035) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        DATE_DMY_REGEX.find(line)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            var y = m.groupValues[3].toIntOrNull() ?: return@let
            if (y < 100) y += 2000
            if (mo in 1..12 && d in 1..31 && y in 2015..2035) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        return null
    }

    private fun extractPrimaryAmount(line: String): Double {
        var scrubbed = DATE_ISO_REGEX.replace(line, " ")
        scrubbed = DATE_DMY_REGEX.replace(scrubbed, " ")
        scrubbed = TRUCK_REGEX.replace(scrubbed, " ")
        scrubbed = Regex("\\b(?:10|20|40)\\s*mm\\b", RegexOption.IGNORE_CASE).replace(scrubbed, " ")

        val candidates = AMOUNT_TOKEN_REGEX.findAll(scrubbed)
            .mapNotNull { m ->
                val raw = m.groupValues[1].replace(",", "")
                raw.toDoubleOrNull()?.takeIf { it >= 10.0 && it <= 50_000_000.0 }
            }
            .toList()

        return candidates.lastOrNull() ?: 0.0
    }

    private fun buildTripRouteNote(
        material: String,
        tons: Double,
        rate: Double,
        originalLine: String,
        detectedParty: String
    ): String {
        if (material.isNotBlank() && tons > 0.0 && rate > 0.0) {
            val rStr = if (rate % 1.0 == 0.0) rate.toLong().toString() else rate.toString()
            return "${MaterialTypes.displayLabel(material)} • ${String.format(Locale.US, "%.3f", tons)} टन × ₹$rStr"
        }
        return buildRouteNote(originalLine, detectedParty)
    }

    private fun buildRouteNote(originalLine: String, detectedParty: String): String {
        val cleaned = originalLine
            .let { if (detectedParty.isNotBlank()) it.replace(detectedParty, "", ignoreCase = true) else it }
            .trim()
            .trim('-', ':', ',')
        return cleaned.take(140)
    }

    private fun cleanLine(raw: String): String {
        return raw.replace('\t', ' ')
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    /**
     * Converts Devanagari / Gurmukhi / Gujarati / Bengali etc. Indic digits to ASCII '0'..'9'
     * while preserving every letter, Hindi word, punctuation, and space intact.
     */
    private fun normalizeIndicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch.isDigit() && ch !in '0'..'9') {
                val numeric = Character.getNumericValue(ch)
                if (numeric in 0..9) sb.append(('0'.code + numeric).toChar()) else sb.append(ch)
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
