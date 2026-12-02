package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DateFilterMode
import com.example.model.PartnerSettlementRow
import com.example.model.SettlementTransfer
import com.example.model.Vehicle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.InrFormatter
import com.example.viewmodel.TruckHisabUiData

@Composable
fun DashboardScreen(
    data: TruckHisabUiData,
    onSelectVehicle: (String?) -> Unit,
    onAddTruckClick: () -> Unit,
    onEditTruckClick: (Vehicle) -> Unit,
    onSelectDateMode: (DateFilterMode) -> Unit,
    onOpenCustomDatePicker: () -> Unit,
    onRechargeFastagClick: () -> Unit,
    onOpenPartnerSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val fleet = data.fleet
    val summary = data.summary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Deep Highway Navy Header with Fleet Identity + Live Partner Sync + Vehicle Selector
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(semantic.heroStart, semantic.heroEnd))
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fleet?.fleetName ?: "Truck Hisab",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(semantic.profit)
                                )
                                Text(
                                    text = "Live Sync • ${data.currentPartnerName} (${fleet?.memberUids?.size ?: 1}/3 Partners)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            onClick = onOpenPartnerSettings,
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("partner_settings_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Partner & Fleet Settings",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Partners",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Vehicle Selector Row (defaults to 1 truck + "+ Add Truck")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (data.vehicles.size > 1) {
                            VehicleChip(
                                label = "Sabhi Trucks (${data.vehicles.size})",
                                selected = data.selectedVehicleId == null,
                                onClick = { onSelectVehicle(null) },
                                onEdit = null,
                                testTag = "vehicle_chip_all"
                            )
                        }
                        data.vehicles.forEach { vehicle ->
                            VehicleChip(
                                label = vehicle.vehicleNumber,
                                selected = data.selectedVehicleId == vehicle.id,
                                onClick = { onSelectVehicle(vehicle.id) },
                                onEdit = { onEditTruckClick(vehicle) },
                                testTag = "vehicle_chip_${vehicle.id}"
                            )
                        }
                        Surface(
                            onClick = onAddTruckClick,
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.amberAccent,
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("add_truck_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add Truck",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Add Truck",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Date / Month Filter Strip
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFilterMode.entries.forEach { mode ->
                        val selected = data.dateFilterMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (mode == DateFilterMode.CUSTOM_RANGE) {
                                    onOpenCustomDatePicker()
                                } else {
                                    onSelectDateMode(mode)
                                }
                            },
                            leadingIcon = if (mode == DateFilterMode.CUSTOM_RANGE) {
                                {
                                    Icon(
                                        Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("date_filter_${mode.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = "Period: ${data.periodLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. 4 Financial Summary KPI Cards (2x2 Grid)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiSummaryCard(
                        title = "Total Bhada",
                        amount = InrFormatter.format(summary.totalBhada),
                        subtitle = "${summary.tripCount} Trips" +
                            if (summary.totalPendingBhada > 0) " • Baaki ${InrFormatter.format(summary.totalPendingBhada)}" else " • All Paid",
                        accentColor = semantic.profit,
                        containerColor = semantic.profitContainer,
                        icon = Icons.Filled.TrendingUp,
                        modifier = Modifier.weight(1f).testTag("kpi_total_bhada")
                    )
                    KpiSummaryCard(
                        title = "Total Kharcha",
                        amount = InrFormatter.format(summary.totalKharcha),
                        subtitle = "${summary.expenseCount} Entries",
                        accentColor = semantic.kharcha,
                        containerColor = semantic.kharchaContainer,
                        icon = Icons.Filled.TrendingDown,
                        modifier = Modifier.weight(1f).testTag("kpi_total_kharcha")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isProfit = summary.netProfit >= 0
                    KpiSummaryCard(
                        title = "Net Bachat / Profit",
                        amount = InrFormatter.format(summary.netProfit),
                        subtitle = if (isProfit) "Bhada - Kharcha" else "Loss is period mein",
                        accentColor = if (isProfit) semantic.profit else semantic.kharcha,
                        containerColor = if (isProfit) semantic.profitContainer else semantic.kharchaContainer,
                        icon = Icons.Filled.CurrencyRupee,
                        modifier = Modifier.weight(1f).testTag("kpi_net_profit")
                    )
                    KpiSummaryCard(
                        title = "Per Partner (1/3rd)",
                        amount = InrFormatter.format(summary.perPartnerShare),
                        subtitle = "Equal 3-way split",
                        accentColor = semantic.amberAccent,
                        containerColor = semantic.amberContainer,
                        icon = Icons.Filled.Groups,
                        modifier = Modifier.weight(1f).testTag("kpi_partner_share")
                    )
                }
            }
        }

        // 4. FASTag Wallet Balance Card with Quick "+ Recharge FASTag"
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("fastag_balance_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = semantic.fastagContainer),
                border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(semantic.fastag),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = "FASTag Wallet",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Estimated FASTag Balance",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.onFastagContainer
                                )
                                Text(
                                    text = InrFormatter.format(summary.fastagBalanceAllTime),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = semantic.onFastagContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = onRechargeFastagClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.fastag,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("quick_recharge_fastag_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Recharge", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Period Recharge: ${InrFormatter.format(summary.fastagRechargeInPeriod)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onFastagContainer
                        )
                        Text(
                            text = "FASTag Toll Cut: ${InrFormatter.format(summary.fastagTollCutInPeriod)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onFastagContainer
                        )
                    }
                    Text(
                        text = "Tip: FASTag Wallet se kate toll balance se minus hote hain, Total Kharcha mein double-count nahi hote.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onFastagContainer.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // 5. Partner Settlement Box (1/3rd Equal Split)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("partner_settlement_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Partner Settlement (1/3rd Split)",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Collected Bhada vs Pocket Kharcha Hisab",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = "3 Partners",
                            tint = semantic.amberAccent
                        )
                    }

                    summary.partnerRows.forEach { row ->
                        PartnerPositionRow(row = row)
                    }

                    if (summary.truckBankNet != 0.0 || summary.driverCashPaid > 0.0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Truck Bank Net: ${InrFormatter.format(summary.truckBankNet)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "Driver Cash Paid: ${InrFormatter.format(summary.driverCashPaid)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Final Hisab Instructions (Kaun Kisko Dega):",
                        style = MaterialTheme.typography.titleSmall
                    )

                    if (summary.transfers.isEmpty()) {
                        Surface(
                            color = semantic.profitContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Settled",
                                    tint = semantic.profit
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Hisab Bilkul Barabar Hai! Koi lena-dena baaki nahi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semantic.onProfitContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            summary.transfers.forEach { transfer ->
                                SettlementTransferBanner(transfer = transfer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    testTag: String
) {
    val semantic = LocalTruckSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color.White else Color.White.copy(alpha = 0.14f),
        border = if (selected) BorderStroke(2.dp, semantic.amberBrightOrAccent()) else null,
        modifier = Modifier
            .height(40.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (onEdit != null && selected) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.LocalShipping,
                contentDescription = null,
                tint = if (selected) semantic.heroStart else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = if (selected) semantic.heroStart else Color.White,
                fontWeight = FontWeight.Bold
            )
            if (onEdit != null && selected) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit Truck Number",
                        tint = semantic.heroStart,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private fun com.example.ui.theme.TruckSemanticColors.amberBrightOrAccent(): Color = amberAccent

@Composable
private fun KpiSummaryCard(
    title: String,
    amount: String,
    subtitle: String,
    accentColor: Color,
    containerColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartnerPositionRow(row: PartnerSettlementRow) {
    val semantic = LocalTruckSemanticColors.current
    val statusColor = when {
        row.settlementDelta > 1.0 -> semantic.kharcha
        row.settlementDelta < -1.0 -> semantic.profit
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusBadgeText = when {
        row.settlementDelta > 1.0 -> "Dena Hai ${InrFormatter.format(row.settlementDelta)}"
        row.settlementDelta < -1.0 -> "Lena Hai ${InrFormatter.format(-row.settlementDelta)}"
        else -> "Settled ₹0"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = row.partnerKey,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Collected: ${InrFormatter.format(row.collectedBhada)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.profit
                )
                Text(
                    text = "Paid: ${InrFormatter.format(row.paidKharcha)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.kharcha
                )
                Text(
                    text = "Net: ${InrFormatter.format(row.netCashHeld)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SettlementTransferBanner(transfer: SettlementTransfer) {
    val semantic = LocalTruckSemanticColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = semantic.amberContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = transfer.fromName,
                    style = MaterialTheme.typography.titleSmall,
                    color = semantic.onAmberContainer,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "gives to",
                    tint = semantic.onAmberContainer,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(16.dp)
                )
                Text(
                    text = transfer.toName,
                    style = MaterialTheme.typography.titleSmall,
                    color = semantic.onAmberContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = InrFormatter.format(transfer.amount),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = semantic.onAmberContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
