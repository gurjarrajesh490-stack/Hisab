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
import com.example.util.RouteLocationCodec
import com.example.util.SupplierLedgerMatcher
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
 * matching the 7-column tabular statement format:
 * दिनांक | माल का विवरण | लोडिंग स्थान | अनलोडिंग स्थान | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि)
 * with deep Navy (#162A5B) header, color-coded PhonePe/UPI & Cash (नकद) entries,
 * chronological date grouping, bottom 3-column summary box, and page footer.
 */
object PartyLedgerPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 32f
    private const val MARGIN_TOP = 36f
    private const val FOOTER_Y = PAGE_HEIGHT - 28f
    private const val BODY_BOTTOM_LIMIT = PAGE_HEIGHT - 54f
    private const val TABLE_WIDTH = PAGE_WIDTH - 2 * MARGIN_X // 531f

    // 7 Column widths summing to 531f
    private const val COL_DATE_W = 54f
    private const val COL_MATERIAL_W = 68f
    private const val COL_LOADING_W = 66f
    private const val COL_UNLOADING_W = 68f
    private const val COL_WEIGHT_RATE_W = 78f
    private const val COL_AMOUNT_W = 62f
    private const val COL_PAYMENT_W = TABLE_WIDTH - (
        COL_DATE_W + COL_MATERIAL_W + COL_LOADING_W + COL_UNLOADING_W + COL_WEIGHT_RATE_W + COL_AMOUNT_W
        ) // 135f

    private const val TABLE_HEADER_H = 34f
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
        val loadingLocation: String,
        val unloadingLocation: String,
        val weightRateLabel: String,
        val amount: Double
    )

    private data class TableRowData(
        val dateText: String,
        val isFirstRowOfDateGroup: Boolean,
        val materialText: String,
        val loadingText: String,
        val unloadingText: String,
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
            // 1. Collect matching Trips/Bhada and Supplier Entries for this Party (chronological order)
            val matchedBhada = allBhadaEntries
                .filter { b ->
                    val emailMatch = supplierEmail.isNotBlank() && b.supplierEmail.equals(supplierEmail, ignoreCase = true)
                    val idMatch = supplierId.isNotBlank() && b.supplierId.equals(supplierId, ignoreCase = true)
                    val nameMatch = cleanParty.length >= 2 && (
                        b.partyName.trim().equals(cleanParty, ignoreCase = true) ||
                            b.supplierName.trim().equals(cleanParty, ignoreCase = true) ||
                            (cleanParty.length >= 3 && (
                                b.partyName.contains(cleanParty, ignoreCase = true) ||
                                    b.supplierName.contains(cleanParty, ignoreCase = true)
                                ))
                        )
                    emailMatch || idMatch || nameMatch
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

            val matchedLedger = SupplierLedgerMatcher.buildMatchedLedger(
                bhadaEntries = matchedBhada,
                supplierEntries = matchedSupplier,
                includePendingSupplierPayments = false
            )

            val allDates = matchedLedger.rows.map { it.dateIso }.distinct().sorted()

            val bodyTextPaint = TextPaint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 8.4f
                isAntiAlias = true
            }

            val approvedPaymentsByDate = matchedSupplier
                .filter { it.entryType == SupplierEntryTypes.PAYMENT }
                .groupBy { it.dateIso }

            // 2. Render every individual Cash (नकद) / PhonePe / Bank payment line on the first row of each date
            val rows = matchedLedger.rows.map { r ->
                val paymentLines = buildList {
                    if (r.isFirstRowOfDateGroup) {
                        val datePays = approvedPaymentsByDate[r.dateIso].orEmpty()
                        if (datePays.isNotEmpty()) {
                            datePays.forEach { se ->
                                val cat = SupplierLedgerMatcher.classifyPaymentCategory("${se.itemTitle} ${se.note}")
                                val lbl = when (cat) {
                                    "UPI" -> "PhonePe"
                                    "BANK" -> "Bank"
                                    else -> "Cash (नकद)"
                                }
                                add(LedgerPaymentItem(r.dateIso, cat, lbl, se.amount))
                            }
                        } else {
                            if (r.cashAmount > 0.0) {
                                add(LedgerPaymentItem(r.dateIso, "CASH", "Cash (नकद)", r.cashAmount))
                            }
                            if (r.phonePeAmount > 0.0) {
                                add(LedgerPaymentItem(r.dateIso, "UPI", "PhonePe", r.phonePeAmount))
                            }
                            if (r.bankAmount > 0.0) {
                                add(LedgerPaymentItem(r.dateIso, "BANK", "Bank", r.bankAmount))
                            }
                        }
                    }
                }
                val h = computeRowHeight(
                    paint = bodyTextPaint,
                    materialText = r.materialLabel,
                    loadingText = r.loadingLocation,
                    unloadingText = r.unloadingLocation,
                    weightRateText = r.weightRateLabel,
                    paymentCount = paymentLines.size
                )
                TableRowData(
                    dateText = if (r.isFirstRowOfDateGroup) formatStatementDate(r.dateIso) else "",
                    isFirstRowOfDateGroup = r.isFirstRowOfDateGroup,
                    materialText = r.materialLabel,
                    loadingText = r.loadingLocation,
                    unloadingText = r.unloadingLocation,
                    weightRateText = r.weightRateLabel,
                    amountText = if (r.totalAmount > 0.0) formatIndianNumber(r.totalAmount) else "—",
                    payments = paymentLines,
                    rowHeight = h
                )
            }

            val totalSupplyAmount = matchedLedger.totalMalAmount
            val totalUpiPaid = matchedLedger.totalPhonePePaid
            val totalCashPaid = matchedLedger.totalCashPaid
            val totalBankPaid = matchedLedger.totalBankPaid
            val totalPaidAmount = matchedLedger.totalPaid
            val balanceAmount = matchedLedger.balanceDue

            // 3. Pre-calculate page chunks so we know exact totalPages for "Page X of Y"
            val firstPageHeaderHeight = 62f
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

            // 4. Prepare Paints matching the Navy (#162A5B) + Emerald/Blue statement theme
            val navyColor = Color.parseColor("#162A5B")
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
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#475569")
                textSize = 9.4f
                isAntiAlias = true
            }
            val headerCellTextPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 8.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val dateBoldPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val amountRightPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 8.6f
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val paymentAmountPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 8.3f
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val upiLabelPaint = Paint().apply {
                color = Color.parseColor("#1D4ED8")
                textSize = 8.3f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cashLabelPaint = Paint().apply {
                color = Color.parseColor("#15803D")
                textSize = 8.3f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bankLabelPaint = Paint().apply {
                color = Color.parseColor("#4338CA")
                textSize = 8.3f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 8.3f
                isAntiAlias = true
            }
            val summaryTitlePaint = TextPaint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 8.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val summaryValuePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }

            fun drawHeaderCell(
                canvas: Canvas,
                text: String,
                leftX: Float,
                topY: Float,
                colWidth: Float,
                align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
            ) {
                val padX = 4f
                val w = (colWidth - padX * 2f).toInt().coerceAtLeast(20)
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, headerCellTextPaint, w)
                    .setAlignment(align)
                    .setLineSpacing(1.2f, 1.0f)
                    .setIncludePad(false)
                    .build()
                val offsetY = ((TABLE_HEADER_H - layout.height) / 2f).coerceAtLeast(3f)
                canvas.save()
                canvas.translate(leftX + padX, topY + offsetY)
                layout.draw(canvas)
                canvas.restore()
            }

            fun drawTableHeader(canvas: Canvas, topY: Float): Float {
                val x0 = MARGIN_X
                val x1 = x0 + COL_DATE_W
                val x2 = x1 + COL_MATERIAL_W
                val x3 = x2 + COL_LOADING_W
                val x4 = x3 + COL_UNLOADING_W
                val x5 = x4 + COL_WEIGHT_RATE_W
                val x6 = x5 + COL_AMOUNT_W
                val x7 = x0 + TABLE_WIDTH

                canvas.drawRect(x0, topY, x7, topY + TABLE_HEADER_H, navyFillPaint)
                drawHeaderCell(canvas, "दिनांक", x0, topY, COL_DATE_W)
                drawHeaderCell(canvas, "माल का\nविवरण", x1, topY, COL_MATERIAL_W)
                drawHeaderCell(canvas, "लोडिंग\nस्थान", x2, topY, COL_LOADING_W)
                drawHeaderCell(canvas, "अनलोडिंग\nस्थान", x3, topY, COL_UNLOADING_W)
                drawHeaderCell(canvas, "वजन × भाव", x4, topY, COL_WEIGHT_RATE_W)
                drawHeaderCell(canvas, "कुल राशि\n(₹)", x5, topY, COL_AMOUNT_W, Layout.Alignment.ALIGN_OPPOSITE)
                drawHeaderCell(canvas, "जमा विवरण (माध्यम एवं राशि)", x6, topY, COL_PAYMENT_W)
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

                val col1W = 152f
                val col2W = 252f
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

                // Col 2: कुल जमा with explicit Cash (नकद) & PhonePe breakdown
                val breakdownParts = buildList {
                    add("Cash: ₹ ${formatIndianNumber(totalCashPaid)}")
                    add("PhonePe: ₹ ${formatIndianNumber(totalUpiPaid)}")
                    if (totalBankPaid > 0.0) add("Bank: ₹ ${formatIndianNumber(totalBankPaid)}")
                }
                val jamaTitle = "कुल जमा (${breakdownParts.joinToString(" + ")})"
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
            pageChunks.forEachIndexed { chunkIdx, chunkRows ->
                val pageNumber = chunkIdx + 1
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                val canvas = page.canvas
                var y = MARGIN_TOP

                if (chunkIdx == 0) {
                    canvas.drawText("खाता विवरण — $cleanParty", MARGIN_X, y + 18f, titlePaint)
                    val sub = buildString {
                        append("माल आपूर्ति, लोडिंग/अनलोडिंग स्थान एवं जमा राशि (PhonePe व Cash) का विवरण")
                        if (firmName.isNotBlank()) append("  •  $firmName")
                    }
                    canvas.drawText(sub, MARGIN_X, y + 35f, subtitlePaint)
                    canvas.drawLine(MARGIN_X, y + 47f, PAGE_WIDTH - MARGIN_X, y + 47f, navyBorderPaint)
                    y += firstPageHeaderHeight
                }

                val tableTopY = y
                y = drawTableHeader(canvas, y)

                val x0 = MARGIN_X
                val x1 = x0 + COL_DATE_W
                val x2 = x1 + COL_MATERIAL_W
                val x3 = x2 + COL_LOADING_W
                val x4 = x3 + COL_UNLOADING_W
                val x5 = x4 + COL_WEIGHT_RATE_W
                val x6 = x5 + COL_AMOUNT_W
                val x7 = x0 + TABLE_WIDTH

                if (chunkRows.isEmpty() && chunkIdx == 0) {
                    val emptyH = 34f
                    canvas.drawRect(x0, y, x7, y + emptyH, gridLinePaint)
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
                            canvas.drawLine(sepStartX, rowTop, x7, rowTop, sepPaint)
                        }

                        // Col 1: Date
                        if (row.dateText.isNotBlank()) {
                            canvas.drawText(row.dateText, x0 + 4f, rowTop + 14.5f, dateBoldPaint)
                        }
                        // Col 2: Material
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.materialText,
                            x = x1 + 4f,
                            y = rowTop + 5.5f,
                            width = (COL_MATERIAL_W - 8f).toInt()
                        )
                        // Col 3: Loading Location
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.loadingText,
                            x = x2 + 4f,
                            y = rowTop + 5.5f,
                            width = (COL_LOADING_W - 8f).toInt()
                        )
                        // Col 4: Unloading Location
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.unloadingText,
                            x = x3 + 4f,
                            y = rowTop + 5.5f,
                            width = (COL_UNLOADING_W - 8f).toInt()
                        )
                        // Col 5: Weight x Rate
                        drawMultilineText(
                            canvas = canvas,
                            paint = bodyTextPaint,
                            text = row.weightRateText,
                            x = x4 + 4f,
                            y = rowTop + 5.5f,
                            width = (COL_WEIGHT_RATE_W - 8f).toInt()
                        )
                        // Col 6: Total Amount (right-aligned)
                        canvas.drawText(row.amountText, x6 - 4f, rowTop + 14.5f, amountRightPaint)

                        // Col 7: Payments stacked inside last column
                        if (row.payments.isNotEmpty()) {
                            var payY = rowTop + 14.5f
                            row.payments.forEachIndexed { pIdx, p ->
                                if (pIdx > 0) {
                                    canvas.drawLine(x6 + 4f, payY - 10.5f, x7 - 4f, payY - 10.5f, dottedPaint)
                                }
                                val lblPaint = when (p.modeCategory) {
                                    "UPI" -> upiLabelPaint
                                    "BANK" -> bankLabelPaint
                                    else -> cashLabelPaint
                                }
                                canvas.drawText(p.displayLabel, x6 + 5f, payY, lblPaint)
                                canvas.drawText("₹ ${formatIndianNumber(p.amount)}", x7 - 4f, payY, paymentAmountPaint)
                                payY += 15f
                            }
                        } else {
                            canvas.drawText("—", x6 + 5f, rowTop + 14.5f, footerPaint)
                        }

                        y = rowBottom
                    }
                }

                // Draw outer table border & vertical column dividers
                canvas.drawRect(x0, tableTopY + TABLE_HEADER_H, x7, y, groupLinePaint)
                listOf(x1, x2, x3, x4, x5, x6).forEach { colX ->
                    canvas.drawLine(colX, tableTopY + TABLE_HEADER_H, colX, y, gridLinePaint)
                }

                val isLastDataPage = chunkIdx == pageChunks.lastIndex
                if (isLastDataPage && !summaryNeedsNewPage) {
                    drawSummaryStrip(canvas, y + 14f)
                }
                drawFooter(canvas, pageNumber)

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
        loadingText: String,
        unloadingText: String,
        weightRateText: String,
        paymentCount: Int
    ): Float {
        val matLines = StaticLayout.Builder.obtain(
            materialText, 0, materialText.length, paint, (COL_MATERIAL_W - 8f).toInt().coerceAtLeast(24)
        ).build().lineCount
        val loadLines = StaticLayout.Builder.obtain(
            loadingText, 0, loadingText.length, paint, (COL_LOADING_W - 8f).toInt().coerceAtLeast(24)
        ).build().lineCount
        val unloadLines = StaticLayout.Builder.obtain(
            unloadingText, 0, unloadingText.length, paint, (COL_UNLOADING_W - 8f).toInt().coerceAtLeast(24)
        ).build().lineCount
        val wtLines = StaticLayout.Builder.obtain(
            weightRateText, 0, weightRateText.length, paint, (COL_WEIGHT_RATE_W - 8f).toInt().coerceAtLeast(24)
        ).build().lineCount
        val maxTextLines = max(max(matLines, wtLines), max(loadLines, unloadLines))
        val textH = maxTextLines * 12.2f + 11f
        val payH = if (paymentCount > 0) paymentCount * 15f + 8f else 24f
        return max(25f, max(textH, payH))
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
            .setLineSpacing(1.3f, 1.0f)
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
