package com.example.util

import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.MaterialTypes
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.UserRoles
import org.junit.Assert.assertEquals
import org.junit.Test

class SupplierLedgerMatcherTest {

    @Test
    fun matchesPartyCashAndPhonePeWithDriverEntriesWithoutDoubleCounting() {
        val ownerTrip = BhadaEntry(
            id = "b1",
            truckNumber = "RJ32GE9192",
            partyName = "Rakesh Traders",
            supplierEmail = "rakesh@example.com",
            materialType = MaterialTypes.SAFED_DUST,
            billingMode = BhadaBillingModes.PER_TON,
            weightTons = 35.0,
            ratePerTon = 600.0,
            amount = 21000.0,
            routeNote = RouteLocationCodec.encode("Kotputli", "Jaipur", ""),
            collectedByRole = UserRoles.OWNER,
            dateIso = "2026-12-09",
            dateMillis = 1_000L
        )
        val driverCashEntry = BhadaEntry(
            id = "b2",
            truckNumber = "RJ32GE9192",
            partyName = "Rakesh Traders",
            supplierEmail = "rakesh@example.com",
            amount = 16500.0,
            routeNote = DriverTruckCodec.tagBhadaPaymentMode("Nagad", isPhonePeUpi = false),
            collectedByRole = UserRoles.STAFF,
            dateIso = "2026-12-09",
            dateMillis = 2_000L
        )
        val driverPhonePeEntry = BhadaEntry(
            id = "b3",
            truckNumber = "RJ32GE9192",
            partyName = "Rakesh Traders",
            supplierEmail = "rakesh@example.com",
            amount = 4500.0,
            routeNote = DriverTruckCodec.tagBhadaPaymentMode("PhonePe", isPhonePeUpi = true),
            collectedByRole = UserRoles.STAFF,
            dateIso = "2026-12-09",
            dateMillis = 3_000L
        )
        val partyCash = SupplierEntry(
            id = "s1",
            entryType = SupplierEntryTypes.PAYMENT,
            itemTitle = "Cash (नकद) — ड्राइवर को दिया",
            amount = 16500.0,
            dateIso = "2026-12-09",
            status = SupplierEntryStatus.APPROVED
        )
        val partyPhonePe = SupplierEntry(
            id = "s2",
            entryType = SupplierEntryTypes.PAYMENT,
            itemTitle = "PhonePe / UPI जमा",
            amount = 4500.0,
            dateIso = "2026-12-09",
            status = SupplierEntryStatus.PENDING
        )

        val ledger = SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = listOf(ownerTrip, driverCashEntry, driverPhonePeEntry),
            supplierEntries = listOf(partyCash, partyPhonePe),
            includePendingSupplierPayments = true
        )

        assertEquals(1, ledger.tripCount)
        assertEquals(1, ledger.rows.size)
        assertEquals(21000.0, ledger.totalMalAmount, 0.01)
        assertEquals(16500.0, ledger.totalCashPaid, 0.01)
        assertEquals(4500.0, ledger.totalPhonePePaid, 0.01)
        assertEquals(21000.0, ledger.totalPaid, 0.01)
        assertEquals(0.0, ledger.balanceDue, 0.01)
        assertEquals(PaymentMatchStatus.MATCHED, ledger.overallMatchStatus)
        assertEquals(PaymentMatchStatus.MATCHED, ledger.rows.first().matchStatus)
        assertEquals("Kotputli", ledger.rows.first().loadingLocation)
        assertEquals("Jaipur", ledger.rows.first().unloadingLocation)
        assertEquals("सफेद डस्ट", ledger.rows.first().materialLabel)
    }

    @Test
    fun detectsMismatchWhenDriverCashDiffersFromPartyCash() {
        val driverCashEntry = BhadaEntry(
            id = "b_d1",
            truckNumber = "RJ32GE9192",
            partyName = "Rakesh Traders",
            amount = 15000.0,
            routeNote = DriverTruckCodec.tagBhadaPaymentMode("Nagad", isPhonePeUpi = false),
            collectedByRole = UserRoles.STAFF,
            dateIso = "2026-12-09",
            dateMillis = 1_000L
        )
        val partyCash = SupplierEntry(
            id = "s_p1",
            entryType = SupplierEntryTypes.PAYMENT,
            itemTitle = "Cash (नकद)",
            amount = 16500.0,
            dateIso = "2026-12-09",
            status = SupplierEntryStatus.APPROVED
        )

        val ledger = SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = listOf(driverCashEntry),
            supplierEntries = listOf(partyCash)
        )

        assertEquals(PaymentMatchStatus.MISMATCH, ledger.overallMatchStatus)
        assertEquals(1500.0, ledger.cashDiff, 0.01)
    }

    @Test
    fun surfacesDriverUnloadingEntryWhenPartyHasNotEnteredYet() {
        val driverCashEntry = BhadaEntry(
            id = "b_d2",
            truckNumber = "RJ32GE9192",
            partyName = "Rakesh Traders",
            materialType = MaterialTypes.MM_20,
            amount = 12000.0,
            routeNote = DriverTruckCodec.tagBhadaPaymentMode("Khali", isPhonePeUpi = false),
            collectedByRole = UserRoles.STAFF,
            dateIso = "2026-12-08",
            dateMillis = 1_000L
        )

        val ledger = SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = listOf(driverCashEntry),
            supplierEntries = emptyList()
        )

        assertEquals(1, ledger.tripCount)
        assertEquals(12000.0, ledger.totalMalAmount, 0.01)
        assertEquals(12000.0, ledger.totalCashPaid, 0.01)
        assertEquals(0.0, ledger.totalPhonePePaid, 0.01)
        assertEquals(PaymentMatchStatus.DRIVER_ONLY, ledger.overallMatchStatus)
        assertEquals(true, ledger.rows.first().isDriverReportedPayment)
    }

    @Test
    fun doesNotDoubleCountPaymentsAcrossMultipleTripsOnSameDate() {
        val trip1 = BhadaEntry(
            id = "t1",
            partyName = "Rakesh Traders",
            amount = 10000.0,
            collectedByRole = UserRoles.OWNER,
            dateIso = "2026-12-09",
            dateMillis = 1_000L
        )
        val trip2 = BhadaEntry(
            id = "t2",
            partyName = "Rakesh Traders",
            amount = 15000.0,
            collectedByRole = UserRoles.OWNER,
            dateIso = "2026-12-09",
            dateMillis = 2_000L
        )
        val partyPhonePe = SupplierEntry(
            id = "p1",
            entryType = SupplierEntryTypes.PAYMENT,
            itemTitle = "PhonePe",
            amount = 20000.0,
            dateIso = "2026-12-09",
            status = SupplierEntryStatus.APPROVED
        )

        val ledger = SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = listOf(trip1, trip2),
            supplierEntries = listOf(partyPhonePe)
        )

        assertEquals(2, ledger.tripCount)
        assertEquals(2, ledger.rows.size)
        assertEquals(25000.0, ledger.totalMalAmount, 0.01)
        assertEquals(20000.0, ledger.totalPhonePePaid, 0.01)
        assertEquals(5000.0, ledger.balanceDue, 0.01)
        assertEquals(20000.0, ledger.rows[0].phonePeAmount, 0.01)
        assertEquals(0.0, ledger.rows[1].phonePeAmount, 0.01)
    }
}
