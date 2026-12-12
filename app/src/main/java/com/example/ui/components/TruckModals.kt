package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.AccessStatus
import com.example.model.ApprovalStatus
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.CollectionTypes
import com.example.model.HandoverModes
import com.example.model.OwnerWithdrawal
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffDesignations
import com.example.model.SupplierEntry
import com.example.model.SupplierRoutePreset
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.WithdrawalCategories
import com.example.model.WithdrawalModes
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LivePhotoStampData
import com.example.util.LivePhotoStampHelper
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.ParchiPhotoHelper
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.launch

private fun createTempExpensePhotoUri(context: Context, prefix: String): Uri {
    val dir = File(context.cacheDir, "expense_photos").apply { mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun isDieselExpenseName(name: String): Boolean {
    val lower = name.trim().lowercase()
    return lower.contains("diesel") || lower.contains("डीजल") || lower.contains("डीज़ल")
}

private fun formatCleanDecimal(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) {
        value.roundToLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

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
    editingExpense: TruckExpense? = null,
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
        parchiBase64: String,
        meterPhotoBase64: String,
        odometerKm: Double,
        dieselLiters: Double,
        liveCameraCapture: Boolean,
        captureTimeText: String,
        captureLocation: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val existingExpense = editingExpense ?: resubmitExpense

    var selectedTruck by remember {
        mutableStateOf(
            trucks.firstOrNull { it.id == (existingExpense?.truckId ?: preselectedTruckId) }
                ?: trucks.firstOrNull()
        )
    }
    val initialSelectedName = existingExpense?.expenseName
        ?: initialExpenseName.ifBlank { expenseItems.firstOrNull().orEmpty() }
    var expenseName by remember { mutableStateOf(initialSelectedName) }
    var expenseCodeText by remember {
        mutableStateOf(
            ExpenseCodeHelper.codeForExpense(initialSelectedName, expenseItems)?.toString().orEmpty()
        )
    }
    var amountText by remember {
        val defaultAmt = editingExpense?.let {
            if (it.status == ApprovalStatus.APPROVED && it.approvedAmount > 0.0) it.approvedAmount else it.amount
        }?.takeIf { it > 0 }
            ?: resubmitExpense?.amount?.takeIf { it > 0 }
            ?: initialAmount?.takeIf { it > 0 }
        mutableStateOf(defaultAmt?.let { formatCleanDecimal(it) }.orEmpty())
    }
    var dateIso by remember { mutableStateOf(existingExpense?.dateIso?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso()) }
    var note by remember { mutableStateOf(existingExpense?.note?.ifBlank { initialNote } ?: initialNote) }
    var parchiBase64 by remember { mutableStateOf(existingExpense?.parchiPhotoBase64.orEmpty()) }
    var meterPhotoBase64 by remember { mutableStateOf(existingExpense?.meterPhotoBase64.orEmpty()) }
    var dieselLitersText by remember { mutableStateOf(existingExpense?.dieselLiters?.takeIf { it > 0.0 }?.let { formatCleanDecimal(it) }.orEmpty()) }
    var liveCameraCapture by remember { mutableStateOf(existingExpense?.liveCameraCapture ?: false) }
    var captureTimeText by remember { mutableStateOf(existingExpense?.captureTimeText.orEmpty()) }
    var captureLocation by remember { mutableStateOf(existingExpense?.captureLocation.orEmpty()) }
    var lastMeterStamp by remember { mutableStateOf<LivePhotoStampData?>(null) }
    var lastBillStamp by remember { mutableStateOf<LivePhotoStampData?>(null) }
    var askedLocationOnce by remember { mutableStateOf(false) }
    var photoBusy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var pendingCameraTarget by remember { mutableStateOf("BILL") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewZoomPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val previewBitmap = remember(parchiBase64) { ParchiPhotoHelper.decodeBase64ToImageBitmap(parchiBase64) }
    val meterPreviewBitmap = remember(meterPhotoBase64) { ParchiPhotoHelper.decodeBase64ToImageBitmap(meterPhotoBase64) }
    val parchiSizeKb = remember(parchiBase64) { ParchiPhotoHelper.formatSizeKb(parchiBase64) }
    val meterSizeKb = remember(meterPhotoBase64) { ParchiPhotoHelper.formatSizeKb(meterPhotoBase64) }
    val isDiesel = remember(expenseName) { isDieselExpenseName(expenseName) }

    // Live Camera Capture launcher — stamps real Date, Time & GPS Location onto photo
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val capturedUri = pendingCameraUri
        if (captured && capturedUri != null) {
            photoBusy = true
            errorText = null
            scope.launch {
                val stamp = LivePhotoStampHelper.captureStampData(context)
                val titleTag = if (pendingCameraTarget == "METER") {
                    "DIESEL PUMP METER"
                } else {
                    expenseName.ifBlank { "EXPENSE PROOF" }.uppercase()
                }
                val truckNum = selectedTruck?.truckNumber.orEmpty()
                ParchiPhotoHelper.compressUriWithLiveStampToBase64(
                    context = context,
                    uri = capturedUri,
                    titleTag = titleTag,
                    truckNumber = truckNum,
                    stamp = stamp
                ).fold(
                    onSuccess = { b64 ->
                        if (pendingCameraTarget == "METER") {
                            meterPhotoBase64 = b64
                            lastMeterStamp = stamp
                        } else {
                            parchiBase64 = b64
                            lastBillStamp = stamp
                        }
                        liveCameraCapture = true
                        captureTimeText = stamp.dateTimeText
                        captureLocation = stamp.fullSummaryLocation()
                    },
                    onFailure = { errorText = it.localizedMessage ?: "Live camera photo compress error" }
                )
                photoBusy = false
            }
        }
    }

    val cameraAndLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        askedLocationOnce = true
        val cameraGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (cameraGranted) {
            val uri = createTempExpensePhotoUri(context, if (pendingCameraTarget == "METER") "pump_meter" else "expense")
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            errorText = "लाइव फोटो खींचने के लिए Camera permission जरूरी है।"
        }
    }

    fun launchLiveCamera(target: String) {
        pendingCameraTarget = target
        errorText = null
        val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val locationGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (cameraGranted && (locationGranted || askedLocationOnce)) {
            val uri = createTempExpensePhotoUri(context, if (target == "METER") "pump_meter" else "expense")
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            val toRequest = buildList {
                if (!cameraGranted) add(Manifest.permission.CAMERA)
                if (!locationGranted) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }.toTypedArray()
            cameraAndLocationPermissionLauncher.launch(toRequest)
        }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoBusy = true
            errorText = null
            scope.launch {
                ParchiPhotoHelper.compressUriToBase64(context, uri).fold(
                    onSuccess = {
                        parchiBase64 = it
                        if (meterPhotoBase64.isBlank()) {
                            liveCameraCapture = false
                        }
                    },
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
                text = when {
                    editingExpense != null -> "खर्चा एडिट करें (Edit Expense)"
                    resubmitExpense != null -> strings.resubmitExpenseTitle
                    else -> strings.expenseEntryTitle
                },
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
                                text = "पार्टी / रूट रेट चुनें (ऑटो भरें)",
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
                                            note = "${route.supplierName}${if (route.routeLocation.isNotBlank()) " - ${route.routeLocation}" else ""}"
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

                // DEDICATED DIESEL METER (ODOMETER) LIVE CAMERA CAPTURE
                if (isDiesel) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semantic.amberContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, semantic.amberAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalGasStation,
                                    contentDescription = null,
                                    tint = semantic.onAmberContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "डीजल पंप ⛽ मीटर लाइव फोटो",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onAmberContainer
                                )
                            }
                            Text(
                                text = "डीजल पंप मशीन के मीटर की लाइव फोटो खींचें — Date, Time और GPS Location फोटो पर अपने-आप छप जाएगी।",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onAmberContainer.copy(alpha = 0.88f)
                            )

                            OutlinedTextField(
                                value = dieselLitersText,
                                onValueChange = { dieselLitersText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("डीजल (लीटर — Optional)") },
                                placeholder = { Text("e.g. 250") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("diesel_liters_input")
                            )

                            Button(
                                onClick = { launchLiveCamera("METER") },
                                enabled = !photoBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.amberAccent,
                                    contentColor = Color(0xFF0B1324)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("capture_diesel_meter_camera_button")
                            ) {
                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        photoBusy && pendingCameraTarget == "METER" -> "GPS + Time स्टैम्प लग रहा है..."
                                        meterPhotoBase64.isNotBlank() -> "पंप ⛽ मीटर फोटो दोबारा खींचें"
                                        else -> "पंप ⛽ मीटर लाइव फोटो खींचें"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            if (meterPreviewBitmap != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0B1324))
                                            .clickable {
                                                previewZoomPhoto = "पंप ⛽ मीटर फोटो" to meterPhotoBase64
                                            }
                                    ) {
                                        Image(
                                            bitmap = meterPreviewBitmap,
                                            contentDescription = "Diesel Pump Meter Live Photo Preview",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(175.dp)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = semantic.profit,
                                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                Text(
                                                    text = if (meterSizeKb.isNotBlank()) "LIVE • $meterSizeKb" else "LIVE PUMP • GPS+TIME",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.Black.copy(alpha = 0.68f),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                        ) {
                                            Text(
                                                text = "टैप कर बड़ा देखें",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                meterPhotoBase64 = ""
                                                lastMeterStamp = null
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove Pump Meter Photo", tint = Color.White)
                                        }
                                    }
                                    lastMeterStamp?.let { st ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "${st.dateTimeText} • ${st.locationLine}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onAmberContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // LIVE CAMERA & PHOTO PROOF FOR ALL EXPENSES (BILL / PARCHI)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isDiesel) "डीजल बिल / पर्ची फोटो (Time + GPS)" else "खर्चा लाइव फोटो (Date • Time • Location)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "लाइव कैमरा से खींची फोटो पर Date, Time और GPS Location अपने-आप छप जाएगी।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { launchLiveCamera("BILL") },
                                enabled = !photoBusy,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(48.dp)
                                    .testTag("capture_expense_live_camera_button")
                            ) {
                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (photoBusy && pendingCameraTarget == "BILL") "GPS+Time..." else "लाइव कैमरा फोटो",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !photoBusy,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(48.dp)
                                    .testTag("upload_parchi_photo_button")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("गैलरी", maxLines = 1)
                            }
                        }

                        if (previewBitmap != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF0B1324))
                                        .clickable {
                                            previewZoomPhoto = "$expenseName • बिल / पर्ची फोटो" to parchiBase64
                                        }
                                ) {
                                    Image(
                                        bitmap = previewBitmap,
                                        contentDescription = "Selected Expense photo preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(175.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (liveCameraCapture) semantic.profit else Color(0xFF1E3A8A),
                                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (liveCameraCapture) {
                                                Icon(Icons.Filled.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                            Text(
                                                text = buildString {
                                                    if (liveCameraCapture) append("LIVE • ")
                                                    append(parchiSizeKb.ifBlank { "KB में सेव" })
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.Black.copy(alpha = 0.68f),
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                    ) {
                                        Text(
                                            text = "टैप कर बड़ा देखें",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            parchiBase64 = ""
                                            lastBillStamp = null
                                            if (meterPhotoBase64.isBlank()) liveCameraCapture = false
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove Photo", tint = Color.White)
                                    }
                                }
                                lastBillStamp?.let { st ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "${st.dateTimeText} • ${st.locationLine}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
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
                    val odoKm = existingExpense?.odometerKm ?: 0.0
                    val liters = if (isDiesel) dieselLitersText.toDoubleOrNull() ?: 0.0 else 0.0
                    val meterPhoto = if (isDiesel) meterPhotoBase64 else ""
                    when {
                        truck == null -> errorText = "Truck select karein"
                        expenseName.isBlank() -> errorText = "Expense item select karein"
                        amount <= 0.0 -> errorText = "Valid amount (₹) daalein"
                        else -> {
                            val isLive = liveCameraCapture && (parchiBase64.isNotBlank() || meterPhoto.isNotBlank())
                            onSubmit(
                                truck,
                                expenseName,
                                amount,
                                dateIso,
                                note.trim(),
                                parchiBase64,
                                meterPhoto,
                                odoKm,
                                liters,
                                isLive,
                                if (isLive) captureTimeText else "",
                                if (isLive) captureLocation else ""
                            )
                            onDismiss()
                        }
                    }
                },
                enabled = !photoBusy,
                modifier = Modifier.testTag("submit_expense_confirm_button")
            ) {
                Text(
                    when {
                        editingExpense != null -> "खर्चा अपडेट करें"
                        resubmitExpense != null -> strings.fixAndResubmit
                        isOwner -> strings.saveExpense
                        else -> strings.submitForApproval
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    previewZoomPhoto?.let { (zoomTitle, zoomB64) ->
        ParchiPhotoViewerDialog(
            title = zoomTitle,
            base64Photo = zoomB64,
            onDismiss = { previewZoomPhoto = null }
        )
    }
}

@Composable
fun AddOrEditTruckDialog(
    existingTruck: Truck? = null,
    onDismiss: () -> Unit,
    onSave: (truckNumber: String, modelName: String, driverName: String, openingCapital: Double) -> Unit
) {
    var truckNumber by remember { mutableStateOf(existingTruck?.truckNumber.orEmpty()) }
    var modelName by remember { mutableStateOf(existingTruck?.modelName.orEmpty()) }
    var driverName by remember { mutableStateOf(existingTruck?.driverName.orEmpty()) }
    var capitalText by remember {
        mutableStateOf(
            existingTruck?.openingCapital?.takeIf { it > 0.0 }?.let { InrFormatter.formatCompact(it) }.orEmpty()
        )
    }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingTruck == null) "+ नई गाड़ी जोड़ें (Add Truck)" else "गाड़ी एडिट करें (Edit Truck)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = truckNumber,
                    onValueChange = { truckNumber = it.uppercase() },
                    label = { Text("गाड़ी नंबर (Truck Number) *") },
                    placeholder = { Text("e.g. RJ32GE9192") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_truck_number_input")
                )
                OutlinedTextField(
                    value = capitalText,
                    onValueChange = { capitalText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("गाड़ी शुरू करते समय पूंजी / Capital (₹)") },
                    placeholder = { Text("जैसे 100000 (वैकल्पिक)") },
                    supportingText = { Text("शुरुआती पूंजी + आया पैसा - खर्चा = बचा पैसा व प्रॉफिट/नुकसान") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_truck_capital_input")
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("मॉडल / प्रकार (Model - Optional)") },
                    placeholder = { Text("e.g. Tata 12 Tyre / Ashok Leyland") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("डिफ़ॉल्ट ड्राइवर नाम (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedCapital = capitalText.trim().toDoubleOrNull() ?: 0.0
                    if (truckNumber.trim().length < 3) {
                        err = "सही गाड़ी नंबर डालें (कम से कम 3 अक्षर)"
                    } else if (parsedCapital < 0.0) {
                        err = "पूंजी 0 या उससे ज्यादा डालें"
                    } else {
                        onSave(truckNumber.trim().uppercase(), modelName.trim(), driverName.trim(), parsedCapital)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("dialog_truck_save_button")
            ) { Text("सेव करें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}

@Composable
fun EditTruckCapitalDialog(
    trucks: List<Truck>,
    preselectedTruckId: String?,
    onDismiss: () -> Unit,
    onSaveCapital: (truck: Truck, openingCapital: Double) -> Unit
) {
    val initialTruck = remember(trucks, preselectedTruckId) {
        preselectedTruckId?.let { id -> trucks.firstOrNull { it.id == id } } ?: trucks.firstOrNull()
    }
    var selectedTruckId by remember { mutableStateOf(initialTruck?.id.orEmpty()) }
    val selectedTruck = trucks.firstOrNull { it.id == selectedTruckId } ?: initialTruck
    var capitalText by remember(selectedTruckId) {
        mutableStateOf(
            selectedTruck?.openingCapital?.takeIf { it > 0.0 }?.let { InrFormatter.formatCompact(it) }.orEmpty()
        )
    }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "गाड़ी शुरू करते समय पूंजी (Capital)",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "गाड़ी शुरू करते समय आपने जितनी पूंजी/कैश लगाई थी वह राशि डालें। कुल आया पैसा इसमें जुड़ेगा और खर्चा घटकर बचा पैसा व प्रॉफिट/नुकसान दिखेगा।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (trucks.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        trucks.forEach { t ->
                            FilterChip(
                                selected = t.id == selectedTruckId,
                                onClick = { selectedTruckId = t.id },
                                label = { Text(t.truckNumber) }
                            )
                        }
                    }
                } else if (selectedTruck != null) {
                    Text(
                        text = "गाड़ी: ${selectedTruck.truckNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = capitalText,
                    onValueChange = {
                        capitalText = it.filter { ch -> ch.isDigit() || ch == '.' }
                        err = null
                    },
                    label = { Text("शुरुआती पूंजी / Starting Capital (₹)") },
                    placeholder = { Text("जैसे 200000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("quick_capital_amount_input")
                )

                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedTruck
                    val parsed = capitalText.trim().ifBlank { "0" }.toDoubleOrNull()
                    if (target == null) {
                        err = "पहले कम से कम एक गाड़ी जोड़ें।"
                    } else if (parsed == null || parsed < 0.0) {
                        err = "सही पूंजी राशि डालें।"
                    } else {
                        onSaveCapital(target, parsed)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("quick_capital_save_button")
            ) {
                Text("पूंजी सेव करें", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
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
    savedParties: List<String> = emptyList(),
    staffList: List<StaffAccess> = emptyList(),
    allBhadaEntries: List<BhadaEntry> = emptyList(),
    allSupplierEntries: List<SupplierEntry> = emptyList(),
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
        autoAddDriverKharchaExpense: Boolean,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        materialType: String
    ) -> Unit,
    onSharePartyLedgerPdf: ((partyName: String, supplierId: String) -> Unit)? = null
) {
    val semantic = LocalTruckSemanticColors.current
    val approvedStaff = remember(staffList) {
        staffList.filter { it.status == AccessStatus.APPROVED }
    }
    var selectedTruck by remember {
        mutableStateOf(trucks.firstOrNull { it.id == preselectedTruckId } ?: trucks.firstOrNull())
    }
    var selectedSupplier by remember { mutableStateOf<SupplierRoutePreset?>(null) }
    var selectedSavedParty by remember { mutableStateOf<String?>(null) }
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
    var materialType by remember { mutableStateOf("") }
    var loadingLocation by remember { mutableStateOf("") }
    var unloadingLocation by remember { mutableStateOf("") }
    var routeNote by remember { mutableStateOf("") }
    var billingMode by remember { mutableStateOf(BhadaBillingModes.FIXED) }
    var weightTonsText by remember { mutableStateOf("") }
    var ratePerTonText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var collectionType by remember { mutableStateOf(CollectionTypes.NAGAD_CASH) }
    var driverPayMode by remember { mutableStateOf("CASH") } // "CASH" or "UPI" (PhonePe/UPI)
    var dateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var driverKharchaText by remember { mutableStateOf("") }
    var autoAddKharchaExpense by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    fun formatCleanNumber(value: Double): String = formatCleanDecimal(value)

    fun recalculatePerTonTotal(tonsStr: String, rateStr: String) {
        val tons = tonsStr.toDoubleOrNull() ?: 0.0
        val rate = rateStr.toDoubleOrNull() ?: 0.0
        if (tons > 0.0 && rate > 0.0) {
            amountText = formatCleanDecimal(tons * rate)
        }
    }

    fun hasDriverTripOnDate(driver: StaffAccess?, targetDateIso: String): Boolean {
        if (driver == null || targetDateIso.isBlank()) return false
        val key = driver.driverKey()
        val email = driver.email.trim().lowercase()
        return allBhadaEntries.any { b ->
            if (b.dateIso != targetDateIso) return@any false
            val drv = b.driverEmail.trim().lowercase()
            (drv.isNotBlank() && drv == key) ||
                (email.isNotBlank() && (drv == email || (drv.isBlank() && b.collectedByEmail.equals(email, ignoreCase = true))))
        }
    }

    fun applySuggestedDriverKharcha(
        route: SupplierRoutePreset?,
        driver: StaffAccess?,
        targetDateIso: String = dateIso
    ) {
        val salType = driver?.salaryType ?: SalaryTypes.MONTHLY
        val suggested = if (salType == SalaryTypes.PER_TRIP) {
            driver?.baseSalaryAmount?.takeIf { it > 0.0 }
                ?: route?.tripDriverKharcha?.takeIf { it > 0.0 }
                ?: 0.0
        } else {
            val tripComm = driver?.fixedTripCommission?.takeIf { it > 0.0 }
                ?: route?.salaryDriverKharcha?.takeIf { it > 0.0 }
                ?: 0.0
            val alreadyHasTrip = hasDriverTripOnDate(driver, targetDateIso)
            val khanaToday = if (alreadyHasTrip) 0.0 else (driver?.dailyFoodAllowance?.coerceAtLeast(0.0) ?: 0.0)
            tripComm + khanaToday
        }
        driverKharchaText = if (suggested > 0.0) formatCleanNumber(suggested) else ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isOwner) "+ Bhada / Trip & Driver Kharcha" else "माल खाली किया — भाड़ा एंट्री",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

                if (!isOwner && trucks.size == 1) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.fastagContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "गाड़ी नंबर: ${trucks.first().truckNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onFastagContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else {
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
                }

                // Party / Supplier Quick Selector (Saved Suppliers + Past Parties + Manual)
                Text(
                    text = "पार्टी / सप्लायर चुनें (Select Party)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedSupplier == null && selectedSavedParty == null,
                        onClick = {
                            selectedSupplier = null
                            selectedSavedParty = null
                            applySuggestedDriverKharcha(null, selectedDriver)
                        },
                        label = { Text("नई / Manual Party", style = MaterialTheme.typography.labelSmall) }
                    )
                    supplierRoutes.forEach { route ->
                        val loc = route.routeLocation.ifBlank { route.supplierName }
                        val tonRatePart = if (route.ratePerTon > 0.0) {
                            " • ₹${formatCleanNumber(route.ratePerTon)}/टन"
                        } else ""
                        FilterChip(
                            selected = selectedSupplier?.supplierId == route.supplierId,
                            onClick = {
                                selectedSupplier = route
                                selectedSavedParty = null
                                partyName = route.supplierName
                                if (route.routeLocation.isNotBlank()) {
                                    routeNote = route.routeLocation
                                }
                                if (route.ratePerTon > 0.0) {
                                    billingMode = BhadaBillingModes.PER_TON
                                    ratePerTonText = formatCleanNumber(route.ratePerTon)
                                    recalculatePerTonTotal(weightTonsText, ratePerTonText)
                                }
                                applySuggestedDriverKharcha(route, selectedDriver)
                            },
                            label = {
                                Text(
                                    text = "${route.supplierName}${if (loc != route.supplierName) " ($loc)" else ""}$tonRatePart",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.testTag("bhada_supplier_chip_${route.supplierId}")
                        )
                    }
                    savedParties.forEach { savedParty ->
                        FilterChip(
                            selected = selectedSavedParty.equals(savedParty, ignoreCase = true),
                            onClick = {
                                selectedSupplier = null
                                selectedSavedParty = savedParty
                                partyName = savedParty
                                applySuggestedDriverKharcha(null, selectedDriver)
                            },
                            label = {
                                Text(
                                    text = savedParty,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        )
                    }
                }

                // Driver Selector (works for BOTH email and no-email drivers!)
                if (isOwner && approvedStaff.isNotEmpty()) {
                    Text(
                        text = "ड्राइवर चुनें (कमीशन व खाना ऑटो हिसाब)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        approvedStaff.forEach { st ->
                            FilterChip(
                                selected = selectedDriver?.id == st.id,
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
                } else {
                    Text(
                        text = "भाड़ा कैसे मिला? (नकद / PhonePe) *",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = driverPayMode == "CASH",
                            onClick = { driverPayMode = "CASH" },
                            label = { Text("नकद (Cash)", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("driver_bhada_mode_cash")
                        )
                        FilterChip(
                            selected = driverPayMode == "UPI",
                            onClick = { driverPayMode = "UPI" },
                            label = { Text("PhonePe / UPI", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("driver_bhada_mode_phonepe")
                        )
                    }
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = {
                        partyName = it
                        if (selectedSavedParty != null && !it.equals(selectedSavedParty, ignoreCase = true)) {
                            selectedSavedParty = null
                        }
                    },
                    label = { Text("Party / Supplier / Trip Name *") },
                    placeholder = { Text("e.g. Neemrana Plant / AR TENDER") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bhada_party_input")
                )

                // Auto-show Party's Old Bills only for Owner (keep Driver screen focused & private)
                if (isOwner) {
                    PartyOldBillsAutoCard(
                        partyName = partyName,
                        supplierId = selectedSupplier?.supplierId.orEmpty(),
                        allBhadaEntries = allBhadaEntries,
                        allSupplierEntries = allSupplierEntries,
                        onApplyPreviousBill = { prevMat, prevRate, prevTons ->
                            if (prevMat.isNotBlank()) materialType = prevMat
                            if (prevRate > 0.0) {
                                billingMode = BhadaBillingModes.PER_TON
                                ratePerTonText = formatCleanNumber(prevRate)
                                if (weightTonsText.isBlank() && prevTons > 0.0) {
                                    weightTonsText = formatCleanNumber(prevTons)
                                }
                                recalculatePerTonTotal(weightTonsText, ratePerTonText)
                            }
                        },
                        onSharePartyLedgerPdf = onSharePartyLedgerPdf?.let { share ->
                            { share(partyName.trim(), selectedSupplier?.supplierId.orEmpty()) }
                        }
                    )
                }

                // Material / Saman Selector ("पार्टी के पास क्या सामान जा रहा है?")
                MaterialSelectorSection(
                    selectedMaterial = materialType,
                    onMaterialSelected = { materialType = it },
                    title = "पार्टी के पास क्या सामान जा रहा है? (Material / Saman)"
                )

                // Billing Mode Toggle: Fixed Bhada vs Per-Ton (माल टन में)
                Text(
                    text = "भाड़ा का हिसाब (Billing Mode)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = billingMode == BhadaBillingModes.FIXED,
                        onClick = { billingMode = BhadaBillingModes.FIXED },
                        label = { Text("फिक्स भाड़ा (Fixed)") },
                        modifier = Modifier.testTag("bhada_mode_fixed")
                    )
                    FilterChip(
                        selected = billingMode == BhadaBillingModes.PER_TON,
                        onClick = {
                            billingMode = BhadaBillingModes.PER_TON
                            if (ratePerTonText.isBlank() && (selectedSupplier?.ratePerTon ?: 0.0) > 0.0) {
                                ratePerTonText = formatCleanNumber(selectedSupplier!!.ratePerTon)
                            }
                            recalculatePerTonTotal(weightTonsText, ratePerTonText)
                        },
                        label = { Text("टन में (Per Ton)") },
                        modifier = Modifier.testTag("bhada_mode_per_ton")
                    )
                }

                if (billingMode == BhadaBillingModes.PER_TON) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.fastagContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "माल टन में — वज़न × रेट/टन से कुल भाड़ा ऑटो बनेगा",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = weightTonsText,
                                    onValueChange = { raw ->
                                        val clean = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                        weightTonsText = clean
                                        recalculatePerTonTotal(clean, ratePerTonText)
                                    },
                                    label = { Text("वज़न (टन) *") },
                                    placeholder = { Text("e.g. 24.5") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("bhada_weight_tons_input")
                                )
                                OutlinedTextField(
                                    value = ratePerTonText,
                                    onValueChange = { raw ->
                                        val clean = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                        ratePerTonText = clean
                                        recalculatePerTonTotal(weightTonsText, clean)
                                    },
                                    label = { Text("रेट / टन (₹) *") },
                                    placeholder = { Text("e.g. 900") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("bhada_rate_per_ton_input")
                                )
                            }
                            val w = weightTonsText.toDoubleOrNull() ?: 0.0
                            val r = ratePerTonText.toDoubleOrNull() ?: 0.0
                            if (w > 0.0 && r > 0.0) {
                                Text(
                                    text = "${formatCleanNumber(w)} टन × ${InrFormatter.format(r)}/टन = ${InrFormatter.format(w * r)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.profit
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(if (billingMode == BhadaBillingModes.PER_TON) "कुल भाड़ा (₹ — ऑटो/बदल सकते हैं) *" else "Bhada Amount (₹) *") },
                    placeholder = { Text("e.g. 28000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bhada_amount_input")
                )

                // Driver Trip Commission + Once-Per-Day Khana / Per-Trip All-Inclusive Box
                val activeDriver = if (isOwner) selectedDriver else currentStaffAccess
                val activeSalType = activeDriver?.salaryType ?: SalaryTypes.MONTHLY
                val alreadyHasTripToday = hasDriverTripOnDate(activeDriver, dateIso)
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
                            SalaryTypes.PER_TRIP -> {
                                val r = activeDriver?.baseSalaryAmount ?: 0.0
                                if (r > 0.0) "प्रति ट्रिप रेट: ${InrFormatter.format(r)} (रोटी + कमीशन सब शामिल)"
                                else "प्रति ट्रिप ड्राइवर रेट (रोटी + कमीशन सब इसी में शामिल)"
                            }
                            else -> {
                                val comm = activeDriver?.fixedTripCommission ?: 0.0
                                val khana = activeDriver?.dailyFoodAllowance ?: 0.0
                                when {
                                    comm > 0.0 && khana > 0.0 && alreadyHasTripToday ->
                                        "ट्रिप कमीशन ${InrFormatter.format(comm)} • आज का खाना पहले ट्रिप में जुड़ चुका (दिन में 1 बार)"
                                    comm > 0.0 && khana > 0.0 ->
                                        "ट्रिप कमीशन ${InrFormatter.format(comm)} + आज का खाना ${InrFormatter.format(khana)} (दिन में 1 बार)"
                                    comm > 0.0 ->
                                        "प्रति ट्रिप फिक्स कमीशन: ${InrFormatter.format(comm)} (हर ट्रिप पर)"
                                    khana > 0.0 && alreadyHasTripToday ->
                                        "आज का खाना पहले ट्रिप में जुड़ चुका है (दिन में 1 बार)"
                                    khana > 0.0 ->
                                        "आज का खाना / रोटी: ${InrFormatter.format(khana)} (दिन में 1 बार)"
                                    else -> "ड्राइवर ट्रिप कमीशन / भत्ता (Optional)"
                                }
                            }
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
                            label = {
                                Text(
                                    if (activeSalType == SalaryTypes.PER_TRIP) {
                                        "प्रति ट्रिप ड्राइवर भुगतान (₹ — रोटी+कमीशन सब)"
                                    } else {
                                        "इस ट्रिप का कमीशन / खाना (₹ — बदल सकते हैं)"
                                    }
                                )
                            },
                            placeholder = { Text("जैसे: 500 या 1500 (या 0)") },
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
                                                    "प्रति ट्रिप: ${InrFormatter.format(sup.tripDriverKharcha)}",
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
                                                    "कमीशन: ${InrFormatter.format(sup.salaryDriverKharcha)}",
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

                DatePickerField(
                    label = "Date",
                    dateIso = dateIso,
                    onDateSelected = { newDate ->
                        dateIso = newDate
                        applySuggestedDriverKharcha(selectedSupplier, activeDriver, newDate)
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = loadingLocation,
                        onValueChange = { loadingLocation = it },
                        label = { Text("लोडिंग स्थान") },
                        placeholder = { Text("क्रेशर / खदान") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bhada_loading_location_input")
                    )
                    OutlinedTextField(
                        value = unloadingLocation,
                        onValueChange = { unloadingLocation = it },
                        label = { Text("अनलोडिंग स्थान") },
                        placeholder = { Text("साइट / शहर") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bhada_unloading_location_input")
                    )
                }

                OutlinedTextField(
                    value = routeNote,
                    onValueChange = { routeNote = it },
                    label = { Text("रूट / पर्ची नोट (Optional)") },
                    placeholder = { Text("जैसे: Neemrana, Challan 42") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val truck = selectedTruck
                    val weightTons = if (billingMode == BhadaBillingModes.PER_TON) weightTonsText.toDoubleOrNull() ?: 0.0 else 0.0
                    val ratePerTon = if (billingMode == BhadaBillingModes.PER_TON) ratePerTonText.toDoubleOrNull() ?: 0.0 else 0.0
                    val computedPerTon = if (billingMode == BhadaBillingModes.PER_TON && weightTons > 0.0 && ratePerTon > 0.0) {
                        weightTons * ratePerTon
                    } else 0.0
                    val amount = (amountText.toDoubleOrNull() ?: 0.0).takeIf { it > 0.0 } ?: computedPerTon
                    val driverKharcha = driverKharchaText.toDoubleOrNull() ?: 0.0
                    val activeDriver = if (isOwner) selectedDriver else currentStaffAccess
                    when {
                        truck == null -> err = "Truck select karein"
                        partyName.isBlank() -> err = "Party / Trip name daalein"
                        billingMode == BhadaBillingModes.PER_TON && (weightTons <= 0.0 || ratePerTon <= 0.0) ->
                            err = "वज़न (टन) और रेट प्रति टन दोनों डालें"
                        amount <= 0.0 -> err = "Valid Bhada amount daalein"
                        driverKharcha < 0.0 -> err = "ड्राइवर खर्चा 0 या उससे ज़्यादा होना चाहिए"
                        else -> {
                            val baseEncoded = com.example.util.RouteLocationCodec.encode(
                                loadingLocation = loadingLocation,
                                unloadingLocation = unloadingLocation,
                                extraNote = routeNote
                            )
                            val finalRoute = if (isOwner) {
                                baseEncoded
                            } else {
                                com.example.util.DriverTruckCodec.tagBhadaPaymentMode(
                                    routeNote = baseEncoded,
                                    isPhonePeUpi = driverPayMode == "UPI"
                                )
                            }
                            onSubmit(
                                truck,
                                partyName.trim(),
                                finalRoute,
                                amount,
                                collectionType,
                                dateIso,
                                selectedSupplier?.supplierId.orEmpty(),
                                selectedSupplier?.supplierName.orEmpty(),
                                activeDriver?.driverKey().orEmpty(),
                                driverKharcha,
                                activeDriver?.salaryType ?: SalaryTypes.MONTHLY,
                                autoAddKharchaExpense && driverKharcha > 0.0,
                                billingMode,
                                weightTons,
                                ratePerTon,
                                materialType.trim()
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

@Composable
fun LogoutConfirmDialog(
    userEmail: String,
    onDismiss: () -> Unit,
    onConfirmLogout: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = semantic.kharcha
            )
        },
        title = {
            Text(
                text = "Logout करें?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "क्या आप इस अकाउंट से लॉगआउट करना चाहते हैं?",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (userEmail.isNotBlank()) {
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirmLogout()
                },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.kharcha, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_logout_button")
            ) {
                Text("Logout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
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
    val semantic = LocalTruckSemanticColors.current
    val bmp = remember(base64Photo) { ParchiPhotoHelper.decodeBase64ToImageBitmap(base64Photo) }
    val sizeKb = remember(base64Photo) { ParchiPhotoHelper.formatSizeKb(base64Photo) }
    var scale by remember(base64Photo) { mutableStateOf(1f) }
    var offset by remember(base64Photo) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .testTag("parchi_photo_viewer_dialog")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (sizeKb.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = semantic.profitContainer
                                ) {
                                    Text(
                                        text = sizeKb,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.onProfitContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (bmp != null) {
                                Text(
                                    text = "${bmp.width}×${bmp.height} • पिंच या डबल-टैप से ज़ूम करें",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_photo_viewer_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 280.dp, max = 560.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B1324))
                            .pointerInput(base64Photo) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.5f
                                        }
                                    }
                                )
                            }
                            .pointerInput(base64Photo) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    offset = if (newScale > 1.02f) {
                                        val maxPan = 420f * (newScale - 1f)
                                        Offset(
                                            x = (offset.x + pan.x).coerceIn(-maxPan, maxPan),
                                            y = (offset.y + pan.y).coerceIn(-maxPan, maxPan)
                                        )
                                    } else {
                                        Offset.Zero
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Bill Parchi Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 280.dp, max = 560.dp)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    }

                    // Bottom Zoom Controls (- / 100% Reset / +)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (scale - 0.5f).coerceAtLeast(1f)
                                scale = next
                                if (next <= 1.01f) offset = Offset.Zero
                            },
                            enabled = scale > 1.01f,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Filled.ZoomOut, contentDescription = "ज़ूम कम करें", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Text(
                                text = if (scale > 1.02f) "${(scale * 100).toInt()}% (रीसेट)" else "100% • ज़ूम करें",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { scale = (scale + 0.75f).coerceAtMost(4f) },
                            enabled = scale < 3.95f,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "ज़ूम बढ़ाएं", modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Text("फोटो लोड नहीं हो पाई।", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/**
 * Reusable clickable thumbnail tile showing the actual uploaded image + KB size pill.
 * Tapping opens full-screen zoomable ParchiPhotoViewerDialog.
 */
@Composable
fun UploadedPhotoPreviewTile(
    base64Photo: String,
    label: String,
    accentColor: Color = Color(0xFF1E3A8A),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bmp = remember(base64Photo) { ParchiPhotoHelper.decodeBase64ToImageBitmap(base64Photo) }
    val sizeKb = remember(base64Photo) { ParchiPhotoHelper.formatSizeKb(base64Photo) }
    if (bmp == null) return

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        color = Color(0xFF0B1324),
        modifier = modifier
            .width(126.dp)
            .height(84.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                bitmap = bmp,
                contentDescription = "$label ($sizeKb)",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(84.dp)
            )
            // Top-right KB badge
            if (sizeKb.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                ) {
                    Text(
                        text = sizeKb,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF6EE7B7),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            // Bottom label gradient overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditStaffDialog(
    existingStaff: StaffAccess? = null,
    trucks: List<Truck> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        designation: String,
        autoApprove: Boolean,
        salaryType: String,
        baseSalaryAmount: Double,
        commissionPercent: Double,
        fixedTripCommission: Double,
        dailyFoodAllowance: Double,
        defaultRouteKharcha: Double,
        salaryNote: String
    ) -> Unit
) {
    val isEdit = existingStaff != null
    val semantic = LocalTruckSemanticColors.current
    var email by remember { mutableStateOf(existingStaff?.email.orEmpty()) }
    var name by remember { mutableStateOf(existingStaff?.staffName.orEmpty()) }
    var designation by remember { mutableStateOf(existingStaff?.designation ?: StaffDesignations.DRIVER) }
    var assignedTruckNumber by remember {
        val existingTruck = com.example.util.DriverTruckCodec.extractAssignedTruckNumber(existingStaff?.salaryNote.orEmpty())
        val initialTruck = existingTruck.ifBlank {
            if (!isEdit && trucks.size == 1) trucks.first().truckNumber else ""
        }
        mutableStateOf(initialTruck)
    }
    var salaryType by remember {
        mutableStateOf(
            existingStaff?.salaryType?.takeIf { it in SalaryTypes.ALL } ?: SalaryTypes.MONTHLY
        )
    }
    var baseSalaryText by remember {
        mutableStateOf(
            existingStaff?.baseSalaryAmount?.takeIf { it > 0.0 }?.let { formatCleanDecimal(it) }.orEmpty()
        )
    }
    var fixedTripCommissionText by remember {
        mutableStateOf(
            existingStaff?.fixedTripCommission?.takeIf { it > 0.0 }?.let { formatCleanDecimal(it) }.orEmpty()
        )
    }
    var dailyFoodText by remember {
        mutableStateOf(
            existingStaff?.dailyFoodAllowance?.takeIf { it > 0.0 }?.let { formatCleanDecimal(it) }.orEmpty()
        )
    }
    var commissionPctText by remember {
        mutableStateOf(
            existingStaff?.commissionPercent?.takeIf { it > 0.0 }?.let { formatCleanDecimal(it) }.orEmpty()
        )
    }
    var salaryNote by remember {
        mutableStateOf(com.example.util.DriverTruckCodec.cleanDisplayNote(existingStaff?.salaryNote.orEmpty()))
    }
    var autoApprove by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "स्टाफ व सैलरी बदलें" else "+ नया स्टाफ / ड्राइवर जोड़ें",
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

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ड्राइवर / स्टाफ का नाम *") },
                    placeholder = { Text("जैसे: सुरेश ड्राइवर") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_staff_name_input")
                )

                if (isEdit) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("लॉगिन ईमेल (Optional)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = email.ifBlank { "बिना लॉगिन (सिर्फ मालिक हिसाब)" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Gmail ID (Optional — ज़रूरी नहीं)") },
                        placeholder = { Text("लॉगिन देना हो तभी डालें, वरना खाली छोड़ें") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("add_staff_email_input")
                    )
                }

                Text("पद (Role)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffDesignations.ALL.forEach { role ->
                        FilterChip(
                            selected = designation == role,
                            onClick = { designation = role },
                            label = { Text(role) }
                        )
                    }
                }

                if (designation == StaffDesignations.DRIVER && trucks.isNotEmpty()) {
                    Text(
                        text = "ड्राइवर की गाड़ी चुनें (Assigned Truck)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        trucks.forEach { t ->
                            FilterChip(
                                selected = assignedTruckNumber.equals(t.truckNumber, ignoreCase = true),
                                onClick = {
                                    assignedTruckNumber = if (assignedTruckNumber.equals(t.truckNumber, ignoreCase = true)) {
                                        ""
                                    } else {
                                        t.truckNumber
                                    }
                                },
                                label = { Text(t.truckNumber, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("assign_truck_chip_${t.truckNumber}")
                            )
                        }
                    }
                }

                // Salary Mode Selector: Monthly + Fixed Trip Commission + Daily Khana | Per Trip (All-Inclusive) | Commission
                Text(
                    text = "सैलरी का तरीका (Salary Plan)",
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

                when (salaryType) {
                    SalaryTypes.PER_TRIP -> {
                        OutlinedTextField(
                            value = baseSalaryText,
                            onValueChange = { baseSalaryText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("प्रति ट्रिप कुल रेट (₹ / ट्रिप) *") },
                            placeholder = { Text("जैसे: 1500 (रोटी + कमीशन सब शामिल)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_base_salary_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.amberContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "प्रति ट्रिप में रोटी/खाना और कमीशन सब कुछ इसी एक रेट में शामिल रहेगा।",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.onAmberContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    SalaryTypes.COMMISSION -> {
                        OutlinedTextField(
                            value = fixedTripCommissionText,
                            onValueChange = { fixedTripCommissionText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("प्रति ट्रिप फिक्स कमीशन (₹ / ट्रिप)") },
                            placeholder = { Text("जैसे: 500 (दिन में 2 ट्रिप = दोनों में)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_fixed_trip_commission_input")
                        )
                        OutlinedTextField(
                            value = dailyFoodText,
                            onValueChange = { dailyFoodText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("रोज़ का फिक्स खाना / रोटी (₹ / दिन — 1 बार/दिन)") },
                            placeholder = { Text("जैसे: 250 (2 ट्रिप पर भी दिन में 1 बार)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_daily_food_input")
                        )
                        OutlinedTextField(
                            value = commissionPctText,
                            onValueChange = { commissionPctText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("या भाड़ा पर % कमीशन (Optional)") },
                            placeholder = { Text("जैसे: 10") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_commission_input")
                        )
                        OutlinedTextField(
                            value = baseSalaryText,
                            onValueChange = { baseSalaryText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("फिक्स बेस सैलरी (₹ — Optional)") },
                            placeholder = { Text("जैसे: 0 या 5000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_base_salary_input")
                        )
                    }

                    else -> {
                        // MONTHLY: Monthly Salary + Fixed Per-Trip Commission (every trip) + Daily Fixed Khana (once/day)
                        OutlinedTextField(
                            value = baseSalaryText,
                            onValueChange = { baseSalaryText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("मासिक सैलरी (₹ / महीना)") },
                            placeholder = { Text("जैसे: 15000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_base_salary_input")
                        )
                        OutlinedTextField(
                            value = fixedTripCommissionText,
                            onValueChange = { fixedTripCommissionText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("प्रति ट्रिप फिक्स कमीशन (₹ / ट्रिप)") },
                            placeholder = { Text("जैसे: 500 (दिन के 2 ट्रिप = दोनों में मिलेगा)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_fixed_trip_commission_input")
                        )
                        OutlinedTextField(
                            value = dailyFoodText,
                            onValueChange = { dailyFoodText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("रोज़ का फिक्स खाना / रोटी (₹ / दिन)") },
                            placeholder = { Text("जैसे: 250 (2 ट्रिप हों तो भी दिन में 1 बार)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("staff_daily_food_input")
                        )
                    }
                }

                // Live Preview Box
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.profitContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val previewBase = baseSalaryText.toDoubleOrNull() ?: 0.0
                    val previewTripComm = if (salaryType != SalaryTypes.PER_TRIP) fixedTripCommissionText.toDoubleOrNull() ?: 0.0 else 0.0
                    val previewDailyFood = if (salaryType != SalaryTypes.PER_TRIP) dailyFoodText.toDoubleOrNull() ?: 0.0 else 0.0
                    val previewPctComm = if (salaryType == SalaryTypes.COMMISSION) commissionPctText.toDoubleOrNull() ?: 0.0 else 0.0
                    val summaryLine = buildString {
                        when (salaryType) {
                            SalaryTypes.PER_TRIP -> {
                                if (previewBase > 0.0) {
                                    append("प्रति ट्रिप: ${InrFormatter.format(previewBase)} (रोटी + कमीशन सब शामिल)")
                                } else {
                                    append("प्रति ट्रिप रेट डालें — रोटी व कमीशन सब इसी में शामिल रहेगा")
                                }
                            }
                            else -> {
                                val parts = buildList {
                                    if (previewBase > 0.0) {
                                        add("${InrFormatter.format(previewBase)}${if (salaryType == SalaryTypes.MONTHLY) "/महीना" else " बेस"}")
                                    }
                                    if (previewTripComm > 0.0) add("${InrFormatter.format(previewTripComm)}/ट्रिप कमीशन")
                                    if (previewDailyFood > 0.0) add("${InrFormatter.format(previewDailyFood)}/दिन खाना (1 बार)")
                                    if (previewPctComm > 0.0) add("${InrFormatter.formatPercent(previewPctComm)} कमीशन")
                                }
                                if (parts.isNotEmpty()) append(parts.joinToString(" + "))
                                else append("सैलरी, प्रति ट्रिप कमीशन व रोज़ का खाना सेट करें")
                            }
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
                    label = { Text("नोट (Optional)") },
                    placeholder = { Text("जैसे: हर महीने 5 तारीख को सैलरी") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("staff_salary_note_input")
                )

                if (!isEdit && email.trim().isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("लॉगिन तुरंत Approve करें", style = MaterialTheme.typography.bodySmall)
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
                    val fixedTripComm = if (salaryType != SalaryTypes.PER_TRIP) {
                        fixedTripCommissionText.toDoubleOrNull() ?: 0.0
                    } else 0.0
                    val dailyFood = if (salaryType != SalaryTypes.PER_TRIP) {
                        dailyFoodText.toDoubleOrNull() ?: 0.0
                    } else 0.0
                    val commPct = if (salaryType == SalaryTypes.COMMISSION) {
                        commissionPctText.toDoubleOrNull() ?: 0.0
                    } else 0.0
                    when {
                        name.isBlank() -> err = "कृपया स्टाफ / ड्राइवर का नाम लिखें"
                        !isEdit && cleanEmail.isNotBlank() && !cleanEmail.contains("@") ->
                            err = "सही Gmail ID डालें या खाली छोड़ दें"
                        baseAmt < 0.0 || fixedTripComm < 0.0 || dailyFood < 0.0 ->
                            err = "राशि 0 या उससे ज़्यादा होनी चाहिए"
                        commPct < 0.0 || commPct > 100.0 ->
                            err = "कमीशन % 0 से 100 के बीच होना चाहिए"
                        salaryType == SalaryTypes.COMMISSION && fixedTripComm <= 0.0 && commPct <= 0.0 && baseAmt <= 0.0 ->
                            err = "प्रति ट्रिप कमीशन (₹) या % कमीशन डालें"
                        else -> {
                            val encodedSalaryNote = if (designation == StaffDesignations.DRIVER) {
                                com.example.util.DriverTruckCodec.encode(assignedTruckNumber, salaryNote)
                            } else {
                                salaryNote.trim()
                            }
                            onSave(
                                cleanEmail,
                                name.trim(),
                                designation,
                                if (cleanEmail.isBlank()) true else autoApprove,
                                salaryType,
                                baseAmt,
                                commPct,
                                fixedTripComm,
                                dailyFood,
                                0.0,
                                encodedSalaryNote
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("add_staff_confirm_button")
            ) { Text(if (isEdit) "सैलरी अपडेट करें" else "स्टाफ सेव करें") }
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
