package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.util.AppLanguage
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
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

private const val TAG = "AiParchiScanner"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

data class AiPageScanResult(
    val entries: List<ScannedExpenseDraft>,
    val detectedTruckNumber: String,
    val summaryNote: String
)

/**
 * Multimodal Gemini AI scanner powered by Firebase AI Logic (`Firebase.ai`).
 * Reads handwritten notebook pages, truck parchis, bills, OR code-language notes
 * (e.g. "1 - 500rs" -> Code 1 Diesel, "4 120" -> Code 4 Toll) and maps every line
 * to the fleet's numbered expense codes with automatic failover.
 */
class AiParchiScannerService {

    private val scanSchema = Schema.obj(
        properties = mapOf(
            "detectedTruckNumber" to Schema.string(
                description = "Indian truck registration number if written on the page (e.g. RJ32GE9192), or empty string"
            ),
            "summaryNote" to Schema.string(
                description = "Brief 1-line summary of the scanned page"
            ),
            "entries" to Schema.array(
                description = "List of all individual truck expense lines extracted from the handwritten page or text",
                items = Schema.obj(
                    properties = mapOf(
                        "codeNumber" to Schema.integer(
                            description = "1-based expense code number from the provided code table (e.g. 1 for Diesel, 4 for Toll). Use 0 only if completely unknown."
                        ),
                        "expenseName" to Schema.string(
                            description = "Exact canonical English expense name from the provided code table (e.g. Diesel, Tyre, Toll, Loading, Unloading, Insurance)"
                        ),
                        "amount" to Schema.double(
                            description = "Numeric expense amount in Indian Rupees (INR), strictly > 0"
                        ),
                        "dateIso" to Schema.string(
                            description = "Expense date in YYYY-MM-DD format if clearly written on page, otherwise empty string"
                        ),
                        "note" to Schema.string(
                            description = "Short helpful note or detail from that line (e.g. pump name, toll plaza, driver note)"
                        ),
                        "rawLine" to Schema.string(
                            description = "Original handwritten or typed text seen on that line"
                        )
                    ),
                    optionalProperties = listOf("dateIso", "note", "rawLine")
                )
            )
        ),
        optionalProperties = listOf("detectedTruckNumber", "summaryNote")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Lazily initialized primary (gemini-4-hydrogen, LOW) and fallback (gemini-3.5-flash-lite, MINIMAL)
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
            appendLine("You are an expert Indian transport & truck accounting OCR assistant.")
            appendLine("Read the handwritten/printed paper page, diary note, bill/parchi image (and/or typed code text below) and extract EVERY truck expense entry.")
            appendLine()
            appendLine("OFFICIAL NUMBERED EXPENSE CODE TABLE (1-based):")
            append(codeTable)
            appendLine()
            appendLine("CRITICAL MAPPING RULES:")
            appendLine("1. CODE SHORTHAND: Drivers often write ONLY a code number followed by amount in Rs/₹, e.g.:")
            appendLine("   - '1 - 500rs' or '1 500' or '(1) 500' or '१ - ५००' => codeNumber=1, expenseName=\"Diesel\", amount=500")
            appendLine("   - '4 120rs' or '4 = 120' or '(4) 120' => codeNumber=4, expenseName=\"Toll\", amount=120")
            appendLine("   - '2 4500' => codeNumber=2, expenseName=\"Tyre\", amount=4500")
            appendLine("   - '16 - 300' => codeNumber=16, expenseName=\"Loading\", amount=300")
            appendLine("   - Always honor the EXACT code number from the table above when a leading number represents an expense code.")
            appendLine("2. WRITTEN NAMES (Hindi / Hinglish / English / Indian regional scripts):")
            appendLine("   - Map words like 'डीजल/disel/oil pump' -> code 1 Diesel, 'टोल/toll plaza' -> code 4 Toll, 'पंक्चर' -> code 3 Puncture, 'खाना/खुराकी' -> code 7 Khuraki, 'भत्ता' -> code 6 Driver Bhatta, 'कांटा/तौल/dharamkanta' -> code 18 Kanta, 'लोडिंग' -> code 16 Loading, 'अनलोडिंग' -> code 17 Unloading, 'बीमा' -> code 25 Insurance, 'किस्त/EMI' -> code 26 EMI, 'परमिट' -> code 27 Permit, etc.")
            appendLine("3. Ignore grand totals / sum lines (like 'Total 1500' or 'योग 1500') so expenses are NOT double-counted.")
            appendLine("4. If a date is written (e.g. 07/12/26), convert to YYYY-MM-DD; otherwise leave dateIso empty (today is $today).")
            appendLine("5. Extract Indian truck number (like RJ32GE9192) into detectedTruckNumber if visible.")
            if (extraNoteOrText.isNotBlank()) {
                appendLine()
                appendLine("USER TYPED / CODE SHORTHAND TEXT TO PARSE:")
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
        val bitmap = if (imageUri != null) {
            decodeScaledBitmap(context, imageUri, maxDimension = 1400)
                ?: throw IllegalArgumentException("Photo read nahi ho payi. Dubara clear photo select karein.")
        } else {
            null
        }

        if (bitmap == null && typedText.isBlank()) {
            throw IllegalArgumentException("Pehle likhe hue panne ki photo lein ya code text likhein.")
        }

        val promptText = buildPromptText(expenseItems, typedText)
        val inputContent = content {
            if (bitmap != null) {
                image(bitmap)
            }
            text(promptText)
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI ne koi response nahi diya. Dubara koshish karein.")
        }

        return parseStructuredResponse(jsonString, expenseItems)
    }

    private fun parseStructuredResponse(
        jsonString: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val root = JSONObject(jsonString)
        val detectedTruck = root.optString("detectedTruckNumber", "").trim().uppercase()
        val summaryNote = root.optString("summaryNote", "").trim()
        val arr = root.optJSONArray("entries")
        val today = DateUtils.todayIso()
        val resultList = mutableListOf<ScannedExpenseDraft>()

        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) continue

                val rawCode = obj.optInt("codeNumber", 0)
                val rawName = obj.optString("expenseName", "").trim()

                // Resolve exact code & canonical name from the fleet's actual expense list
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

                val parsedDate = obj.optString("dateIso", "").trim().let { d ->
                    if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(d)) d else today
                }
                val rawLine = obj.optString("rawLine", "").trim()
                val note = obj.optString("note", "").trim().ifBlank { rawLine }

                resultList += ScannedExpenseDraft(
                    id = "ai_${i}_${System.currentTimeMillis()}",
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

        return AiPageScanResult(
            entries = resultList,
            detectedTruckNumber = detectedTruck,
            summaryNote = summaryNote
        )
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

            val maxSide = max(decoded.width, decoded.height)
            if (maxSide <= maxDimension) {
                decoded
            } else {
                val scale = maxDimension.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap for AI scan", e)
            null
        }
    }
}
