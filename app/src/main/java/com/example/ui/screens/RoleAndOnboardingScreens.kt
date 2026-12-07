package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.InitialPartnerDraft
import com.example.data.InitialStaffDraft
import com.example.model.AccessStatus
import com.example.model.DefaultExpenseItems
import com.example.model.SessionResolution
import com.example.model.StaffDesignations
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings

@Composable
fun RoleChoiceScreen(
    userEmail: String,
    userName: String,
    onSelectOwner: () -> Unit,
    onSelectStaff: () -> Unit,
    onSelectSupplier: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(semantic.heroStart, semantic.heroEnd, MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.welcomePrefix}, $userName",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = userEmail,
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
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("role_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = strings.logout,
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = strings.selectRoleTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = strings.selectRoleSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )

            RoleOptionCard(
                title = strings.roleOwnerTitle,
                subtitle = strings.roleOwnerDesc,
                badgeText = "Owner",
                accent = semantic.amberAccent,
                icon = Icons.Filled.AdminPanelSettings,
                testTag = "select_owner_role_card",
                onClick = onSelectOwner
            )

            RoleOptionCard(
                title = strings.roleStaffTitle,
                subtitle = strings.roleStaffDesc,
                badgeText = "Staff",
                accent = semantic.fastag,
                icon = Icons.Filled.Badge,
                testTag = "select_staff_role_card",
                onClick = onSelectStaff
            )

            RoleOptionCard(
                title = strings.roleSupplierTitle,
                subtitle = strings.roleSupplierDesc,
                badgeText = "Supplier",
                accent = semantic.profit,
                icon = Icons.Filled.Storefront,
                testTag = "select_supplier_role_card",
                onClick = onSelectSupplier
            )
        }
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    accent: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerOnboardingScreen(
    ownerEmail: String,
    defaultOwnerName: String,
    isBusy: Boolean,
    onBackToRoleChoice: () -> Unit,
    onCompleteSetup: (
        firmName: String,
        ownerName: String,
        truckNumbers: List<String>,
        expenseItems: List<String>,
        initialStaff: List<InitialStaffDraft>,
        initialPartners: List<InitialPartnerDraft>
    ) -> Unit
) {
    BackHandler { onBackToRoleChoice() }

    val semantic = LocalTruckSemanticColors.current
    var firmName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(defaultOwnerName) }

    // Trucks
    var truckInput by remember { mutableStateOf("") }
    val trucks = remember { mutableStateListOf<String>() }

    // Permanent Recurring Expense Items
    var customItemInput by remember { mutableStateOf("") }
    val expenseItems = remember { mutableStateListOf<String>().apply { addAll(DefaultExpenseItems.INITIAL) } }

    // Optional Initial Staff
    var staffEmailInput by remember { mutableStateOf("") }
    var staffNameInput by remember { mutableStateOf("") }
    var staffDesignation by remember { mutableStateOf(StaffDesignations.DRIVER) }
    var staffAutoApprove by remember { mutableStateOf(true) }
    val staffDrafts = remember { mutableStateListOf<InitialStaffDraft>() }

    // Optional Initial Partners
    var partnerNameInput by remember { mutableStateOf("") }
    var partnerShareInput by remember { mutableStateOf("") }
    var partnerInvestInput by remember { mutableStateOf("") }
    var partnerTruckScope by remember { mutableStateOf("Overall Fleet") }
    val partnerDrafts = remember { mutableStateListOf<InitialPartnerDraft>() }

    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToRoleChoice, modifier = Modifier.testTag("onboarding_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "मालिक (Owner) अकाउंट सेटअप",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Owner ID: $ownerEmail • आप मालिक बन गए हैं, अब गाड़ियाँ और स्टाफ जोड़ें",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    color = semantic.kharchaContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onKharchaContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Section 1: Firm & Owner Details
            SetupSectionCard(
                stepLabel = "1",
                title = "Transport / Firm Details",
                subtitle = "Ye aapke Owner account par permanently save hoga."
            ) {
                OutlinedTextField(
                    value = firmName,
                    onValueChange = { firmName = it },
                    label = { Text("Transport / Firm Name *") },
                    placeholder = { Text("e.g. Shree Balaji Transport") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_firm_name_input")
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner Name (Malik ka Naam)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_owner_name_input")
                )
            }

            // Section 2: Truck Numbers
            SetupSectionCard(
                stepLabel = "2",
                title = "Truck Numbers (Gaadi) *",
                subtitle = "Apni gaadiyan add karein (e.g. RJ32GE9192). Baad mein bhi add kar sakte hain."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = truckInput,
                        onValueChange = { truckInput = it.uppercase() },
                        label = { Text("Truck Number") },
                        placeholder = { Text("RJ32GE9192") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f).testTag("setup_truck_input")
                    )
                    Button(
                        onClick = {
                            val clean = truckInput.trim().uppercase()
                            if (clean.length >= 3 && !trucks.contains(clean)) {
                                trucks.add(clean)
                                truckInput = ""
                                validationError = null
                            }
                        },
                        modifier = Modifier.height(52.dp).testTag("setup_add_truck_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add Truck")
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                if (trucks.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        trucks.forEach { num ->
                            InputChip(
                                selected = true,
                                onClick = { trucks.remove(num) },
                                label = { Text(num, fontWeight = FontWeight.Bold) },
                                leadingIcon = {
                                    Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
            }

            // Section 3: Permanent Recurring Expense Items
            SetupSectionCard(
                stepLabel = "3",
                title = "Permanent Truck Expense Items",
                subtitle = "Quick-tap list mein hamesha dikhenge. Naya expense name abhi ya baad mein add karein."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customItemInput,
                        onValueChange = { customItemInput = it },
                        label = { Text("Add Expense Name") },
                        placeholder = { Text("e.g. Border Tax / AdBlue") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("setup_expense_item_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = customItemInput.trim()
                            if (clean.isNotBlank() && expenseItems.none { it.equals(clean, true) }) {
                                expenseItems.add(clean)
                                customItemInput = ""
                            }
                        },
                        modifier = Modifier.height(52.dp).testTag("setup_add_expense_item_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add Expense Name")
                    }
                }
                val currentLang = LocalAppLanguage.current
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    expenseItems.forEachIndexed { idx, item ->
                        val codedLabel = ExpenseCodeHelper.formatCodedLabel(idx + 1, item, currentLang)
                        InputChip(
                            selected = false,
                            onClick = {
                                if (expenseItems.size > 1) expenseItems.remove(item)
                            },
                            label = { Text(codedLabel, style = MaterialTheme.typography.bodySmall) },
                            trailingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = "Remove $codedLabel", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
            }

            // Section 4: Staff Email IDs (Optional)
            SetupSectionCard(
                stepLabel = "4",
                title = "Staff Email IDs (Optional)",
                subtitle = "Driver / Supervisor / Munim ke Gmail IDs add karein. Sirf approved Staff hi login kar payenge."
            ) {
                OutlinedTextField(
                    value = staffEmailInput,
                    onValueChange = { staffEmailInput = it },
                    label = { Text("Staff Email ID") },
                    placeholder = { Text("driver@gmail.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("setup_staff_email_input")
                )
                OutlinedTextField(
                    value = staffNameInput,
                    onValueChange = { staffNameInput = it },
                    label = { Text("Staff Name") },
                    placeholder = { Text("e.g. Ramesh Driver") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffDesignations.ALL.forEach { role ->
                        FilterChip(
                            selected = staffDesignation == role,
                            onClick = { staffDesignation = role },
                            label = { Text(role) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Turant Approve karein", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = staffAutoApprove, onCheckedChange = { staffAutoApprove = it })
                }
                OutlinedButton(
                    onClick = {
                        val cleanEmail = staffEmailInput.trim().lowercase()
                        if (cleanEmail.contains("@") && staffDrafts.none { it.email == cleanEmail }) {
                            staffDrafts.add(
                                InitialStaffDraft(
                                    email = cleanEmail,
                                    name = staffNameInput.trim().ifBlank { cleanEmail.substringBefore("@") },
                                    designation = staffDesignation,
                                    autoApprove = staffAutoApprove
                                )
                            )
                            staffEmailInput = ""
                            staffNameInput = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Staff List Mein Jodein")
                }

                staffDrafts.forEach { st ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${st.name} (${st.designation})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${st.email} • ${if (st.autoApprove) "Approved" else "Pending"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { staffDrafts.remove(st) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove staff")
                            }
                        }
                    }
                }
            }

            // Section 5: Partners (Optional)
            SetupSectionCard(
                stepLabel = "5",
                title = "Partners (Optional — Agar Koi Ho)",
                subtitle = "Specific Gaadi ya Overall Fleet par Partner share (%) aur investment jodein."
            ) {
                OutlinedTextField(
                    value = partnerNameInput,
                    onValueChange = { partnerNameInput = it },
                    label = { Text("Partner Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = partnerShareInput,
                        onValueChange = { partnerShareInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Share %") },
                        placeholder = { Text("50") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = partnerInvestInput,
                        onValueChange = { partnerInvestInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Investment (₹)") },
                        placeholder = { Text("500000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                val scopes = listOf("Overall Fleet") + trucks
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    scopes.forEach { sc ->
                        FilterChip(
                            selected = partnerTruckScope == sc,
                            onClick = { partnerTruckScope = sc },
                            label = { Text(sc, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val name = partnerNameInput.trim()
                        if (name.isNotBlank()) {
                            partnerDrafts.add(
                                InitialPartnerDraft(
                                    name = name,
                                    sharePercent = partnerShareInput.toDoubleOrNull() ?: 0.0,
                                    investmentAmount = partnerInvestInput.toDoubleOrNull() ?: 0.0,
                                    linkedTruckNumber = partnerTruckScope
                                )
                            )
                            partnerNameInput = ""
                            partnerShareInput = ""
                            partnerInvestInput = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Partner Jodein")
                }

                partnerDrafts.forEach { p ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${p.name} • ${InrFormatter.formatPercent(p.sharePercent)}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${p.linkedTruckNumber} • Invest: ${InrFormatter.format(p.investmentAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { partnerDrafts.remove(p) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove partner")
                            }
                        }
                    }
                }
            }

            // Submit CTA
            Button(
                onClick = {
                    val allTrucks = buildList {
                        addAll(trucks)
                        val pendingInput = truckInput.trim().uppercase()
                        if (pendingInput.length >= 3 && !contains(pendingInput)) add(pendingInput)
                    }
                    when {
                        firmName.isBlank() -> validationError = "Transport / Firm Name daalna zaroori hai."
                        allTrucks.isEmpty() -> validationError = "Kam se kam 1 Truck Number (e.g. RJ32GE9192) add karein."
                        else -> {
                            validationError = null
                            onCompleteSetup(
                                firmName.trim(),
                                ownerName.trim().ifBlank { defaultOwnerName },
                                allTrucks,
                                expenseItems.toList(),
                                staffDrafts.toList(),
                                partnerDrafts.toList()
                            )
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.heroStart,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("complete_owner_setup_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Saving Setup...")
                } else {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Setup Save Karein & Shuru Karein",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SetupSectionCard(
    stepLabel: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = CircleShape,
                    color = semantic.heroStart,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stepLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
fun StaffAccessGateScreen(
    state: SessionResolution,
    userEmail: String,
    onRefreshStatus: () -> Unit,
    onSwitchToOwnerSetup: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    val (icon, tint, title, subtitle, note) = when (state) {
        is SessionResolution.StaffPending -> Quint(
            Icons.Filled.HourglassTop,
            semantic.amberAccent,
            "Owner Approval Pending (Staff)",
            "Aapka Email ID (${state.access.firmName}) mein add ho chuka hai, par abhi Owner ke Approval ka intezaar hai.",
            state.access.statusNote
        )
        is SessionResolution.StaffDenied -> {
            val isBlocked = state.access.status == AccessStatus.BLOCKED
            Quint(
                Icons.Filled.Block,
                semantic.kharcha,
                if (isBlocked) "Staff Access Blocked by Owner" else "Staff Access Rejected by Owner",
                if (isBlocked) {
                    "Truck Owner (${state.access.firmName}) ne aapka Staff login access block kar diya hai."
                } else {
                    "Truck Owner (${state.access.firmName}) ne aapka Staff access reject kiya hai."
                },
                state.access.statusNote
            )
        }
        is SessionResolution.SupplierPending -> Quint(
            Icons.Filled.HourglassTop,
            semantic.amberAccent,
            "Owner Approval Pending (Supplier)",
            "Aapka Supplier Email ID (${state.access.firmName}) mein add ho chuka hai, par abhi Owner ke Approval ka intezaar hai.",
            state.access.statusNote
        )
        is SessionResolution.SupplierDenied -> {
            val isBlocked = state.access.status == AccessStatus.BLOCKED
            Quint(
                Icons.Filled.Block,
                semantic.kharcha,
                if (isBlocked) "Supplier Access Blocked" else "Supplier Access Rejected",
                if (isBlocked) {
                    "Truck Owner (${state.access.firmName}) ne aapka Supplier access block kar diya hai."
                } else {
                    "Truck Owner (${state.access.firmName}) ne aapka Supplier access reject kiya hai."
                },
                state.access.statusNote
            )
        }
        is SessionResolution.SupplierNotAdded -> Quint(
            Icons.Filled.Storefront,
            semantic.profit,
            "Supplier Approval Zaroori Hai",
            "Aapka Email ID abhi kisi Truck Owner ne Supplier list mein add nahi kiya hai. Neeche apna Email ID copy karke Truck Owner ko bhejein.",
            ""
        )
        else -> Quint(
            Icons.Filled.VerifiedUser,
            semantic.fastag,
            "Owner Approval Zaroori Hai",
            "Aapka Email ID abhi kisi Truck Owner ne Staff list mein add nahi kiya hai. Neeche apna Email ID copy karke apne Truck Owner ko bhejein.",
            ""
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 500.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tint.copy(alpha = 0.14f),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(34.dp))
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (note.isNotBlank()) {
                    Surface(
                        color = semantic.kharchaContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Owner Note: $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onKharchaContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Email copy card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aapka Verified Email ID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(userEmail, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(userEmail))
                                copied = true
                            },
                            modifier = Modifier.testTag("copy_staff_email_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Email ID")
                        }
                    }
                }
                if (copied) {
                    Text(
                        text = "Email ID copy ho gaya! Owner ko WhatsApp par bhej dein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.profit
                    )
                }

                Button(
                    onClick = onRefreshStatus,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("staff_refresh_status_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Approval Status Check Karein")
                }

                if (state is SessionResolution.StaffNotAdded || state is SessionResolution.SupplierNotAdded) {
                    OutlinedButton(
                        onClick = onSwitchToOwnerSetup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_owner_setup_button")
                    ) {
                        Text("Role Change Karein (Owner / Staff / Supplier)")
                    }
                }

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("staff_gate_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out / Dusra Email Login")
                }
            }
        }
    }
}

private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
