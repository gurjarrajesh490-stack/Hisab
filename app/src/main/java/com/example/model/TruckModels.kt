package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object UserRoles {
    const val OWNER = "OWNER"
    const val STAFF = "STAFF"
    const val SUPPLIER = "SUPPLIER"
}

object SupplierCategories {
    const val LOADING_PARTY = "Loading Party / Plant"
    const val DIESEL_PUMP = "Diesel Pump"
    const val TYRE_SHOP = "Tyre Shop"
    const val SPARE_PARTS = "Spare Parts"
    const val REPAIR_WORKSHOP = "Repair/Workshop"
    const val OTHER = "Other"
    val ALL = listOf(LOADING_PARTY, DIESEL_PUMP, TYRE_SHOP, SPARE_PARTS, REPAIR_WORKSHOP, OTHER)
}

object SupplierEntryTypes {
    const val BILL = "BILL"
    const val PAYMENT = "PAYMENT"
    val ALL = listOf(BILL, PAYMENT)
}

object SupplierEntryStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val EDITED = "EDITED"
    const val REJECTED = "REJECTED"
    val ALL = listOf(PENDING, APPROVED, EDITED, REJECTED)
}

object StaffDesignations {
    const val DRIVER = "Driver"
    const val SUPERVISOR = "Supervisor"
    const val MUNIM = "Munim"
    val ALL = listOf(DRIVER, SUPERVISOR, MUNIM)
}

object SalaryTypes {
    const val MONTHLY = "MONTHLY"
    const val PER_TRIP = "PER_TRIP"
    const val COMMISSION = "COMMISSION"
    val ALL = listOf(MONTHLY, PER_TRIP, COMMISSION)

    fun label(type: String): String = when (type) {
        MONTHLY -> "Monthly (मासिक)"
        PER_TRIP -> "Per Trip (प्रति ट्रिप)"
        COMMISSION -> "Commission (% कमीशन)"
        else -> "Monthly (मासिक)"
    }

    fun shortLabel(type: String): String = when (type) {
        MONTHLY -> "Monthly"
        PER_TRIP -> "Per Trip"
        COMMISSION -> "Commission"
        else -> "Monthly"
    }
}

object AccessStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val BLOCKED = "BLOCKED"
}

object ApprovalStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    val ALL = listOf(PENDING, APPROVED, REJECTED)
}

object CollectionTypes {
    const val NAGAD_CASH = "NAGAD_CASH"
    const val BANK_CREDIT = "BANK_CREDIT"
}

object BhadaBillingModes {
    const val FIXED = "FIXED"
    const val PER_TON = "PER_TON"
}

object MaterialTypes {
    const val DUST = "Dust"
    const val NILI_DUST = "Nili Dust"
    const val SAFED_DUST = "Safed Dust"
    const val MM_20 = "20mm"
    const val MM_20_10 = "20 + 10 mm"
    const val MM_10 = "10mm"
    const val MM_40 = "40mm / Gitti"
    const val BAJRI = "Bajri / Reta"
    const val OTHER_MARKER = "__ANY__"

    val PRESETS: List<Pair<String, String>> = listOf(
        DUST to "डस्ट (Dust)",
        NILI_DUST to "नीली डस्ट",
        SAFED_DUST to "सफेद डस्ट",
        MM_20 to "20mm",
        MM_20_10 to "20 + 10 mm",
        MM_10 to "10mm",
        MM_40 to "40mm / गिट्टी",
        BAJRI to "बजरी / रेता"
    )

    fun displayLabel(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        return PRESETS.firstOrNull { it.first.equals(clean, ignoreCase = true) }?.second ?: clean
    }
}

object HandoverModes {
    const val CASH = "Cash"
    const val UPI = "UPI"
    val ALL = listOf(CASH, UPI)
}

object WithdrawalModes {
    const val CASH = "Cash"
    const val BANK = "Bank"
    const val UPI = "UPI"
    val ALL = listOf(CASH, BANK, UPI)
}

object WithdrawalCategories {
    const val OWNER_SALARY = "Owner Salary"
    const val PERSONAL_NIKASI = "Personal Nikasi"
    const val HOME_EXPENSE = "Home Expense"
    val ALL = listOf(OWNER_SALARY, PERSONAL_NIKASI, HOME_EXPENSE)
}

object DefaultExpenseItems {
    val INITIAL = listOf(
        "Diesel",            // (1)  डीजल
        "Tyre",              // (2)  टायर
        "Puncture",          // (3)  पंक्चर
        "Toll",              // (4)  टोल
        "FASTag",            // (5)  फास्टैग
        "Driver Bhatta",     // (6)  ड्राइवर भत्ता
        "Khuraki",           // (7)  खुराकी
        "Driver Salary",     // (8)  ड्राइवर सैलरी
        "Cleaner Salary",    // (9)  क्लीनर सैलरी
        "Urea DEF",          // (10) यूरिया (DEF)
        "Engine Oil",        // (11) इंजन ऑयल
        "Grease",            // (12) ग्रीस
        "Repair",            // (13) रिपेयर / मिस्त्री
        "Spare Parts",       // (14) स्पेयर पार्ट्स
        "Battery",           // (15) बैटरी
        "Loading",           // (16) लोडिंग
        "Unloading",         // (17) अनलोडिंग
        "Kanta",             // (18) कांटा (तौल)
        "Chai Pani",         // (19) चाय-पानी
        "Parking",           // (20) पार्किंग
        "Washing",           // (21) धुलाई
        "Police",            // (22) पुलिस
        "RTO",               // (23) RTO
        "Challan",           // (24) चालान
        "Insurance",         // (25) बीमा
        "EMI",               // (26) किस्त (EMI)
        "Permit",            // (27) परमिट
        "Road Tax",          // (28) रोड टैक्स
        "Fitness",           // (29) फिटनेस
        "Broker Commission"  // (30) ब्रोकर कमीशन
    )

    private val LEGACY_COMBINED_KEYS = setOf(
        "tyre/puncture",
        "toll/fastag",
        "driver bhatta/khuraki",
        "repair/service",
        "loading/unloading",
        "police/rto/challan",
        "insurance/emi/permit"
    )

    fun needsLegacyUpgrade(existing: List<String>): Boolean {
        if (existing.isEmpty()) return true
        return existing.any { it.trim().lowercase() in LEGACY_COMBINED_KEYS }
    }

    /**
     * Upgrades old workspaces that still hold combined items (like "Loading/Unloading" or
     * "Insurance/EMI/Permit") into the 30 separate individual codes while preserving any
     * custom expense names the Owner previously added.
     */
    fun upgradeLegacyItems(existing: List<String>): List<String> {
        if (!needsLegacyUpgrade(existing)) return existing
        val defaultLower = INITIAL.map { it.lowercase() }.toSet()
        val extraCustom = existing
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    it.lowercase() !in LEGACY_COMBINED_KEYS &&
                    it.lowercase() !in defaultLower
            }
            .distinctBy { it.lowercase() }
        return (INITIAL + extraCustom).take(40)
    }
}

@Keep
@IgnoreExtraProperties
data class SupplierRoutePreset(
    val supplierId: String = "",
    val supplierName: String = "",
    val supplierEmail: String = "",
    val routeLocation: String = "",
    val distanceKm: Double = 0.0,
    val tripDriverKharcha: Double = 0.0,
    val salaryDriverKharcha: Double = 0.0,
    val ratePerTon: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class FleetWorkspace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerEmail: String = "",
    val ownerName: String = "",
    val firmName: String = "",
    val expenseItems: List<String> = DefaultExpenseItems.INITIAL,
    val approvedStaffEmails: List<String> = emptyList(),
    val approvedSupplierEmails: List<String> = emptyList(),
    val supplierRoutes: List<SupplierRoutePreset> = emptyList(),
    val setupCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffAccess(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val firmName: String = "",
    val email: String = "",
    val staffName: String = "",
    val designation: String = StaffDesignations.DRIVER,
    val salaryType: String = SalaryTypes.MONTHLY,
    val baseSalaryAmount: Double = 0.0,
    val commissionPercent: Double = 0.0,
    val defaultRouteKharcha: Double = 0.0,
    val salaryNote: String = "",
    val status: String = AccessStatus.APPROVED,
    val statusNote: String = "",
    val staffUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Truck(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val truckNumber: String = "",
    val modelName: String = "",
    val driverName: String = "",
    val approvedStaffEmails: List<String> = emptyList(),
    val approvedSupplierEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TruckExpense(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val truckId: String = "",
    val truckNumber: String = "",
    val expenseName: String = "",
    val amount: Double = 0.0,
    val approvedAmount: Double = 0.0,
    val dateIso: String = "",
    val dateMillis: Long = 0L,
    val note: String = "",
    val parchiPhotoBase64: String = "",
    val meterPhotoBase64: String = "",
    val odometerKm: Double = 0.0,
    val dieselLiters: Double = 0.0,
    val liveCameraCapture: Boolean = false,
    val captureTimeText: String = "",
    val captureLocation: String = "",
    val submittedByUid: String = "",
    val submittedByEmail: String = "",
    val submittedByName: String = "",
    val submittedByRole: String = UserRoles.OWNER,
    val status: String = ApprovalStatus.APPROVED,
    val rejectionReason: String = "",
    val reviewedByName: String = "",
    val reviewedAtMillis: Long = 0L,
    val approvedStaffEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveApprovedAmount(): Double =
        if (status == ApprovalStatus.APPROVED) approvedAmount else 0.0
}

@Keep
@IgnoreExtraProperties
data class BhadaEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val truckId: String = "",
    val truckNumber: String = "",
    val partyName: String = "",
    val materialType: String = "",
    val routeNote: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val supplierEmail: String = "",
    val driverEmail: String = "",
    val driverKharchaAmount: Double = 0.0,
    val billingMode: String = BhadaBillingModes.FIXED,
    val weightTons: Double = 0.0,
    val ratePerTon: Double = 0.0,
    val amount: Double = 0.0,
    val collectionType: String = CollectionTypes.NAGAD_CASH,
    val dateIso: String = "",
    val dateMillis: Long = 0L,
    val collectedByUid: String = "",
    val collectedByEmail: String = "",
    val collectedByName: String = "",
    val collectedByRole: String = UserRoles.OWNER,
    val approvedStaffEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashHandover(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val truckId: String = "",
    val truckNumber: String = "Overall Fleet",
    val amount: Double = 0.0,
    val mode: String = HandoverModes.CASH,
    val dateIso: String = "",
    val dateMillis: Long = 0L,
    val note: String = "",
    val staffUid: String = "",
    val staffEmail: String = "",
    val staffName: String = "",
    val status: String = ApprovalStatus.PENDING,
    val rejectionReason: String = "",
    val reviewedByName: String = "",
    val reviewedAtMillis: Long = 0L,
    val approvedStaffEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val partnerName: String = "",
    val contactInfo: String = "",
    val linkedTruckId: String = "", // "" => Overall Fleet
    val linkedTruckNumber: String = "Overall Fleet",
    val sharePercent: Double = 0.0,
    val investmentAmount: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OwnerWithdrawal(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val amount: Double = 0.0,
    val dateIso: String = "",
    val dateMillis: Long = 0L,
    val mode: String = WithdrawalModes.CASH,
    val category: String = WithdrawalCategories.OWNER_SALARY,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupplierAccess(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val firmName: String = "",
    val email: String = "",
    val supplierName: String = "",
    val category: String = SupplierCategories.LOADING_PARTY,
    val routeLocation: String = "",
    val distanceKm: Double = 0.0,
    val tripDriverKharcha: Double = 0.0,
    val salaryDriverKharcha: Double = 0.0,
    val ratePerTon: Double = 0.0,
    val status: String = AccessStatus.APPROVED,
    val statusNote: String = "",
    val supplierUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupplierEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val truckId: String = "",
    val truckNumber: String = "Overall Fleet",
    val itemTitle: String = "",
    val entryType: String = SupplierEntryTypes.BILL,
    val amount: Double = 0.0,
    val originalAmount: Double = 0.0,
    val dateIso: String = "",
    val dateMillis: Long = 0L,
    val billNumber: String = "",
    val note: String = "",
    val parchiPhotoBase64: String = "",
    val supplierUid: String = "",
    val supplierEmail: String = "",
    val supplierName: String = "",
    val status: String = SupplierEntryStatus.PENDING,
    val ownerEdited: Boolean = false,
    val ownerEditNote: String = "",
    val rejectionReason: String = "",
    val reviewedByName: String = "",
    val reviewedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- COMPUTED DASHBOARD & AUDIT MODELS ---

enum class DateFilterMode(val label: String) {
    ALL_TIME("All Time"),
    CURRENT_MONTH("Is Mahine"),
    LAST_MONTH("Pichhla Mahina"),
    CUSTOM_RANGE("Custom Date")
}

enum class OwnerTab(val label: String) {
    TRUCKS("Gaadi"),
    APPROVALS("Approvals"),
    LEDGER("Ledger"),
    MANAGE("Manage")
}

enum class StaffTab(val label: String) {
    HOME("Home"),
    HANDOVER("Bhada/Cash"),
    MY_ENTRIES("My Kharcha")
}

enum class SupplierTab(val label: String) {
    HISAB("My Hisab"),
    SUMMARY("Summary")
}

enum class ManageSection(val label: String) {
    STAFF("Staff"),
    SUPPLIERS("Party"),
    PARTNERS("Partners"),
    NIKASI("Nikasi")
}

data class TruckStats(
    val truck: Truck,
    val totalBhada: Double,
    val totalApprovedExpenses: Double,
    val pendingExpenseCount: Int,
    val pendingExpenseAmount: Double,
    val netProfit: Double
)

data class StaffCashSummary(
    val staffEmail: String,
    val staffName: String,
    val designation: String,
    val status: String,
    val salaryType: String = SalaryTypes.MONTHLY,
    val baseSalaryAmount: Double = 0.0,
    val commissionPercent: Double = 0.0,
    val defaultRouteKharcha: Double = 0.0,
    val salaryNote: String = "",
    val tripCount: Int = 0,
    val totalBhadaHandled: Double = 0.0,
    val commissionEarned: Double = 0.0,
    val routeKharchaEarned: Double = 0.0,
    val estimatedSalaryEarned: Double = 0.0,
    val nagadBhadaCollected: Double,
    val approvedExpensesPaid: Double,
    val pendingExpensesAmount: Double,
    val approvedHandoverGiven: Double,
    val pendingHandoverAmount: Double,
    val cashInHand: Double // Positive => Malik ko dena baaki; Negative => Staff advance/due
)

data class PartnerProfitBreakdown(
    val partner: PartnerRecord,
    val scopeBhada: Double,
    val scopeApprovedExpenses: Double,
    val scopeNetProfit: Double,
    val partnerProfitShare: Double
)

data class FleetSummary(
    val totalBhada: Double = 0.0,
    val totalApprovedExpenses: Double = 0.0,
    val pendingExpenseCount: Int = 0,
    val pendingExpenseAmount: Double = 0.0,
    val pendingHandoverCount: Int = 0,
    val pendingHandoverAmount: Double = 0.0,
    val pendingSupplierCount: Int = 0,
    val pendingSupplierAmount: Double = 0.0,
    val netOperatingProfit: Double = 0.0,
    val totalCashReceivedByOwner: Double = 0.0,
    val totalStaffCashInHand: Double = 0.0,
    val totalOwnerNikasi: Double = 0.0,
    val truckStats: List<TruckStats> = emptyList(),
    val staffCashSummaries: List<StaffCashSummary> = emptyList(),
    val partnerBreakdowns: List<PartnerProfitBreakdown> = emptyList()
)

sealed interface AuditLedgerEntry {
    val id: String
    val dateIso: String
    val sortMillis: Long

    data class ExpenseEntry(val expense: TruckExpense) : AuditLedgerEntry {
        override val id: String get() = "exp_${expense.id}"
        override val dateIso: String get() = expense.dateIso
        override val sortMillis: Long get() = expense.createdAt?.toDate()?.time ?: expense.dateMillis
    }

    data class BhadaItem(val bhada: BhadaEntry) : AuditLedgerEntry {
        override val id: String get() = "bhada_${bhada.id}"
        override val dateIso: String get() = bhada.dateIso
        override val sortMillis: Long get() = bhada.createdAt?.toDate()?.time ?: bhada.dateMillis
    }

    data class HandoverItem(val handover: CashHandover) : AuditLedgerEntry {
        override val id: String get() = "handover_${handover.id}"
        override val dateIso: String get() = handover.dateIso
        override val sortMillis: Long get() = handover.createdAt?.toDate()?.time ?: handover.dateMillis
    }

    data class SupplierItem(val entry: SupplierEntry) : AuditLedgerEntry {
        override val id: String get() = "supplier_${entry.id}"
        override val dateIso: String get() = entry.dateIso
        override val sortMillis: Long get() = entry.createdAt?.toDate()?.time ?: entry.dateMillis
    }
}

sealed interface SessionResolution {
    data object Loading : SessionResolution
    data object ChooseRole : SessionResolution
    data object OwnerOnboarding : SessionResolution
    data class OwnerReady(val ownerId: String) : SessionResolution
    data class StaffApproved(val access: StaffAccess) : SessionResolution
    data class StaffPending(val access: StaffAccess) : SessionResolution
    data class StaffDenied(val access: StaffAccess) : SessionResolution
    data class StaffNotAdded(val userEmail: String) : SessionResolution
    data class SupplierApproved(val access: SupplierAccess) : SessionResolution
    data class SupplierPending(val access: SupplierAccess) : SessionResolution
    data class SupplierDenied(val access: SupplierAccess) : SessionResolution
    data class SupplierNotAdded(val userEmail: String) : SessionResolution
    data class Error(val message: String) : SessionResolution
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
