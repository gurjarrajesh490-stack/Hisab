package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.BhadaEntry
import com.example.model.PartnerProfitBreakdown
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.util.DateUtils
import com.example.util.SupplierLedgerMatcher
import com.example.util.SupplierStatementRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Generates a consolidated multi-party A4 PDF ("सभी पार्टी का कुल बिल व हिसाब विवरण")
 * designed to be shared with a Business Partner via WhatsApp / Android Share Sheet.
 *
 * Includes:
 * 1. Top Grand Summary Box (Total Parties, Total Trips, Total Billed, Cash + PhonePe Paid, Net Balance)
 * 2. Optional Partner Share Snapshot (when shared for a specific Partner)
 * 3. Section 1: Party-Wise Total Bill Summary Table with Grand Total footer
 * 4. Section 2: Detailed Party-by-Party Trip & Payment Statement
 */
object AllPartiesBillPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 28f
    private const val MARGIN_TOP = 32f
    private const val FOOTER_Y = PAGE_HEIGHT - 24f
    private const val BODY_BOTTOM_LIMIT = PAGE_HEIGHT - 46f
    private const val TABLE_WIDTH = PAGE_WIDTH - 2 * MARGIN_X // 539f

    // Summary Table column widths (sum = 539f)
    private const val S_COL_NO = 24f
    private const val S_COL_NAME = 124f
    private const val S_COL_TRIPS = 34f
    private const val S_COL_BILL = 74f
    private const val S_COL_CASH = 68f
    private const val S_COL_UPI = 68f
    private const val S_COL_PAID = 73f
    private const val S_COL_BAL = TABLE_WIDTH - (S_COL_NO + S_COL_NAME + S_COL_TRIPS + S_COL_BILL + S_COL_CASH + S_COL_UPI + S_COL_PAID) // 74f

    // Detail Table column widths (sum = 539f)
    private const val D_COL_DATE = 56f
    private const val D_COL_MAT = 88f
    private const val D_COL_ROUTE = 98f
    private const val D_COL_WTRATE = 84f
    private const val D_COL_AMT = 68f
    private const val D_COL_PAY = TABLE_WIDTH - (D_COL_DATE + D_COL_MAT + D_COL_ROUTE + D_COL_WTRATE + D_COL_AMT) // 145f

    private const val HEADER_H = 28f

    private data class PartyBillSummary(
        val displayName: String,
        val tripCount: Int,
        val totalBill: Double,
        val cashPaid: Double,
        val phonePePaid: Double,
        val bankPaid: Double,
        val totalPaid: Double,
        val balanceDue: Double,
        val ledgerRows: List<SupplierStatementRow>
    )

    suspend fun generateAndGetUri(
        context: Context,
        firmName: String,
        suppliers: List<SupplierAccess>,
        allBhadaEntries: List<BhadaEntry>,
        allSupplierEntries: List<SupplierEntry>,
        partnerBreakdown: PartnerProfitBreakdown? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val parties = buildPartySummaries(suppliers, allBhadaEntries, allSupplierEntries)
            if (parties.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("शेयर करने के लिए अभी किसी पार्टी का बिल उपलब्ध नहीं है।"))
            }

            val grandTrips = parties.sumOf { it.tripCount }
            val grandBill = parties.sumOf { it.totalBill }
            val grandCash = parties.sumOf { it.cashPaid }
            val grandUpi = parties.sumOf { it.phonePePaid }
            val grandBank = parties.sumOf { it.bankPaid }
            val grandPaid = parties.sumOf { it.totalPaid }
            val grandBalance = grandBill - grandPaid

            // Paints
            val navyColor = Color.parseColor("#162A5B")
            val slateDark = Color.parseColor("#0F172A")
            val slateMuted = Color.parseColor("#475569")
            val cashGreen = Color.parseColor("#15803D")
            val upiBlue = Color.parseColor("#1D4ED8")
            val dangerRed = Color.parseColor("#B91C1C")

            val navyFill = Paint().apply { color = navyColor; style = Paint.Style.FILL }
            val lightBannerFill = Paint().apply { color = Color.parseColor("#E2E8F0"); style = Paint.Style.FILL }
            val zebraFill = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
            val totalRowFill = Paint().apply { color = Color.parseColor("#EEF2FF"); style = Paint.Style.FILL }
            val partnerBoxFill = Paint().apply { color = Color.parseColor("#FFFBEB"); style = Paint.Style.FILL }
            val partnerBoxStroke = Paint().apply { color = Color.parseColor("#D97706"); style = Paint.Style.STROKE; strokeWidth = 1f }
            val navyLine = Paint().apply { color = navyColor; style = Paint.Style.STROKE; strokeWidth = 1.5f }
            val gridLine = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.65f }
            val borderLine = Paint().apply { color = Color.parseColor("#94A3B8"); style = Paint.Style.STROKE; strokeWidth = 0.9f }

            val titlePaint = Paint().apply {
                color = navyColor
                textSize = 16.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply { color = slateMuted; textSize = 8.8f; isAntiAlias = true }
            val sectionPaint = Paint().apply {
                color = navyColor
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerCellPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 7.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cellTextPaint = TextPaint().apply { color = slateDark; textSize = 8f; isAntiAlias = true }
            val cellBoldPaint = TextPaint().apply {
                color = slateDark
                textSize = 8.1f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val rightPaint = Paint().apply { color = slateDark; textSize = 8f; textAlign = Paint.Align.RIGHT; isAntiAlias = true }
            val rightBoldPaint = Paint().apply {
                color = slateDark
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val cashRightPaint = Paint(rightPaint).apply { color = cashGreen }
            val upiRightPaint = Paint(rightPaint).apply { color = upiBlue }
            val balRedRightPaint = Paint(rightBoldPaint).apply { color = dangerRed }
            val balGreenRightPaint = Paint(rightBoldPaint).apply { color = cashGreen }
            val centerPaint = Paint().apply { color = slateDark; textSize = 8f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
            val footerPaint = Paint().apply { color = Color.parseColor("#64748B"); textSize = 8f; isAntiAlias = true }

            var pageNumber = 0
            var currentPage: PdfDocument.Page? = null
            var canvas: Canvas? = null
            var y = MARGIN_TOP

            fun finishCurrentPage() {
                val p = currentPage ?: return
                val c = p.canvas
                c.drawLine(MARGIN_X, FOOTER_Y - 11f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 11f, gridLine)
                val leftLabel = buildString {
                    append(firmName.ifBlank { "Truck Hisab" })
                    append(" • सभी पार्टी कुल बिल विवरण")
                    if (partnerBreakdown != null) append(" (${partnerBreakdown.partner.partnerName})")
                }
                c.drawText(leftLabel, MARGIN_X, FOOTER_Y, footerPaint)
                val rp = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("Page $pageNumber  •  ${formatDate(DateUtils.todayIso())}", PAGE_WIDTH - MARGIN_X, FOOTER_Y, rp)
                doc.finishPage(p)
                currentPage = null
                canvas = null
            }

            fun startNewPage(): Canvas {
                finishCurrentPage()
                pageNumber++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                currentPage = page
                canvas = page.canvas
                y = MARGIN_TOP
                return page.canvas
            }

            fun drawWrappedHeaderCell(c: Canvas, text: String, leftX: Float, topY: Float, w: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) {
                val pad = 3.5f
                val avail = (w - pad * 2f).toInt().coerceAtLeast(18)
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, headerCellPaint, avail)
                    .setAlignment(align)
                    .setLineSpacing(1.1f, 1.0f)
                    .setIncludePad(false)
                    .build()
                val dy = ((HEADER_H - layout.height) / 2f).coerceAtLeast(2f)
                c.save()
                c.translate(leftX + pad, topY + dy)
                layout.draw(c)
                c.restore()
            }

            fun drawSummaryTableHeader(c: Canvas) {
                val x0 = MARGIN_X
                val x1 = x0 + S_COL_NO
                val x2 = x1 + S_COL_NAME
                val x3 = x2 + S_COL_TRIPS
                val x4 = x3 + S_COL_BILL
                val x5 = x4 + S_COL_CASH
                val x6 = x5 + S_COL_UPI
                val x7 = x6 + S_COL_PAID
                val x8 = x0 + TABLE_WIDTH

                c.drawRect(x0, y, x8, y + HEADER_H, navyFill)
                drawWrappedHeaderCell(c, "क्र.", x0, y, S_COL_NO, Layout.Alignment.ALIGN_CENTER)
                drawWrappedHeaderCell(c, "पार्टी का नाम", x1, y, S_COL_NAME)
                drawWrappedHeaderCell(c, "ट्रिप", x2, y, S_COL_TRIPS, Layout.Alignment.ALIGN_CENTER)
                drawWrappedHeaderCell(c, "कुल बिल\n(₹)", x3, y, S_COL_BILL, Layout.Alignment.ALIGN_OPPOSITE)
                drawWrappedHeaderCell(c, "Cash\n(नकद ₹)", x4, y, S_COL_CASH, Layout.Alignment.ALIGN_OPPOSITE)
                drawWrappedHeaderCell(c, "PhonePe\n/ UPI ₹", x5, y, S_COL_UPI, Layout.Alignment.ALIGN_OPPOSITE)
                drawWrappedHeaderCell(c, "कुल जमा\n(₹)", x6, y, S_COL_PAID, Layout.Alignment.ALIGN_OPPOSITE)
                drawWrappedHeaderCell(c, "शेष बकाया\n(₹)", x7, y, S_COL_BAL, Layout.Alignment.ALIGN_OPPOSITE)
                y += HEADER_H
            }

            fun drawDetailTableHeader(c: Canvas) {
                val x0 = MARGIN_X
                val x1 = x0 + D_COL_DATE
                val x2 = x1 + D_COL_MAT
                val x3 = x2 + D_COL_ROUTE
                val x4 = x3 + D_COL_WTRATE
                val x5 = x4 + D_COL_AMT
                val x6 = x0 + TABLE_WIDTH

                c.drawRect(x0, y, x6, y + HEADER_H, navyFill)
                drawWrappedHeaderCell(c, "दिनांक", x0, y, D_COL_DATE)
                drawWrappedHeaderCell(c, "माल / Item", x1, y, D_COL_MAT)
                drawWrappedHeaderCell(c, "लोडिंग → अनलोडिंग", x2, y, D_COL_ROUTE)
                drawWrappedHeaderCell(c, "क्वांटिटी × रेट", x3, y, D_COL_WTRATE)
                drawWrappedHeaderCell(c, "राशि (₹)", x4, y, D_COL_AMT, Layout.Alignment.ALIGN_OPPOSITE)
                drawWrappedHeaderCell(c, "जमा विवरण (Cash / PhonePe)", x5, y, D_COL_PAY)
                y += HEADER_H
            }

            // --- PAGE 1 HEADER ---
            var c = startNewPage()
            val headerTitle = if (partnerBreakdown != null) {
                "पार्टनर रिपोर्ट — सभी पार्टी का कुल बिल"
            } else {
                "सभी पार्टी का कुल बिल व हिसाब विवरण"
            }
            c.drawText(headerTitle, MARGIN_X, y + 15f, titlePaint)
            val subText = buildString {
                if (firmName.isNotBlank()) append("$firmName  •  ")
                append("दिनांक: ${formatDate(DateUtils.todayIso())}")
                append("  •  कुल ${parties.size} पार्टियाँ ($grandTrips ट्रिप)")
            }
            c.drawText(subText, MARGIN_X, y + 30f, subPaint)
            c.drawLine(MARGIN_X, y + 38f, PAGE_WIDTH - MARGIN_X, y + 38f, navyLine)
            y += 46f

            // Top 4-Card KPI Strip
            val kpiH = 44f
            val kpiW = TABLE_WIDTH / 4f
            val kpiLabels = listOf(
                Triple("कुल माल बिल (${parties.size} पार्टी)", "₹ ${formatIndian(grandBill)}", navyColor),
                Triple("कुल Cash (नकद)", "₹ ${formatIndian(grandCash)}", cashGreen),
                Triple("कुल PhonePe / UPI", "₹ ${formatIndian(grandUpi + grandBank)}", upiBlue),
                Triple(
                    if (grandBalance >= 0.0) "कुल शेष बकाया" else "कुल एडवांस जमा",
                    "₹ ${formatIndian(abs(grandBalance))}",
                    if (grandBalance > 0.5) dangerRed else cashGreen
                )
            )
            c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + kpiH, zebraFill)
            c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + kpiH, borderLine)
            kpiLabels.forEachIndexed { idx, (lbl, valStr, colorInt) ->
                val kx = MARGIN_X + idx * kpiW
                if (idx > 0) c.drawLine(kx, y, kx, y + kpiH, gridLine)
                c.drawText(lbl, kx + 7f, y + 15f, subPaint)
                val valP = Paint().apply {
                    color = colorInt
                    textSize = 11.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                c.drawText(valStr, kx + 7f, y + 33f, valP)
            }
            y += kpiH + 10f

            // Optional Partner Profit Share Strip
            if (partnerBreakdown != null) {
                val p = partnerBreakdown.partner
                val boxH = 34f
                c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + boxH, partnerBoxFill)
                c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + boxH, partnerBoxStroke)
                val pTitle = "पार्टनर: ${p.partnerName} (${p.linkedTruckNumber} • शेयर: ${formatCompactDec(p.sharePercent)}%)"
                val pVal = "निवेश: ₹${formatIndian(p.investmentAmount)}  •  कुल नेट प्रॉफिट: ₹${formatIndian(partnerBreakdown.scopeNetProfit)}  •  पार्टनर हिस्सा: ₹${formatIndian(partnerBreakdown.partnerProfitShare)}"
                c.drawText(pTitle, MARGIN_X + 8f, y + 13.5f, cellBoldPaint)
                c.drawText(pVal, MARGIN_X + 8f, y + 26.5f, subPaint)
                y += boxH + 10f
            }

            // --- SECTION 1: PARTY-WISE TOTAL BILL SUMMARY TABLE ---
            c.drawText("1. पार्टी अनुसार कुल बिल व बकाया सारांश (All-Party Summary)", MARGIN_X, y + 10f, sectionPaint)
            y += 16f
            drawSummaryTableHeader(c)

            val sx0 = MARGIN_X
            val sx1 = sx0 + S_COL_NO
            val sx2 = sx1 + S_COL_NAME
            val sx3 = sx2 + S_COL_TRIPS
            val sx4 = sx3 + S_COL_BILL
            val sx5 = sx4 + S_COL_CASH
            val sx6 = sx5 + S_COL_UPI
            val sx7 = sx6 + S_COL_PAID
            val sx8 = sx0 + TABLE_WIDTH

            parties.forEachIndexed { idx, party ->
                val nameLayout = StaticLayout.Builder.obtain(
                    party.displayName, 0, party.displayName.length, cellBoldPaint, (S_COL_NAME - 8f).toInt().coerceAtLeast(30)
                ).setIncludePad(false).build()
                val rowH = max(22f, nameLayout.height + 10f)

                if (y + rowH > BODY_BOTTOM_LIMIT) {
                    c = startNewPage()
                    drawSummaryTableHeader(c)
                }

                if (idx % 2 == 1) c.drawRect(sx0, y, sx8, y + rowH, zebraFill)
                c.drawRect(sx0, y, sx8, y + rowH, gridLine)
                listOf(sx1, sx2, sx3, sx4, sx5, sx6, sx7).forEach { cx -> c.drawLine(cx, y, cx, y + rowH, gridLine) }

                val textY = y + 14.5f
                c.drawText("${idx + 1}", sx0 + S_COL_NO / 2f, textY, centerPaint)
                c.save()
                c.translate(sx1 + 4f, y + 5f)
                nameLayout.draw(c)
                c.restore()

                c.drawText("${party.tripCount}", sx2 + S_COL_TRIPS / 2f, textY, centerPaint)
                c.drawText(formatIndian(party.totalBill), sx4 - 4f, textY, rightBoldPaint)
                c.drawText(if (party.cashPaid > 0.0) formatIndian(party.cashPaid) else "—", sx5 - 4f, textY, cashRightPaint)
                val upiPlusBank = party.phonePePaid + party.bankPaid
                c.drawText(if (upiPlusBank > 0.0) formatIndian(upiPlusBank) else "—", sx6 - 4f, textY, upiRightPaint)
                c.drawText(formatIndian(party.totalPaid), sx7 - 4f, textY, rightBoldPaint)
                val balText = if (party.balanceDue < -0.5) "Adv ${formatIndian(abs(party.balanceDue))}" else formatIndian(party.balanceDue)
                val balP = if (party.balanceDue > 0.5) balRedRightPaint else balGreenRightPaint
                c.drawText(balText, sx8 - 4f, textY, balP)

                y += rowH
            }

            // Grand Total Row of Section 1
            val grandRowH = 26f
            if (y + grandRowH > BODY_BOTTOM_LIMIT) {
                c = startNewPage()
                drawSummaryTableHeader(c)
            }
            c.drawRect(sx0, y, sx8, y + grandRowH, totalRowFill)
            c.drawRect(sx0, y, sx8, y + grandRowH, borderLine)
            listOf(sx2, sx3, sx4, sx5, sx6, sx7).forEach { cx -> c.drawLine(cx, y, cx, y + grandRowH, gridLine) }
            val gy = y + 16.5f
            c.drawText("कुल महायोग (Grand Total)", sx0 + 6f, gy, cellBoldPaint)
            c.drawText("$grandTrips", sx2 + S_COL_TRIPS / 2f, gy, Paint(centerPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            c.drawText(formatIndian(grandBill), sx4 - 4f, gy, rightBoldPaint)
            c.drawText(formatIndian(grandCash), sx5 - 4f, gy, Paint(rightBoldPaint).apply { color = cashGreen })
            c.drawText(formatIndian(grandUpi + grandBank), sx6 - 4f, gy, Paint(rightBoldPaint).apply { color = upiBlue })
            c.drawText(formatIndian(grandPaid), sx7 - 4f, gy, rightBoldPaint)
            val grandBalText = if (grandBalance < -0.5) "Adv ${formatIndian(abs(grandBalance))}" else formatIndian(grandBalance)
            c.drawText(grandBalText, sx8 - 4f, gy, if (grandBalance > 0.5) balRedRightPaint else balGreenRightPaint)
            y += grandRowH + 16f

            // --- SECTION 2: DETAILED PARTY-WISE STATEMENT ---
            if (y + 80f > BODY_BOTTOM_LIMIT) {
                c = startNewPage()
            }
            c.drawText("2. पार्टी अनुसार विस्तृत माल व जमा विवरण (Party-Wise Details)", MARGIN_X, y + 10f, sectionPaint)
            y += 16f
            drawDetailTableHeader(c)

            val dx0 = MARGIN_X
            val dx1 = dx0 + D_COL_DATE
            val dx2 = dx1 + D_COL_MAT
            val dx3 = dx2 + D_COL_ROUTE
            val dx4 = dx3 + D_COL_WTRATE
            val dx5 = dx4 + D_COL_AMT
            val dx6 = dx0 + TABLE_WIDTH

            parties.forEachIndexed { pIdx, party ->
                if (party.ledgerRows.isEmpty()) return@forEachIndexed

                val bannerH = 21f
                if (y + bannerH + 24f > BODY_BOTTOM_LIMIT) {
                    c = startNewPage()
                    drawDetailTableHeader(c)
                }

                // Party Section Banner
                c.drawRect(dx0, y, dx6, y + bannerH, lightBannerFill)
                c.drawRect(dx0, y, dx6, y + bannerH, borderLine)
                c.drawText("${pIdx + 1}. ${party.displayName}", dx0 + 6f, y + 14f, cellBoldPaint)
                val pRight = "बिल: ₹${formatIndian(party.totalBill)}  |  जमा: ₹${formatIndian(party.totalPaid)}  |  " +
                    if (party.balanceDue > 0.5) "शेष: ₹${formatIndian(party.balanceDue)}" else "पूरा जमा"
                c.drawText(
                    pRight,
                    dx6 - 6f,
                    y + 14f,
                    if (party.balanceDue > 0.5) balRedRightPaint else balGreenRightPaint
                )
                y += bannerH

                party.ledgerRows.forEachIndexed { rIdx, row ->
                    val routeStr = listOf(row.loadingLocation, row.unloadingLocation)
                        .filter { it.isNotBlank() && it != "—" }
                        .joinToString(" → ")
                        .ifBlank { "—" }

                    val payLines = buildList {
                        if (row.cashAmount > 0.0) add("Cash: ₹${formatIndian(row.cashAmount)}")
                        if (row.phonePeAmount > 0.0) add("PhonePe: ₹${formatIndian(row.phonePeAmount)}")
                        if (row.bankAmount > 0.0) add("Bank: ₹${formatIndian(row.bankAmount)}")
                    }
                    val payText = if (payLines.isEmpty()) "—" else payLines.joinToString("\n")

                    val matLayout = buildLayout(row.materialLabel.ifBlank { "—" }, cellTextPaint, D_COL_MAT - 8f)
                    val routeLayout = buildLayout(routeStr, cellTextPaint, D_COL_ROUTE - 8f)
                    val wtLayout = buildLayout(row.weightRateLabel.ifBlank { "—" }, cellTextPaint, D_COL_WTRATE - 8f)
                    val payLayout = buildLayout(payText, cellTextPaint, D_COL_PAY - 8f)

                    val maxH = max(max(matLayout.height, routeLayout.height), max(wtLayout.height, payLayout.height))
                    val rowH = max(20f, maxH + 9f)

                    if (y + rowH > BODY_BOTTOM_LIMIT) {
                        c = startNewPage()
                        drawDetailTableHeader(c)
                    }

                    if (rIdx % 2 == 1) c.drawRect(dx0, y, dx6, y + rowH, zebraFill)
                    c.drawRect(dx0, y, dx6, y + rowH, gridLine)
                    listOf(dx1, dx2, dx3, dx4, dx5).forEach { cx -> c.drawLine(cx, y, cx, y + rowH, gridLine) }

                    if (row.isFirstRowOfDateGroup) {
                        c.drawText(formatDate(row.dateIso), dx0 + 4f, y + 13.5f, cellBoldPaint)
                    }
                    drawLayout(c, matLayout, dx1 + 4f, y + 4.5f)
                    drawLayout(c, routeLayout, dx2 + 4f, y + 4.5f)
                    drawLayout(c, wtLayout, dx3 + 4f, y + 4.5f)
                    c.drawText(if (row.totalAmount > 0.0) formatIndian(row.totalAmount) else "—", dx5 - 4f, y + 13.5f, rightBoldPaint)
                    drawLayout(c, payLayout, dx5 + 4f, y + 4.5f)

                    y += rowH
                }
            }

            finishCurrentPage()

            // Save to cache & return FileProvider Uri
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val partnerSlug = partnerBreakdown?.partner?.partnerName
                ?.replace(Regex("[^\\p{L}\\p{N}]+"), "_")
                ?.trim('_')
                ?.take(20)
                .orEmpty()
            val fileName = if (partnerSlug.isNotBlank()) {
                "Partner_All_Party_Bill_${partnerSlug}_${DateUtils.todayIso()}.pdf"
            } else {
                "All_Party_Total_Bill_${DateUtils.todayIso()}.pdf"
            }
            val pdfFile = File(reportsDir, fileName)
            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }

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

    private fun buildPartySummaries(
        suppliers: List<SupplierAccess>,
        bhadaEntries: List<BhadaEntry>,
        supplierEntries: List<SupplierEntry>
    ): List<PartyBillSummary> {
        data class Bucket(
            val key: String,
            var displayName: String,
            var email: String,
            var supplierId: String = "",
            val bhadas: MutableList<BhadaEntry> = mutableListOf(),
            val supEntries: MutableList<SupplierEntry> = mutableListOf()
        )

        val buckets = linkedMapOf<String, Bucket>()
        fun normKey(name: String): String = name.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")

        suppliers.forEach { sup ->
            val name = sup.supplierName.trim().ifBlank { sup.email.substringBefore("@") }
            val k = normKey(name)
            val b = buckets.getOrPut(k) {
                Bucket(key = k, displayName = name, email = sup.email.trim().lowercase(), supplierId = sup.id)
            }
            b.supplierId = sup.id
            if (sup.email.isNotBlank()) b.email = sup.email.trim().lowercase()
        }

        fun findOrCreate(rawName: String, rawEmail: String, rawSupId: String): Bucket {
            val cleanEmail = rawEmail.trim().lowercase()
            val cleanName = rawName.trim()
            if (rawSupId.isNotBlank()) {
                buckets.values.firstOrNull { it.supplierId == rawSupId }?.let { return it }
            }
            if (cleanEmail.isNotBlank()) {
                buckets.values.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }?.let { return it }
            }
            val display = cleanName.ifBlank { cleanEmail.substringBefore("@").ifBlank { "Party" } }
            val k = normKey(display)
            return buckets.getOrPut(k) { Bucket(key = k, displayName = display, email = cleanEmail) }
        }

        bhadaEntries.forEach { b ->
            val preferredName = b.partyName.trim().ifBlank { b.supplierName.trim() }
            findOrCreate(preferredName, b.supplierEmail, b.supplierId).bhadas += b
        }
        supplierEntries.filter {
            it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED
        }.forEach { se ->
            val preferredName = se.supplierName.trim()
            findOrCreate(preferredName, se.supplierEmail, "").supEntries += se
        }

        return buckets.values
            .map { b ->
                val ledger = SupplierLedgerMatcher.buildMatchedLedger(
                    bhadaEntries = b.bhadas,
                    supplierEntries = b.supEntries,
                    includePendingSupplierPayments = false
                )
                PartyBillSummary(
                    displayName = b.displayName,
                    tripCount = ledger.tripCount,
                    totalBill = ledger.totalMalAmount,
                    cashPaid = ledger.totalCashPaid,
                    phonePePaid = ledger.totalPhonePePaid,
                    bankPaid = ledger.totalBankPaid,
                    totalPaid = ledger.totalPaid,
                    balanceDue = ledger.balanceDue,
                    ledgerRows = ledger.rows
                )
            }
            .filter { it.tripCount > 0 || it.totalBill > 0.0 || it.totalPaid > 0.0 }
            .sortedWith(compareByDescending<PartyBillSummary> { it.totalBill }.thenBy { it.displayName.lowercase(Locale.US) })
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Float): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(24))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.2f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun formatDate(iso: String): String {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return iso
        val y = parts[0]
        val m = parts[1].toIntOrNull() ?: return iso
        val d = parts[2].toIntOrNull() ?: return iso
        return "$d-$m-$y"
    }

    private fun formatCompactDec(v: Double): String {
        return if (v % 1.0 == 0.0) v.toLong().toString()
        else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    }

    private fun formatIndian(amount: Double): String {
        val rounded = abs(amount).roundToLong()
        val s = rounded.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val prefix = s.dropLast(3)
        val grouped = prefix.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$last3"
    }
}
