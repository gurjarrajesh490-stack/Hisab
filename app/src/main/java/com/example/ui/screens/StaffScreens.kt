package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import com.example.model.ApprovalStatus
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.FleetWorkspace
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffCashSummary
import com.example.model.TruckExpense
import com.example.ui.components.AiScanEntryBannerCard
import com.example.ui.components.ExpenseCategoryPickerDialog
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PlayComplianceAccountCard
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffHomeScreen(
    workspace: FleetWorkspace?,
    staffAccess: StaffAccess,
    cashSummary: StaffCashSummary?,
    expenseItems: List<String>,
    onTapQuickExpense: (expenseName: String) -> Unit,
    onTapNagadBhada: () -> Unit,
    onTapCashHandover: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    val cashInHand = cashSummary?.cashInHand ?: 0.0
    var showExpensePicker by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Staff Header & Cash-in-Hand Hero Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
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
                                    text = workspace?.firmName?.ifBlank { staffAccess.firmName } ?: staffAccess.firmName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${staffAccess.staffName} (${staffAccess.designation}) • Approved Staff",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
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
                                    modifier = Modifier.height(38.dp).testTag("staff_sign_out_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Logout,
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

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.cashInHandTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = InrFormatter.format(cashInHand),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cashInHand > 0) Color(0xFFFDE68A) else Color(0xFF6EE7B7)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Nagad Liya: ${InrFormatter.format(cashSummary?.nagadBhadaCollected ?: 0.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = "Appr Exp: ${InrFormatter.format(cashSummary?.approvedExpensesPaid ?: 0.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                Text(
                                    text = "Verified Handover: ${InrFormatter.format(cashSummary?.approvedHandoverGiven ?: 0.0)}  |  Pending Verify: ${InrFormatter.format(cashSummary?.pendingHandoverAmount ?: 0.0)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Staff Salary Plan Card (Monthly + Fixed Trip Commission + Daily Food / Per Trip All-Inclusive)
        if (staffAccess.baseSalaryAmount > 0.0 ||
            staffAccess.fixedTripCommission > 0.0 ||
            staffAccess.dailyFoodAllowance > 0.0 ||
            staffAccess.commissionPercent > 0.0 ||
            (cashSummary?.salaryPaidAmount ?: 0.0) > 0.0
        ) {
            item {
                val salaryPlanSummary = buildString {
                    if (staffAccess.baseSalaryAmount > 0.0) {
                        append(InrFormatter.format(staffAccess.baseSalaryAmount))
                        when (staffAccess.salaryType) {
                            SalaryTypes.MONTHLY -> append("/महीना")
                            SalaryTypes.PER_TRIP -> append("/ट्रिप (रोटी+कमीशन सब)")
                            SalaryTypes.COMMISSION -> append(" बेस")
                        }
                    }
                    if (staffAccess.salaryType != SalaryTypes.PER_TRIP && staffAccess.fixedTripCommission > 0.0) {
                        if (isNotEmpty()) append(" + ")
                        append("${InrFormatter.format(staffAccess.fixedTripCommission)}/ट्रिप कमीशन")
                    }
                    if (staffAccess.salaryType != SalaryTypes.PER_TRIP && staffAccess.dailyFoodAllowance > 0.0) {
                        if (isNotEmpty()) append(" + ")
                        append("${InrFormatter.format(staffAccess.dailyFoodAllowance)}/दिन खाना")
                    }
                    if (staffAccess.commissionPercent > 0.0) {
                        if (isNotEmpty()) append(" + ")
                        append("${InrFormatter.formatPercent(staffAccess.commissionPercent)} कमीशन")
                    }
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = semantic.profitContainer),
                    modifier = Modifier.fillMaxWidth().testTag("staff_my_salary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "मेरी सैलरी • ${SalaryTypes.label(staffAccess.salaryType)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onProfitContainer
                            )
                            Text(
                                text = salaryPlanSummary.ifBlank { "सेट नहीं" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.profit
                            )
                        }
                        if (cashSummary != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${cashSummary.tripCount} ट्रिप (${cashSummary.workingDaysCount} दिन) • भाड़ा: ${InrFormatter.format(cashSummary.totalBhadaHandled)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onProfitContainer.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "बनी: ${InrFormatter.format(cashSummary.estimatedSalaryEarned)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onProfitContainer
                                )
                            }
                            val detailParts = buildList {
                                if (cashSummary.fixedCommissionEarned > 0.0) add("ट्रिप कमीशन: ${InrFormatter.format(cashSummary.fixedCommissionEarned)}")
                                if (cashSummary.dailyFoodEarned > 0.0) add("खाना (${cashSummary.workingDaysCount} दिन): ${InrFormatter.format(cashSummary.dailyFoodEarned)}")
                                if (cashSummary.commissionEarned > 0.0) add("% कमीशन: ${InrFormatter.format(cashSummary.commissionEarned)}")
                                if (cashSummary.salaryPaidAmount > 0.0) add("मिली सैलरी: ${InrFormatter.format(cashSummary.salaryPaidAmount)}")
                            }
                            if (detailParts.isNotEmpty()) {
                                Text(
                                    text = detailParts.joinToString("  •  "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onProfitContainer
                                )
                            }
                        }
                        val cleanNote = com.example.util.DriverTruckCodec.cleanDisplayNote(staffAccess.salaryNote)
                        if (cleanNote.isNotBlank()) {
                            Text(
                                text = "नोट: $cleanNote",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onProfitContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        // Primary Quick Action Buttons (Expense + Nagad Bhada + Cash Handover)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showExpensePicker = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C), contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("staff_open_expense_picker_button")
                ) {
                    Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("खर्चा लिखें (Expense • डीजल, टायर, टोल...)", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onTapNagadBhada,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("staff_nagad_bhada_button")
                    ) {
                        Icon(Icons.Filled.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.nagadBhada, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = onTapCashHandover,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.fastag, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("staff_cash_handover_button")
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.cashHandover, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // AI Handwritten Page & Code Scanner for Drivers/Staff
        item {
            AiScanEntryBannerCard(onClick = onOpenAiScanner)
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

    if (showExpensePicker) {
        ExpenseCategoryPickerDialog(
            expenseItems = expenseItems,
            showAddCustomButton = false,
            onSelectExpense = { selectedCanonical ->
                showExpensePicker = false
                onTapQuickExpense(selectedCanonical)
            },
            onDismiss = { showExpensePicker = false }
        )
    }
}

@Composable
fun StaffBhadaHandoverScreen(
    staffEmail: String,
    bhadaEntries: List<BhadaEntry>,
    handovers: List<CashHandover>,
    onTapNagadBhada: () -> Unit,
    onTapCashHandover: () -> Unit,
    onResubmitHandover: (CashHandover) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val myHandovers = handovers.filter { it.staffEmail.equals(staffEmail, ignoreCase = true) }
    val myBhada = bhadaEntries.filter {
        it.collectedByEmail.equals(staffEmail, ignoreCase = true) ||
            it.driverEmail.equals(staffEmail, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Nagad Bhada & Cash Handover", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onTapNagadBhada,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("+ Nagad Bhada Liya", maxLines = 1) }
                Button(
                    onClick = onTapCashHandover,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.fastag, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("+ Handover to Owner", maxLines = 1) }
            }
        }

        item {
            Text("My Cash Handovers (${myHandovers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (myHandovers.isEmpty()) {
            item {
                Text("Abhi koi Cash Handover submit nahi kiya hai.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(myHandovers, key = { "my_h_${it.id}" }) { h ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${h.mode} Handover • ${h.truckNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(DateUtils.formatDisplayDate(h.dateIso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(InrFormatter.format(h.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.fastag)
                                StatusBadge(status = h.status)
                            }
                        }
                        if (h.note.isNotBlank()) Text(h.note, style = MaterialTheme.typography.bodySmall)
                        if (h.status == ApprovalStatus.REJECTED) {
                            Surface(color = semantic.kharchaContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Owner Reason: ${h.rejectionReason.ifBlank { "Amount check karke dobara bhejein" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onKharchaContainer,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { onResubmitHandover(h) },
                                border = BorderStroke(1.dp, semantic.amberAccent),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fix & Resubmit Handover")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("My Nagad Bhada Collected (${myBhada.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (myBhada.isEmpty()) {
            item {
                Text("Abhi koi Nagad Bhada entry nahi hai.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(myBhada, key = { "my_b_${it.id}" }) { b ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${b.truckNumber} • ${b.partyName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(DateUtils.formatDisplayDate(b.dateIso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                                val tonsStr = if (b.weightTons % 1.0 == 0.0) b.weightTons.toLong().toString() else b.weightTons.toString()
                                Text(
                                    text = "$tonsStr टन × ${InrFormatter.format(b.ratePerTon)}/टन",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.profit
                                )
                            }
                            if (b.routeNote.isNotBlank()) Text(b.routeNote, style = MaterialTheme.typography.bodySmall)
                            if (b.driverKharchaAmount > 0.0) {
                                Text(
                                    text = "ड्राइवर ट्रिप खर्चा: ${InrFormatter.format(b.driverKharchaAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.amberAccent
                                )
                            }
                        }
                        Text("+${InrFormatter.format(b.amount)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.profit)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun StaffMyExpensesScreen(
    staffEmail: String,
    expenses: List<TruckExpense>,
    expenseItems: List<String>,
    onResubmitExpense: (TruckExpense) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var filterStatus by rememberSaveable { mutableStateOf("ALL") }

    val myExpenses = expenses.filter {
        it.submittedByEmail.equals(staffEmail, ignoreCase = true) &&
            (filterStatus == "ALL" || it.status == filterStatus)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("${strings.myExpensesHeading} (${myExpenses.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to strings.allLabel,
                    ApprovalStatus.PENDING to strings.pendingLabel,
                    ApprovalStatus.APPROVED to strings.approvedLabel,
                    ApprovalStatus.REJECTED to strings.rejectedLabel
                ).forEach { (code, label) ->
                    FilterChip(
                        selected = filterStatus == code,
                        onClick = { filterStatus = code },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (myExpenses.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Is filter mein koi expense entry nahi hai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(myExpenses, key = { "staff_exp_${it.id}" }) { exp ->
                val codedExpName = ExpenseCodeHelper.formatExpenseWithCode(exp.expenseName, expenseItems, language)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${exp.truckNumber} • $codedExpName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (exp.status == ApprovalStatus.APPROVED) {
                                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.profit, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(DateUtils.formatDisplayDate(exp.dateIso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = InrFormatter.format(if (exp.status == ApprovalStatus.APPROVED) exp.approvedAmount else exp.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.kharcha
                                )
                                StatusBadge(status = exp.status)
                            }
                        }

                        if (exp.odometerKm > 0.0 || exp.dieselLiters > 0.0 || exp.liveCameraCapture) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (exp.odometerKm > 0.0) {
                                    val kmStr = if (exp.odometerKm % 1.0 == 0.0) exp.odometerKm.toLong().toString() else exp.odometerKm.toString()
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
                                if (exp.dieselLiters > 0.0) {
                                    val lStr = if (exp.dieselLiters % 1.0 == 0.0) exp.dieselLiters.toLong().toString() else exp.dieselLiters.toString()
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
                                if (exp.liveCameraCapture) {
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

                        if (exp.captureTimeText.isNotBlank() || exp.captureLocation.isNotBlank()) {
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
                                        if (exp.captureTimeText.isNotBlank()) {
                                            Text(
                                                text = "Live Time: ${exp.captureTimeText}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.onProfitContainer
                                            )
                                        }
                                        if (exp.captureLocation.isNotBlank()) {
                                            Text(
                                                text = exp.captureLocation,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onProfitContainer.copy(alpha = 0.9f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (exp.note.isNotBlank()) Text(exp.note, style = MaterialTheme.typography.bodySmall)

                        if (exp.status == ApprovalStatus.APPROVED) {
                            Text(
                                text = "Approved & Locked by ${exp.reviewedByName.ifBlank { "Owner" }} (${InrFormatter.format(exp.approvedAmount)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.profit
                            )
                        }

                        if (exp.status == ApprovalStatus.REJECTED) {
                            Surface(color = semantic.kharchaContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Rejection Reason: ${exp.rejectionReason.ifBlank { "Detail theek karke dobara bhejein" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onKharchaContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Button(
                                onClick = { onResubmitExpense(exp) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.amberAccent, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("resubmit_expense_btn_${exp.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fix & Resubmit to Owner")
                            }
                        }

                        if (exp.meterPhotoBase64.isNotBlank() || exp.parchiPhotoBase64.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (exp.meterPhotoBase64.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onViewParchiPhoto("${exp.truckNumber} • डीजल पंप ⛽ मीटर फोटो (Time + GPS)", exp.meterPhotoBase64) },
                                        border = BorderStroke(1.dp, semantic.amberAccent),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onAmberContainer),
                                        modifier = Modifier.height(38.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("पंप ⛽ मीटर फोटो", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                                if (exp.parchiPhotoBase64.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onViewParchiPhoto("${exp.truckNumber} • ${exp.expenseName}", exp.parchiPhotoBase64) },
                                        modifier = Modifier.height(38.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("बिल / पर्ची फोटो", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
