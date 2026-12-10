package com.example

import com.example.model.ApprovalStatus
import com.example.model.BhadaEntry
import com.example.model.DefaultExpenseItems
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.util.AutoEmiManager
import com.example.util.FleetCalculator
import com.example.util.TruckEmiPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEmiAndExpenseDefaultsTest {

    @Test
    fun removedEightExpenseTabs_areAbsentAndMigratedFromLegacyLists() {
        val removed = listOf(
            "Puncture", "Toll", "Khuraki", "Cleaner Salary",
            "Loading", "Unloading", "Kanta", "Parking"
        )
        removed.forEach { item ->
            assertFalse("$item should not be in DefaultExpenseItems.INITIAL", item in DefaultExpenseItems.INITIAL)
        }
        assertEquals(22, DefaultExpenseItems.INITIAL.size)
        assertTrue("EMI" in DefaultExpenseItems.INITIAL)
        assertTrue("Diesel" in DefaultExpenseItems.INITIAL)

        val oldWorkspaceList = DefaultExpenseItems.INITIAL + removed + listOf("My Custom Kharcha")
        assertTrue(DefaultExpenseItems.needsLegacyUpgrade(oldWorkspaceList))
        val upgraded = DefaultExpenseItems.upgradeLegacyItems(oldWorkspaceList)
        removed.forEach { item ->
            assertFalse("$item should be removed on upgrade", item in upgraded)
        }
        assertTrue("Custom expense should be preserved", "My Custom Kharcha" in upgraded)
    }

    @Test
    fun autoEmi_postsFixedDateUntilTenureCompletes_andNeverDuplicates() {
        val plan = TruckEmiPlan(
            id = "emi_plan_1",
            truckId = "t1",
            truckNumber = "RJ14GB1234",
            lenderName = "HDFC Bank",
            monthlyAmount = 45000.0,
            dueDayOfMonth = 31,
            startMonthIso = "2026-01",
            totalMonths = 3,
            active = true
        )

        // On Feb 15, only Jan 31 EMI is due (Feb 28 hasn't arrived yet)
        val dueInMidFeb = AutoEmiManager.computeDueInstallments(plan, todayIso = "2026-02-15")
        assertEquals(1, dueInMidFeb.size)
        assertEquals("2026-01-31", dueInMidFeb[0].dueDateIso)

        // On Mar 01, Jan 31 and Feb 28 (clamped from 31!) are due
        val dueInEarlyMar = AutoEmiManager.computeDueInstallments(plan, todayIso = "2026-03-01")
        assertEquals(2, dueInEarlyMar.size)
        assertEquals("2026-02-28", dueInEarlyMar[1].dueDateIso)

        // On Dec 2026 (well after 3 months), strictly stops at 3 installments (loan finished!)
        val dueAfterFinish = AutoEmiManager.computeDueInstallments(plan, todayIso = "2026-12-10")
        assertEquals(3, dueAfterFinish.size)
        assertEquals("2026-03-31", dueAfterFinish[2].dueDateIso)
        assertEquals("2026-03", AutoEmiManager.calculateEndMonthIso("2026-01", 3))

        // Already-posted Jan EMI is skipped by findMissingDueInstallments (idempotent)
        val existingExpenses = listOf(
            TruckExpense(
                id = "e1",
                expenseName = "EMI",
                amount = 45000.0,
                dateIso = "2026-01-31",
                note = dueInMidFeb[0].formattedNote
            )
        )
        val missing = AutoEmiManager.findMissingDueInstallments(plan, existingExpenses, todayIso = "2026-12-10")
        assertEquals(2, missing.size)
        assertEquals("2026-02-28", missing[0].dueDateIso)
        assertEquals("2026-03-31", missing[1].dueDateIso)

        // Display note strips the internal tracking tag cleanly
        assertFalse(AutoEmiManager.stripEmiTag(dueInMidFeb[0].formattedNote).contains("[AUTO_EMI:"))
        assertTrue(AutoEmiManager.stripEmiTag(dueInMidFeb[0].formattedNote).contains("HDFC Bank"))
    }

    @Test
    fun capitalWaterfall_computesPoolRemainingBalanceAndProfitOrLoss() {
        val truck = Truck(
            id = "t1",
            truckNumber = "RJ32GE9192",
            openingCapital = 100_000.0
        )
        val bhada = listOf(
            BhadaEntry(id = "b1", truckId = "t1", amount = 80_000.0, dateIso = "2026-12-05")
        )
        val profitExpenses = listOf(
            TruckExpense(
                id = "e1",
                truckId = "t1",
                expenseName = "Diesel",
                amount = 55_000.0,
                approvedAmount = 55_000.0,
                status = ApprovalStatus.APPROVED,
                dateIso = "2026-12-06"
            )
        )

        val profitSummary = FleetCalculator.computeFleetSummary(
            trucks = listOf(truck),
            expenses = profitExpenses,
            bhadaEntries = bhada,
            handovers = emptyList(),
            staffList = emptyList(),
            partners = emptyList(),
            withdrawals = emptyList()
        )
        assertEquals(100_000.0, profitSummary.totalOpeningCapital, 0.01)
        assertEquals(80_000.0, profitSummary.totalBhada, 0.01)
        assertEquals(180_000.0, profitSummary.totalAvailablePool, 0.01)
        assertEquals(55_000.0, profitSummary.totalApprovedExpenses, 0.01)
        assertEquals(125_000.0, profitSummary.remainingBalance, 0.01)
        assertEquals(25_000.0, profitSummary.netOperatingProfit, 0.01)

        // Truck-level stats match fleet summary for single truck
        val truckStat = profitSummary.truckStats.single()
        assertEquals(100_000.0, truckStat.openingCapital, 0.01)
        assertEquals(180_000.0, truckStat.totalAvailablePool, 0.01)
        assertEquals(125_000.0, truckStat.remainingBalance, 0.01)
        assertEquals(25_000.0, truckStat.netProfit, 0.01)

        // Loss scenario: Expenses exceed incoming bhada, eating into opening capital
        val lossExpenses = listOf(
            TruckExpense(
                id = "e2",
                truckId = "t1",
                expenseName = "Repair",
                amount = 110_000.0,
                approvedAmount = 110_000.0,
                status = ApprovalStatus.APPROVED,
                dateIso = "2026-12-07"
            )
        )
        val lossSummary = FleetCalculator.computeFleetSummary(
            trucks = listOf(truck),
            expenses = lossExpenses,
            bhadaEntries = bhada,
            handovers = emptyList(),
            staffList = emptyList(),
            partners = emptyList(),
            withdrawals = emptyList()
        )
        assertEquals(180_000.0, lossSummary.totalAvailablePool, 0.01)
        assertEquals(70_000.0, lossSummary.remainingBalance, 0.01)
        assertEquals(-30_000.0, lossSummary.netOperatingProfit, 0.01)
    }
}
