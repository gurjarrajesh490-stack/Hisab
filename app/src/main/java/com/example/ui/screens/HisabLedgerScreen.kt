package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CategoryBreakdownRow
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.Fleet
import com.example.model.LedgerItem
import com.example.model.LedgerTypeFilter
import com.example.model.PartnerKeys
import com.example.model.PaymentStatuses
import com.example.model.Trip
import com.example.pdf.MonthlyPdfGenerator
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.viewmodel.TruckHisabUiData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HisabLedgerScreen(
    data: TruckHisabUiData,
    onSetTypeFilter: (LedgerTypeFilter) -> Unit,
    onSetCategoryFilter: (String?) -> Unit,
    onSetPartnerFilter: (String?) -> Unit,
    onEditTrip: (Trip) -> Unit,
    onDeleteTrip: (String) -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalTruckSemanticColors.current
    val fleet = data.fleet

    val vehicleLabel = remember(data.selectedVehicleId, data.vehicles) {
        if (data.selectedVehicleId == null) {
            "Sabhi Trucks (${data.vehicles.size})"
        } else {
            data.vehicles.firstOrNull { it.id == data.selectedVehicleId }?.vehicleNumber ?: "Truck"
        }
    }

    var pendingDeleteItem by remember { mutableStateOf<LedgerItem?>(null) }

    // SAF zero-permission Save PDF launcher
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    MonthlyPdfGenerator.writePdf(
                        outputStream = out,
                        fleet = fleet,
                        vehicleLabel = vehicleLabel,
                        periodLabel = data.periodLabel,
                        generatedBy = data.currentPartnerName,
                        summary = data.summary,
                        trips = data.filteredTrips,
                        expenses = data.filteredExpenses
                    )
                }
                onShowMessage("Monthly Hisab PDF save ho gayi!")
            } catch (e: Exception) {
                onShowMessage("PDF save nahi ho payi: ${e.localizedMessage}")
            }
        }
    }

    if (pendingDeleteItem != null) {
        val item = pendingDeleteItem!!
        val label = when (item) {
            is LedgerItem.TripItem -> "${item.trip.fromLocation} -> ${item.trip.toLocation} (${InrFormatter.format(item.trip.totalBhada)})"
            is LedgerItem.ExpenseItem -> "${ExpenseCategory.fromLabel(item.expense.category).shortLabel} (${InrFormatter.format(item.expense.amount)})"
        }
        ConfirmDeleteDialog(
            entryTitle = label,
            onDismiss = { pendingDeleteItem = null },
            onConfirm = {
                when (item) {
                    is LedgerItem.TripItem -> onDeleteTrip(item.trip.id)
                    is LedgerItem.ExpenseItem -> onDeleteExpense(item.expense.id)
                }
                pendingDeleteItem = null
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Monthly PDF Download / Share Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = semantic.heroStart),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(semantic.amberAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = "Monthly PDF Report",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Monthly Hisab A4 PDF Report",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "$vehicleLabel • ${data.periodLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                try {
                                    val pdfFile = MonthlyPdfGenerator.generateToCacheFile(
                                        context = context,
                                        fleet = fleet,
                                        vehicleLabel = vehicleLabel,
                                        periodLabel = data.periodLabel,
                                        generatedBy = data.currentPartnerName,
                                        summary = data.summary,
                                        trips = data.filteredTrips,
                                        expenses = data.filteredExpenses
                                    )
                                    val shareIntent = MonthlyPdfGenerator.buildSharePdfIntent(
                                        context = context,
                                        pdfFile = pdfFile,
                                        periodLabel = data.periodLabel
                                    )
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "WhatsApp / Partners ko Share Karein")
                                    )
                                } catch (e: Exception) {
                                    onShowMessage("PDF share fail: ${e.localizedMessage}")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.amberAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                val safeName = vehicleLabel.replace(Regex("[^A-Za-z0-9_-]"), "_").take(20)
                                savePdfLauncher.launch("TruckHisab_${safeName}_$stamp.pdf")
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // 2. Category-wise Expense Breakdown Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Category-wise Kharcha Breakdown",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (data.summary.categoryBreakdown.isEmpty()) {
                        Text(
                            text = "Is period mein abhi koi kharcha record nahi hai.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        data.summary.categoryBreakdown.forEach { row ->
                            CategoryBreakdownBar(row = row)
                        }
                    }
                }
            }
        }

        // 3. Ledger Filters (Type, Partner, Category)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Activity Log / Combined Ledger (${data.ledgerItems.size})",
                    style = MaterialTheme.typography.titleLarge
                )

                // Type Filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LedgerTypeFilter.entries.forEach { type ->
                        FilterChip(
                            selected = data.ledgerTypeFilter == type,
                            onClick = { onSetTypeFilter(type) },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("ledger_type_${type.name.lowercase()}")
                        )
                    }
                }

                // Partner Filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = data.ledgerPartnerFilter == null,
                        onClick = { onSetPartnerFilter(null) },
                        label = { Text("All Partners") }
                    )
                    PartnerKeys.PARTNER_ONLY.forEach { key ->
                        val name = fleet?.displayNameForKey(key) ?: key
                        FilterChip(
                            selected = data.ledgerPartnerFilter == key,
                            onClick = {
                                onSetPartnerFilter(if (data.ledgerPartnerFilter == key) null else key)
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(name) }
                        )
                    }
                }

                // Category Filter (All 12 Transport Categories)
                if (data.ledgerTypeFilter != LedgerTypeFilter.TRIPS_ONLY) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = data.ledgerCategoryFilter == null,
                            onClick = { onSetCategoryFilter(null) },
                            label = { Text("All Categories") }
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = data.ledgerCategoryFilter == cat.label,
                                onClick = {
                                    onSetCategoryFilter(if (data.ledgerCategoryFilter == cat.label) null else cat.label)
                                },
                                label = { Text(cat.shortLabel) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Combined Chronological Ledger Entries
        if (data.ledgerItems.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = "Empty ledger",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "Koi Entry Nahi Mili",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "+ Trip ya + Kharcha tab se nayi entry daalein ya filters clear karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(data.ledgerItems, key = { it.id }) { item ->
                when (item) {
                    is LedgerItem.TripItem -> TripLedgerCard(
                        trip = item.trip,
                        fleet = fleet,
                        onEdit = { onEditTrip(item.trip) },
                        onDelete = { pendingDeleteItem = item }
                    )
                    is LedgerItem.ExpenseItem -> ExpenseLedgerCard(
                        expense = item.expense,
                        fleet = fleet,
                        onEdit = { onEditExpense(item.expense) },
                        onDelete = { pendingDeleteItem = item }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownBar(row: CategoryBreakdownRow) {
    val semantic = LocalTruckSemanticColors.current
    val barColor = when (row.category) {
        ExpenseCategory.DIESEL_FUEL -> semantic.amberAccent
        ExpenseCategory.FASTAG_RECHARGE, ExpenseCategory.TOLL_FASTAG_CUT -> semantic.fastag
        else -> semantic.kharcha
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = categoryIcon(row.category),
                    contentDescription = row.category.label,
                    tint = barColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = row.category.shortLabel,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append("${row.count} entries")
                        if (row.category == ExpenseCategory.DIESEL_FUEL && row.totalLitres > 0) {
                            append(" • ${InrFormatter.formatDecimal(row.totalLitres)} Litres")
                        } else if (row.includesWalletOnly) {
                            append(" • From FASTag Wallet")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = InrFormatter.format(row.totalAmount),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${(row.percentageOfTotal * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LinearProgressIndicator(
            progress = { row.percentageOfTotal },
            color = barColor,
            trackColor = barColor.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun TripLedgerCard(
    trip: Trip,
    fleet: Fleet?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val receivedLabel = fleet?.displayNameForKey(trip.receivedBy) ?: trip.receivedBy
    val isPaid = trip.paymentStatus == PaymentStatuses.PAID

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_trip_${trip.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(semantic.profitContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = "Trip",
                            tint = semantic.profit,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = trip.fromLocation,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "to",
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = trip.toLocation,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${trip.partyName} • ${trip.vehicleNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "+${InrFormatter.format(trip.totalBhada)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = semantic.profit,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isPaid) semantic.profitContainer else semantic.amberContainer
                    ) {
                        Text(
                            text = if (isPaid) "PAID" else "PENDING ${InrFormatter.format(trip.balancePending)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPaid) semantic.onProfitContainer else semantic.onAmberContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (trip.weightTons > 0) {
                        "${InrFormatter.formatDecimal(trip.weightTons)}T × ${InrFormatter.format(trip.ratePerTon)}"
                    } else {
                        "Fixed Bhada"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Received: $receivedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (trip.notes.isNotBlank()) {
                Text(
                    text = "Note: ${trip.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Added by ${trip.addedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${DateUtils.formatIsoDisplay(trip.dateIso)} • Logged ${DateUtils.formatTimestamp(trip.createdAt, trip.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_trip_${trip.id}")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit trip", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_trip_${trip.id}")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete trip", tint = semantic.kharcha)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseLedgerCard(
    expense: Expense,
    fleet: Fleet?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val category = ExpenseCategory.fromLabel(expense.category)
    val paidLabel = fleet?.displayNameForKey(expense.paidBy) ?: expense.paidBy
    val isFastag = category == ExpenseCategory.FASTAG_RECHARGE || category == ExpenseCategory.TOLL_FASTAG_CUT
    val accent = if (isFastag) semantic.fastag else semantic.kharcha
    val container = if (isFastag) semantic.fastagContainer else semantic.kharchaContainer

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_expense_${expense.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = category.label,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(expense.vehicleNumber)
                                append(" • Paid by $paidLabel")
                                if (expense.litres != null && expense.litres > 0) {
                                    append(" • ${InrFormatter.formatDecimal(expense.litres)} L")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))
                Text(
                    text = "-${InrFormatter.format(expense.amount)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            if (expense.notes.isNotBlank()) {
                Text(
                    text = "Note: ${expense.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Added by ${expense.addedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${DateUtils.formatIsoDisplay(expense.dateIso)} • Logged ${DateUtils.formatTimestamp(expense.createdAt, expense.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_expense_${expense.id}")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit kharcha", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_expense_${expense.id}")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete kharcha", tint = semantic.kharcha)
                    }
                }
            }
        }
    }
}
