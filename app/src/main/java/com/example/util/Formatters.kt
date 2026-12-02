package com.example.util

import com.example.model.CategoryBreakdownRow
import com.example.model.DashboardSummary
import com.example.model.DateFilterMode
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.Fleet
import com.example.model.PartnerKeys
import com.example.model.PartnerSettlementRow
import com.example.model.SettlementTransfer
import com.example.model.Trip
import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object InrFormatter {
    /**
     * Formats numbers using Indian numbering system: e.g., 125450 -> "₹1,25,450",
     * -4500.5 -> "-₹4,500.50"
     */
    fun format(amount: Double, showDecimals: Boolean = false): String {
        val negative = amount < -0.004
        val absVal = abs(amount)
        val rounded = if (showDecimals) {
            (absVal * 100.0).roundToLong() / 100.0
        } else {
            absVal.roundToLong().toDouble()
        }

        val wholePart = rounded.toLong()
        val fracPart = ((rounded - wholePart) * 100.0).roundToLong()
        val formattedWhole = formatIndianInteger(wholePart)

        val numberStr = if (showDecimals && fracPart > 0) {
            "$formattedWhole.${fracPart.toString().padStart(2, '0')}"
        } else if (showDecimals) {
            "$formattedWhole.00"
        } else {
            formattedWhole
        }
        return if (negative) "-₹$numberStr" else "₹$numberStr"
    }

    /** Formats ASCII-safe INR for PDFs when rupee glyph may vary across OEM PDF fonts */
    fun formatPdf(amount: Double): String {
        val negative = amount < -0.004
        val wholePart = abs(amount).roundToLong()
        val formattedWhole = formatIndianInteger(wholePart)
        return if (negative) "-Rs. $formattedWhole" else "Rs. $formattedWhole"
    }

    private fun formatIndianInteger(number: Long): String {
        val digits = number.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.substring(digits.length - 3)
        val remaining = digits.substring(0, digits.length - 3)
        val sb = StringBuilder()
        var rem = remaining
        while (rem.length > 2) {
            sb.insert(0, "," + rem.substring(rem.length - 2))
            rem = rem.substring(0, rem.length - 2)
        }
        if (rem.isNotEmpty()) {
            sb.insert(0, rem)
        }
        sb.append(",").append(lastThree)
        return sb.toString()
    }

    fun formatDecimal(value: Double): String {
        val df = DecimalFormat("#,##0.##")
        return df.format(value)
    }
}

object DateUtils {
    private val isoFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val displayDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy", Locale("en", "IN"))
    }
    private val shortDateTimeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM, hh:mm a", Locale("en", "IN"))
    }
    private val monthYearFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM yyyy", Locale("en", "IN"))
    }

    fun todayIso(): String = isoFormat.get()!!.format(Date())

    fun millisToIso(millis: Long): String = isoFormat.get()!!.format(Date(millis))

    fun isoToMillis(iso: String): Long {
        return try {
            isoFormat.get()!!.parse(iso)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun formatIsoDisplay(iso: String): String {
        return try {
            val date = isoFormat.get()!!.parse(iso) ?: return iso
            displayDateFormat.get()!!.format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatTimestamp(timestamp: Timestamp?, fallbackIso: String): String {
        val date = timestamp?.toDate()
        return if (date != null) {
            shortDateTimeFormat.get()!!.format(date)
        } else {
            formatIsoDisplay(fallbackIso)
        }
    }

    fun currentMonthRange(): Pair<String, String> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val start = isoFormat.get()!!.format(cal.time)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val end = isoFormat.get()!!.format(cal.time)
        return start to end
    }

    fun lastMonthRange(): Pair<String, String> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val start = isoFormat.get()!!.format(cal.time)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val end = isoFormat.get()!!.format(cal.time)
        return start to end
    }

    fun periodLabel(mode: DateFilterMode, startIso: String, endIso: String): String {
        return when (mode) {
            DateFilterMode.CURRENT_MONTH -> {
                val cal = Calendar.getInstance()
                "Is Mahine (${monthYearFormat.get()!!.format(cal.time)})"
            }
            DateFilterMode.LAST_MONTH -> {
                val cal = Calendar.getInstance()
                cal.add(Calendar.MONTH, -1)
                "Pichhla Mahina (${monthYearFormat.get()!!.format(cal.time)})"
            }
            DateFilterMode.CUSTOM_RANGE -> {
                "${formatIsoDisplay(startIso)} - ${formatIsoDisplay(endIso)}"
            }
        }
    }
}

object HisabCalculator {

    /**
     * Computes full financial summary, FASTag wallet balance (all-time for selected vehicle(s)),
     * Category-wise breakdown (including Diesel litres), and 3-Partner 1/3rd Equal Settlement.
     */
    fun calculate(
        fleet: Fleet?,
        allVehicleExpenses: List<Expense>,
        filteredTrips: List<Trip>,
        filteredExpenses: List<Expense>
    ): DashboardSummary {
        // 1. Gross Bhada, Cash Collected & Pending
        val totalBhada = filteredTrips.sumOf { it.totalBhada }
        val totalCollectedCash = filteredTrips.sumOf { it.cashCollectedSoFar() }
        val totalPendingBhada = filteredTrips.sumOf {
            if (it.paymentStatus == "Paid") 0.0 else it.balancePending
        }

        // 2. Total Kharcha (Cash outflow: excludes Toll Cut paid via FASTag Wallet so Recharge + Cut aren't double-counted)
        val totalKharcha = filteredExpenses
            .filter {
                !(it.category == ExpenseCategory.TOLL_FASTAG_CUT.label &&
                    it.paidBy == PartnerKeys.FASTAG_WALLET)
            }
            .sumOf { it.amount }

        val netProfit = totalBhada - totalKharcha
        val perPartnerShare = netProfit / 3.0

        // 3. FASTag Wallet Balance (All-time for selected truck(s))
        val allTimeRecharge = allVehicleExpenses
            .filter { it.category == ExpenseCategory.FASTAG_RECHARGE.label }
            .sumOf { it.amount }
        val allTimeFastagCut = allVehicleExpenses
            .filter {
                it.category == ExpenseCategory.TOLL_FASTAG_CUT.label &&
                    it.paidBy == PartnerKeys.FASTAG_WALLET
            }
            .sumOf { it.amount }
        val fastagBalanceAllTime = allTimeRecharge - allTimeFastagCut

        val fastagRechargeInPeriod = filteredExpenses
            .filter { it.category == ExpenseCategory.FASTAG_RECHARGE.label }
            .sumOf { it.amount }
        val fastagTollCutInPeriod = filteredExpenses
            .filter {
                it.category == ExpenseCategory.TOLL_FASTAG_CUT.label &&
                    it.paidBy == PartnerKeys.FASTAG_WALLET
            }
            .sumOf { it.amount }

        // 4. Truck Bank Account & Driver Cash tracking
        val bankCollected = filteredTrips
            .filter { it.receivedBy == PartnerKeys.TRUCK_BANK }
            .sumOf { it.cashCollectedSoFar() }
        val bankPaid = filteredExpenses
            .filter { it.paidBy == PartnerKeys.TRUCK_BANK }
            .sumOf { it.amount }
        val truckBankNet = bankCollected - bankPaid

        val driverCashPaid = filteredExpenses
            .filter { it.paidBy == PartnerKeys.DRIVER_CASH }
            .sumOf { it.amount }

        // 5. Partner-wise 1/3rd Equal Settlement
        // Each partner's actual pocket position = cash collected - pocket expenses paid.
        // Settling every partner to the mean partner cash position equalizes all 3 partners' 1/3rd share fairly!
        val partnerNetList = PartnerKeys.PARTNER_ONLY.map { key ->
            val collected = filteredTrips
                .filter { it.receivedBy == key }
                .sumOf { it.cashCollectedSoFar() }
            val paid = filteredExpenses
                .filter { it.paidBy == key }
                .sumOf { it.amount }
            Triple(key, collected, paid)
        }

        val totalPartnerNetCash = partnerNetList.sumOf { (_, collected, paid) -> collected - paid }
        val equalPartnerCashShare = totalPartnerNetCash / 3.0

        val partnerRows = partnerNetList.map { (key, collected, paid) ->
            val netHeld = collected - paid
            val delta = netHeld - equalPartnerCashShare
            PartnerSettlementRow(
                partnerKey = key,
                displayName = fleet?.displayNameForKey(key) ?: key,
                collectedBhada = collected,
                paidKharcha = paid,
                netCashHeld = netHeld,
                equalShare = equalPartnerCashShare,
                settlementDelta = delta
            )
        }

        val transfers = computeMinimalTransfers(partnerRows)

        // 6. Category-wise Expense Breakdown (all non-zero categories sorted highest first)
        val totalCategoryDisplaySum = filteredExpenses.sumOf { it.amount }.coerceAtLeast(1.0)
        val categoryBreakdown = ExpenseCategory.entries.mapNotNull { cat ->
            val rows = filteredExpenses.filter { it.category == cat.label }
            if (rows.isEmpty()) return@mapNotNull null
            val sum = rows.sumOf { it.amount }
            val litres = rows.sumOf { it.litres ?: 0.0 }
            val walletOnly = cat == ExpenseCategory.TOLL_FASTAG_CUT &&
                rows.all { it.paidBy == PartnerKeys.FASTAG_WALLET }
            CategoryBreakdownRow(
                category = cat,
                totalAmount = sum,
                count = rows.size,
                totalLitres = litres,
                includesWalletOnly = walletOnly,
                percentageOfTotal = (sum / totalCategoryDisplaySum).toFloat().coerceIn(0f, 1f)
            )
        }.sortedByDescending { it.totalAmount }

        return DashboardSummary(
            tripCount = filteredTrips.size,
            expenseCount = filteredExpenses.size,
            totalBhada = totalBhada,
            totalCollectedCash = totalCollectedCash,
            totalPendingBhada = totalPendingBhada,
            totalKharcha = totalKharcha,
            netProfit = netProfit,
            perPartnerShare = perPartnerShare,
            fastagBalanceAllTime = fastagBalanceAllTime,
            fastagRechargeInPeriod = fastagRechargeInPeriod,
            fastagTollCutInPeriod = fastagTollCutInPeriod,
            truckBankNet = truckBankNet,
            driverCashPaid = driverCashPaid,
            partnerRows = partnerRows,
            transfers = transfers,
            categoryBreakdown = categoryBreakdown
        )
    }

    private fun computeMinimalTransfers(rows: List<PartnerSettlementRow>): List<SettlementTransfer> {
        data class Balance(val key: String, val name: String, var amount: Double)

        val givers = rows.filter { it.settlementDelta > 1.0 }
            .map { Balance(it.partnerKey, it.displayName, it.settlementDelta) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val receivers = rows.filter { it.settlementDelta < -1.0 }
            .map { Balance(it.partnerKey, it.displayName, abs(it.settlementDelta)) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val transfers = mutableListOf<SettlementTransfer>()
        var gIdx = 0
        var rIdx = 0

        while (gIdx < givers.size && rIdx < receivers.size) {
            val giver = givers[gIdx]
            val receiver = receivers[rIdx]
            val settled = minOf(giver.amount, receiver.amount)
            if (settled >= 1.0) {
                transfers.add(
                    SettlementTransfer(
                        fromPartnerKey = giver.key,
                        fromName = giver.name,
                        toPartnerKey = receiver.key,
                        toName = receiver.name,
                        amount = settled
                    )
                )
            }
            giver.amount -= settled
            receiver.amount -= settled
            if (giver.amount < 1.0) gIdx++
            if (receiver.amount < 1.0) rIdx++
        }
        return transfers
    }
}
