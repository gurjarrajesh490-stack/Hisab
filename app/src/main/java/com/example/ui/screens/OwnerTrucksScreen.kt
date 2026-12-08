package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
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
import com.example.model.DateFilterMode
import com.example.model.FleetSummary
import com.example.model.FleetWorkspace
import com.example.model.Truck
import com.example.model.TruckStats
import com.example.ui.components.AiScanEntryBannerCard
import com.example.ui.components.ExpenseCodeQuickCard
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.util.LocalAppStrings
import com.example.viewmodel.AuditFilterState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerTrucksScreen(
    workspace: FleetWorkspace,
    summary: FleetSummary,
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
    onTapAddBhada: (preselectedTruckId: String?) -> Unit,
    onOpenAiScanner: () -> Unit,
    onGoToApprovals: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    val totalPendingCount = summary.pendingExpenseCount + summary.pendingHandoverCount + summary.pendingSupplierCount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Fleet Banner (Modern Native FinTech Balance Card)
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        semantic.amberAccent.copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                                    radius = size.width * 0.55f
                                ),
                                radius = size.width * 0.55f,
                                center = Offset(size.width * 0.92f, size.height * 0.12f)
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeTruck?.truckNumber ?: workspace.firmName.ifBlank { "My Transport Fleet" },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (activeTruck != null) {
                                        "${workspace.firmName.ifBlank { "Fleet" }} • ${DateUtils.periodLabel(filters.dateFilterMode, filters.customStartIso, filters.customEndIso)}"
                                    } else {
                                        "Owner: ${workspace.ownerName} • ${DateUtils.periodLabel(filters.dateFilterMode, filters.customStartIso, filters.customEndIso)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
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
                                    color = Color.White.copy(alpha = 0.16f),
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
                                            modifier = Modifier.size(16.dp)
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
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.PendingActions, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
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

                        // 2x2 KPI Grid inside Hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroKpiTile(
                                label = strings.totalBhada,
                                value = InrFormatter.format(summary.totalBhada),
                                valueColor = Color(0xFF6EE7B7),
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiTile(
                                label = strings.approvedExpense,
                                value = InrFormatter.format(summary.totalApprovedExpenses),
                                valueColor = Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroKpiTile(
                                label = strings.netProfit,
                                value = InrFormatter.format(summary.netOperatingProfit),
                                valueColor = if (summary.netOperatingProfit >= 0) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiTile(
                                label = strings.staffCashInHand,
                                value = InrFormatter.format(summary.totalStaffCashInHand),
                                valueColor = Color(0xFFFDE68A),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Period Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
        }

        // 3. Quick Actions Bar (Tactile Native Pill Buttons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onTapAddBhada(activeTruck?.id) },
                    shape = RoundedCornerShape(50),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("owner_add_bhada_button")
                ) {
                    Icon(Icons.Filled.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addBhada, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTapAddTruck,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("owner_add_truck_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addTruck, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // 3b. AI Handwritten Page & Code Scanner Banner
        item {
            AiScanEntryBannerCard(onClick = onOpenAiScanner)
        }

        // 4. Permanent Numbered Code Quick-Tap Truck Expense List
        item {
            ExpenseCodeQuickCard(
                expenseItems = expenseItems,
                onSelectExpense = { itemName -> onTapQuickExpense(itemName, activeTruck?.id) },
                showAddCustomButton = true,
                onTapAddExpenseName = onTapAddExpenseName
            )
        }

        // 5. My Trucks (Gaadi) Section Header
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
                    onAddExpense = { onTapQuickExpense(expenseItems.firstOrNull() ?: "Diesel", stats.truck.id) },
                    onAddBhada = { onTapAddBhada(stats.truck.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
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
                    label = "Net Profit / Bal.",
                    value = InrFormatter.format(stats.netProfit),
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
