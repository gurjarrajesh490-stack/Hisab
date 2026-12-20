package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ApprovalStatus
import com.example.model.DateFilterMode
import com.example.model.FleetSummary
import com.example.model.FleetWorkspace
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.TruckStats
import com.example.ui.components.ActiveGaadiSwitcherBar
import com.example.ui.components.DashboardFeatureServiceGrid
import com.example.ui.components.DashboardQuickActionsRow
import com.example.ui.components.DashboardSummaryKpiGrid
import com.example.ui.components.ExpenseCategoryPickerDialog
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.OwnerNavyDashboardHeader
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.viewmodel.AuditFilterState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerTrucksScreen(
    workspace: FleetWorkspace,
    summary: FleetSummary,
    monthlySummary: FleetSummary,
    lastMonthSummary: FleetSummary,
    expenseItems: List<String>,
    filters: AuditFilterState,
    activeTruck: Truck?,
    trucks: List<Truck> = emptyList(),
    monthlyTripCount: Int = 0,
    totalOutstanding: Double = 0.0,
    onSelectTruck: (String?) -> Unit,
    onSelectDateMode: (DateFilterMode) -> Unit,
    onOpenCustomDate: () -> Unit,
    onTapAddTruck: () -> Unit,
    onTapEditTruck: (Truck) -> Unit,
    onTapEditCapital: () -> Unit = {},
    onOpenExpenseHub: (preselectedTruckId: String?) -> Unit,
    onTapQuickDiesel: (preselectedTruckId: String?) -> Unit = { onOpenExpenseHub(it) },
    onTapQuickMaintenance: (preselectedTruckId: String?) -> Unit = { onOpenExpenseHub(it) },
    onTapAddBhada: (preselectedTruckId: String?) -> Unit,
    onOpenParties: () -> Unit,
    onOpenReports: () -> Unit = {},
    onTapAddStaffOwnerOnly: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onGoToApprovals: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    val totalPendingCount = summary.pendingExpenseCount + summary.pendingHandoverCount + summary.pendingSupplierCount
    var showMonthlyPnLDialog by remember { mutableStateOf(false) }

    val currentMonthName = remember {
        DateUtils.periodLabel(DateFilterMode.CURRENT_MONTH, "", "")
    }
    val lastMonthName = remember {
        DateUtils.periodLabel(DateFilterMode.LAST_MONTH, "", "")
    }
    val isMonthlyProfit = monthlySummary.netOperatingProfit >= 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Full-width Curved Deep Navy Header (Welcome Back + Monthly Summary 2x2)
        item {
            OwnerNavyDashboardHeader(
                firmOrTruckName = activeTruck?.truckNumber ?: workspace.firmName.ifBlank { "My Transport Fleet" },
                ownerName = workspace.ownerName,
                monthLabel = currentMonthName,
                monthlySummary = monthlySummary,
                monthlyTripCount = monthlyTripCount,
                pendingApprovalsCount = totalPendingCount,
                onOpenApprovals = onGoToApprovals,
                onOpenExpenses = { onOpenExpenseHub(activeTruck?.id) },
                onOpenMonthlyPnL = { showMonthlyPnLDialog = true },
                onOpenLanguagePicker = onOpenLanguagePicker,
                onSignOut = onSignOut
            )
        }

        // 1B. Compact Gaadi Switcher Pills (all trucks + single truck scoping + add truck)
        if (trucks.isNotEmpty()) {
            item {
                ActiveGaadiSwitcherBar(
                    trucks = trucks,
                    selectedTruckId = filters.selectedTruckId,
                    onSelectTruck = onSelectTruck,
                    onTapAddTruck = onTapAddTruck
                )
            }
        }

        // 2. 2x2 White Elevated Overall KPI Summary Grid (Revenue | Expenses | Outstanding | Net Profit)
        item {
            DashboardSummaryKpiGrid(
                totalRevenue = summary.totalBhada,
                totalExpenses = summary.totalApprovedExpenses,
                totalOutstanding = totalOutstanding,
                netProfit = summary.netOperatingProfit,
                onOpenExpenses = { onOpenExpenseHub(activeTruck?.id) },
                onOpenParties = onOpenParties,
                onOpenMonthlyPnL = { showMonthlyPnLDialog = true },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 3. 4-Column Quick Actions (Add Trip | Add Fuel | Add Expense | Maintenance)
        item {
            DashboardQuickActionsRow(
                onAddTrip = { onTapAddBhada(activeTruck?.id) },
                onAddFuel = { onTapQuickDiesel(activeTruck?.id) },
                onAddExpense = { onOpenExpenseHub(activeTruck?.id) },
                onMaintenance = { onTapQuickMaintenance(activeTruck?.id) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 4. 2x4 Feature Service Cards Grid + AI Parchi Scanner
        item {
            val totalStaffSalaryPaid = summary.staffCashSummaries.sumOf { it.salaryPaidAmount }
            val staffHubSubtitle = if (summary.staffCashSummaries.isNotEmpty()) {
                "${summary.staffCashSummaries.size} स्टाफ • ${InrFormatter.formatShort(totalStaffSalaryPaid)}"
            } else {
                "(स्टाफ व सैलरी)"
            }
            val monthlyProfitSub = if (isMonthlyProfit) {
                "फायदा: ${InrFormatter.formatShort(monthlySummary.netOperatingProfit)}"
            } else {
                "नुकसान: ${InrFormatter.formatShort(monthlySummary.netOperatingProfit)}"
            }
            DashboardFeatureServiceGrid(
                monthlyProfitLabel = monthlyProfitSub,
                staffSubtitle = staffHubSubtitle,
                onTripEntry = { onTapAddBhada(activeTruck?.id) },
                onDieselEntry = { onTapQuickDiesel(activeTruck?.id) },
                onExpenses = { onOpenExpenseHub(activeTruck?.id) },
                onPartyLedger = onOpenParties,
                onVehicleProfit = { showMonthlyPnLDialog = true },
                onReports = onOpenReports,
                onMaintenance = { onTapQuickMaintenance(activeTruck?.id) },
                onStaffSalary = onTapAddStaffOwnerOnly,
                onOpenAiScanner = onOpenAiScanner,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 5. Starting Capital -> +Income -> -Expense -> Remaining -> Profit/Loss Waterfall Card
        item {
            CapitalCashFlowProfitCard(
                scopeLabel = activeTruck?.truckNumber ?: "सभी गाड़ियाँ",
                periodLabel = DateUtils.periodLabel(filters.dateFilterMode, filters.customStartIso, filters.customEndIso),
                openingCapital = summary.totalOpeningCapital,
                totalIncome = summary.totalBhada,
                totalPool = summary.totalAvailablePool,
                totalExpense = summary.totalApprovedExpenses,
                remainingBalance = summary.remainingBalance,
                netProfit = summary.netOperatingProfit,
                hasTrucks = summary.truckStats.isNotEmpty(),
                onEditCapital = onTapEditCapital,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 6. Period Filter Chips + Add Truck Button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DateFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filters.dateFilterMode == mode,
                            onClick = {
                                if (mode == DateFilterMode.CUSTOM_RANGE) onOpenCustomDate()
                                else onSelectDateMode(mode)
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onTapAddTruck,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("owner_add_truck_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("गाड़ी", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 7. My Trucks (Gaadi) Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.myTrucksHeading} — ${summary.truckStats.size}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = DateUtils.periodLabel(filters.dateFilterMode, filters.customStartIso, filters.customEndIso),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (summary.truckStats.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("Abhi koi Gaadi add nahi hai", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onTapAddTruck) {
                            Text("+ Pehli Gaadi Add Karein")
                        }
                    }
                }
            }
        } else {
            items(summary.truckStats, key = { it.truck.id }) { stats ->
                val isSelected = activeTruck?.id == stats.truck.id
                TruckStatsCard(
                    stats = stats,
                    isSelected = isSelected,
                    onSelect = {
                        onSelectTruck(if (isSelected) null else stats.truck.id)
                    },
                    onEdit = { onTapEditTruck(stats.truck) },
                    onAddExpense = {
                        onOpenExpenseHub(stats.truck.id)
                    },
                    onAddBhada = { onTapAddBhada(stats.truck.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showMonthlyPnLDialog) {
        MonthlyProfitLossDialog(
            currentMonthLabel = currentMonthName,
            lastMonthLabel = lastMonthName,
            monthlySummary = monthlySummary,
            lastMonthSummary = lastMonthSummary,
            onSwitchToCurrentMonthFilter = {
                onSelectDateMode(DateFilterMode.CURRENT_MONTH)
                showMonthlyPnLDialog = false
            },
            onDismiss = { showMonthlyPnLDialog = false }
        )
    }
}

@Composable
private fun ModernHubActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentStart: Color,
    accentEnd: Color,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentStart.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .height(104.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accentStart.copy(alpha = 0.11f),
                            accentEnd.copy(alpha = 0.03f)
                        )
                    )
                )
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                Brush.linearGradient(listOf(accentStart, accentEnd)),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFF59E0B)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF0B1324), modifier = Modifier.size(11.dp))
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0B1324)
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyProfitLossDialog(
    currentMonthLabel: String,
    lastMonthLabel: String,
    monthlySummary: FleetSummary,
    lastMonthSummary: FleetSummary,
    onSwitchToCurrentMonthFilter: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val curProfit = monthlySummary.netOperatingProfit
    val prevProfit = lastMonthSummary.netOperatingProfit
    val isCurProfit = curProfit >= 0.0
    val isPrevProfit = prevProfit >= 0.0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                if (isCurProfit) listOf(Color(0xFF065F46), Color(0xFF0F766E))
                                else listOf(Color(0xFF991B1B), Color(0xFFDC2626))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "पूरे महीने का प्रॉफिट और नुकसान",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = currentMonthLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Current Month Highlight
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurProfit) semantic.profitContainer.copy(alpha = 0.55f) else semantic.kharchaContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (isCurProfit) semantic.profit else semantic.kharcha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isCurProfit) "शुद्ध मासिक प्रॉफिट ($currentMonthLabel)" else "मासिक नुकसान ($currentMonthLabel)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (isCurProfit) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = if (isCurProfit) semantic.profit else semantic.kharcha
                                )
                            }
                            Text(
                                text = InrFormatter.format(curProfit, includeSign = true),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCurProfit) semantic.profit else semantic.kharcha
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricBox(
                                    label = "शुरुआती पूंजी (Capital)",
                                    value = InrFormatter.format(monthlySummary.totalOpeningCapital),
                                    accent = semantic.heroStart,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBox(
                                    label = "अब बचा पैसा (Balance)",
                                    value = InrFormatter.format(monthlySummary.remainingBalance),
                                    accent = if (monthlySummary.remainingBalance >= monthlySummary.totalOpeningCapital) semantic.profit else semantic.kharcha,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricBox(
                                    label = "कुल आया पैसा (भाड़ा)",
                                    value = InrFormatter.format(monthlySummary.totalBhada),
                                    accent = semantic.profit,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBox(
                                    label = "कुल गया पैसा (खर्चा)",
                                    value = InrFormatter.format(monthlySummary.totalApprovedExpenses),
                                    accent = semantic.kharcha,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (monthlySummary.totalOwnerNikasi > 0.0) {
                                Text(
                                    text = "मालिक निकासी / सैलरी (अलग): ${InrFormatter.format(monthlySummary.totalOwnerNikasi)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Last Month Comparison Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("पिछला महीना ($lastMonthLabel)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "भाड़ा ${InrFormatter.format(lastMonthSummary.totalBhada)} • खर्चा ${InrFormatter.format(lastMonthSummary.totalApprovedExpenses)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = InrFormatter.format(prevProfit, includeSign = true),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isPrevProfit) semantic.profit else semantic.kharcha
                            )
                        }
                    }

                    // Truck-wise Current Month Profit/Loss
                    if (monthlySummary.truckStats.isNotEmpty()) {
                        Text(
                            text = "गाड़ी के अनुसार इस महीने का प्रॉफिट / नुकसान",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        monthlySummary.truckStats.forEach { ts ->
                            val truckProfitable = ts.netProfit >= 0.0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ts.truck.truckNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "भाड़ा: ${InrFormatter.format(ts.totalBhada)} • खर्चा: ${InrFormatter.format(ts.totalApprovedExpenses)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = InrFormatter.format(ts.netProfit, includeSign = true),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (truckProfitable) semantic.profit else semantic.kharcha
                                        )
                                        Text(
                                            text = if (truckProfitable) "प्रॉफिट" else "नुकसान",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (truckProfitable) semantic.profit else semantic.kharcha
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onSwitchToCurrentMonthFilter,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("डैशबोर्ड पर 'इस महीने' का फ़िल्टर लगाएँ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
fun QuickExpenseChip(
    name: String,
    onClick: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val icon: ImageVector = when {
        name.contains("Diesel", ignoreCase = true) -> Icons.Filled.LocalGasStation
        name.contains("Toll", ignoreCase = true) || name.contains("FASTag", ignoreCase = true) -> Icons.Filled.Toll
        name.contains("Tyre", ignoreCase = true) || name.contains("Repair", ignoreCase = true) -> Icons.Filled.Build
        name.contains("Driver", ignoreCase = true) -> Icons.Filled.DirectionsCar
        else -> Icons.Filled.ReceiptLong
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("quick_expense_chip_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = semantic.heroStart, modifier = Modifier.size(16.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TruckStatsCard(
    stats: TruckStats,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onAddExpense: () -> Unit,
    onAddBhada: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isSelected) BorderStroke(2.dp, semantic.profit) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("truck_card_${stats.truck.truckNumber}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.heroStart.copy(alpha = 0.12f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.LocalShipping,
                                contentDescription = stats.truck.truckNumber,
                                tint = semantic.heroStart
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stats.truck.truckNumber,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val meta = listOfNotNull(
                            stats.truck.modelName.takeIf { it.isNotBlank() },
                            stats.truck.driverName.takeIf { it.isNotBlank() }?.let { "Driver: $it" }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Truck")
                }
            }

            // Capital -> +Income -> -Kharcha -> Remaining Balance -> Profit/Loss
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "शुरुआती पूंजी (Capital)",
                    value = InrFormatter.format(stats.openingCapital),
                    accent = semantic.heroStart,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "बचा पैसा (Balance)",
                    value = InrFormatter.format(stats.remainingBalance),
                    accent = if (stats.remainingBalance >= stats.openingCapital) semantic.profit else semantic.kharcha,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "आया पैसा (Bhada)",
                    value = InrFormatter.format(stats.totalBhada),
                    accent = semantic.profit,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "गया पैसा (Kharcha)",
                    value = InrFormatter.format(stats.totalApprovedExpenses),
                    accent = semantic.kharcha,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "पेंडिंग अप्रूवल",
                    value = "${stats.pendingExpenseCount} (${InrFormatter.format(stats.pendingExpenseAmount)})",
                    accent = semantic.amberAccent,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = if (stats.netProfit >= 0) "शुद्ध प्रॉफिट (Profit)" else "शुद्ध नुकसान (Loss)",
                    value = InrFormatter.format(stats.netProfit, includeSign = true),
                    accent = if (stats.netProfit >= 0) semantic.profit else semantic.kharcha,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAddExpense,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text("+ Kharcha", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onAddBhada,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text("+ Bhada", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CapitalCashFlowProfitCard(
    scopeLabel: String,
    periodLabel: String,
    openingCapital: Double,
    totalIncome: Double,
    totalPool: Double,
    totalExpense: Double,
    remainingBalance: Double,
    netProfit: Double,
    hasTrucks: Boolean,
    onEditCapital: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val isProfit = netProfit >= 0.0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (isProfit) semantic.profit.copy(alpha = 0.4f) else semantic.kharcha.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("capital_cashflow_profit_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "गाड़ी पूंजी व प्रॉफिट-नुकसान हिसाब",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "$scopeLabel • $periodLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasTrucks) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = semantic.heroStart,
                        modifier = Modifier
                            .clickable(onClick = onEditCapital)
                            .testTag("edit_opening_capital_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "पूंजी सेट करें",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (openingCapital > 0.0) "पूंजी बदलें" else "+ पूंजी सेट करें",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Step-by-step waterfall equation
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CapitalWaterfallRow(
                        label = "1. गाड़ी शुरू करते समय पूंजी (Capital)",
                        value = InrFormatter.format(openingCapital),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        isBold = true
                    )
                    CapitalWaterfallRow(
                        label = "2. + कुल आया पैसा (Total भाड़ा / Income)",
                        value = "+${InrFormatter.format(totalIncome)}",
                        valueColor = semantic.profit,
                        isBold = true
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    CapitalWaterfallRow(
                        label = "= कुल जुड़ा पैसा (पूंजी + आया पैसा)",
                        value = InrFormatter.format(totalPool),
                        valueColor = semantic.heroStart,
                        isBold = true
                    )
                    CapitalWaterfallRow(
                        label = "3. − कुल गया पैसा (खर्चा / Expenses)",
                        value = "-${InrFormatter.format(totalExpense)}",
                        valueColor = semantic.kharcha,
                        isBold = true
                    )
                }
            }

            // Final 2-box summary: Remaining Balance + Net Profit / Loss
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.fastagContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "4. अब कितना बचा (Balance)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onFastagContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = InrFormatter.format(remainingBalance),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.onFastagContainer,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isProfit) semantic.profitContainer else semantic.kharchaContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isProfit) semantic.profit.copy(alpha = 0.55f) else semantic.kharcha.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isProfit) "5. शुद्ध प्रॉफिट (Profit)" else "5. शुद्ध नुकसान (Loss)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isProfit) semantic.onProfitContainer else semantic.onKharchaContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = InrFormatter.format(netProfit, includeSign = true),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isProfit) semantic.profit else semantic.kharcha,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapitalWaterfallRow(
    label: String,
    value: String,
    valueColor: Color,
    isBold: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
