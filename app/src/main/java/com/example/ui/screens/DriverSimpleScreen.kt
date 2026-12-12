package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalStatus
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.FleetWorkspace
import com.example.model.MaterialTypes
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffCashSummary
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.ui.components.ExpenseCategoryPickerDialog
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PlayComplianceAccountCard
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.DriverTruckCodec
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.RouteLocationCodec

private enum class DriverSection(val label: String) {
    MY_TRUCK("मेरी गाड़ी"),
    MY_SALARY("सैलरी / कमीशन")
}

/**
 * Focused, zero-clutter Driver Dashboard (NO bottom navigation bar!).
 * Shows ONLY:
 * 1. Driver's own assigned truck (locked — cannot browse other trucks or owner profit)
 * 2. Add Expense for their truck
 * 3. After Unloading — Add Bhada entry (Nagad Cash / PhonePe UPI)
 * 4. Their own Salary, Commission, Trip Kharcha & Cash Handover
 */
@Composable
fun DriverSimpleScreen(
    workspace: FleetWorkspace?,
    staffAccess: StaffAccess,
    assignedTruck: Truck?,
    cashSummary: StaffCashSummary?,
    expenses: List<TruckExpense>,
    bhadaEntries: List<BhadaEntry>,
    handovers: List<CashHandover>,
    expenseItems: List<String>,
    onTapQuickExpense: (expenseName: String) -> Unit,
    onTapUnloadBhada: () -> Unit,
    onTapCashHandover: () -> Unit,
    onResubmitExpense: (TruckExpense) -> Unit,
    onResubmitHandover: (CashHandover) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    var activeSection by rememberSaveable { mutableStateOf(DriverSection.MY_TRUCK) }
    var truckListTab by rememberSaveable { mutableStateOf("EXPENSES") } // "EXPENSES" or "BHADA"
    var showExpensePicker by rememberSaveable { mutableStateOf(false) }

    val driverEmail = staffAccess.email.trim()
    val truckId = assignedTruck?.id.orEmpty()

    // Strictly scoped to this Driver's own entries & assigned truck
    val myExpenses = remember(expenses, driverEmail, truckId) {
        expenses.filter { exp ->
            val byMe = exp.submittedByEmail.equals(driverEmail, ignoreCase = true)
            val truckMatch = truckId.isBlank() || exp.truckId == truckId
            byMe && truckMatch
        }
    }

    val myBhada = remember(bhadaEntries, driverEmail, truckId) {
        bhadaEntries.filter { b ->
            val mine = b.collectedByEmail.equals(driverEmail, ignoreCase = true) ||
                b.driverEmail.equals(driverEmail, ignoreCase = true)
            val truckMatch = truckId.isBlank() || b.truckId == truckId
            mine && truckMatch
        }
    }

    val myHandovers = remember(handovers, driverEmail) {
        handovers.filter { it.staffEmail.equals(driverEmail, ignoreCase = true) }
    }

    val salaryPaidAlready = remember(expenses, truckId, staffAccess.staffName) {
        expenses
            .filter { exp ->
                exp.status == ApprovalStatus.APPROVED &&
                    (truckId.isBlank() || exp.truckId == truckId) &&
                    (exp.expenseName.equals("Driver Salary", ignoreCase = true) ||
                        exp.expenseName.equals("Driver Bhatta", ignoreCase = true)) &&
                    (exp.note.contains(staffAccess.staffName, ignoreCase = true) ||
                        exp.submittedByEmail.equals(driverEmail, ignoreCase = true) ||
                        truckId.isNotBlank())
            }
            .sumOf { it.effectiveApprovedAmount() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("driver_simple_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Compact Navy Driver + Assigned Truck Hero Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = workspace?.firmName?.ifBlank { staffAccess.firmName } ?: staffAccess.firmName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${staffAccess.staffName} • ड्राइवर",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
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
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier.height(36.dp).testTag("driver_sign_out_button")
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
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = strings.logout,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Locked Assigned Truck Pill
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth().testTag("driver_assigned_truck_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalShipping,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "आपकी गाड़ी",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = assignedTruck?.let { t ->
                                            if (t.modelName.isNotBlank()) "${t.truckNumber} (${t.modelName})" else t.truckNumber
                                        } ?: "गाड़ी असाइन नहीं है (मालिक से बोलें)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Simple 2-Option Switcher (NO bottom navigation bar!)
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().testTag("driver_top_switcher")
            ) {
                DriverSection.entries.forEachIndexed { idx, sec ->
                    SegmentedButton(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = DriverSection.entries.size),
                        modifier = Modifier.testTag("driver_section_${sec.name.lowercase()}")
                    ) {
                        Text(sec.label, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        if (activeSection == DriverSection.MY_TRUCK) {
            // --- SECTION 1: MY TRUCK (Expense + Unloading Nagad/PhonePe Bhada + Recent Entries) ---
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { showExpensePicker = true },
                        enabled = assignedTruck != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEA580C),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("driver_add_expense_button")
                    ) {
                        Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "गाड़ी का खर्चा डालें (डीजल, टोल, रिपेयर...)",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2
                        )
                    }

                    Button(
                        onClick = onTapUnloadBhada,
                        enabled = assignedTruck != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.profit,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("driver_unload_bhada_button")
                    ) {
                        Icon(Icons.Filled.CurrencyRupee, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "माल खाली किया — भाड़ा एंट्री (नकद / PhonePe)",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2
                        )
                    }
                }
            }

            // Recent Expenses / Bhada Toggle for This Truck
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = truckListTab == "EXPENSES",
                        onClick = { truckListTab = "EXPENSES" },
                        label = { Text("मेरे खर्चे (${myExpenses.size})", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("driver_list_expenses_tab")
                    )
                    FilterChip(
                        selected = truckListTab == "BHADA",
                        onClick = { truckListTab = "BHADA" },
                        label = { Text("मेरा भाड़ा (${myBhada.size})", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("driver_list_bhada_tab")
                    )
                }
            }

            if (truckListTab == "EXPENSES") {
                if (myExpenses.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "अभी इस गाड़ी का कोई खर्चा नहीं डाला गया है। ऊपर 'गाड़ी का खर्चा डालें' दबाएं।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(myExpenses, key = { "drv_exp_${it.id}" }) { exp ->
                        val codedName = ExpenseCodeHelper.formatExpenseWithCode(exp.expenseName, expenseItems, language)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(codedName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (exp.status == ApprovalStatus.APPROVED) {
                                                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.profit, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Text(
                                            text = "${exp.truckNumber} • ${DateUtils.formatDisplayDate(exp.dateIso)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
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
                                if (exp.note.isNotBlank()) {
                                    Text(exp.note, style = MaterialTheme.typography.bodySmall)
                                }
                                if (exp.status == ApprovalStatus.REJECTED) {
                                    Surface(color = semantic.kharchaContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "रिजेक्ट कारण: ${exp.rejectionReason.ifBlank { "डिटेल ठीक कर दोबारा भेजें" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.onKharchaContainer,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                    Button(
                                        onClick = { onResubmitExpense(exp) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = semantic.amberAccent, contentColor = Color.White),
                                        modifier = Modifier.fillMaxWidth().height(44.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("सुधार कर दोबारा भेजें")
                                    }
                                }
                                if (exp.meterPhotoBase64.isNotBlank() || exp.parchiPhotoBase64.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (exp.meterPhotoBase64.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { onViewParchiPhoto("${exp.truckNumber} • पंप मीटर फोटो", exp.meterPhotoBase64) },
                                                modifier = Modifier.height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp)
                                            ) {
                                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("मीटर फोटो", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (exp.parchiPhotoBase64.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { onViewParchiPhoto("${exp.truckNumber} • ${exp.expenseName}", exp.parchiPhotoBase64) },
                                                modifier = Modifier.height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp)
                                            ) {
                                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("पर्ची फोटो", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (myBhada.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "अभी कोई नकद / PhonePe भाड़ा एंट्री नहीं है। माल खाली करने के बाद ऊपर भाड़ा एंट्री डालें।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(myBhada, key = { "drv_bhada_${it.id}" }) { b ->
                        val isUpi = DriverTruckCodec.isPhonePeUpiBhada(b.routeNote)
                        val cleanRoute = RouteLocationCodec.decode(DriverTruckCodec.stripPaymentModeTag(b.routeNote))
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(b.partyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isUpi) Color(0xFFDBEAFE) else semantic.profitContainer
                                        ) {
                                            Text(
                                                text = if (isUpi) "PhonePe / UPI" else "नकद (Cash)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isUpi) Color(0xFF1D4ED8) else semantic.onProfitContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(DateUtils.formatDisplayDate(b.dateIso))
                                            if (b.materialType.isNotBlank()) append(" • ${MaterialTypes.displayLabel(b.materialType)}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (cleanRoute.loadingLocation.isNotBlank() || cleanRoute.unloadingLocation.isNotBlank()) {
                                        Text(
                                            text = "${cleanRoute.loadingLocation.ifBlank { "—" }} → ${cleanRoute.unloadingLocation.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                                        val tonsStr = if (b.weightTons % 1.0 == 0.0) b.weightTons.toLong().toString() else b.weightTons.toString()
                                        Text(
                                            text = "$tonsStr टन × ${InrFormatter.format(b.ratePerTon)}/टन",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semantic.profit
                                        )
                                    }
                                }
                                Text(
                                    text = "+${InrFormatter.format(b.amount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.profit
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // --- SECTION 2: MY SALARY & COMMISSION ---
            item {
                val salaryPlanText = buildString {
                    if (staffAccess.baseSalaryAmount > 0.0) {
                        append(InrFormatter.format(staffAccess.baseSalaryAmount))
                        when (staffAccess.salaryType) {
                            SalaryTypes.MONTHLY -> append("/महीना")
                            SalaryTypes.PER_TRIP -> append("/ट्रिप")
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
                    if (staffAccess.salaryType == SalaryTypes.PER_TRIP && isNotEmpty()) {
                        append(" (रोटी+कमीशन सब)")
                    }
                }.ifBlank { "मालिक द्वारा सेट होगा" }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = semantic.profitContainer),
                    modifier = Modifier.fillMaxWidth().testTag("driver_salary_commission_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.profit)
                            Column {
                                Text(
                                    text = "मेरी सैलरी और कमीशन",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = semantic.onProfitContainer
                                )
                                Text(
                                    text = "${SalaryTypes.label(staffAccess.salaryType)} • $salaryPlanText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onProfitContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("कुल सैलरी / कमीशन कमाई", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = InrFormatter.format(cashSummary?.estimatedSalaryEarned ?: staffAccess.baseSalaryAmount),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.profit
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("कुल ट्रिप / भाड़ा", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${cashSummary?.tripCount ?: myBhada.size} ट्रिप (${cashSummary?.workingDaysCount ?: 0} दिन) • ${InrFormatter.format(cashSummary?.totalBhadaHandled ?: 0.0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if ((cashSummary?.fixedCommissionEarned ?: 0.0) > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("ट्रिप कमीशन (${cashSummary!!.tripCount} ट्रिप)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(InrFormatter.format(cashSummary.fixedCommissionEarned), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = semantic.profit)
                                    }
                                }
                                if ((cashSummary?.dailyFoodEarned ?: 0.0) > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("खाना / रोटी (${cashSummary!!.workingDaysCount} दिन • 1 बार/दिन)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(InrFormatter.format(cashSummary.dailyFoodEarned), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if ((cashSummary?.commissionEarned ?: 0.0) > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("% कमीशन (${InrFormatter.formatPercent(staffAccess.commissionPercent)})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(InrFormatter.format(cashSummary!!.commissionEarned), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = semantic.profit)
                                    }
                                }
                                val paidTotal = maxOf(salaryPaidAlready, cashSummary?.salaryPaidAmount ?: 0.0)
                                if (paidTotal > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("सैलरी / भत्ता प्राप्त (गई सैलरी)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(InrFormatter.format(paidTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = semantic.fastag)
                                    }
                                }
                            }
                        }

                        val cleanNote = DriverTruckCodec.cleanDisplayNote(staffAccess.salaryNote)
                        if (cleanNote.isNotBlank()) {
                            Text(
                                text = "नोट: $cleanNote",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onProfitContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Cash in Hand & Handover to Owner Box
            item {
                val cashInHand = cashSummary?.cashInHand ?: 0.0
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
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
                            Column {
                                Text("हाथ में नकद (Cash in Hand)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = InrFormatter.format(cashInHand),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cashInHand > 0.0) semantic.amberAccent else semantic.profit
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("भाड़ा लिया: ${InrFormatter.format(cashSummary?.nagadBhadaCollected ?: 0.0)}", style = MaterialTheme.typography.labelSmall)
                                Text("मंजूर खर्चा: ${InrFormatter.format(cashSummary?.approvedExpensesPaid ?: 0.0)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = onTapCashHandover,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.fastag, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("driver_cash_handover_button")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("मालिक को नकद / UPI जमा करें", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (myHandovers.isNotEmpty()) {
                item {
                    Text(
                        text = "मालिक को जमा हिस्ट्री (${myHandovers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(myHandovers, key = { "drv_ho_${it.id}" }) { h ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${h.mode} जमा • ${DateUtils.formatDisplayDate(h.dateIso)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (h.note.isNotBlank()) Text(h.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(InrFormatter.format(h.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.fastag)
                                    StatusBadge(status = h.status)
                                }
                            }
                            if (h.status == ApprovalStatus.REJECTED) {
                                OutlinedButton(
                                    onClick = { onResubmitHandover(h) },
                                    modifier = Modifier.fillMaxWidth().height(40.dp)
                                ) {
                                    Text("सुधार कर दोबारा भेजें")
                                }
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
