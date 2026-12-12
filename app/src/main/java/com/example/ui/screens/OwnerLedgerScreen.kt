package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalStatus
import com.example.model.AuditLedgerEntry
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CollectionTypes
import com.example.model.DateFilterMode
import com.example.model.MaterialTypes
import com.example.model.PartnerRecord
import com.example.model.StaffAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.viewmodel.AuditFilterState

@Composable
fun OwnerLedgerScreen(
    entries: List<AuditLedgerEntry>,
    trucks: List<Truck>,
    staffList: List<StaffAccess>,
    partners: List<PartnerRecord>,
    expenseItems: List<String>,
    filters: AuditFilterState,
    isBusy: Boolean,
    onSelectDateMode: (DateFilterMode) -> Unit,
    onOpenCustomDate: () -> Unit,
    onSelectTruck: (String?) -> Unit,
    onSelectStaff: (String?) -> Unit,
    onSelectPartner: (String?) -> Unit,
    onSelectExpenseItem: (String?) -> Unit,
    onSelectStatus: (String) -> Unit,
    onResetFilters: () -> Unit,
    onExportPdf: () -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit,
    selectedTypeFilter: String = "ALL",
    onSelectTypeFilter: (String) -> Unit = {},
    onApproveExpense: (TruckExpense) -> Unit,
    onEditExpense: (TruckExpense) -> Unit = {},
    onRejectExpense: (TruckExpense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onEditBhada: (BhadaEntry) -> Unit = {},
    onDeleteBhada: (String) -> Unit,
    onApproveSupplierEntry: (SupplierEntry) -> Unit,
    onEditSupplierEntry: (SupplierEntry) -> Unit,
    onRejectSupplierEntry: (SupplierEntry) -> Unit,
    onDeleteSupplierEntry: (String) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var showDetailedFilters by remember { mutableStateOf(false) }

    val expenseCount = remember(entries) { entries.count { it is AuditLedgerEntry.ExpenseEntry } }
    val bhadaCount = remember(entries) { entries.count { it is AuditLedgerEntry.BhadaItem } }
    val supplierCount = remember(entries) { entries.count { it is AuditLedgerEntry.SupplierItem } }
    val handoverCount = remember(entries) { entries.count { it is AuditLedgerEntry.HandoverItem } }

    val displayedEntries = remember(entries, selectedTypeFilter) {
        when (selectedTypeFilter) {
            "EXPENSE" -> entries.filterIsInstance<AuditLedgerEntry.ExpenseEntry>()
            "BHADA" -> entries.filterIsInstance<AuditLedgerEntry.BhadaItem>()
            "SUPPLIER" -> entries.filterIsInstance<AuditLedgerEntry.SupplierItem>()
            "HANDOVER" -> entries.filterIsInstance<AuditLedgerEntry.HandoverItem>()
            else -> entries
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + PDF Export
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.ledgerHeading} (${displayedEntries.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = DateUtils.periodLabel(filters.dateFilterMode, filters.customStartIso, filters.customEndIso),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onExportPdf,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                    modifier = Modifier.height(44.dp).testTag("export_audit_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF Share")
                }
            }
        }

        // Quick Entry Type Bar (All / Expenses Only / Bhada / Party / Handover) + Collapsible Filters Toggle
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "सभी (${entries.size})",
                        "EXPENSE" to "खर्चे ($expenseCount)",
                        "BHADA" to "भाड़ा ($bhadaCount)",
                        "SUPPLIER" to "पार्टी ($supplierCount)",
                        "HANDOVER" to "हैंडओवर ($handoverCount)"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = selectedTypeFilter == code,
                            onClick = { onSelectTypeFilter(code) },
                            label = { Text(label, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("ledger_type_chip_${code.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showDetailedFilters,
                        onClick = { showDetailedFilters = !showDetailedFilters },
                        leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(if (showDetailedFilters) "फ़िल्टर छुपाएं" else "अन्य फ़िल्टर (तारीख / गाड़ी / स्टाफ)")
                        },
                        modifier = Modifier.testTag("toggle_ledger_filters_button")
                    )
                    TextButton(
                        onClick = {
                            onSelectTypeFilter("ALL")
                            onResetFilters()
                        },
                        modifier = Modifier.testTag("reset_ledger_filters_button")
                    ) {
                        Icon(Icons.Filled.FilterAltOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }

        // Detailed Filter Panel Card (Collapsible so expenses show right away!)
        if (showDetailedFilters) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Filters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    // 1. Date Range
                    FilterRowLabel("Date Range")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DateFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = filters.dateFilterMode == mode,
                                onClick = {
                                    if (mode == DateFilterMode.CUSTOM_RANGE) onOpenCustomDate()
                                    else onSelectDateMode(mode)
                                },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    // 2. Approval Status
                    FilterRowLabel("Approval Status")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "All",
                            ApprovalStatus.PENDING to "Pending",
                            ApprovalStatus.APPROVED to "Approved",
                            SupplierEntryStatus.EDITED to "Edited",
                            ApprovalStatus.REJECTED to "Rejected"
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = filters.selectedStatus == code,
                                onClick = { onSelectStatus(code) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    // 3. Truck Filter
                    if (trucks.isNotEmpty()) {
                        FilterRowLabel("Truck Number")
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filters.selectedTruckId == null,
                                onClick = { onSelectTruck(null) },
                                label = { Text("Sabhi Trucks") }
                            )
                            trucks.forEach { t ->
                                FilterChip(
                                    selected = filters.selectedTruckId == t.id,
                                    onClick = { onSelectTruck(t.id) },
                                    label = { Text(t.truckNumber) }
                                )
                            }
                        }
                    }

                    // 4. Staff Filter
                    if (staffList.isNotEmpty()) {
                        FilterRowLabel("Staff")
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filters.selectedStaffEmail == null,
                                onClick = { onSelectStaff(null) },
                                label = { Text("All Staff") }
                            )
                            staffList.forEach { st ->
                                FilterChip(
                                    selected = filters.selectedStaffEmail.equals(st.email, ignoreCase = true),
                                    onClick = { onSelectStaff(st.email) },
                                    label = { Text(st.staffName) }
                                )
                            }
                        }
                    }

                    // 5. Partner Filter
                    if (partners.isNotEmpty()) {
                        FilterRowLabel("Partner Scope")
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filters.selectedPartnerId == null,
                                onClick = { onSelectPartner(null) },
                                label = { Text("All Partners") }
                            )
                            partners.forEach { p ->
                                FilterChip(
                                    selected = filters.selectedPartnerId == p.id,
                                    onClick = { onSelectPartner(p.id) },
                                    label = { Text("${p.partnerName} (${p.linkedTruckNumber})") }
                                )
                            }
                        }
                    }

                    // 6. Expense Item Filter
                    FilterRowLabel("Expense Item")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filters.selectedExpenseItem == null,
                            onClick = { onSelectExpenseItem(null) },
                            label = { Text("All Entries") }
                        )
                        expenseItems.forEachIndexed { idx, item ->
                            FilterChip(
                                selected = filters.selectedExpenseItem == item,
                                onClick = { onSelectExpenseItem(item) },
                                label = { Text(ExpenseCodeHelper.formatCodedLabel(idx + 1, item, language)) }
                            )
                        }
                    }
                }
            }
        }
        }

        if (displayedEntries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedTypeFilter == "EXPENSE") {
                            "अभी कोई खर्चा दर्ज नहीं है या फ़िल्टर में नहीं मिला।"
                        } else {
                            "Selected filters mein koi entry nahi mili."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            items(displayedEntries, key = { it.id }) { entry ->
                when (entry) {
                    is AuditLedgerEntry.ExpenseEntry -> {
                        val e = entry.expense
                        val codedExpName = ExpenseCodeHelper.formatExpenseWithCode(e.expenseName, expenseItems, language)
                        LedgerExpenseCard(
                            expense = e,
                            codedExpenseName = codedExpName,
                            onViewPhoto = {
                                if (e.parchiPhotoBase64.isNotBlank()) {
                                    onViewParchiPhoto("${e.truckNumber} • $codedExpName", e.parchiPhotoBase64)
                                }
                            },
                            onViewMeterPhoto = {
                                if (e.meterPhotoBase64.isNotBlank()) {
                                    onViewParchiPhoto("${e.truckNumber} • डीजल पंप ⛽ मीटर फोटो (Time + GPS)", e.meterPhotoBase64)
                                }
                            },
                            onApprove = { onApproveExpense(e) },
                            onEdit = { onEditExpense(e) },
                            onReject = { onRejectExpense(e) },
                            onDelete = { onDeleteExpense(e.id) }
                        )
                    }
                    is AuditLedgerEntry.BhadaItem -> {
                        val b = entry.bhada
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "BHADA • ${b.truckNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.profit,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(b.partyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "+${InrFormatter.format(b.amount)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.profit
                                        )
                                        IconButton(
                                            onClick = { onEditBhada(b) },
                                            modifier = Modifier.testTag("ledger_edit_bhada_${b.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Bhada", tint = semantic.fastag)
                                        }
                                        IconButton(onClick = { onDeleteBhada(b.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete Bhada", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (b.materialType.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = semantic.amberContainer
                                    ) {
                                        Text(
                                            text = "सामान: ${MaterialTypes.displayLabel(b.materialType)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onAmberContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                                    val tonsStr = if (b.weightTons % 1.0 == 0.0) b.weightTons.toLong().toString() else b.weightTons.toString()
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = semantic.profitContainer
                                    ) {
                                        Text(
                                            text = "टन हिसाब: $tonsStr टन × ${InrFormatter.format(b.ratePerTon)}/टन = ${InrFormatter.format(b.amount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onProfitContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (b.routeNote.isNotBlank()) {
                                    Text(b.routeNote, style = MaterialTheme.typography.bodySmall)
                                }
                                val typeLabel = if (b.collectionType == CollectionTypes.NAGAD_CASH) "Nagad Cash" else "Bank/Billing"
                                val ts = DateUtils.formatTimestamp(b.createdAt, b.dateMillis)
                                Text(
                                    text = "${DateUtils.formatDisplayDate(b.dateIso)} • $typeLabel • By ${b.collectedByName} (${b.collectedByRole}) • $ts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    is AuditLedgerEntry.HandoverItem -> {
                        val h = entry.handover
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "CASH HANDOVER (${h.mode}) • ${h.truckNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.fastag,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(h.staffName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = InrFormatter.format(h.amount),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.fastag
                                        )
                                        StatusBadge(status = h.status)
                                    }
                                }
                                if (h.note.isNotBlank()) Text(h.note, style = MaterialTheme.typography.bodySmall)
                                if (h.status == ApprovalStatus.REJECTED && h.rejectionReason.isNotBlank()) {
                                    Text("Reason: ${h.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
                                }
                                val reviewInfo = if (h.reviewedAtMillis > 0L) {
                                    " • Reviewed by ${h.reviewedByName} (${DateUtils.formatMillis(h.reviewedAtMillis)})"
                                } else ""
                                Text(
                                    text = "${DateUtils.formatDisplayDate(h.dateIso)} • Logged ${DateUtils.formatTimestamp(h.createdAt, h.dateMillis)}$reviewInfo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    is AuditLedgerEntry.SupplierItem -> {
                        val s = entry.entry
                        LedgerSupplierCard(
                            entry = s,
                            onViewPhoto = {
                                if (s.parchiPhotoBase64.isNotBlank()) {
                                    onViewParchiPhoto("${s.supplierName} • ${s.itemTitle}", s.parchiPhotoBase64)
                                }
                            },
                            onApprove = { onApproveSupplierEntry(s) },
                            onEdit = { onEditSupplierEntry(s) },
                            onReject = { onRejectSupplierEntry(s) },
                            onDelete = { onDeleteSupplierEntry(s.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun FilterRowLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LedgerExpenseCard(
    expense: TruckExpense,
    codedExpenseName: String,
    onViewPhoto: () -> Unit,
    onViewMeterPhoto: () -> Unit,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val shownAmt = if (expense.status == ApprovalStatus.APPROVED) expense.approvedAmount else expense.amount

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${expense.truckNumber} • $codedExpenseName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (expense.status == ApprovalStatus.APPROVED) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.profit, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "${DateUtils.formatDisplayDate(expense.dateIso)} • By ${expense.submittedByName} (${expense.submittedByRole})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "-${InrFormatter.format(shownAmt)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.kharcha
                    )
                    StatusBadge(status = expense.status)
                }
            }

            if (expense.status == ApprovalStatus.APPROVED && expense.approvedAmount != expense.amount) {
                Text(
                    text = "Submitted: ${InrFormatter.format(expense.amount)} → Approved: ${InrFormatter.format(expense.approvedAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.amberAccent
                )
            }
            if (expense.odometerKm > 0.0 || expense.dieselLiters > 0.0 || expense.liveCameraCapture) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (expense.odometerKm > 0.0) {
                        val kmStr = if (expense.odometerKm % 1.0 == 0.0) expense.odometerKm.toLong().toString() else expense.odometerKm.toString()
                        Surface(shape = RoundedCornerShape(6.dp), color = semantic.amberContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = semantic.onAmberContainer, modifier = Modifier.size(12.dp))
                                Text("मीटर: $kmStr km", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semantic.onAmberContainer)
                            }
                        }
                    }
                    if (expense.dieselLiters > 0.0) {
                        val lStr = if (expense.dieselLiters % 1.0 == 0.0) expense.dieselLiters.toLong().toString() else expense.dieselLiters.toString()
                        Surface(shape = RoundedCornerShape(6.dp), color = semantic.fastagContainer) {
                            Text(
                                text = "$lStr L",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (expense.liveCameraCapture) {
                        Surface(shape = RoundedCornerShape(6.dp), color = semantic.profitContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(12.dp))
                                Text("LIVE • GPS+TIME", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semantic.onProfitContainer)
                            }
                        }
                    }
                }
            }
            if (expense.captureTimeText.isNotBlank() || expense.captureLocation.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.profitContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(15.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            if (expense.captureTimeText.isNotBlank()) {
                                Text(
                                    text = "Live Time: ${expense.captureTimeText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onProfitContainer
                                )
                            }
                            if (expense.captureLocation.isNotBlank()) {
                                Text(
                                    text = expense.captureLocation,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onProfitContainer.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }
            val cleanExpenseNote = com.example.util.StaffSalaryTagHelper.stripTag(
                com.example.util.AutoEmiManager.stripEmiTag(expense.note)
            )
            if (cleanExpenseNote.isNotBlank()) {
                Text(cleanExpenseNote, style = MaterialTheme.typography.bodySmall)
            }
            if (expense.status == ApprovalStatus.REJECTED && expense.rejectionReason.isNotBlank()) {
                Text("Reject Reason: ${expense.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
            }

            val createdStr = DateUtils.formatTimestamp(expense.createdAt, expense.dateMillis)
            val reviewStr = if (expense.reviewedAtMillis > 0L) {
                " • ${expense.status} by ${expense.reviewedByName} (${DateUtils.formatMillis(expense.reviewedAtMillis)})"
            } else ""
            Text(
                text = "Audit: $createdStr$reviewStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (expense.parchiPhotoBase64.isNotBlank() || expense.meterPhotoBase64.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        com.example.ui.components.UploadedPhotoPreviewTile(
                            base64Photo = expense.parchiPhotoBase64,
                            label = "बिल / पर्ची",
                            accentColor = semantic.fastag,
                            onClick = onViewPhoto
                        )
                    }
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        com.example.ui.components.UploadedPhotoPreviewTile(
                            base64Photo = expense.meterPhotoBase64,
                            label = "पंप ⛽ मीटर",
                            accentColor = semantic.amberAccent,
                            onClick = onViewMeterPhoto
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewMeterPhoto,
                            border = BorderStroke(1.dp, semantic.amberAccent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onAmberContainer),
                            modifier = Modifier.height(38.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("पंप ⛽ मीटर फोटो", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(onClick = onViewPhoto, modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Parchi", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        border = BorderStroke(1.dp, semantic.fastag),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fastag),
                        modifier = Modifier.height(40.dp).testTag("ledger_edit_expense_${expense.id}"),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "खर्चा एडिट करें", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("एडिट करें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    if (expense.status == ApprovalStatus.PENDING) {
                        Button(
                            onClick = onApprove,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                            modifier = Modifier.height(40.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) { Text("Approve", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = onReject,
                            border = BorderStroke(1.dp, semantic.kharcha),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                            modifier = Modifier.height(40.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) { Text("Reject", style = MaterialTheme.typography.labelSmall) }
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("ledger_delete_expense_${expense.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete Expense", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LedgerSupplierCard(
    entry: SupplierEntry,
    onViewPhoto: () -> Unit,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val typeLabel = if (entry.entryType == SupplierEntryTypes.PAYMENT) "SUPPLIER PAYMENT" else "SUPPLIER BILL"

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("ledger_supplier_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$typeLabel • ${entry.truckNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.profit,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.itemTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${DateUtils.formatDisplayDate(entry.dateIso)} • Supplier: ${entry.supplierName}" +
                            if (entry.billNumber.isNotBlank()) " • Bill #${entry.billNumber}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.format(entry.amount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.entryType == SupplierEntryTypes.PAYMENT) semantic.fastag else semantic.kharcha
                    )
                    StatusBadge(status = entry.status)
                }
            }

            if (entry.ownerEdited) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.fastagContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Original: ${InrFormatter.format(entry.originalAmount)} → Owner Edited: ${InrFormatter.format(entry.amount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onFastagContainer
                        )
                        if (entry.ownerEditNote.isNotBlank()) {
                            Text(
                                text = "Edit Note: ${entry.ownerEditNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onFastagContainer
                            )
                        }
                    }
                }
            }

            if (entry.note.isNotBlank()) {
                Text(entry.note, style = MaterialTheme.typography.bodySmall)
            }

            if (entry.status == SupplierEntryStatus.REJECTED && entry.rejectionReason.isNotBlank()) {
                Text("Reject Reason: ${entry.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
            }

            val createdStr = DateUtils.formatTimestamp(entry.createdAt, entry.dateMillis)
            val reviewStr = if (entry.reviewedAtMillis > 0L) {
                " • ${entry.status} by ${entry.reviewedByName} (${DateUtils.formatMillis(entry.reviewedAtMillis)})"
            } else ""
            Text(
                text = "Audit: $createdStr$reviewStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (entry.parchiPhotoBase64.isNotBlank()) {
                com.example.ui.components.UploadedPhotoPreviewTile(
                    base64Photo = entry.parchiPhotoBase64,
                    label = "बिल / पर्ची फोटो",
                    accentColor = semantic.profit,
                    onClick = onViewPhoto
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entry.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(onClick = onViewPhoto, modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Bill", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        border = BorderStroke(1.dp, semantic.fastag),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fastag),
                        modifier = Modifier.height(38.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                    }
                    if (entry.status == SupplierEntryStatus.PENDING || entry.status == SupplierEntryStatus.EDITED) {
                        Button(
                            onClick = onApprove,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                            modifier = Modifier.height(38.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) { Text("Approve", style = MaterialTheme.typography.labelSmall) }
                    }
                    if (entry.status == SupplierEntryStatus.PENDING) {
                        OutlinedButton(
                            onClick = onReject,
                            border = BorderStroke(1.dp, semantic.kharcha),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                            modifier = Modifier.height(38.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) { Text("Reject", style = MaterialTheme.typography.labelSmall) }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete Supplier Entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    val (bg, fg, label) = when (status) {
        ApprovalStatus.APPROVED -> Triple(semantic.profitContainer, semantic.onProfitContainer, strings.approvedLabel)
        SupplierEntryStatus.EDITED -> Triple(semantic.fastagContainer, semantic.onFastagContainer, strings.editedByOwnerLabel)
        ApprovalStatus.REJECTED -> Triple(semantic.kharchaContainer, semantic.onKharchaContainer, strings.rejectedLabel)
        else -> Triple(semantic.amberContainer, semantic.onAmberContainer, strings.pendingLabel)
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

