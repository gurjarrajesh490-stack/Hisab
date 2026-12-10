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
import com.example.ui.components.ExpenseCategoryPickerDialog
import com.example.ui.components.LanguageSwitcherPill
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
    expenses: List<TruckExpense> = emptyList(),
    expenseItems: List<String>,
    filters: AuditFilterState,
    activeTruck: Truck?,
    onSelectTruck: (String?) -> Unit,
    onSelectDateMode: (DateFilterMode) -> Unit,
    onOpenCustomDate: () -> Unit,
    onTapAddTruck: () -> Unit,
    onTapEditTruck: (Truck) -> Unit,
    onTapAddExpenseName: () -> Unit,
    onTapQuickExpense: (expenseName: String, preselectedTruckId: String?) -> Unit,
    onEditExpense: (TruckExpense) -> Unit = {},
    onDeleteExpense: (String) -> Unit = {},
    onViewParchiPhoto: (title: String, base64: String) -> Unit = { _, _ -> },
    onOpenAllExpenses: () -> Unit = {},
    onTapAddBhada: (preselectedTruckId: String?) -> Unit,
    onOpenParties: () -> Unit,
    onTapAddStaffOwnerOnly: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onGoToApprovals: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val totalPendingCount = summary.pendingExpenseCount + summary.pendingHandoverCount + summary.pendingSupplierCount
    var showMonthlyPnLDialog by remember { mutableStateOf(false) }
    var showExpensePicker by remember { mutableStateOf(false) }
    var showAllHomeExpenses by remember { mutableStateOf(false) }
    var expensePickerTruckId by remember { mutableStateOf<String?>(null) }
    var expensePickerTruckLabel by remember { mutableStateOf<String?>(null) }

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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Shandaar Executive Hero Card — पूरे महीने का प्रॉफिट और नुकसान
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A1628),
                                    Color(0xFF132A4A),
                                    Color(0xFF0E2038)
                                )
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        (if (isMonthlyProfit) Color(0xFF10B981) else Color(0xFFEF4444)).copy(alpha = 0.25f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.90f, size.height * 0.14f),
                                    radius = size.width * 0.62f
                                ),
                                radius = size.width * 0.62f,
                                center = Offset(size.width * 0.90f, size.height * 0.14f)
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Top Header Row: Firm Name + Language + Logout + Pending
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeTruck?.truckNumber ?: workspace.firmName.ifBlank { "My Transport Fleet" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "मालिक: ${workspace.ownerName.ifBlank { "Owner" }} • $currentMonthName",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LanguageSwitcherPill(
                                    onClick = onOpenLanguagePicker,
                                    onDarkBackground = true
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .clickable(onClick = onSignOut)
                                        .testTag("owner_home_logout_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = strings.logout,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = strings.logout,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (totalPendingCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = semantic.amberAccent,
                                        modifier = Modifier
                                            .clickable(onClick = onGoToApprovals)
                                            .testTag("pending_approvals_banner_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Filled.PendingActions, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = "$totalPendingCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Headline Monthly Profit / Loss Banner (Clickable for Full P&L Sheet)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(
                                1.dp,
                                (if (isMonthlyProfit) Color(0xFF34D399) else Color(0xFFF87171)).copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showMonthlyPnLDialog = true }
                                .testTag("owner_monthly_pnl_hero_box")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isMonthlyProfit) "पूरे महीने का प्रॉफिट" else "पूरे महीने का नुकसान",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isMonthlyProfit) Color(0xFF10B981) else Color(0xFFEF4444)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isMonthlyProfit) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (isMonthlyProfit) "PROFIT" else "LOSS",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = InrFormatter.format(monthlySummary.netOperatingProfit, includeSign = true),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isMonthlyProfit) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                        maxLines = 1
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "विस्तार →",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFDE68A),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // 3-Column Monthly Breakdown Row inside Hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroKpiTile(
                                label = "महीने का भाड़ा",
                                value = InrFormatter.format(monthlySummary.totalBhada),
                                valueColor = Color(0xFF6EE7B7),
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiTile(
                                label = "महीने का खर्चा ↗",
                                value = InrFormatter.format(monthlySummary.totalApprovedExpenses),
                                valueColor = Color(0xFFFCA5A5),
                                onClick = onOpenAllExpenses,
                                modifier = Modifier.weight(1f).testTag("hero_monthly_expense_tile")
                            )
                            HeroKpiTile(
                                label = "स्टाफ कैश",
                                value = InrFormatter.format(summary.totalStaffCashInHand),
                                valueColor = Color(0xFFFDE68A),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. SHANDAAR 6-TAB QUICK COMMAND HUB (Owner-Only Staff + Expense + Trip + Party + Monthly P&L + Purana Hisab AI)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "तुरंत काम करें (Quick Tabs)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = semantic.amberContainer
                    ) {
                        Text(
                            text = "मालिक कंट्रोल",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onAmberContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Row 1: खर्चा (Expense) | ट्रिप / भाड़ा (Trip)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModernHubActionCard(
                        title = "खर्चा लिखें",
                        subtitle = "डीजल पंप ⛽ व सभी खर्चे",
                        icon = Icons.Filled.LocalGasStation,
                        accentStart = Color(0xFFEA580C),
                        accentEnd = Color(0xFFF59E0B),
                        onClick = {
                            expensePickerTruckId = activeTruck?.id
                            expensePickerTruckLabel = activeTruck?.truckNumber
                            showExpensePicker = true
                        },
                        modifier = Modifier.weight(1f).testTag("hub_tab_expense")
                    )
                    ModernHubActionCard(
                        title = "ट्रिप / भाड़ा",
                        subtitle = "पार्टी और टन रेट एंट्री",
                        icon = Icons.Filled.LocalShipping,
                        accentStart = Color(0xFF059669),
                        accentEnd = Color(0xFF10B981),
                        onClick = { onTapAddBhada(activeTruck?.id) },
                        modifier = Modifier.weight(1f).testTag("hub_tab_trip")
                    )
                }

                // Row 2: पार्टी (Party) | स्टाफ जोड़ें (Add Staff — मालिक Only)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModernHubActionCard(
                        title = "पार्टी हिसाब",
                        subtitle = "पार्टी लिस्ट, रेट व बकाया",
                        icon = Icons.Filled.Storefront,
                        accentStart = Color(0xFF2563EB),
                        accentEnd = Color(0xFF3B82F6),
                        onClick = onOpenParties,
                        modifier = Modifier.weight(1f).testTag("hub_tab_party")
                    )
                    ModernHubActionCard(
                        title = "स्टाफ जोड़ें",
                        subtitle = "सिर्फ मालिक • ड्राइवर/मुनीम",
                        icon = Icons.Filled.PersonAdd,
                        accentStart = Color(0xFF7C3AED),
                        accentEnd = Color(0xFFA855F7),
                        onClick = onTapAddStaffOwnerOnly,
                        modifier = Modifier.weight(1f).testTag("hub_tab_add_staff_owner_only")
                    )
                }

                // Row 3: महीने का प्रॉफिट / नुकसान | पुराना हिसाब AI
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModernHubActionCard(
                        title = "महीने का P&L",
                        subtitle = if (isMonthlyProfit) "प्रॉफिट: ${InrFormatter.format(monthlySummary.netOperatingProfit)}" else "नुकसान: ${InrFormatter.format(monthlySummary.netOperatingProfit)}",
                        icon = Icons.Filled.BarChart,
                        accentStart = if (isMonthlyProfit) Color(0xFF0F766E) else Color(0xFFDC2626),
                        accentEnd = if (isMonthlyProfit) Color(0xFF14B8A6) else Color(0xFFEF4444),
                        onClick = { showMonthlyPnLDialog = true },
                        modifier = Modifier.weight(1f).testTag("hub_tab_monthly_pnl")
                    )
                    ModernHubActionCard(
                        title = "पुराना हिसाब AI",
                        subtitle = "फोटो से ऑटो पार्टी + जमा",
                        icon = Icons.Filled.DocumentScanner,
                        accentStart = Color(0xFF4F46E5),
                        accentEnd = Color(0xFFD97706),
                        badgeText = "AI",
                        onClick = onOpenAiScanner,
                        modifier = Modifier.weight(1f).testTag("hub_tab_old_hisab_ai")
                    )
                }
            }
        }

        // 2b. RECENT ADDED EXPENSES (हाल के जोड़े गए खर्चे — Edit & Delete यहीं से करें!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "जोड़े गए खर्चे (${expenses.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (activeTruck != null) "${activeTruck.truckNumber} के खर्चे • एडिट व डिलीट करें" else "सभी गाड़ियों के खर्चे • एडिट व डिलीट करें",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.heroStart.copy(alpha = 0.12f),
                    modifier = Modifier
                        .clickable { onOpenAllExpenses() }
                        .testTag("home_view_all_expenses_button")
                ) {
                    Text(
                        text = "सभी देखें →",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.heroStart,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (expenses.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "अभी कोई खर्चा दर्ज नहीं है",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "नया डीजल, टोल या रिपेयर खर्चा जोड़ने पर यहाँ तुरंत दिखेगा।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                expensePickerTruckId = activeTruck?.id
                                expensePickerTruckLabel = activeTruck?.truckNumber
                                showExpensePicker = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C), contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 44.dp).testTag("home_empty_add_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("खर्चा लिखें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val visibleExpenses = if (showAllHomeExpenses) expenses else expenses.take(5)
            items(visibleExpenses, key = { "home_exp_${it.id}" }) { exp ->
                val codedName = ExpenseCodeHelper.formatExpenseWithCode(exp.expenseName, expenseItems, language)
                HomeRecentExpenseCard(
                    expense = exp,
                    codedExpenseName = codedName,
                    onEdit = { onEditExpense(exp) },
                    onDelete = { onDeleteExpense(exp.id) },
                    onViewPhoto = {
                        if (exp.parchiPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${exp.truckNumber} • $codedName", exp.parchiPhotoBase64)
                        }
                    },
                    onViewMeterPhoto = {
                        if (exp.meterPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${exp.truckNumber} • डीजल पंप ⛽ मीटर फोटो", exp.meterPhotoBase64)
                        }
                    }
                )
            }
            if (expenses.size > 5) {
                item {
                    OutlinedButton(
                        onClick = { showAllHomeExpenses = !showAllHomeExpenses },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp).testTag("home_toggle_more_expenses_button")
                    ) {
                        Text(
                            text = if (showAllHomeExpenses) "कम खर्चे दिखाएं" else "बाकी ${expenses.size - 5} खर्चे भी यहीं देखें",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Period Filter Chips + Add Truck Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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

        // 4. My Trucks (Gaadi) Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    modifier = Modifier.fillMaxWidth()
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
                        expensePickerTruckId = stats.truck.id
                        expensePickerTruckLabel = stats.truck.truckNumber
                        showExpensePicker = true
                    },
                    onAddBhada = { onTapAddBhada(stats.truck.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showExpensePicker) {
        ExpenseCategoryPickerDialog(
            expenseItems = expenseItems,
            truckLabel = expensePickerTruckLabel,
            showAddCustomButton = true,
            onTapAddExpenseName = onTapAddExpenseName,
            onSelectExpense = { selectedCanonical ->
                showExpensePicker = false
                onTapQuickExpense(selectedCanonical, expensePickerTruckId)
            },
            onDismiss = { showExpensePicker = false }
        )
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
                                    label = "कुल भाड़ा (कमाई)",
                                    value = InrFormatter.format(monthlySummary.totalBhada),
                                    accent = semantic.profit,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBox(
                                    label = "कुल खर्चा (Approved)",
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
private fun HomeRecentExpenseCard(
    expense: TruckExpense,
    codedExpenseName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewPhoto: () -> Unit,
    onViewMeterPhoto: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val shownAmt = if (expense.status == ApprovalStatus.APPROVED && expense.approvedAmount > 0.0) {
        expense.approvedAmount
    } else {
        expense.amount
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.kharcha.copy(alpha = 0.18f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("home_expense_card_${expense.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = codedExpenseName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${expense.truckNumber} • ${DateUtils.formatDisplayDate(expense.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (expense.dieselLiters > 0.0) {
                        val lStr = if (expense.dieselLiters % 1.0 == 0.0) {
                            expense.dieselLiters.toLong().toString()
                        } else {
                            String.format(java.util.Locale.US, "%.1f", expense.dieselLiters)
                        }
                        Text(
                            text = "डीजल: $lStr लीटर",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.fastag
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "-${InrFormatter.format(shownAmt)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = semantic.kharcha
                    )
                    StatusBadge(status = expense.status)
                }
            }

            if (expense.note.isNotBlank()) {
                Text(
                    text = expense.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, semantic.fastag),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fastag),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 40.dp).testTag("home_edit_expense_${expense.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "खर्चा एडिट करें", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("एडिट करें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewMeterPhoto,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("मीटर फोटो", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("पर्ची", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("home_delete_expense_${expense.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "खर्चा डिलीट करें", tint = semantic.kharcha)
                }
            }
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
    onAddBhada: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isSelected) BorderStroke(2.dp, semantic.profit) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp),
        modifier = Modifier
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

            // 4 Metric Boxes
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "Total Bhada",
                    value = InrFormatter.format(stats.totalBhada),
                    accent = semantic.profit,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = "Approved Kharcha",
                    value = InrFormatter.format(stats.totalApprovedExpenses),
                    accent = semantic.kharcha,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "Pending Approvals",
                    value = "${stats.pendingExpenseCount} (${InrFormatter.format(stats.pendingExpenseAmount)})",
                    accent = semantic.amberAccent,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = if (stats.netProfit >= 0) "Net Profit" else "Net Loss",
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
