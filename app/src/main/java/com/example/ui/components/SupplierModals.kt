package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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

    val initialEmail = existingSupplier?.email.orEmpty().let { raw ->
        if (raw.endsWith("@party.truckhisab.app", ignoreCase = true)) "" else raw
    }
    var email by remember { mutableStateOf(initialEmail) }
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
    val existingRatePerTon = existingSupplier?.ratePerTon ?: 0.0
    var showDriverKharcha by remember {
        mutableStateOf(
            isEdit && (
                (existingSupplier?.distanceKm ?: 0.0) > 0.0 ||
                    (existingSupplier?.tripDriverKharcha ?: 0.0) > 0.0 ||
                    (existingSupplier?.salaryDriverKharcha ?: 0.0) > 0.0
                )
        )
    }
    var autoApprove by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "पार्टी एडिट करें (Edit Party)" else "+ नई पार्टी जोड़ें (Add Party)",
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

                // 1. Party Name FIRST & REQUIRED
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        err = null
                    },
                    label = { Text("पार्टी / सप्लायर का नाम *") },
                    placeholder = { Text("जैसे: नरेश मुसनौता / नरेन्द्र नीमराणा / राकेश") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_supplier_name_input")
                )

                // 2. City / Address (Optional)
                OutlinedTextField(
                    value = routeLocation,
                    onValueChange = { routeLocation = it },
                    label = { Text("शहर / पता (Optional)") },
                    placeholder = { Text("जैसे: पाटन / नीमराणा / अलवर") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_route_location_input")
                )

                // 3. Party Category
                Text("पार्टी प्रकार (Category)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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

                // 4. Optional Gmail (ONLY needed if the party will log in on their phone)
                if (isEdit) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "पार्टी Gmail ID (ऐप लॉगिन)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = email.ifBlank { "ऐप लॉगिन नहीं (बिना Gmail पार्टी)" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            err = null
                        },
                        label = { Text("पार्टी Gmail ID (Optional — सिर्फ लॉगिन के लिए)") },
                        placeholder = { Text("लॉगिन नहीं करते तो खाली छोड़ दें") },
                        supportingText = {
                            Text("यदि यह पार्टी ऐप में लॉगिन नहीं करती, तो Gmail डालना ज़रूरी नहीं है।")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("add_supplier_email_input")
                    )
                }

                // Helpful guidance: Orders / Item / Quantity / Rate / GST go inside the party
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "पार्टी सेव करने के बाद पार्टी पर टैप करके लोडिंग, अनलोडिंग, माल (Item), क्वांटिटी, रेट व GST के साथ ऑर्डर जोड़ें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Optional collapsible Driver Kharcha Rate (for routes with fixed driver bhatta)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ड्राइवर रूट खर्चा सेट करें (Optional)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = showDriverKharcha,
                        onCheckedChange = { showDriverKharcha = it }
                    )
                }

                if (showDriverKharcha) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.amberContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = tripKharchaText,
                                onValueChange = { tripKharchaText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("प्रति ट्रिप ड्राइवर रेट (₹ — रोटी+कमीशन सब)") },
                                placeholder = { Text("जैसे: 1200 / 2000") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("supplier_trip_kharcha_input")
                            )
                            OutlinedTextField(
                                value = salaryKharchaText,
                                onValueChange = { salaryKharchaText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("मासिक ड्राइवर अतिरिक्त कमीशन (₹ — Optional)") },
                                placeholder = { Text("जैसे: 400 / 500") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("supplier_salary_kharcha_input")
                            )
                        }
                    }
                }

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
                    val tripAmt = if (showDriverKharcha) tripKharchaText.toDoubleOrNull() ?: 0.0 else 0.0
                    val salAmt = if (showDriverKharcha) salaryKharchaText.toDoubleOrNull() ?: 0.0 else 0.0
                    when {
                        name.isBlank() -> err = "कृपया पार्टी का नाम लिखें"
                        !isEdit && cleanEmail.isNotBlank() && !cleanEmail.contains("@") ->
                            err = "सही Gmail ID डालें या खाली छोड़ दें"
                        tripAmt < 0.0 || salAmt < 0.0 ->
                            err = "खर्चा 0 या उससे ज़्यादा होना चाहिए"
                        else -> {
                            onSave(
                                cleanEmail,
                                name.trim(),
                                category,
                                routeLocation.trim(),
                                0.0,
                                tripAmt,
                                salAmt,
                                existingRatePerTon,
                                autoApprove
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("add_supplier_confirm_button")
            ) { Text(if (isEdit) "पार्टी अपडेट करें" else "पार्टी सेव करें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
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
    var showZoomPhoto by remember { mutableStateOf(false) }

    val previewBitmap = remember(parchiBase64) { ParchiPhotoHelper.decodeBase64ToImageBitmap(parchiBase64) }
    val photoSizeKb = remember(parchiBase64) { ParchiPhotoHelper.formatSizeKb(parchiBase64) }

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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0B1324))
                            .clickable { showZoomPhoto = true }
                    ) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Selected Bill photo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                        )
                        if (photoSizeKb.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = semantic.profit,
                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                            ) {
                                Text(
                                    text = "✓ $photoSizeKb",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

    if (showZoomPhoto && parchiBase64.isNotBlank()) {
        ParchiPhotoViewerDialog(
            title = itemTitle.ifBlank { "बिल / पर्ची फोटो" },
            base64Photo = parchiBase64,
            onDismiss = { showZoomPhoto = false }
        )
    }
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

/**
 * Simplified post-unloading dialog for Supplier / Party:
 * Enter in ONE step:
 *  - Truck (गाड़ी)
 *  - Optional Material & Weight × Rate / Total Bhada (कितना माल आया / भाड़ा)
 *  - Cash given to Driver (ड्राइवर को नकद दिया ₹)
 *  - PhonePe paid (PhonePe डाला ₹)
 * Shows live auto-match total (माल राशि vs नकद + PhonePe = कुल जमा & बाकी).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupplierUnloadPaymentDialog(
    trucks: List<Truck>,
    defaultRouteLocation: String = "",
    defaultRatePerTon: Double = 0.0,
    onDismiss: () -> Unit,
    onSubmit: (
        truck: Truck?,
        materialTitle: String,
        loadingLocation: String,
        unloadingLocation: String,
        billAmount: Double,
        cashToDriverAmount: Double,
        phonePeAmount: Double,
        dateIso: String,
        billNumber: String,
        note: String,
        parchiBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current

    var selectedTruck by remember { mutableStateOf(trucks.firstOrNull()) }
    var materialTitle by remember { mutableStateOf("") }
    var loadingLocation by remember { mutableStateOf("") }
    var unloadingLocation by remember { mutableStateOf(defaultRouteLocation) }
    var weightTonsText by remember { mutableStateOf("") }
    var ratePerTonText by remember {
        mutableStateOf(
            defaultRatePerTon.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var billAmountText by remember { mutableStateOf("") }
    var cashToDriverText by remember { mutableStateOf("") }
    var phonePeText by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var billNumber by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var parchiBase64 by remember { mutableStateOf("") }
    var photoBusy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(parchiBase64) { ParchiPhotoHelper.decodeBase64ToImageBitmap(parchiBase64) }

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

    fun recalcBill(wStr: String, rStr: String) {
        val w = wStr.toDoubleOrNull() ?: 0.0
        val r = rStr.toDoubleOrNull() ?: 0.0
        if (w > 0.0 && r > 0.0) {
            val total = kotlin.math.round(w * r)
            billAmountText = total.toLong().toString()
        }
    }

    val billAmt = billAmountText.toDoubleOrNull() ?: 0.0
    val cashAmt = cashToDriverText.toDoubleOrNull() ?: 0.0
    val phonePeAmt = phonePeText.toDoubleOrNull() ?: 0.0
    val totalJama = cashAmt + phonePeAmt
    val diffBalance = billAmt - totalJama

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "माल खाली / जमा एंट्री",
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
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
                }

                if (trucks.isNotEmpty()) {
                    Text("गाड़ी चुनें (Truck)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        trucks.forEach { t ->
                            FilterChip(
                                selected = selectedTruck?.id == t.id,
                                onClick = { selectedTruck = t },
                                label = { Text(t.truckNumber, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }
                }

                DatePickerField(
                    label = "दिनांक (Date)",
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                // Dual Payment Section: Cash (नकद) + PhonePe — ALWAYS prominent!
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.profitContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "जमा विवरण — ड्राइवर को नकद व PhonePe",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onProfitContainer
                        )
                        OutlinedTextField(
                            value = cashToDriverText,
                            onValueChange = { cashToDriverText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Cash (नकद) — ड्राइवर को दिया (₹)") },
                            placeholder = { Text("जैसे: 16500") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_cash_to_driver_input")
                        )
                        OutlinedTextField(
                            value = phonePeText,
                            onValueChange = { phonePeText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("PhonePe / UPI डाला (₹)") },
                            placeholder = { Text("जैसे: 7000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_phonepe_input")
                        )
                    }
                }

                // Optional Material / Bhada Section
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "माल खाली विवरण (यदि बिल भी डालना हो — वैकल्पिक)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        MaterialSelectorSection(
                            selectedMaterial = materialTitle,
                            onMaterialSelected = { if (it.isNotBlank()) materialTitle = it },
                            title = "क्या माल आया? (Dust / 20mm / Any)"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = weightTonsText,
                                onValueChange = { raw ->
                                    val c = raw.filter { it.isDigit() || it == '.' }
                                    weightTonsText = c
                                    recalcBill(c, ratePerTonText)
                                },
                                label = { Text("वजन (टन)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = ratePerTonText,
                                onValueChange = { raw ->
                                    val c = raw.filter { it.isDigit() || it == '.' }
                                    ratePerTonText = c
                                    recalcBill(weightTonsText, c)
                                },
                                label = { Text("भाव (₹/टन)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = billAmountText,
                            onValueChange = { billAmountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("कुल माल / भाड़ा राशि (₹) — Optional") },
                            placeholder = { Text("यदि सिर्फ जमा डालना है तो खाली छोड़ें") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_unload_bill_amount_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = loadingLocation,
                                onValueChange = { loadingLocation = it },
                                label = { Text("लोडिंग स्थान") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = unloadingLocation,
                                onValueChange = { unloadingLocation = it },
                                label = { Text("अनलोडिंग स्थान") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Live Match Preview
                if (billAmt > 0.0 || totalJama > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.fastagContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "लाइव मिलान: Cash ${InrFormatter.format(cashAmt)} + PhonePe ${InrFormatter.format(phonePeAmt)} = कुल जमा ${InrFormatter.format(totalJama)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer
                            )
                            if (billAmt > 0.0) {
                                Text(
                                    text = if (diffBalance >= 0.0) {
                                        "माल राशि ${InrFormatter.format(billAmt)} − जमा ${InrFormatter.format(totalJama)} = बाकी ${InrFormatter.format(diffBalance)}"
                                    } else {
                                        "एडवांस जमा: ${InrFormatter.format(-diffBalance)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onFastagContainer
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = billNumber,
                    onValueChange = { billNumber = it },
                    label = { Text("पर्ची / बिल नंबर (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("नोट (Optional)") },
                    placeholder = { Text("जैसे: ड्राइवर को नकद दिया / PhonePe Ref") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !photoBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("supplier_unload_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            photoBusy -> "फोटो तैयार हो रही है..."
                            parchiBase64.isNotBlank() -> "पर्ची फोटो बदलें"
                            else -> "पर्ची / स्क्रीनशॉट फोटो जोड़ें (Optional)"
                        }
                    )
                }

                if (previewBitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Bill photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bAmt = billAmountText.toDoubleOrNull() ?: 0.0
                    val cAmt = cashToDriverText.toDoubleOrNull() ?: 0.0
                    val pAmt = phonePeText.toDoubleOrNull() ?: 0.0
                    if (bAmt <= 0.0 && cAmt <= 0.0 && pAmt <= 0.0) {
                        errorText = "नकद (Cash), PhonePe या माल राशि में से कम से कम एक डालें"
                    } else {
                        val wtPart = if (weightTonsText.isNotBlank() && ratePerTonText.isNotBlank()) {
                            " (${weightTonsText} टन × ₹${ratePerTonText})"
                        } else ""
                        val finalNote = (note.trim() + wtPart).trim()
                        onSubmit(
                            selectedTruck,
                            materialTitle.trim().ifBlank { "माल अनलोडिंग" },
                            loadingLocation.trim(),
                            unloadingLocation.trim(),
                            bAmt,
                            cAmt,
                            pAmt,
                            dateIso,
                            billNumber.trim(),
                            finalNote,
                            parchiBase64
                        )
                        onDismiss()
                    }
                },
                enabled = !photoBusy,
                modifier = Modifier.testTag("supplier_unload_submit_button")
            ) {
                Text("सेव व मालिक को भेजें")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

