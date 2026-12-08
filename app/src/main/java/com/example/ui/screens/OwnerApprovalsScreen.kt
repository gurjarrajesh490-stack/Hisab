package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalStatus
import com.example.model.CashHandover
import com.example.model.StaffCashSummary
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.TruckExpense
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings

@Composable
fun OwnerApprovalsScreen(
    expenses: List<TruckExpense>,
    handovers: List<CashHandover>,
    supplierEntries: List<SupplierEntry>,
    expenseItems: List<String>,
    staffSummaries: List<StaffCashSummary>,
    onApproveExpenseClick: (TruckExpense) -> Unit,
    onRejectExpenseClick: (TruckExpense) -> Unit,
    onApproveHandoverClick: (CashHandover) -> Unit,
    onRejectHandoverClick: (CashHandover) -> Unit,
    onApproveSupplierEntryClick: (SupplierEntry) -> Unit,
    onEditSupplierEntryClick: (SupplierEntry) -> Unit,
    onRejectSupplierEntryClick: (SupplierEntry) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val pendingExpenses = expenses.filter { it.status == ApprovalStatus.PENDING }
    val pendingHandovers = handovers.filter { it.status == ApprovalStatus.PENDING }
    val pendingSupplierEntries = supplierEntries.filter { it.status == SupplierEntryStatus.PENDING }
    val editedSupplierEntries = supplierEntries.filter { it.status == SupplierEntryStatus.EDITED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.approvalsHeading,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${pendingSupplierEntries.size} Supplier • ${pendingExpenses.size} Kharcha • ${pendingHandovers.size} Cash Handover Pending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section A: Cash Received Verification Queue (Nagad Handover)
        item {
            SectionTitleRow(
                icon = Icons.Filled.Payments,
                title = "Cash Received Verification (${pendingHandovers.size})",
                subtitle = "Staff ne jo cash/UPI Malik ko diya — confirm karein",
                tint = semantic.fastag
            )
        }

        if (pendingHandovers.isEmpty()) {
            item {
                EmptyQueueCard(message = "Koi pending Cash Handover verification nahi hai.")
            }
        } else {
            items(pendingHandovers, key = { "handover_${it.id}" }) { handover ->
                PendingHandoverCard(
                    handover = handover,
                    onApprove = { onApproveHandoverClick(handover) },
                    onReject = { onRejectHandoverClick(handover) }
                )
            }
        }

        // Section B: Pending Expense Approvals Queue
        item {
            SectionTitleRow(
                icon = Icons.Filled.ReceiptLong,
                title = "Pending Expense Approvals (${pendingExpenses.size})",
                subtitle = "Approve karne par entry lock ho jayegi aur profit/cash update hoga",
                tint = semantic.amberAccent
            )
        }

        if (pendingExpenses.isEmpty()) {
            item {
                EmptyQueueCard(message = "Sabhi staff expenses verify ho chuke hain!")
            }
        } else {
            items(pendingExpenses, key = { "exp_${it.id}" }) { exp ->
                val codedName = ExpenseCodeHelper.formatExpenseWithCode(exp.expenseName, expenseItems, language)
                PendingExpenseCard(
                    expense = exp,
                    codedExpenseName = codedName,
                    onApprove = { onApproveExpenseClick(exp) },
                    onReject = { onRejectExpenseClick(exp) },
                    onViewPhoto = {
                        if (exp.parchiPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${exp.truckNumber} • $codedName (Bill/Parchi)", exp.parchiPhotoBase64)
                        }
                    },
                    onViewMeterPhoto = {
                        if (exp.meterPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${exp.truckNumber} • डीजल पंप ⛽ मीटर फोटो (Time + GPS)", exp.meterPhotoBase64)
                        }
                    }
                )
            }
        }

        // Section C: Supplier Hisab Review Queue (Approve / Edit / Reject)
        item {
            SectionTitleRow(
                icon = Icons.Filled.Storefront,
                title = "Supplier Hisab Approvals (${pendingSupplierEntries.size})",
                subtitle = "Supplier ke bill/hisab ko Approve, Edit ya Reject karein — Supplier ko live status dikhega",
                tint = semantic.profit
            )
        }

        if (pendingSupplierEntries.isEmpty() && editedSupplierEntries.isEmpty()) {
            item {
                EmptyQueueCard(message = "Koi pending Supplier Hisab review nahi hai.")
            }
        } else {
            items(pendingSupplierEntries, key = { "sup_pending_${it.id}" }) { entry ->
                SupplierReviewCard(
                    entry = entry,
                    onApprove = { onApproveSupplierEntryClick(entry) },
                    onEdit = { onEditSupplierEntryClick(entry) },
                    onReject = { onRejectSupplierEntryClick(entry) },
                    onViewPhoto = {
                        if (entry.parchiPhotoBase64.isNotBlank()) {
                            onViewParchiPhoto("${entry.supplierName} • ${entry.itemTitle}", entry.parchiPhotoBase64)
                        }
                    }
                )
            }
            if (editedSupplierEntries.isNotEmpty()) {
                item {
                    Text(
                        text = "Owner-Edited Supplier Hisab (${editedSupplierEntries.size}) — Re-edit ya Final Approve kar sakte hain",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.fastag
                    )
                }
                items(editedSupplierEntries, key = { "sup_edited_${it.id}" }) { entry ->
                    SupplierReviewCard(
                        entry = entry,
                        onApprove = { onApproveSupplierEntryClick(entry) },
                        onEdit = { onEditSupplierEntryClick(entry) },
                        onReject = { onRejectSupplierEntryClick(entry) },
                        onViewPhoto = {
                            if (entry.parchiPhotoBase64.isNotBlank()) {
                                onViewParchiPhoto("${entry.supplierName} • ${entry.itemTitle}", entry.parchiPhotoBase64)
                            }
                        }
                    )
                }
            }
        }

        // Section D: Staff Cash-in-Hand Live Summary
        if (staffSummaries.isNotEmpty()) {
            item {
                SectionTitleRow(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "Staff Cash-in-Hand (Malik Ko Dena Baaki)",
                    subtitle = "Nagad Bhada Liya - Approved Kharcha - Verified Handover",
                    tint = semantic.heroStart
                )
            }
            items(staffSummaries, key = { "staff_bal_${it.staffEmail}" }) { st ->
                StaffCashBalanceCard(summary = st)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionTitleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(38.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(8.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyQueueCard(message: String) {
    val semantic = LocalTruckSemanticColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.profit)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PendingExpenseCard(
    expense: TruckExpense,
    codedExpenseName: String,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onViewPhoto: () -> Unit,
    onViewMeterPhoto: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("pending_expense_card_${expense.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${expense.truckNumber} • $codedExpenseName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "By ${expense.submittedByName} • ${DateUtils.formatDisplayDate(expense.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = InrFormatter.format(expense.amount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = semantic.kharcha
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
                        Surface(shape = RoundedCornerShape(8.dp), color = semantic.amberContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = semantic.onAmberContainer, modifier = Modifier.size(14.dp))
                                Text("मीटर: $kmStr km", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semantic.onAmberContainer)
                            }
                        }
                    }
                    if (expense.dieselLiters > 0.0) {
                        val lStr = if (expense.dieselLiters % 1.0 == 0.0) expense.dieselLiters.toLong().toString() else expense.dieselLiters.toString()
                        Surface(shape = RoundedCornerShape(8.dp), color = semantic.fastagContainer) {
                            Text(
                                text = "$lStr L",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (expense.liveCameraCapture) {
                        Surface(shape = RoundedCornerShape(8.dp), color = semantic.profitContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(13.dp))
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
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(16.dp))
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

            if (expense.note.isNotBlank()) {
                Text(expense.note, style = MaterialTheme.typography.bodyMedium)
            }

            if (expense.meterPhotoBase64.isNotBlank() || expense.parchiPhotoBase64.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewMeterPhoto,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.amberAccent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onAmberContainer),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("पंप ⛽ मीटर फोटो", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("बिल / पर्ची फोटो", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }

            val ts = DateUtils.formatTimestamp(expense.createdAt, expense.dateMillis)
            if (ts.isNotBlank()) {
                Text("Submitted: $ts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.kharcha),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("reject_expense_btn_${expense.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                }
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("approve_expense_btn_${expense.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve")
                }
            }
        }
    }
}

@Composable
private fun PendingHandoverCard(
    handover: CashHandover,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("pending_handover_card_${handover.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${handover.staffName} (${handover.mode})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${handover.truckNumber} • ${DateUtils.formatDisplayDate(handover.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = InrFormatter.format(handover.amount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = semantic.fastag
                )
            }

            if (handover.note.isNotBlank()) {
                Text(handover.note, style = MaterialTheme.typography.bodyMedium)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.kharcha),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("reject_handover_btn_${handover.id}")
                ) {
                    Text("Nahi Mila / Reject", maxLines = 1)
                }
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("approve_handover_btn_${handover.id}")
                ) {
                    Text("Paisa Mil Gaya", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun StaffCashBalanceCard(summary: StaffCashSummary) {
    val semantic = LocalTruckSemanticColors.current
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${summary.staffName} (${summary.designation})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(summary.staffEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.format(summary.cashInHand),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.cashInHand > 0) semantic.kharcha else semantic.profit
                    )
                    Text(
                        text = if (summary.cashInHand >= 0) "Malik ko dena baaki" else "Staff advance due",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Nagad: ${InrFormatter.format(summary.nagadBhadaCollected)}", style = MaterialTheme.typography.labelSmall)
                Text("Appr Exp: ${InrFormatter.format(summary.approvedExpensesPaid)}", style = MaterialTheme.typography.labelSmall)
                Text("Handover: ${InrFormatter.format(summary.approvedHandoverGiven)}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SupplierReviewCard(
    entry: SupplierEntry,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit,
    onViewPhoto: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val isEdited = entry.status == SupplierEntryStatus.EDITED
    val typeLabel = if (entry.entryType == SupplierEntryTypes.PAYMENT) "PAYMENT RECEIVED" else "SUPPLIER BILL"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, if (isEdited) semantic.fastag.copy(alpha = 0.45f) else semantic.profit.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("supplier_review_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$typeLabel • ${entry.truckNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.entryType == SupplierEntryTypes.PAYMENT) semantic.fastag else semantic.profit
                    )
                    Text(
                        text = entry.itemTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Supplier: ${entry.supplierName} • ${DateUtils.formatDisplayDate(entry.dateIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.billNumber.isNotBlank()) {
                        Text(
                            text = "Bill #: ${entry.billNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.format(entry.amount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.entryType == SupplierEntryTypes.PAYMENT) semantic.fastag else semantic.kharcha
                    )
                    StatusBadge(status = entry.status)
                }
            }

            if (entry.ownerEdited) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.fastagContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Owner Edited: Original ${InrFormatter.format(entry.originalAmount)} → New ${InrFormatter.format(entry.amount)}",
                            style = MaterialTheme.typography.labelMedium,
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
                Text(entry.note, style = MaterialTheme.typography.bodyMedium)
            }

            if (entry.parchiPhotoBase64.isNotBlank()) {
                OutlinedButton(
                    onClick = onViewPhoto,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View Bill / Parchi Photo")
                }
            }

            val ts = DateUtils.formatTimestamp(entry.createdAt, entry.dateMillis)
            if (ts.isNotBlank()) {
                Text(
                    text = "Submitted: $ts",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.kharcha),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("reject_supplier_entry_btn_${entry.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.fastag),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fastag),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("edit_supplier_entry_btn_${entry.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", maxLines = 1)
                }
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("approve_supplier_entry_btn_${entry.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve", maxLines = 1)
                }
            }
        }
    }
}

