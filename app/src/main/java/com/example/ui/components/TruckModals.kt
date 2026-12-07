package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.AccessStatus
import com.example.model.CashHandover
import com.example.model.CollectionTypes
import com.example.model.HandoverModes
import com.example.model.OwnerWithdrawal
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffDesignations
import com.example.model.SupplierRoutePreset
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.WithdrawalCategories
import com.example.model.WithdrawalModes
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.ParchiPhotoHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = DateUtils.formatDisplayDate(dateIso),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick Date")
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
    )

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.isoToMillis(dateIso))
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateSelected(DateUtils.millisToIso(it)) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickExpenseEntryDialog(
    initialExpenseName: String,
    expenseItems: List<String>,
    trucks: List<Truck>,
    preselectedTruckId: String? = null,
    initialAmount: Double? = null,
    initialNote: String = "",
    resubmitExpense: TruckExpense? = null,
    supplierRoutes: List<SupplierRoutePreset> = emptyList(),
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        note: String,
        parchiBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    var selectedTruck by remember {
        mutableStateOf(
            trucks.firstOrNull { it.id == (resubmitExpense?.truckId ?: preselectedTruckId) }
                ?: trucks.firstOrNull()
        )
    }
    val initialSelectedName = resubmitExpense?.expenseName
        ?: initialExpenseName.ifBlank { expenseItems.firstOrNull().orEmpty() }
    var expenseName by remember { mutableStateOf(initialSelectedName) }
    var expenseCodeText by remember {
        mutableStateOf(
            ExpenseCodeHelper.codeForExpense(initialSelectedName, expenseItems)?.toString().orEmpty()
        )
    }
    var amountText by remember {
        val defaultAmt = resubmitExpense?.amount?.takeIf { it > 0 } ?: initialAmount?.takeIf { it > 0 }
        mutableStateOf(defaultAmt?.toLong()?.toString().orEmpty())
    }
    var dateIso by remember { mutableStateOf(resubmitExpense?.dateIso?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso()) }
    var note by remember { mutableStateOf(resubmitExpense?.note?.ifBlank { initialNote } ?: initialNote) }
    var parchiBase64 by remember { mutableStateOf(resubmitExpense?.parchiPhotoBase64.orEmpty()) }
    var photoBusy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(parchiBase64) { ParchiPhotoHelper.decodeBase64ToImageBitmap(parchiBase64) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoBusy = true
            errorText = null
            scope.launch {
                ParchiPhotoHelper.compressUriToBase64(context, uri).fold(
                    onSuccess = { parchiBase64 = it },
                    onFailure = { errorText = it.localizedMessage ?: "Photo upload error" }
                )
                photoBusy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (resubmitExpense != null) strings.resubmitExpenseTitle else strings.expenseEntryTitle,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (resubmitExpense != null && resubmitExpense.rejectionReason.isNotBlank()) {
                    Surface(
                        color = semantic.kharchaContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Owner Rejection Reason: ${resubmitExpense.rejectionReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onKharchaContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
                }

                // Expense Code Number Input (Driver types 1 -> Diesel, 2 -> Tyre)
                Text(strings.expenseItemLabel, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    value = expenseCodeText,
                    onValueChange = { raw ->
                        val clean = ExpenseCodeHelper.normalizeDigits(raw).take(3)
                        expenseCodeText = clean
                        ExpenseCodeHelper.findByCode(clean, expenseItems)?.let { (_, matchedName) ->
                            expenseName = matchedName
                            errorText = null
                        }
                    },
                    label = { Text(strings.expenseCodeLabel) },
                    placeholder = { Text(strings.expenseCodeHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_expense_code_input")
                )

                // Highlighted Selected Coded Expense Banner
                if (expenseName.isNotBlank()) {
                    val codedDisplay = ExpenseCodeHelper.formatExpenseWithCode(expenseName, expenseItems, language)
                    Surface(
                        color = semantic.profitContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${strings.selectedExpensePrefix} $codedDisplay",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onProfitContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(expenseItems) { idx, item ->
                        val code = idx + 1
                        val codedLabel = ExpenseCodeHelper.formatCodedLabel(code, item, language)
                        FilterChip(
                            selected = expenseName == item,
                            onClick = {
                                expenseName = item
                                expenseCodeText = code.toString()
                            },
                            label = {
                                Text(
                                    text = codedLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                // Truck selector
                Text(strings.truckNumberLabel, style = MaterialTheme.typography.labelMedium)
                if (trucks.isEmpty()) {
                    Text("Koi truck available nahi hai.", color = semantic.kharcha, style = MaterialTheme.typography.bodySmall)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        trucks.forEach { truck ->
                            FilterChip(
                                selected = selectedTruck?.id == truck.id,
                                onClick = { selectedTruck = truck },
                                label = { Text(truck.truckNumber, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }
                }

                // Supplier / Route Driver Kharcha Quick-Fill Chips (for Driver Bhatta / Driver Salary / Khuraki)
                val routesWithRates = remember(supplierRoutes) {
                    supplierRoutes.filter { it.tripDriverKharcha > 0.0 || it.salaryDriverKharcha > 0.0 }
                }
                val isDriverKharchaExpense = expenseName.equals("Driver Bhatta", ignoreCase = true) ||
                    expenseName.equals("Driver Salary", ignoreCase = true) ||
                    expenseName.equals("Khuraki", ignoreCase = true)
                if (isDriverKharchaExpense && routesWithRates.isNotEmpty()) {
                    var selectedQuickRoute by remember { mutableStateOf<SupplierRoutePreset?>(null) }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.amberContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "सप्लायर / रूट रेट चुनें (दूरी अनुसार ऑटो भरें)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onAmberContainer
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                routesWithRates.forEach { route ->
                                    val labelLoc = route.routeLocation.ifBlank { route.supplierName }
                                    val preferredAmt = if (expenseName.equals("Driver Salary", ignoreCase = true)) {
                                        route.tripDriverKharcha.takeIf { it > 0.0 } ?: route.salaryDriverKharcha
                                    } else {
                                        route.salaryDriverKharcha.takeIf { it > 0.0 } ?: route.tripDriverKharcha
                                    }
                                    FilterChip(
                                        selected = selectedQuickRoute?.supplierId == route.supplierId,
                                        onClick = {
                                            selectedQuickRoute = route
                                            if (preferredAmt > 0.0) {
                                                amountText = if (preferredAmt % 1.0 == 0.0) {
                                                    preferredAmt.toLong().toString()
                                                } else {
                                                    preferredAmt.toString()
                                                }
                                            }
                                            val distTag = if (route.distanceKm > 0.0) {
                                                " (${if (route.distanceKm % 1.0 == 0.0) route.distanceKm.toLong() else route.distanceKm} km)"
                                            } else ""
                                            note = "${route.supplierName}${if (route.routeLocation.isNotBlank()) " - ${route.routeLocation}" else ""}$distTag"
                                        },
                                        label = {
                                            Text(
                                                text = "$labelLoc • ${InrFormatter.format(preferredAmt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    )
                                }
                            }
                            selectedQuickRoute?.let { r ->
                                if (r.tripDriverKharcha > 0.0 && r.salaryDriverKharcha > 0.0) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = amountText.toDoubleOrNull() == r.tripDriverKharcha,
                                            onClick = {
                                                amountText = if (r.tripDriverKharcha % 1.0 == 0.0) {
                                                    r.tripDriverKharcha.toLong().toString()
                                                } else r.tripDriverKharcha.toString()
                                            },
                                            label = { Text("ट्रिप रेट: ${InrFormatter.format(r.tripDriverKharcha)}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = amountText.toDoubleOrNull() == r.salaryDriverKharcha,
                                            onClick = {
                                                amountText = if (r.salaryDriverKharcha % 1.0 == 0.0) {
                                                    r.salaryDriverKharcha.toLong().toString()
                                                } else r.salaryDriverKharcha.toString()
                                            },
                                            label = { Text("सैलरी खर्चा: ${InrFormatter.format(r.salaryDriverKharcha)}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(strings.amountInrLabel) },
                    placeholder = { Text("e.g. 4500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )

                DatePickerField(
                    label = strings.dateLabel,
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.noteLabel) },
                    placeholder = { Text("e.g. Jaipur-Delhi 50L diesel, Pump parchi #12") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("expense_note_input")
                )

                // Optional Bill / Parchi Photo Upload
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !photoBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("upload_parchi_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            photoBusy -> "Compressing Photo..."
                            parchiBase64.isNotBlank() -> strings.uploadParchiPhoto
                            else -> strings.uploadParchiPhoto
                        }
                    )
                }

                if (previewBitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Selected Parchi photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        IconButton(
                            onClick = { parchiBase64 = "" },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove Photo", tint = Color.White)
                        }
                    }
                }

                if (!isOwner) {
                    Text(
                        text = "Note: Ye entry 'Pending' status mein Owner ke approval ke liye jayegi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val truck = selectedTruck
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    when {
                        truck == null -> errorText = "Truck select karein"
                        expenseName.isBlank() -> errorText = "Expense item select karein"
                        amount <= 0.0 -> errorText = "Valid amount (₹) daalein"
                        else -> {
                            onSubmit(truck, expenseName, amount, dateIso, note.trim(), parchiBase64)
                            onDismiss()
                        }
                    }
                },
                enabled = !photoBusy,
                modifier = Modifier.testTag("submit_expense_confirm_button")
            ) {
                Text(if (resubmitExpense != null) strings.fixAndResubmit else if (isOwner) strings.saveExpense else strings.submitForApproval)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun AddOrEditTruckDialog(
    existingTruck: Truck? = null,
    onDismiss: () -> Unit,
    onSave: (truckNumber: String, modelName: String, driverName: String) -> Unit
) {
    var truckNumber by remember { mutableStateOf(existingTruck?.truckNumber.orEmpty()) }
    var modelName by remember { mutableStateOf(existingTruck?.modelName.orEmpty()) }
    var driverName by remember { mutableStateOf(existingTruck?.driverName.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingTruck == null) "+ Add Truck (Gaadi)" else "Edit Truck") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = truckNumber,
                    onValueChange = { truckNumber = it.uppercase() },
                    label = { Text("Truck Number *") },
                    placeholder = { Text("e.g. RJ32GE9192") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_truck_number_input")
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model / Type (Optional)") },
                    placeholder = { Text("e.g. Tata 12 Tyre / Ashok Leyland") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("Default Driver Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (truckNumber.trim().length < 3) {
                        err = "Valid truck number daalein"
                    } else {
                        onSave(truckNumber.trim().uppercase(), modelName.trim(), driverName.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("dialog_truck_save_button")
            ) { Text("Save Truck") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AddExpenseNameDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("+ Add Permanent Expense Name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Ye naam aapke Owner account par hamesha ke liye quick-tap list mein save ho jayega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Expense Name *") },
                    placeholder = { Text("e.g. Border Tax / AdBlue / Weighing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_expense_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotBlank()) {
                        onAdd(name.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("dialog_expense_name_save_button")
            ) { Text("Save Permanently") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddBhadaDialog(
    trucks: List<Truck>,
    preselectedTruckId: String? = null,
    supplierRoutes: List<SupplierRoutePreset> = emptyList(),
    staffList: List<StaffAccess> = emptyList(),
    currentStaffAccess: StaffAccess? = null,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        truck: Truck,
        partyName: String,
        routeNote: String,
        amount: Double,
        collectionType: String,
        dateIso: String,
        supplierId: String,
        supplierName: String,
        driverEmail: String,
        driverKharchaAmount: Double,
        driverSalaryType: String,
        autoAddDriverKharchaExpense: Boolean
    ) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val approvedStaff = remember(staffList) {
        staffList.filter { it.status == AccessStatus.APPROVED }
    }
    var selectedTruck by remember {
        mutableStateOf(trucks.firstOrNull { it.id == preselectedTruckId } ?: trucks.firstOrNull())
    }
    var selectedSupplier by remember { mutableStateOf<SupplierRoutePreset?>(null) }
    var selectedDriver by remember {
        val defaultDriver = if (!isOwner) {
            currentStaffAccess
        } else {
            val driverNameHint = (trucks.firstOrNull { it.id == preselectedTruckId } ?: trucks.firstOrNull())?.driverName.orEmpty()
            approvedStaff.firstOrNull {
                driverNameHint.isNotBlank() && it.staffName.equals(driverNameHint, ignoreCase = true)
            } ?: approvedStaff.firstOrNull()
        }
        mutableStateOf(defaultDriver)
    }
    var partyName by remember { mutableStateOf("") }
    var routeNote by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var collectionType by remember { mutableStateOf(CollectionTypes.NAGAD_CASH) }
    var dateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var driverKharchaText by remember { mutableStateOf("") }
    var autoAddKharchaExpense by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    fun formatCleanNumber(value: Double): String {
        if (value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
    }

    fun applySuggestedDriverKharcha(route: SupplierRoutePreset?, driver: StaffAccess?) {
        val salType = driver?.salaryType ?: SalaryTypes.MONTHLY
        val suggested = if (salType == SalaryTypes.PER_TRIP) {
            route?.tripDriverKharcha?.takeIf { it > 0.0 }
                ?: driver?.baseSalaryAmount?.takeIf { it > 0.0 }
                ?: 0.0
        } else {
            route?.salaryDriverKharcha?.takeIf { it > 0.0 }
                ?: driver?.defaultRouteKharcha?.takeIf { it > 0.0 }
                ?: route?.tripDriverKharcha?.takeIf { it > 0.0 }
                ?: 0.0
        }
        driverKharchaText = formatCleanNumber(suggested)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isOwner) "+ Bhada / Trip & Driver Kharcha" else "+ Nagad Bhada Liya (Cash)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

                Text("Truck Number (Gaadi) *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    trucks.forEach { t ->
                        FilterChip(
                            selected = selectedTruck?.id == t.id,
                            onClick = {
                                selectedTruck = t
                                if (isOwner && t.driverName.isNotBlank()) {
                                    val matched = approvedStaff.firstOrNull {
                                        it.staffName.equals(t.driverName, ignoreCase = true)
                                    }
                                    if (matched != null) {
                                        selectedDriver = matched
                                        applySuggestedDriverKharcha(selectedSupplier, matched)
                                    }
                                }
                            },
                            label = { Text(t.truckNumber, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                // Supplier / Route Quick Selector (auto-fills Party, Route, and Driver Kharcha)
                if (supplierRoutes.isNotEmpty()) {
                    Text(
                        text = "सप्लायर / रूट चुनें (ऑटो ड्राइवर खर्चा)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedSupplier == null,
                            onClick = {
                                selectedSupplier = null
                                applySuggestedDriverKharcha(null, selectedDriver)
                            },
                            label = { Text("Manual Party", style = MaterialTheme.typography.labelSmall) }
                        )
                        supplierRoutes.forEach { route ->
                            val loc = route.routeLocation.ifBlank { route.supplierName }
                            val distPart = if (route.distanceKm > 0.0) {
                                " (${if (route.distanceKm % 1.0 == 0.0) route.distanceKm.toLong() else route.distanceKm}km)"
                            } else ""
                            FilterChip(
                                selected = selectedSupplier?.supplierId == route.supplierId,
                                onClick = {
                                    selectedSupplier = route
                                    partyName = route.supplierName
                                    if (route.routeLocation.isNotBlank() || route.distanceKm > 0.0) {
                                        routeNote = buildString {
                                            if (route.routeLocation.isNotBlank()) append(route.routeLocation)
                                            if (route.distanceKm > 0.0) {
                                                if (isNotEmpty()) append(" • ")
                                                append("${if (route.distanceKm % 1.0 == 0.0) route.distanceKm.toLong() else route.distanceKm} km")
                                            }
                                        }
                                    }
                                    applySuggestedDriverKharcha(route, selectedDriver)
                                },
                                label = {
                                    Text(
                                        text = "$loc$distPart",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                modifier = Modifier.testTag("bhada_supplier_chip_${route.supplierId}")
                            )
                        }
                    }
                }

                // Driver Selector (for Owner to tie trip commission & salary-mode driver kharcha)
                if (isOwner && approvedStaff.isNotEmpty()) {
                    Text(
                        text = "ड्राइवर चुनें (सैलरी / कमीशन / ट्रिप खर्चा)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        approvedStaff.forEach { st ->
                            FilterChip(
                                selected = selectedDriver?.email.equals(st.email, ignoreCase = true),
                                onClick = {
                                    selectedDriver = st
                                    applySuggestedDriverKharcha(selectedSupplier, st)
                                },
                                label = {
                                    Text(
                                        text = "${st.staffName} (${SalaryTypes.shortLabel(st.salaryType)})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                if (isOwner) {
                    Text("Payment Type", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = collectionType == CollectionTypes.NAGAD_CASH,
                            onClick = { collectionType = CollectionTypes.NAGAD_CASH },
                            label = { Text("Nagad Cash") }
                        )
                        FilterChip(
                            selected = collectionType == CollectionTypes.BANK_CREDIT,
                            onClick = { collectionType = CollectionTypes.BANK_CREDIT },
                            label = { Text("Bank / Billing") }
                        )
                    }
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text("Party / Supplier / Trip Name *") },
                    placeholder = { Text("e.g. Neemrana Plant / Sharma Traders") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bhada_party_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Bhada Amount (₹) *") },
                    placeholder = { Text("e.g. 28000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bhada_amount_input")
                )

                // Supplier / Distance-based Driver Kharcha Box (editable up/down per distance)
                val activeDriver = if (isOwner) selectedDriver else currentStaffAccess
                val activeSalType = activeDriver?.salaryType ?: SalaryTypes.MONTHLY
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.profitContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modeHint = when (activeSalType) {
                            SalaryTypes.PER_TRIP -> "ट्रिप बेस ड्राइवर खर्चा (जैसे Neemrana 1200 / Gurugram 2000)"
                            SalaryTypes.COMMISSION -> "कमीशन ड्राइवर अतिरिक्त दूरी खर्चा (Optional)"
                            else -> "मंथली सैलरी ड्राइवर का अतिरिक्त दूरी खर्चा (Optional)"
                        }
                        Text(
                            text = modeHint,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onProfitContainer
                        )
                        OutlinedTextField(
                            value = driverKharchaText,
                            onValueChange = { driverKharchaText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("ड्राइवर ट्रिप / दूरी खर्चा (₹) — ऊपर-नीचे बदल सकते हैं") },
                            placeholder = { Text("जैसे: 1200 या 2000 (या 0)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("bhada_driver_kharcha_input")
                        )
                        selectedSupplier?.let { sup ->
                            if (sup.tripDriverKharcha > 0.0 || sup.salaryDriverKharcha > 0.0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (sup.tripDriverKharcha > 0.0) {
                                        FilterChip(
                                            selected = driverKharchaText.toDoubleOrNull() == sup.tripDriverKharcha,
                                            onClick = { driverKharchaText = formatCleanNumber(sup.tripDriverKharcha) },
                                            label = {
                                                Text(
                                                    "ट्रिप रेट: ${InrFormatter.format(sup.tripDriverKharcha)}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                    if (sup.salaryDriverKharcha > 0.0) {
                                        FilterChip(
                                            selected = driverKharchaText.toDoubleOrNull() == sup.salaryDriverKharcha,
                                            onClick = { driverKharchaText = formatCleanNumber(sup.salaryDriverKharcha) },
                                            label = {
                                                Text(
                                                    "सैलरी खर्चा: ${InrFormatter.format(sup.salaryDriverKharcha)}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        val kharchaAmt = driverKharchaText.toDoubleOrNull() ?: 0.0
                        if (kharchaAmt > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ऑटो Expense में जोड़ें (${if (activeSalType == SalaryTypes.PER_TRIP) "Driver Salary" else "Driver Bhatta"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onProfitContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoAddKharchaExpense,
                                    onCheckedChange = { autoAddKharchaExpense = it },
                                    modifier = Modifier.testTag("bhada_auto_kharcha_switch")
                                )
                            }
                        }
                    }
                }

                DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })

                OutlinedTextField(
                    value = routeNote,
                    onValueChange = { routeNote = it },
                    label = { Text("Route / Distance / Weight Note") },
                    placeholder = { Text("e.g. Neemrana 120km, 18 Ton Cement") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val truck = selectedTruck
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    val driverKharcha = driverKharchaText.toDoubleOrNull() ?: 0.0
                    val activeDriver = if (isOwner) selectedDriver else currentStaffAccess
                    when {
                        truck == null -> err = "Truck select karein"
                        partyName.isBlank() -> err = "Party / Trip name daalein"
                        amount <= 0.0 -> err = "Valid Bhada amount daalein"
                        driverKharcha < 0.0 -> err = "ड्राइवर खर्चा 0 या उससे ज़्यादा होना चाहिए"
                        else -> {
                            onSubmit(
                                truck,
                                partyName.trim(),
                                routeNote.trim(),
                                amount,
                                collectionType,
                                dateIso,
                                selectedSupplier?.supplierId.orEmpty(),
                                selectedSupplier?.supplierName.orEmpty(),
                                activeDriver?.email.orEmpty(),
                                driverKharcha,
                                activeDriver?.salaryType ?: SalaryTypes.MONTHLY,
                                autoAddKharchaExpense && driverKharcha > 0.0
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("bhada_save_button")
            ) { Text("Save Bhada") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashHandoverDialog(
    trucks: List<Truck>,
    preselectedTruckId: String? = null,
    resubmitHandover: CashHandover? = null,
    suggestedCashInHand: Double = 0.0,
    onDismiss: () -> Unit,
    onSubmit: (truck: Truck?, amount: Double, mode: String, dateIso: String, note: String) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var selectedTruck by remember {
        val targetId = resubmitHandover?.truckId?.takeIf { it.isNotBlank() } ?: preselectedTruckId
        mutableStateOf(trucks.firstOrNull { it.id == targetId })
    }
    var amountText by remember {
        mutableStateOf(
            resubmitHandover?.amount?.toLong()?.toString()
                ?: suggestedCashInHand.takeIf { it > 0 }?.toLong()?.toString().orEmpty()
        )
    }
    var mode by remember { mutableStateOf(resubmitHandover?.mode ?: HandoverModes.CASH) }
    var dateIso by remember { mutableStateOf(resubmitHandover?.dateIso?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso()) }
    var note by remember { mutableStateOf(resubmitHandover?.note.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (resubmitHandover != null) "Fix & Resubmit Cash Handover" else "Cash Handover to Owner",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (resubmitHandover != null && resubmitHandover.rejectionReason.isNotBlank()) {
                    Surface(
                        color = semantic.kharchaContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Owner Note: ${resubmitHandover.rejectionReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onKharchaContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (err != null) Text(err!!, color = semantic.kharcha, style = MaterialTheme.typography.bodySmall)

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Handover Amount (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("handover_amount_input")
                )

                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HandoverModes.ALL.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }

                DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })

                Text("Linked Truck (Optional)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedTruck == null,
                        onClick = { selectedTruck = null },
                        label = { Text("Overall Fleet") }
                    )
                    trucks.forEach { t ->
                        FilterChip(
                            selected = selectedTruck?.id == t.id,
                            onClick = { selectedTruck = t },
                            label = { Text(t.truckNumber) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / UPI Ref (Optional)") },
                    placeholder = { Text("e.g. Office mein cash diya / PhonePe Ref") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        err = "Valid handover amount daalein"
                    } else {
                        onSubmit(selectedTruck, amt, mode, dateIso, note.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("handover_submit_button")
            ) { Text(if (resubmitHandover != null) "Resubmit" else "Send for Verification") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ApproveExpenseDialog(
    expense: TruckExpense,
    onDismiss: () -> Unit,
    onConfirmApprove: (approvedAmount: Double) -> Unit
) {
    var amtText by remember { mutableStateOf(expense.amount.toLong().toString()) }
    var err by remember { mutableStateOf<String?>(null) }
    val semantic = LocalTruckSemanticColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Approve Kharcha", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${expense.truckNumber} • ${expense.expenseName}\nSubmitted by ${expense.submittedByName}: ${InrFormatter.format(expense.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (err != null) Text(err!!, color = semantic.kharcha, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amtText,
                    onValueChange = { amtText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Approved Amount (₹) — Edit if needed") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("approve_expense_amount_input")
                )
                Text(
                    "Approve hote hi ye entry staff edit ke liye lock ho jayegi aur truck profit + staff cash-in-hand update ho jayega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amtText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        err = "Valid amount daalein"
                    } else {
                        onConfirmApprove(amt)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_approve_expense_button")
            ) { Text("Approve Karein") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RejectReasonDialog(
    title: String,
    subtitle: String,
    confirmLabel: String = "Reject Karein",
    placeholder: String = "e.g. Parchi photo clear nahi hai / Galat amount",
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val semantic = LocalTruckSemanticColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Note") },
                    placeholder = { Text(placeholder) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(reason.trim())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.kharcha, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_reject_button")
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ParchiPhotoViewerDialog(
    title: String,
    base64Photo: String,
    onDismiss: () -> Unit
) {
    val bmp = remember(base64Photo) { ParchiPhotoHelper.decodeBase64ToImageBitmap(base64Photo) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Bill Parchi Photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 460.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("Photo load nahi ho payi.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditStaffDialog(
    existingStaff: StaffAccess? = null,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        designation: String,
        autoApprove: Boolean,
        salaryType: String,
        baseSalaryAmount: Double,
        commissionPercent: Double,
        defaultRouteKharcha: Double,
        salaryNote: String
    ) -> Unit
) {
    val isEdit = existingStaff != null
    val semantic = LocalTruckSemanticColors.current
    var email by remember { mutableStateOf(existingStaff?.email.orEmpty()) }
    var name by remember { mutableStateOf(existingStaff?.staffName.orEmpty()) }
    var designation by remember { mutableStateOf(existingStaff?.designation ?: StaffDesignations.DRIVER) }
    var salaryType by remember {
        mutableStateOf(
            existingStaff?.salaryType?.takeIf { it in SalaryTypes.ALL } ?: SalaryTypes.MONTHLY
        )
    }
    var baseSalaryText by remember {
        mutableStateOf(
            existingStaff?.baseSalaryAmount?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var commissionText by remember {
        mutableStateOf(
            existingStaff?.commissionPercent?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var defaultRouteKharchaText by remember {
        mutableStateOf(
            existingStaff?.defaultRouteKharcha?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var salaryNote by remember { mutableStateOf(existingStaff?.salaryNote.orEmpty()) }
    var autoApprove by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Staff & Salary (सैलरी बदलें)" else "+ Add Staff & Salary Plan",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                if (isEdit) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Staff Email ID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(email, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Staff Google Email ID *") },
                        placeholder = { Text("driver@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("add_staff_email_input")
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Staff Name *") },
                    placeholder = { Text("e.g. Suresh Driver") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_staff_name_input")
                )

                Text("Role (पद)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffDesignations.ALL.forEach { role ->
                        FilterChip(
                            selected = designation == role,
                            onClick = { designation = role },
                            label = { Text(role) }
                        )
                    }
                }

                // Salary Mode Selector: Monthly | Per Trip | Commission
                Text(
                    text = "Salary Type (सैलरी का तरीका)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SalaryTypes.ALL.forEach { type ->
                        FilterChip(
                            selected = salaryType == type,
                            onClick = { salaryType = type },
                            label = { Text(SalaryTypes.label(type)) },
                            modifier = Modifier.testTag("salary_type_chip_${type.lowercase()}")
                        )
                    }
                }

                val baseLabel = when (salaryType) {
                    SalaryTypes.PER_TRIP -> "Per Trip Rate (₹ / ट्रिप)"
                    SalaryTypes.COMMISSION -> "Fixed Base / Bhatta (₹ - Optional)"
                    else -> "Monthly Salary (₹ / महीना)"
                }
                val basePlaceholder = when (salaryType) {
                    SalaryTypes.PER_TRIP -> "e.g. 1500"
                    SalaryTypes.COMMISSION -> "e.g. 0 ya 5000"
                    else -> "e.g. 18000"
                }
                val commLabel = if (salaryType == SalaryTypes.COMMISSION) {
                    "Commission % (भाड़ा पर कमीशन %) *"
                } else {
                    "Extra Commission % (भाड़ा पर - Optional)"
                }

                if (salaryType == SalaryTypes.COMMISSION) {
                    OutlinedTextField(
                        value = commissionText,
                        onValueChange = { commissionText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(commLabel) },
                        placeholder = { Text("e.g. 10") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("staff_commission_input")
                    )
                    OutlinedTextField(
                        value = baseSalaryText,
                        onValueChange = { baseSalaryText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(baseLabel) },
                        placeholder = { Text(basePlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("staff_base_salary_input")
                    )
                } else {
                    OutlinedTextField(
                        value = baseSalaryText,
                        onValueChange = { baseSalaryText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(baseLabel) },
                        placeholder = { Text(basePlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("staff_base_salary_input")
                    )
                    OutlinedTextField(
                        value = commissionText,
                        onValueChange = { commissionText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(commLabel) },
                        placeholder = { Text("e.g. 5 (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("staff_commission_input")
                    )
                }

                if (salaryType != SalaryTypes.PER_TRIP) {
                    OutlinedTextField(
                        value = defaultRouteKharchaText,
                        onValueChange = { defaultRouteKharchaText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("सैलरी के साथ डिफ़ॉल्ट ट्रिप/दूरी खर्चा (₹ - Optional)") },
                        placeholder = { Text("जैसे: 400 (सप्लायर दूरी के अनुसार अलग भी सेट होगा)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("staff_route_kharcha_input")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.profitContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val previewBase = baseSalaryText.toDoubleOrNull() ?: 0.0
                    val previewComm = commissionText.toDoubleOrNull() ?: 0.0
                    val previewRouteKharcha = if (salaryType != SalaryTypes.PER_TRIP) {
                        defaultRouteKharchaText.toDoubleOrNull() ?: 0.0
                    } else 0.0
                    val summaryLine = buildString {
                        append(SalaryTypes.shortLabel(salaryType))
                        if (previewBase > 0.0) {
                            append(": ${InrFormatter.format(previewBase)}")
                            if (salaryType == SalaryTypes.MONTHLY) append("/महीना")
                            if (salaryType == SalaryTypes.PER_TRIP) append("/ट्रिप")
                        }
                        if (previewComm > 0.0) {
                            if (previewBase > 0.0) append(" + ") else append(": ")
                            append("${InrFormatter.formatPercent(previewComm)} कमीशन")
                        }
                        if (previewRouteKharcha > 0.0) {
                            if (previewBase > 0.0 || previewComm > 0.0) append(" + ") else append(": ")
                            append("${InrFormatter.format(previewRouteKharcha)}/ट्रिप खर्चा")
                        }
                        if (previewBase <= 0.0 && previewComm <= 0.0 && previewRouteKharcha <= 0.0) {
                            append(" — रेट या कमीशन % डालें (सप्लायर अनुसार भी ऑटो लगेगा)")
                        }
                    }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.onProfitContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = salaryNote,
                    onValueChange = { salaryNote = it },
                    label = { Text("Salary Note (Optional)") },
                    placeholder = { Text("e.g. हर महीने 5 तारीख / दूरी अनुसार खर्चा अलग") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("staff_salary_note_input")
                )

                if (!isEdit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Approve Immediately", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = autoApprove, onCheckedChange = { autoApprove = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanEmail = email.trim().lowercase()
                    val baseAmt = baseSalaryText.toDoubleOrNull() ?: 0.0
                    val commPct = commissionText.toDoubleOrNull() ?: 0.0
                    val routeKharcha = if (salaryType != SalaryTypes.PER_TRIP) {
                        defaultRouteKharchaText.toDoubleOrNull() ?: 0.0
                    } else 0.0
                    when {
                        !isEdit && !cleanEmail.contains("@") -> err = "Valid Email ID daalein"
                        name.isBlank() -> err = "Staff Name daalein"
                        baseAmt < 0.0 || routeKharcha < 0.0 -> err = "Salary aur kharcha 0 ya usse zyada hona chahiye"
                        commPct < 0.0 || commPct > 100.0 -> err = "Commission % 0 se 100 ke beech hona chahiye"
                        salaryType == SalaryTypes.COMMISSION && commPct <= 0.0 && baseAmt <= 0.0 ->
                            err = "Commission % daalein (e.g. 10)"
                        else -> {
                            onSave(
                                cleanEmail,
                                name.trim(),
                                designation,
                                autoApprove,
                                salaryType,
                                baseAmt,
                                commPct,
                                routeKharcha,
                                salaryNote.trim()
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("add_staff_confirm_button")
            ) { Text(if (isEdit) "Update Salary" else "Save Staff") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPartnerDialog(
    trucks: List<Truck>,
    onDismiss: () -> Unit,
    onAdd: (name: String, contact: String, truck: Truck?, sharePct: Double, invest: Double, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var selectedTruck by remember { mutableStateOf<Truck?>(null) }
    var shareText by remember { mutableStateOf("") }
    var investText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("+ Add Partner", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Partner Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_partner_name_input")
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("Phone / Email (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Linked Scope", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedTruck == null,
                        onClick = { selectedTruck = null },
                        label = { Text("Overall Fleet") }
                    )
                    trucks.forEach { t ->
                        FilterChip(
                            selected = selectedTruck?.id == t.id,
                            onClick = { selectedTruck = t },
                            label = { Text(t.truckNumber) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = shareText,
                        onValueChange = { shareText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Share %") },
                        placeholder = { Text("50") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = investText,
                        onValueChange = { investText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Investment (₹)") },
                        placeholder = { Text("500000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        err = "Partner Name daalein"
                    } else {
                        onAdd(
                            name.trim(),
                            contact.trim(),
                            selectedTruck,
                            shareText.toDoubleOrNull() ?: 0.0,
                            investText.toDoubleOrNull() ?: 0.0,
                            notes.trim()
                        )
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("add_partner_confirm_button")
            ) { Text("Save Partner") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditOwnerNikasiDialog(
    existingWithdrawal: OwnerWithdrawal? = null,
    onDismiss: () -> Unit,
    onSave: (amount: Double, dateIso: String, mode: String, category: String, note: String) -> Unit
) {
    val isEdit = existingWithdrawal != null
    var amountText by remember {
        mutableStateOf(
            existingWithdrawal?.amount?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var dateIso by remember {
        mutableStateOf(existingWithdrawal?.dateIso?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso())
    }
    var mode by remember { mutableStateOf(existingWithdrawal?.mode ?: WithdrawalModes.CASH) }
    var category by remember { mutableStateOf(existingWithdrawal?.category ?: WithdrawalCategories.OWNER_SALARY) }
    var note by remember { mutableStateOf(existingWithdrawal?.note.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Owner Salary / Nikasi" else "+ Owner Salary / Personal Nikasi",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Ye Truck Operating Expenses se alag record hota hai taaki gaadi ka profit sahi dikhe.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("nikasi_amount_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WithdrawalCategories.ALL.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                Text("Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WithdrawalModes.ALL.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    placeholder = { Text("e.g. Ghar kharch / Monthly salary") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        err = "Valid amount daalein"
                    } else {
                        onSave(amt, dateIso, mode, category, note.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("nikasi_confirm_button")
            ) { Text(if (isEdit) "Update Nikasi" else "Save Nikasi") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CustomDateRangeDialog(
    initialStartIso: String,
    initialEndIso: String,
    onDismiss: () -> Unit,
    onApply: (startIso: String, endIso: String) -> Unit
) {
    var startIso by remember { mutableStateOf(initialStartIso) }
    var endIso by remember { mutableStateOf(initialEndIso) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Date Range", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DatePickerField(label = "Start Date", dateIso = startIso, onDateSelected = { startIso = it })
                DatePickerField(label = "End Date", dateIso = endIso, onDateSelected = { endIso = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                onApply(startIso, endIso)
                onDismiss()
            }) { Text("Apply Filter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
