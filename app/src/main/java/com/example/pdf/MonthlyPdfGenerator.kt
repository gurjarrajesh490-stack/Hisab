package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AuditLedgerEntry
import com.example.model.FleetSummary
import com.example.model.FleetWorkspace
import com.example.model.OwnerWithdrawal
import com.example.util.DateUtils
import com.example.util.InrFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MonthlyPdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    suspend fun generateAndGetUri(
        context: Context,
        workspace: FleetWorkspace,
        periodLabel: String,
        filterSummary: String,
        summary: FleetSummary,
        ledgerEntries: List<AuditLedgerEntry>,
        ownerWithdrawals: List<OwnerWithdrawal>
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN

            val navyPaint = Paint().apply { color = Color.parseColor("#0F1E36"); style = Paint.Style.FILL }
            val softBgPaint = Paint().apply { color = Color.parseColor("#F1F5F9"); style = Paint.Style.FILL }
            val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subTitlePaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 10f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0F1E36")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.5f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 8.5f
                isAntiAlias = true
            }
            val greenPaint = Paint().apply {
                color = Color.parseColor("#047857")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val redPaint = Paint().apply {
                color = Color.parseColor("#B91C1C")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > PAGE_HEIGHT - MARGIN) {
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN
                }
            }

            fun drawHeaderBanner(c: Canvas) {
                c.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 8f, 8f, navyPaint)
                c.drawText(
                    "${workspace.firmName.ifBlank { "Truck Hisab" }} — Fleet Audit Report",
                    MARGIN + 14f,
                    y + 24f,
                    titlePaint
                )
                c.drawText("Period: $periodLabel  |  $filterSummary", MARGIN + 14f, y + 41f, subTitlePaint)
                c.drawText(
                    "Owner: ${workspace.ownerName} (${workspace.ownerEmail})  |  Generated: ${DateUtils.formatDisplayDate(DateUtils.todayIso())}",
                    MARGIN + 14f,
                    y + 55f,
                    subTitlePaint
                )
                y += 80f
            }

            drawHeaderBanner(canvas)

            // 1. Fleet Financial Overview
            canvas.drawText("1. Fleet Summary (Approved Figures)", MARGIN, y, sectionPaint)
            y += 14f
            canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 54f, 6f, 6f, softBgPaint)
            val colW = CONTENT_WIDTH / 4f
            val kpis = listOf(
                "Total Bhada" to InrFormatter.format(summary.totalBhada),
                "Approved Kharcha" to InrFormatter.format(summary.totalApprovedExpenses),
                "Net Truck Profit" to InrFormatter.format(summary.netOperatingProfit),
                "Owner Nikasi (Sep.)" to InrFormatter.format(summary.totalOwnerNikasi)
            )
            kpis.forEachIndexed { idx, (label, value) ->
                val x = MARGIN + idx * colW + 10f
                canvas.drawText(label, x, y + 18f, mutedPaint)
                val valPaint = when (idx) {
                    1 -> redPaint
                    2 -> if (summary.netOperatingProfit >= 0) greenPaint else redPaint
                    else -> boldBodyPaint
                }
                canvas.drawText(value, x, y + 38f, valPaint)
            }
            y += 68f

            // 2. Truck-wise Breakdown
            if (summary.truckStats.isNotEmpty()) {
                ensureSpace(50f)
                canvas.drawText("2. Truck-Wise (Gaadi) Profit & Pending Summary", MARGIN, y, sectionPaint)
                y += 14f
                canvas.drawText("Truck Number", MARGIN, y, boldBodyPaint)
                canvas.drawText("Total Bhada", MARGIN + 140f, y, boldBodyPaint)
                canvas.drawText("Appr. Kharcha", MARGIN + 245f, y, boldBodyPaint)
                canvas.drawText("Pending", MARGIN + 355f, y, boldBodyPaint)
                canvas.drawText("Net Profit", MARGIN + 445f, y, boldBodyPaint)
                y += 6f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 13f

                summary.truckStats.forEach { st ->
                    ensureSpace(18f)
                    canvas.drawText(st.truck.truckNumber.take(20), MARGIN, y, boldBodyPaint)
                    canvas.drawText(InrFormatter.format(st.totalBhada), MARGIN + 140f, y, bodyPaint)
                    canvas.drawText(InrFormatter.format(st.totalApprovedExpenses), MARGIN + 245f, y, redPaint)
                    canvas.drawText("${st.pendingExpenseCount} (${InrFormatter.format(st.pendingExpenseAmount)})", MARGIN + 355f, y, mutedPaint)
                    canvas.drawText(
                        InrFormatter.format(st.netProfit),
                        MARGIN + 445f,
                        y,
                        if (st.netProfit >= 0) greenPaint else redPaint
                    )
                    y += 16f
                }
                y += 10f
            }

            // 3. Staff Cash-in-Hand Summary
            if (summary.staffCashSummaries.isNotEmpty()) {
                ensureSpace(50f)
                canvas.drawText("3. Staff Cash-in-Hand (Malik Ko Dena Baaki)", MARGIN, y, sectionPaint)
                y += 14f
                canvas.drawText("Staff", MARGIN, y, boldBodyPaint)
                canvas.drawText("Nagad Bhada", MARGIN + 150f, y, boldBodyPaint)
                canvas.drawText("Appr. Exp", MARGIN + 250f, y, boldBodyPaint)
                canvas.drawText("Handover Ok", MARGIN + 345f, y, boldBodyPaint)
                canvas.drawText("Cash in Hand", MARGIN + 445f, y, boldBodyPaint)
                y += 6f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 13f

                summary.staffCashSummaries.forEach { st ->
                    ensureSpace(18f)
                    canvas.drawText("${st.staffName.take(18)} (${st.designation})", MARGIN, y, bodyPaint)
                    canvas.drawText(InrFormatter.format(st.nagadBhadaCollected), MARGIN + 150f, y, bodyPaint)
                    canvas.drawText(InrFormatter.format(st.approvedExpensesPaid), MARGIN + 250f, y, bodyPaint)
                    canvas.drawText(InrFormatter.format(st.approvedHandoverGiven), MARGIN + 345f, y, bodyPaint)
                    canvas.drawText(
                        InrFormatter.format(st.cashInHand),
                        MARGIN + 445f,
                        y,
                        if (st.cashInHand > 0) redPaint else greenPaint
                    )
                    y += 16f
                }
                y += 10f
            }

            // 4. Partner Profit Breakdown
            if (summary.partnerBreakdowns.isNotEmpty()) {
                ensureSpace(50f)
                canvas.drawText("4. Partners Share & Investment", MARGIN, y, sectionPaint)
                y += 14f
                summary.partnerBreakdowns.forEach { pb ->
                    ensureSpace(18f)
                    val line = "${pb.partner.partnerName} (${pb.partner.linkedTruckNumber}) | Share: ${InrFormatter.formatPercent(pb.partner.sharePercent)} | Invest: ${InrFormatter.format(pb.partner.investmentAmount)} | Profit Share: ${InrFormatter.format(pb.partnerProfitShare)}"
                    canvas.drawText(line.take(98), MARGIN, y, bodyPaint)
                    y += 15f
                }
                y += 10f
            }

            // 5. Filtered Audit Ledger
            ensureSpace(50f)
            canvas.drawText("5. Detailed Audit Ledger (${ledgerEntries.size} entries)", MARGIN, y, sectionPaint)
            y += 14f
            canvas.drawText("Date", MARGIN, y, boldBodyPaint)
            canvas.drawText("Truck", MARGIN + 65f, y, boldBodyPaint)
            canvas.drawText("Type / Item", MARGIN + 145f, y, boldBodyPaint)
            canvas.drawText("By / Status", MARGIN + 305f, y, boldBodyPaint)
            canvas.drawText("Amount", MARGIN + 460f, y, boldBodyPaint)
            y += 6f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 13f

            ledgerEntries.take(200).forEach { entry ->
                ensureSpace(18f)
                when (entry) {
                    is AuditLedgerEntry.ExpenseEntry -> {
                        val e = entry.expense
                        canvas.drawText(DateUtils.formatDisplayDate(e.dateIso).take(11), MARGIN, y, bodyPaint)
                        canvas.drawText(e.truckNumber.take(12), MARGIN + 65f, y, bodyPaint)
                        canvas.drawText("Kharcha: ${e.expenseName}".take(26), MARGIN + 145f, y, bodyPaint)
                        canvas.drawText("${e.submittedByName.take(12)} [${e.status}]", MARGIN + 305f, y, mutedPaint)
                        canvas.drawText("-${InrFormatter.format(if (e.status == "APPROVED") e.approvedAmount else e.amount)}", MARGIN + 460f, y, redPaint)
                    }
                    is AuditLedgerEntry.BhadaItem -> {
                        val b = entry.bhada
                        canvas.drawText(DateUtils.formatDisplayDate(b.dateIso).take(11), MARGIN, y, bodyPaint)
                        canvas.drawText(b.truckNumber.take(12), MARGIN + 65f, y, bodyPaint)
                        canvas.drawText("Bhada: ${b.partyName}".take(26), MARGIN + 145f, y, bodyPaint)
                        canvas.drawText("${b.collectedByName.take(12)} [CASH/BILL]", MARGIN + 305f, y, mutedPaint)
                        canvas.drawText("+${InrFormatter.format(b.amount)}", MARGIN + 460f, y, greenPaint)
                    }
                    is AuditLedgerEntry.HandoverItem -> {
                        val h = entry.handover
                        canvas.drawText(DateUtils.formatDisplayDate(h.dateIso).take(11), MARGIN, y, bodyPaint)
                        canvas.drawText(h.truckNumber.take(12), MARGIN + 65f, y, bodyPaint)
                        canvas.drawText("Handover (${h.mode})".take(26), MARGIN + 145f, y, bodyPaint)
                        canvas.drawText("${h.staffName.take(12)} [${h.status}]", MARGIN + 305f, y, mutedPaint)
                        canvas.drawText(InrFormatter.format(h.amount), MARGIN + 460f, y, boldBodyPaint)
                    }
                    is AuditLedgerEntry.SupplierItem -> {
                        val s = entry.entry
                        canvas.drawText(DateUtils.formatDisplayDate(s.dateIso).take(11), MARGIN, y, bodyPaint)
                        canvas.drawText(s.truckNumber.take(12), MARGIN + 65f, y, bodyPaint)
                        canvas.drawText("Supplier: ${s.itemTitle}".take(26), MARGIN + 145f, y, bodyPaint)
                        canvas.drawText("${s.supplierName.take(12)} [${s.status}]", MARGIN + 305f, y, mutedPaint)
                        canvas.drawText(InrFormatter.format(s.amount), MARGIN + 460f, y, boldBodyPaint)
                    }
                }
                y += 15f
            }

            if (ownerWithdrawals.isNotEmpty()) {
                y += 10f
                ensureSpace(40f)
                canvas.drawText("6. Owner Salary / Personal Nikasi (Separate from Truck Expenses)", MARGIN, y, sectionPaint)
                y += 14f
                ownerWithdrawals.take(50).forEach { w ->
                    ensureSpace(16f)
                    canvas.drawText(
                        "${DateUtils.formatDisplayDate(w.dateIso)}  |  ${w.category} (${w.mode})  |  ${InrFormatter.format(w.amount)}  ${w.note.take(36)}",
                        MARGIN,
                        y,
                        bodyPaint
                    )
                    y += 14f
                }
            }

            doc.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = workspace.firmName.replace(Regex("[^A-Za-z0-9]+"), "_").ifBlank { "TruckHisab" }
            val pdfFile = File(reportsDir, "${safeName}_Report_${DateUtils.todayIso()}.pdf")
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
}
