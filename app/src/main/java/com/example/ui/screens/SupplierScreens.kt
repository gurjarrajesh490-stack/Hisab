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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FleetWorkspace
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PlayComplianceAccountCard
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.util.LocalAppStrings

@Composable
fun SupplierHisabScreen(
    workspace: FleetWorkspace?,
    supplierAccess: SupplierAccess,
    entries: List<SupplierEntry>,
    onTapAddEntry: () -> Unit,
    onResubmitEntry: (SupplierEntry) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    var selectedStatus by rememberSaveable { mutableStateOf("ALL") }

    val pendingCount = entries.count { it.status == SupplierEntryStatus.PENDING }
    val approvedCount = entries.count { it.status == SupplierEntryStatus.APPROVED }
    val editedCount = entries.count { it.status == SupplierEntryStatus.EDITED }
    val rejectedCount = entries.count { it.status == SupplierEntryStatus.REJECTED }

    val filteredEntries = when (selectedStatus) {
        "ALL" -> entries
        else -> entries.filter { it.status == selectedStatus }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Supplier Hero Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspace?.firmName?.ifBlank { supplierAccess.firmName } ?: supplierAccess.firmName,
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.amberAccent
                        )
                        Text(
                            text = "${supplierAccess.supplierName} • ${supplierAccess.category}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = supplierAccess.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LanguageSwitcherPill(
                            onClick = onOpenLanguagePicker,
                            onDarkBackground = true
                        )
                        Surface(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.height(38.dp).testTag("supplier_sign_out_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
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
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onTapAddEntry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("supplier_add_hisab_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.addSupplierHisab, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live Status Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterItems = listOf(
                    "ALL" to "${strings.allLabel} (${entries.size})",
                    SupplierEntryStatus.PENDING to "${strings.pendingLabel} ($pendingCount)",
                    SupplierEntryStatus.APPROVED to "${strings.approvedLabel} ($approvedCount)",
                    SupplierEntryStatus.EDITED to "${strings.edit} ($editedCount)",
                    SupplierEntryStatus.REJECTED to "${strings.rejectedLabel} ($rejectedCount)"
                )
                filterItems.forEach { (code, label) ->
                    FilterChip(
                        selected = selectedStatus == code,
                        onClick = { selectedStatus = code },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("supplier_filter_${code.lowercase()}")
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (entries.isEmpty()) {
                                "Abhi koi Hisab nahi daala gaya hai. Upar '+ Naya Hisab / Bill Daalein' button dabayein."
                            } else {
                                "Is status mein koi entry nahi hai."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { entry ->
                SupplierOwnEntryCard(
                    entry = entry,
                    onResubmit = { onResubmitEntry(entry) },
                    onViewPhoto = {
                        if (entry.parchiPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${entry.itemTitle} • ${entry.truckNumber}", entry.parchiPhotoBase64)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun SupplierOwnEntryCard(
    entry: SupplierEntry,
    onResubmit: () -> Unit,
    onViewPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val typeLabel = if (entry.entryType == SupplierEntryTypes.PAYMENT) "PAYMENT RECEIVED" else "BILL / UDHAAR"
    val borderColor = when (entry.status) {
        SupplierEntryStatus.APPROVED -> semantic.profit.copy(alpha = 0.4f)
        SupplierEntryStatus.EDITED -> semantic.fastag.copy(alpha = 0.5f)
        SupplierEntryStatus.REJECTED -> semantic.kharcha.copy(alpha = 0.5f)
        else -> semantic.amberAccent.copy(alpha = 0.4f)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth().testTag("supplier_own_entry_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "$typeLabel • ${entry.truckNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.entryType == SupplierEntryTypes.PAYMENT) semantic.fastag else semantic.heroStart
                        )
                        if (entry.status == SupplierEntryStatus.APPROVED || entry.status == SupplierEntryStatus.EDITED) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.profit, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = entry.itemTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = DateUtils.formatDisplayDate(entry.dateIso) +
                            if (entry.billNumber.isNotBlank()) " • Bill #${entry.billNumber}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.format(entry.amount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.entryType == SupplierEntryTypes.PAYMENT) semantic.profit else semantic.kharcha
                    )
                    StatusBadge(status = entry.status)
                }
            }

            // Explicit Owner Status Banner so Supplier clearly sees Approve / Reject / Owner Edit
            when (entry.status) {
                SupplierEntryStatus.PENDING -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.amberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = semantic.onAmberContainer, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Owner review ka intezar hai (Pending Approval).",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onAmberContainer
                            )
                        }
                    }
                }

                SupplierEntryStatus.EDITED -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.fastagContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = semantic.onFastagContainer, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Owner ne aapka Hisab Edit kiya hai",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onFastagContainer
                                )
                            }
                            Text(
                                text = "Aapka Original: ${InrFormatter.format(entry.originalAmount)}  →  Owner Edited: ${InrFormatter.format(entry.amount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.onFastagContainer
                            )
                            if (entry.ownerEditNote.isNotBlank()) {
                                Text(
                                    text = "Owner Note: ${entry.ownerEditNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onFastagContainer
                                )
                            }
                            if (entry.reviewedByName.isNotBlank()) {
                                val reviewedAt = if (entry.reviewedAtMillis > 0L) " (${DateUtils.formatMillis(entry.reviewedAtMillis)})" else ""
                                Text(
                                    text = "Edited by ${entry.reviewedByName}$reviewedAt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onFastagContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                SupplierEntryStatus.APPROVED -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.profitContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.onProfitContainer, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (entry.ownerEdited) "Owner ne Edit karke Approve kar diya" else "Owner ne Approve kar diya",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onProfitContainer
                                )
                            }
                            if (entry.ownerEdited) {
                                Text(
                                    text = "Original: ${InrFormatter.format(entry.originalAmount)}  →  Final Approved: ${InrFormatter.format(entry.amount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.onProfitContainer
                                )
                                if (entry.ownerEditNote.isNotBlank()) {
                                    Text(
                                        text = "Owner Note: ${entry.ownerEditNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.onProfitContainer
                                    )
                                }
                            }
                            if (entry.reviewedByName.isNotBlank()) {
                                val reviewedAt = if (entry.reviewedAtMillis > 0L) " (${DateUtils.formatMillis(entry.reviewedAtMillis)})" else ""
                                Text(
                                    text = "Approved by ${entry.reviewedByName}$reviewedAt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onProfitContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                SupplierEntryStatus.REJECTED -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.kharchaContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Owner ne Reject kiya hai",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onKharchaContainer
                            )
                            if (entry.rejectionReason.isNotBlank()) {
                                Text(
                                    text = "Reason: ${entry.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onKharchaContainer
                                )
                            }
                            if (entry.reviewedByName.isNotBlank()) {
                                val reviewedAt = if (entry.reviewedAtMillis > 0L) " (${DateUtils.formatMillis(entry.reviewedAtMillis)})" else ""
                                Text(
                                    text = "Rejected by ${entry.reviewedByName}$reviewedAt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onKharchaContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            if (entry.note.isNotBlank()) {
                Text(entry.note, style = MaterialTheme.typography.bodySmall)
            }

            val ts = DateUtils.formatTimestamp(entry.createdAt, entry.dateMillis)
            if (ts.isNotBlank()) {
                Text("Submitted: $ts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (entry.parchiPhotoBase64.isNotBlank() || entry.status == SupplierEntryStatus.REJECTED) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (entry.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("View Bill Photo")
                        }
                    }
                    if (entry.status == SupplierEntryStatus.REJECTED) {
                        Button(
                            onClick = onResubmit,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.amberAccent, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("resubmit_supplier_entry_btn_${entry.id}")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Fix & Resubmit")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SupplierSummaryScreen(
    workspace: FleetWorkspace?,
    supplierAccess: SupplierAccess,
    entries: List<SupplierEntry>,
    onOpenTerms: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current

    val approvedBills = entries.filter {
        it.entryType == SupplierEntryTypes.BILL && it.status == SupplierEntryStatus.APPROVED
    }.sumOf { it.amount }
    val editedBills = entries.filter {
        it.entryType == SupplierEntryTypes.BILL && it.status == SupplierEntryStatus.EDITED
    }.sumOf { it.amount }
    val pendingBills = entries.filter {
        it.entryType == SupplierEntryTypes.BILL && it.status == SupplierEntryStatus.PENDING
    }.sumOf { it.amount }
    val approvedPayments = entries.filter {
        it.entryType == SupplierEntryTypes.PAYMENT &&
            (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
    }.sumOf { it.amount }

    val confirmedBills = approvedBills + editedBills
    val netBalanceDue = confirmedBills - approvedPayments
    val editedEntries = entries.filter { it.ownerEdited }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.supplierSummaryHeading,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${supplierAccess.supplierName} (${supplierAccess.category}) • ${workspace?.firmName?.ifBlank { supplierAccess.firmName } ?: supplierAccess.firmName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Net Balance Hero Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = semantic.heroStart),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Net Balance (Approved/Edited Bills - Payments)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = InrFormatter.format(netBalanceDue),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (netBalanceDue >= 0) semantic.amberAccent else Color(0xFF6EE7B7)
                    )
                    Text(
                        text = if (netBalanceDue >= 0) "Owner se lena baaki (Confirmed)" else "Advance / Overpaid received",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SupplierKpiCard(
                    label = "Approved Bills",
                    value = InrFormatter.format(approvedBills),
                    bg = semantic.profitContainer,
                    fg = semantic.onProfitContainer,
                    modifier = Modifier.weight(1f)
                )
                SupplierKpiCard(
                    label = "Owner-Edited Bills",
                    value = InrFormatter.format(editedBills),
                    bg = semantic.fastagContainer,
                    fg = semantic.onFastagContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SupplierKpiCard(
                    label = "Payments Received",
                    value = InrFormatter.format(approvedPayments),
                    bg = semantic.profitContainer,
                    fg = semantic.onProfitContainer,
                    modifier = Modifier.weight(1f)
                )
                SupplierKpiCard(
                    label = "Pending Review",
                    value = InrFormatter.format(pendingBills),
                    bg = semantic.amberContainer,
                    fg = semantic.onAmberContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Status Counts Breakdown
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Entries Status Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SummaryCountRow("Pending Review", entries.count { it.status == SupplierEntryStatus.PENDING }, semantic.amberAccent)
                    SummaryCountRow("Approved by Owner", entries.count { it.status == SupplierEntryStatus.APPROVED }, semantic.profit)
                    SummaryCountRow("Edited by Owner", entries.count { it.status == SupplierEntryStatus.EDITED }, semantic.fastag)
                    SummaryCountRow("Rejected (Needs Fix)", entries.count { it.status == SupplierEntryStatus.REJECTED }, semantic.kharcha)
                }
            }
        }

        if (editedEntries.isNotEmpty()) {
            item {
                Text(
                    text = "Owner dwara Edit ki gayi Entries (${editedEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(editedEntries, key = { "edited_sum_${it.id}" }) { e ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.fastagContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${e.itemTitle} (${e.truckNumber})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer
                            )
                            StatusBadge(status = e.status)
                        }
                        Text(
                            text = "Original: ${InrFormatter.format(e.originalAmount)} → New: ${InrFormatter.format(e.amount)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.onFastagContainer
                        )
                        if (e.ownerEditNote.isNotBlank()) {
                            Text(
                                text = "Note: ${e.ownerEditNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onFastagContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            PlayComplianceAccountCard(
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy,
                onRequestDeleteAccount = onRequestDeleteAccount
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SupplierKpiCard(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
private fun SummaryCountRow(label: String, count: Int, tint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "$count entries",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = tint
        )
    }
}
