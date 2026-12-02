package com.example.viewmodel

import android.util.Log
import com.example.data.TruckHisabRepository
import com.example.model.BottomTab
import com.example.model.DashboardSummary
import com.example.model.DateFilterMode
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.Fleet
import com.example.model.LedgerItem
import com.example.model.LedgerTypeFilter
import com.example.model.Trip
import com.example.model.UiState
import com.example.model.Vehicle
import com.example.util.DateUtils
import com.example.util.HisabCalculator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TruckHisabUiData(
    val fleet: Fleet? = null,
    val vehicles: List<Vehicle> = emptyList(),
    val selectedVehicleId: String? = null, // null => All Trucks (defaults to first truck when available)
    val dateFilterMode: DateFilterMode = DateFilterMode.CURRENT_MONTH,
    val customStartIso: String = DateUtils.currentMonthRange().first,
    val customEndIso: String = DateUtils.currentMonthRange().second,
    val periodLabel: String = DateUtils.periodLabel(
        DateFilterMode.CURRENT_MONTH,
        DateUtils.currentMonthRange().first,
        DateUtils.currentMonthRange().second
    ),
    val filteredTrips: List<Trip> = emptyList(),
    val filteredExpenses: List<Expense> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val ledgerItems: List<LedgerItem> = emptyList(),
    val ledgerTypeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val ledgerCategoryFilter: String? = null,
    val ledgerPartnerFilter: String? = null,
    val currentPartnerName: String = "Partner 1",
    val currentPartnerSlot: String = "Partner 1"
)

data class FilterState(
    val selectedVehicleId: String? = null,
    val userClearedVehicleSelection: Boolean = false,
    val dateFilterMode: DateFilterMode = DateFilterMode.CURRENT_MONTH,
    val customStartIso: String = DateUtils.currentMonthRange().first,
    val customEndIso: String = DateUtils.currentMonthRange().second,
    val ledgerTypeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val ledgerCategoryFilter: String? = null,
    val ledgerPartnerFilter: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TruckHisabViewModel(
    private val repository: TruckHisabRepository,
    val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String
) : ViewModel() {

    private val _activeFleetId = MutableStateFlow<String?>(null)
    private val _initError = MutableStateFlow<String?>(null)

    private val _activeTab = MutableStateFlow(BottomTab.DASHBOARD)
    val activeTab: StateFlow<BottomTab> = _activeTab.asStateFlow()

    private val _editingTrip = MutableStateFlow<Trip?>(null)
    val editingTrip: StateFlow<Trip?> = _editingTrip.asStateFlow()

    private val _editingExpense = MutableStateFlow<Expense?>(null)
    val editingExpense: StateFlow<Expense?> = _editingExpense.asStateFlow()

    private val _prefillExpenseCategory = MutableStateFlow<ExpenseCategory?>(null)
    val prefillExpenseCategory: StateFlow<ExpenseCategory?> = _prefillExpenseCategory.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())

    private val fleetFlow = _activeFleetId.flatMapLatest { fleetId ->
        if (fleetId.isNullOrBlank()) flowOf(null)
        else repository.observeFleet(fleetId)
    }

    private val vehiclesFlow = _activeFleetId.flatMapLatest { fleetId ->
        if (fleetId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeVehicles(fleetId)
    }

    private val tripsFlow = _activeFleetId.flatMapLatest { fleetId ->
        if (fleetId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeTrips(fleetId)
    }

    private val expensesFlow = _activeFleetId.flatMapLatest { fleetId ->
        if (fleetId.isNullOrBlank()) flowOf(emptyList())
        else repository.observeExpenses(fleetId)
    }

    // Tracks last memberUids count synced so we only run sync once when a new partner joins
    private var lastSyncedMembersKey: String = ""

    private data class RawDataBundle(
        val fleet: Fleet?,
        val vehicles: List<Vehicle>,
        val trips: List<Trip>,
        val expenses: List<Expense>,
        val filters: FilterState
    )

    val uiState: StateFlow<UiState<TruckHisabUiData>> = combine(
        combine(fleetFlow, vehiclesFlow, tripsFlow, expensesFlow, _filterState) { fleet, vehicles, trips, expenses, filters ->
            RawDataBundle(fleet, vehicles, trips, expenses, filters)
        },
        _activeFleetId,
        _initError
    ) { bundle, fleetId, initError ->
        if (initError != null) {
            return@combine UiState.Error(initError)
        }
        if (fleetId.isNullOrBlank() || bundle.fleet == null) {
            return@combine UiState.Loading
        }

        val fleet = bundle.fleet
        val vehicles = bundle.vehicles
        val trips = bundle.trips
        val expenses = bundle.expenses
        val filters = bundle.filters

        // Auto-propagate newly joined partner UIDs to existing fleet docs
        val membersKey = "${fleet.id}:${fleet.memberUids.sorted().joinToString(",")}"
        if (fleet.memberUids.size > 1 && membersKey != lastSyncedMembersKey) {
            val needsSync = vehicles.any { it.memberUids.toSet() != fleet.memberUids.toSet() } ||
                trips.any { it.memberUids.toSet() != fleet.memberUids.toSet() } ||
                expenses.any { it.memberUids.toSet() != fleet.memberUids.toSet() }
            if (needsSync) {
                lastSyncedMembersKey = membersKey
                viewModelScope.launch {
                    repository.syncMemberUidsAcrossFleet(
                        fleetId = fleet.id,
                        targetMemberUids = fleet.memberUids,
                        vehicles = vehicles,
                        trips = trips,
                        expenses = expenses
                    )
                }
            }
        }

        // Default to first truck if user hasn't explicitly chosen "All Trucks"
        val effectiveVehicleId = when {
            filters.selectedVehicleId != null && vehicles.any { it.id == filters.selectedVehicleId } ->
                filters.selectedVehicleId
            !filters.userClearedVehicleSelection && vehicles.isNotEmpty() ->
                vehicles.first().id
            else -> null
        }

        val (startIso, endIso) = when (filters.dateFilterMode) {
            DateFilterMode.CURRENT_MONTH -> DateUtils.currentMonthRange()
            DateFilterMode.LAST_MONTH -> DateUtils.lastMonthRange()
            DateFilterMode.CUSTOM_RANGE -> {
                if (filters.customStartIso <= filters.customEndIso) {
                    filters.customStartIso to filters.customEndIso
                } else {
                    filters.customEndIso to filters.customStartIso
                }
            }
        }

        val vehicleTrips = if (effectiveVehicleId == null) trips
        else trips.filter { it.vehicleId == effectiveVehicleId }

        val vehicleExpensesAllTime = if (effectiveVehicleId == null) expenses
        else expenses.filter { it.vehicleId == effectiveVehicleId }

        val filteredTrips = vehicleTrips.filter { it.dateIso in startIso..endIso }
        val filteredExpenses = vehicleExpensesAllTime.filter { it.dateIso in startIso..endIso }

        val summary = HisabCalculator.calculate(
            fleet = fleet,
            allVehicleExpenses = vehicleExpensesAllTime,
            filteredTrips = filteredTrips,
            filteredExpenses = filteredExpenses
        )

        // Build filtered chronological combined ledger
        val tripLedger = if (filters.ledgerTypeFilter != LedgerTypeFilter.EXPENSES_ONLY && filters.ledgerCategoryFilter == null) {
            filteredTrips
                .filter { trip ->
                    filters.ledgerPartnerFilter == null || trip.receivedBy == filters.ledgerPartnerFilter
                }
                .map { LedgerItem.TripItem(it) }
        } else {
            emptyList()
        }

        val expenseLedger = if (filters.ledgerTypeFilter != LedgerTypeFilter.TRIPS_ONLY) {
            filteredExpenses
                .filter { exp ->
                    (filters.ledgerCategoryFilter == null || exp.category == filters.ledgerCategoryFilter) &&
                        (filters.ledgerPartnerFilter == null || exp.paidBy == filters.ledgerPartnerFilter)
                }
                .map { LedgerItem.ExpenseItem(it) }
        } else {
            emptyList()
        }

        val combinedLedger = (tripLedger + expenseLedger).sortedWith(
            compareByDescending<LedgerItem> { it.dateIso }
                .thenByDescending { it.sortTimestampMillis }
        )

        val currentPartnerName = fleet.currentPartnerDisplayName(currentUserId, userDisplayName)
        val currentPartnerSlot = fleet.partnerSlotForUid(currentUserId)

        UiState.Success(
            TruckHisabUiData(
                fleet = fleet,
                vehicles = vehicles,
                selectedVehicleId = effectiveVehicleId,
                dateFilterMode = filters.dateFilterMode,
                customStartIso = startIso,
                customEndIso = endIso,
                periodLabel = DateUtils.periodLabel(filters.dateFilterMode, startIso, endIso),
                filteredTrips = filteredTrips,
                filteredExpenses = filteredExpenses,
                summary = summary,
                ledgerItems = combinedLedger,
                ledgerTypeFilter = filters.ledgerTypeFilter,
                ledgerCategoryFilter = filters.ledgerCategoryFilter,
                ledgerPartnerFilter = filters.ledgerPartnerFilter,
                currentPartnerName = currentPartnerName,
                currentPartnerSlot = currentPartnerSlot
            )
        )
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing fleet streams", rootError)
            emit(UiState.Error(rootError.message ?: "Data load karne mein problem aayi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        initializeSession()
    }

    fun initializeSession() {
        viewModelScope.launch {
            _initError.value = null
            val result = repository.ensureUserAndActiveFleet(
                displayName = userDisplayName.ifBlank { "Partner 1" },
                email = userEmail
            )
            result.onSuccess { fleetId ->
                _activeFleetId.value = fleetId
            }.onFailure { err ->
                _initError.value = err.message ?: "Fleet setup nahi ho paya. Dobara retry karein."
            }
        }
    }

    fun selectTab(tab: BottomTab) {
        if (tab != BottomTab.ADD_TRIP) _editingTrip.value = null
        if (tab != BottomTab.ADD_KHARCHA) {
            _editingExpense.value = null
            _prefillExpenseCategory.value = null
        }
        _activeTab.value = tab
    }

    fun openFastagRecharge() {
        _editingExpense.value = null
        _prefillExpenseCategory.value = ExpenseCategory.FASTAG_RECHARGE
        _activeTab.value = BottomTab.ADD_KHARCHA
    }

    fun startEditTrip(trip: Trip) {
        _editingTrip.value = trip
        _activeTab.value = BottomTab.ADD_TRIP
    }

    fun startEditExpense(expense: Expense) {
        _prefillExpenseCategory.value = null
        _editingExpense.value = expense
        _activeTab.value = BottomTab.ADD_KHARCHA
    }

    fun cancelEdit() {
        _editingTrip.value = null
        _editingExpense.value = null
        _prefillExpenseCategory.value = null
        _activeTab.value = BottomTab.HISAB_PDF
    }

    fun selectVehicle(vehicleId: String?) {
        _filterState.value = _filterState.value.copy(
            selectedVehicleId = vehicleId,
            userClearedVehicleSelection = (vehicleId == null)
        )
    }

    fun setDateFilterMode(mode: DateFilterMode) {
        _filterState.value = _filterState.value.copy(dateFilterMode = mode)
    }

    fun setCustomDateRange(startIso: String, endIso: String) {
        _filterState.value = _filterState.value.copy(
            dateFilterMode = DateFilterMode.CUSTOM_RANGE,
            customStartIso = startIso,
            customEndIso = endIso
        )
    }

    fun setLedgerTypeFilter(type: LedgerTypeFilter) {
        _filterState.value = _filterState.value.copy(ledgerTypeFilter = type)
    }

    fun setLedgerCategoryFilter(categoryLabel: String?) {
        _filterState.value = _filterState.value.copy(ledgerCategoryFilter = categoryLabel)
    }

    fun setLedgerPartnerFilter(partnerKey: String?) {
        _filterState.value = _filterState.value.copy(ledgerPartnerFilter = partnerKey)
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    // --- MUTATIONS ---

    fun addVehicle(vehicleNumber: String, modelName: String, driverName: String, onDone: () -> Unit) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val fleet = currentData.fleet ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addVehicle(
                fleet = fleet,
                vehicleNumber = vehicleNumber,
                modelName = modelName,
                driverName = driverName,
                addedBy = currentData.currentPartnerName
            )
            _isSaving.value = false
            res.onSuccess { newId ->
                selectVehicle(newId)
                _snackbarMessage.value = "Naya truck ${vehicleNumber.trim().uppercase()} add ho gaya!"
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Truck add nahi ho paya"
            }
        }
    }

    fun updateVehicle(vehicleId: String, vehicleNumber: String, modelName: String, driverName: String, onDone: () -> Unit) {
        val fleetId = _activeFleetId.value ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateVehicle(fleetId, vehicleId, vehicleNumber, modelName, driverName)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessage.value = "Truck details update ho gayi!"
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Truck update nahi ho paya"
            }
        }
    }

    fun updateFleetSettings(
        fleetName: String,
        partner1Name: String,
        partner2Name: String,
        partner3Name: String,
        onDone: () -> Unit
    ) {
        val fleetId = _activeFleetId.value ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateFleetSettings(fleetId, fleetName, partner1Name, partner2Name, partner3Name)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessage.value = "Partner & Fleet details save ho gayi!"
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Settings save nahi hui"
            }
        }
    }

    fun joinSharedFleet(inviteCode: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.joinFleetByInviteCode(
                rawCode = inviteCode,
                partnerDisplayName = userDisplayName.ifBlank { "Partner" },
                email = userEmail
            )
            _isSaving.value = false
            res.onSuccess { joinedFleetId ->
                _activeFleetId.value = joinedFleetId
                _snackbarMessage.value = "Shared Fleet join ho gayi! Live sync chalu hai."
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Fleet join nahi ho payi"
            }
        }
    }

    fun saveTrip(
        vehicle: Vehicle,
        dateIso: String,
        partyName: String,
        fromLocation: String,
        toLocation: String,
        weightTons: Double,
        ratePerTon: Double,
        totalBhada: Double,
        advanceReceived: Double,
        balancePending: Double,
        paymentStatus: String,
        receivedBy: String,
        notes: String
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val fleet = currentData.fleet ?: return
        val editingId = _editingTrip.value?.id

        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveTrip(
                fleet = fleet,
                existingTripId = editingId,
                vehicle = vehicle,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                partyName = partyName,
                fromLocation = fromLocation,
                toLocation = toLocation,
                weightTons = weightTons,
                ratePerTon = ratePerTon,
                totalBhada = totalBhada,
                advanceReceived = advanceReceived,
                balancePending = balancePending,
                paymentStatus = paymentStatus,
                receivedBy = receivedBy,
                notes = notes,
                addedBy = currentData.currentPartnerName
            )
            _isSaving.value = false
            res.onSuccess {
                _editingTrip.value = null
                _snackbarMessage.value = if (editingId == null) {
                    "Trip save ho gayi! Sabhi partners ko live dikhegi."
                } else {
                    "Trip update ho gayi!"
                }
                _activeTab.value = BottomTab.DASHBOARD
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Trip save nahi ho payi"
            }
        }
    }

    fun deleteTrip(tripId: String) {
        val fleetId = _activeFleetId.value ?: return
        viewModelScope.launch {
            val res = repository.deleteTrip(fleetId, tripId)
            res.onSuccess {
                _snackbarMessage.value = "Trip entry delete ho gayi."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Delete fail ho gaya"
            }
        }
    }

    fun saveExpense(
        vehicle: Vehicle,
        dateIso: String,
        category: ExpenseCategory,
        amount: Double,
        litres: Double?,
        paidBy: String,
        notes: String
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val fleet = currentData.fleet ?: return
        val editingId = _editingExpense.value?.id

        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveExpense(
                fleet = fleet,
                existingExpenseId = editingId,
                vehicle = vehicle,
                dateIso = dateIso,
                dateMillis = DateUtils.isoToMillis(dateIso),
                category = category,
                amount = amount,
                litres = litres,
                paidBy = paidBy,
                notes = notes,
                addedBy = currentData.currentPartnerName
            )
            _isSaving.value = false
            res.onSuccess {
                _editingExpense.value = null
                _prefillExpenseCategory.value = null
                _snackbarMessage.value = if (editingId == null) {
                    "Kharcha (${category.shortLabel}) save ho gaya!"
                } else {
                    "Kharcha update ho gaya!"
                }
                _activeTab.value = BottomTab.DASHBOARD
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Kharcha save nahi ho paya"
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        val fleetId = _activeFleetId.value ?: return
        viewModelScope.launch {
            val res = repository.deleteExpense(fleetId, expenseId)
            res.onSuccess {
                _snackbarMessage.value = "Kharcha entry delete ho gayi."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Delete fail ho gaya"
            }
        }
    }

    private companion object {
        const val TAG = "TruckHisabVM"
    }
}
