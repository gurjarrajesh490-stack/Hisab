package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.DashboardSummary
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.Fleet
import com.example.model.Trip
import com.example.util.DateUtils
import com.example.util.InrFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MonthlyPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    fun generateToCacheFile(
        context: Context,
        fleet: Fleet?,
        vehicleLabel: String,
        periodLabel: String,
        generatedBy: String,
        summary: DashboardSummary,
        trips: List<Trip>,
        expenses: List<Expense>
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeTruck = vehicleLabel.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(reportsDir, "TruckHisab_${safeTruck}_$stamp.pdf")
        FileOutputStream(file).use { out ->
            writePdf(out, fleet, vehicleLabel, periodLabel, generatedBy, summary, trips, expenses)
        }
        return file
    }

    fun writePdf(
        outputStream: OutputStream,
        fleet: Fleet?,
        vehicleLabel: String,
        periodLabel: String,
        generatedBy: String,
        summary: DashboardSummary,
        trips: List<Trip>,
        expenses: List<Expense>
    ) {
        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F1E36") }
        val saffronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
        val emeraldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#059669") }
        val crimsonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC2626") }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 10f
        }
        val sectionHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1E36")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }

        fun startNextPage() {
            // Draw page footer
            canvas.drawText(
                "Truck Hisab - Page $pageNumber",
                MARGIN,
                PAGE_HEIGHT - 18f,
                mutedPaint
            )
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 40f) {
                startNextPage()
            }
        }

        // --- HEADER BANNER ---
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 74f, 8f, 8f, navyPaint)
        canvas.drawRect(MARGIN, y + 68f, PAGE_WIDTH - MARGIN, y + 74f, saffronPaint)
        val fleetTitle = fleet?.fleetName?.ifBlank { "Truck Hisab Report" } ?: "Truck Hisab Report"
        canvas.drawText(fleetTitle, MARGIN + 16f, y + 26f, titlePaint)
        canvas.drawText("Monthly Commercial Transport Hisab & 3-Partner Settlement", MARGIN + 16f, y + 42f, subtitleWhitePaint)
        canvas.drawText(
            "Vehicle: $vehicleLabel   |   Period: $periodLabel",
            MARGIN + 16f,
            y + 58f,
            subtitleWhitePaint
        )
        y += 88f

        val generatedDateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date())
        canvas.drawText("Generated on $generatedDateStr by $generatedBy", MARGIN, y, mutedPaint)
        y += 18f

        // --- 4 KPI SUMMARY CARDS ---
        val boxW = (CONTENT_WIDTH - 18f) / 4f
        val boxH = 54f
        val kpis = listOf(
            Triple("Total Bhada (${summary.tripCount} Trips)", InrFormatter.formatPdf(summary.totalBhada), emeraldPaint.color),
            Triple("Total Kharcha (${summary.expenseCount})", InrFormatter.formatPdf(summary.totalKharcha), crimsonPaint.color),
            Triple("Net Bachat / Profit", InrFormatter.formatPdf(summary.netProfit), if (summary.netProfit >= 0) emeraldPaint.color else crimsonPaint.color),
            Triple("1/3rd Partner Share", InrFormatter.formatPdf(summary.perPartnerShare), navyPaint.color)
        )
        kpis.forEachIndexed { idx, (label, value, accentColor) ->
            val left = MARGIN + idx * (boxW + 6f)
            canvas.drawRoundRect(left, y, left + boxW, y + boxH, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(left, y, left + boxW, y + boxH, 6f, 6f, borderPaint)
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(label.take(22), left + 8f, y + 18f, mutedPaint)
            canvas.drawText(value, left + 8f, y + 40f, valPaint)
        }
        y += boxH + 10f

        // FASTag & Pending strip
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, 4f, 4f, softBgPaint)
        canvas.drawText(
            "FASTag Wallet Balance: ${InrFormatter.formatPdf(summary.fastagBalanceAllTime)}   |   " +
                "Pending Bhada: ${InrFormatter.formatPdf(summary.totalPendingBhada)}   |   " +
                "Truck Bank Net: ${InrFormatter.formatPdf(summary.truckBankNet)}",
            MARGIN + 10f,
            y + 17f,
            bodyBoldPaint
        )
        y += 40f

        // --- PARTNER-WISE 1/3RD SETTLEMENT TABLE ---
        ensureSpace(140f)
        canvas.drawText("1. Partner-wise 1/3rd Equal Settlement", MARGIN, y, sectionHeaderPaint)
        y += 12f

        val pCols = floatArrayOf(MARGIN, MARGIN + 125f, MARGIN + 225f, MARGIN + 315f, MARGIN + 410f)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, navyPaint)
        val headerWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Partner", pCols[0] + 6f, y + 14f, headerWhite)
        canvas.drawText("Collected", pCols[1] + 4f, y + 14f, headerWhite)
        canvas.drawText("Paid (Pocket)", pCols[2] + 4f, y + 14f, headerWhite)
        canvas.drawText("1/3rd Share", pCols[3] + 4f, y + 14f, headerWhite)
        canvas.drawText("Final Pay / Receive", pCols[4] + 4f, y + 14f, headerWhite)
        y += 20f

        summary.partnerRows.forEachIndexed { idx, row ->
            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, softBgPaint)
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, borderPaint)
            canvas.drawText(row.displayName.take(20), pCols[0] + 6f, y + 14f, bodyBoldPaint)
            canvas.drawText(InrFormatter.formatPdf(row.collectedBhada), pCols[1] + 4f, y + 14f, bodyPaint)
            canvas.drawText(InrFormatter.formatPdf(row.paidKharcha), pCols[2] + 4f, y + 14f, bodyPaint)
            canvas.drawText(InrFormatter.formatPdf(row.equalShare), pCols[3] + 4f, y + 14f, bodyPaint)
            val statusStr = when {
                row.settlementDelta > 1.0 -> "Gives ${InrFormatter.formatPdf(row.settlementDelta)}"
                row.settlementDelta < -1.0 -> "Gets ${InrFormatter.formatPdf(-row.settlementDelta)}"
                else -> "Settled (Rs. 0)"
            }
            val statusPaint = Paint(bodyBoldPaint).apply {
                color = when {
                    row.settlementDelta > 1.0 -> crimsonPaint.color
                    row.settlementDelta < -1.0 -> emeraldPaint.color
                    else -> navyPaint.color
                }
            }
            canvas.drawText(statusStr, pCols[4] + 4f, y + 14f, statusPaint)
            y += 20f
        }
        y += 10f

        // Exact Settlement Transfer Instructions
        if (summary.transfers.isEmpty()) {
            canvas.drawText("Hisab Barabar Hai (All 3 partners are settled).", MARGIN + 4f, y + 10f, bodyBoldPaint)
            y += 22f
        } else {
            summary.transfers.forEach { t ->
                ensureSpace(18f)
                canvas.drawText(
                    "-> ${t.fromName} gives ${InrFormatter.formatPdf(t.amount)} to ${t.toName}",
                    MARGIN + 6f,
                    y + 10f,
                    bodyBoldPaint
                )
                y += 16f
            }
            y += 8f
        }

        // --- CATEGORY-WISE KHARCHA BREAKDOWN ---
        ensureSpace(70f)
        canvas.drawText("2. Category-wise Kharcha Breakdown", MARGIN, y, sectionHeaderPaint)
        y += 12f

        if (summary.categoryBreakdown.isEmpty()) {
            canvas.drawText("Is period mein koi kharcha entry nahi hai.", MARGIN + 4f, y + 12f, mutedPaint)
            y += 24f
        } else {
            val cCols = floatArrayOf(MARGIN, MARGIN + 275f, MARGIN + 355f, MARGIN + 435f)
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, navyPaint)
            canvas.drawText("Expense Category", cCols[0] + 6f, y + 14f, headerWhite)
            canvas.drawText("Entries / Info", cCols[1] + 4f, y + 14f, headerWhite)
            canvas.drawText("Amount", cCols[2] + 4f, y + 14f, headerWhite)
            canvas.drawText("Share %", cCols[3] + 4f, y + 14f, headerWhite)
            y += 20f

            summary.categoryBreakdown.forEachIndexed { idx, row ->
                ensureSpace(22f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, softBgPaint)
                }
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, borderPaint)
                val catLabel = row.category.label.take(46)
                val infoStr = if (row.category == ExpenseCategory.DIESEL_FUEL && row.totalLitres > 0) {
                    "${row.count} (${InrFormatter.formatDecimal(row.totalLitres)} L)"
                } else if (row.includesWalletOnly) {
                    "${row.count} (FASTag)"
                } else {
                    "${row.count} entries"
                }
                canvas.drawText(catLabel, cCols[0] + 6f, y + 14f, bodyPaint)
                canvas.drawText(infoStr, cCols[1] + 4f, y + 14f, mutedPaint)
                canvas.drawText(InrFormatter.formatPdf(row.totalAmount), cCols[2] + 4f, y + 14f, bodyBoldPaint)
                canvas.drawText("${(row.percentageOfTotal * 100).toInt()}%", cCols[3] + 4f, y + 14f, bodyPaint)
                y += 20f
            }
            y += 14f
        }

        // --- TRIPS SUMMARY TABLE ---
        ensureSpace(64f)
        canvas.drawText("3. Trips / Bhada Register (${trips.size})", MARGIN, y, sectionHeaderPaint)
        y += 12f
        if (trips.isEmpty()) {
            canvas.drawText("Is period mein koi trip entry nahi hai.", MARGIN + 4f, y + 12f, mutedPaint)
            y += 22f
        } else {
            val tCols = floatArrayOf(MARGIN, MARGIN + 66f, MARGIN + 195f, MARGIN + 300f, MARGIN + 390f, MARGIN + 462f)
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, navyPaint)
            canvas.drawText("Date", tCols[0] + 4f, y + 14f, headerWhite)
            canvas.drawText("Route & Party", tCols[1] + 4f, y + 14f, headerWhite)
            canvas.drawText("Weight x Rate", tCols[2] + 4f, y + 14f, headerWhite)
            canvas.drawText("Bhada", tCols[3] + 4f, y + 14f, headerWhite)
            canvas.drawText("Status", tCols[4] + 4f, y + 14f, headerWhite)
            canvas.drawText("Added By", tCols[5] + 4f, y + 14f, headerWhite)
            y += 20f

            trips.forEachIndexed { idx, trip ->
                ensureSpace(24f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, softBgPaint)
                }
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, borderPaint)
                canvas.drawText(DateUtils.formatIsoDisplay(trip.dateIso).take(11), tCols[0] + 4f, y + 14f, mutedPaint)
                canvas.drawText("${trip.fromLocation}->${trip.toLocation} (${trip.partyName})".take(25), tCols[1] + 4f, y + 14f, bodyPaint)
                canvas.drawText("${InrFormatter.formatDecimal(trip.weightTons)}T x ${InrFormatter.formatDecimal(trip.ratePerTon)}", tCols[2] + 4f, y + 14f, mutedPaint)
                canvas.drawText(InrFormatter.formatPdf(trip.totalBhada), tCols[3] + 4f, y + 14f, bodyBoldPaint)
                canvas.drawText(trip.paymentStatus, tCols[4] + 4f, y + 14f, bodyPaint)
                canvas.drawText(trip.addedBy.take(11), tCols[5] + 4f, y + 14f, mutedPaint)
                y += 22f
            }
            y += 14f
        }

        // --- EXPENSES REGISTER TABLE ---
        ensureSpace(64f)
        canvas.drawText("4. Detailed Kharcha Register (${expenses.size})", MARGIN, y, sectionHeaderPaint)
        y += 12f
        if (expenses.isEmpty()) {
            canvas.drawText("Is period mein koi kharcha entry nahi hai.", MARGIN + 4f, y + 12f, mutedPaint)
            y += 22f
        } else {
            val eCols = floatArrayOf(MARGIN, MARGIN + 66f, MARGIN + 235f, MARGIN + 335f, MARGIN + 415f, MARGIN + 475f)
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, navyPaint)
            canvas.drawText("Date", eCols[0] + 4f, y + 14f, headerWhite)
            canvas.drawText("Category", eCols[1] + 4f, y + 14f, headerWhite)
            canvas.drawText("Paid By", eCols[2] + 4f, y + 14f, headerWhite)
            canvas.drawText("Amount", eCols[3] + 4f, y + 14f, headerWhite)
            canvas.drawText("Truck", eCols[4] + 4f, y + 14f, headerWhite)
            canvas.drawText("By", eCols[5] + 4f, y + 14f, headerWhite)
            y += 20f

            expenses.forEachIndexed { idx, exp ->
                ensureSpace(24f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, softBgPaint)
                }
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, borderPaint)
                val paidLabel = fleet?.displayNameForKey(exp.paidBy) ?: exp.paidBy
                val catText = if (exp.litres != null && exp.litres > 0) {
                    "${ExpenseCategory.fromLabel(exp.category).shortLabel} (${InrFormatter.formatDecimal(exp.litres)}L)"
                } else {
                    ExpenseCategory.fromLabel(exp.category).shortLabel
                }
                canvas.drawText(DateUtils.formatIsoDisplay(exp.dateIso).take(11), eCols[0] + 4f, y + 14f, mutedPaint)
                canvas.drawText(catText.take(30), eCols[1] + 4f, y + 14f, bodyPaint)
                canvas.drawText(paidLabel.take(16), eCols[2] + 4f, y + 14f, bodyPaint)
                canvas.drawText(InrFormatter.formatPdf(exp.amount), eCols[3] + 4f, y + 14f, bodyBoldPaint)
                canvas.drawText(exp.vehicleNumber.take(11), eCols[4] + 4f, y + 14f, mutedPaint)
                canvas.drawText(exp.addedBy.take(9), eCols[5] + 4f, y + 14f, mutedPaint)
                y += 22f
            }
        }

        // Final Page Footer
        canvas.drawText(
            "Truck Hisab - Page $pageNumber   |   100% Partner Transparent Ledger",
            MARGIN,
            PAGE_HEIGHT - 18f,
            mutedPaint
        )
        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    fun buildSharePdfIntent(context: Context, pdfFile: File, periodLabel: String): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Truck Hisab Report - $periodLabel")
            putExtra(Intent.EXTRA_TEXT, "Monthly Truck Hisab aur 3-Partner Settlement PDF ($periodLabel).")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
