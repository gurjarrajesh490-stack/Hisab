package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiParchiScannerService
import com.example.ai.ScannedBhadaDraft
import com.example.ai.ScannedExpenseDraft
import com.example.ai.ScannedPaymentDraft
import com.example.data.InitialPartnerDraft
import com.example.data.InitialStaffDraft
import com.example.data.TruckHisabRepository
import com.example.model.AccessStatus
import com.example.model.ApprovalStatus
import com.example.model.AuditLedgerEntry
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.CollectionTypes
import com.example.model.DateFilterMode
import com.example.model.DefaultExpenseItems
import com.example.model.FleetSummary
import com.example.model.FleetWorkspace
import com.example.model.OwnerWithdrawal
import com.example.model.PartnerRecord
import com.example.model.SalaryTypes
import com.example.model.SessionResolution
import com.example.model.StaffAccess
import com.example.model.StaffCashSummary
import com.example.model.SupplierAccess
import com.example.model.SupplierCategories
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryTypes
import com.example.model.SupplierRoutePreset
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.UserRoles
import com.example.pdf.MonthlyExpensePdfGenerator
import com.example.pdf.MonthlyPdfGenerator
import com.example.pdf.PartyLedgerPdfGenerator
import com.example.ui.components.AiScanUiState
import com.example.util.AppLanguage
import com.example.util.AutoEmiManager
import com.example.util.DateUtils
import com.example.util.FleetCalculator
import com.example.util.OfflineBackupManager
import com.example.util.TruckEmiPlan
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuditFilterState(
    val selectedTruckId: String? = null,
    val selectedStaffEmail: String? = null,
    val selectedPartnerId: String? = null,
    val selectedExpenseItem: String? = null,
    val selectedStatus: String = "ALL",
    val dateFilterMode: DateFilterMode = DateFilterMode.ALL_TIME,
    val customStartIso: String = DateUtils.todayIso(),
    val customEndIso: String = DateUtils.todayIso()
)

class TruckHisabViewModel(
    private val repository: TruckHisabRepository,
    private val appContext: Context? = null
) : ViewModel() {

    private val auth = Firebase.auth

    val currentUid: String get() = auth.currentUser?.uid.orEmpty()
    val currentEmail: String get() = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
    val currentDisplayName: String
        get() = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: currentEmail.substringBefore("@").ifBlank { "User" }

    private val _session = MutableStateFlow<SessionResolution>(SessionResolution.Loading)
    val session: StateFlow<SessionResolution> = _session.asStateFlow()

    private val _workspace = MutableStateFlow<FleetWorkspace?>(null)
    val workspace: StateFlow<FleetWorkspace?> = _workspace.asStateFlow()

    private val _trucks = MutableStateFlow<List<Truck>>(emptyList())
    val trucks: StateFlow<List<Truck>> = _trucks.asStateFlow()

    private val _expenses = MutableStateFlow<List<TruckExpense>>(emptyList())
    val expenses: StateFlow<List<TruckExpense>> = _expenses.asStateFlow()

    private val _bhadaEntries = MutableStateFlow<List<BhadaEntry>>(emptyList())
    val bhadaEntries: StateFlow<List<BhadaEntry>> = _bhadaEntries.asStateFlow()

    private val _cashHandovers = MutableStateFlow<List<CashHandover>>(emptyList())
    val cashHandovers: StateFlow<List<CashHandover>> = _cashHandovers.asStateFlow()

    private val _staffList = MutableStateFlow<List<StaffAccess>>(emptyList())
    val staffList: StateFlow<List<StaffAccess>> = _staffList.asStateFlow()

    private val _currentStaffAccess = MutableStateFlow<StaffAccess?>(null)
    val currentStaffAccess: StateFlow<StaffAccess?> = _currentStaffAccess.asStateFlow()

    private val _partners = MutableStateFlow<List<PartnerRecord>>(emptyList())
    val partners: StateFlow<List<PartnerRecord>> = _partners.asStateFlow()

    private val _ownerWithdrawals = MutableStateFlow<List<OwnerWithdrawal>>(emptyList())
    val ownerWithdrawals: StateFlow<List<OwnerWithdrawal>> = _ownerWithdrawals.asStateFlow()

    private val _supplierList = MutableStateFlow<List<SupplierAccess>>(emptyList())
    val supplierList: StateFlow<List<SupplierAccess>> = _supplierList.asStateFlow()

    private val _supplierEntries = MutableStateFlow<List<SupplierEntry>>(emptyList())
    val supplierEntries: StateFlow<List<SupplierEntry>> = _supplierEntries.asStateFlow()

    private val _filters = MutableStateFlow(AuditFilterState())
    val filters: StateFlow<AuditFilterState> = _filters.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    val isDeviceOnline: StateFlow<Boolean> = OfflineBackupManager.isDeviceOnline
    val lastBackupMillis: StateFlow<Long> = OfflineBackupManager.lastBackupMillis
    val hasPendingBackup: StateFlow<Boolean> = repository.hasPendingBackupWrites
    val isAutoSyncing: StateFlow<Boolean> = OfflineBackupManager.isAutoSyncing

    private val _emiPlans = MutableStateFlow<List<TruckEmiPlan>>(emptyList())
    val emiPlans: StateFlow<List<TruckEmiPlan>> = _emiPlans.asStateFlow()

    private val postedEmiTagsInSession = mutableSetOf<String>()
    private var isSyncingAutoEmi: Boolean = false

    private val aiScannerService = AiParchiScannerService()
    private val _aiScanState = MutableStateFlow<AiScanUiState>(AiScanUiState.Idle)
    val aiScanState: StateFlow<AiScanUiState> = _aiScanState.asStateFlow()

    private var observerJobs: List<Job> = emptyList()

    val activeTruck: StateFlow<Truck?> = combine(_trucks, _filters) { list, f ->
        f.selectedTruckId?.let { id -> list.firstOrNull { it.id == id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val scopedExpenses: StateFlow<List<TruckExpense>> = combine(_expenses, _filters) { list, f ->
        val tid = f.selectedTruckId
        if (tid.isNullOrBlank()) list else list.filter { it.truckId == tid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val scopedBhadaEntries: StateFlow<List<BhadaEntry>> = combine(_bhadaEntries, _filters) { list, f ->
        val tid = f.selectedTruckId
        if (tid.isNullOrBlank()) list else list.filter { it.truckId == tid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val scopedCashHandovers: StateFlow<List<CashHandover>> = combine(_cashHandovers, _filters) { list, f ->
        val tid = f.selectedTruckId
        if (tid.isNullOrBlank()) list else list.filter { it.truckId == tid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val scopedSupplierEntries: StateFlow<List<SupplierEntry>> = combine(_supplierEntries, _filters) { list, f ->
        val tid = f.selectedTruckId
        if (tid.isNullOrBlank()) list else list.filter { it.truckId == tid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fleetSummary: StateFlow<FleetSummary> = combine(
        combine(_trucks, _expenses, _bhadaEntries, _cashHandovers) { t, e, b, h -> Quad(t, e, b, h) },
        combine(_staffList, _partners, _ownerWithdrawals, _filters) { s, p, w, f -> Quad(s, p, w, f) },
        _supplierEntries
    ) { left, right, supEntries ->
        val range = DateUtils.resolveRange(
            right.d.dateFilterMode,
            right.d.customStartIso,
            right.d.customEndIso
        )
        FleetCalculator.computeFleetSummary(
            trucks = left.a,
            expenses = left.b,
            bhadaEntries = left.c,
            handovers = left.d,
            staffList = right.a,
            partners = right.b,
            withdrawals = right.c,
            supplierEntries = supEntries,
            dateRange = range,
            selectedTruckId = right.d.selectedTruckId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FleetSummary())

    val currentMonthSummary: StateFlow<FleetSummary> = combine(
        combine(_trucks, _expenses, _bhadaEntries, _cashHandovers) { t, e, b, h -> Quad(t, e, b, h) },
        combine(_staffList, _partners, _ownerWithdrawals, _filters) { s, p, w, f -> Quad(s, p, w, f) },
        _supplierEntries
    ) { left, right, supEntries ->
        val range = DateUtils.resolveRange(DateFilterMode.CURRENT_MONTH, "", "")
        FleetCalculator.computeFleetSummary(
            trucks = left.a,
            expenses = left.b,
            bhadaEntries = left.c,
            handovers = left.d,
            staffList = right.a,
            partners = right.b,
            withdrawals = right.c,
            supplierEntries = supEntries,
            dateRange = range,
            selectedTruckId = right.d.selectedTruckId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FleetSummary())

    val lastMonthSummary: StateFlow<FleetSummary> = combine(
        combine(_trucks, _expenses, _bhadaEntries, _cashHandovers) { t, e, b, h -> Quad(t, e, b, h) },
        combine(_staffList, _partners, _ownerWithdrawals, _filters) { s, p, w, f -> Quad(s, p, w, f) },
        _supplierEntries
    ) { left, right, supEntries ->
        val range = DateUtils.resolveRange(DateFilterMode.LAST_MONTH, "", "")
        FleetCalculator.computeFleetSummary(
            trucks = left.a,
            expenses = left.b,
            bhadaEntries = left.c,
            handovers = left.d,
            staffList = right.a,
            partners = right.b,
            withdrawals = right.c,
            supplierEntries = supEntries,
            dateRange = range,
            selectedTruckId = right.d.selectedTruckId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FleetSummary())

    val filteredAuditLedger: StateFlow<List<AuditLedgerEntry>> = combine(
        combine(_expenses, _bhadaEntries, _cashHandovers, _supplierEntries) { e, b, h, se -> Quad(e, b, h, se) },
        _partners,
        _filters
    ) { left, partners, f ->
        val selectedPartner = partners.firstOrNull { it.id == f.selectedPartnerId }
        val range = DateUtils.resolveRange(f.dateFilterMode, f.customStartIso, f.customEndIso)
        FleetCalculator.filterAuditLedger(
            expenses = left.a,
            bhadaEntries = left.b,
            handovers = left.c,
            supplierEntries = left.d,
            selectedTruckId = f.selectedTruckId,
            selectedStaffEmail = f.selectedStaffEmail,
            selectedPartner = selectedPartner,
            selectedExpenseItem = f.selectedExpenseItem,
            selectedStatus = f.selectedStatus,
            dateRange = range
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentStaffCashSummary: StateFlow<StaffCashSummary?> = combine(
        _session,
        _currentStaffAccess,
        scopedBhadaEntries,
        scopedExpenses,
        scopedCashHandovers
    ) { sess, liveAccess, bhada, expenses, handovers ->
        val approved = sess as? SessionResolution.StaffApproved ?: return@combine null
        val activeAccess = liveAccess ?: approved.access
        FleetCalculator.computeSingleStaffCashSummary(
            staffAccess = activeAccess,
            fallbackEmail = currentEmail,
            fallbackName = currentDisplayName,
            bhadaEntries = bhada,
            expenses = expenses,
            handovers = handovers
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val quickExpenseItems: StateFlow<List<String>> = combine(_workspace) { arr ->
        val ws = arr[0]
        val raw = ws?.expenseItems?.takeIf { it.isNotEmpty() } ?: DefaultExpenseItems.INITIAL
        DefaultExpenseItems.upgradeLegacyItems(raw)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DefaultExpenseItems.INITIAL)

    val activeSupplierRoutes: StateFlow<List<SupplierRoutePreset>> = combine(
        _supplierList,
        _workspace
    ) { suppliers, ws ->
        if (suppliers.isNotEmpty()) {
            suppliers
                .filter { it.status == AccessStatus.APPROVED }
                .map { s ->
                    SupplierRoutePreset(
                        supplierId = s.id,
                        supplierName = s.supplierName,
                        supplierEmail = s.email.trim().lowercase(),
                        routeLocation = s.routeLocation,
                        distanceKm = s.distanceKm,
                        tripDriverKharcha = s.tripDriverKharcha,
                        salaryDriverKharcha = s.salaryDriverKharcha,
                        ratePerTon = s.ratePerTon
                    )
                }
        } else {
            ws?.supplierRoutes.orEmpty()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedPartyNames: StateFlow<List<String>> = combine(
        _bhadaEntries,
        activeSupplierRoutes
    ) { entries, routes ->
        val routeNamesLower = routes.map { it.supplierName.trim().lowercase() }.toSet()
        entries
            .map { it.partyName.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in routeNamesLower }
            .distinctBy { it.lowercase() }
            .take(25)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var legacyUpgradeAttemptedForOwnerId: String? = null
    private var lastSupplierEmailBackfillSignature: String = ""

    init {
        refreshSession()
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun clearStreamError() {
        _streamError.value = null
    }

    fun saveEmiPlan(plan: TruckEmiPlan) {
        val ws = _workspace.value ?: return
        val ctx = appContext ?: return
        val updated = AutoEmiManager.upsertPlan(ctx, ws.ownerId, plan)
        _emiPlans.value = updated
        _message.value = "ऑटो EMI सेव हो गई — हर महीने ${plan.dueDayOfMonth} तारीख को ऑटो जुड़ेगी ✓"
        syncDueAutoEmis(ws.ownerId)
    }

    fun deleteEmiPlan(planId: String) {
        val ws = _workspace.value ?: return
        val ctx = appContext ?: return
        val updated = AutoEmiManager.deletePlan(ctx, ws.ownerId, planId)
        _emiPlans.value = updated
        _message.value = "ऑटो EMI प्लान हटा दिया गया"
    }

    private fun syncDueAutoEmis(ownerId: String) {
        if (isSyncingAutoEmi) return
        val ws = _workspace.value ?: return
        if (ws.ownerId != ownerId) return
        val plans = _emiPlans.value.filter { it.active }
        if (plans.isEmpty()) return
        val currentTrucks = _trucks.value
        if (currentTrucks.isEmpty()) return
        val currentExpenses = _expenses.value
        val todayIso = DateUtils.todayIso()

        val pendingToPost = mutableListOf<Triple<TruckEmiPlan, Truck, com.example.util.DueEmiInstallment>>()
        for (plan in plans) {
            val truck = currentTrucks.firstOrNull { it.id == plan.truckId }
                ?: currentTrucks.firstOrNull { it.truckNumber.equals(plan.truckNumber, ignoreCase = true) }
                ?: continue
            val missing = AutoEmiManager.findMissingDueInstallments(plan, currentExpenses, todayIso)
            for (inst in missing) {
                if (inst.tag !in postedEmiTagsInSession) {
                    pendingToPost += Triple(plan, truck, inst)
                }
            }
        }
        if (pendingToPost.isEmpty()) return

        isSyncingAutoEmi = true
        pendingToPost.forEach { (_, _, inst) -> postedEmiTagsInSession += inst.tag }

        viewModelScope.launch {
            var addedCount = 0
            try {
                for ((plan, truck, inst) in pendingToPost) {
                    val res = repository.submitExpense(
                        workspace = ws,
                        truck = truck,
                        expenseName = "EMI",
                        amount = plan.monthlyAmount,
                        dateIso = inst.dueDateIso,
                        dateMillis = DateUtils.isoToMillis(inst.dueDateIso),
                        note = inst.formattedNote,
                        parchiPhotoBase64 = "",
                        isOwner = true,
                        submitterName = ws.ownerName.ifBlank { currentDisplayName }
                    )
                    if (res.isSuccess) {
                        addedCount++
                    } else {
                        postedEmiTagsInSession -= inst.tag
                    }
                }
                if (addedCount > 0) {
                    _message.value = if (addedCount == 1) {
                        "ऑटो मासिक EMI खर्चा अपने-आप जुड़ गया ✓"
                    } else {
                        "$addedCount ऑटो मासिक EMI खर्चे अपने-आप जुड़ गए ✓"
                    }
                }
            } finally {
                isSyncingAutoEmi = false
            }
        }
    }

    fun clearOfflineCacheOnSignOut() {
        repository.clearOfflineSessionCache()
    }

    fun refreshSession(preferredRole: String? = null) {
        viewModelScope.launch {
            _session.value = SessionResolution.Loading
            _streamError.value = null
            stopObservers()
            repository.resolveUserSession(preferredRole).fold(
                onSuccess = { res ->
                    _session.value = res
                    when (res) {
                        is SessionResolution.OwnerReady -> {
                            _currentStaffAccess.value = null
                            startRealtimeStreams(res.ownerId, role = UserRoles.OWNER, userEmail = "")
                        }
                        is SessionResolution.StaffApproved -> {
                            _currentStaffAccess.value = res.access
                            startRealtimeStreams(
                                ownerId = res.access.ownerId,
                                role = UserRoles.STAFF,
                                userEmail = res.access.email.ifBlank { currentEmail },
                                staffDocId = res.access.id
                            )
                        }
                        is SessionResolution.SupplierApproved -> {
                            _currentStaffAccess.value = null
                            startRealtimeStreams(
                                ownerId = res.access.ownerId,
                                role = UserRoles.SUPPLIER,
                                userEmail = res.access.email.ifBlank { currentEmail }
                            )
                        }
                        else -> _currentStaffAccess.value = null
                    }
                },
                onFailure = { err ->
                    _session.value = SessionResolution.Error(err.localizedMessage ?: "Session load error")
                }
            )
        }
    }

    fun chooseOwnerRole() {
        refreshSession(preferredRole = UserRoles.OWNER)
    }

    fun chooseStaffRole() {
        refreshSession(preferredRole = UserRoles.STAFF)
    }

    fun chooseSupplierRole() {
        refreshSession(preferredRole = UserRoles.SUPPLIER)
    }

    fun backToRoleChooser() {
        stopObservers()
        _session.value = SessionResolution.ChooseRole
    }

    private fun stopObservers() {
        observerJobs.forEach { it.cancel() }
        observerJobs = emptyList()
    }

    private fun startRealtimeStreams(
        ownerId: String,
        role: String,
        userEmail: String,
        staffDocId: String = ""
    ) {
        stopObservers()
        val jobs = mutableListOf<Job>()

        fun <T> collectSafe(flow: kotlinx.coroutines.flow.Flow<T>, onValue: (T) -> Unit): Job {
            return viewModelScope.launch {
                flow.catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _streamError.value = firestoreError?.localizedMessage
                        ?: error.localizedMessage
                        ?: "Live sync mein samasya aayi"
                }.collect { value ->
                    onValue(value)
                }
            }
        }

        jobs += collectSafe(repository.observeFleet(ownerId)) { ws ->
            _workspace.value = ws
            if (role == UserRoles.OWNER && ws != null) {
                appContext?.let { ctx ->
                    _emiPlans.value = AutoEmiManager.loadPlans(ctx, ws.ownerId)
                }
                if (legacyUpgradeAttemptedForOwnerId != ws.ownerId &&
                    DefaultExpenseItems.needsLegacyUpgrade(ws.expenseItems)
                ) {
                    legacyUpgradeAttemptedForOwnerId = ws.ownerId
                    viewModelScope.launch {
                        repository.upgradeLegacyExpenseItemsIfNeeded(ws)
                    }
                }
                syncDueAutoEmis(ws.ownerId)
            }
        }
        jobs += collectSafe(repository.observeTrucks(ownerId, role, userEmail)) { list ->
            _trucks.value = list
            if (role == UserRoles.OWNER) {
                syncDueAutoEmis(ownerId)
            }
        }

        when (role) {
            UserRoles.OWNER -> {
                jobs += collectSafe(repository.observeExpenses(ownerId, isOwner = true, staffEmail = "")) { list ->
                    _expenses.value = list
                    syncDueAutoEmis(ownerId)
                }
                jobs += collectSafe(repository.observeBhadaEntries(ownerId, isOwner = true, staffEmail = "")) { list ->
                    _bhadaEntries.value = list
                    maybeBackfillSupplierEmails(ownerId)
                }
                jobs += collectSafe(repository.observeCashHandovers(ownerId, isOwner = true, staffEmail = "")) { _cashHandovers.value = it }
                jobs += collectSafe(repository.observeOwnerStaffList(ownerId)) { _staffList.value = it }
                jobs += collectSafe(repository.observeOwnerSupplierList(ownerId)) { list ->
                    _supplierList.value = list
                    maybeBackfillSupplierEmails(ownerId)
                }
                jobs += collectSafe(repository.observeSupplierEntries(ownerId, isOwner = true, supplierEmail = "")) { _supplierEntries.value = it }
                jobs += collectSafe(repository.observePartners(ownerId)) { _partners.value = it }
                jobs += collectSafe(repository.observeOwnerWithdrawals(ownerId)) { _ownerWithdrawals.value = it }
            }
            UserRoles.STAFF -> {
                jobs += collectSafe(repository.observeExpenses(ownerId, isOwner = false, staffEmail = userEmail)) { _expenses.value = it }
                jobs += collectSafe(repository.observeBhadaEntries(ownerId, isOwner = false, staffEmail = userEmail)) { _bhadaEntries.value = it }
                jobs += collectSafe(repository.observeCashHandovers(ownerId, isOwner = false, staffEmail = userEmail)) { _cashHandovers.value = it }
                if (staffDocId.isNotBlank()) {
                    jobs += collectSafe(repository.observeStaffAccessDoc(staffDocId)) { doc ->
                        if (doc != null) _currentStaffAccess.value = doc
                    }
                }
                _staffList.value = emptyList()
                _supplierList.value = emptyList()
                _supplierEntries.value = emptyList()
                _partners.value = emptyList()
                _ownerWithdrawals.value = emptyList()
            }
            UserRoles.SUPPLIER -> {
                jobs += collectSafe(repository.observeSupplierEntries(ownerId, isOwner = false, supplierEmail = userEmail)) { _supplierEntries.value = it }
                jobs += collectSafe(repository.observeSupplierBhadaEntries(ownerId, supplierEmail = userEmail)) { _bhadaEntries.value = it }
                _expenses.value = emptyList()
                _cashHandovers.value = emptyList()
                _staffList.value = emptyList()
                _supplierList.value = emptyList()
                _partners.value = emptyList()
                _ownerWithdrawals.value = emptyList()
            }
        }

        observerJobs = jobs
    }

    private fun maybeBackfillSupplierEmails(ownerId: String) {
        val suppliers = _supplierList.value
        val bhada = _bhadaEntries.value
        if (suppliers.isEmpty() || bhada.isEmpty()) return
        val approved = suppliers.filter { it.status == AccessStatus.APPROVED && it.email.isNotBlank() }
        if (approved.isEmpty()) return
        val needsUpdateCount = bhada.count { b ->
            val matched = approved.firstOrNull { sup ->
                (b.supplierId.isNotBlank() && b.supplierId.equals(sup.id, ignoreCase = true)) ||
                    (sup.supplierName.trim().length >= 2 && (
                        b.supplierName.trim().equals(sup.supplierName.trim(), ignoreCase = true) ||
                            b.partyName.trim().equals(sup.supplierName.trim(), ignoreCase = true)
                        ))
            }
            val targetEmail = matched?.email?.trim()?.lowercase().orEmpty()
            targetEmail.isNotBlank() && !b.supplierEmail.equals(targetEmail, ignoreCase = true)
        }
        if (needsUpdateCount == 0) return
        val signature = "$ownerId:${approved.size}:${bhada.size}:$needsUpdateCount"
        if (signature == lastSupplierEmailBackfillSignature) return
        lastSupplierEmailBackfillSignature = signature
        viewModelScope.launch {
            repository.backfillSupplierEmailOnBhadaEntries(ownerId, suppliers, bhada)
        }
    }

    private fun resolveSupplierEmail(
        supplierId: String,
        supplierName: String,
        partyName: String
    ): String {
        val cleanId = supplierId.trim()
        val cleanSupName = supplierName.trim()
        val cleanParty = partyName.trim()

        if (cleanId.isNotBlank()) {
            _supplierList.value.firstOrNull { it.id.equals(cleanId, ignoreCase = true) }
                ?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { return it }
            activeSupplierRoutes.value.firstOrNull { it.supplierId.equals(cleanId, ignoreCase = true) }
                ?.supplierEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val namesToCheck = listOf(cleanSupName, cleanParty).filter { it.length >= 2 }
        for (candidate in namesToCheck) {
            _supplierList.value.firstOrNull { it.supplierName.trim().equals(candidate, ignoreCase = true) }
                ?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { return it }
            activeSupplierRoutes.value.firstOrNull { it.supplierName.trim().equals(candidate, ignoreCase = true) }
                ?.supplierEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return ""
    }

    // --- FILTERS ---

    fun updateTruckFilter(truckId: String?) {
        _filters.value = _filters.value.copy(selectedTruckId = truckId)
    }

    fun updateStaffFilter(staffEmail: String?) {
        _filters.value = _filters.value.copy(selectedStaffEmail = staffEmail)
    }

    fun updatePartnerFilter(partnerId: String?) {
        _filters.value = _filters.value.copy(selectedPartnerId = partnerId)
    }

    fun updateExpenseItemFilter(itemName: String?) {
        _filters.value = _filters.value.copy(selectedExpenseItem = itemName)
    }

    fun updateStatusFilter(status: String) {
        _filters.value = _filters.value.copy(selectedStatus = status)
    }

    fun updateDateFilter(mode: DateFilterMode, customStart: String? = null, customEnd: String? = null) {
        _filters.value = _filters.value.copy(
            dateFilterMode = mode,
            customStartIso = customStart ?: _filters.value.customStartIso,
            customEndIso = customEnd ?: _filters.value.customEndIso
        )
    }

    fun resetFilters() {
        _filters.value = AuditFilterState()
    }

    // --- ONE-TIME OWNER SETUP ---

    fun completeOwnerSetup(
        firmName: String,
        ownerName: String,
        truckNumbers: List<String>,
        expenseItems: List<String>,
        initialStaff: List<InitialStaffDraft>,
        initialPartners: List<InitialPartnerDraft>
    ) {
        runAction(successMsg = "Transport Fleet setup complete!") {
            repository.completeOwnerSetup(
                ownerName = ownerName.ifBlank { currentDisplayName },
                ownerEmail = currentEmail,
                firmName = firmName,
                truckNumbers = truckNumbers,
                expenseItems = expenseItems,
                initialStaff = initialStaff,
                initialPartners = initialPartners
            ).also { res ->
                if (res.isSuccess) {
                    refreshSession(preferredRole = UserRoles.OWNER)
                }
            }
        }
    }

    // --- TRUCKS & PERMANENT EXPENSE ITEMS ---

    fun addTruck(truckNumber: String, modelName: String, driverName: String, openingCapital: Double = 0.0) {
        val ws = _workspace.value ?: return
        runAction("Gaadi $truckNumber add ho gayi") {
            repository.addTruck(ws, truckNumber, modelName, driverName, openingCapital)
        }
    }

    fun updateTruck(
        truckId: String,
        truckNumber: String,
        modelName: String,
        driverName: String,
        openingCapital: Double = 0.0
    ) {
        val ws = _workspace.value ?: return
        runAction("Gaadi update ho gayi") {
            repository.updateTruck(ws.ownerId, truckId, truckNumber, modelName, driverName, openingCapital)
        }
    }

    fun updateTruckCapital(truck: Truck, openingCapital: Double) {
        val ws = _workspace.value ?: return
        runAction("${truck.truckNumber} की शुरुआती पूंजी सेव हो गई ✓") {
            repository.updateTruck(
                ownerId = ws.ownerId,
                truckId = truck.id,
                truckNumber = truck.truckNumber,
                modelName = truck.modelName,
                driverName = truck.driverName,
                openingCapital = openingCapital
            )
        }
    }

    fun addCustomExpenseItem(name: String) {
        val ws = _workspace.value ?: return
        runAction("'$name' permanent expense list mein add ho gaya") {
            repository.addCustomExpenseItem(ws, name)
        }
    }

    // --- STAFF EMAIL ACCESS CONTROL ---

    fun addStaffMember(
        email: String,
        name: String,
        designation: String,
        autoApprove: Boolean,
        salaryType: String = SalaryTypes.MONTHLY,
        baseSalaryAmount: Double = 0.0,
        commissionPercent: Double = 0.0,
        fixedTripCommission: Double = 0.0,
        dailyFoodAllowance: Double = 0.0,
        defaultRouteKharcha: Double = 0.0,
        salaryNote: String = ""
    ) {
        val ws = _workspace.value ?: return
        val status = if (email.isBlank() || autoApprove) AccessStatus.APPROVED else AccessStatus.PENDING
        runAction("स्टाफ $name सैलरी प्लान के साथ सेव हो गया") {
            repository.addStaffMember(
                workspace = ws,
                email = email,
                staffName = name,
                designation = designation,
                salaryType = salaryType,
                baseSalaryAmount = baseSalaryAmount,
                commissionPercent = commissionPercent,
                fixedTripCommission = fixedTripCommission,
                dailyFoodAllowance = dailyFoodAllowance,
                defaultRouteKharcha = defaultRouteKharcha,
                salaryNote = salaryNote,
                initialStatus = status,
                trucks = _trucks.value,
                expenses = _expenses.value,
                bhadaEntries = _bhadaEntries.value,
                handovers = _cashHandovers.value
            )
        }
    }

    fun updateStaffSalaryAndProfile(
        staff: StaffAccess,
        name: String,
        designation: String,
        salaryType: String,
        baseSalaryAmount: Double,
        commissionPercent: Double,
        fixedTripCommission: Double = 0.0,
        dailyFoodAllowance: Double = 0.0,
        defaultRouteKharcha: Double = 0.0,
        salaryNote: String
    ) {
        val ws = _workspace.value ?: return
        runAction("$name की सैलरी / विवरण अपडेट हो गया") {
            repository.updateStaffSalaryAndProfile(
                workspace = ws,
                staff = staff,
                staffName = name,
                designation = designation,
                salaryType = salaryType,
                baseSalaryAmount = baseSalaryAmount,
                commissionPercent = commissionPercent,
                fixedTripCommission = fixedTripCommission,
                dailyFoodAllowance = dailyFoodAllowance,
                defaultRouteKharcha = defaultRouteKharcha,
                salaryNote = salaryNote
            )
        }
    }

    fun updateStaffAccessStatus(staff: StaffAccess, newStatus: String, statusNote: String = "") {
        val ws = _workspace.value ?: return
        runAction("${staff.staffName} ka access '$newStatus' update ho gaya") {
            repository.updateStaffAccessStatus(
                workspace = ws,
                staff = staff,
                newStatus = newStatus,
                statusNote = statusNote,
                allStaff = _staffList.value,
                trucks = _trucks.value,
                expenses = _expenses.value,
                bhadaEntries = _bhadaEntries.value,
                handovers = _cashHandovers.value
            )
        }
    }

    // --- EXPENSES ---

    fun submitExpense(
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        note: String,
        parchiPhotoBase64: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = ""
    ) {
        val ws = _workspace.value ?: return
        val isOwner = _session.value is SessionResolution.OwnerReady
        val submitterName = when (val s = _session.value) {
            is SessionResolution.OwnerReady -> ws.ownerName.ifBlank { currentDisplayName }
            is SessionResolution.StaffApproved -> s.access.staffName.ifBlank { currentDisplayName }
            else -> currentDisplayName
        }
        val msg = if (isOwner) "खर्चा सेव हो गया!" else "Kharcha Owner approval ke liye bhej diya gaya"
        if (isOwner) {
            val cur = _filters.value
            val activeRange = DateUtils.resolveRange(cur.dateFilterMode, cur.customStartIso, cur.customEndIso)
            val needsTruckReset = !cur.selectedTruckId.isNullOrBlank() && cur.selectedTruckId != truck.id
            val needsDateReset = !DateUtils.inRange(dateIso, activeRange)
            val needsStatusReset = cur.selectedStatus != "ALL" && cur.selectedStatus != ApprovalStatus.APPROVED
            val needsItemReset = !cur.selectedExpenseItem.isNullOrBlank() &&
                !cur.selectedExpenseItem.equals(expenseName, ignoreCase = true)
            if (needsTruckReset || needsDateReset || needsStatusReset || needsItemReset) {
                _filters.value = cur.copy(
                    selectedTruckId = if (needsTruckReset) truck.id else cur.selectedTruckId,
                    dateFilterMode = if (needsDateReset) DateFilterMode.ALL_TIME else cur.dateFilterMode,
                    selectedStatus = if (needsStatusReset) "ALL" else cur.selectedStatus,
                    selectedExpenseItem = if (needsItemReset) null else cur.selectedExpenseItem
                )
            }
        }
        runAction(msg) {
            repository.submitExpense(
                workspace = ws,
                truck = truck,
                expenseName = expenseName,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                note = note,
                parchiPhotoBase64 = parchiPhotoBase64,
                isOwner = isOwner,
                submitterName = submitterName,
                meterPhotoBase64 = meterPhotoBase64,
                odometerKm = odometerKm,
                dieselLiters = dieselLiters,
                liveCameraCapture = liveCameraCapture,
                captureTimeText = captureTimeText,
                captureLocation = captureLocation
            )
        }
    }

    // --- AI HANDWRITTEN PAGE & CODE SCANNER ---

    fun resetAiScanState() {
        _aiScanState.value = AiScanUiState.Idle
    }

    fun scanHandwrittenPage(context: Context, imageUri: Uri?, typedText: String) {
        if (!OfflineBackupManager.checkCurrentConnectivity(context)) {
            _aiScanState.value = AiScanUiState.Error(
                "AI से फोटो/PDF पढ़ने के लिए इंटरनेट जरूरी है। बाकी सभी एंट्री (खर्चा, भाड़ा, पार्टी) ऑफलाइन चलती हैं।"
            )
            return
        }
        viewModelScope.launch {
            _aiScanState.value = AiScanUiState.Scanning
            try {
                val result = aiScannerService.scanPageAndExtract(
                    context = context,
                    imageUri = imageUri,
                    typedText = typedText,
                    expenseItems = quickExpenseItems.value
                )
                _aiScanState.value = AiScanUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e("TruckHisabVM", "AI page scan timed out after fallback attempt", e)
                _aiScanState.value = AiScanUiState.Error("AI scan timed out. Kripya internet check karke dubara koshish karein.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TruckHisabVM", "AI handwritten page scan failed", e)
                _aiScanState.value = AiScanUiState.Error(e.localizedMessage ?: "AI scan fail hua. Dubara koshish karein.")
            }
        }
    }

    fun submitScannedOldHisab(
        truck: Truck,
        partyName: String,
        autoCreateParty: Boolean,
        routeLocation: String,
        ratePerTon: Double,
        expenses: List<ScannedExpenseDraft>,
        bhadaList: List<ScannedBhadaDraft>,
        paymentsList: List<ScannedPaymentDraft>,
        parchiPhotoBase64: String
    ) {
        val ws = _workspace.value ?: return
        val cleanPartyName = partyName.trim().take(60)
        if (expenses.isEmpty() && bhadaList.isEmpty() && paymentsList.isEmpty() && !(autoCreateParty && cleanPartyName.isNotBlank())) {
            return
        }
        val isOwner = _session.value is SessionResolution.OwnerReady
        val submitterName = when (val s = _session.value) {
            is SessionResolution.OwnerReady -> ws.ownerName.ifBlank { currentDisplayName }
            is SessionResolution.StaffApproved -> s.access.staffName.ifBlank { currentDisplayName }
            else -> currentDisplayName
        }

        viewModelScope.launch {
            _isBusy.value = true
            var partiesCreatedCount = 0
            var savedBhada = 0
            var savedPayments = 0
            var savedPaymentTotal = 0.0
            var savedExpenses = 0
            var firstError: String? = null
            var photoAttached = false
            try {
                val distinctDraftParties = (bhadaList.map { it.partyName.trim() } + paymentsList.map { it.partyName.trim() })
                    .filter { it.isNotBlank() && !it.equals("Old Hisab Party", ignoreCase = true) }
                    .distinctBy { it.lowercase() }
                val isMultiPartySave = cleanPartyName.isBlank() && distinctDraftParties.size > 1

                val partyResolutionCache = LinkedHashMap<String, Pair<String, String>>()
                val workingSuppliers = _supplierList.value.toMutableList()

                suspend fun resolveOrCreateParty(targetPartyRaw: String, itemRate: Double): Pair<String, String> {
                    val target = targetPartyRaw.trim().take(60).ifBlank { "Old Hisab Party" }
                    val cacheKey = target.lowercase()
                    partyResolutionCache[cacheKey]?.let { return it }

                    val existing = workingSuppliers.firstOrNull {
                        it.supplierName.trim().equals(target, ignoreCase = true)
                    }
                    val slug = target
                        .lowercase()
                        .replace(Regex("[^a-z0-9]+"), "")
                        .ifBlank {
                            val stableHash = kotlin.math.abs(target.hashCode()) % 100000
                            "party$stableHash"
                        }
                        .take(28)
                    val email = existing?.email?.takeIf { it.isNotBlank() }
                        ?: "$slug@party.truckhisab.app"

                    if (isOwner && autoCreateParty && target != "Old Hisab Party" && existing == null) {
                        val addRes = repository.addSupplierMember(
                            workspace = ws,
                            email = email,
                            supplierName = target,
                            category = SupplierCategories.LOADING_PARTY,
                            routeLocation = if (isMultiPartySave) "" else routeLocation.trim().take(100),
                            distanceKm = 0.0,
                            tripDriverKharcha = 0.0,
                            salaryDriverKharcha = 0.0,
                            ratePerTon = itemRate.coerceAtLeast(0.0),
                            initialStatus = AccessStatus.APPROVED,
                            allSuppliers = workingSuppliers,
                            trucks = _trucks.value
                        )
                        addRes.fold(
                            onSuccess = {
                                partiesCreatedCount++
                                workingSuppliers += SupplierAccess(
                                    id = "",
                                    ownerId = ws.ownerId,
                                    firmName = ws.firmName,
                                    email = email,
                                    supplierName = target,
                                    category = SupplierCategories.LOADING_PARTY,
                                    status = AccessStatus.APPROVED
                                )
                            },
                            onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                        )
                    }
                    val pair = (existing?.id.orEmpty()) to email
                    partyResolutionCache[cacheKey] = pair
                    return pair
                }

                // 1) If single-party scan with no items yet but user wants to auto-create party
                if (!isMultiPartySave && cleanPartyName.isNotBlank()) {
                    resolveOrCreateParty(cleanPartyName, ratePerTon)
                }

                // 2) Save Trips / Bhada / Mal entries (preserving per-party grouping for multi-party PDFs)
                val orderedBhada = if (isMultiPartySave) bhadaList else bhadaList.sortedBy { it.dateIso }
                orderedBhada.forEach { b ->
                    val draftParty = b.partyName.trim().takeUnless { it.equals("Old Hisab Party", ignoreCase = true) }.orEmpty()
                    val targetParty = if (isMultiPartySave) {
                        draftParty.ifBlank { "Old Hisab Party" }
                    } else {
                        cleanPartyName.ifBlank { draftParty }.ifBlank { "Old Hisab Party" }
                    }
                    val (supId, partyEmail) = resolveOrCreateParty(targetParty, b.ratePerTon.takeIf { it > 0.0 } ?: ratePerTon)
                    val isPerTon = b.weightTons > 0.0 && b.ratePerTon > 0.0
                    val billingMode = if (isPerTon) BhadaBillingModes.PER_TON else BhadaBillingModes.FIXED
                    val collectionType = if (isOwner && b.collectionType == CollectionTypes.BANK_CREDIT) {
                        CollectionTypes.BANK_CREDIT
                    } else {
                        CollectionTypes.NAGAD_CASH
                    }
                    val encodedRoute = com.example.util.RouteLocationCodec.encode(
                        loadingLocation = b.loadingLocation,
                        unloadingLocation = b.unloadingLocation,
                        extraNote = b.routeNote.ifBlank { routeLocation }
                    )
                    val res = repository.addBhadaEntry(
                        workspace = ws,
                        truck = truck,
                        partyName = targetParty,
                        routeNote = if (encodedRoute.isNotBlank()) "[पुराना हिसाब] $encodedRoute" else "[पुराना हिसाब]",
                        amount = b.amount,
                        collectionType = collectionType,
                        dateIso = b.dateIso,
                        dateMillis = DateUtils.isoToMillis(b.dateIso),
                        isOwner = isOwner,
                        collectorName = submitterName,
                        supplierId = supId,
                        supplierName = targetParty,
                        supplierEmail = partyEmail,
                        billingMode = billingMode,
                        weightTons = if (isPerTon) b.weightTons else 0.0,
                        ratePerTon = if (isPerTon) b.ratePerTon else 0.0,
                        materialType = b.materialType
                    )
                    res.fold(
                        onSuccess = { savedBhada++ },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                // 3) Save "कितना आया / जमा" Payments Received (linked to EACH party's own account!)
                paymentsList.forEach { p ->
                    val draftParty = p.partyName.trim().takeUnless { it.equals("Old Hisab Party", ignoreCase = true) }.orEmpty()
                    val targetParty = if (isMultiPartySave) {
                        draftParty.ifBlank { "Old Hisab Party" }
                    } else {
                        cleanPartyName.ifBlank { draftParty }.ifBlank { "Old Hisab Party" }
                    }
                    val (_, partyEmail) = resolveOrCreateParty(targetParty, 0.0)
                    val photoToAttach = if (!photoAttached && parchiPhotoBase64.isNotBlank()) {
                        photoAttached = true
                        parchiPhotoBase64
                    } else ""
                    val modeLabel = when {
                        p.mode.equals("UPI", ignoreCase = true) -> "PhonePe / UPI"
                        p.mode.equals("Bank", ignoreCase = true) -> "Bank"
                        else -> "Cash (नकद)"
                    }
                    val res = if (isOwner) {
                        repository.addOwnerSupplierEntry(
                            ownerId = ws.ownerId,
                            truck = truck,
                            itemTitle = "जमा प्राप्त ($modeLabel)",
                            entryType = SupplierEntryTypes.PAYMENT,
                            amount = p.amount,
                            dateIso = p.dateIso,
                            dateMillis = DateUtils.isoToMillis(p.dateIso),
                            billNumber = "OLD-AI",
                            note = p.note.ifBlank { "[पुराना हिसाब] $modeLabel जमा" },
                            parchiPhotoBase64 = photoToAttach,
                            supplierEmail = partyEmail,
                            supplierName = targetParty,
                            ownerName = submitterName
                        )
                    } else {
                        repository.addBhadaEntry(
                            workspace = ws,
                            truck = truck,
                            partyName = targetParty,
                            routeNote = "[AI जमा • $modeLabel] ${p.note}".trim(),
                            amount = p.amount,
                            collectionType = CollectionTypes.NAGAD_CASH,
                            dateIso = p.dateIso,
                            dateMillis = DateUtils.isoToMillis(p.dateIso),
                            isOwner = false,
                            collectorName = submitterName,
                            supplierName = targetParty
                        )
                    }
                    res.fold(
                        onSuccess = {
                            savedPayments++
                            savedPaymentTotal += p.amount
                        },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                // 4) Save Expenses
                expenses.forEach { draft ->
                    val photoToAttach = if (!photoAttached && parchiPhotoBase64.isNotBlank()) {
                        photoAttached = true
                        parchiPhotoBase64
                    } else ""
                    val noteWithParty = buildString {
                        append("[AI पुराना हिसाब] ")
                        if (cleanPartyName.isNotBlank()) append("$cleanPartyName • ")
                        if (draft.note.isNotBlank()) append(draft.note) else append("Code (${draft.codeNumber})")
                    }
                    val res = repository.submitExpense(
                        workspace = ws,
                        truck = truck,
                        expenseName = draft.canonicalExpenseName,
                        amount = draft.amount,
                        dateIso = draft.dateIso,
                        dateMillis = DateUtils.isoToMillis(draft.dateIso),
                        note = noteWithParty,
                        parchiPhotoBase64 = photoToAttach,
                        isOwner = isOwner,
                        submitterName = submitterName
                    )
                    res.fold(
                        onSuccess = { savedExpenses++ },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                val parts = mutableListOf<String>()
                if (isMultiPartySave) {
                    parts += "${partyResolutionCache.size} पार्टियों का अलग-अलग खाता"
                    if (partiesCreatedCount > 0) parts += "$partiesCreatedCount नई पार्टी ऑटो Add"
                } else if (partiesCreatedCount > 0) {
                    parts += "पार्टी '$cleanPartyName' ऑटो Add हुई"
                }
                if (savedBhada > 0) parts += "$savedBhada ट्रिप/भाड़ा"
                if (savedPayments > 0) parts += "₹${savedPaymentTotal.toLong()} आया ($savedPayments जमा)"
                if (savedExpenses > 0) parts += "$savedExpenses खर्चे"

                _message.value = when {
                    parts.isNotEmpty() -> parts.joinToString(" • ") + " सेव हो गया!"
                    firstError != null -> firstError
                    else -> "हिसाब सेव नहीं हो पाया"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveExpense(expenseId: String, approvedAmount: Double) {
        val ws = _workspace.value ?: return
        runAction("Kharcha Approve ho gaya") {
            repository.approveExpense(
                ownerId = ws.ownerId,
                expenseId = expenseId,
                approvedAmount = approvedAmount,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun rejectExpense(expenseId: String, reason: String) {
        val ws = _workspace.value ?: return
        runAction("Kharcha Reject kiya gaya") {
            repository.rejectExpense(
                ownerId = ws.ownerId,
                expenseId = expenseId,
                reason = reason,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun resubmitRejectedExpense(
        expenseId: String,
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        note: String,
        parchiPhotoBase64: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = ""
    ) {
        val ws = _workspace.value ?: return
        runAction("Kharcha dobara Owner approval ke liye bhej diya gaya") {
            repository.resubmitRejectedExpense(
                ownerId = ws.ownerId,
                expenseId = expenseId,
                truck = truck,
                expenseName = expenseName,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                note = note,
                parchiPhotoBase64 = parchiPhotoBase64,
                meterPhotoBase64 = meterPhotoBase64,
                odometerKm = odometerKm,
                dieselLiters = dieselLiters,
                liveCameraCapture = liveCameraCapture,
                captureTimeText = captureTimeText,
                captureLocation = captureLocation
            )
        }
    }

    fun updateExpense(
        expenseId: String,
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        note: String,
        parchiPhotoBase64: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = ""
    ) {
        val ws = _workspace.value ?: return
        val reviewer = ws.ownerName.ifBlank { currentDisplayName }
        runAction("खर्चा अपडेट हो गया!") {
            repository.updateExpense(
                ownerId = ws.ownerId,
                expenseId = expenseId,
                truck = truck,
                expenseName = expenseName,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                note = note,
                parchiPhotoBase64 = parchiPhotoBase64,
                meterPhotoBase64 = meterPhotoBase64,
                odometerKm = odometerKm,
                dieselLiters = dieselLiters,
                liveCameraCapture = liveCameraCapture,
                captureTimeText = captureTimeText,
                captureLocation = captureLocation,
                reviewerName = reviewer
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        val ws = _workspace.value ?: return
        runAction("Expense entry delete ho gayi") {
            repository.deleteExpense(ws.ownerId, expenseId)
        }
    }

    // --- NAGAD BHADA / FREIGHT BILLING ---

    fun addBhadaEntry(
        truck: Truck,
        partyName: String,
        routeNote: String,
        amount: Double,
        collectionType: String,
        dateIso: String,
        supplierId: String = "",
        supplierName: String = "",
        driverEmail: String = "",
        driverKharchaAmount: Double = 0.0,
        driverSalaryType: String = SalaryTypes.MONTHLY,
        autoAddDriverKharchaExpense: Boolean = false,
        billingMode: String = BhadaBillingModes.FIXED,
        weightTons: Double = 0.0,
        ratePerTon: Double = 0.0,
        materialType: String = ""
    ) {
        val ws = _workspace.value ?: return
        val isOwner = _session.value is SessionResolution.OwnerReady
        val collectorName = when (val s = _session.value) {
            is SessionResolution.OwnerReady -> ws.ownerName.ifBlank { currentDisplayName }
            is SessionResolution.StaffApproved -> s.access.staffName.ifBlank { currentDisplayName }
            else -> currentDisplayName
        }
        val successText = if (autoAddDriverKharchaExpense && driverKharchaAmount > 0.0) {
            "भाड़ा और ड्राइवर ट्रिप खर्चा दोनों सेव हो गए!"
        } else {
            "Bhada entry save ho gayi"
        }
        runAction(successText) {
            val dateMillis = DateUtils.isoToMillis(dateIso)
            val resolvedSupEmail = resolveSupplierEmail(supplierId, supplierName, partyName)
            val bhadaRes = repository.addBhadaEntry(
                workspace = ws,
                truck = truck,
                partyName = partyName,
                routeNote = routeNote,
                amount = amount,
                collectionType = collectionType,
                dateIso = dateIso,
                dateMillis = dateMillis,
                isOwner = isOwner,
                collectorName = collectorName,
                supplierId = supplierId,
                supplierName = supplierName,
                supplierEmail = resolvedSupEmail,
                driverEmail = driverEmail,
                driverKharchaAmount = driverKharchaAmount,
                billingMode = billingMode,
                weightTons = weightTons,
                ratePerTon = ratePerTon,
                materialType = materialType
            )
            if (bhadaRes.isSuccess && autoAddDriverKharchaExpense && driverKharchaAmount > 0.0) {
                val expName = if (driverSalaryType == SalaryTypes.PER_TRIP) "Driver Salary" else "Driver Bhatta"
                val routeLabel = buildString {
                    append(supplierName.ifBlank { partyName })
                    if (routeNote.isNotBlank()) append(" • $routeNote")
                    if (driverEmail.isNotBlank()) {
                        val driverObj = _staffList.value.firstOrNull { it.email.equals(driverEmail, ignoreCase = true) }
                        val dName = driverObj?.staffName?.ifBlank { driverEmail.substringBefore("@") } ?: driverEmail.substringBefore("@")
                        append(" (Driver: $dName)")
                    }
                }
                repository.submitExpense(
                    workspace = ws,
                    truck = truck,
                    expenseName = expName,
                    amount = driverKharchaAmount,
                    dateIso = dateIso,
                    dateMillis = dateMillis,
                    note = routeLabel,
                    parchiPhotoBase64 = "",
                    isOwner = isOwner,
                    submitterName = collectorName
                )
            } else {
                bhadaRes
            }
        }
    }

    fun updateBhadaEntry(
        entryId: String,
        truck: Truck?,
        partyName: String,
        materialType: String,
        loadingLocation: String,
        unloadingLocation: String,
        extraNote: String,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        amount: Double,
        collectionType: String,
        dateIso: String
    ) {
        val ws = _workspace.value ?: return
        val cleanParty = partyName.trim()
        val resolvedEmail = resolveSupplierEmail(
            supplierId = "",
            supplierName = cleanParty,
            partyName = cleanParty
        )
        val encodedRoute = com.example.util.RouteLocationCodec.encode(
            loadingLocation = loadingLocation,
            unloadingLocation = unloadingLocation,
            extraNote = extraNote
        )
        runAction("ट्रिप / बिल अपडेट हो गया") {
            repository.updateBhadaEntry(
                ownerId = ws.ownerId,
                entryId = entryId,
                truck = truck,
                partyName = cleanParty,
                materialType = materialType,
                routeNote = encodedRoute,
                billingMode = billingMode,
                weightTons = weightTons,
                ratePerTon = ratePerTon,
                amount = amount,
                collectionType = collectionType,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                supplierName = cleanParty,
                supplierEmail = resolvedEmail
            )
        }
    }

    /**
     * Updates a Trip/Bhada entry AND creates/updates/deletes BOTH its Cash and PhonePe/UPI
     * payment records in one action so Owner can edit both modes inside the trip edit dialog.
     */
    fun updateBhadaWithRowPayments(
        entryId: String,
        truck: Truck?,
        partyName: String,
        materialType: String,
        loadingLocation: String,
        unloadingLocation: String,
        extraNote: String,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        amount: Double,
        collectionType: String,
        dateIso: String,
        existingCashEntry: SupplierEntry?,
        newCashAmount: Double,
        existingPhonePeEntry: SupplierEntry?,
        newPhonePeAmount: Double
    ) {
        val ws = _workspace.value ?: return
        val cleanParty = partyName.trim()
        val slug = cleanParty.lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]+"), ".")
            .trim('.')
            .ifBlank { "party" }
        val resolvedEmail = existingCashEntry?.supplierEmail?.trim()?.takeIf { it.isNotBlank() }
            ?: existingPhonePeEntry?.supplierEmail?.trim()?.takeIf { it.isNotBlank() }
            ?: resolveSupplierEmail(
                supplierId = "",
                supplierName = cleanParty,
                partyName = cleanParty
            ).ifBlank { "$slug@party.truckhisab.app" }

        val encodedRoute = com.example.util.RouteLocationCodec.encode(
            loadingLocation = loadingLocation,
            unloadingLocation = unloadingLocation,
            extraNote = extraNote
        )
        val dateMillis = DateUtils.isoToMillis(dateIso)
        val ownerName = ws.ownerName.ifBlank { currentDisplayName }

        viewModelScope.launch {
            _isBusy.value = true
            var firstError: String? = null
            try {
                // 1) Update Trip / BhadaEntry
                repository.updateBhadaEntry(
                    ownerId = ws.ownerId,
                    entryId = entryId,
                    truck = truck,
                    partyName = cleanParty,
                    materialType = materialType,
                    routeNote = encodedRoute,
                    billingMode = billingMode,
                    weightTons = weightTons,
                    ratePerTon = ratePerTon,
                    amount = amount,
                    collectionType = collectionType,
                    dateIso = dateIso,
                    dateMillis = dateMillis,
                    supplierName = cleanParty,
                    supplierEmail = resolvedEmail
                ).onFailure { firstError = it.localizedMessage }

                // 2) Upsert / Delete Cash payment on this row
                suspend fun syncPayment(
                    existing: SupplierEntry?,
                    newAmt: Double,
                    itemTitle: String,
                    defaultNote: String
                ) {
                    if (existing != null) {
                        val amtChanged = kotlin.math.abs(existing.amount - newAmt) > 0.01
                        val dateChanged = existing.dateIso != dateIso
                        if (newAmt <= 0.0) {
                            repository.deleteSupplierEntry(ws.ownerId, existing.id)
                                .onFailure { if (firstError == null) firstError = it.localizedMessage }
                        } else if (amtChanged || dateChanged) {
                            repository.editSupplierEntryByOwner(
                                ownerId = ws.ownerId,
                                entryId = existing.id,
                                truck = truck,
                                itemTitle = itemTitle,
                                entryType = SupplierEntryTypes.PAYMENT,
                                newAmount = newAmt,
                                dateIso = dateIso,
                                dateMillis = dateMillis,
                                billNumber = existing.billNumber.ifBlank { "JAMA" },
                                note = existing.note.ifBlank { defaultNote },
                                editNote = "ट्रिप एडिट के साथ जमा अपडेट",
                                markApproved = true,
                                reviewerName = ownerName
                            ).onFailure { if (firstError == null) firstError = it.localizedMessage }
                        }
                    } else if (newAmt > 0.0) {
                        repository.addOwnerSupplierEntry(
                            ownerId = ws.ownerId,
                            truck = truck,
                            itemTitle = itemTitle,
                            entryType = SupplierEntryTypes.PAYMENT,
                            amount = newAmt,
                            dateIso = dateIso,
                            dateMillis = dateMillis,
                            billNumber = "JAMA",
                            note = defaultNote,
                            parchiPhotoBase64 = "",
                            supplierEmail = resolvedEmail,
                            supplierName = cleanParty,
                            ownerName = ownerName
                        ).onFailure { if (firstError == null) firstError = it.localizedMessage }
                    }
                }

                syncPayment(
                    existing = existingCashEntry,
                    newAmt = newCashAmount,
                    itemTitle = "जमा प्राप्त (Cash (नकद))",
                    defaultNote = "Cash (नकद) जमा"
                )
                syncPayment(
                    existing = existingPhonePeEntry,
                    newAmt = newPhonePeAmount,
                    itemTitle = "जमा प्राप्त (PhonePe / UPI)",
                    defaultNote = "PhonePe / UPI जमा"
                )

                _message.value = firstError ?: "ट्रिप व जमा विवरण (Cash / PhonePe) अपडेट हो गया!"
            } finally {
                _isBusy.value = false
            }
        }
    }

    /**
     * Records a lump-sum or next-month Bakaya Jama payment for a party — supports entering
     * Cash, PhonePe/UPI, and/or Bank together in one action.
     */
    fun addPartyJamaPayments(
        partyName: String,
        supplierEmail: String,
        truck: Truck?,
        dateIso: String,
        cashAmount: Double,
        phonePeAmount: Double,
        bankAmount: Double,
        note: String
    ) {
        val ws = _workspace.value ?: return
        val cleanParty = partyName.trim()
        if (cleanParty.isBlank()) return
        if (cashAmount <= 0.0 && phonePeAmount <= 0.0 && bankAmount <= 0.0) return

        val slug = cleanParty.lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]+"), ".")
            .trim('.')
            .ifBlank { "party" }
        val resolvedEmail = supplierEmail.trim().takeIf { it.isNotBlank() }
            ?: resolveSupplierEmail(
                supplierId = "",
                supplierName = cleanParty,
                partyName = cleanParty
            ).ifBlank { "$slug@party.truckhisab.app" }

        val dateMillis = DateUtils.isoToMillis(dateIso)
        val ownerName = ws.ownerName.ifBlank { currentDisplayName }
        val cleanNote = note.trim().ifBlank { "पिछला बकाया जमा" }

        viewModelScope.launch {
            _isBusy.value = true
            var savedTotal = 0.0
            var savedCount = 0
            var firstError: String? = null
            try {
                suspend fun saveOne(amount: Double, modeLabel: String) {
                    if (amount <= 0.0) return
                    repository.addOwnerSupplierEntry(
                        ownerId = ws.ownerId,
                        truck = truck,
                        itemTitle = "जमा प्राप्त ($modeLabel)",
                        entryType = SupplierEntryTypes.PAYMENT,
                        amount = amount,
                        dateIso = dateIso,
                        dateMillis = dateMillis,
                        billNumber = "BAKAYA-JAMA",
                        note = "$cleanNote ($modeLabel)",
                        parchiPhotoBase64 = "",
                        supplierEmail = resolvedEmail,
                        supplierName = cleanParty,
                        ownerName = ownerName
                    ).fold(
                        onSuccess = {
                            savedCount++
                            savedTotal += amount
                        },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                saveOne(cashAmount, "Cash (नकद)")
                saveOne(phonePeAmount, "PhonePe / UPI")
                saveOne(bankAmount, "Bank / NEFT")

                _message.value = when {
                    savedCount > 0 -> "$cleanParty का ₹${savedTotal.toLong()} बकाया जमा सेव हो गया!"
                    firstError != null -> firstError
                    else -> "बकाया जमा सेव नहीं हो सका"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    /**
     * Records a Party Order/Trip directly from inside a Party's Khata screen with
     * Loading location, Unloading location, Item/Material, Quantity, Rate, GST%,
     * Auto Total, and optional immediate Cash / PhonePe received.
     */
    fun addPartyOrderEntry(
        partyName: String,
        supplierId: String,
        supplierEmail: String,
        truck: Truck?,
        dateIso: String,
        loadingLocation: String,
        unloadingLocation: String,
        materialType: String,
        quantityTons: Double,
        ratePerTon: Double,
        gstPercent: Double,
        totalAmount: Double,
        cashReceived: Double = 0.0,
        phonePeReceived: Double = 0.0,
        extraNote: String = ""
    ) {
        val ws = _workspace.value ?: return
        val cleanParty = partyName.trim()
        if (cleanParty.isBlank() || totalAmount <= 0.0) return

        val effectiveTruck = truck ?: _trucks.value.firstOrNull() ?: Truck(
            id = "fleet_order",
            truckNumber = ws.firmName.ifBlank { "Fleet" }
        )
        val slug = cleanParty.lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]+"), ".")
            .trim('.')
            .ifBlank { "party" }
        val resolvedEmail = supplierEmail.trim().takeIf { it.isNotBlank() }
            ?: resolveSupplierEmail(
                supplierId = supplierId,
                supplierName = cleanParty,
                partyName = cleanParty
            ).ifBlank { "$slug@party.truckhisab.app" }

        val gstTag = if (gstPercent > 0.0) {
            val pctStr = if (gstPercent % 1.0 == 0.0) gstPercent.toLong().toString()
            else String.format(java.util.Locale.US, "%.2f", gstPercent).trimEnd('0').trimEnd('.')
            "[GST $pctStr%]"
        } else ""

        val combinedExtra = listOf(gstTag, extraNote.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        val encodedRoute = com.example.util.RouteLocationCodec.encode(
            loadingLocation = loadingLocation.trim(),
            unloadingLocation = unloadingLocation.trim(),
            extraNote = combinedExtra
        )
        val billingMode = if (quantityTons > 0.0 && ratePerTon > 0.0) {
            BhadaBillingModes.PER_TON
        } else {
            BhadaBillingModes.FIXED
        }
        val dateMillis = DateUtils.isoToMillis(dateIso)
        val ownerName = ws.ownerName.ifBlank { currentDisplayName }

        viewModelScope.launch {
            _isBusy.value = true
            var firstError: String? = null
            try {
                val bhadaRes = repository.addBhadaEntry(
                    workspace = ws,
                    truck = effectiveTruck,
                    partyName = cleanParty,
                    materialType = materialType.trim(),
                    routeNote = encodedRoute,
                    billingMode = billingMode,
                    weightTons = quantityTons,
                    ratePerTon = ratePerTon,
                    amount = totalAmount,
                    collectionType = CollectionTypes.BANK_CREDIT,
                    dateIso = dateIso,
                    dateMillis = dateMillis,
                    isOwner = true,
                    collectorName = ownerName,
                    supplierId = supplierId,
                    supplierName = cleanParty,
                    supplierEmail = resolvedEmail
                )
                bhadaRes.onFailure { firstError = it.localizedMessage }

                if (bhadaRes.isSuccess) {
                    if (cashReceived > 0.0) {
                        repository.addOwnerSupplierEntry(
                            ownerId = ws.ownerId,
                            truck = effectiveTruck,
                            itemTitle = "जमा प्राप्त (Cash (नकद))",
                            entryType = SupplierEntryTypes.PAYMENT,
                            amount = cashReceived,
                            dateIso = dateIso,
                            dateMillis = dateMillis,
                            billNumber = "ORDER-JAMA",
                            note = "ऑर्डर पर नकद जमा",
                            parchiPhotoBase64 = "",
                            supplierEmail = resolvedEmail,
                            supplierName = cleanParty,
                            ownerName = ownerName
                        )
                    }
                    if (phonePeReceived > 0.0) {
                        repository.addOwnerSupplierEntry(
                            ownerId = ws.ownerId,
                            truck = effectiveTruck,
                            itemTitle = "जमा प्राप्त (PhonePe / UPI)",
                            entryType = SupplierEntryTypes.PAYMENT,
                            amount = phonePeReceived,
                            dateIso = dateIso,
                            dateMillis = dateMillis,
                            billNumber = "ORDER-JAMA",
                            note = "ऑर्डर पर PhonePe जमा",
                            parchiPhotoBase64 = "",
                            supplierEmail = resolvedEmail,
                            supplierName = cleanParty,
                            ownerName = ownerName
                        )
                    }
                    _message.value = "$cleanParty का ऑर्डर ₹${totalAmount.toLong()} सेव हो गया!"
                } else {
                    _message.value = firstError ?: "ऑर्डर सेव नहीं हो सका"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteBhadaEntry(entryId: String) {
        val ws = _workspace.value ?: return
        runAction("Bhada entry delete ho gayi") {
            repository.deleteBhadaEntry(ws.ownerId, entryId)
        }
    }

    fun deletePartyAllRecords(
        partyName: String,
        bhadaIds: List<String>,
        supplierEntryIds: List<String>
    ) {
        val ws = _workspace.value ?: return
        if (bhadaIds.isEmpty() && supplierEntryIds.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var deleted = 0
            var firstError: String? = null
            try {
                bhadaIds.forEach { id ->
                    repository.deleteBhadaEntry(ws.ownerId, id).fold(
                        onSuccess = { deleted++ },
                        onFailure = { if (firstError == null) firstError = it.localizedMessage }
                    )
                }
                supplierEntryIds.forEach { id ->
                    repository.deleteSupplierEntry(ws.ownerId, id).fold(
                        onSuccess = { deleted++ },
                        onFailure = { if (firstError == null) firstError = it.localizedMessage }
                    )
                }
                if (deleted > 0) {
                    _message.value = "$partyName की $deleted एंट्री डिलीट हो गईं"
                } else if (firstError != null) {
                    _message.value = firstError
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun renamePartyRecords(
        oldPartyName: String,
        newPartyName: String,
        bhadaIds: List<String>,
        supplierEntryIds: List<String>,
        linkedSupplierId: String = ""
    ) {
        val ws = _workspace.value ?: return
        val cleanNew = newPartyName.trim().take(60)
        if (cleanNew.isBlank() || cleanNew == oldPartyName.trim()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.renamePartyRecords(
                    ownerId = ws.ownerId,
                    newPartyName = cleanNew,
                    bhadaIds = bhadaIds,
                    supplierEntryIds = supplierEntryIds,
                    linkedSupplierId = linkedSupplierId
                ).fold(
                    onSuccess = { updatedCount ->
                        _message.value = "पार्टी का नाम '$cleanNew' अपडेट हो गया ($updatedCount रिकॉर्ड)!"
                    },
                    onFailure = { err ->
                        _message.value = err.localizedMessage ?: "पार्टी का नाम अपडेट नहीं हो सका"
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- CASH HANDOVER TO OWNER ---

    fun submitCashHandover(
        truck: Truck?,
        amount: Double,
        mode: String,
        dateIso: String,
        note: String
    ) {
        val ws = _workspace.value ?: return
        val staffName = (_session.value as? SessionResolution.StaffApproved)
            ?.access?.staffName?.ifBlank { currentDisplayName }
            ?: currentDisplayName
        runAction("Cash Handover Owner verification ke liye bhej diya gaya") {
            repository.submitCashHandover(
                workspace = ws,
                truck = truck,
                amount = amount,
                mode = mode,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                note = note,
                staffName = staffName
            )
        }
    }

    fun approveCashHandover(handoverId: String) {
        val ws = _workspace.value ?: return
        runAction("Paisa Mil Gaya — Cash Handover Verify ho gaya") {
            repository.approveCashHandover(
                ownerId = ws.ownerId,
                handoverId = handoverId,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun rejectCashHandover(handoverId: String, reason: String) {
        val ws = _workspace.value ?: return
        runAction("Cash Handover Reject kiya gaya") {
            repository.rejectCashHandover(
                ownerId = ws.ownerId,
                handoverId = handoverId,
                reason = reason,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun resubmitRejectedHandover(
        handoverId: String,
        truck: Truck?,
        amount: Double,
        mode: String,
        dateIso: String,
        note: String
    ) {
        val ws = _workspace.value ?: return
        runAction("Cash Handover dobara verification ke liye bheja gaya") {
            repository.resubmitRejectedHandover(
                ownerId = ws.ownerId,
                handoverId = handoverId,
                truck = truck,
                amount = amount,
                mode = mode,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                note = note
            )
        }
    }

    // --- PARTNERS & OWNER SALARY / PERSONAL NIKASI ---

    fun addPartner(
        partnerName: String,
        contactInfo: String,
        linkedTruck: Truck?,
        sharePercent: Double,
        investmentAmount: Double,
        notes: String
    ) {
        val ws = _workspace.value ?: return
        runAction("Partner $partnerName add ho gaya") {
            repository.addPartner(
                ownerId = ws.ownerId,
                partnerName = partnerName,
                contactInfo = contactInfo,
                linkedTruck = linkedTruck,
                sharePercent = sharePercent,
                investmentAmount = investmentAmount,
                notes = notes
            )
        }
    }

    fun deletePartner(partnerId: String) {
        val ws = _workspace.value ?: return
        runAction("Partner hataya gaya") {
            repository.deletePartner(ws.ownerId, partnerId)
        }
    }

    fun addOwnerWithdrawal(
        amount: Double,
        dateIso: String,
        mode: String,
        category: String,
        note: String
    ) {
        val ws = _workspace.value ?: return
        runAction("Owner Nikasi record save ho gaya") {
            repository.addOwnerWithdrawal(
                ownerId = ws.ownerId,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                mode = mode,
                category = category,
                note = note
            )
        }
    }

    fun updateOwnerWithdrawal(
        withdrawalId: String,
        amount: Double,
        dateIso: String,
        mode: String,
        category: String,
        note: String
    ) {
        val ws = _workspace.value ?: return
        runAction("Owner Salary / Nikasi अपडेट हो गई") {
            repository.updateOwnerWithdrawal(
                ownerId = ws.ownerId,
                withdrawalId = withdrawalId,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                mode = mode,
                category = category,
                note = note
            )
        }
    }

    fun deleteOwnerWithdrawal(withdrawalId: String) {
        val ws = _workspace.value ?: return
        runAction("Owner Nikasi record delete ho gaya") {
            repository.deleteOwnerWithdrawal(ws.ownerId, withdrawalId)
        }
    }

    // --- OWNER: SUPPLIER ACCESS MANAGEMENT ---

    fun addSupplierMember(
        email: String,
        name: String,
        category: String,
        routeLocation: String = "",
        distanceKm: Double = 0.0,
        tripDriverKharcha: Double = 0.0,
        salaryDriverKharcha: Double = 0.0,
        ratePerTon: Double = 0.0,
        autoApprove: Boolean = true
    ) {
        val ws = _workspace.value ?: return
        val status = if (autoApprove) AccessStatus.APPROVED else AccessStatus.PENDING
        runAction("Supplier $name ($status) और रेट सेव हो गया") {
            repository.addSupplierMember(
                workspace = ws,
                email = email,
                supplierName = name,
                category = category,
                routeLocation = routeLocation,
                distanceKm = distanceKm,
                tripDriverKharcha = tripDriverKharcha,
                salaryDriverKharcha = salaryDriverKharcha,
                ratePerTon = ratePerTon,
                initialStatus = status,
                allSuppliers = _supplierList.value,
                trucks = _trucks.value
            )
        }
    }

    fun updateSupplierDetails(
        supplier: SupplierAccess,
        name: String,
        category: String,
        routeLocation: String,
        distanceKm: Double,
        tripDriverKharcha: Double,
        salaryDriverKharcha: Double,
        ratePerTon: Double = 0.0
    ) {
        val ws = _workspace.value ?: return
        runAction("$name का सप्लायर व रेट अपडेट हो गया") {
            repository.updateSupplierDetails(
                workspace = ws,
                supplier = supplier,
                supplierName = name,
                category = category,
                routeLocation = routeLocation,
                distanceKm = distanceKm,
                tripDriverKharcha = tripDriverKharcha,
                salaryDriverKharcha = salaryDriverKharcha,
                ratePerTon = ratePerTon,
                allSuppliers = _supplierList.value,
                trucks = _trucks.value
            )
        }
    }

    fun updateSupplierAccessStatus(supplier: SupplierAccess, newStatus: String, statusNote: String = "") {
        val ws = _workspace.value ?: return
        runAction("${supplier.supplierName} ka access '$newStatus' update ho gaya") {
            repository.updateSupplierAccessStatus(
                workspace = ws,
                supplier = supplier,
                newStatus = newStatus,
                statusNote = statusNote,
                allSuppliers = _supplierList.value,
                trucks = _trucks.value
            )
        }
    }

    // --- SUPPLIER HISAB: SUBMIT, APPROVE, REJECT, OWNER EDIT, RESUBMIT ---

    fun submitSupplierEntry(
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        parchiBase64: String
    ) {
        val approved = _session.value as? SessionResolution.SupplierApproved ?: return
        runAction("Hisab Owner ke review ke liye bhej diya gaya") {
            repository.submitSupplierEntry(
                ownerId = approved.access.ownerId,
                truck = truck,
                itemTitle = itemTitle,
                entryType = entryType,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                billNumber = billNumber,
                note = note,
                parchiPhotoBase64 = parchiBase64,
                supplierName = approved.access.supplierName.ifBlank { currentDisplayName }
            )
        }
    }

    /**
     * Unified Supplier post-unloading submission:
     * Submits Material/Bhada bill (if entered) + Cash paid to Driver (if > 0) + PhonePe paid (if > 0)
     * in a single tap so Cash & PhonePe always appear separately and match against Driver & Owner records.
     */
    fun submitSupplierUnloadAndPayment(
        truck: Truck?,
        materialTitle: String,
        loadingLocation: String,
        unloadingLocation: String,
        billAmount: Double,
        cashToDriverAmount: Double,
        phonePeAmount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        parchiBase64: String
    ) {
        val approved = _session.value as? SessionResolution.SupplierApproved ?: return
        if (billAmount <= 0.0 && cashToDriverAmount <= 0.0 && phonePeAmount <= 0.0) {
            _message.value = "कृपया माल राशि, ड्राइवर को नकद या PhonePe राशि में से कम से कम एक डालें"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var savedCount = 0
            var firstError: String? = null
            var photoUsed = false
            val dateMillis = DateUtils.isoToMillis(dateIso)
            val supName = approved.access.supplierName.ifBlank { currentDisplayName }
            val routeCombined = com.example.util.RouteLocationCodec.encode(
                loadingLocation = loadingLocation,
                unloadingLocation = unloadingLocation,
                extraNote = note
            )
            try {
                if (billAmount > 0.0) {
                    val photo = if (!photoUsed && parchiBase64.isNotBlank()) {
                        photoUsed = true
                        parchiBase64
                    } else ""
                    val title = materialTitle.trim().ifBlank { "माल अनलोडिंग / भाड़ा" }
                    repository.submitSupplierEntry(
                        ownerId = approved.access.ownerId,
                        truck = truck,
                        itemTitle = title,
                        entryType = SupplierEntryTypes.BILL,
                        amount = billAmount,
                        dateIso = dateIso,
                        dateMillis = dateMillis,
                        billNumber = billNumber,
                        note = routeCombined,
                        parchiPhotoBase64 = photo,
                        supplierName = supName
                    ).fold(
                        onSuccess = { savedCount++ },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                if (cashToDriverAmount > 0.0) {
                    val photo = if (!photoUsed && parchiBase64.isNotBlank()) {
                        photoUsed = true
                        parchiBase64
                    } else ""
                    val cashNote = buildString {
                        append("Cash (नकद) — ड्राइवर को दिया")
                        if (note.isNotBlank()) append(" • $note")
                    }
                    repository.submitSupplierEntry(
                        ownerId = approved.access.ownerId,
                        truck = truck,
                        itemTitle = "Cash (नकद) — ड्राइवर को दिया",
                        entryType = SupplierEntryTypes.PAYMENT,
                        amount = cashToDriverAmount,
                        dateIso = dateIso,
                        dateMillis = dateMillis,
                        billNumber = billNumber,
                        note = cashNote,
                        parchiPhotoBase64 = photo,
                        supplierName = supName
                    ).fold(
                        onSuccess = { savedCount++ },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                if (phonePeAmount > 0.0) {
                    val photo = if (!photoUsed && parchiBase64.isNotBlank()) {
                        photoUsed = true
                        parchiBase64
                    } else ""
                    val upiNote = buildString {
                        append("PhonePe / UPI जमा")
                        if (note.isNotBlank()) append(" • $note")
                    }
                    repository.submitSupplierEntry(
                        ownerId = approved.access.ownerId,
                        truck = truck,
                        itemTitle = "PhonePe जमा",
                        entryType = SupplierEntryTypes.PAYMENT,
                        amount = phonePeAmount,
                        dateIso = dateIso,
                        dateMillis = dateMillis,
                        billNumber = billNumber,
                        note = upiNote,
                        parchiPhotoBase64 = photo,
                        supplierName = supName
                    ).fold(
                        onSuccess = { savedCount++ },
                        onFailure = { err -> if (firstError == null) firstError = err.localizedMessage }
                    )
                }

                _message.value = when {
                    savedCount > 0 -> "एंट्री मालिक को भेज दी गई — नकद व PhonePe हिसाब में जुड़ गया!"
                    firstError != null -> firstError
                    else -> "एंट्री सेव नहीं हो पाई"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveSupplierEntry(entryId: String) {
        val ws = _workspace.value ?: return
        runAction("Supplier Hisab Approve ho gaya") {
            repository.approveSupplierEntry(
                ownerId = ws.ownerId,
                entryId = entryId,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun rejectSupplierEntry(entryId: String, reason: String) {
        val ws = _workspace.value ?: return
        runAction("Supplier Hisab Reject kiya gaya") {
            repository.rejectSupplierEntry(
                ownerId = ws.ownerId,
                entryId = entryId,
                reason = reason,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun editSupplierEntryByOwner(
        entryId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        newAmount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        editNote: String,
        markApproved: Boolean
    ) {
        val ws = _workspace.value ?: return
        val msg = if (markApproved) "Supplier Hisab Edit aur Approve ho gaya" else "Supplier Hisab Edit ho gaya — Supplier ko dikh jayega"
        runAction(msg) {
            repository.editSupplierEntryByOwner(
                ownerId = ws.ownerId,
                entryId = entryId,
                truck = truck,
                itemTitle = itemTitle,
                entryType = entryType,
                newAmount = newAmount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                billNumber = billNumber,
                note = note,
                editNote = editNote,
                markApproved = markApproved,
                reviewerName = ws.ownerName.ifBlank { currentDisplayName }
            )
        }
    }

    fun resubmitRejectedSupplierEntry(
        entryId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        parchiBase64: String
    ) {
        val approved = _session.value as? SessionResolution.SupplierApproved ?: return
        runAction("Hisab dobara Owner ke approval ke liye bhej diya gaya") {
            repository.resubmitRejectedSupplierEntry(
                ownerId = approved.access.ownerId,
                entryId = entryId,
                truck = truck,
                itemTitle = itemTitle,
                entryType = entryType,
                amount = amount,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                billNumber = billNumber,
                note = note,
                parchiPhotoBase64 = parchiBase64
            )
        }
    }

    fun deleteSupplierEntry(entryId: String) {
        val ws = _workspace.value ?: return
        runAction("Supplier Hisab entry delete ho gayi") {
            repository.deleteSupplierEntry(ws.ownerId, entryId)
        }
    }

    // --- PDF EXPORT ---

    fun exportAuditPdf(context: Context, onReady: (Uri) -> Unit) {
        val ws = _workspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val f = _filters.value
            val periodLabel = DateUtils.periodLabel(f.dateFilterMode, f.customStartIso, f.customEndIso)
            val truckLabel = _trucks.value.firstOrNull { it.id == f.selectedTruckId }?.truckNumber ?: "All Trucks"
            val filterSummary = "Truck: $truckLabel | Status: ${f.selectedStatus}"
            val range = DateUtils.resolveRange(f.dateFilterMode, f.customStartIso, f.customEndIso)
            val periodWithdrawals = _ownerWithdrawals.value.filter { DateUtils.inRange(it.dateIso, range) }

            val res = MonthlyPdfGenerator.generateAndGetUri(
                context = context,
                workspace = ws,
                periodLabel = periodLabel,
                filterSummary = filterSummary,
                summary = fleetSummary.value,
                ledgerEntries = filteredAuditLedger.value,
                ownerWithdrawals = periodWithdrawals
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { uri -> onReady(uri) },
                onFailure = { err -> _message.value = err.localizedMessage ?: "PDF banane mein error aaya" }
            )
        }
    }

    fun exportPartyLedgerPdf(
        context: Context,
        partyName: String,
        supplierId: String = "",
        supplierEmail: String = "",
        onReady: (Uri) -> Unit
    ) {
        val cleanParty = partyName.trim()
        if (cleanParty.isBlank()) {
            _message.value = "पार्टी का नाम उपलब्ध नहीं है।"
            return
        }
        val firmName = _workspace.value?.firmName.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val res = PartyLedgerPdfGenerator.generateAndGetUri(
                context = context,
                firmName = firmName,
                partyName = cleanParty,
                supplierId = supplierId,
                supplierEmail = supplierEmail,
                allBhadaEntries = _bhadaEntries.value,
                allSupplierEntries = _supplierEntries.value
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { uri -> onReady(uri) },
                onFailure = { err -> _message.value = err.localizedMessage ?: "खाता विवरण PDF बनाने में समस्या आई" }
            )
        }
    }

    /**
     * Generates a consolidated All-Party Total Bill PDF for sharing with Partners
     * (optionally including a specific Partner's profit share snapshot).
     */
    fun exportAllPartiesTotalBillPdf(
        context: Context,
        partnerBreakdown: com.example.model.PartnerProfitBreakdown? = null,
        onReady: (Uri) -> Unit
    ) {
        val firmName = _workspace.value?.firmName.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val res = com.example.pdf.AllPartiesBillPdfGenerator.generateAndGetUri(
                context = context,
                firmName = firmName,
                suppliers = _supplierList.value,
                allBhadaEntries = _bhadaEntries.value,
                allSupplierEntries = _supplierEntries.value,
                partnerBreakdown = partnerBreakdown
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { uri -> onReady(uri) },
                onFailure = { err -> _message.value = err.localizedMessage ?: "सभी पार्टी का कुल बिल PDF बनाने में समस्या आई" }
            )
        }
    }

    fun exportMonthlyExpensesPdf(
        context: Context,
        periodLabel: String,
        truckLabel: String,
        expenses: List<TruckExpense>,
        language: AppLanguage = AppLanguage.HI,
        onReady: (Uri) -> Unit
    ) {
        val firmName = _workspace.value?.firmName.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val res = MonthlyExpensePdfGenerator.generateAndGetUri(
                context = context,
                firmName = firmName,
                periodLabel = periodLabel,
                truckLabel = truckLabel,
                expenses = expenses,
                language = language
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { uri -> onReady(uri) },
                onFailure = { err -> _message.value = err.localizedMessage ?: "मासिक खर्चा PDF बनाने में समस्या आई" }
            )
        }
    }

    // --- GOOGLE PLAY POLICY: IN-APP ACCOUNT & DATA DELETION ---

    fun deleteAccountAndData(onDeleted: () -> Unit) {
        val isOwner = _session.value is SessionResolution.OwnerReady
        viewModelScope.launch {
            _isBusy.value = true
            stopObservers()
            val res = repository.deleteCurrentUserAccountAndData(deleteOwnerFleetData = isOwner)
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "अकाउंट और डेटा स्थायी रूप से डिलीट हो गया।"
                    onDeleted()
                },
                onFailure = { err ->
                    _message.value = err.localizedMessage ?: "Account delete karne mein error aaya"
                    refreshSession()
                }
            )
        }
    }

    private fun runAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            val offlineNote = if (!OfflineBackupManager.isDeviceOnline.value) {
                " • फोन में सेव (इंटरनेट पर ऑटो बैकअप होगा)"
            } else ""
            res.fold(
                onSuccess = { _message.value = "$successMsg$offlineNote" },
                onFailure = { err -> _message.value = err.localizedMessage ?: "Action fail ho gaya" }
            )
        }
    }

    override fun onCleared() {
        stopObservers()
        super.onCleared()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return TruckHisabViewModel(TruckHisabRepository(appCtx), appCtx) as T
        }
    }
}
