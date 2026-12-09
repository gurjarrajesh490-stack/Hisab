package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CollectionTypes
import com.example.model.MaterialTypes
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Calendar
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
 */
object OnDeviceLedgerOcrParser {

    private val TRUCK_REGEX = Regex("\\b([A-Z]{2})\\s*[-]?\\s*(\\d{1,2})\\s*[-]?\\s*([A-Z]{1,3})\\s*[-]?\\s*(\\d{3,4})\\b")
    private val DATE_DMY_REGEX = Regex("\\b(\\d{1,2})[./-](\\d{1,2})[./-](\\d{2,4})\\b")
    private val DATE_ISO_REGEX = Regex("\\b(20\\d{2})-(\\d{1,2})-(\\d{1,2})\\b")
    private val CODE_EXPENSE_REGEX = Regex("^\\s*(\\d{1,2})\\s*[-:=.\\s]+(?:₹|rs\\.?|inr)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|₹|/-)?\\s*$", RegexOption.IGNORE_CASE)
    private val TON_RATE_REGEX = Regex(
        "(\\d+(?:\\.\\d{1,3})?)\\s*(?:ton|tons|mt|t|टन)\\s*(?:[x×*@]|के\\s*भाव|रेट|rate)?\\s*(?:₹|rs\\.?)?\\s*(\\d+(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val GENERIC_MULT_REGEX = Regex(
        "(\\d+(?:\\.\\d{1,2})?)\\s*[x×*@]\\s*(\\d+(?:\\.\\d{1,2})?)"
    )
    private val AMOUNT_TOKEN_REGEX = Regex("(?:₹|rs\\.?\\s*)?(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|₹|/-)?", RegexOption.IGNORE_CASE)
    private val PHONE_LIKE_REGEX = Regex("\\b[6-9]\\d{9}\\b")

    private val SUMMARY_SKIP_KEYWORDS = listOf(
        "grand total", "sub total", "subtotal", "net payable", "balance", "remaining",
        "baki", "baaki", "शेष", "बाकी", "योग", "कुल बिल", "total bill", "total amount", "total:"
    )

    private val PAYMENT_KEYWORDS = listOf(
        "jama", "aaya", "aya", "mila", "received", "rec.", "rec ", "paid", "advance",
        "phonepe", "gpay", "google pay", "paytm", "upi", "rtgs", "neft", "imps",
        "जमा", "आया", "मिला", "एडवांस", "नकद मिला", "पैसा आया", "कैश मिला", "बैंक आया"
    )

    private val HEADER_NOISE_WORDS = listOf(
        "cash memo", "tax invoice", "invoice", "estimate", "challan", "bill", "receipt",
        "gstin", "gst", "mobile", "mob", "phone", "ph:", "date", "dated", "sr.", "s.no",
        "particular", "description", "qty", "rate", "amount", "truck hisab", "hisab",
        "हिसाब", "बिल", "तारीख", "दिनांक", "मो.", "मोबाइल", "रसीद", "चालान"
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
     * Runs Google ML Kit Devanagari+Latin OCR on [bitmap] (if provided), combines with [typedText],
     * and extracts structured Party, Material, Trips/Bhada, Payments Received, and Expenses.
     */
    suspend fun scanAndParse(
        bitmap: Bitmap?,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val ocrLines = if (bitmap != null) {
            recognizeBitmapLines(bitmap)
        } else {
            emptyList()
        }

        val typedLines = typedText
            .split('\n', ';')
            .flatMap { line ->
                // Allow comma-separated shorthand like "AR Tender 25 टन नीली डस्ट @ 350, जमा 5000, 1 2000rs"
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

        return parseLines(combinedLines, expenseItems, hadBitmap = bitmap != null)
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
     * and sorts them left-to-right so ledger columns ("Date | Material | Tons | Amount") stay together.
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
                val tol = (maxOf(height, refBox.height()) * 0.65f).toInt().coerceAtLeast(14)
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

        val bhadaList = mutableListOf<ScannedBhadaDraft>()
        val paymentList = mutableListOf<ScannedPaymentDraft>()
        val expenseList = mutableListOf<ScannedExpenseDraft>()

        // Pass 1: detect Truck Number and Party Name from top lines
        rawLines.forEachIndexed { idx, line ->
            val normalized = ExpenseCodeHelper.normalizeDigits(line)
            if (detectedTruck.isBlank()) {
                TRUCK_REGEX.find(normalized.uppercase(Locale.US))?.let { m ->
                    detectedTruck = "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}${m.groupValues[4]}"
                }
            }
            if (detectedParty.isBlank() && idx < 6) {
                extractPartyCandidate(normalized)?.let { cand ->
                    detectedParty = cand
                }
            }
        }

        // Pass 2: parse every line into Payment, Expense, or Trip/Bhada
        rawLines.forEachIndexed { idx, originalLine ->
            val line = ExpenseCodeHelper.normalizeDigits(originalLine).trim()
            if (line.isBlank()) return@forEachIndexed
            val lower = line.lowercase(Locale.US)

            // Track running date & material context
            extractDateIso(line)?.let { activeDate = it }
            val lineMaterial = detectMaterial(line)
            if (lineMaterial.isNotBlank()) activeMaterial = lineMaterial

            // Skip phone number / header-only lines with no amounts
            val withoutPhones = PHONE_LIKE_REGEX.replace(line, " ")

            // 1) Check Payment Received ("कितना आया / जमा") FIRST — even if line says "कुल जमा"
            val isPaymentLine = PAYMENT_KEYWORDS.any { lower.contains(it) }
            if (isPaymentLine) {
                val amt = extractPrimaryAmount(withoutPhones)
                if (amt > 0.0) {
                    val mode = when {
                        lower.contains("upi") || lower.contains("phonepe") || lower.contains("gpay") || lower.contains("paytm") -> "UPI"
                        lower.contains("bank") || lower.contains("rtgs") || lower.contains("neft") || lower.contains("imps") || lower.contains("बैंक") -> "Bank"
                        else -> "Cash"
                    }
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

            // Skip grand total / remaining balance summary lines to avoid double counting
            if (SUMMARY_SKIP_KEYWORDS.any { lower.contains(it) }) {
                return@forEachIndexed
            }

            // 2) Check Driver Code Shorthand Expense (e.g., "1 - 500rs", "4 120")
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

            // 3) Check Named Truck Expense (Diesel, Toll, Tyre, Bhatta, Repair, etc.)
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

            // 4) Check Weight (Tons) x Rate/Ton Trip / Bhada line
            val tonRateMatch = TON_RATE_REGEX.find(withoutPhones)
                ?: if (lineMaterial.isNotBlank() || lower.contains("trip") || lower.contains("ट्रिप") || lower.contains("भाड़ा") || lower.contains("bhada")) {
                    GENERIC_MULT_REGEX.find(withoutPhones)
                } else null

            if (tonRateMatch != null) {
                val tons = tonRateMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val rate = tonRateMatch.groupValues[2].toDoubleOrNull() ?: 0.0
                if (tons > 0.0 && tons <= 200.0 && rate > 0.0) {
                    val computed = (tons * rate).roundToLong().toDouble()
                    val explicitAfterEq = Regex("=\\s*(?:₹|rs\\.?)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
                        .find(withoutPhones)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
                    val finalAmt = explicitAfterEq?.takeIf { it > 0.0 } ?: computed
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

            // 5) Check Fixed Trip / Material / Bill row with amount
            val looksLikeTripOrBill = lineMaterial.isNotBlank() ||
                lower.contains("trip") || lower.contains("ट्रिप") ||
                lower.contains("bhada") || lower.contains("भाड़ा") ||
                lower.contains("challan") || lower.contains("चालान") ||
                lower.contains("load") || lower.contains("गाड़ी") ||
                extractDateIso(line) != null

            if (looksLikeTripOrBill) {
                val amt = extractPrimaryAmount(withoutPhones)
                if (amt >= 50.0) {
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

        val finalRate = bhadaList.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
        val totalFound = bhadaList.size + paymentList.size + expenseList.size

        val summaryNote = when {
            totalFound > 0 -> {
                val modeTag = if (hadBitmap) "ऑन-डिवाइस OCR रीडर" else "क्विक टेक्स्ट रीडर"
                "$modeTag: ${bhadaList.size} ट्रिप/बिल, ${paymentList.size} जमा, ${expenseList.size} खर्चे मिले — सेव करने से पहले एक बार रकम मिला लें।"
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

    private fun detectMaterial(line: String): String {
        val lower = line.lowercase(Locale.US)
        return when {
            lower.contains("nili dust") || lower.contains("neeli dust") || lower.contains("नीली डस्ट") || lower.contains("नीला डस्ट") -> MaterialTypes.NILI_DUST
            lower.contains("safed dust") || lower.contains("white dust") || lower.contains("सफेद डस्ट") -> MaterialTypes.SAFED_DUST
            lower.contains("dust") || lower.contains("डस्ट") || lower.contains("दस्त") -> MaterialTypes.DUST
            Regex("\\b20\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) || lower.contains("20एमएम") -> MaterialTypes.MM_20
            Regex("\\b10\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) || lower.contains("10एमएम") -> MaterialTypes.MM_10
            Regex("\\b40\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) || lower.contains("gitti") || lower.contains("गिट्टी") || lower.contains("rodi") || lower.contains("रोड़ी") -> MaterialTypes.MM_40
            lower.contains("bajri") || lower.contains("reta") || lower.contains("sand") || lower.contains("बजरी") || lower.contains("रेता") || lower.contains("रेत") -> MaterialTypes.BAJRI
            lower.contains("cement") || lower.contains("सीमेंट") -> "Cement"
            else -> ""
        }
    }

    private fun extractPartyCandidate(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.length < 3) return null
        val lower = trimmed.lowercase(Locale.US)

        // Explicit Party label like "Party: AR Tender" or "पार्टी - बालाजी क्रशर"
        val labeled = Regex("(?:party|client|supplier|name|m/s|पार्टी|नाम)\\s*[:\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.get(1)?.trim()
        if (!labeled.isNullOrBlank() && labeled.length >= 2) {
            return labeled.replace(Regex("\\s+\\d.*$"), "").trim().take(50).takeIf { it.length >= 2 }
        }

        if (HEADER_NOISE_WORDS.any { lower.contains(it) }) return null
        if (TRUCK_REGEX.containsMatchIn(trimmed.uppercase(Locale.US))) return null
        if (CODE_EXPENSE_REGEX.matches(trimmed)) return null

        // If line starts with a name before tons/rate (e.g., "AR Tender 25 टन नीली डस्ट @ 350")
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
        // First check exact match against user's configured expense items
        expenseItems.forEachIndexed { idx, item ->
            if (item.length >= 3 && lowerLine.contains(item.lowercase(Locale.US))) {
                return (idx + 1) to item
            }
        }
        // Then check Hindi/Hinglish synonyms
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
            if (mo in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        DATE_DMY_REGEX.find(line)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            var y = m.groupValues[3].toIntOrNull() ?: return@let
            if (y < 100) y += 2000
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            if (mo in 1..12 && d in 1..31 && y in 2020..(currentYear + 1)) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        return null
    }

    private fun extractPrimaryAmount(line: String): Double {
        // Strip dates, truck numbers, and material mm numbers (10mm / 20mm / 40mm) before finding rupee amounts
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

        // Prefer the last or largest plausible rupee amount on the row
        return candidates.lastOrNull() ?: 0.0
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
}
