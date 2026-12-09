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
 * Pure-Kotlin word/token bounding box extracted from Google ML Kit OCR (element-level)
 * so our column-and-row table reader can cleanly separate adjacent table columns even
 * when ML Kit merges neighboring cells into one Text.Line.
 */
data class OcrWordBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

private enum class LedgerColType {
    DATE,
    MATERIAL,
    LOADING,
    UNLOADING,
    WEIGHT_RATE,
    QUANTITY,
    RATE,
    AMOUNT,
    PAYMENT
}

private data class DetectedColumn(
    val type: LedgerColType,
    val minLeft: Int,
    val maxRight: Int,
    val boundStart: Int = Int.MIN_VALUE,
    val boundEnd: Int = Int.MAX_VALUE
)

/**
 * Real on-device OCR engine backed by Google ML Kit Text Recognition (Devanagari + Latin).
 * Runs 100% locally on Android devices (including sideloaded APKs and offline mode) when
 * Cloud Gemini AI via Firebase App Check cannot verify attestation.
 *
 * Supports:
 * 1) X/Y Column-and-Row Table Reading for 5-column & 7-column Hindi/English Party Ledger PDFs
 *    (दिनांक | माल का विवरण | लोडिंग स्थान | अनलोडिंग स्थान | वजन × भाव | कुल राशि | जमा विवरण)
 * 2) Line-based parsing for handwritten diaries, registers, bills, and driver coded shorthand ("1 - 500rs")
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
        "(\\d+(?:\\.\\d{1,3})?)\\s*(?:ton|tons|mt|t|टन)\\s*(?:[x×X*@+÷✕✖]|के\\s*भाव|रेट|rate)?\\s*(?:₹|rs\\.?)?\\s*(\\d+(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val GENERIC_MULT_REGEX = Regex(
        "(\\d+(?:\\.\\d{1,3})?)\\s*[x×X*@+÷✕✖]\\s*(\\d+(?:\\.\\d{1,2})?)"
    )
    private val AMOUNT_TOKEN_REGEX = Regex(
        "(?:₹|rs\\.?\\s*)?(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|₹|/-)?",
        RegexOption.IGNORE_CASE
    )
    private val PHONE_LIKE_REGEX = Regex("\\b[6-9]\\d{9}\\b")

    /**
     * Matches an inline or standalone payment segment like:
     * "PhonePe ₹ 14,000", "Cash (नकद) ₹ 16,500", "PhonePe र 14,000", "Cash (नकद) 7 21,700", "जमा 5000"
     */
    private val PAYMENT_SEGMENT_REGEX = Regex(
        "(?i)(phone\\s*pe|gpay|google\\s*pay|paytm|upi|cash\\s*\\([^)]{0,24}\\)|cash|bank\\s*(?:rtgs|neft|imps)?|rtgs|neft|imps|नकद\\s*(?:मिला)?|बैंक\\s*(?:आया|जमा)?|जमा|आया|मिला|एडवांस|jama|aaya|aya|mila|received|paid|advance)\\s*[:\\-]?\\s*(?:(?:₹|rs\\.?|inr|र|रु\\.?)\\s*|(?:[fFtT?27]\\s+)(?=\\d{2,}|\\d,\\d))?(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)(?:\\s*(?:rs\\.?|₹|/-))?"
    )

    private val PAYMENT_MODE_LABEL_REGEX = Regex(
        "(?i)(phone\\s*pe|gpay|google\\s*pay|paytm|upi|cash\\s*\\([^)]{0,24}\\)|cash|bank\\s*(?:rtgs|neft|imps)?|rtgs|neft|imps|नकद\\s*(?:मिला)?|कैश|बैंक\\s*(?:आया|जमा)?|ऑनलाइन|online)"
    )

    /**
     * Matches amount-first payment segments like:
     * "14,000 UPI", "16,500 Cash", "21,700 Cash", "5,000 UPI", "₹ 20,000 नकद", "15,000 PhonePe"
     * Negative lookahead ensures "31,297 PhonePe ₹ 14,000" never mis-pairs 31,297 with PhonePe.
     */
    private val AMOUNT_FIRST_PAYMENT_REGEX = Regex(
        "(?i)(?:₹|rs\\.?|inr|र|रु\\.?)?\\s*(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d{1,2})?)\\s*(?:₹|rs\\.?|/-)?\\s*(phone\\s*pe|gpay|google\\s*pay|paytm|upi|cash\\s*\\([^)]{0,24}\\)|cash|bank\\s*(?:rtgs|neft|imps)?|rtgs|neft|imps|नकद\\s*(?:मिला)?|कैश|बैंक\\s*(?:आया|जमा)?|ऑनलाइन|online)(?!\\s*[:\\-]?\\s*(?:₹|rs\\.?|inr|र|रु\\.?)\\s*\\d)"
    )

    private val PAYMENT_COMPOUND_SPLIT_REGEX = Regex("\\s*(?:\\+|&|\\||\\band\\b|और)\\s*", RegexOption.IGNORE_CASE)

    private val SUMMARY_COMPACT_KEYWORDS = listOf(
        "grandtotal", "subtotal", "netpayable", "balance", "remaining",
        "baki", "baaki", "शेष", "बाकी", "बकाया", "कुलयोग", "कुलमालराशि", "कुलमाल",
        "कुलजमा", "कुलबिल", "एडवांसजमा", "advancejama", "totalbill", "totalamount", "total:", "page1of", "page2of", "page3of"
    )

    private val TABLE_HEADER_COMPACT_KEYWORDS = listOf(
        "मालकाविवरण", "जमाविवरण", "जमा/शेषविवरण", "जमाशेषविवरण", "मालआपूर्ति",
        "पार्टीअनुसार", "मालवभाव", "मालकाप्रकार", "मात्रा(quantity)",
        "वजन×भाव", "कुलराशि", "माध्यमएवंराशि",
        "लोडिंगस्थान", "अनलोडिंगस्थान", "particular", "description", "sr.no", "s.no"
    )

    private val NUMBERED_PARTY_HEADER_REGEX = Regex("^\\s*(\\d{1,2})\\s*[.)\\-:]\\s*(.+)$")
    private val BALANCE_TAIL_REGEX = Regex(
        "(?i)(?:\\|\\s*)?(?:शेष|बकाया|बाकी|balance|remaining|baki|baaki)\\s*[:\\-]?.*$"
    )
    private val LEADING_JAMA_PREFIX_REGEX = Regex(
        "(?i)^(?:कुल\\s*)?(?:जमा|jama|paid|received)\\s*[:\\-]?\\s*"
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
     * Multi-page entry point for PDFs and photos.
     * 1) Runs Google ML Kit Devanagari+Latin OCR on each bitmap page and extracts element-level bounding boxes.
     * 2) If a tabular Party Ledger header is detected on any page, parses using the X/Y Column-and-Row Table Parser!
     * 3) Otherwise falls back to line-based parsing (for handwritten diaries / driver coded notes).
     */
    suspend fun scanAndParsePages(
        bitmaps: List<Bitmap>,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult {
        val pageBoxes = mutableListOf<List<OcrWordBox>>()
        bitmaps.forEach { bmp ->
            val boxes = recognizeBitmapWordBoxes(bmp)
            if (boxes.isNotEmpty()) pageBoxes += boxes
        }

        // First try X/Y column-and-row table parsing if OCR produced structured table pages
        if (pageBoxes.isNotEmpty()) {
            val tableResult = parseTableFromWordBoxes(
                pages = pageBoxes,
                typedText = typedText,
                expenseItems = expenseItems
            )
            if (tableResult != null && tableResult.hasAnyRecords) {
                return tableResult
            }
        }

        // Fallback to line-based parser (handwritten pages, non-table bills, or typed-only input)
        val ocrLines = pageBoxes.flatMap { boxes -> groupWordBoxesIntoLines(boxes) }
        val typedLines = splitTypedText(typedText)
        val combinedLines = (ocrLines + typedLines)
            .map { cleanLine(it) }
            .filter { it.isNotBlank() }

        return parseLines(combinedLines, expenseItems, hadBitmap = bitmaps.isNotEmpty())
    }

    private suspend fun recognizeBitmapWordBoxes(bitmap: Bitmap): List<OcrWordBox> {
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
            val result = mutableListOf<OcrWordBox>()
            visionText.textBlocks.forEach { block ->
                block.lines.forEach { line ->
                    val elements = line.elements
                    if (elements.isNotEmpty()) {
                        elements.forEach { el ->
                            val b = el.boundingBox
                            if (b != null && el.text.isNotBlank()) {
                                result += OcrWordBox(el.text.trim(), b.left, b.top, b.right, b.bottom)
                            }
                        }
                    } else {
                        val b = line.boundingBox
                        if (b != null && line.text.isNotBlank()) {
                            result += OcrWordBox(line.text.trim(), b.left, b.top, b.right, b.bottom)
                        }
                    }
                }
            }
            result
        } catch (e: Exception) {
            Log.e(OCR_TAG, "ML Kit Devanagari OCR failed", e)
            emptyList()
        } finally {
            runCatching { recognizer.close() }
        }
    }

    // -------------------------------------------------------------------------
    // X/Y COLUMN-AND-ROW TABLE PARSER (5-col & 7-col Hindi/English Ledger PDFs)
    // -------------------------------------------------------------------------

    internal fun parseTableFromWordBoxes(
        pages: List<List<OcrWordBox>>,
        typedText: String,
        expenseItems: List<String>
    ): AiPageScanResult? {
        if (pages.isEmpty()) return null

        val today = DateUtils.todayIso()
        val nowMs = System.currentTimeMillis()
        var detectedParty = ""
        var activePartyName = ""
        val detectedPartyNames = LinkedHashSet<String>()
        var detectedTruck = ""
        var activeDate = today
        var activeMaterial = ""
        var fallbackTotalJama: Pair<Double, String>? = null
        var anyTableHeaderDetected = false

        val bhadaList = mutableListOf<ScannedBhadaDraft>()
        val paymentList = mutableListOf<ScannedPaymentDraft>()
        val expenseList = mutableListOf<ScannedExpenseDraft>()

        var lastKnownColumns: List<DetectedColumn>? = null

        pages.forEachIndexed { pageIdx, boxes ->
            val rows = clusterBoxesIntoRows(boxes)
            if (rows.isEmpty()) return@forEachIndexed

            // Locate table header row (may span 1 or 2 stacked lines for wrapped headers like "लोडिंग\nस्थान" or "भाव / Rate\n(₹)")
            val headerDetection = detectTableHeader(rows)
            val columns = headerDetection?.first ?: lastKnownColumns
            val dataStartRowIdx = headerDetection?.second ?: 0

            if (headerDetection != null) {
                anyTableHeaderDetected = true
                lastKnownColumns = headerDetection.first
            }

            if (columns == null) {
                return@forEachIndexed
            }

            // Extract Party & Truck from rows above the table header
            for (r in 0 until dataStartRowIdx) {
                val rowText = normalizeIndicDigits(rows[r].joinToString(" ") { it.text })
                if (detectedParty.isBlank()) {
                    extractStatementPartyHeader(rowText)?.let { detectedParty = it }
                }
                if (detectedTruck.isBlank()) {
                    TRUCK_REGEX.find(rowText.uppercase(Locale.US))?.let { m ->
                        detectedTruck = "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}${m.groupValues[4]}"
                    }
                }
            }

            // Also scan last 2 rows of page for footer party name ("राकेश — खाता विवरण Page 1 of 1")
            if (detectedParty.isBlank()) {
                rows.takeLast(2).forEach { rBoxes ->
                    val rowText = normalizeIndicDigits(rBoxes.joinToString(" ") { it.text })
                    if (detectedParty.isBlank()) {
                        extractStatementPartyHeader(rowText)?.let { detectedParty = it }
                    }
                }
            }

            var inFooterSummaryZone = false
            var rowCounter = 0
            var pendingPaymentMode: String? = null
            var pendingPaymentLabel: String? = null

            for (r in dataStartRowIdx until rows.size) {
                rowCounter++
                val rowBoxes = rows[r]
                val rawRowText = rowBoxes.joinToString(" ") { it.text }.trim()
                val normalizedRow = normalizeIndicDigits(rawRowText)
                val lowerRow = normalizedRow.lowercase(Locale.US)
                val compactRow = compactForKeywordMatch(lowerRow)

                if (isTableHeaderOrFooterLine(compactRow, lowerRow)) continue

                // A row starting with a valid date is ALWAYS a real data row, even if its rightmost
                // "जमा / शेष विवरण" column contains "शेष: 8,665" or "शेष: 29,160"!
                // Require the leading token to start with a digit so subtotal rows like
                // "कुल योग (2-12-26 तक)" are NEVER mistaken for a date-starting trip row.
                val rowStartDate = if (
                    normalizedRow.firstOrNull()?.isDigit() == true &&
                    !compactRow.startsWith("कुल") &&
                    !compactRow.startsWith("total") &&
                    !compactRow.startsWith("subtotal")
                ) {
                    extractDateIso(normalizedRow.take(14))
                } else {
                    null
                }

                // Check for Multi-Party Section Subheader row (e.g. "1. नरेन्द्र नीमराणा", "2. आरीफ खान", "3. मनोज")
                if (rowStartDate == null) {
                    val subheaderParty = extractMultiPartySectionHeader(normalizedRow, compactRow, lowerRow)
                    if (subheaderParty != null) {
                        activePartyName = subheaderParty
                        detectedPartyNames.add(subheaderParty)
                        activeMaterial = ""
                        pendingPaymentMode = null
                        pendingPaymentLabel = null
                        inFooterSummaryZone = false
                        continue
                    }
                }

                // Mid-table per-party subtotal ("कुल योग (मनोज) 1,07,334 कुल जमा: 1,05,000 | शेष: 2,334"):
                // skip THIS row only without shutting down parsing for subsequent parties!
                if (rowStartDate == null && compactRow.contains("कुलयोग")) {
                    pendingPaymentMode = null
                    pendingPaymentLabel = null
                    continue
                }

                if (rowStartDate == null && isFooterSummaryStart(compactRow)) {
                    inFooterSummaryZone = true
                    pendingPaymentMode = null
                    pendingPaymentLabel = null
                    if (compactRow.contains("कुलजमा") && fallbackTotalJama == null && detectedPartyNames.size <= 1) {
                        val amt = extractPrimaryAmount(PHONE_LIKE_REGEX.replace(normalizedRow, " "))
                        if (amt > 0.0) fallbackTotalJama = amt to normalizedRow
                    }
                    continue
                }

                if (rowStartDate == null && isSummaryOrSubtotalLine(compactRow)) {
                    pendingPaymentMode = null
                    pendingPaymentLabel = null
                    if (compactRow.contains("कुलजमा") && fallbackTotalJama == null && detectedPartyNames.size <= 1) {
                        val jamaAfter = Regex("कुल\\s*ज\\s*मा\\s*[:\\-]?\\s*(?:₹|rs\\.?)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
                            .find(normalizedRow)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
                            ?: extractPrimaryAmount(PHONE_LIKE_REGEX.replace(normalizedRow, " "))
                        if (jamaAfter > 0.0) fallbackTotalJama = jamaAfter to normalizedRow
                    }
                    continue
                }

                if (inFooterSummaryZone) {
                    val hasFreshData = rowStartDate != null
                    if (!hasFreshData) continue
                    inFooterSummaryZone = false
                }

                // Assign each word box in this row to its detected column (protecting AMOUNT vs PAYMENT)
                val cells = mutableMapOf<LedgerColType, MutableList<OcrWordBox>>()
                val hasPaymentCol = columns.any { it.type == LedgerColType.PAYMENT }
                val amountCol = columns.firstOrNull { it.type == LedgerColType.AMOUNT }
                rowBoxes.forEach { wb ->
                    var col = findColumnForBox(wb, columns)
                    if (col.type == LedgerColType.AMOUNT && hasPaymentCol) {
                        val wbLower = normalizeIndicDigits(wb.text).lowercase(Locale.US)
                        val isPaymentToken = wbLower.contains("₹") ||
                            wbLower.contains("+") ||
                            wbLower.contains("cash") ||
                            wbLower.contains("phonepe") ||
                            wbLower.contains("phone") ||
                            wbLower.contains("upi") ||
                            wbLower.contains("नकद") ||
                            wbLower.contains("कैश") ||
                            wbLower.contains("जमा") ||
                            wbLower.contains("शेष") ||
                            wbLower.contains("bank") ||
                            wbLower.contains("gpay") ||
                            wbLower.contains("paytm") ||
                            (amountCol != null && wb.left > amountCol.maxRight + 10)
                        if (isPaymentToken) {
                            col = columns.first { it.type == LedgerColType.PAYMENT }
                        }
                    }
                    cells.getOrPut(col.type) { mutableListOf() }.add(wb)
                }

                fun cellText(type: LedgerColType): String =
                    cells[type]?.sortedBy { it.left }?.joinToString(" ") { it.text }?.let { normalizeIndicDigits(it).trim() }.orEmpty()

                val dateCell = cellText(LedgerColType.DATE)
                val materialCell = cellText(LedgerColType.MATERIAL)
                val loadingCell = cleanLocationCell(cellText(LedgerColType.LOADING))
                val unloadingCell = cleanLocationCell(cellText(LedgerColType.UNLOADING))
                val weightRateCell = cellText(LedgerColType.WEIGHT_RATE)
                val quantityCell = cellText(LedgerColType.QUANTITY)
                val rateCell = cellText(LedgerColType.RATE)
                val amountCell = cellText(LedgerColType.AMOUNT)
                val paymentSubLines = splitBoxesIntoVerticalSubLines(cells[LedgerColType.PAYMENT].orEmpty())
                    .map { lineBoxes ->
                        normalizeIndicDigits(lineBoxes.sortedBy { it.left }.joinToString(" ") { it.text }).trim()
                    }
                    .filter { it.isNotBlank() }
                val paymentCell = paymentSubLines.joinToString(" | ")

                val rowPartyName = activePartyName.ifBlank { detectedParty }.ifBlank { "Old Hisab Party" }

                // 1) Update activeDate from DATE cell (or fallback start of row)
                val rowDate = extractDateIso(dateCell) ?: rowStartDate
                if (rowDate != null) {
                    activeDate = rowDate
                    pendingPaymentMode = null
                    pendingPaymentLabel = null
                }

                // 2) Material (explicitly detect payment-only "जमा प्राप्त" rows so we NEVER invent phantom trips!)
                val compactMat = compactForKeywordMatch(materialCell.lowercase(Locale.US))
                val isPaymentOnlyMaterialRow = compactMat.contains("जमाप्राप्त") ||
                    compactMat == "जमा" ||
                    compactMat.contains("jamaprapt") ||
                    compactMat.contains("paymentreceived")

                val detectedMat = if (isPaymentOnlyMaterialRow) {
                    ""
                } else {
                    detectMaterial(materialCell).ifBlank {
                        val cleanMat = materialCell.trim('-', '—', '–', '|', ' ')
                        if (cleanMat.length >= 2 && cleanMat.any { it.isLetter() } &&
                            !compactForKeywordMatch(cleanMat.lowercase(Locale.US)).contains("जमाप्राप्त")
                        ) cleanMat else ""
                    }
                }
                if (detectedMat.isNotBlank()) activeMaterial = detectedMat

                // 3) Parse Weight & Rate from either separate QUANTITY + RATE columns OR combined WEIGHT_RATE cell
                val sepQty = parseQuantityCell(quantityCell)
                val sepRate = parseRupeeCellAmount(rateCell, minAmount = 1.0)
                val (tons, rate) = when {
                    sepQty > 0.0 && sepRate > 0.0 -> sepQty to sepRate
                    weightRateCell.isNotBlank() -> parseWeightAndRateCell(weightRateCell)
                    else -> 0.0 to 0.0
                }

                // 4) Parse Trip Amount from AMOUNT cell
                val amountFromCell = parseRupeeCellAmount(amountCell)

                // 5) Decide whether this row represents a Trip / Bhada entry
                val hasWeightRate = tons > 0.0 && rate > 0.0
                val hasMaterialOrLocation = detectedMat.isNotBlank() || loadingCell.isNotBlank() || unloadingCell.isNotBlank()

                if (!isPaymentOnlyMaterialRow && hasWeightRate) {
                    val computed = (tons * rate).roundToLong().toDouble()
                    val finalAmt = if (amountFromCell > 0.0 && abs(amountFromCell - computed) / computed.coerceAtLeast(1.0) <= 0.25) {
                        amountFromCell
                    } else {
                        computed
                    }
                    bhadaList += ScannedBhadaDraft(
                        id = "tbl_bhada_${pageIdx}_${rowCounter}_$nowMs",
                        partyName = rowPartyName,
                        materialType = detectedMat.ifBlank { activeMaterial },
                        loadingLocation = loadingCell,
                        unloadingLocation = unloadingCell,
                        routeNote = buildTripRouteNote(detectedMat.ifBlank { activeMaterial }, tons, rate, rawRowText, rowPartyName),
                        weightTons = tons,
                        ratePerTon = rate,
                        amount = finalAmt,
                        collectionType = CollectionTypes.BANK_CREDIT,
                        dateIso = activeDate,
                        rawLine = rawRowText.take(120),
                        selected = true
                    )
                } else if (!isPaymentOnlyMaterialRow && amountFromCell >= 50.0) {
                    val lastTrip = bhadaList.lastOrNull()
                    val matchesLastTrip = lastTrip != null &&
                        lastTrip.partyName == rowPartyName &&
                        lastTrip.dateIso == activeDate &&
                        abs(lastTrip.amount - amountFromCell) <= 5.0 &&
                        !hasMaterialOrLocation

                    if (matchesLastTrip && lastTrip != null) {
                        bhadaList[bhadaList.lastIndex] = lastTrip.copy(amount = amountFromCell)
                    } else if (hasMaterialOrLocation || rowDate != null) {
                        bhadaList += ScannedBhadaDraft(
                            id = "tbl_bhada_${pageIdx}_${rowCounter}_$nowMs",
                            partyName = rowPartyName,
                            materialType = detectedMat.ifBlank { activeMaterial },
                            loadingLocation = loadingCell,
                            unloadingLocation = unloadingCell,
                            routeNote = buildRouteNote(rawRowText, rowPartyName),
                            weightTons = 0.0,
                            ratePerTon = 0.0,
                            amount = amountFromCell,
                            collectionType = CollectionTypes.BANK_CREDIT,
                            dateIso = activeDate,
                            rawLine = rawRowText.take(120),
                            selected = true
                        )
                    }
                } else if (!isPaymentOnlyMaterialRow && hasMaterialOrLocation && !hasWeightRate && amountFromCell <= 0.0) {
                    val lastTrip = bhadaList.lastOrNull()
                    if (lastTrip != null && lastTrip.partyName == rowPartyName && lastTrip.dateIso == activeDate && rowDate == null && paymentCell.isBlank()) {
                        val mergedLoad = if (loadingCell.isNotBlank()) {
                            listOf(lastTrip.loadingLocation, loadingCell).filter { it.isNotBlank() }.joinToString(" ").take(60)
                        } else lastTrip.loadingLocation
                        val mergedUnload = if (unloadingCell.isNotBlank()) {
                            listOf(lastTrip.unloadingLocation, unloadingCell).filter { it.isNotBlank() }.joinToString(" ").take(60)
                        } else lastTrip.unloadingLocation
                        bhadaList[bhadaList.lastIndex] = lastTrip.copy(
                            loadingLocation = mergedLoad,
                            unloadingLocation = mergedUnload
                        )
                    }
                }

                // 6) Parse Payment(s) from PAYMENT cell — process EACH vertical sub-line independently
                // so stacked 2-line cells (e.g. "जमा: 25,000 Cash +" above "15,700 UPI") NEVER merge or drop,
                // and "शेष: 29,160" balance labels are NEVER misread as payments!
                if (paymentSubLines.isNotEmpty()) {
                    var subIdx = 0
                    paymentSubLines.forEach { subLine ->
                        val extractedPayments = parsePaymentCell(
                            cell = subLine,
                            carriedMode = pendingPaymentMode,
                            carriedLabel = pendingPaymentLabel
                        )
                        if (extractedPayments.isNotEmpty()) {
                            extractedPayments.forEach { (mode, label, amt) ->
                                paymentList += ScannedPaymentDraft(
                                    id = "tbl_pay_${pageIdx}_${rowCounter}_${subIdx++}_$nowMs",
                                    partyName = rowPartyName,
                                    amount = amt,
                                    mode = mode,
                                    dateIso = activeDate,
                                    note = label,
                                    rawLine = subLine.take(120),
                                    selected = true
                                )
                            }
                            pendingPaymentMode = null
                            pendingPaymentLabel = null
                        } else if (!isPureBalanceText(subLine) && PAYMENT_KEYWORDS.any { subLine.lowercase(Locale.US).contains(it) }) {
                            val mode = resolvePaymentMode(subLine)
                            pendingPaymentMode = mode
                            pendingPaymentLabel = cleanPaymentNote(subLine, mode)
                        }
                    }
                }
            }
        }

        if (!anyTableHeaderDetected) return null

        // Parse any optional user typed text too and merge
        if (typedText.isNotBlank()) {
            val typedRes = parseLines(splitTypedText(typedText), expenseItems, hadBitmap = false)
            bhadaList += typedRes.bhadaEntries
            paymentList += typedRes.paymentsReceived
            expenseList += typedRes.entries
            if (detectedParty.isBlank() && detectedPartyNames.isEmpty()) detectedParty = typedRes.detectedPartyName
        }

        // Fallback if only a total Jama line existed (single-party only)
        val fallbackJama = fallbackTotalJama
        if (paymentList.isEmpty() && fallbackJama != null && detectedPartyNames.size <= 1) {
            val (amt, noteLine) = fallbackJama
            paymentList += ScannedPaymentDraft(
                id = "tbl_pay_total_$nowMs",
                partyName = detectedPartyNames.firstOrNull() ?: detectedParty.ifBlank { "Old Hisab Party" },
                amount = amt,
                mode = resolvePaymentMode(noteLine),
                dateIso = activeDate,
                note = noteLine.take(180),
                rawLine = noteLine.take(120),
                selected = true
            )
        }

        val isMultiParty = detectedPartyNames.size > 1
        val finalBhada = if (isMultiParty) bhadaList.toList() else bhadaList.sortedBy { it.dateIso }
        val finalPayments = if (isMultiParty) paymentList.toList() else paymentList.sortedBy { it.dateIso }
        val finalRate = finalBhada.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
        val resolvedSingleParty = when {
            isMultiParty -> ""
            detectedPartyNames.size == 1 -> detectedPartyNames.first()
            else -> detectedParty
        }
        val summaryNote = if (isMultiParty) {
            "मल्टी-पार्टी PDF रीडर: ${detectedPartyNames.size} अलग-अलग पार्टियाँ मिलीं (${detectedPartyNames.take(4).joinToString(", ")}${if (detectedPartyNames.size > 4) "..." else ""}) • ${finalBhada.size} ट्रिप, ${finalPayments.size} जमा — हर पार्टी अपने अलग खाते में सेव होगी!"
        } else {
            val partyPrefix = if (resolvedSingleParty.isNotBlank()) "$resolvedSingleParty • " else ""
            "${partyPrefix}PDF टेबल रीडर: ${finalBhada.size} ट्रिप, ${finalPayments.size} जमा मिले — नीचे क्रम से देखें और कुछ गलत हो तो एडिट करें।"
        }

        return AiPageScanResult(
            entries = expenseList,
            bhadaEntries = finalBhada,
            paymentsReceived = finalPayments,
            detectedPartyName = resolvedSingleParty.take(60),
            detectedRouteLocation = "",
            detectedRatePerTon = finalRate,
            detectedTruckNumber = detectedTruck,
            summaryNote = summaryNote
        )
    }

    private fun clusterBoxesIntoRows(boxes: List<OcrWordBox>): List<List<OcrWordBox>> {
        if (boxes.isEmpty()) return emptyList()
        val sorted = boxes.sortedWith(compareBy<OcrWordBox> { it.centerY }.thenBy { it.left })
        val heights = sorted.map { it.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(12)

        val rows = mutableListOf<MutableList<OcrWordBox>>()
        for (wb in sorted) {
            val matchingRow = rows.lastOrNull { row ->
                // NEVER merge two boxes that occupy the same horizontal column span when vertically separated
                // (prevents stacked 2-line Cash + PhonePe cells from collapsing into one scrambled row!).
                val hasStackedSameColumnBox = row.any { existing ->
                    val overlapX = (minOf(wb.right, existing.right) - maxOf(wb.left, existing.left)).coerceAtLeast(0)
                    val minW = minOf(wb.width, existing.width).coerceAtLeast(1)
                    val overlapsHorizontally = overlapX.toDouble() / minW.toDouble() >= 0.25
                    val minBoxH = minOf(wb.height, existing.height).coerceAtLeast(8)
                    val verticallySeparated = abs(wb.centerY - existing.centerY) >= minBoxH * 0.45
                    overlapsHorizontally && verticallySeparated
                }
                if (hasStackedSameColumnBox) return@lastOrNull false

                val avgCy = row.map { it.centerY }.average()
                val avgTop = row.map { it.top }.average()
                val avgBottom = row.map { it.bottom }.average()
                val overlap = (minOf(wb.bottom.toDouble(), avgBottom) - maxOf(wb.top.toDouble(), avgTop)).coerceAtLeast(0.0)
                val minH = minOf(wb.height.toDouble(), (avgBottom - avgTop).coerceAtLeast(1.0))
                val hasStrongVerticalOverlap = (overlap / minH) >= 0.38
                val tol = (maxOf(medianH, wb.height) * 0.56).coerceAtLeast(9.0)
                hasStrongVerticalOverlap || abs(wb.centerY - avgCy) <= tol
            }
            if (matchingRow != null) {
                matchingRow.add(wb)
            } else {
                rows.add(mutableListOf(wb))
            }
        }
        return rows.map { row -> row.sortedBy { it.left } }
    }

    /**
     * Splits boxes inside a single PAYMENT table cell into distinct top-to-bottom sub-lines
     * so stacked payments (e.g. "PhonePe ₹ 14,000" above "Cash (नकद) ₹ 16,500") are always
     * read independently and never scrambled horizontally.
     */
    private fun splitBoxesIntoVerticalSubLines(boxes: List<OcrWordBox>): List<List<OcrWordBox>> {
        if (boxes.size <= 1) return if (boxes.isEmpty()) emptyList() else listOf(boxes)
        val sorted = boxes.sortedWith(compareBy<OcrWordBox> { it.centerY }.thenBy { it.left })
        val subLines = mutableListOf<MutableList<OcrWordBox>>()
        for (wb in sorted) {
            val match = subLines.lastOrNull { line ->
                val hasSameXStacked = line.any { existing ->
                    val overlapX = (minOf(wb.right, existing.right) - maxOf(wb.left, existing.left)).coerceAtLeast(0)
                    val minW = minOf(wb.width, existing.width).coerceAtLeast(1)
                    val overlapsX = overlapX.toDouble() / minW.toDouble() >= 0.20
                    val minBoxH = minOf(wb.height, existing.height).coerceAtLeast(8)
                    overlapsX && abs(wb.centerY - existing.centerY) >= minBoxH * 0.40
                }
                if (hasSameXStacked) return@lastOrNull false

                val avgCy = line.map { it.centerY }.average()
                val avgH = line.map { it.height }.average().coerceAtLeast(10.0)
                abs(wb.centerY - avgCy) <= (minOf(avgH, wb.height.toDouble()) * 0.55).coerceAtLeast(8.0)
            }
            if (match != null) {
                match.add(wb)
            } else {
                subLines.add(mutableListOf(wb))
            }
        }
        return subLines.map { line -> line.sortedBy { it.left } }
    }

    /**
     * Finds the Navy table header row (supporting both 5-column and 7-column layouts,
     * including 2-line wrapped headers like "माल का\nविवरण" / "लोडिंग\nस्थान" / "अनलोडिंग\nस्थान").
     * Returns Pair(columnsWithBoundaries, firstDataRowIndex) or null if no table header found.
     */
    private fun detectTableHeader(rows: List<List<OcrWordBox>>): Pair<List<DetectedColumn>, Int>? {
        for (rIdx in rows.indices.take(10)) {
            val row = rows[rIdx]
            val rowCols = extractHeaderColumnsFromBoxes(row)
            if (rowCols.size >= 3) {
                // Check if next row is a wrapped second line of the table header (no dates/large amounts)
                var nextIdx = rIdx + 1
                var combinedBoxes = row.toMutableList()
                if (nextIdx < rows.size) {
                    val nextRow = rows[nextIdx]
                    val nextText = normalizeIndicDigits(nextRow.joinToString(" ") { it.text })
                    val nextCompact = compactForKeywordMatch(nextText.lowercase(Locale.US))
                    val looksLikeHeaderCont = extractDateIso(nextText) == null &&
                        !GENERIC_MULT_REGEX.containsMatchIn(nextText) &&
                        extractMultiPartySectionHeader(nextText, nextCompact, nextText.lowercase(Locale.US)) == null &&
                        (nextCompact.contains("विवरण") || nextCompact.contains("स्थान") ||
                            nextCompact.contains("(₹)") || nextCompact.contains("राशि") ||
                            nextCompact.contains("भाव") || nextCompact.contains("rate") ||
                            nextCompact.contains("quantity"))
                    if (looksLikeHeaderCont) {
                        combinedBoxes.addAll(nextRow)
                        nextIdx++
                    }
                }
                val finalCols = buildColumnBoundaries(extractHeaderColumnsFromBoxes(combinedBoxes))
                if (finalCols.size >= 3) {
                    return finalCols to nextIdx
                }
            }
        }
        return null
    }

    private fun extractHeaderColumnsFromBoxes(boxes: List<OcrWordBox>): List<DetectedColumn> {
        val grouped = mutableMapOf<LedgerColType, MutableList<OcrWordBox>>()

        // First sort by X so consecutive words of the same header cell can be classified accurately
        val sorted = boxes.sortedBy { it.left }
        val hasCombinedMult = sorted.any { it.text.trim() in setOf("×", "x", "X", "*") }
        val hasSeparateQtyHeader = sorted.any { wb ->
            val k = compactForKeywordMatch(normalizeIndicDigits(wb.text).lowercase(Locale.US))
            k.contains("मात्रा") || k == "त्रा" || k.contains("quantity") || k == "qty"
        }

        sorted.forEachIndexed { idx, wb ->
            val t = compactForKeywordMatch(normalizeIndicDigits(wb.text).lowercase(Locale.US))
            val nextTok = sorted.getOrNull(idx + 1)?.let {
                compactForKeywordMatch(normalizeIndicDigits(it.text).lowercase(Locale.US))
            }.orEmpty()
            val nextGap = sorted.getOrNull(idx + 1)?.let { it.left - wb.right } ?: Int.MAX_VALUE

            val type = when {
                t.contains("दिनांक") || t.contains("तारीख") || t == "date" ||
                    t == "दि" || t == "नां" || t == "ता" || t == "री" ||
                    ((t == "क" || t == "ख") && grouped.containsKey(LedgerColType.DATE)) ->
                    LedgerColType.DATE
                t.contains("अनलोडिंग") || t.contains("unloading") || t.contains("अनल") ->
                    LedgerColType.UNLOADING
                t.contains("लोडिंग") || t.contains("loading") || t.contains("लोडि") ->
                    LedgerColType.LOADING
                t.contains("मात्रा") || t == "त्रा" || t.contains("quantity") || t == "qty" ||
                    (t == "मा" && (nextTok == "त्रा" || nextTok.contains("quantity")) && nextGap < 50) ->
                    LedgerColType.QUANTITY
                t.contains("माल") || t.contains("item") || t.contains("material") || t == "मा" ||
                    (t == "ल" && grouped.containsKey(LedgerColType.MATERIAL)) ->
                    LedgerColType.MATERIAL
                (t.contains("भाव") || t.contains("rate") || t == "भा" || (t == "व" && grouped.containsKey(LedgerColType.RATE))) &&
                    (hasSeparateQtyHeader || !hasCombinedMult) && !grouped.containsKey(LedgerColType.WEIGHT_RATE) ->
                    LedgerColType.RATE
                t.contains("वजन") || t.contains("भाव") || t.contains("weight") || t.contains("rate") ||
                    t == "×" || t == "x" || t == "भा" || (t == "व" && grouped.containsKey(LedgerColType.WEIGHT_RATE)) ->
                    LedgerColType.WEIGHT_RATE
                t.contains("जमा") || t.contains("माध्यम") || t.contains("payment") || t.contains("paid") || t.contains("received") ->
                    LedgerColType.PAYMENT
                t.contains("कुल") || t.contains("राशि") || t.contains("amount") || t == "रा" ||
                    (t == "शि" && (grouped.containsKey(LedgerColType.AMOUNT) || grouped.containsKey(LedgerColType.PAYMENT))) -> {
                    // "राशि" appears in BOTH "कुल राशि (₹)" and "जमा विवरण (माध्यम एवं राशि)" — disambiguate by X position!
                    val existingPayment = grouped[LedgerColType.PAYMENT]?.minOfOrNull { it.left }
                    if (existingPayment != null && wb.left >= existingPayment - 10) {
                        LedgerColType.PAYMENT
                    } else {
                        LedgerColType.AMOUNT
                    }
                }
                else -> null
            }
            if (type != null) {
                grouped.getOrPut(type) { mutableListOf() }.add(wb)
            }
        }

        // Attach companion header words ("का", "प्रकार", "विवरण", "स्थान", "एवं", "(₹)", "शेष", "/") to nearest header column by X
        sorted.forEach { wb ->
            val t = compactForKeywordMatch(normalizeIndicDigits(wb.text).lowercase(Locale.US))
            val isCompanion = t == "का" || t == "विवरण" || t == "वि" || t == "वरण" ||
                t == "स्थान" || t == "एवं" || t == "(माध्यम" || t == "प्रकार" || t == "प्रका" ||
                t == "र" || t == "(₹)" || t == "₹" || t == "शेष" || t == "/"
            if (isCompanion) {
                val nearest = grouped.entries.minByOrNull { (_, list) ->
                    val colCenter = (list.minOf { it.left } + list.maxOf { it.right }) / 2
                    abs(wb.centerX - colCenter)
                }
                if (nearest != null) {
                    val colCenter = (nearest.value.minOf { it.left } + nearest.value.maxOf { it.right }) / 2
                    if (abs(wb.centerX - colCenter) < 160) {
                        nearest.value.add(wb)
                    }
                }
            }
        }

        return grouped.map { (type, list) ->
            DetectedColumn(
                type = type,
                minLeft = list.minOf { it.left },
                maxRight = list.maxOf { it.right }
            )
        }.sortedBy { it.minLeft }
    }

    private fun buildColumnBoundaries(rawCols: List<DetectedColumn>): List<DetectedColumn> {
        if (rawCols.isEmpty()) return emptyList()
        val sorted = rawCols.sortedBy { it.minLeft }
        return sorted.mapIndexed { idx, col ->
            val start = if (idx == 0) {
                Int.MIN_VALUE
            } else {
                val prev = sorted[idx - 1]
                computeSplitX(prev, col)
            }
            val end = if (idx == sorted.lastIndex) {
                Int.MAX_VALUE
            } else {
                val next = sorted[idx + 1]
                computeSplitX(col, next)
            }
            col.copy(boundStart = start, boundEnd = end)
        }
    }

    private fun computeSplitX(leftCol: DetectedColumn, rightCol: DetectedColumn): Int {
        // AMOUNT column ("कुल राशि (₹)") is right-aligned under its header right edge, while PAYMENT
        // column ("जमा विवरण (₹)") may be either left-aligned OR right-aligned (so its content like
        // "14,000 UPI + 16,500 Cash" can extend far left of a right-aligned header!).
        return if (rightCol.minLeft > leftCol.maxRight) {
            if (leftCol.type == LedgerColType.AMOUNT && rightCol.type == LedgerColType.PAYMENT) {
                val gap = rightCol.minLeft - leftCol.maxRight
                leftCol.maxRight + minOf(18, (gap * 0.30).toInt()).coerceAtLeast(6)
            } else {
                (leftCol.maxRight + rightCol.minLeft) / 2
            }
        } else {
            val lc = (leftCol.minLeft + leftCol.maxRight) / 2
            val rc = (rightCol.minLeft + rightCol.maxRight) / 2
            (lc + rc) / 2
        }
    }

    private fun findColumnForBox(wb: OcrWordBox, columns: List<DetectedColumn>): DetectedColumn {
        val x = wb.centerX
        columns.firstOrNull { x >= it.boundStart && x < it.boundEnd }?.let { return it }
        return columns.minByOrNull { col ->
            val c = (col.minLeft + col.maxRight) / 2
            abs(x - c)
        } ?: columns.first()
    }

    private fun cleanLocationCell(raw: String): String {
        val cleaned = raw.trim('-', '—', '–', '|', ' ', ':', '.')
        return if (cleaned.length >= 2 && cleaned.any { it.isLetter() }) cleaned.take(60) else ""
    }

    private fun parseWeightAndRateCell(cell: String): Pair<Double, Double> {
        if (cell.isBlank()) return 0.0 to 0.0
        // Strip parenthetical side notes like "(नीचे 750 अंकित)" or unclosed "(नीचे 750"
        val cleaned = cell
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\(.*$"), " ")
            .trim()

        val multMatch = TON_RATE_REGEX.find(cleaned) ?: GENERIC_MULT_REGEX.find(cleaned)
        if (multMatch != null) {
            val tons = multMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            val rate = multMatch.groupValues[2].toDoubleOrNull() ?: 0.0
            if (tons > 0.0 && tons <= 250.0 && rate >= 10.0) {
                return tons to rate
            }
        }

        // Fallback: if ML Kit dropped the "×" glyph inside the Weight×Rate column (e.g. "44.710 700")
        val nums = Regex("\\d+(?:\\.\\d{1,3})?").findAll(cleaned)
            .mapNotNull { it.value.toDoubleOrNull() }
            .toList()
        if (nums.size >= 2) {
            val tons = nums[0]
            val rate = nums[1]
            if (tons in 0.5..250.0 && rate in 50.0..20000.0) {
                return tons to rate
            }
        }
        return 0.0 to 0.0
    }

    private fun extractAllRupeeCellAmounts(cell: String, minAmount: Double = 1.0): List<Double> {
        if (cell.isBlank()) return emptyList()
        val cleaned = cell
            .replace("₹", " ")
            .replace("र", " ")
            .replace(Regex("(?i)rs\\.?|inr"), " ")
            .trim()
        return AMOUNT_TOKEN_REGEX.findAll(cleaned)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it >= minAmount && it <= 50_000_000.0 }
            .toList()
    }

    private fun parseQuantityCell(cell: String): Double {
        if (cell.isBlank()) return 0.0
        val cleaned = cell.replace(",", "").trim()
        val match = Regex("(\\d+(?:\\.\\d{1,3})?)").find(cleaned) ?: return 0.0
        val v = match.groupValues[1].toDoubleOrNull() ?: 0.0
        return if (v in 0.1..5000.0) v else 0.0
    }

    private fun parseRupeeCellAmount(cell: String, minAmount: Double = 10.0): Double {
        return extractAllRupeeCellAmounts(cell, minAmount).lastOrNull() ?: 0.0
    }

    private fun isPureBalanceText(text: String): Boolean {
        val cleaned = BALANCE_TAIL_REGEX.replace(text, "").trim(' ', '|', '-', '—', ':')
        return cleaned.isBlank()
    }

    private fun parsePaymentCell(
        cell: String,
        carriedMode: String? = null,
        carriedLabel: String? = null
    ): List<Triple<String, String, Double>> {
        val withoutPhones = PHONE_LIKE_REGEX.replace(cell, " ").trim()
        if (withoutPhones.isBlank()) return emptyList()

        // Strip any "शेष: 8,665" / "बकाया: 29,160" / "Balance: ..." tail so remaining due is NEVER saved as a payment!
        val withoutBalance = BALANCE_TAIL_REGEX.replace(withoutPhones, "").trim(' ', '|', '-', '—', ':')
        if (withoutBalance.isBlank()) return emptyList()

        // Split compound cells like "जमा: 25,000 Cash + 15,700 UPI" or "14,000 UPI + 16,500 Cash" into
        // clean independent chunks so a label-first regex can NEVER cross '+' and steal the 2nd amount!
        val chunks = PAYMENT_COMPOUND_SPLIT_REGEX.split(withoutBalance)
            .map { it.trim() }
            .filter { it.isNotBlank() && !isPureBalanceText(it) }

        val results = mutableListOf<Triple<String, String, Double>>()
        chunks.forEach { chunk ->
            val normalizedChunk = if (PAYMENT_MODE_LABEL_REGEX.containsMatchIn(chunk)) {
                LEADING_JAMA_PREFIX_REGEX.replace(chunk, "").trim()
            } else {
                chunk
            }
            val chunkRes = parseSinglePaymentChunk(normalizedChunk, carriedMode, carriedLabel)
            results += chunkRes
        }
        if (results.isNotEmpty()) return results

        // Ultimate fallback if compound split produced nothing
        val normalizedWhole = if (PAYMENT_MODE_LABEL_REGEX.containsMatchIn(withoutBalance)) {
            LEADING_JAMA_PREFIX_REGEX.replace(withoutBalance, "").trim()
        } else {
            withoutBalance
        }
        return parseSinglePaymentChunk(normalizedWhole, carriedMode, carriedLabel)
    }

    private fun parseSinglePaymentChunk(
        chunk: String,
        carriedMode: String?,
        carriedLabel: String?
    ): List<Triple<String, String, Double>> {
        val results = mutableListOf<Triple<String, String, Double>>()
        val amountFirstMatches = AMOUNT_FIRST_PAYMENT_REGEX.findAll(chunk).toList()
        val labelFirstMatches = PAYMENT_SEGMENT_REGEX.findAll(chunk).toList()

        // Guard against scrambled multi-line cells like "PhonePe Cash (नकद) ₹ 14,000 ₹ 16,500"
        // where labels appear grouped before amounts so regex only catches 1 pair instead of both!
        val modeLabels = PAYMENT_MODE_LABEL_REGEX.findAll(chunk).map { it.groupValues[1].trim() }.toList()
        val allAmounts = extractAllRupeeCellAmounts(chunk, minAmount = 1.0)
        val bestDirectCount = maxOf(amountFirstMatches.size, labelFirstMatches.size)
        if (modeLabels.size >= 2 && allAmounts.size >= 2 && bestDirectCount < minOf(modeLabels.size, allAmounts.size)) {
            val pairCount = minOf(modeLabels.size, allAmounts.size)
            for (i in 0 until pairCount) {
                val rawLabel = modeLabels[i]
                val amt = allAmounts[i]
                if (amt >= 1.0) {
                    val mode = resolvePaymentMode(rawLabel)
                    results += Triple(mode, cleanPaymentNote(rawLabel, mode), amt)
                }
            }
            if (results.isNotEmpty()) return results
        }

        // Prefer whichever orientation ("14,000 UPI" vs "PhonePe ₹ 14,000") yields more matches
        // (on tie, prefer whichever match starts earlier in the chunk).
        val useAmountFirst = when {
            amountFirstMatches.isEmpty() -> false
            labelFirstMatches.isEmpty() -> true
            amountFirstMatches.size > labelFirstMatches.size -> true
            labelFirstMatches.size > amountFirstMatches.size -> false
            else -> amountFirstMatches.first().range.first <= labelFirstMatches.first().range.first
        }

        if (useAmountFirst) {
            amountFirstMatches.forEach { pm ->
                val amt = pm.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0
                val rawLabel = pm.groupValues[2].trim()
                if (amt >= 1.0) {
                    val mode = resolvePaymentMode(rawLabel)
                    results += Triple(mode, cleanPaymentNote(rawLabel, mode), amt)
                }
            }
            if (results.isNotEmpty()) return results
        } else if (labelFirstMatches.isNotEmpty()) {
            labelFirstMatches.forEach { pm ->
                val rawLabel = pm.groupValues[1].trim()
                val amt = pm.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0
                if (amt >= 1.0) {
                    val mode = resolvePaymentMode(rawLabel)
                    results += Triple(mode, cleanPaymentNote(rawLabel, mode), amt)
                }
            }
            if (results.isNotEmpty()) return results
        }

        // Fallback when payment column has mode text + garbled symbol + amount (e.g. "Cash (नकद) ₹ 16,500" or "PhonePe ₹ 7" or carried mode)
        val amt = parseRupeeCellAmount(chunk, minAmount = 1.0)
        if (amt >= 1.0) {
            val hasExplicitMode = PAYMENT_KEYWORDS.any { chunk.lowercase(Locale.US).contains(it) }
            val mode = if (hasExplicitMode) resolvePaymentMode(chunk) else (carriedMode ?: resolvePaymentMode(chunk))
            val label = if (hasExplicitMode) cleanPaymentNote(chunk, mode) else (carriedLabel ?: cleanPaymentNote(chunk, mode))
            results += Triple(mode, label, amt)
        }
        return results
    }

    private fun groupWordBoxesIntoLines(boxes: List<OcrWordBox>): List<String> {
        return clusterBoxesIntoRows(boxes)
            .map { row -> row.joinToString(" ") { it.text }.trim() }
            .filter { it.isNotBlank() }
    }

    private fun splitTypedText(typedText: String): List<String> {
        return typedText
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
    }

    // -------------------------------------------------------------------------
    // LINE-BASED FALLBACK PARSER (Handwritten Registers / Shorthand / Text)
    // -------------------------------------------------------------------------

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

        rawLines.forEach { line ->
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

        rawLines.forEachIndexed { idx, originalLine ->
            val line = normalizeIndicDigits(originalLine).trim()
            if (line.isBlank()) return@forEachIndexed
            val lower = line.lowercase(Locale.US)
            val compact = compactForKeywordMatch(lower)

            if (isTableHeaderOrFooterLine(compact, lower)) {
                return@forEachIndexed
            }

            if (isFooterSummaryStart(compact)) {
                inFooterSummaryZone = true
                if (compact.contains("कुलजमा") && fallbackTotalJama == null) {
                    val amt = extractPrimaryAmount(PHONE_LIKE_REGEX.replace(line, " "))
                    if (amt > 0.0) fallbackTotalJama = amt to line
                }
                return@forEachIndexed
            }

            if (isSummaryOrSubtotalLine(compact)) {
                if (compact.contains("कुलजमा") && fallbackTotalJama == null) {
                    val jamaAfter = Regex("कुल\\s*ज\\s*मा\\s*[:\\-]?\\s*(?:₹|rs\\.?)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
                        ?: extractPrimaryAmount(PHONE_LIKE_REGEX.replace(line, " "))
                    if (jamaAfter > 0.0) fallbackTotalJama = jamaAfter to line
                }
                return@forEachIndexed
            }

            if (inFooterSummaryZone) {
                val looksLikeFreshPageTrip = extractDateIso(line) != null && GENERIC_MULT_REGEX.containsMatchIn(line)
                if (!looksLikeFreshPageTrip) {
                    return@forEachIndexed
                } else {
                    inFooterSummaryZone = false
                }
            }

            val dateOnLine = extractDateIso(line)
            if (dateOnLine != null) activeDate = dateOnLine
            val lineMaterial = detectMaterial(line)
            if (lineMaterial.isNotBlank()) activeMaterial = lineMaterial

            val withoutPhones = PHONE_LIKE_REGEX.replace(line, " ")

            val tonRateMatch = TON_RATE_REGEX.find(withoutPhones)
                ?: GENERIC_MULT_REGEX.find(withoutPhones)

            if (tonRateMatch != null) {
                val tons = tonRateMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val rate = tonRateMatch.groupValues[2].toDoubleOrNull() ?: 0.0
                if (tons > 0.0 && tons <= 250.0 && rate >= 10.0) {
                    var tripOnlySegment = withoutPhones
                    var extractedInlineCount = 0

                    // 1) Extract amount-first payments like "14,000 UPI + 16,500 Cash" first
                    val amtFirstMatches = AMOUNT_FIRST_PAYMENT_REGEX.findAll(tripOnlySegment).toList()
                    amtFirstMatches.forEachIndexed { pIdx, pm ->
                        val payAmt = pm.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0
                        val labelRaw = pm.groupValues[2].trim()
                        if (payAmt > 0.0) {
                            val mode = resolvePaymentMode(labelRaw)
                            paymentList += ScannedPaymentDraft(
                                id = "ocr_pay_af_${idx}_${pIdx}_$nowMs",
                                partyName = detectedParty.ifBlank { "Old Hisab Party" },
                                amount = payAmt,
                                mode = mode,
                                dateIso = activeDate,
                                note = cleanPaymentNote(labelRaw, mode),
                                rawLine = pm.value.trim().take(120),
                                selected = true
                            )
                            extractedInlineCount++
                        }
                        tripOnlySegment = tripOnlySegment.replace(pm.value, " ")
                    }

                    // 2) Extract label-first payments like "PhonePe ₹ 14,000" from the remaining text
                    val paymentMatches = PAYMENT_SEGMENT_REGEX.findAll(tripOnlySegment).toList()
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
                            extractedInlineCount++
                        }
                        tripOnlySegment = tripOnlySegment.replace(pm.value, " ")
                    }

                    val computed = (tons * rate).roundToLong().toDouble()
                    val afterMult = tripOnlySegment.substring(
                        (tonRateMatch.range.last + 1).coerceAtMost(tripOnlySegment.length)
                    )
                    val explicitTotal = findMatchingTripTotal(afterMult, computed)
                    val finalAmt = explicitTotal ?: computed

                    val tripLower = tripOnlySegment.lowercase(Locale.US)
                    val colType = if (extractedInlineCount == 0 &&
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
                        loadingLocation = "",
                        unloadingLocation = "",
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

            // Standalone payment line — supports BOTH "14,000 UPI + 16,500 Cash" AND "PhonePe ₹ 14,000"
            val parsedStandalonePayments = parsePaymentCell(withoutPhones)
            if (parsedStandalonePayments.isNotEmpty() && PAYMENT_KEYWORDS.any { lower.contains(it) }) {
                parsedStandalonePayments.forEachIndexed { pIdx, (mode, noteLabel, payAmt) ->
                    paymentList += ScannedPaymentDraft(
                        id = "ocr_pay_${idx}_${pIdx}_$nowMs",
                        partyName = detectedParty.ifBlank { "Old Hisab Party" },
                        amount = payAmt,
                        mode = mode,
                        dateIso = activeDate,
                        note = noteLabel,
                        rawLine = originalLine.take(120),
                        selected = true
                    )
                }
                return@forEachIndexed
            }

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
                        loadingLocation = "",
                        unloadingLocation = "",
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

        val sortedBhada = bhadaList.sortedBy { it.dateIso }
        val sortedPayments = paymentList.sortedBy { it.dateIso }
        val finalRate = sortedBhada.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
        val totalFound = sortedBhada.size + sortedPayments.size + expenseList.size

        val summaryNote = when {
            totalFound > 0 -> {
                val modeTag = if (hadBitmap) "ऑन-डिवाइस OCR रीडर" else "क्विक टेक्स्ट रीडर"
                val partyPrefix = if (detectedParty.isNotBlank()) "$detectedParty • " else ""
                "$partyPrefix$modeTag: ${sortedBhada.size} ट्रिप/बिल, ${sortedPayments.size} जमा, ${expenseList.size} खर्चे मिले — नीचे क्रम से देखें और कुछ गलत हो तो एडिट करें।"
            }
            rawLines.isNotEmpty() -> {
                val preview = rawLines.take(3).joinToString(" | ").take(120)
                "पन्ने पर यह टेक्स्ट पढ़ा गया: \"$preview\" — स्पष्ट रकम नहीं मिली, 'सीधे बिल लिखें' टैब से तुरंत सेव करें।"
            }
            else -> ""
        }

        return AiPageScanResult(
            entries = expenseList,
            bhadaEntries = sortedBhada,
            paymentsReceived = sortedPayments,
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
            compact.contains("कुलमाल") ||
            compact.contains("कुलजमा") ||
            compact.contains("एडवांसजमा") ||
            compact.contains("advancejama") ||
            compact.contains("बकायाराशि") ||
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
        val cleaned = afterMult.replace(Regex("\\([^)]*\\)"), " ")
        val candidates = AMOUNT_TOKEN_REGEX.findAll(cleaned)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it >= 50.0 }
            .toList()
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { cand ->
            val diffRatio = abs(cand - computed) / computed.coerceAtLeast(1.0)
            diffRatio <= 0.20
        }
    }

    private fun extractStatementPartyHeader(line: String): String? {
        val compact = compactForKeywordMatch(line)
        val hasHindiHeader = compact.contains("खाताविवरण") ||
            compact.contains("खाताविबरण") ||
            compact.contains("खाताविवरन") ||
            compact.contains("खालाविवरण") ||
            (compact.contains("खाता") && compact.contains("विवरण"))
        val hasEnglishHeader = compact.lowercase(Locale.US).contains("ledger")
        if (!hasHindiHeader && !hasEnglishHeader) return null

        // 1) Try splitting on any dash / colon / underscore / pipe separator ("खाता विवरण — राकेश" or "राकेश — खाता विवरण")
        val parts = line.split(Regex("[—–\\-:_=|~]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val candidateFromSplit = if (parts.size >= 2) {
            parts.firstOrNull { part ->
                val cp = compactForKeywordMatch(part).lowercase(Locale.US)
                !cp.contains("खाता") &&
                    !cp.contains("विवरण") &&
                    !cp.contains("विबरण") &&
                    !cp.contains("ledger") &&
                    !cp.contains("statement") &&
                    !Regex("page\\d+of\\d+").containsMatchIn(cp)
            }
        } else null

        // 2) Fallback when OCR drops the em-dash completely or inserts spaces inside Devanagari syllables
        // (e.g. "खा ता वि वरण रा केश" or "खाता विवरण राकेश" or "राकेश खाता विवरण Page 1 of 1")
        val rawCandidate = candidateFromSplit ?: line
            .replace(Regex("खा\\s*ता\\s*वि\\s*[वब]\\s*र\\s*[णन]?", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("खा\\s*ला\\s*वि\\s*[वब]\\s*र\\s*[णन]?", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("(?i)party\\s*ledger|ledger|statement"), " ")
            .replace(Regex("[—–\\-:_=|~]+"), " ")
            .trim()

        val withoutPage = rawCandidate
            .replace(Regex("Page\\s*\\d+\\s*of\\s*\\d+.*", RegexOption.IGNORE_CASE), "")
            .trim()
        return cleanDevanagariOcrName(withoutPage).take(50).takeIf { it.length >= 2 && it.any { c -> c.isLetter() } }
    }

    /**
     * Detects numbered party section subheaders inside multi-party PDF statements, e.g.:
     * "1. नरेन्द्र नीमराणा", "2. आरीफ खान", "3. मनोज", "4. सन्नी यादव", "6. नरेश मुसनौता", "7. महिपाल"
     */
    private fun extractMultiPartySectionHeader(
        normalizedRow: String,
        compactRow: String,
        lowerRow: String
    ): String? {
        if (extractDateIso(normalizedRow) != null) return null
        if (isSummaryOrSubtotalLine(compactRow) || isFooterSummaryStart(compactRow)) return null
        if (PAYMENT_KEYWORDS.any { lowerRow.contains(it) }) return null
        if (lowerRow.contains("शेष") || lowerRow.contains("जमा")) return null

        val m = NUMBERED_PARTY_HEADER_REGEX.find(normalizedRow) ?: return null
        val rest = m.groupValues[2].trim()
        if (rest.length < 2 || rest.length > 55) return null
        // Must not be a numeric / code expense / material-only row
        if (Regex("\\d{3,}").containsMatchIn(rest)) return null
        if (detectMaterial(rest).isNotBlank()) return null
        if (!rest.any { it.isLetter() }) return null

        return cleanDevanagariOcrName(rest).take(50).takeIf { it.length >= 2 }
    }

    private fun cleanDevanagariOcrName(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s{2,}"), " ")
        val tokens = trimmed.split(" ").filter { it.isNotBlank() }
        if (tokens.size <= 1) return trimmed

        // Single-word heavily broken Devanagari (e.g. "रा केश" -> "राकेश")
        if (tokens.size in 2..3 &&
            tokens.all { tok -> tok.any { it in '\u0900'..'\u097F' } } &&
            (tokens.any { it.length <= 2 } && tokens.map { it.length }.average() <= 2.6)
        ) {
            return tokens.joinToString("")
        }

        // Multi-word Hindi PDF OCR syllable rejoin (e.g. "नरेन्द्र नी मरा णा" -> "नरेन्द्र नीमराणा",
        // "आरी फ खा न" -> "आरीफ खान", "सन्नी या दव" -> "सन्नी यादव", "नरेश मुसनौ ता" -> "नरेश मुसनौता",
        // "महि पा ल" -> "महिपाल"): PDF font glyph breaks occur right after Devanagari vowel matras.
        val matras = setOf('ा', 'ि', 'ी', 'ु', 'ू', 'े', 'ै', 'ो', 'ौ', 'ृ', 'ॅ', 'ॉ', 'ं', 'ँ')
        val out = mutableListOf<String>()
        tokens.forEachIndexed { idx, tok ->
            val isDevanagari = tok.any { it in '\u0900'..'\u097F' }
            if (out.isNotEmpty() && isDevanagari && out.last().any { it in '\u0900'..'\u097F' }) {
                val prev = out.last()
                val prevEndsWithMatra = prev.last() in matras
                val tokEndsWithMatra = tok.last() in matras
                val tokHasMatra = tok.any { it in matras }
                val nextTok = tokens.getOrNull(idx + 1)
                val nextIsConsonantTail = nextTok != null &&
                    nextTok.any { it in '\u0900'..'\u097F' } &&
                    nextTok.none { it in matras } &&
                    nextTok.length <= 2
                val tokStartsNextWord = tokEndsWithMatra && nextIsConsonantTail && prev.length >= 4
                val shouldMerge = !tokStartsNextWord && (
                    (prevEndsWithMatra && !tokHasMatra && tok.length <= 2) ||
                        (prevEndsWithMatra && tok.length <= 2) ||
                        (prevEndsWithMatra && prev.length <= 3 && tok.length <= 3)
                    )
                if (shouldMerge) {
                    out[out.lastIndex] = prev + tok
                } else {
                    out.add(tok)
                }
            } else {
                out.add(tok)
            }
        }
        return out.joinToString(" ")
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
            Regex("\\b20\\s*\\+\\s*10\\s*mm\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> "20 + 10 mm"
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
