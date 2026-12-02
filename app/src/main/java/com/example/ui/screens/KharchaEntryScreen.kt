package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.PartnerKeys
import com.example.model.Vehicle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.viewmodel.TruckHisabUiData
import kotlin.math.roundToLong

fun categoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.DIESEL_FUEL -> Icons.Filled.LocalGasStation
    ExpenseCategory.FASTAG_RECHARGE -> Icons.Filled.AccountBalanceWallet
    ExpenseCategory.TOLL_FASTAG_CUT -> Icons.Filled.Toll
    ExpenseCategory.DRIVER_SALARY -> Icons.Filled.Payments
    ExpenseCategory.DRIVER_BHATTA -> Icons.Filled.Restaurant
    ExpenseCategory.LOADING_UNLOADING -> Icons.Filled.Inventory
    ExpenseCategory.RTO_POLICE_CHALLAN -> Icons.Filled.Gavel
    ExpenseCategory.REPAIRING_PARTS -> Icons.Filled.Build
    ExpenseCategory.TYRE_PUNCTURE -> Icons.Filled.DirectionsCar
    ExpenseCategory.ENGINE_OIL_SERVICING -> Icons.Filled.OilBarrel
    ExpenseCategory.GADI_KIST_EMI -> Icons.Filled.AccountBalance
    ExpenseCategory.OFFICE_DALALI_OTHER -> Icons.Filled.ReceiptLong
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KharchaEntryScreen(
    data: TruckHisabUiData,
    editingExpense: Expense?,
    prefillCategory: ExpenseCategory?,
    isSaving: Boolean,
    onSaveExpense: (
        vehicle: Vehicle,
        dateIso: String,
        category: ExpenseCategory,
        amount: Double,
        litres: Double?,
        paidBy: String,
        notes: String
    ) -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val fleet = data.fleet
    val vehicles = data.vehicles

    var selectedVehicleId by remember(editingExpense?.id, data.selectedVehicleId, vehicles) {
        mutableStateOf(
            editingExpense?.vehicleId
                ?: data.selectedVehicleId
                ?: vehicles.firstOrNull()?.id.orEmpty()
        )
    }
    var dateIso by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.dateIso?.takeIf { it.length == 10 } ?: DateUtils.todayIso())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var selectedCategory by remember(editingExpense?.id, prefillCategory) {
        mutableStateOf(
            when {
                editingExpense != null -> ExpenseCategory.fromLabel(editingExpense.category)
                prefillCategory != null -> prefillCategory
                else -> ExpenseCategory.DIESEL_FUEL
            }
        )
    }
    var amountText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.amount?.takeIf { it > 0 }?.roundToLong()?.toString() ?: "")
    }
    var litresText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.litres?.takeIf { it > 0 }?.let { InrFormatter.formatDecimal(it).replace(",", "") } ?: "")
    }
    var paidBy by remember(editingExpense?.id, prefillCategory) {
        mutableStateOf(
            editingExpense?.paidBy ?: when (prefillCategory) {
                ExpenseCategory.TOLL_FASTAG_CUT -> PartnerKeys.FASTAG_WALLET
                else -> data.currentPartnerSlot
            }
        )
    }
    var notes by remember(editingExpense?.id) { mutableStateOf(editingExpense?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val amountVal = amountText.toDoubleOrNull() ?: 0.0

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = DateUtils.isoToMillis(dateIso))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dateIso = DateUtils.millisToIso(it) }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (editingExpense == null) "Naya Kharcha Entry" else "Kharcha Edit Karein",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Added by ${data.currentPartnerName} • 12 Indian Transport Categories",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.kharcha
                )
            }
            if (editingExpense != null) {
                OutlinedButton(onClick = onCancelEdit) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel")
                }
            }
        }

        // Date & Vehicle Selector
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("expense_date_button")
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${DateUtils.formatIsoDisplay(dateIso)}", style = MaterialTheme.typography.titleSmall)
                }

                Text("Vehicle Number Chunein:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vehicles.forEach { vehicle ->
                        FilterChip(
                            selected = selectedVehicleId == vehicle.id,
                            onClick = { selectedVehicleId = vehicle.id },
                            leadingIcon = {
                                Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    vehicle.vehicleNumber,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        )
                    }
                }
            }
        }

        // Exact 12 Indian Transport Categories Selector
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Expense Category Chunein (12 Categories) *",
                    style = MaterialTheme.typography.titleSmall
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpenseCategory.entries.forEachIndexed { idx, cat ->
                        val isSelected = selectedCategory == cat
                        val accentColor = when (cat) {
                            ExpenseCategory.FASTAG_RECHARGE, ExpenseCategory.TOLL_FASTAG_CUT -> semantic.fastag
                            ExpenseCategory.DIESEL_FUEL -> semantic.amberAccent
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCategory = cat
                                    if (cat == ExpenseCategory.TOLL_FASTAG_CUT && editingExpense == null) {
                                        paidBy = PartnerKeys.FASTAG_WALLET
                                    } else if (cat == ExpenseCategory.FASTAG_RECHARGE && paidBy == PartnerKeys.FASTAG_WALLET) {
                                        paidBy = data.currentPartnerSlot
                                    }
                                }
                                .testTag("expense_cat_${idx + 1}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = cat.label,
                                    tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${idx + 1}. ${cat.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Amount, Diesel Litres (Conditional), Paid By & Notes
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                            validationError = null
                        }
                    },
                    label = { Text("Amount (₹) *") },
                    prefix = { Text("₹ ", fontFamily = JetBrainsMonoFamily) },
                    placeholder = { Text("5000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                // Show optional Litres input specifically for Diesel / Fuel
                if (selectedCategory == ExpenseCategory.DIESEL_FUEL) {
                    OutlinedTextField(
                        value = litresText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                litresText = input
                            }
                        },
                        label = { Text("Diesel Litres (Optional)") },
                        placeholder = { Text("e.g. 150.5") },
                        suffix = { Text("L") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_litres_input")
                    )
                }

                // Helpful FASTag status banner
                if (selectedCategory == ExpenseCategory.FASTAG_RECHARGE) {
                    Surface(
                        color = semantic.fastagContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Ye entry truck ke FASTag Wallet Balance mein add hogi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onFastagContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (selectedCategory == ExpenseCategory.TOLL_FASTAG_CUT) {
                    Surface(
                        color = semantic.fastagContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (paidBy == PartnerKeys.FASTAG_WALLET) {
                                "FASTag Wallet se deduct hoga (Dashboard FASTag Balance automatic update hoga)."
                            } else {
                                "Cash / Partner payment ke roop mein Total Kharcha mein judega."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onFastagContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Payment Kisne Kiya (Paid By) *:", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PartnerKeys.PAID_BY_OPTIONS.forEach { key ->
                        // Disallow paying FASTag Recharge from FASTag Wallet itself
                        val enabledOption = !(selectedCategory == ExpenseCategory.FASTAG_RECHARGE && key == PartnerKeys.FASTAG_WALLET)
                        val label = fleet?.displayNameForKey(key) ?: key
                        val selected = paidBy == key
                        FilterChip(
                            selected = selected,
                            enabled = enabledOption,
                            onClick = { paidBy = key },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (key == PartnerKeys.FASTAG_WALLET) Icons.Filled.AccountBalanceWallet else Icons.Filled.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (key == PartnerKeys.FASTAG_WALLET) semantic.fastag else MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Pump / Toll / Mechanic Name (Optional)") },
                    placeholder = { Text("e.g. HP Pump Kishangarh, 2 tyre puncture") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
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
                    color = semantic.onKharchaContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                val chosenVehicle = vehicles.firstOrNull { it.id == selectedVehicleId } ?: vehicles.firstOrNull()
                when {
                    chosenVehicle == null -> validationError = "Pehle ek Truck add karein."
                    amountVal <= 0.0 -> validationError = "Kharcha Amount ₹0 se zyada hona chahiye."
                    else -> {
                        validationError = null
                        onSaveExpense(
                            chosenVehicle,
                            dateIso,
                            selectedCategory,
                            amountVal,
                            if (selectedCategory == ExpenseCategory.DIESEL_FUEL) litresText.toDoubleOrNull() else null,
                            paidBy,
                            notes.trim()
                        )
                    }
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.kharcha,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("save_expense_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Save ho raha hai...")
            } else {
                Text(
                    text = if (editingExpense == null) {
                        "Kharcha Save Karein (${InrFormatter.format(amountVal)})"
                    } else {
                        "Kharcha Update Karein"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
