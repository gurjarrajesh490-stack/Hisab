package com.example

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.GoogleAuthHelper
import com.example.model.AccessStatus
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.DateFilterMode
import com.example.model.FleetWorkspace
import com.example.model.ManageSection
import com.example.model.OwnerTab
import com.example.model.OwnerWithdrawal
import com.example.model.SalaryTypes
import com.example.model.SessionResolution
import com.example.model.StaffAccess
import com.example.model.StaffTab
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierTab
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.ui.components.ActiveGaadiSwitcherBar
import com.example.ui.components.AddBhadaDialog
import com.example.ui.components.AddExpenseNameDialog
import com.example.ui.components.AddOrEditOwnerNikasiDialog
import com.example.ui.components.AddOrEditStaffDialog
import com.example.ui.components.AddOrEditSupplierDialog
import com.example.ui.components.AddOrEditTruckDialog
import com.example.ui.components.AddPartnerDialog
import com.example.ui.components.AiParchiScannerDialog
import com.example.ui.components.ApproveExpenseDialog
import com.example.ui.components.CashHandoverDialog
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.DeleteAccountConfirmDialog
import com.example.ui.components.EditBhadaEntryDialog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.LanguageSelectionScreen
import com.example.ui.components.LegalPoliciesDialog
import com.example.ui.components.LegalPolicyTab
import com.example.ui.components.LogoutConfirmDialog
import com.example.ui.components.OwnerEditSupplierEntryDialog
import com.example.ui.components.ParchiPhotoViewerDialog
import com.example.ui.components.QuickExpenseEntryDialog
import com.example.ui.components.RejectReasonDialog
import com.example.ui.components.SupplierHisabEntryDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OwnerApprovalsScreen
import com.example.ui.screens.OwnerLedgerScreen
import com.example.ui.screens.OwnerManageScreen
import com.example.ui.screens.OwnerOnboardingScreen
import com.example.ui.screens.OwnerTrucksScreen
import com.example.ui.screens.RoleChoiceScreen
import com.example.ui.screens.StaffAccessGateScreen
import com.example.ui.screens.StaffBhadaHandoverScreen
import com.example.ui.screens.StaffHomeScreen
import com.example.ui.screens.StaffMyExpensesScreen
import com.example.ui.screens.SupplierHisabScreen
import com.example.ui.screens.SupplierSummaryScreen
import com.example.ui.theme.TruckHisabTheme
import com.example.util.LanguagePrefs
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.configureAppCheck
import com.example.util.stringsFor
import com.example.viewmodel.TruckHisabViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase calls
        configureAppCheck(this, intent)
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
    val context = LocalContext.current
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var selectedLanguage by remember { mutableStateOf(LanguagePrefs.getSavedLanguage(context)) }
    var hasChosenLanguage by remember { mutableStateOf(LanguagePrefs.hasChosenLanguage(context)) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var activeLegalTab by remember { mutableStateOf<LegalPolicyTab?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            currentUser = fa.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides selectedLanguage,
        LocalAppStrings provides stringsFor(selectedLanguage)
    ) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onOpenLanguagePicker = { showLanguagePicker = true },
                onOpenTerms = { activeLegalTab = LegalPolicyTab.TERMS },
                onOpenPrivacy = { activeLegalTab = LegalPolicyTab.PRIVACY },
                onAuthSuccess = { currentUser = auth.currentUser }
            )
        } else if (!hasChosenLanguage) {
            // Immediately ask user for their preferred Indian language right after login
            LanguageSelectionScreen(
                currentLanguage = selectedLanguage,
                onConfirmLanguage = { lang ->
                    selectedLanguage = lang
                    hasChosenLanguage = true
                    LanguagePrefs.saveLanguage(context, lang, markChosen = true)
                }
            )
        } else {
            key(user.uid) {
                AuthenticatedRoot(
                    uid = user.uid,
                    onOpenLanguagePicker = { showLanguagePicker = true },
                    onOpenTerms = { activeLegalTab = LegalPolicyTab.TERMS },
                    onOpenPrivacy = { activeLegalTab = LegalPolicyTab.PRIVACY }
                )
            }
        }

        if (showLanguagePicker) {
            LanguagePickerDialog(
                currentLanguage = selectedLanguage,
                onDismiss = { showLanguagePicker = false },
                onSelectLanguage = { lang ->
                    selectedLanguage = lang
                    hasChosenLanguage = true
                    LanguagePrefs.saveLanguage(context, lang, markChosen = true)
                }
            )
        }

        activeLegalTab?.let { tab ->
            LegalPoliciesDialog(
                initialTab = tab,
                onDismiss = { activeLegalTab = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedRoot(
    uid: String,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: TruckHisabViewModel = viewModel(
        key = uid,
        factory = TruckHisabViewModel.Factory(context)
    )

    val session by vm.session.collectAsStateWithLifecycle()
    val workspace by vm.workspace.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val streamError by vm.streamError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    LaunchedEffect(streamError) {
        streamError?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStreamError()
        }
    }

    val performSignOut: () -> Unit = {
        vm.clearOfflineCacheOnSignOut()
        GoogleAuthHelper.signOut(credentialManager, scope) {}
    }

    when (val sess = session) {
        SessionResolution.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Account check ho raha hai...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is SessionResolution.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Load Error", style = MaterialTheme.typography.headlineSmall)
                    Text(sess.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    Button(onClick = { vm.refreshSession() }) { Text("Retry") }
                    OutlinedButton(onClick = performSignOut) { Text("Sign Out") }
                }
            }
        }

        SessionResolution.ChooseRole -> {
            RoleChoiceScreen(
                userEmail = vm.currentEmail,
                userName = vm.currentDisplayName,
                onSelectOwner = { vm.chooseOwnerRole() },
                onSelectStaff = { vm.chooseStaffRole() },
                onSelectSupplier = { vm.chooseSupplierRole() },
                onOpenLanguagePicker = onOpenLanguagePicker,
                onSignOut = performSignOut
            )
        }

        SessionResolution.OwnerOnboarding -> {
            OwnerOnboardingScreen(
                ownerEmail = vm.currentEmail,
                defaultOwnerName = vm.currentDisplayName,
                isBusy = isBusy,
                onBackToRoleChoice = { vm.backToRoleChooser() },
                onCompleteSetup = { firm, ownerName, trucks, items, staff, partners ->
                    vm.completeOwnerSetup(firm, ownerName, trucks, items, staff, partners)
                }
            )
        }

        is SessionResolution.StaffPending,
        is SessionResolution.StaffDenied,
        is SessionResolution.StaffNotAdded -> {
            StaffAccessGateScreen(
                state = sess,
                userEmail = vm.currentEmail,
                onRefreshStatus = { vm.chooseStaffRole() },
                onSwitchToOwnerSetup = { vm.backToRoleChooser() },
                onSignOut = performSignOut
            )
        }

        is SessionResolution.SupplierPending,
        is SessionResolution.SupplierDenied,
        is SessionResolution.SupplierNotAdded -> {
            StaffAccessGateScreen(
                state = sess,
                userEmail = vm.currentEmail,
                onRefreshStatus = { vm.chooseSupplierRole() },
                onSwitchToOwnerSetup = { vm.backToRoleChooser() },
                onSignOut = performSignOut
            )
        }

        is SessionResolution.OwnerReady -> {
            val ws = workspace ?: FleetWorkspace(ownerId = sess.ownerId, ownerEmail = vm.currentEmail, ownerName = vm.currentDisplayName)
            OwnerAppShell(
                vm = vm,
                workspace = ws,
                snackbarHostState = snackbarHostState,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy,
                onRequestDeleteAccount = { showDeleteAccountDialog = true },
                onSignOut = { showLogoutConfirmDialog = true }
            )
        }

        is SessionResolution.StaffApproved -> {
            StaffAppShell(
                vm = vm,
                workspace = workspace,
                staffAccess = sess.access,
                snackbarHostState = snackbarHostState,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy,
                onRequestDeleteAccount = { showDeleteAccountDialog = true },
                onSignOut = { showLogoutConfirmDialog = true }
            )
        }

        is SessionResolution.SupplierApproved -> {
            SupplierAppShell(
                vm = vm,
                workspace = workspace,
                supplierAccess = sess.access,
                snackbarHostState = snackbarHostState,
                onOpenLanguagePicker = onOpenLanguagePicker,
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy,
                onRequestDeleteAccount = { showDeleteAccountDialog = true },
                onSignOut = { showLogoutConfirmDialog = true }
            )
        }
    }

    if (showLogoutConfirmDialog) {
        LogoutConfirmDialog(
            userEmail = vm.currentEmail,
            onDismiss = { showLogoutConfirmDialog = false },
            onConfirmLogout = {
                showLogoutConfirmDialog = false
                performSignOut()
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountConfirmDialog(
            isOwner = session is SessionResolution.OwnerReady,
            userEmail = vm.currentEmail,
            isBusy = isBusy,
            onDismiss = { showDeleteAccountDialog = false },
            onConfirmDelete = {
                vm.deleteAccountAndData {
                    showDeleteAccountDialog = false
                    performSignOut()
                }
            }
        )
    }
}

private data class QuickExpenseLaunch(
    val expenseName: String,
    val truckId: String? = null,
    val initialAmount: Double? = null,
    val initialNote: String = ""
)

@Composable
private fun OwnerAppShell(
    vm: TruckHisabViewModel,
    workspace: FleetWorkspace,
    snackbarHostState: SnackbarHostState,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var currentTab by rememberSaveable { mutableStateOf(OwnerTab.TRUCKS) }
    var activeManageSection by rememberSaveable { mutableStateOf(ManageSection.STAFF) }

    BackHandler(enabled = currentTab != OwnerTab.TRUCKS) {
        currentTab = OwnerTab.TRUCKS
    }

    val trucks by vm.trucks.collectAsStateWithLifecycle()
    val activeTruck by vm.activeTruck.collectAsStateWithLifecycle()
    val expenses by vm.scopedExpenses.collectAsStateWithLifecycle()
    val allBhadaEntries by vm.bhadaEntries.collectAsStateWithLifecycle()
    val handovers by vm.scopedCashHandovers.collectAsStateWithLifecycle()
    val staffList by vm.staffList.collectAsStateWithLifecycle()
    val supplierList by vm.supplierList.collectAsStateWithLifecycle()
    val supplierEntries by vm.scopedSupplierEntries.collectAsStateWithLifecycle()
    val allSupplierEntries by vm.supplierEntries.collectAsStateWithLifecycle()
    val partners by vm.partners.collectAsStateWithLifecycle()
    val withdrawals by vm.ownerWithdrawals.collectAsStateWithLifecycle()
    val summary by vm.fleetSummary.collectAsStateWithLifecycle()
    val monthlySummary by vm.currentMonthSummary.collectAsStateWithLifecycle()
    val lastMonthSummary by vm.lastMonthSummary.collectAsStateWithLifecycle()
    val auditLedger by vm.filteredAuditLedger.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val expenseItems by vm.quickExpenseItems.collectAsStateWithLifecycle()
    val supplierRoutes by vm.activeSupplierRoutes.collectAsStateWithLifecycle()
    val savedParties by vm.savedPartyNames.collectAsStateWithLifecycle()
    val aiScanState by vm.aiScanState.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val isDeviceOnline by vm.isDeviceOnline.collectAsStateWithLifecycle()
    val hasPendingBackup by vm.hasPendingBackup.collectAsStateWithLifecycle()
    val lastBackupMillis by vm.lastBackupMillis.collectAsStateWithLifecycle()
    val isAutoSyncing by vm.isAutoSyncing.collectAsStateWithLifecycle()
    val emiPlans by vm.emiPlans.collectAsStateWithLifecycle()
    val allOwnerExpenses by vm.expenses.collectAsStateWithLifecycle()
    val appLanguage = com.example.util.LocalAppLanguage.current

    val pendingTotal = summary.pendingExpenseCount + summary.pendingHandoverCount + summary.pendingSupplierCount

    // Dialog states
    var showAddTruck by remember { mutableStateOf(false) }
    var editingTruck by remember { mutableStateOf<Truck?>(null) }
    var showEditCapitalDialog by remember { mutableStateOf(false) }
    var showAddExpenseName by remember { mutableStateOf(false) }
    var showExpenseHub by remember { mutableStateOf(false) }
    var expenseHubTruckId by remember { mutableStateOf<String?>(null) }
    var quickExpenseTrigger by remember { mutableStateOf<QuickExpenseLaunch?>(null) }
    var editingExpense by remember { mutableStateOf<TruckExpense?>(null) }
    var ledgerTypeFilter by rememberSaveable { mutableStateOf("ALL") }
    var showAiScanner by remember { mutableStateOf(false) }
    var bhadaTruckId by remember { mutableStateOf<String?>(null) }
    var showAddBhada by remember { mutableStateOf(false) }
    var editingBhadaTarget by remember { mutableStateOf<Pair<BhadaEntry, List<SupplierEntry>>?>(null) }
    var approvingExpense by remember { mutableStateOf<TruckExpense?>(null) }
    var rejectingExpense by remember { mutableStateOf<TruckExpense?>(null) }
    var rejectingHandover by remember { mutableStateOf<CashHandover?>(null) }
    var staffStatusRejectTarget by remember { mutableStateOf<Pair<StaffAccess, String>?>(null) }
    var supplierStatusRejectTarget by remember { mutableStateOf<Pair<SupplierAccess, String>?>(null) }
    var editingSupplierEntry by remember { mutableStateOf<SupplierEntry?>(null) }
    var rejectingSupplierEntry by remember { mutableStateOf<SupplierEntry?>(null) }
    var showAddStaff by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffAccess?>(null) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<SupplierAccess?>(null) }
    var showAddPartner by remember { mutableStateOf(false) }
    var showAddNikasi by remember { mutableStateOf(false) }
    var editingNikasi by remember { mutableStateOf<OwnerWithdrawal?>(null) }
    var showCustomDate by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val sharePartyLedgerPdf: (String, String, String) -> Unit = { partyName, supplierId, supplierEmail ->
        vm.exportPartyLedgerPdf(
            context = context,
            partyName = partyName,
            supplierId = supplierId,
            supplierEmail = supplierEmail
        ) { uri ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "खाता विवरण — $partyName")
                putExtra(Intent.EXTRA_TEXT, "खाता विवरण — $partyName (PDF)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "पार्टी को खाता विवरण PDF शेयर करें"))
        }
    }

    val shareAllPartiesBillPdf: (com.example.model.PartnerProfitBreakdown?) -> Unit = { partnerBreakdown ->
        vm.exportAllPartiesTotalBillPdf(
            context = context,
            partnerBreakdown = partnerBreakdown
        ) { uri ->
            val pLabel = partnerBreakdown?.partner?.partnerName?.takeIf { it.isNotBlank() }
            val subject = if (pLabel != null) {
                "सभी पार्टी का कुल बिल — पार्टनर: $pLabel"
            } else {
                "सभी पार्टी का कुल बिल व हिसाब विवरण (PDF)"
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "पार्टनर को सभी पार्टी कुल बिल PDF शेयर करें"))
        }
    }

    val activeTruckId = activeTruck?.id
    val monthlyTripCount = remember(allBhadaEntries, activeTruckId) {
        val (startIso, endIso) = com.example.util.DateUtils.resolveRange(DateFilterMode.CURRENT_MONTH, "", "")
        allBhadaEntries.count { b ->
            val truckMatches = activeTruckId == null || b.truckId == activeTruckId
            val afterStart = startIso.isNullOrBlank() || b.dateIso >= startIso
            val beforeEnd = endIso.isNullOrBlank() || b.dateIso <= endIso
            truckMatches && afterStart && beforeEnd
        }
    }

    val totalOutstanding = remember(allSupplierEntries, activeTruckId) {
        val scoped = allSupplierEntries.filter { se ->
            val okStatus = se.status == com.example.model.SupplierEntryStatus.APPROVED ||
                se.status == com.example.model.SupplierEntryStatus.EDITED
            val okTruck = activeTruckId == null || se.truckId == activeTruckId || se.truckId.isBlank()
            okStatus && okTruck
        }
        val billsByParty = mutableMapOf<String, Double>()
        val paysByParty = mutableMapOf<String, Double>()
        scoped.forEach { se ->
            val key = se.supplierName.trim().lowercase(java.util.Locale.US).replace(Regex("\\s+"), " ")
            if (key.isNotBlank()) {
                when (se.entryType) {
                    com.example.model.SupplierEntryTypes.BILL ->
                        billsByParty[key] = (billsByParty[key] ?: 0.0) + se.amount
                    com.example.model.SupplierEntryTypes.PAYMENT ->
                        paysByParty[key] = (paysByParty[key] ?: 0.0) + se.amount
                }
            }
        }
        billsByParty.entries.sumOf { (key, billSum) ->
            kotlin.math.max(0.0, billSum - (paysByParty[key] ?: 0.0))
        }
    }

    val navItems = listOf(
        Triple(OwnerTab.TRUCKS, strings.tabTrucks, Icons.Filled.Home),
        Triple(OwnerTab.APPROVALS, strings.tabApprovals, Icons.Filled.FactCheck),
        Triple(OwnerTab.LEDGER, strings.tabLedger, Icons.Filled.Assessment),
        Triple(OwnerTab.MANAGE, strings.tabManage, Icons.Filled.ManageAccounts)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        val activeGreen = com.example.ui.theme.LocalTruckSemanticColors.current.profit
                        val activeGreenBg = com.example.ui.theme.LocalTruckSemanticColors.current.profitContainer
                        navItems.forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    OwnerTabIcon(icon = icon, label = label, badgeCount = if (tab == OwnerTab.APPROVALS) pendingTotal else 0)
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = activeGreen,
                                    selectedTextColor = activeGreen,
                                    indicatorColor = activeGreenBg,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("owner_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        Spacer(Modifier.height(12.dp))
                        navItems.forEach { (tab, label, icon) ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    OwnerTabIcon(icon = icon, label = label, badgeCount = if (tab == OwnerTab.APPROVALS) pendingTotal else 0)
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("owner_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (currentTab != OwnerTab.TRUCKS) {
                        ActiveGaadiSwitcherBar(
                            trucks = trucks,
                            selectedTruckId = filters.selectedTruckId,
                            onSelectTruck = { vm.updateTruckFilter(it) },
                            onTapAddTruck = { showAddTruck = true }
                        )
                    }
                    com.example.ui.components.OfflineBackupStatusBar(
                        isDeviceOnline = isDeviceOnline,
                        hasPendingBackup = hasPendingBackup,
                        isAutoSyncing = isAutoSyncing
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        OwnerTab.TRUCKS -> OwnerTrucksScreen(
                            workspace = workspace,
                            summary = summary,
                            monthlySummary = monthlySummary,
                            lastMonthSummary = lastMonthSummary,
                            expenseItems = expenseItems,
                            filters = filters,
                            activeTruck = activeTruck,
                            trucks = trucks,
                            monthlyTripCount = monthlyTripCount,
                            totalOutstanding = totalOutstanding,
                            onSelectTruck = { vm.updateTruckFilter(it) },
                            onSelectDateMode = { vm.updateDateFilter(it) },
                            onOpenCustomDate = { showCustomDate = true },
                            onTapAddTruck = { showAddTruck = true },
                            onTapEditTruck = { editingTruck = it },
                            onTapEditCapital = { showEditCapitalDialog = true },
                            onOpenExpenseHub = { truckId ->
                                expenseHubTruckId = truckId ?: activeTruck?.id
                                showExpenseHub = true
                            },
                            onTapQuickDiesel = { truckId ->
                                quickExpenseTrigger = QuickExpenseLaunch(
                                    expenseName = "Diesel",
                                    truckId = truckId ?: activeTruck?.id
                                )
                            },
                            onTapQuickMaintenance = { truckId ->
                                quickExpenseTrigger = QuickExpenseLaunch(
                                    expenseName = "Repair",
                                    truckId = truckId ?: activeTruck?.id
                                )
                            },
                            onTapAddBhada = { truckId ->
                                bhadaTruckId = truckId ?: activeTruck?.id
                                showAddBhada = true
                            },
                            onOpenParties = {
                                activeManageSection = ManageSection.SUPPLIERS
                                currentTab = OwnerTab.MANAGE
                            },
                            onOpenReports = {
                                currentTab = OwnerTab.LEDGER
                            },
                            onTapAddStaffOwnerOnly = {
                                activeManageSection = ManageSection.STAFF
                                currentTab = OwnerTab.MANAGE
                            },
                            onOpenAiScanner = {
                                vm.resetAiScanState()
                                showAiScanner = true
                            },
                            onGoToApprovals = { currentTab = OwnerTab.APPROVALS },
                            onOpenLanguagePicker = onOpenLanguagePicker,
                            onSignOut = onSignOut
                        )

                        OwnerTab.APPROVALS -> OwnerApprovalsScreen(
                            expenses = expenses,
                            handovers = handovers,
                            supplierEntries = supplierEntries,
                            expenseItems = expenseItems,
                            staffSummaries = summary.staffCashSummaries,
                            onApproveExpenseClick = { approvingExpense = it },
                            onRejectExpenseClick = { rejectingExpense = it },
                            onApproveHandoverClick = { vm.approveCashHandover(it.id) },
                            onRejectHandoverClick = { rejectingHandover = it },
                            onApproveSupplierEntryClick = { vm.approveSupplierEntry(it.id) },
                            onEditSupplierEntryClick = { editingSupplierEntry = it },
                            onRejectSupplierEntryClick = { rejectingSupplierEntry = it },
                            onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 }
                        )

                        OwnerTab.LEDGER -> OwnerLedgerScreen(
                            entries = auditLedger,
                            trucks = trucks,
                            staffList = staffList,
                            partners = partners,
                            expenseItems = expenseItems,
                            filters = filters,
                            isBusy = isBusy,
                            onSelectDateMode = { vm.updateDateFilter(it) },
                            onOpenCustomDate = { showCustomDate = true },
                            onSelectTruck = { vm.updateTruckFilter(it) },
                            onSelectStaff = { vm.updateStaffFilter(it) },
                            onSelectPartner = { vm.updatePartnerFilter(it) },
                            onSelectExpenseItem = { vm.updateExpenseItemFilter(it) },
                            onSelectStatus = { vm.updateStatusFilter(it) },
                            onResetFilters = { vm.resetFilters() },
                            onExportPdf = {
                                vm.exportAuditPdf(context) { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Fleet Audit PDF"))
                                }
                            },
                            onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 },
                            selectedTypeFilter = ledgerTypeFilter,
                            onSelectTypeFilter = { ledgerTypeFilter = it },
                            onApproveExpense = { approvingExpense = it },
                            onEditExpense = { editingExpense = it },
                            onRejectExpense = { rejectingExpense = it },
                            onDeleteExpense = { vm.deleteExpense(it) },
                            onEditBhada = { b ->
                                val targetKey = b.partyName.ifBlank { b.supplierName }
                                    .trim()
                                    .lowercase(java.util.Locale.US)
                                    .replace(Regex("\\s+"), " ")
                                val matchedPays = allSupplierEntries.filter { se ->
                                    se.entryType == com.example.model.SupplierEntryTypes.PAYMENT &&
                                        (se.status == com.example.model.SupplierEntryStatus.APPROVED ||
                                            se.status == com.example.model.SupplierEntryStatus.EDITED) &&
                                        se.dateIso == b.dateIso &&
                                        se.supplierName.trim()
                                            .lowercase(java.util.Locale.US)
                                            .replace(Regex("\\s+"), " ") == targetKey
                                }
                                editingBhadaTarget = b to matchedPays
                            },
                            onDeleteBhada = { vm.deleteBhadaEntry(it) },
                            onApproveSupplierEntry = { vm.approveSupplierEntry(it.id) },
                            onEditSupplierEntry = { editingSupplierEntry = it },
                            onRejectSupplierEntry = { rejectingSupplierEntry = it },
                            onDeleteSupplierEntry = { vm.deleteSupplierEntry(it) }
                        )

                        OwnerTab.MANAGE -> OwnerManageScreen(
                            workspace = workspace,
                            summary = summary,
                            staffList = staffList,
                            supplierList = supplierList,
                            supplierEntries = allSupplierEntries,
                            bhadaEntries = allBhadaEntries,
                            trucks = trucks,
                            withdrawals = withdrawals,
                            activeSection = activeManageSection,
                            onSelectSection = { activeManageSection = it },
                            onTapAddStaff = { showAddStaff = true },
                            onEditStaffSalary = { editingStaff = it },
                            onPayStaffSalary = { staff, cash ->
                                val suggested = cash?.salaryRemainingDue?.takeIf { it > 0.0 }
                                    ?: cash?.estimatedSalaryEarned?.takeIf { it > 0.0 }
                                    ?: staff.baseSalaryAmount.takeIf { it > 0.0 }
                                val noteText = com.example.util.StaffSalaryTagHelper.buildSalaryNote(
                                    staffName = staff.staffName,
                                    staffId = staff.id,
                                    suffix = SalaryTypes.shortLabel(staff.salaryType)
                                )
                                quickExpenseTrigger = QuickExpenseLaunch(
                                    expenseName = "Driver Salary",
                                    truckId = activeTruck?.id,
                                    initialAmount = suggested,
                                    initialNote = noteText
                                )
                            },
                            onApproveStaff = { vm.updateStaffAccessStatus(it, AccessStatus.APPROVED, "") },
                            onRejectStaff = { staffStatusRejectTarget = it to AccessStatus.REJECTED },
                            onBlockStaff = { staffStatusRejectTarget = it to AccessStatus.BLOCKED },
                            onTapAddSupplier = { showAddSupplier = true },
                            onEditSupplier = { editingSupplier = it },
                            onApproveSupplier = { vm.updateSupplierAccessStatus(it, AccessStatus.APPROVED, "") },
                            onRejectSupplier = { supplierStatusRejectTarget = it to AccessStatus.REJECTED },
                            onBlockSupplier = { supplierStatusRejectTarget = it to AccessStatus.BLOCKED },
                            onSharePartyLedgerPdf = { sup ->
                                sharePartyLedgerPdf(sup.supplierName, sup.id, sup.email)
                            },
                            onSharePartyLedgerPdfByName = { pName, supId, supEmail ->
                                sharePartyLedgerPdf(pName, supId, supEmail)
                            },
                            onAddPartyOrder = { pName, supId, supEmail, truck, dateIso, loadLoc, unloadLoc, mat, qty, rate, gst, total, cash, phonePe, note ->
                                vm.addPartyOrderEntry(
                                    partyName = pName,
                                    supplierId = supId,
                                    supplierEmail = supEmail,
                                    truck = truck ?: activeTruck ?: trucks.firstOrNull(),
                                    dateIso = dateIso,
                                    loadingLocation = loadLoc,
                                    unloadingLocation = unloadLoc,
                                    materialType = mat,
                                    quantityTons = qty,
                                    ratePerTon = rate,
                                    gstPercent = gst,
                                    totalAmount = total,
                                    cashReceived = cash,
                                    phonePeReceived = phonePe,
                                    extraNote = note
                                )
                            },
                            onEditBhada = { editingBhadaTarget = it to emptyList() },
                            onEditBhadaWithPayments = { b, pays -> editingBhadaTarget = b to pays },
                            onAddPartyJama = { pName, supEmail, dateIso, cashAmt, phonePeAmt, bankAmt, note ->
                                vm.addPartyJamaPayments(
                                    partyName = pName,
                                    supplierEmail = supEmail,
                                    truck = activeTruck ?: trucks.firstOrNull(),
                                    dateIso = dateIso,
                                    cashAmount = cashAmt,
                                    phonePeAmount = phonePeAmt,
                                    bankAmount = bankAmt,
                                    note = note
                                )
                            },
                            onDeleteBhada = { vm.deleteBhadaEntry(it) },
                            onEditSupplierEntry = { editingSupplierEntry = it },
                            onDeleteSupplierEntry = { vm.deleteSupplierEntry(it) },
                            onDeletePartyAllRecords = { pName, bIds, sIds ->
                                vm.deletePartyAllRecords(pName, bIds, sIds)
                            },
                            onRenamePartyRecords = { oldName, newName, bIds, sIds, supId ->
                                vm.renamePartyRecords(oldName, newName, bIds, sIds, supId)
                            },
                            onTapAddPartner = { showAddPartner = true },
                            onDeletePartner = { vm.deletePartner(it) },
                            onShareAllPartiesBillPdf = { pb -> shareAllPartiesBillPdf(pb) },
                            onTapAddOwnerNikasi = { showAddNikasi = true },
                            onEditOwnerNikasi = { editingNikasi = it },
                            onDeleteOwnerNikasi = { vm.deleteOwnerWithdrawal(it) },
                            isDeviceOnline = isDeviceOnline,
                            hasPendingBackup = hasPendingBackup,
                            lastBackupMillis = lastBackupMillis,
                            isAutoSyncing = isAutoSyncing,
                            onOpenLanguagePicker = onOpenLanguagePicker,
                            onOpenTerms = onOpenTerms,
                            onOpenPrivacy = onOpenPrivacy,
                            onRequestDeleteAccount = onRequestDeleteAccount,
                            onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 },
                            onSignOut = onSignOut
                        )
                    }
                    }
                }
            }
        }
    }

    // --- OWNER MODALS ---
    if (showExpenseHub) {
        com.example.ui.components.OwnerExpenseHubDialog(
            expenseItems = expenseItems,
            expenses = allOwnerExpenses,
            trucks = trucks,
            emiPlans = emiPlans,
            preselectedTruckId = expenseHubTruckId,
            onTapAddExpenseName = { showAddExpenseName = true },
            onAddExpenseForCategory = { canonicalName, truckId ->
                quickExpenseTrigger = QuickExpenseLaunch(
                    expenseName = canonicalName,
                    truckId = truckId ?: activeTruck?.id
                )
            },
            onEditExpense = { editingExpense = it },
            onDeleteExpense = { vm.deleteExpense(it) },
            onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 },
            onSaveEmiPlan = { vm.saveEmiPlan(it) },
            onDeleteEmiPlan = { vm.deleteEmiPlan(it) },
            onShareMonthlyPdf = { periodLabel, truckLabel, filteredList ->
                vm.exportMonthlyExpensesPdf(
                    context = context,
                    periodLabel = periodLabel,
                    truckLabel = truckLabel,
                    expenses = filteredList,
                    language = appLanguage
                ) { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "मासिक खर्चा विवरण — $periodLabel")
                        putExtra(Intent.EXTRA_TEXT, "मासिक खर्चा विवरण ($periodLabel • $truckLabel) PDF")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "मासिक खर्चा PDF शेयर करें"))
                }
            },
            onDismiss = { showExpenseHub = false }
        )
    }
    if (showAddTruck) {
        AddOrEditTruckDialog(
            onDismiss = { showAddTruck = false },
            onSave = { num, model, driver, capital -> vm.addTruck(num, model, driver, capital) }
        )
    }
    editingTruck?.let { t ->
        AddOrEditTruckDialog(
            existingTruck = t,
            onDismiss = { editingTruck = null },
            onSave = { num, model, driver, capital -> vm.updateTruck(t.id, num, model, driver, capital) }
        )
    }
    if (showEditCapitalDialog) {
        com.example.ui.components.EditTruckCapitalDialog(
            trucks = trucks,
            preselectedTruckId = activeTruck?.id,
            onDismiss = { showEditCapitalDialog = false },
            onSaveCapital = { truck, capital -> vm.updateTruckCapital(truck, capital) }
        )
    }
    if (showAddExpenseName) {
        AddExpenseNameDialog(
            onDismiss = { showAddExpenseName = false },
            onAdd = { vm.addCustomExpenseItem(it) }
        )
    }
    quickExpenseTrigger?.let { launch ->
        QuickExpenseEntryDialog(
            initialExpenseName = launch.expenseName,
            expenseItems = expenseItems,
            trucks = trucks,
            preselectedTruckId = launch.truckId ?: activeTruck?.id,
            initialAmount = launch.initialAmount,
            initialNote = launch.initialNote,
            supplierRoutes = supplierRoutes,
            isOwner = true,
            onDismiss = { quickExpenseTrigger = null },
            onSubmit = { truck, name, amt, dateIso, note, photo, meterPhoto, odoKm, liters, liveCam, captureTime, captureLoc ->
                vm.submitExpense(
                    truck = truck,
                    expenseName = name,
                    amount = amt,
                    dateIso = dateIso,
                    note = note,
                    parchiPhotoBase64 = photo,
                    meterPhotoBase64 = meterPhoto,
                    odometerKm = odoKm,
                    dieselLiters = liters,
                    liveCameraCapture = liveCam,
                    captureTimeText = captureTime,
                    captureLocation = captureLoc
                )
            }
        )
    }
    editingExpense?.let { exp ->
        QuickExpenseEntryDialog(
            initialExpenseName = exp.expenseName,
            expenseItems = expenseItems,
            trucks = trucks,
            preselectedTruckId = exp.truckId,
            editingExpense = exp,
            supplierRoutes = supplierRoutes,
            isOwner = true,
            onDismiss = { editingExpense = null },
            onSubmit = { truck, name, amt, dateIso, note, photo, meterPhoto, odoKm, liters, liveCam, captureTime, captureLoc ->
                vm.updateExpense(
                    expenseId = exp.id,
                    truck = truck,
                    expenseName = name,
                    amount = amt,
                    dateIso = dateIso,
                    note = note,
                    parchiPhotoBase64 = photo,
                    meterPhotoBase64 = meterPhoto,
                    odometerKm = odoKm,
                    dieselLiters = liters,
                    liveCameraCapture = liveCam,
                    captureTimeText = captureTime,
                    captureLocation = captureLoc
                )
            }
        )
    }
    if (showAiScanner) {
        AiParchiScannerDialog(
            trucks = trucks,
            preselectedTruckId = activeTruck?.id,
            expenseItems = expenseItems,
            existingSuppliers = supplierList,
            allBhadaEntries = allBhadaEntries,
            allSupplierEntries = allSupplierEntries,
            isOwner = true,
            scanState = aiScanState,
            onStartScan = { uri, text -> vm.scanHandwrittenPage(context, uri, text) },
            onResetScan = { vm.resetAiScanState() },
            onDismiss = { showAiScanner = false },
            onConfirmAutoAdd = { truck, partyName, autoCreateParty, routeLocation, ratePerTon, expensesList, bhadaList, paymentsList, photo ->
                vm.submitScannedOldHisab(
                    truck = truck,
                    partyName = partyName,
                    autoCreateParty = autoCreateParty,
                    routeLocation = routeLocation,
                    ratePerTon = ratePerTon,
                    expenses = expensesList,
                    bhadaList = bhadaList,
                    paymentsList = paymentsList,
                    parchiPhotoBase64 = photo
                )
            },
            onSharePartyLedgerPdf = { partyName ->
                val matchedSup = supplierList.firstOrNull {
                    it.supplierName.trim().equals(partyName.trim(), ignoreCase = true)
                }
                sharePartyLedgerPdf(partyName, matchedSup?.id.orEmpty(), matchedSup?.email.orEmpty())
            }
        )
    }
    if (showAddBhada) {
        AddBhadaDialog(
            trucks = trucks,
            preselectedTruckId = bhadaTruckId ?: activeTruck?.id,
            supplierRoutes = supplierRoutes,
            savedParties = savedParties,
            staffList = staffList,
            allBhadaEntries = allBhadaEntries,
            allSupplierEntries = allSupplierEntries,
            isOwner = true,
            onDismiss = { showAddBhada = false },
            onSubmit = { truck, party, route, amt, type, dateIso, supId, supName, driverEmail, driverKharcha, driverSalType, autoAddExpense, billingMode, weightTons, ratePerTon, materialType ->
                vm.addBhadaEntry(
                    truck = truck,
                    partyName = party,
                    routeNote = route,
                    amount = amt,
                    collectionType = type,
                    dateIso = dateIso,
                    supplierId = supId,
                    supplierName = supName,
                    driverEmail = driverEmail,
                    driverKharchaAmount = driverKharcha,
                    driverSalaryType = driverSalType,
                    autoAddDriverKharchaExpense = autoAddExpense,
                    billingMode = billingMode,
                    weightTons = weightTons,
                    ratePerTon = ratePerTon,
                    materialType = materialType
                )
            },
            onSharePartyLedgerPdf = { partyName, supplierId ->
                val matchedSup = supplierList.firstOrNull {
                    (supplierId.isNotBlank() && it.id == supplierId) ||
                        it.supplierName.trim().equals(partyName.trim(), ignoreCase = true)
                }
                sharePartyLedgerPdf(partyName, matchedSup?.id ?: supplierId, matchedSup?.email.orEmpty())
            }
        )
    }
    editingBhadaTarget?.let { (b, rowPays) ->
        EditBhadaEntryDialog(
            entry = b,
            trucks = trucks,
            existingRowPayments = rowPays,
            onDismiss = { editingBhadaTarget = null },
            onSave = { entryId, truck, party, mat, loadLoc, unloadLoc, extraNote, mode, wt, rt, amt, colType, dateIso ->
                vm.updateBhadaEntry(
                    entryId = entryId,
                    truck = truck,
                    partyName = party,
                    materialType = mat,
                    loadingLocation = loadLoc,
                    unloadingLocation = unloadLoc,
                    extraNote = extraNote,
                    billingMode = mode,
                    weightTons = wt,
                    ratePerTon = rt,
                    amount = amt,
                    collectionType = colType,
                    dateIso = dateIso
                )
            },
            onSaveWithPayments = { entryId, truck, party, mat, loadLoc, unloadLoc, extraNote, mode, wt, rt, amt, colType, dateIso, existingCash, newCash, existingPhonePe, newPhonePe ->
                vm.updateBhadaWithRowPayments(
                    entryId = entryId,
                    truck = truck,
                    partyName = party,
                    materialType = mat,
                    loadingLocation = loadLoc,
                    unloadingLocation = unloadLoc,
                    extraNote = extraNote,
                    billingMode = mode,
                    weightTons = wt,
                    ratePerTon = rt,
                    amount = amt,
                    collectionType = colType,
                    dateIso = dateIso,
                    existingCashEntry = existingCash,
                    newCashAmount = newCash,
                    existingPhonePeEntry = existingPhonePe,
                    newPhonePeAmount = newPhonePe
                )
            }
        )
    }
    approvingExpense?.let { exp ->
        ApproveExpenseDialog(
            expense = exp,
            onDismiss = { approvingExpense = null },
            onConfirmApprove = { approvedAmt -> vm.approveExpense(exp.id, approvedAmt) }
        )
    }
    rejectingExpense?.let { exp ->
        RejectReasonDialog(
            title = "Reject Kharcha",
            subtitle = "${exp.truckNumber} • ${exp.expenseName} (${exp.submittedByName})",
            onDismiss = { rejectingExpense = null },
            onConfirm = { reason -> vm.rejectExpense(exp.id, reason) }
        )
    }
    rejectingHandover?.let { h ->
        RejectReasonDialog(
            title = "Reject Cash Handover",
            subtitle = "${h.staffName} • ${h.mode} Handover",
            placeholder = "e.g. Paisa nahi mila / galat amount",
            onDismiss = { rejectingHandover = null },
            onConfirm = { reason -> vm.rejectCashHandover(h.id, reason) }
        )
    }
    staffStatusRejectTarget?.let { (st, targetStatus) ->
        val isBlock = targetStatus == AccessStatus.BLOCKED
        RejectReasonDialog(
            title = if (isBlock) "Block Staff Access" else "Reject Staff Access",
            subtitle = "${st.staffName} (${st.email})",
            confirmLabel = if (isBlock) "Block Karein" else "Reject Karein",
            placeholder = "Reason (Optional)",
            onDismiss = { staffStatusRejectTarget = null },
            onConfirm = { note -> vm.updateStaffAccessStatus(st, targetStatus, note) }
        )
    }
    if (showAddStaff) {
        AddOrEditStaffDialog(
            trucks = trucks,
            onDismiss = { showAddStaff = false },
            onSave = { email, name, role, auto, salaryType, baseSalary, commPct, fixedTripComm, dailyFood, defaultRouteKharcha, salaryNote ->
                vm.addStaffMember(
                    email = email,
                    name = name,
                    designation = role,
                    autoApprove = auto,
                    salaryType = salaryType,
                    baseSalaryAmount = baseSalary,
                    commissionPercent = commPct,
                    fixedTripCommission = fixedTripComm,
                    dailyFoodAllowance = dailyFood,
                    defaultRouteKharcha = defaultRouteKharcha,
                    salaryNote = salaryNote
                )
            }
        )
    }
    editingStaff?.let { st ->
        AddOrEditStaffDialog(
            existingStaff = st,
            trucks = trucks,
            onDismiss = { editingStaff = null },
            onSave = { _, name, role, _, salaryType, baseSalary, commPct, fixedTripComm, dailyFood, defaultRouteKharcha, salaryNote ->
                vm.updateStaffSalaryAndProfile(
                    staff = st,
                    name = name,
                    designation = role,
                    salaryType = salaryType,
                    baseSalaryAmount = baseSalary,
                    commissionPercent = commPct,
                    fixedTripCommission = fixedTripComm,
                    dailyFoodAllowance = dailyFood,
                    defaultRouteKharcha = defaultRouteKharcha,
                    salaryNote = salaryNote
                )
            }
        )
    }
    if (showAddSupplier) {
        AddOrEditSupplierDialog(
            onDismiss = { showAddSupplier = false },
            onSave = { email, name, cat, routeLoc, distKm, tripKharcha, salKharcha, ratePerTon, auto ->
                vm.addSupplierMember(
                    email = email,
                    name = name,
                    category = cat,
                    routeLocation = routeLoc,
                    distanceKm = distKm,
                    tripDriverKharcha = tripKharcha,
                    salaryDriverKharcha = salKharcha,
                    ratePerTon = ratePerTon,
                    autoApprove = auto
                )
            }
        )
    }
    editingSupplier?.let { sup ->
        AddOrEditSupplierDialog(
            existingSupplier = sup,
            onDismiss = { editingSupplier = null },
            onSave = { _, name, cat, routeLoc, distKm, tripKharcha, salKharcha, ratePerTon, _ ->
                vm.updateSupplierDetails(
                    supplier = sup,
                    name = name,
                    category = cat,
                    routeLocation = routeLoc,
                    distanceKm = distKm,
                    tripDriverKharcha = tripKharcha,
                    salaryDriverKharcha = salKharcha,
                    ratePerTon = ratePerTon
                )
            }
        )
    }
    supplierStatusRejectTarget?.let { (sup, targetStatus) ->
        val isBlock = targetStatus == AccessStatus.BLOCKED
        RejectReasonDialog(
            title = if (isBlock) "Block Supplier Access" else "Reject Supplier Access",
            subtitle = "${sup.supplierName} (${sup.email})",
            confirmLabel = if (isBlock) "Block Karein" else "Reject Karein",
            placeholder = "Reason (Optional)",
            onDismiss = { supplierStatusRejectTarget = null },
            onConfirm = { note -> vm.updateSupplierAccessStatus(sup, targetStatus, note) }
        )
    }
    editingSupplierEntry?.let { entry ->
        OwnerEditSupplierEntryDialog(
            entry = entry,
            trucks = trucks,
            onDismiss = { editingSupplierEntry = null },
            onSave = { truck, title, type, amt, dateIso, billNo, note, editNote, markApproved ->
                vm.editSupplierEntryByOwner(
                    entryId = entry.id,
                    truck = truck,
                    itemTitle = title,
                    entryType = type,
                    newAmount = amt,
                    dateIso = dateIso,
                    billNumber = billNo,
                    note = note,
                    editNote = editNote,
                    markApproved = markApproved
                )
            }
        )
    }
    rejectingSupplierEntry?.let { entry ->
        RejectReasonDialog(
            title = "Reject Supplier Hisab",
            subtitle = "${entry.supplierName} • ${entry.itemTitle} (${entry.truckNumber})",
            placeholder = "e.g. Bill amount galat hai / Parchi clear nahi hai",
            onDismiss = { rejectingSupplierEntry = null },
            onConfirm = { reason -> vm.rejectSupplierEntry(entry.id, reason) }
        )
    }
    if (showAddPartner) {
        AddPartnerDialog(
            trucks = trucks,
            onDismiss = { showAddPartner = false },
            onAdd = { name, contact, truck, share, invest, notes ->
                vm.addPartner(name, contact, truck, share, invest, notes)
            }
        )
    }
    if (showAddNikasi) {
        AddOrEditOwnerNikasiDialog(
            onDismiss = { showAddNikasi = false },
            onSave = { amt, dateIso, mode, cat, note ->
                vm.addOwnerWithdrawal(amt, dateIso, mode, cat, note)
            }
        )
    }
    editingNikasi?.let { w ->
        AddOrEditOwnerNikasiDialog(
            existingWithdrawal = w,
            onDismiss = { editingNikasi = null },
            onSave = { amt, dateIso, mode, cat, note ->
                vm.updateOwnerWithdrawal(w.id, amt, dateIso, mode, cat, note)
            }
        )
    }
    if (showCustomDate) {
        CustomDateRangeDialog(
            initialStartIso = filters.customStartIso,
            initialEndIso = filters.customEndIso,
            onDismiss = { showCustomDate = false },
            onApply = { s, e -> vm.updateDateFilter(DateFilterMode.CUSTOM_RANGE, s, e) }
        )
    }
    viewingPhoto?.let { (title, b64) ->
        ParchiPhotoViewerDialog(title = title, base64Photo = b64, onDismiss = { viewingPhoto = null })
    }
}

@Composable
private fun OwnerTabIcon(icon: ImageVector, label: String, badgeCount: Int) {
    if (badgeCount > 0) {
        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
            Icon(icon, contentDescription = label)
        }
    } else {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun StaffAppShell(
    vm: TruckHisabViewModel,
    workspace: FleetWorkspace?,
    staffAccess: StaffAccess,
    snackbarHostState: SnackbarHostState,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var currentTab by rememberSaveable { mutableStateOf(StaffTab.HOME) }
    BackHandler(enabled = currentTab != StaffTab.HOME) {
        currentTab = StaffTab.HOME
    }

    val trucks by vm.trucks.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val activeTruck by vm.activeTruck.collectAsStateWithLifecycle()
    val expenses by vm.scopedExpenses.collectAsStateWithLifecycle()
    val bhadaEntries by vm.scopedBhadaEntries.collectAsStateWithLifecycle()
    val handovers by vm.scopedCashHandovers.collectAsStateWithLifecycle()
    val expenseItems by vm.quickExpenseItems.collectAsStateWithLifecycle()
    val supplierRoutes by vm.activeSupplierRoutes.collectAsStateWithLifecycle()
    val savedParties by vm.savedPartyNames.collectAsStateWithLifecycle()
    val cashSummary by vm.currentStaffCashSummary.collectAsStateWithLifecycle()
    val liveStaffAccess by vm.currentStaffAccess.collectAsStateWithLifecycle()
    val effectiveStaffAccess = liveStaffAccess ?: staffAccess
    val aiScanState by vm.aiScanState.collectAsStateWithLifecycle()
    val isDeviceOnline by vm.isDeviceOnline.collectAsStateWithLifecycle()
    val hasPendingBackup by vm.hasPendingBackup.collectAsStateWithLifecycle()
    val isAutoSyncing by vm.isAutoSyncing.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val staffEmail = effectiveStaffAccess.email.ifBlank { vm.currentEmail }
    val isDriver = effectiveStaffAccess.designation.equals(com.example.model.StaffDesignations.DRIVER, ignoreCase = true)
    val assignedDriverTruck = remember(isDriver, effectiveStaffAccess, trucks) {
        if (isDriver) {
            com.example.util.DriverTruckCodec.resolveAssignedTruck(effectiveStaffAccess, trucks)
                ?: trucks.firstOrNull()
        } else null
    }
    val scopedDialogTrucks = remember(isDriver, assignedDriverTruck, trucks) {
        if (isDriver && assignedDriverTruck != null) listOf(assignedDriverTruck) else trucks
    }
    val scopedPreselectedTruckId = if (isDriver) assignedDriverTruck?.id else activeTruck?.id

    LaunchedEffect(isDriver, assignedDriverTruck?.id) {
        if (isDriver && assignedDriverTruck != null) {
            vm.updateTruckFilter(assignedDriverTruck.id)
        }
    }

    // Dialog states
    var quickExpenseName by remember { mutableStateOf<String?>(null) }
    var showAiScanner by remember { mutableStateOf(false) }
    var resubmitExpense by remember { mutableStateOf<TruckExpense?>(null) }
    var showAddBhada by remember { mutableStateOf(false) }
    var showHandoverDialog by remember { mutableStateOf(false) }
    var resubmitHandover by remember { mutableStateOf<CashHandover?>(null) }
    var viewingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (isDriver) {
        // Ultra-clean Driver Shell: NO bottom navigation bar, NO fleet switcher, strictly locked to Driver's truck
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                com.example.ui.components.OfflineBackupStatusBar(
                    isDeviceOnline = isDeviceOnline,
                    hasPendingBackup = hasPendingBackup,
                    isAutoSyncing = isAutoSyncing
                )
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    com.example.ui.screens.DriverSimpleScreen(
                        workspace = workspace,
                        staffAccess = effectiveStaffAccess,
                        assignedTruck = assignedDriverTruck,
                        cashSummary = cashSummary,
                        expenses = expenses,
                        bhadaEntries = bhadaEntries,
                        handovers = handovers,
                        expenseItems = expenseItems,
                        onTapQuickExpense = { quickExpenseName = it },
                        onTapUnloadBhada = { showAddBhada = true },
                        onTapCashHandover = { showHandoverDialog = true },
                        onResubmitExpense = { resubmitExpense = it },
                        onResubmitHandover = { resubmitHandover = it },
                        onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 },
                        onOpenLanguagePicker = onOpenLanguagePicker,
                        onOpenTerms = onOpenTerms,
                        onOpenPrivacy = onOpenPrivacy,
                        onRequestDeleteAccount = onRequestDeleteAccount,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    } else {
        val navItems = listOf(
            Triple(StaffTab.HOME, strings.tabHome, Icons.Filled.Home),
            Triple(StaffTab.HANDOVER, strings.tabBhadaCash, Icons.Filled.AccountBalanceWallet),
            Triple(StaffTab.MY_ENTRIES, strings.tabMyExpenses, Icons.Filled.ReceiptLong)
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            navItems.forEach { (tab, label, icon) ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("staff_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail) {
                        NavigationRail {
                            Spacer(Modifier.height(12.dp))
                            navItems.forEach { (tab, label, icon) ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (trucks.isNotEmpty()) {
                            ActiveGaadiSwitcherBar(
                                trucks = trucks,
                                selectedTruckId = filters.selectedTruckId,
                                onSelectTruck = { vm.updateTruckFilter(it) }
                            )
                        }
                        com.example.ui.components.OfflineBackupStatusBar(
                            isDeviceOnline = isDeviceOnline,
                            hasPendingBackup = hasPendingBackup,
                            isAutoSyncing = isAutoSyncing
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (currentTab) {
                                StaffTab.HOME -> StaffHomeScreen(
                                    workspace = workspace,
                                    staffAccess = effectiveStaffAccess,
                                    cashSummary = cashSummary,
                                    expenseItems = expenseItems,
                                    onTapQuickExpense = { quickExpenseName = it },
                                    onTapNagadBhada = { showAddBhada = true },
                                    onTapCashHandover = { showHandoverDialog = true },
                                    onOpenAiScanner = {
                                        vm.resetAiScanState()
                                        showAiScanner = true
                                    },
                                    onOpenLanguagePicker = onOpenLanguagePicker,
                                    onOpenTerms = onOpenTerms,
                                    onOpenPrivacy = onOpenPrivacy,
                                    onRequestDeleteAccount = onRequestDeleteAccount,
                                    onSignOut = onSignOut
                                )

                                StaffTab.HANDOVER -> StaffBhadaHandoverScreen(
                                    staffEmail = staffEmail,
                                    bhadaEntries = bhadaEntries,
                                    handovers = handovers,
                                    onTapNagadBhada = { showAddBhada = true },
                                    onTapCashHandover = { showHandoverDialog = true },
                                    onResubmitHandover = { resubmitHandover = it }
                                )

                                StaffTab.MY_ENTRIES -> StaffMyExpensesScreen(
                                    staffEmail = staffEmail,
                                    expenses = expenses,
                                    expenseItems = expenseItems,
                                    onResubmitExpense = { resubmitExpense = it },
                                    onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- STAFF / DRIVER MODALS ---
    quickExpenseName?.let { name ->
        QuickExpenseEntryDialog(
            initialExpenseName = name,
            expenseItems = expenseItems,
            trucks = scopedDialogTrucks,
            preselectedTruckId = scopedPreselectedTruckId,
            supplierRoutes = supplierRoutes,
            isOwner = false,
            onDismiss = { quickExpenseName = null },
            onSubmit = { truck, expName, amt, dateIso, note, photo, meterPhoto, odoKm, liters, liveCam, captureTime, captureLoc ->
                vm.submitExpense(
                    truck = truck,
                    expenseName = expName,
                    amount = amt,
                    dateIso = dateIso,
                    note = note,
                    parchiPhotoBase64 = photo,
                    meterPhotoBase64 = meterPhoto,
                    odometerKm = odoKm,
                    dieselLiters = liters,
                    liveCameraCapture = liveCam,
                    captureTimeText = captureTime,
                    captureLocation = captureLoc
                )
            }
        )
    }
    if (showAiScanner && !isDriver) {
        AiParchiScannerDialog(
            trucks = scopedDialogTrucks,
            preselectedTruckId = scopedPreselectedTruckId,
            expenseItems = expenseItems,
            existingSuppliers = emptyList(),
            allBhadaEntries = bhadaEntries,
            isOwner = false,
            scanState = aiScanState,
            onStartScan = { uri, text -> vm.scanHandwrittenPage(context, uri, text) },
            onResetScan = { vm.resetAiScanState() },
            onDismiss = { showAiScanner = false },
            onConfirmAutoAdd = { truck, partyName, autoCreateParty, routeLocation, ratePerTon, expensesList, bhadaList, paymentsList, photo ->
                vm.submitScannedOldHisab(
                    truck = truck,
                    partyName = partyName,
                    autoCreateParty = autoCreateParty,
                    routeLocation = routeLocation,
                    ratePerTon = ratePerTon,
                    expenses = expensesList,
                    bhadaList = bhadaList,
                    paymentsList = paymentsList,
                    parchiPhotoBase64 = photo
                )
            }
        )
    }
    resubmitExpense?.let { exp ->
        QuickExpenseEntryDialog(
            initialExpenseName = exp.expenseName,
            expenseItems = expenseItems,
            trucks = scopedDialogTrucks,
            resubmitExpense = exp,
            supplierRoutes = supplierRoutes,
            isOwner = false,
            onDismiss = { resubmitExpense = null },
            onSubmit = { truck, expName, amt, dateIso, note, photo, meterPhoto, odoKm, liters, liveCam, captureTime, captureLoc ->
                vm.resubmitRejectedExpense(
                    expenseId = exp.id,
                    truck = truck,
                    expenseName = expName,
                    amount = amt,
                    dateIso = dateIso,
                    note = note,
                    parchiPhotoBase64 = photo,
                    meterPhotoBase64 = meterPhoto,
                    odometerKm = odoKm,
                    dieselLiters = liters,
                    liveCameraCapture = liveCam,
                    captureTimeText = captureTime,
                    captureLocation = captureLoc
                )
            }
        )
    }
    if (showAddBhada) {
        AddBhadaDialog(
            trucks = scopedDialogTrucks,
            preselectedTruckId = scopedPreselectedTruckId,
            supplierRoutes = supplierRoutes,
            savedParties = savedParties,
            allBhadaEntries = bhadaEntries,
            currentStaffAccess = effectiveStaffAccess,
            isOwner = false,
            onDismiss = { showAddBhada = false },
            onSubmit = { truck, party, route, amt, type, dateIso, supId, supName, driverEmail, driverKharcha, driverSalType, autoAddExpense, billingMode, weightTons, ratePerTon, materialType ->
                vm.addBhadaEntry(
                    truck = truck,
                    partyName = party,
                    routeNote = route,
                    amount = amt,
                    collectionType = type,
                    dateIso = dateIso,
                    supplierId = supId,
                    supplierName = supName,
                    driverEmail = driverEmail,
                    driverKharchaAmount = driverKharcha,
                    driverSalaryType = driverSalType,
                    autoAddDriverKharchaExpense = autoAddExpense,
                    billingMode = billingMode,
                    weightTons = weightTons,
                    ratePerTon = ratePerTon,
                    materialType = materialType
                )
            }
        )
    }
    if (showHandoverDialog) {
        CashHandoverDialog(
            trucks = scopedDialogTrucks,
            preselectedTruckId = scopedPreselectedTruckId,
            suggestedCashInHand = cashSummary?.cashInHand ?: 0.0,
            onDismiss = { showHandoverDialog = false },
            onSubmit = { truck, amt, mode, dateIso, note ->
                vm.submitCashHandover(truck, amt, mode, dateIso, note)
            }
        )
    }
    resubmitHandover?.let { h ->
        CashHandoverDialog(
            trucks = scopedDialogTrucks,
            resubmitHandover = h,
            onDismiss = { resubmitHandover = null },
            onSubmit = { truck, amt, mode, dateIso, note ->
                vm.resubmitRejectedHandover(h.id, truck, amt, mode, dateIso, note)
            }
        )
    }
    viewingPhoto?.let { (title, b64) ->
        ParchiPhotoViewerDialog(title = title, base64Photo = b64, onDismiss = { viewingPhoto = null })
    }
}

@Composable
private fun SupplierAppShell(
    vm: TruckHisabViewModel,
    workspace: FleetWorkspace?,
    supplierAccess: SupplierAccess,
    snackbarHostState: SnackbarHostState,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val trucks by vm.trucks.collectAsStateWithLifecycle()
    val supplierBhadaEntries by vm.bhadaEntries.collectAsStateWithLifecycle()
    val supplierEntries by vm.supplierEntries.collectAsStateWithLifecycle()
    val isDeviceOnline by vm.isDeviceOnline.collectAsStateWithLifecycle()
    val hasPendingBackup by vm.hasPendingBackup.collectAsStateWithLifecycle()
    val isAutoSyncing by vm.isAutoSyncing.collectAsStateWithLifecycle()

    var showAddUnloadEntry by remember { mutableStateOf(false) }
    var resubmitEntry by remember { mutableStateOf<SupplierEntry?>(null) }
    var viewingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Ultra-clean Supplier Portal: NO bottom navigation bar, NO fleet switcher, strictly focused on Supplier's own trips & Cash/PhonePe match
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            com.example.ui.components.OfflineBackupStatusBar(
                isDeviceOnline = isDeviceOnline,
                hasPendingBackup = hasPendingBackup,
                isAutoSyncing = isAutoSyncing
            )
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                com.example.ui.screens.SupplierSimpleScreen(
                    workspace = workspace,
                    supplierAccess = supplierAccess,
                    bhadaEntries = supplierBhadaEntries,
                    supplierEntries = supplierEntries,
                    onTapAddUnloadEntry = { showAddUnloadEntry = true },
                    onSharePdf = {
                        val cleanName = supplierAccess.supplierName.ifBlank { "पार्टी" }
                        vm.exportPartyLedgerPdf(
                            context = context,
                            partyName = cleanName,
                            supplierId = supplierAccess.id,
                            supplierEmail = supplierAccess.email
                        ) { uri ->
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "खाता विवरण — $cleanName")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "खाता विवरण — $cleanName (माल ट्रिप, Cash व PhonePe मिलान PDF)"
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(intent, "खाता विवरण (PDF) शेयर करें")
                            )
                        }
                    },
                    onResubmitEntry = { resubmitEntry = it },
                    onViewParchiPhoto = { title, b64 -> viewingPhoto = title to b64 },
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    onOpenTerms = onOpenTerms,
                    onOpenPrivacy = onOpenPrivacy,
                    onRequestDeleteAccount = onRequestDeleteAccount,
                    onSignOut = onSignOut
                )
            }
        }
    }

    if (showAddUnloadEntry) {
        com.example.ui.components.SupplierUnloadPaymentDialog(
            trucks = trucks,
            defaultRouteLocation = supplierAccess.routeLocation,
            defaultRatePerTon = supplierAccess.ratePerTon,
            onDismiss = { showAddUnloadEntry = false },
            onSubmit = { truck, matTitle, loadLoc, unloadLoc, billAmt, cashAmt, phonePeAmt, dateIso, billNo, note, photo ->
                vm.submitSupplierUnloadAndPayment(
                    truck = truck,
                    materialTitle = matTitle,
                    loadingLocation = loadLoc,
                    unloadingLocation = unloadLoc,
                    billAmount = billAmt,
                    cashToDriverAmount = cashAmt,
                    phonePeAmount = phonePeAmt,
                    dateIso = dateIso,
                    billNumber = billNo,
                    note = note,
                    parchiBase64 = photo
                )
            }
        )
    }

    resubmitEntry?.let { entry ->
        SupplierHisabEntryDialog(
            trucks = trucks,
            resubmitEntry = entry,
            onDismiss = { resubmitEntry = null },
            onSubmit = { truck, title, type, amt, dateIso, billNo, note, photo ->
                vm.resubmitRejectedSupplierEntry(
                    entryId = entry.id,
                    truck = truck,
                    itemTitle = title,
                    entryType = type,
                    amount = amt,
                    dateIso = dateIso,
                    billNumber = billNo,
                    note = note,
                    parchiBase64 = photo
                )
            }
        )
    }

    viewingPhoto?.let { (title, b64) ->
        ParchiPhotoViewerDialog(title = title, base64Photo = b64, onDismiss = { viewingPhoto = null })
    }
}

