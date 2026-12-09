package com.example.util

import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.MaterialTypes
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.UserRoles
import java.util.Locale
import kotlin.math.abs

enum class PaymentMatchStatus {
    MATCHED,          // Cash & PhonePe match between Party/Owner and Driver records
    MISMATCH,         // Difference found between Party/Owner payment and Driver's Nagad/PhonePe entry
    DRIVER_ONLY,      // Driver entered Nagad/PhonePe; Party/Owner has not separately recorded payment yet
    PARTY_ONLY,       // Party/Owner recorded payment; no Driver entry on this date/account yet
    NO_PAYMENT        // Credit trip — no payment entered yet
}

data class SupplierStatementRow(
    val id: String,
    val dateIso: String,
    val isFirstRowOfDateGroup: Boolean,
    val truckNumber: String,
    val materialLabel: String,
    val loadingLocation: String,
    val unloadingLocation: String,
    val weightRateLabel: String,
    val totalAmount: Double,
    val cashAmount: Double,
    val phonePeAmount: Double,
    val bankAmount: Double,
    val isDriverReportedPayment: Boolean,
    val isPendingPartyPayment: Boolean,
    val driverCashForDate: Double,
    val driverPhonePeForDate: Double,
    val partyCashForDate: Double,
    val partyPhonePeForDate: Double,
    val matchStatus: PaymentMatchStatus,
    val sourceTag: String
)

data class SupplierMatchedLedger(
    val rows: List<SupplierStatementRow>,
    val tripCount: Int,
    val totalMalAmount: Double,
    val totalCashPaid: Double,
    val totalPhonePePaid: Double,
    val totalBankPaid: Double,
    val totalPaid: Double,
    val balanceDue: Double,
    val driverReportedCash: Double,
    val driverReportedPhonePe: Double,
    val partyRecordedCash: Double,
    val partyRecordedPhonePe: Double,
    val cashDiff: Double,
    val phonePeDiff: Double,
    val overallMatchStatus: PaymentMatchStatus
)

/**
 * Unified ledger builder & cross-matcher for Supplier/Party statements:
 * 1. Combines Owner trips, Approved Supplier bills, and Driver unloading entries without double-counting.
 * 2. Splits EVERY row's "जमा विवरण (माध्यम एवं राशि)" into BOTH Cash (नकद) and PhonePe (plus optional Bank).
 * 3. Cross-matches Party/Owner Cash & PhonePe against Driver's Nagad/PhonePe unloading entries.
 */
object SupplierLedgerMatcher {

    private data class InternalTrip(
        val id: String,
        val dateIso: String,
        val dateMillis: Long,
        val truckNumber: String,
        val materialLabel: String,
        val loadingLocation: String,
        val unloadingLocation: String,
        val weightRateLabel: String,
        val amount: Double,
        val sourceTag: String
    )

    private data class InternalPayment(
        val dateIso: String,
        val modeCategory: String, // "CASH", "UPI", "BANK"
        val amount: Double,
        val isPending: Boolean
    )

    fun buildMatchedLedger(
        bhadaEntries: List<BhadaEntry>,
        supplierEntries: List<SupplierEntry>,
        includePendingSupplierPayments: Boolean = true
    ): SupplierMatchedLedger {
        // 1. Separate Owner Bhada trips vs Driver/Staff Bhada entries
        val ownerBhada = bhadaEntries.filter { it.collectedByRole == UserRoles.OWNER }
        val driverBhada = bhadaEntries.filter { it.collectedByRole != UserRoles.OWNER }

        // Confirmed Supplier Bills (APPROVED or EDITED)
        val confirmedSupplierBills = supplierEntries.filter {
            it.entryType == SupplierEntryTypes.BILL &&
                (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
        }

        // Supplier Payments (APPROVED/EDITED, plus optionally PENDING so Supplier sees live submission)
        val relevantSupplierPayments = supplierEntries.filter { se ->
            se.entryType == SupplierEntryTypes.PAYMENT && (
                se.status == SupplierEntryStatus.APPROVED ||
                    se.status == SupplierEntryStatus.EDITED ||
                    (includePendingSupplierPayments && se.status == SupplierEntryStatus.PENDING)
                )
        }

        // 2. Build trips list from Owner Bhada + Supplier Bills
        val trips = mutableListOf<InternalTrip>()
        val ownerOrBillDates = mutableSetOf<String>()

        ownerBhada.forEach { b ->
            val iso = b.dateIso.ifBlank { DateUtils.todayIso() }
            ownerOrBillDates += iso
            trips += bhadaToInternalTrip(b, sourceTag = "मालिक बिल")
        }

        confirmedSupplierBills.forEach { bill ->
            val iso = bill.dateIso.ifBlank { DateUtils.todayIso() }
            ownerOrBillDates += iso
            val decoded = RouteLocationCodec.decode(bill.note)
            trips += InternalTrip(
                id = "supbill_${bill.id}",
                dateIso = iso,
                dateMillis = bill.dateMillis,
                truckNumber = bill.truckNumber.ifBlank { "—" },
                materialLabel = materialToHindiLabel(bill.itemTitle).ifBlank { bill.itemTitle.ifBlank { "माल / बिल" } },
                loadingLocation = decoded.loadingLocation.ifBlank { "—" },
                unloadingLocation = decoded.unloadingLocation.ifBlank { "—" },
                weightRateLabel = bill.billNumber.takeIf { it.isNotBlank() }?.let { "बिल #$it" } ?: "पार्टी बिल",
                amount = bill.amount,
                sourceTag = "पार्टी बिल"
            )
        }

        // 3. Classify Driver entries (Nagad Cash vs PhonePe/UPI)
        val driverCashByDate = mutableMapOf<String, Double>()
        val driverPhonePeByDate = mutableMapOf<String, Double>()
        driverBhada.forEach { db ->
            val iso = db.dateIso.ifBlank { DateUtils.todayIso() }
            val isPhonePe = DriverTruckCodec.isPhonePeUpiBhada(db.routeNote)
            if (isPhonePe) {
                driverPhonePeByDate[iso] = (driverPhonePeByDate[iso] ?: 0.0) + db.amount
            } else {
                driverCashByDate[iso] = (driverCashByDate[iso] ?: 0.0) + db.amount
            }
            // If no Owner trip or Supplier bill exists on this date, also surface Driver's unloaded trip!
            if (iso !in ownerOrBillDates) {
                trips += bhadaToInternalTrip(db, sourceTag = "ड्राइवर अनलोडिंग")
            }
        }

        // 4. Classify Party/Owner Payments into CASH / UPI (PhonePe) / BANK
        val partyPayments = relevantSupplierPayments.map { p ->
            val cat = classifyPaymentCategory("${p.itemTitle} ${p.note}")
            InternalPayment(
                dateIso = p.dateIso.ifBlank { DateUtils.todayIso() },
                modeCategory = cat,
                amount = p.amount,
                isPending = p.status == SupplierEntryStatus.PENDING
            )
        }

        val partyCashByDate = mutableMapOf<String, Double>()
        val partyPhonePeByDate = mutableMapOf<String, Double>()
        val partyBankByDate = mutableMapOf<String, Double>()
        val pendingByDate = mutableSetOf<String>()

        partyPayments.forEach { p ->
            if (p.isPending) pendingByDate += p.dateIso
            when (p.modeCategory) {
                "UPI" -> partyPhonePeByDate[p.dateIso] = (partyPhonePeByDate[p.dateIso] ?: 0.0) + p.amount
                "BANK" -> partyBankByDate[p.dateIso] = (partyBankByDate[p.dateIso] ?: 0.0) + p.amount
                else -> partyCashByDate[p.dateIso] = (partyCashByDate[p.dateIso] ?: 0.0) + p.amount
            }
        }

        // 5. Group chronologically by date and construct 7-column rows with BOTH Cash & PhonePe
        val allDates = (
            trips.map { it.dateIso } +
                partyPayments.map { it.dateIso } +
                driverCashByDate.keys +
                driverPhonePeByDate.keys
            ).distinct().sorted()

        val rows = mutableListOf<SupplierStatementRow>()
        var totalEffectiveCash = 0.0
        var totalEffectivePhonePe = 0.0
        var totalEffectiveBank = 0.0

        allDates.forEach { dateIso ->
            val dateTrips = trips
                .filter { it.dateIso == dateIso }
                .sortedBy { it.dateMillis }

            val pCash = partyCashByDate[dateIso] ?: 0.0
            val pPhonePe = partyPhonePeByDate[dateIso] ?: 0.0
            val pBank = partyBankByDate[dateIso] ?: 0.0
            val dCash = driverCashByDate[dateIso] ?: 0.0
            val dPhonePe = driverPhonePeByDate[dateIso] ?: 0.0

            val hasPartyPayment = (pCash + pPhonePe + pBank) > 0.0
            val hasDriverPayment = (dCash + dPhonePe) > 0.0

            // Effective displayed Cash & PhonePe for this date:
            // Prefer Party/Owner recorded payment when present; fall back to Driver's reported entry when Party hasn't entered yet.
            val displayCash = if (pCash > 0.0 || hasPartyPayment) pCash else dCash
            val displayPhonePe = if (pPhonePe > 0.0 || hasPartyPayment) pPhonePe else dPhonePe
            val displayBank = pBank
            val isDriverFallback = !hasPartyPayment && hasDriverPayment

            totalEffectiveCash += displayCash
            totalEffectivePhonePe += displayPhonePe
            totalEffectiveBank += displayBank

            val dateMatchStatus = computeMatchStatus(
                partyCash = pCash,
                partyPhonePe = pPhonePe,
                partyBank = pBank,
                driverCash = dCash,
                driverPhonePe = dPhonePe
            )

            if (dateTrips.isEmpty()) {
                rows += SupplierStatementRow(
                    id = "payonly_$dateIso",
                    dateIso = dateIso,
                    isFirstRowOfDateGroup = true,
                    truckNumber = "—",
                    materialLabel = "जमा प्राप्त",
                    loadingLocation = "—",
                    unloadingLocation = "—",
                    weightRateLabel = "—",
                    totalAmount = 0.0,
                    cashAmount = displayCash,
                    phonePeAmount = displayPhonePe,
                    bankAmount = displayBank,
                    isDriverReportedPayment = isDriverFallback,
                    isPendingPartyPayment = dateIso in pendingByDate,
                    driverCashForDate = dCash,
                    driverPhonePeForDate = dPhonePe,
                    partyCashForDate = pCash,
                    partyPhonePeForDate = pPhonePe,
                    matchStatus = dateMatchStatus,
                    sourceTag = if (isDriverFallback) "ड्राइवर जमा" else "जमा एंट्री"
                )
            } else {
                dateTrips.forEachIndexed { idx, trip ->
                    // Show the date's combined Cash & PhonePe breakdown on the first row of the date group
                    // (so totals never double-count across multiple trips on the same date)
                    val rowCash = if (idx == 0) displayCash else 0.0
                    val rowPhonePe = if (idx == 0) displayPhonePe else 0.0
                    val rowBank = if (idx == 0) displayBank else 0.0

                    rows += SupplierStatementRow(
                        id = trip.id,
                        dateIso = dateIso,
                        isFirstRowOfDateGroup = idx == 0,
                        truckNumber = trip.truckNumber,
                        materialLabel = trip.materialLabel,
                        loadingLocation = trip.loadingLocation,
                        unloadingLocation = trip.unloadingLocation,
                        weightRateLabel = trip.weightRateLabel,
                        totalAmount = trip.amount,
                        cashAmount = rowCash,
                        phonePeAmount = rowPhonePe,
                        bankAmount = rowBank,
                        isDriverReportedPayment = idx == 0 && isDriverFallback,
                        isPendingPartyPayment = idx == 0 && (dateIso in pendingByDate),
                        driverCashForDate = if (idx == 0) dCash else 0.0,
                        driverPhonePeForDate = if (idx == 0) dPhonePe else 0.0,
                        partyCashForDate = if (idx == 0) pCash else 0.0,
                        partyPhonePeForDate = if (idx == 0) pPhonePe else 0.0,
                        matchStatus = if (idx == 0) dateMatchStatus else PaymentMatchStatus.NO_PAYMENT,
                        sourceTag = trip.sourceTag
                    )
                }
            }
        }

        val totalMal = trips.sumOf { it.amount }
        val totalPaid = totalEffectiveCash + totalEffectivePhonePe + totalEffectiveBank
        val balanceDue = totalMal - totalPaid

        val totalDriverCash = driverCashByDate.values.sum()
        val totalDriverPhonePe = driverPhonePeByDate.values.sum()
        val totalPartyCash = partyCashByDate.values.sum()
        val totalPartyPhonePe = partyPhonePeByDate.values.sum()
        val totalPartyBank = partyBankByDate.values.sum()

        val overallMatch = computeMatchStatus(
            partyCash = totalPartyCash,
            partyPhonePe = totalPartyPhonePe,
            partyBank = totalPartyBank,
            driverCash = totalDriverCash,
            driverPhonePe = totalDriverPhonePe
        )

        return SupplierMatchedLedger(
            rows = rows,
            tripCount = trips.size,
            totalMalAmount = totalMal,
            totalCashPaid = totalEffectiveCash,
            totalPhonePePaid = totalEffectivePhonePe,
            totalBankPaid = totalEffectiveBank,
            totalPaid = totalPaid,
            balanceDue = balanceDue,
            driverReportedCash = totalDriverCash,
            driverReportedPhonePe = totalDriverPhonePe,
            partyRecordedCash = totalPartyCash,
            partyRecordedPhonePe = totalPartyPhonePe,
            cashDiff = totalPartyCash - totalDriverCash,
            phonePeDiff = totalPartyPhonePe - totalDriverPhonePe,
            overallMatchStatus = overallMatch
        )
    }

    fun classifyPaymentCategory(text: String): String {
        val lower = text.lowercase(Locale.US)
        return when {
            lower.contains("phonepe") || lower.contains("phone pe") ||
                lower.contains("gpay") || lower.contains("google pay") ||
                lower.contains("paytm") || lower.contains("upi") ||
                lower.contains("फोन पे") || lower.contains("फोनपे") -> "UPI"
            lower.contains("bank") || lower.contains("rtgs") ||
                lower.contains("neft") || lower.contains("imps") ||
                lower.contains("बैंक") -> "BANK"
            else -> "CASH"
        }
    }

    private fun computeMatchStatus(
        partyCash: Double,
        partyPhonePe: Double,
        partyBank: Double,
        driverCash: Double,
        driverPhonePe: Double
    ): PaymentMatchStatus {
        val hasParty = (partyCash + partyPhonePe + partyBank) > 0.5
        val hasDriver = (driverCash + driverPhonePe) > 0.5
        return when {
            !hasParty && !hasDriver -> PaymentMatchStatus.NO_PAYMENT
            hasDriver && !hasParty -> PaymentMatchStatus.DRIVER_ONLY
            hasParty && !hasDriver -> PaymentMatchStatus.PARTY_ONLY
            else -> {
                val cashOk = abs(partyCash - driverCash) <= 1.0
                val phonePeOk = driverPhonePe <= 0.5 || abs(partyPhonePe - driverPhonePe) <= 1.0
                if (cashOk && phonePeOk) PaymentMatchStatus.MATCHED else PaymentMatchStatus.MISMATCH
            }
        }
    }

    private fun bhadaToInternalTrip(b: BhadaEntry, sourceTag: String): InternalTrip {
        val cleanRoute = DriverTruckCodec.stripPaymentModeTag(b.routeNote)
        val decodedRoute = RouteLocationCodec.decode(cleanRoute)
        val matHindi = materialToHindiLabel(b.materialType)
            .ifBlank { decodedRoute.extraNote.take(24) }
            .ifBlank { "माल / ट्रिप" }
        val wtRate = if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
            "${formatTons(b.weightTons)} × ${formatRate(b.ratePerTon)}"
        } else {
            b.truckNumber.ifBlank { "फिक्स्ड भाड़ा" }
        }
        return InternalTrip(
            id = "bhada_${b.id}",
            dateIso = b.dateIso.ifBlank { DateUtils.todayIso() },
            dateMillis = b.dateMillis,
            truckNumber = b.truckNumber.ifBlank { "—" },
            materialLabel = matHindi,
            loadingLocation = decodedRoute.loadingLocation.ifBlank { "—" },
            unloadingLocation = decodedRoute.unloadingLocation.ifBlank { "—" },
            weightRateLabel = wtRate,
            amount = b.amount,
            sourceTag = sourceTag
        )
    }

    fun materialToHindiLabel(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        return when (clean.lowercase(Locale.US)) {
            MaterialTypes.SAFED_DUST.lowercase(Locale.US) -> "सफेद डस्ट"
            MaterialTypes.NILI_DUST.lowercase(Locale.US) -> "नीली डस्ट"
            MaterialTypes.DUST.lowercase(Locale.US) -> "डस्ट"
            MaterialTypes.MM_20.lowercase(Locale.US) -> "20 mm"
            MaterialTypes.MM_10.lowercase(Locale.US) -> "10 mm"
            MaterialTypes.MM_40.lowercase(Locale.US) -> "40 mm / गिट्टी"
            MaterialTypes.BAJRI.lowercase(Locale.US) -> "बजरी / रेता"
            else -> clean
        }
    }

    private fun formatTons(tons: Double): String {
        return if (tons % 1.0 == 0.0) tons.toLong().toString()
        else String.format(Locale.US, "%.3f", tons).trimEnd('0').trimEnd('.')
    }

    private fun formatRate(rate: Double): String {
        return if (rate % 1.0 == 0.0) rate.toLong().toString()
        else String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    }
}
