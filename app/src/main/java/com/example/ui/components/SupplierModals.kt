package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.SupplierAccess
import com.example.model.SupplierCategories
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryTypes
import com.example.model.Truck
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.util.ParchiPhotoHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditSupplierDialog(
    existingSupplier: SupplierAccess? = null,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        category: String,
        routeLocation: String,
        distanceKm: Double,
        tripDriverKharcha: Double,
        salaryDriverKharcha: Double,
        ratePerTon: Double,
        autoApprove: Boolean
    ) -> Unit
) {
    val isEdit = existingSupplier != null
    val semantic = LocalTruckSemanticColors.current

    var email by remember { mutableStateOf(existingSupplier?.email.orEmpty()) }
    var name by remember { mutableStateOf(existingSupplier?.supplierName.orEmpty()) }
    var category by remember {
        mutableStateOf(
            existingSupplier?.category?.takeIf { it in SupplierCategories.ALL }
                ?: SupplierCategories.LOADING_PARTY
        )
    }
    var routeLocation by remember { mutableStateOf(existingSupplier?.routeLocation.orEmpty()) }
    var distanceText by remember {
        mutableStateOf(
            existingSupplier?.distanceKm?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var tripKharchaText by remember {
        mutableStateOf(
            existingSupplier?.tripDriverKharcha?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var salaryKharchaText by remember {
        mutableStateOf(
            existingSupplier?.salaryDriverKharcha?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var ratePerTonText by remember {
        mutableStateOf(
            existingSupplier?.ratePerTon?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var autoApprove by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Supplier & Driver Kharcha" else "+ Add Supplier & Route Rate",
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
                            Text(
                                text = "Supplier Email ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(email, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Supplier Google Email ID *") },
                        placeholder = { Text("supplier@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("add_supplier_email_input")
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Supplier / Plant / Party Name *") },
                    placeholder = { Text("e.g. Neemrana Plant / Alwar Steel / Gurugram Hub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_supplier_name_input")
                )

                Text("Supplier Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SupplierCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                // Route & Distance-based Driver Kharcha Setup
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.amberContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "सप्लायर / दूरी अनुसार ड्राइवर खर्चा (Driver Kharcha Rate)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onAmberContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = routeLocation,
                                onValueChange = { routeLocation = it },
                                label = { Text("शहर / रूट (Location)") },
                                placeholder = { Text("Neemrana / Alwar") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f).testTag("supplier_route_location_input")
                            )
                            OutlinedTextField(
                                value = distanceText,
                                onValueChange = { distanceText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("दूरी (km)") },
                                placeholder = { Text("120") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.9f).testTag("supplier_distance_input")
                            )
                        }

                        OutlinedTextField(
                            value = tripKharchaText,
                            onValueChange = { tripKharchaText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("ट्रिप पर ड्राइवर खर्चा (₹) — Per Trip Rate") },
                            placeholder = { Text("जैसे: Neemrana 1200, Alwar 1200, Gurugram 2000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("supplier_trip_kharcha_input")
                        )

                        OutlinedTextField(
                            value = salaryKharchaText,
                            onValueChange = { salaryKharchaText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("सैलरी ड्राइवर का अतिरिक्त दूरी खर्चा (₹)") },
                            placeholder = { Text("मंथली सैलरी के साथ मिलने वाला खर्चा, जैसे: 400 / 700") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("supplier_salary_kharcha_input")
                        )

                        OutlinedTextField(
                            value = ratePerTonText,
                            onValueChange = { ratePerTonText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("माल का रेट प्रति टन (₹/टन — Optional)") },
                            placeholder = { Text("यदि इस पार्टी में माल टन में जाता है, जैसे: 850") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("supplier_rate_per_ton_input")
                        )

                        val previewTrip = tripKharchaText.toDoubleOrNull() ?: 0.0
                        val previewSal = salaryKharchaText.toDoubleOrNull() ?: 0.0
                        val previewTon = ratePerTonText.toDoubleOrNull() ?: 0.0
                        val locDisplay = routeLocation.trim().ifBlank { name.trim().ifBlank { "इस सप्लायर" } }
                        val distDisplay = distanceText.toDoubleOrNull()?.takeIf { it > 0.0 }?.let {
                            " (${if (it % 1.0 == 0.0) it.toLong() else it} km)"
                        }.orEmpty()
                        val tonDisplay = if (previewTon > 0.0) " • रेट: ${InrFormatter.format(previewTon)}/टन" else ""
                        Text(
                            text = "$locDisplay$distDisplay$tonDisplay • ट्रिप खर्चा ${InrFormatter.format(previewTrip)} • सैलरी खर्चा ${InrFormatter.format(previewSal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onAmberContainer
                        )
                    }
                }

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
                    val dist = distanceText.toDoubleOrNull() ?: 0.0
                    val tripAmt = tripKharchaText.toDoubleOrNull() ?: 0.0
                    val salAmt = salaryKharchaText.toDoubleOrNull() ?: 0.0
                    val tonRate = ratePerTonText.toDoubleOrNull() ?: 0.0
                    when {
                        !isEdit && !cleanEmail.contains("@") -> err = "Valid Email ID daalein"
                        name.isBlank() -> err = "Supplier / Party Name daalein"
                        dist < 0.0 || tripAmt < 0.0 || salAmt < 0.0 || tonRate < 0.0 -> err = "दूरी, रेट और खर्चा 0 या उससे ज़्यादा होना चाहिए"
                        else -> {
                            onSave(
                                cleanEmail,
                                name.trim(),
                                category,
                                routeLocation.trim(),
                                dist,
                                tripAmt,
                                salAmt,
                                tonRate,
                                autoApprove
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("add_supplier_confirm_button")
            ) { Text(if (isEdit) "Update Supplier" else "Save Supplier") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupplierHisabEntryDialog(
    trucks: List<Truck>,
    preselectedTruckId: String? = null,
    resubmitEntry: SupplierEntry? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        parchiBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current

    var selectedTruck by remember {
        val targetId = resubmitEntry?.truckId?.takeIf { it.isNotBlank() } ?: preselectedTruckId
        mutableStateOf(trucks.firstOrNull { it.id == targetId })
    }
    var entryType by remember {
        mutableStateOf(resubmitEntry?.entryType ?: SupplierEntryTypes.BILL)
    }
    var itemTitle by remember { mutableStateOf(resubmitEntry?.itemTitle.orEmpty()) }
    var amountText by remember {
        mutableStateOf(
            resubmitEntry?.amount?.takeIf { it > 0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var dateIso by remember {
        mutableStateOf(resubmitEntry?.dateIso?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso())
    }
    var billNumber by remember { mutableStateOf(resubmitEntry?.billNumber.orEmpty()) }
    var note by remember { mutableStateOf(resubmitEntry?.note.orEmpty()) }
    var parchiBase64 by remember { mutableStateOf(resubmitEntry?.parchiPhotoBase64.orEmpty()) }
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
                text = if (resubmitEntry != null) "Fix & Resubmit Hisab" else "+ Naya Hisab / Bill Daalein",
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
                if (resubmitEntry != null && resubmitEntry.rejectionReason.isNotBlank()) {
                    Surface(
                        color = semantic.kharchaContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Owner Rejection Reason: ${resubmitEntry.rejectionReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onKharchaContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
                }

                Text("Entry Type", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = entryType == SupplierEntryTypes.BILL,
                        onClick = { entryType = SupplierEntryTypes.BILL },
                        label = { Text("Bill / Udhaar") }
                    )
                    FilterChip(
                        selected = entryType == SupplierEntryTypes.PAYMENT,
                        onClick = { entryType = SupplierEntryTypes.PAYMENT },
                        label = { Text("Payment Received") }
                    )
                }

                Text("Truck Number (Gaadi)", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedTruck == null,
                        onClick = { selectedTruck = null },
                        label = { Text("Overall Fleet") }
                    )
                    trucks.forEach { truck ->
                        FilterChip(
                            selected = selectedTruck?.id == truck.id,
                            onClick = { selectedTruck = truck },
                            label = { Text(truck.truckNumber, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                if (entryType == SupplierEntryTypes.BILL) {
                    MaterialSelectorSection(
                        selectedMaterial = itemTitle,
                        onMaterialSelected = { mat ->
                            if (mat.isNotBlank()) itemTitle = mat
                        },
                        title = "सामान चुनें या नीचे लिखें (Dust / 20mm / Any)"
                    )
                }

                OutlinedTextField(
                    value = itemTitle,
                    onValueChange = { itemTitle = it },
                    label = { Text("Item / Saman / Hisab Detail *") },
                    placeholder = { Text("e.g. Nili Dust / Safed Dust / 20mm / 200L Diesel") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_entry_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount (₹) *") },
                    placeholder = { Text("e.g. 18500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("supplier_entry_amount_input")
                )

                DatePickerField(
                    label = "Date",
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                OutlinedTextField(
                    value = billNumber,
                    onValueChange = { billNumber = it },
                    label = { Text("Bill / Invoice No. (Optional)") },
                    placeholder = { Text("e.g. INV-402") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_entry_billno_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Remarks (Optional)") },
                    placeholder = { Text("e.g. Driver Ramesh ko diya / Cash slip") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_entry_note_input")
                )

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !photoBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("supplier_upload_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            photoBusy -> "Compressing Photo..."
                            parchiBase64.isNotBlank() -> "Change Bill / Parchi Photo"
                            else -> "Upload Bill / Parchi Photo (Optional)"
                        }
                    )
                }

                if (previewBitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Selected Bill photo preview",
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

                Text(
                    text = "Submit karne par ye hisab 'Pending' status mein Owner ko dikhega. Owner Approve, Edit ya Reject karega to aapko turant dikh jayega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    when {
                        itemTitle.trim().isBlank() -> errorText = "Item / Hisab detail daalein"
                        amount <= 0.0 -> errorText = "Valid amount (₹) daalein"
                        else -> {
                            onSubmit(
                                selectedTruck,
                                itemTitle.trim(),
                                entryType,
                                amount,
                                dateIso,
                                billNumber.trim(),
                                note.trim(),
                                parchiBase64
                            )
                            onDismiss()
                        }
                    }
                },
                enabled = !photoBusy,
                modifier = Modifier.testTag("supplier_entry_submit_button")
            ) {
                Text(if (resubmitEntry != null) "Resubmit Hisab" else "Owner Ko Bhejein")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerEditSupplierEntryDialog(
    entry: SupplierEntry,
    trucks: List<Truck>,
    onDismiss: () -> Unit,
    onSave: (
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        newAmount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        editNote: String,
        markApproved: Boolean
    ) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current

    var selectedTruck by remember { mutableStateOf(trucks.firstOrNull { it.id == entry.truckId }) }
    var entryType by remember { mutableStateOf(entry.entryType) }
    var itemTitle by remember { mutableStateOf(entry.itemTitle) }
    var amountText by remember {
        mutableStateOf(
            if (entry.amount % 1.0 == 0.0) entry.amount.toLong().toString() else entry.amount.toString()
        )
    }
    var dateIso by remember { mutableStateOf(entry.dateIso.ifBlank { DateUtils.todayIso() }) }
    var billNumber by remember { mutableStateOf(entry.billNumber) }
    var note by remember { mutableStateOf(entry.note) }
    var editNote by remember { mutableStateOf(entry.ownerEditNote) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Supplier Hisab", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.amberContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Supplier: ${entry.supplierName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onAmberContainer
                        )
                        Text(
                            text = "Original Submitted Amount: ${InrFormatter.format(entry.originalAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onAmberContainer
                        )
                    }
                }

                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
                }

                Text("Entry Type", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = entryType == SupplierEntryTypes.BILL,
                        onClick = { entryType = SupplierEntryTypes.BILL },
                        label = { Text("Bill / Udhaar") }
                    )
                    FilterChip(
                        selected = entryType == SupplierEntryTypes.PAYMENT,
                        onClick = { entryType = SupplierEntryTypes.PAYMENT },
                        label = { Text("Payment") }
                    )
                }

                Text("Truck Number (Gaadi)", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                    value = itemTitle,
                    onValueChange = { itemTitle = it },
                    label = { Text("Item / Detail *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_edit_supplier_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Corrected Amount (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("owner_edit_supplier_amount_input")
                )

                DatePickerField(
                    label = "Date",
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                OutlinedTextField(
                    value = billNumber,
                    onValueChange = { billNumber = it },
                    label = { Text("Bill / Invoice No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Entry Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editNote,
                    onValueChange = { editNote = it },
                    label = { Text("Owner Edit Reason / Note (Supplier ko dikhega)") },
                    placeholder = { Text("e.g. Rate kam kiya / 10L kam bhara tha") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("owner_edit_supplier_note_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            when {
                                itemTitle.trim().isBlank() -> errorText = "Item title daalein"
                                amt <= 0.0 -> errorText = "Valid amount (₹) daalein"
                                else -> {
                                    onSave(
                                        selectedTruck,
                                        itemTitle.trim(),
                                        entryType,
                                        amt,
                                        dateIso,
                                        billNumber.trim(),
                                        note.trim(),
                                        editNote.trim(),
                                        false
                                    )
                                    onDismiss()
                                }
                            }
                        },
                        border = BorderStroke(1.dp, semantic.fastag),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fastag),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("owner_save_edited_btn")
                    ) {
                        Text("Save as Edited", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            when {
                                itemTitle.trim().isBlank() -> errorText = "Item title daalein"
                                amt <= 0.0 -> errorText = "Valid amount (₹) daalein"
                                else -> {
                                    onSave(
                                        selectedTruck,
                                        itemTitle.trim(),
                                        entryType,
                                        amt,
                                        dateIso,
                                        billNumber.trim(),
                                        note.trim(),
                                        editNote.trim(),
                                        true
                                    )
                                    onDismiss()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("owner_edit_approve_btn")
                    ) {
                        Text("Edit & Approve", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
