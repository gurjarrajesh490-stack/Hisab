package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// Canonical partner keys stored in Firestore (mapped to custom partner names in UI & PDF)
object PartnerKeys {
    const val PARTNER_1 = "Partner 1"
    const val PARTNER_2 = "Partner 2"
    const val PARTNER_3 = "Partner 3"
    const val TRUCK_BANK = "Truck Bank Account"
    const val DRIVER_CASH = "Driver Cash"
    const val FASTAG_WALLET = "FASTag Wallet"

    val PARTNER_ONLY = listOf(PARTNER_1, PARTNER_2, PARTNER_3)
    val RECEIVED_BY_OPTIONS = listOf(PARTNER_1, PARTNER_2, PARTNER_3, TRUCK_BANK)
    val PAID_BY_OPTIONS = listOf(
        PARTNER_1,
        PARTNER_2,
        PARTNER_3,
        TRUCK_BANK,
        DRIVER_CASH,
        FASTAG_WALLET
    )
}

object PaymentStatuses {
    const val PAID = "Paid"
    const val PENDING = "Pending"
    val ALL = listOf(PAID, PENDING)
}

// Exact 12 Indian commercial transport expense categories
enum class ExpenseCategory(val label: String, val shortLabel: String) {
    DIESEL_FUEL("Diesel / Fuel", "Diesel"),
    FASTAG_RECHARGE("FASTag Recharge", "FASTag Recharge"),
    TOLL_FASTAG_CUT("Toll Plaza / FASTag Cut", "Toll / FASTag"),
    DRIVER_SALARY("Driver Salary / Monthly Pagar", "Driver Salary"),
    DRIVER_BHATTA("Driver Bhatta / Khuraki / Advance", "Driver Bhatta"),
    LOADING_UNLOADING("Loading / Unloading / Hamali / Kanta", "Hamali / Kanta"),
    RTO_POLICE_CHALLAN("RTO / Police / Border Entry / Challan", "RTO / Challan"),
    REPAIRING_PARTS("Repairing / Mechanic / Spare Parts", "Repair / Parts"),
    TYRE_PUNCTURE("Tyre / Puncture / Alignment", "Tyre / Puncture"),
    ENGINE_OIL_SERVICING("Engine Oil / Grease / Servicing", "Oil / Servicing"),
    GADI_KIST_EMI("Gadi Kist (EMI) / Insurance / Permit / Fitness / Road Tax", "EMI / Tax / Permit"),
    OFFICE_DALALI_OTHER("Office / Dalali / Commission / Other", "Dalali / Other");

    companion object {
        fun fromLabel(raw: String): ExpenseCategory =
            entries.firstOrNull { it.label == raw } ?: OFFICE_DALALI_OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partnerName: String = "",
    val email: String = "",
    val activeFleetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Fleet(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val fleetName: String = "My Transport Fleet",
    val inviteCode: String = "",
    val partner1Name: String = "Partner 1",
    val partner2Name: String = "Partner 2",
    val partner3Name: String = "Partner 3",
    val partner1Uid: String = "",
    val partner2Uid: String = "",
    val partner3Uid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayNameForKey(key: String): String = when (key) {
        PartnerKeys.PARTNER_1 -> partner1Name.ifBlank { PartnerKeys.PARTNER_1 }
        PartnerKeys.PARTNER_2 -> partner2Name.ifBlank { PartnerKeys.PARTNER_2 }
        PartnerKeys.PARTNER_3 -> partner3Name.ifBlank { PartnerKeys.PARTNER_3 }
        else -> key
    }

    fun partnerSlotForUid(uid: String): String = when (uid) {
        partner1Uid -> PartnerKeys.PARTNER_1
        partner2Uid -> PartnerKeys.PARTNER_2
        partner3Uid -> PartnerKeys.PARTNER_3
        else -> PartnerKeys.PARTNER_1
    }

    fun currentPartnerDisplayName(uid: String, fallback: String): String = when (uid) {
        partner1Uid -> partner1Name.ifBlank { fallback }
        partner2Uid -> partner2Name.ifBlank { fallback }
        partner3Uid -> partner3Name.ifBlank { fallback }
        else -> fallback.ifBlank { PartnerKeys.PARTNER_1 }
    }
}

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val fleetId: String = "",
    val vehicleNumber: String = "",
    val modelName: String = "",
    val driverName: String = "",
    val memberUids: List<String> = emptyList(),
    val addedBy: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val fleetId: String = "",
    val vehicleId: String = "",
    val vehicleNumber: String = "",
    val dateMillis: Long = 0L,
    val dateIso: String = "",
    val partyName: String = "",
    val fromLocation: String = "",
    val toLocation: String = "",
    val weightTons: Double = 0.0,
    val ratePerTon: Double = 0.0,
    val totalBhada: Double = 0.0,
    val advanceReceived: Double = 0.0,
    val balancePending: Double = 0.0,
    val paymentStatus: String = PaymentStatuses.PENDING,
    val receivedBy: String = PartnerKeys.PARTNER_1,
    val notes: String = "",
    val memberUids: List<String> = emptyList(),
    val addedBy: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /** Actual cash collected by the receivedBy party/account so far */
    fun cashCollectedSoFar(): Double =
        if (paymentStatus == PaymentStatuses.PAID) totalBhada else advanceReceived
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val fleetId: String = "",
    val vehicleId: String = "",
    val vehicleNumber: String = "",
    val dateMillis: Long = 0L,
    val dateIso: String = "",
    val category: String = ExpenseCategory.DIESEL_FUEL.label,
    val amount: Double = 0.0,
    val litres: Double? = null,
    val paidBy: String = PartnerKeys.PARTNER_1,
    val notes: String = "",
    val memberUids: List<String> = emptyList(),
    val addedBy: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DateFilterMode(val label: String) {
    CURRENT_MONTH("Is Mahine"),
    LAST_MONTH("Pichhla Mahina"),
    CUSTOM_RANGE("Custom Date")
}

enum class LedgerTypeFilter(val label: String) {
    ALL("All"),
    TRIPS_ONLY("Trips Only"),
    EXPENSES_ONLY("Expenses Only")
}

enum class BottomTab(val label: String) {
    DASHBOARD("Dashboard"),
    ADD_TRIP("+ Trip"),
    ADD_KHARCHA("+ Kharcha"),
    HISAB_PDF("Hisab / PDF")
}

sealed interface LedgerItem {
    val id: String
    val dateIso: String
    val dateMillis: Long
    val sortTimestampMillis: Long
    val addedBy: String
    val vehicleNumber: String

    data class TripItem(val trip: Trip) : LedgerItem {
        override val id: String get() = "trip_${trip.id}"
        override val dateIso: String get() = trip.dateIso
        override val dateMillis: Long get() = trip.dateMillis
        override val sortTimestampMillis: Long
            get() = trip.createdAt?.toDate()?.time ?: trip.dateMillis
        override val addedBy: String get() = trip.addedBy
        override val vehicleNumber: String get() = trip.vehicleNumber
    }

    data class ExpenseItem(val expense: Expense) : LedgerItem {
        override val id: String get() = "exp_${expense.id}"
        override val dateIso: String get() = expense.dateIso
        override val dateMillis: Long get() = expense.dateMillis
        override val sortTimestampMillis: Long
            get() = expense.createdAt?.toDate()?.time ?: expense.dateMillis
        override val addedBy: String get() = expense.addedBy
        override val vehicleNumber: String get() = expense.vehicleNumber
    }
}

data class PartnerSettlementRow(
    val partnerKey: String,
    val displayName: String,
    val collectedBhada: Double,
    val paidKharcha: Double,
    val netCashHeld: Double,
    val equalShare: Double,
    val settlementDelta: Double // Positive => Partner gives money; Negative => Partner receives money
)

data class SettlementTransfer(
    val fromPartnerKey: String,
    val fromName: String,
    val toPartnerKey: String,
    val toName: String,
    val amount: Double
)

data class CategoryBreakdownRow(
    val category: ExpenseCategory,
    val totalAmount: Double,
    val count: Int,
    val totalLitres: Double,
    val includesWalletOnly: Boolean,
    val percentageOfTotal: Float
)

data class DashboardSummary(
    val tripCount: Int = 0,
    val expenseCount: Int = 0,
    val totalBhada: Double = 0.0,
    val totalCollectedCash: Double = 0.0,
    val totalPendingBhada: Double = 0.0,
    val totalKharcha: Double = 0.0,
    val netProfit: Double = 0.0,
    val perPartnerShare: Double = 0.0,
    val fastagBalanceAllTime: Double = 0.0,
    val fastagRechargeInPeriod: Double = 0.0,
    val fastagTollCutInPeriod: Double = 0.0,
    val truckBankNet: Double = 0.0,
    val driverCashPaid: Double = 0.0,
    val partnerRows: List<PartnerSettlementRow> = emptyList(),
    val transfers: List<SettlementTransfer> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdownRow> = emptyList()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
