package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.GoogleAuthHelper
import com.example.data.TruckHisabRepository
import com.example.model.BottomTab
import com.example.model.UiState
import com.example.model.Vehicle
import com.example.ui.components.AddOrEditTruckDialog
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.PartnerFleetSettingsDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HisabLedgerScreen
import com.example.ui.screens.KharchaEntryScreen
import com.example.ui.screens.TripEntryScreen
import com.example.ui.theme.TruckHisabTheme
import com.example.viewmodel.TruckHisabViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TruckHisabTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty().ifBlank {
            user.email?.substringBefore("@").orEmpty().ifBlank { "Partner 1" }
        }
        val email = user.email.orEmpty()

        // Key composition AND ViewModel by uid so signing out or switching partners cleanly resets listeners
        key(uid) {
            val viewModel: TruckHisabViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        TruckHisabViewModel(
                            repository = TruckHisabRepository(db),
                            currentUserId = uid,
                            userDisplayName = displayName,
                            userEmail = email
                        )
                    }
                }
            )
            TruckHisabShell(viewModel = viewModel)
        }
    }
}

private fun tabIcons(tab: BottomTab): Pair<ImageVector, ImageVector> = when (tab) {
    BottomTab.DASHBOARD -> Icons.Filled.Dashboard to Icons.Outlined.Dashboard
    BottomTab.ADD_TRIP -> Icons.Filled.AddCircle to Icons.Outlined.AddCircleOutline
    BottomTab.ADD_KHARCHA -> Icons.Filled.LocalGasStation to Icons.Outlined.LocalGasStation
    BottomTab.HISAB_PDF -> Icons.Filled.Assessment to Icons.Outlined.Assessment
}

@Composable
private fun TruckHisabShell(viewModel: TruckHisabViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val editingTrip by viewModel.editingTrip.collectAsStateWithLifecycle()
    val editingExpense by viewModel.editingExpense.collectAsStateWithLifecycle()
    val prefillCategory by viewModel.prefillExpenseCategory.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var showAddTruckDialog by remember { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var showPartnerSettings by remember { mutableStateOf(false) }
    var showCustomDateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // BackHandler returns from secondary tabs or active edits back to Dashboard/Ledger
    BackHandler(enabled = activeTab != BottomTab.DASHBOARD) {
        if (editingTrip != null || editingExpense != null) {
            viewModel.cancelEdit()
        } else {
            viewModel.selectTab(BottomTab.DASHBOARD)
        }
    }

    val successData = (uiState as? UiState.Success)?.data

    // Modals
    if (showAddTruckDialog && successData != null) {
        AddOrEditTruckDialog(
            existingVehicle = null,
            isSaving = isSaving,
            onDismiss = { showAddTruckDialog = false },
            onSave = { number, model, driver ->
                viewModel.addVehicle(number, model, driver) {
                    showAddTruckDialog = false
                }
            }
        )
    }

    if (editingVehicle != null && successData != null) {
        val target = editingVehicle!!
        AddOrEditTruckDialog(
            existingVehicle = target,
            isSaving = isSaving,
            onDismiss = { editingVehicle = null },
            onSave = { number, model, driver ->
                viewModel.updateVehicle(target.id, number, model, driver) {
                    editingVehicle = null
                }
            }
        )
    }

    if (showPartnerSettings && successData?.fleet != null) {
        PartnerFleetSettingsDialog(
            fleet = successData.fleet,
            isSaving = isSaving,
            onDismiss = { showPartnerSettings = false },
            onSaveSettings = { fleetName, p1, p2, p3 ->
                viewModel.updateFleetSettings(fleetName, p1, p2, p3) {
                    showPartnerSettings = false
                }
            },
            onJoinFleet = { code ->
                viewModel.joinSharedFleet(code) {
                    showPartnerSettings = false
                }
            },
            onCopiedInviteCode = {
                viewModel.showMessage("Invite code copy ho gaya! WhatsApp par share karein.")
            },
            onSignOut = {
                showPartnerSettings = false
                GoogleAuthHelper.signOut(credentialManager, scope)
            }
        )
    }

    if (showCustomDateDialog && successData != null) {
        CustomDateRangeDialog(
            initialStartIso = successData.customStartIso,
            initialEndIso = successData.customEndIso,
            onDismiss = { showCustomDateDialog = false },
            onApply = { startIso, endIso ->
                viewModel.setCustomDateRange(startIso, endIso)
                showCustomDateDialog = false
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        BottomTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val (filled, outlined) = tabIcons(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) filled else outlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        BottomTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val (filled, outlined) = tabIcons(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) filled else outlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)

                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Truck Hisab live sync ho raha hai...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Data Load Nahi Ho Paya",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(onClick = { viewModel.initializeSession() }) {
                                    Text("Dobara Retry Karein")
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            when (activeTab) {
                                BottomTab.DASHBOARD -> DashboardScreen(
                                    data = data,
                                    onSelectVehicle = { viewModel.selectVehicle(it) },
                                    onAddTruckClick = { showAddTruckDialog = true },
                                    onEditTruckClick = { editingVehicle = it },
                                    onSelectDateMode = { viewModel.setDateFilterMode(it) },
                                    onOpenCustomDatePicker = { showCustomDateDialog = true },
                                    onRechargeFastagClick = { viewModel.openFastagRecharge() },
                                    onOpenPartnerSettings = { showPartnerSettings = true },
                                    modifier = contentModifier
                                )

                                BottomTab.ADD_TRIP -> TripEntryScreen(
                                    data = data,
                                    editingTrip = editingTrip,
                                    isSaving = isSaving,
                                    onSaveTrip = { vehicle, dateIso, party, from, to, weight, rate, total, advance, balance, status, receivedBy, notes ->
                                        viewModel.saveTrip(
                                            vehicle, dateIso, party, from, to, weight, rate, total,
                                            advance, balance, status, receivedBy, notes
                                        )
                                    },
                                    onCancelEdit = { viewModel.cancelEdit() },
                                    modifier = contentModifier
                                )

                                BottomTab.ADD_KHARCHA -> KharchaEntryScreen(
                                    data = data,
                                    editingExpense = editingExpense,
                                    prefillCategory = prefillCategory,
                                    isSaving = isSaving,
                                    onSaveExpense = { vehicle, dateIso, cat, amount, litres, paidBy, notes ->
                                        viewModel.saveExpense(vehicle, dateIso, cat, amount, litres, paidBy, notes)
                                    },
                                    onCancelEdit = { viewModel.cancelEdit() },
                                    modifier = contentModifier
                                )

                                BottomTab.HISAB_PDF -> HisabLedgerScreen(
                                    data = data,
                                    onSetTypeFilter = { viewModel.setLedgerTypeFilter(it) },
                                    onSetCategoryFilter = { viewModel.setLedgerCategoryFilter(it) },
                                    onSetPartnerFilter = { viewModel.setLedgerPartnerFilter(it) },
                                    onEditTrip = { viewModel.startEditTrip(it) },
                                    onDeleteTrip = { viewModel.deleteTrip(it) },
                                    onEditExpense = { viewModel.startEditExpense(it) },
                                    onDeleteExpense = { viewModel.deleteExpense(it) },
                                    onShowMessage = { viewModel.showMessage(it) },
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
