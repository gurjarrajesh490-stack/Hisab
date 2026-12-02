package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.PartnerKeys
import com.example.model.PaymentStatuses
import com.example.model.Trip
import com.example.model.Vehicle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.viewmodel.TruckHisabUiData
import kotlin.math.max
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripEntryScreen(
    data: TruckHisabUiData,
    editingTrip: Trip?,
    isSaving: Boolean,
    onSaveTrip: (
        vehicle: Vehicle,
        dateIso: String,
        partyName: String,
        fromLocation: String,
        toLocation: String,
        weightTons: Double,
        ratePerTon: Double,
        totalBhada: Double,
        advanceReceived: Double,
        balancePending: Double,
        paymentStatus: String,
        receivedBy: String,
        notes: String
    ) -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val fleet = data.fleet
    val vehicles = data.vehicles

    var selectedVehicleId by remember(editingTrip?.id, data.selectedVehicleId, vehicles) {
        mutableStateOf(
            editingTrip?.vehicleId
                ?: data.selectedVehicleId
                ?: vehicles.firstOrNull()?.id.orEmpty()
        )
    }
    var dateIso by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.dateIso?.takeIf { it.length == 10 } ?: DateUtils.todayIso())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var partyName by remember(editingTrip?.id) { mutableStateOf(editingTrip?.partyName ?: "") }
    var fromLocation by remember(editingTrip?.id) { mutableStateOf(editingTrip?.fromLocation ?: "") }
    var toLocation by remember(editingTrip?.id) { mutableStateOf(editingTrip?.toLocation ?: "") }
    var weightText by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.weightTons?.takeIf { it > 0 }?.let { InrFormatter.formatDecimal(it).replace(",", "") } ?: "")
    }
    var rateText by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.ratePerTon?.takeIf { it > 0 }?.let { InrFormatter.formatDecimal(it).replace(",", "") } ?: "")
    }
    var totalBhadaText by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.totalBhada?.takeIf { it > 0 }?.roundToLong()?.toString() ?: "")
    }
    var bhadaManuallyEdited by remember(editingTrip?.id) { mutableStateOf(editingTrip != null) }

    var advanceText by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.advanceReceived?.takeIf { it > 0 }?.roundToLong()?.toString() ?: "")
    }
    var paymentStatus by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.paymentStatus ?: PaymentStatuses.PENDING)
    }
    var receivedBy by remember(editingTrip?.id) {
        mutableStateOf(editingTrip?.receivedBy ?: data.currentPartnerSlot)
    }
    var notes by remember(editingTrip?.id) { mutableStateOf(editingTrip?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Auto-calculate Total Bhada = Weight * Rate per Ton unless manually overridden
    LaunchedEffect(weightText, rateText, bhadaManuallyEdited) {
        if (!bhadaManuallyEdited) {
            val w = weightText.toDoubleOrNull() ?: 0.0
            val r = rateText.toDoubleOrNull() ?: 0.0
            if (w > 0.0 && r > 0.0) {
                val computed = (w * r).roundToLong()
                totalBhadaText = computed.toString()
            }
        }
    }

    val totalBhadaVal = totalBhadaText.toDoubleOrNull() ?: 0.0
    val advanceVal = if (paymentStatus == PaymentStatuses.PAID) {
        totalBhadaVal
    } else {
        (advanceText.toDoubleOrNull() ?: 0.0).coerceAtMost(totalBhadaVal.coerceAtLeast(0.0))
    }
    val balancePendingVal = if (paymentStatus == PaymentStatuses.PAID) {
        0.0
    } else {
        max(0.0, totalBhadaVal - advanceVal)
    }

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
        // Screen Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (editingTrip == null) "Nayi Trip / Bhada Entry" else "Trip Edit Karein",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Added by ${data.currentPartnerName} • Live Sync",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.profit
                )
            }
            if (editingTrip != null) {
                OutlinedButton(onClick = onCancelEdit) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel")
                }
            }
        }

        // Date & Vehicle Card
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
                        .testTag("trip_date_button")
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
                        val isSelected = selectedVehicleId == vehicle.id
                        FilterChip(
                            selected = isSelected,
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

        // Party & Route Details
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
                    value = partyName,
                    onValueChange = { partyName = it; validationError = null },
                    label = { Text("Party / Transport Company Name *") },
                    placeholder = { Text("e.g. Shree Cement / Sharma Logistics") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_party_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = fromLocation,
                        onValueChange = { fromLocation = it; validationError = null },
                        label = { Text("From (Loading) *") },
                        placeholder = { Text("Jaipur") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trip_from_input")
                    )
                    OutlinedTextField(
                        value = toLocation,
                        onValueChange = { toLocation = it; validationError = null },
                        label = { Text("To (Unloading) *") },
                        placeholder = { Text("Ahmedabad") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trip_to_input")
                    )
                }

                // Weight & Rate per Ton
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                weightText = input
                                bhadaManuallyEdited = false
                            }
                        },
                        label = { Text("Weight (Tons)") },
                        placeholder = { Text("28.50") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trip_weight_input")
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                rateText = input
                                bhadaManuallyEdited = false
                            }
                        },
                        label = { Text("Rate / Ton (₹)") },
                        placeholder = { Text("1850") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trip_rate_input")
                    )
                }

                // Total Bhada (Auto-calculated, editable)
                OutlinedTextField(
                    value = totalBhadaText,
                    onValueChange = { input ->
                        if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            totalBhadaText = input
                            bhadaManuallyEdited = true
                            validationError = null
                        }
                    },
                    label = { Text("Total Bhada (₹) *") },
                    prefix = { Text("₹ ", fontFamily = JetBrainsMonoFamily) },
                    supportingText = { Text("Weight × Rate se auto-calculate hota hai (aap edit bhi kar sakte hain)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_total_bhada_input")
                )
            }
        }

        // Payment & Partner Collection Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Payment Status:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentStatuses.ALL.forEach { status ->
                        val selected = paymentStatus == status
                        FilterChip(
                            selected = selected,
                            onClick = {
                                paymentStatus = status
                                if (status == PaymentStatuses.PAID && totalBhadaVal > 0) {
                                    advanceText = totalBhadaVal.roundToLong().toString()
                                }
                            },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = {
                                Text(
                                    if (status == PaymentStatuses.PAID) "Paid (Poora Mila)" else "Pending (Baaki Hai)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (status == PaymentStatuses.PAID) semantic.profit else semantic.amberAccent,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("trip_status_${status.lowercase()}")
                        )
                    }
                }

                if (paymentStatus == PaymentStatuses.PENDING) {
                    OutlinedTextField(
                        value = advanceText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                advanceText = input
                            }
                        },
                        label = { Text("Advance Received (₹)") },
                        prefix = { Text("₹ ", fontFamily = JetBrainsMonoFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trip_advance_input")
                    )
                }

                // Live Balance Pending Summary Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (balancePendingVal > 0) semantic.amberContainer else semantic.profitContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Balance Pending (Baaki)",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (balancePendingVal > 0) semantic.onAmberContainer else semantic.onProfitContainer
                        )
                        Text(
                            text = InrFormatter.format(balancePendingVal),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (balancePendingVal > 0) semantic.onAmberContainer else semantic.onProfitContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("Payment Kisne Liya (Received By):", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PartnerKeys.RECEIVED_BY_OPTIONS.forEach { key ->
                        val label = fleet?.displayNameForKey(key) ?: key
                        val selected = receivedBy == key
                        FilterChip(
                            selected = selected,
                            onClick = { receivedBy = key },
                            leadingIcon = {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Bilty No. (Optional)") },
                    placeholder = { Text("e.g. Bilty #402, unloading slip received") },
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
                    partyName.isBlank() -> validationError = "Party Name daalna zaroori hai."
                    fromLocation.isBlank() || toLocation.isBlank() -> validationError = "From aur To location daalein."
                    totalBhadaVal <= 0.0 -> validationError = "Total Bhada ₹0 se zyada hona chahiye."
                    else -> {
                        validationError = null
                        onSaveTrip(
                            chosenVehicle,
                            dateIso,
                            partyName.trim(),
                            fromLocation.trim(),
                            toLocation.trim(),
                            weightText.toDoubleOrNull() ?: 0.0,
                            rateText.toDoubleOrNull() ?: 0.0,
                            totalBhadaVal,
                            advanceVal,
                            balancePendingVal,
                            paymentStatus,
                            receivedBy,
                            notes.trim()
                        )
                    }
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.profit,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("save_trip_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Save ho raha hai...")
            } else {
                Text(
                    text = if (editingTrip == null) "Trip Save Karein (${InrFormatter.format(totalBhadaVal)})" else "Trip Update Karein",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
