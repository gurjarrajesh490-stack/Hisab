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
import com.example.model.ApprovalStatus
import com.example.model.TruckExpense
import com.example.util.AppLanguage
import com.example.util.AutoEmiManager
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Generates a clean A4 Monthly All-Expenses PDF Report (मासिक खर्चा विवरण)
 * containing:
 * 1. Top 4-Card KPI Summary (Total Expense, Entries, Diesel Liters/Amount, EMI Total)
 * 2. Category-Wise Breakdown Table
 * 3. Complete Itemized Expense Table (Date, Truck, Category, Details, Amount) + Grand Total
 */
object MonthlyExpensePdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 24f
    private const val MARGIN_TOP = 26f
    private const val MARGIN_BOTTOM = 30f
    private const val TABLE_WIDTH = PAGE_WIDTH - 2f * MARGIN_X // 547f
    private const val HEADER_H = 26f

    // Category summary columns (sum = 547f)
    private const val C_COL_NO = 32f
    private const val C_COL_CAT = 245f
    private const val C_COL_COUNT = 80f
    private const val C_COL_SHARE = 80f
    private const val C_COL_AMT = 110f

    // Itemized expenses columns (sum = 547f)
    private const val I_COL_DATE = 68f
    private const val I_COL_TRUCK = 84f
    private const val I_COL_CAT = 105f
    private const val I_COL_NOTE = 200f
    private const val I_COL_AMT = 90f

    private data class CategorySummaryRow(
        val canonicalName: String,
        val displayName: String,
        val count: Int,
        val totalAmount: Double
    )

    fun generateAndGetUri(
        context: Context,
        firmName: String,
        periodLabel: String,
        truckLabel: String,
        expenses: List<TruckExpense>,
        language: AppLanguage = AppLanguage.HI
    ): Result<Uri> {
        val doc = PdfDocument()
        return try {
            val activeExpenses = expenses
                .filter { it.status != ApprovalStatus.REJECTED }
                .sortedWith(compareByDescending<TruckExpense> { it.dateIso }.thenByDescending { it.id })

            val grandTotal = activeExpenses.sumOf { it.amount }
            val dieselExpenses = activeExpenses.filter { it.expenseName.equals("Diesel", ignoreCase = true) }
            val dieselTotalAmt = dieselExpenses.sumOf { it.amount }
            val dieselTotalLiters = dieselExpenses.sumOf { it.dieselLiters }
            val emiTotalAmt = activeExpenses
                .filter { it.expenseName.equals("EMI", ignoreCase = true) }
                .sumOf { it.amount }

            val categoryRows = activeExpenses
                .groupBy { it.expenseName.trim().lowercase(Locale.US) }
                .values
                .map { group ->
                    val canonical = group.first().expenseName
                    CategorySummaryRow(
                        canonicalName = canonical,
                        displayName = ExpenseCodeHelper.localizedName(canonical, language),
                        count = group.size,
                        totalAmount = group.sumOf { it.amount }
                    )
                }
                .sortedByDescending { it.totalAmount }

            // Colors & Paints
            val navyColor = Color.rgb(18, 43, 86)
            val borderColor = Color.rgb(180, 190, 206)
            val gridColor = Color.rgb(218, 224, 234)
            val zebraColor = Color.rgb(246, 248, 252)
            val totalBgColor = Color.rgb(232, 239, 250)
            val dangerRed = Color.rgb(185, 28, 28)
            val emeraldGreen = Color.rgb(15, 118, 110)
            val amberDark = Color.rgb(180, 83, 9)
            val mutedGray = Color.rgb(92, 102, 118)

            val navyFill = Paint().apply { color = navyColor; style = Paint.Style.FILL }
            val zebraFill = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
            val totalFill = Paint().apply { color = totalBgColor; style = Paint.Style.FILL }
            val borderLine = Paint().apply { color = borderColor; strokeWidth = 0.8f; style = Paint.Style.STROKE }
            val gridLine = Paint().apply { color = gridColor; strokeWidth = 0.6f; style = Paint.Style.STROKE }
            val navyLine = Paint().apply { color = navyColor; strokeWidth = 1.6f; style = Paint.Style.STROKE }

            val titlePaint = Paint().apply {
                color = navyColor
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = mutedGray
                textSize = 8.6f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = navyColor
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerTextPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 8.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cellTextPaint = TextPaint().apply {
                color = Color.rgb(24, 30, 42)
                textSize = 8.3f
                isAntiAlias = true
            }
            val cellBoldPaint = TextPaint().apply {
                color = Color.rgb(18, 24, 36)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cellMutedPaint = TextPaint().apply {
                color = mutedGray
                textSize = 7.8f
                isAntiAlias = true
            }
            val amountRedPaint = TextPaint().apply {
                color = dangerRed
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = mutedGray
                textSize = 7.6f
                isAntiAlias = true
            }

            var pageNumber = 0
            var currentPage: PdfDocument.Page? = null
            var y = MARGIN_TOP

            fun finishPage(c: Canvas) {
                val footerY = PAGE_HEIGHT - 14f
                c.drawLine(MARGIN_X, footerY - 10f, PAGE_WIDTH - MARGIN_X, footerY - 10f, gridLine)
                c.drawText(
                    "${firmName.ifBlank { "Truck Hisab" }}  •  मासिक खर्चा विवरण ($periodLabel)",
                    MARGIN_X,
                    footerY,
                    footerPaint
                )
                val pText = "Page $pageNumber"
                c.drawText(pText, PAGE_WIDTH - MARGIN_X - footerPaint.measureText(pText), footerY, footerPaint)
                currentPage?.let { doc.finishPage(it) }
            }

            fun startNewPage(): Canvas {
                pageNumber++
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = doc.startPage(pageInfo)
                currentPage = page
                y = MARGIN_TOP
                return page.canvas
            }

            fun drawHeaderCell(
                c: Canvas,
                text: String,
                x: Float,
                topY: Float,
                colW: Float,
                align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
            ) {
                val innerW = (colW - 8f).toInt().coerceAtLeast(16)
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, headerTextPaint, innerW)
                    .setAlignment(align)
                    .setLineSpacing(1.0f, 1.0f)
                    .setIncludePad(false)
                    .build()
                val textY = topY + ((HEADER_H - layout.height) / 2f).coerceAtLeast(2f)
                c.save()
                c.translate(x + 4f, textY)
                layout.draw(c)
                c.restore()
            }

            fun drawCategoryTableHeader(c: Canvas) {
                val x0 = MARGIN_X
                val x1 = x0 + C_COL_NO
                val x2 = x1 + C_COL_CAT
                val x3 = x2 + C_COL_COUNT
                val x4 = x3 + C_COL_SHARE
                val x5 = x0 + TABLE_WIDTH

                c.drawRect(x0, y, x5, y + HEADER_H, navyFill)
                drawHeaderCell(c, "क्र.", x0, y, C_COL_NO, Layout.Alignment.ALIGN_CENTER)
                drawHeaderCell(c, "खर्चा कैटेगरी (Category)", x1, y, C_COL_CAT)
                drawHeaderCell(c, "एंट्री", x2, y, C_COL_COUNT, Layout.Alignment.ALIGN_CENTER)
                drawHeaderCell(c, "हिस्सा %", x3, y, C_COL_SHARE, Layout.Alignment.ALIGN_OPPOSITE)
                drawHeaderCell(c, "कुल राशि (₹)", x4, y, C_COL_AMT, Layout.Alignment.ALIGN_OPPOSITE)
                y += HEADER_H
            }

            fun drawItemizedTableHeader(c: Canvas) {
                val x0 = MARGIN_X
                val x1 = x0 + I_COL_DATE
                val x2 = x1 + I_COL_TRUCK
                val x3 = x2 + I_COL_CAT
                val x4 = x3 + I_COL_NOTE
                val x5 = x0 + TABLE_WIDTH

                c.drawRect(x0, y, x5, y + HEADER_H, navyFill)
                drawHeaderCell(c, "दिनांक", x0, y, I_COL_DATE)
                drawHeaderCell(c, "गाड़ी नंबर", x1, y, I_COL_TRUCK)
                drawHeaderCell(c, "खर्चा प्रकार", x2, y, I_COL_CAT)
                drawHeaderCell(c, "विवरण / नोट", x3, y, I_COL_NOTE)
                drawHeaderCell(c, "राशि (₹)", x4, y, I_COL_AMT, Layout.Alignment.ALIGN_OPPOSITE)
                y += HEADER_H
            }

            // --- PAGE 1 HEADER ---
            var c = startNewPage()
            c.drawText("मासिक खर्चा विवरण (Monthly Expense Report)", MARGIN_X, y + 15f, titlePaint)
            val subText = buildString {
                if (firmName.isNotBlank()) append("$firmName  •  ")
                append("अवधि: $periodLabel")
                append("  •  गाड़ी: $truckLabel")
                append("  •  दिनांक: ${formatDate(DateUtils.todayIso())}")
            }
            c.drawText(subText, MARGIN_X, y + 30f, subPaint)
            c.drawLine(MARGIN_X, y + 38f, PAGE_WIDTH - MARGIN_X, y + 38f, navyLine)
            y += 46f

            // Top 4-Card KPI Summary Strip
            val kpiH = 44f
            val kpiW = TABLE_WIDTH / 4f
            val dieselSub = if (dieselTotalLiters > 0.0) {
                "₹ ${formatIndian(dieselTotalAmt)} (${formatCompactDec(dieselTotalLiters)} L)"
            } else {
                "₹ ${formatIndian(dieselTotalAmt)}"
            }
            val kpiCards = listOf(
                Triple("कुल खर्चा ($periodLabel)", "₹ ${formatIndian(grandTotal)}", dangerRed),
                Triple("कुल खर्चा एंट्री", "${activeExpenses.size} एंट्री (${categoryRows.size} प्रकार)", navyColor),
                Triple("डीजल खर्चा", dieselSub, amberDark),
                Triple("किस्त (EMI)", "₹ ${formatIndian(emiTotalAmt)}", emeraldGreen)
            )
            c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + kpiH, zebraFill)
            c.drawRect(MARGIN_X, y, MARGIN_X + TABLE_WIDTH, y + kpiH, borderLine)
            kpiCards.forEachIndexed { idx, (lbl, valueStr, colInt) ->
                val kx = MARGIN_X + idx * kpiW
                if (idx > 0) c.drawLine(kx, y, kx, y + kpiH, gridLine)
                c.drawText(lbl, kx + 7f, y + 15f, subPaint)
                val vp = Paint().apply {
                    color = colInt
                    textSize = 10.6f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                c.drawText(valueStr, kx + 7f, y + 33f, vp)
            }
            y += kpiH + 14f

            if (activeExpenses.isEmpty()) {
                c.drawText("इस अवधि में कोई खर्चा दर्ज नहीं है।", MARGIN_X, y + 14f, cellBoldPaint)
                finishPage(c)
            } else {
                // --- SECTION 1: CATEGORY SUMMARY TABLE ---
                c.drawText("1. कैटेगरी के अनुसार खर्चा सारांश (Category Summary)", MARGIN_X, y + 10f, sectionPaint)
                y += 16f
                drawCategoryTableHeader(c)

                categoryRows.forEachIndexed { index, row ->
                    val rowH = 21f
                    if (y + rowH > PAGE_HEIGHT - MARGIN_BOTTOM - 22f) {
                        finishPage(c)
                        c = startNewPage()
                        drawCategoryTableHeader(c)
                    }
                    val x0 = MARGIN_X
                    val x1 = x0 + C_COL_NO
                    val x2 = x1 + C_COL_CAT
                    val x3 = x2 + C_COL_COUNT
                    val x4 = x3 + C_COL_SHARE
                    val x5 = x0 + TABLE_WIDTH

                    if (index % 2 == 1) c.drawRect(x0, y, x5, y + rowH, zebraFill)
                    c.drawRect(x0, y, x5, y + rowH, gridLine)
                    c.drawLine(x1, y, x1, y + rowH, gridLine)
                    c.drawLine(x2, y, x2, y + rowH, gridLine)
                    c.drawLine(x3, y, x3, y + rowH, gridLine)
                    c.drawLine(x4, y, x4, y + rowH, gridLine)

                    val pct = if (grandTotal > 0.0) (row.totalAmount / grandTotal) * 100.0 else 0.0
                    val textY = y + 14f
                    drawCentered(c, "${index + 1}", x0, C_COL_NO, textY, cellMutedPaint)
                    c.drawText(truncateText(row.displayName, cellBoldPaint, C_COL_CAT - 10f), x1 + 6f, textY, cellBoldPaint)
                    drawCentered(c, "${row.count}", x2, C_COL_COUNT, textY, cellTextPaint)
                    drawRight(c, "${formatCompactDec(pct)}%", x3, C_COL_SHARE, textY, cellMutedPaint)
                    drawRight(c, "₹ ${formatIndian(row.totalAmount)}", x4, C_COL_AMT, textY, amountRedPaint)
                    y += rowH
                }

                // Category Total Row
                run {
                    val rowH = 23f
                    if (y + rowH > PAGE_HEIGHT - MARGIN_BOTTOM - 22f) {
                        finishPage(c)
                        c = startNewPage()
                    }
                    val x0 = MARGIN_X
                    val x2 = x0 + C_COL_NO + C_COL_CAT
                    val x3 = x2 + C_COL_COUNT
                    val x4 = x3 + C_COL_SHARE
                    val x5 = x0 + TABLE_WIDTH
                    c.drawRect(x0, y, x5, y + rowH, totalFill)
                    c.drawRect(x0, y, x5, y + rowH, borderLine)
                    val textY = y + 15.5f
                    c.drawText("कुल योग (Total Expenses)", x0 + 8f, textY, cellBoldPaint)
                    drawCentered(c, "${activeExpenses.size}", x2, C_COL_COUNT, textY, cellBoldPaint)
                    drawRight(c, "100%", x3, C_COL_SHARE, textY, cellBoldPaint)
                    drawRight(c, "₹ ${formatIndian(grandTotal)}", x4, C_COL_AMT, textY, amountRedPaint)
                    y += rowH + 16f
                }

                // --- SECTION 2: ITEMIZED EXPENSES TABLE ---
                if (y + 60f > PAGE_HEIGHT - MARGIN_BOTTOM - 22f) {
                    finishPage(c)
                    c = startNewPage()
                }
                c.drawText("2. सभी खर्चों का विस्तृत विवरण (Itemized Expenses)", MARGIN_X, y + 10f, sectionPaint)
                y += 16f
                drawItemizedTableHeader(c)

                activeExpenses.forEachIndexed { index, exp ->
                    val catText = ExpenseCodeHelper.localizedName(exp.expenseName, language)
                    val cleanNote = com.example.util.StaffSalaryTagHelper.stripTag(AutoEmiManager.stripEmiTag(exp.note))
                    val detailParts = buildList {
                        if (exp.dieselLiters > 0.0) add("${formatCompactDec(exp.dieselLiters)} L")
                        if (exp.odometerKm > 0.0) add("${formatCompactDec(exp.odometerKm)} km")
                        if (cleanNote.isNotBlank()) add(cleanNote)
                        if (exp.submittedByName.isNotBlank()) add("द्वारा: ${exp.submittedByName}")
                        if (exp.status == ApprovalStatus.PENDING) add("[पेंडिंग]")
                    }
                    val noteText = detailParts.joinToString(" • ").ifBlank { "—" }

                    val catLayout = buildLayout(catText, cellBoldPaint, I_COL_CAT - 8f)
                    val noteLayout = buildLayout(noteText, cellTextPaint, I_COL_NOTE - 8f)
                    val rowH = maxOf(22f, catLayout.height + 10f, noteLayout.height + 10f)

                    if (y + rowH > PAGE_HEIGHT - MARGIN_BOTTOM - 22f) {
                        finishPage(c)
                        c = startNewPage()
                        drawItemizedTableHeader(c)
                    }

                    val x0 = MARGIN_X
                    val x1 = x0 + I_COL_DATE
                    val x2 = x1 + I_COL_TRUCK
                    val x3 = x2 + I_COL_CAT
                    val x4 = x3 + I_COL_NOTE
                    val x5 = x0 + TABLE_WIDTH

                    if (index % 2 == 1) c.drawRect(x0, y, x5, y + rowH, zebraFill)
                    c.drawRect(x0, y, x5, y + rowH, gridLine)
                    c.drawLine(x1, y, x1, y + rowH, gridLine)
                    c.drawLine(x2, y, x2, y + rowH, gridLine)
                    c.drawLine(x3, y, x3, y + rowH, gridLine)
                    c.drawLine(x4, y, x4, y + rowH, gridLine)

                    c.drawText(formatDate(exp.dateIso), x0 + 5f, y + 14f, cellTextPaint)
                    c.drawText(truncateText(exp.truckNumber.ifBlank { "—" }, cellBoldPaint, I_COL_TRUCK - 8f), x1 + 5f, y + 14f, cellBoldPaint)
                    drawLayout(c, catLayout, x2 + 4f, y + 5f)
                    drawLayout(c, noteLayout, x3 + 4f, y + 5f)
                    drawRight(c, "₹ ${formatIndian(exp.amount)}", x4, I_COL_AMT, y + 14f, amountRedPaint)
                    y += rowH
                }

                // Grand Total Footer Row
                val totalH = 25f
                if (y + totalH > PAGE_HEIGHT - MARGIN_BOTTOM - 16f) {
                    finishPage(c)
                    c = startNewPage()
                }
                val x0 = MARGIN_X
                val x4 = x0 + I_COL_DATE + I_COL_TRUCK + I_COL_CAT + I_COL_NOTE
                val x5 = x0 + TABLE_WIDTH
                c.drawRect(x0, y, x5, y + totalH, totalFill)
                c.drawRect(x0, y, x5, y + totalH, borderLine)
                c.drawText("महायोग (Grand Total — ${activeExpenses.size} खर्चे)", x0 + 8f, y + 16.5f, cellBoldPaint)
                drawRight(c, "₹ ${formatIndian(grandTotal)}", x4, I_COL_AMT, y + 16.5f, amountRedPaint)

                finishPage(c)
            }

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safePeriod = periodLabel.replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(24).ifBlank { "Monthly" }
            val pdfFile = File(reportsDir, "Monthly_Expenses_${safePeriod}_${DateUtils.todayIso()}.pdf")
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

    private fun drawCentered(canvas: Canvas, text: String, colX: Float, colW: Float, baselineY: Float, paint: Paint) {
        val tw = paint.measureText(text)
        canvas.drawText(text, colX + (colW - tw) / 2f, baselineY, paint)
    }

    private fun drawRight(canvas: Canvas, text: String, colX: Float, colW: Float, baselineY: Float, paint: Paint) {
        val tw = paint.measureText(text)
        canvas.drawText(text, colX + colW - tw - 6f, baselineY, paint)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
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
        else String.format(Locale.US, "%.1f", v).trimEnd('0').trimEnd('.')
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
