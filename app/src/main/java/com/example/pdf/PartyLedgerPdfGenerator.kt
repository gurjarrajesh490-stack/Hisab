package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.MaterialTypes
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Generates a crisp, shareable Hindi Party Ledger Statement PDF ("खाता विवरण — <Party>")
 * matching the clean 5-column tabular statement format:
 * दिनांक | माल का विवरण | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि)
 * with color-coded PhonePe/UPI & Cash (नकद) entries, automatic date grouping,
 * bottom 3-column summary box, and page footer.
 */
object PartyLedgerPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val MARGIN_TOP = 38f
    private const val FOOTER_Y = PAGE_HEIGHT - 28f
    private const val BODY_BOTTOM_LIMIT = PAGE_HEIGHT - 54f
    private const val TABLE_WIDTH = PAGE_WIDTH - 2 * MARGIN_X // 523f

    // 5 Column widths summing to 523f
    private const val COL_DATE_W = 68f
    private const val COL_MATERIAL_W = 104f
    private const val COL_WEIGHT_RATE_W = 108f
    private const val COL_AMOUNT_W = 76f
    private const val COL_PAYMENT_W = TABLE_WIDTH - (COL_DATE_W + COL_MATERIAL_W + COL_WEIGHT_RATE_W + COL_AMOUNT_W) // 167f

    private const val TABLE_HEADER_H = 26f
    private const val SUMMARY_BOX_H = 54f

    private data class LedgerPaymentItem(
        val dateIso: String,
        val modeCategory: String, // "UPI", "CASH", "BANK"
        val displayLabel: String, // "PhonePe", "Cash (नकद)", "Bank"
        val amount: Double
    )

    private data class LedgerSupplyItem(
        val dateIso: String,
        val materialLabel: String,
        val weightRateLabel: String,
        val amount: Double
    )

    private data class TableRowData(
        val dateText: String,
        val isFirstRowOfDateGroup: Boolean,
        val materialText: String,
        val weightRateText: String,
        val amountText: String,
        val payments: List<LedgerPaymentItem>,
        val rowHeight: Float
    )

    suspend fun generateAndGetUri(
        context: Context,
        firmName: String,
        partyName: String,
        supplierId: String = "",
        supplierEmail: String = "",
        allBhadaEntries: List<BhadaEntry>,
        allSupplierEntries: List<SupplierEntry>
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val cleanParty = partyName.trim().ifBlank { "पार्टी" }
        val doc = PdfDocument()
        try {
            // 1. Collect matching Trips/Bhada and Supplier Entries for this Party
            val matchedBhada = allBhadaEntries
                .filter { b ->
                    val idMatch = supplierId.isNotBlank() && b.supplierId.equals(supplierId, ignoreCase = true)
                    val nameMatch = cleanParty.length >= 2 && (
                        b.partyName.trim().equals(cleanParty, ignoreCase = true) ||
                            b.supplierName.trim().equals(cleanParty, ignoreCase = true) ||
                            (cleanParty.length >= 3 && (
                                b.partyName.contains(cleanParty, ignoreCase = true) ||
                                    b.supplierName.contains(cleanParty, ignoreCase = true)
                                ))
                        )
                    idMatch || nameMatch
                }
                .sortedWith(compareBy<BhadaEntry> { it.dateIso }.thenBy { it.dateMillis })

            val matchedSupplier = allSupplierEntries
                .filter { se ->
                    val validStatus = se.status == SupplierEntryStatus.APPROVED || se.status == SupplierEntryStatus.EDITED
                    if (!validStatus) return@filter false
                    val emailMatch = supplierEmail.isNotBlank() && se.supplierEmail.equals(supplierEmail, ignoreCase = true)
                    val nameMatch = cleanParty.length >= 2 && (
                        se.supplierName.trim().equals(cleanParty, ignoreCase = true) ||
                            (cleanParty.length >= 3 && se.supplierName.contains(cleanParty, ignoreCase = true))
                        )
                    emailMatch || nameMatch
                }
                .sortedWith(compareBy<SupplierEntry> { it.dateIso }.thenBy { it.dateMillis })

            val supplyItems = mutableListOf<LedgerSupplyItem>()
            matchedBhada.forEach { b ->
                val matHindi = materialToHindiLabel(b.materialType)
                    .ifBlank { b.routeNote.replace("[पुराना हिसाब]", "").trim().take(28) }
                    .ifBlank { "माल / ट्रिप" }
                val wtRate = if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                    "${formatTons(b.weightTons)} × ${formatRate(b.ratePerTon)}"
                } else {
                    b.truckNumber.ifBlank { "फिक्स्ड भाड़ा" }
                }
                supplyItems += LedgerSupplyItem(
                    dateIso = b.dateIso.ifBlank { DateUtils.todayIso() },
                    materialLabel = matHindi,
                    weightRateLabel = wtRate,
                    amount = b.amount
                )
            }
            matchedSupplier
                .filter { it.entryType == SupplierEntryTypes.BILL }
                .forEach { bill ->
                    supplyItems += LedgerSupplyItem(
                        dateIso = bill.dateIso.ifBlank { DateUtils.todayIso() },
                        materialLabel = bill.itemTitle.ifBlank { "बिल / माल" }.take(28),
                        weightRateLabel = bill.billNumber.takeIf { it.isNotBlank() }?.let { "बिल #$it" } ?: "पार्टी बिल",
                        amount = bill.amount
                    )
                }

            val paymentItems = matchedSupplier
                .filter { it.entryType == SupplierEntryTypes.PAYMENT }
                .map { p ->
                    val combined = "${p.itemTitle} ${p.note}".lowercase(Locale.US)
                    val (cat, label) = when {
                        combined.contains("phonepe") || combined.contains("phone pe") -> "UPI" to "PhonePe"
                        combined.contains("gpay") || combined.contains("google pay") -> "UPI" to "GPay"
                        combined.contains("paytm") -> "UPI" to "Paytm"
                        combined.contains("upi") -> "UPI" to "PhonePe / UPI"
                        combined.contains("bank") || combined.contains("rtgs") || combined.contains("neft") || combined.contains("imps") || combined.contains("बैंक") ->
                            "BANK" to "Bank"
                        else -> "CASH" to "Cash (नकद)"
                    }
                    LedgerPaymentItem(
                        dateIso = p.dateIso.ifBlank { DateUtils.todayIso() },
                        modeCategory = cat,
                        displayLabel = label,
                        amount = p.amount
                    )
                }

            // 2. Group by date & pair trips with payments just like the reference statement
            val allDates = (supplyItems.map { it.dateIso } + paymentItems.map { it.dateIso })
                .distinct()
                .sorted()

            val bodyTextPaint = TextPaint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.2f
                isAntiAlias = true
            }

            val rows = mutableListOf<TableRowData>()
            for (dateIso in allDates) {
                val dateSupplies = supplyItems.filter { it.dateIso == dateIso }
                val datePayments = paymentItems.filter { it.dateIso == dateIso }
                val dateDisplay = formatStatementDate(dateIso)

                if (dateSupplies.isEmpty()) {
                    val h = computeRowHeight(bodyTextPaint, "—", "—", datePayments.size)
                    rows += TableRowData(
                        dateText = dateDisplay,
                        isFirstRowOfDateGroup = true,
                        materialText = "जमा प्राप्त",
                        weightRateText = "—",
                        amountText = "—",
                        payments = datePayments,
                        rowHeight = h
                    )
                } else {
                    dateSupplies.forEachIndexed { idx, s ->
                        val assignedPayments = when {
                            dateSupplies.size == 1 -> datePayments
                            idx < dateSupplies.lastIndex -> listOfNotNull(datePayments.getOrNull(idx))
                            else -> if (datePayments.size > idx) datePayments.subList(idx, datePayments.size) else emptyList()
                        }
                        val h = computeRowHeight(bodyTextPaint, s.materialLabel, s.weightRateLabel, assignedPayments.size)
                        rows += TableRowData(
                            dateText = if (idx == 0) dateDisplay else "",
                            isFirstRowOfDateGroup = idx == 0,
                            materialText = s.materialLabel,
                            weightRateText = s.weightRateLabel,
                            amountText = formatIndianNumber(s.amount),
                            payments = assignedPayments,
                            rowHeight = h
                        )
                    }
                }
            }

            val totalSupplyAmount = supplyItems.sumOf { it.amount }
            val totalUpiPaid = paymentItems.filter { it.modeCategory == "UPI" }.sumOf { it.amount }
            val totalCashPaid = paymentItems.filter { it.modeCategory == "CASH" }.sumOf { it.amount }
            val totalBankPaid = paymentItems.filter { it.modeCategory == "BANK" }.sumOf { it.amount }
            val totalPaidAmount = totalUpiPaid + totalCashPaid + totalBankPaid
            val balanceAmount = totalSupplyAmount - totalPaidAmount

            // 3. Pre-calculate page chunks so we know exact totalPages for "Page X of Y"
            val firstPageHeaderHeight = 64f
            val pageChunks = mutableListOf<List<TableRowData>>()
            var currentChunk = mutableListOf<TableRowData>()
            var simulatedY = MARGIN_TOP + firstPageHeaderHeight + TABLE_HEADER_H

            rows.forEach { row ->
                if (simulatedY + row.rowHeight > BODY_BOTTOM_LIMIT && currentChunk.isNotEmpty()) {
                    pageChunks += currentChunk
                    currentChunk = mutableListOf()
                    simulatedY = MARGIN_TOP + TABLE_HEADER_H
                }
                currentChunk += row
                simulatedY += row.rowHeight
            }
            pageChunks += currentChunk

            // Check if summary box fits on the last page, else add an extra summary-only page
            val summaryNeedsNewPage = (simulatedY + 14f + SUMMARY_BOX_H) > BODY_BOTTOM_LIMIT
            val totalPages = if (summaryNeedsNewPage) pageChunks.size + 1 else pageChunks.size

            // 4. Prepare Paints matching the Navy + Emerald/Blue statement theme
            val navyColor = Color.parseColor("#1B3B6F")
            val navyFillPaint = Paint().apply { color = navyColor; style = Paint.Style.FILL }
            val navyBorderPaint = Paint().apply { color = navyColor; style = Paint.Style.STROKE; strokeWidth = 1.6f }
            val gridLinePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.7f }
            val groupLinePaint = Paint().apply { color = Color.parseColor("#94A3B8"); style = Paint.Style.STROKE; strokeWidth = 0.9f }
            val dottedPaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                pathEffect = DashPathEffect(floatArrayOf(2f, 2f), 0f)
            }
            val summaryBgPaint = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
            val summaryBorderPaint = Paint().apply { color = Color.parseColor("#94A3B8"); style = Paint.Style.STROKE; strokeWidth = 0.9f }

            val titlePaint = Paint().apply {
                color = navyColor
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#475569")
                textSize = 9.8f
                isAntiAlias = true
            }
            val headerCellPaint = Paint().apply {
                color = Color.WHITE
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val dateBoldPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val amountRightPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.5f
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val paymentAmountPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.2f
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val upiLabelPaint = Paint().apply {
                color = Color.parseColor("#1D4ED8")
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cashLabelPaint = Paint().apply {
                color = Color.parseColor("#15803D")
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bankLabelPaint = Paint().apply {
                color = Color.parseColor("#4338CA")
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 8.5f
                isAntiAlias = true
            }
            val summaryTitlePaint = TextPaint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.0f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val summaryValuePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }

            fun drawTableHeader(canvas: Canvas, topY: Float): Float {
                val x0 = MARGIN_X
                val x1 = x0 + COL_DATE_W
                val x2 = x1 + COL_MATERIAL_W
                val x3 = x2 + COL_WEIGHT_RATE_W
                val x4 = x3 + COL_AMOUNT_W
                val x5 = x0 + TABLE_WIDTH

                canvas.drawRect(x0, topY, x5, topY + TABLE_HEADER_H, navyFillPaint)
                val textY = topY + 16.5f
                canvas.drawText("दिनांक", x0 + 6f, textY, headerCellPaint)
                canvas.drawText("माल का विवरण", x1 + 6f, textY, headerCellPaint)
                canvas.drawText("वजन × भाव", x2 + 6f, textY, headerCellPaint)
                val rightHeader = Paint(headerCellPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("कुल राशि (₹)", x4 - 6f, textY, rightHeader)
                canvas.drawText("जमा विवरण (माध्यम एवं राशि)", x4 + 8f, textY, headerCellPaint)
                return topY + TABLE_HEADER_H
            }

            fun drawFooter(canvas: Canvas, pageIdx: Int) {
                canvas.drawLine(MARGIN_X, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 12f, gridLinePaint)
                canvas.drawText("$cleanParty — खाता विवरण", MARGIN_X, FOOTER_Y, footerPaint)
                val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("Page $pageIdx of $totalPages", PAGE_WIDTH - MARGIN_X, FOOTER_Y, rightFooter)
            }

            fun drawSummaryStrip(canvas: Canvas, topY: Float) {
                val boxLeft = MARGIN_X
                val boxRight = MARGIN_X + TABLE_WIDTH
                val boxBottom = topY + SUMMARY_BOX_H

                canvas.drawRect(boxLeft, topY, boxRight, boxBottom, summaryBgPaint)
                canvas.drawRect(boxLeft, topY, boxRight, boxBottom, summaryBorderPaint)

                val col1W = 148f
                val col2W = 248f
                val col1End = boxLeft + col1W
                val col2End = col1End + col2W

                canvas.drawLine(col1End, topY, col1End, boxBottom, summaryBorderPaint)
                canvas.drawLine(col2End, topY, col2End, boxBottom, summaryBorderPaint)

                // Col 1: कुल माल राशि
                val lastDateText = allDates.lastOrNull()?.let { " (${formatStatementDate(it)} तक)" }.orEmpty()
                drawMultilineText(
                    canvas = canvas,
                    paint = summaryTitlePaint,
                    text = "कुल माल राशि$lastDateText",
                    x = boxLeft + 7f,
                    y = topY + 9f,
                    width = (col1W - 64f).toInt().coerceAtLeast(50)
                )
                canvas.drawText("₹", col1End - 7f, topY + 21f, summaryValuePaint)
                canvas.drawText(formatIndianNumber(totalSupplyAmount), col1End - 7f, topY + 37f, summaryValuePaint)

                // Col 2: कुल जमा with mode breakdown
                val breakdownParts = buildList {
                    if (totalUpiPaid > 0.0) add("PhonePe/UPI: ₹ ${formatIndianNumber(totalUpiPaid)}")
                    if (totalCashPaid > 0.0) add("Cash: ₹ ${formatIndianNumber(totalCashPaid)}")
                    if (totalBankPaid > 0.0) add("Bank: ₹ ${formatIndianNumber(totalBankPaid)}")
                }
                val jamaTitle = if (breakdownParts.isNotEmpty()) {
                    "कुल जमा (${breakdownParts.joinToString(" + ")})"
                } else {
                    "कुल जमा राशि"
                }
                drawMultilineText(
                    canvas = canvas,
                    paint = summaryTitlePaint,
                    text = jamaTitle,
                    x = col1End + 7f,
                    y = topY + 9f,
                    width = (col2W - 68f).toInt().coerceAtLeast(80)
                )
                canvas.drawText("₹", col2End - 7f, topY + 21f, summaryValuePaint)
                canvas.drawText(formatIndianNumber(totalPaidAmount), col2End - 7f, topY + 37f, summaryValuePaint)

                // Col 3: शेष बकाया / एडवांस
                val balLabel = if (balanceAmount >= 0.0) "शेष\nबकाया" else "एडवांस\nजमा"
                val balPaint = Paint(summaryValuePaint).apply {
                    color = if (balanceAmount > 0.0) Color.parseColor("#B91C1C") else Color.parseColor("#15803D")
                }
                drawMultilineText(
                    canvas = canvas,
                    paint = summaryTitlePaint,
                    text = balLabel,
                    x = col2End + 7f,
                    y = topY + 9f,
                    width = 50
                )
                canvas.drawText("₹", boxRight - 7f, topY + 21f, balPaint)
                canvas.drawText(formatIndianNumber(abs(balanceAmount)), boxRight - 7f, topY + 37f, balPaint)
            }

            // 5. Render Pages
            var lastPageY = MARGIN_TOP
            var lastPage: PdfDocument.Page? = null

            pageChunks.forEachIndexed { chunkIdx, chunkRows ->
                val pageNumber = chunkIdx + 1
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                val canvas = page.canvas
                var y = MARGIN_TOP

                if (chunkIdx == 0) {
                    canvas.drawText("खाता विवरण — $cleanParty", MARGIN_X, y + 18f, titlePaint)
                    val sub = buildString {
                        append("माल आपूर्ति एवं जमा राशि (PhonePe व Cash) का विवरण")
                        if (firmName.isNotBlank()) append("  •  $firmName")
                    }
                    canvas.drawText(sub, MARGIN_X, y + 36f, subtitlePaint)
                    canvas.drawLine(MARGIN_X, y + 48f, PAGE_WIDTH - MARGIN_X, y + 48f, navyBorderPaint)
                    y += firstPageHeaderHeight
                }

                val tableTopY = y
                y = drawTableHeader(canvas, y)

                val x0 = MARGIN_X
                val x1 = x0 + COL_DATE_W
                val x2 = x1 + COL_MATERIAL_W
                val x3 = x2 + COL_WEIGHT_RATE_W
                val x4 = x3 + COL_AMOUNT_W
                val x5 = x0 + TABLE_WIDTH

                if (chunkRows.isEmpty() && chunkIdx == 0) {
                    val emptyH = 34f
                    canvas.drawRect(x0, y, x5, y + emptyH, gridLinePaint)
                    canvas.drawText("इस पार्टी के लिए अभी कोई बिल या जमा एंट्री उपलब्ध नहीं है।", x0 + 10f, y + 20f, subtitlePaint)
                    y += emptyH
                } else {
                    chunkRows.forEachIndexed { rIdx, row ->
                        val rowTop = y
                        val rowBottom = y + row.rowHeight

                        // Top separator between rows: full width if new date group, else start after date column
                        if (rIdx > 0) {
                            val sepStartX = if (row.isFirstRowOfDateGroup) x0 else x1
                            val sepPaint = if (row.isFirstRowOfDateGroup) groupLinePaint else gridLinePaint
                            canvas.drawLine(sepStartX, rowTop, x5, rowTop, sepPaint)
                        }

                        // Date
                        if (row.dateText.isNotBlank()) {
                            canvas.drawText(row.dateText, x0 + 6f, rowTop + 15f, dateBoldPaint)
                        }
                        // Material
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.materialText,
                            x = x1 + 6f,
                            y = rowTop + 6f,
                            width = (COL_MATERIAL_W - 12f).toInt()
                        )
                        // Weight x Rate
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.weightRateText,
                            x = x2 + 6f,
                            y = rowTop + 6f,
                            width = (COL_WEIGHT_RATE_W - 12f).toInt()
                        )
                        // Total Amount
                        canvas.drawText(row.amountText, x4 - 6f, rowTop + 15f, amountRightPaint)

                        // Payments stacked inside column 5
                        if (row.payments.isNotEmpty()) {
                            var payY = rowTop + 15f
                            row.payments.forEachIndexed { pIdx, p ->
                                if (pIdx > 0) {
                                    canvas.drawLine(x4 + 6f, payY - 11f, x5 - 6f, payY - 11f, dottedPaint)
                                }
                                val lblPaint = when (p.modeCategory) {
                                    "UPI" -> upiLabelPaint
                                    "BANK" -> bankLabelPaint
                                    else -> cashLabelPaint
                                }
                                canvas.drawText(p.displayLabel, x4 + 8f, payY, lblPaint)
                                canvas.drawText("₹ ${formatIndianNumber(p.amount)}", x5 - 6f, payY, paymentAmountPaint)
                                payY += 16f
                            }
                        } else {
                            canvas.drawText("—", x4 + 8f, rowTop + 15f, footerPaint)
                        }

                        y = rowBottom
                    }
                }

                // Draw outer table border & vertical column dividers
                canvas.drawRect(x0, tableTopY + TABLE_HEADER_H, x5, y, groupLinePaint)
                listOf(x1, x2, x3, x4).forEach { colX ->
                    canvas.drawLine(colX, tableTopY + TABLE_HEADER_H, colX, y, gridLinePaint)
                }

                val isLastDataPage = chunkIdx == pageChunks.lastIndex
                if (isLastDataPage && !summaryNeedsNewPage) {
                    drawSummaryStrip(canvas, y + 14f)
                }
                drawFooter(canvas, pageNumber)

                lastPageY = y
                lastPage = page
                doc.finishPage(page)
            }

            if (summaryNeedsNewPage) {
                val summaryPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, totalPages).create())
                drawSummaryStrip(summaryPage.canvas, MARGIN_TOP)
                drawFooter(summaryPage.canvas, totalPages)
                doc.finishPage(summaryPage)
            }

            // 6. Write PDF file & return FileProvider Uri
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeParty = cleanParty
                .replace(Regex("[^\\p{L}\\p{N}]+"), "_")
                .trim('_')
                .ifBlank { "Party" }
                .take(32)
            val pdfFile = File(reportsDir, "Khata_Vivaran_${safeParty}_${DateUtils.todayIso()}.pdf")
            FileOutputStream(pdfFile).use { out ->
                doc.writeTo(out)
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    private fun computeRowHeight(
        paint: TextPaint,
        materialText: String,
        weightRateText: String,
        paymentCount: Int
    ): Float {
        val matLines = StaticLayout.Builder.obtain(
            materialText, 0, materialText.length, paint, (COL_MATERIAL_W - 12f).toInt().coerceAtLeast(30)
        ).build().lineCount
        val wtLines = StaticLayout.Builder.obtain(
            weightRateText, 0, weightRateText.length, paint, (COL_WEIGHT_RATE_W - 12f).toInt().coerceAtLeast(30)
        ).build().lineCount
        val textH = max(matLines, wtLines) * 13.5f + 12f
        val payH = if (paymentCount > 0) paymentCount * 16f + 8f else 24f
        return max(26f, max(textH, payH))
    }

    private fun drawMultilineText(
        canvas: Canvas,
        paint: TextPaint,
        text: String,
        x: Float,
        y: Float,
        width: Int
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(24))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.0f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun materialToHindiLabel(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        return when (clean.lowercase(Locale.US)) {
            MaterialTypes.SAFED_DUST.lowercase(Locale.US) -> "सफेद डस्ट"
            MaterialTypes.NILI_DUST.lowercase(Locale.US) -> "निला डस्ट"
            MaterialTypes.DUST.lowercase(Locale.US) -> "डस्ट"
            MaterialTypes.MM_20.lowercase(Locale.US) -> "20 mm"
            MaterialTypes.MM_10.lowercase(Locale.US) -> "10 mm"
            MaterialTypes.MM_40.lowercase(Locale.US) -> "40 mm / गिट्टी"
            MaterialTypes.BAJRI.lowercase(Locale.US) -> "बजरी / रेता"
            else -> clean
        }
    }

    private fun formatStatementDate(iso: String): String {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return iso
        val y = parts[0]
        val m = parts[1].toIntOrNull() ?: return iso
        val d = parts[2].toIntOrNull() ?: return iso
        return "$d-$m-$y"
    }

    private fun formatTons(tons: Double): String {
        return String.format(Locale.US, "%.3f", tons)
    }

    private fun formatRate(rate: Double): String {
        return if (rate % 1.0 == 0.0) rate.toLong().toString()
        else String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    }

    internal fun formatIndianNumber(amount: Double): String {
        val rounded = abs(amount).roundToLong()
        val s = rounded.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val prefix = s.dropLast(3)
        val grouped = prefix.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$last3"
    }
}
