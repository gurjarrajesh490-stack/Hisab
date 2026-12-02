package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Fleet
import com.example.model.Vehicle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils

@Composable
fun AddOrEditTruckDialog(
    existingVehicle: Vehicle? = null,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (vehicleNumber: String, modelName: String, driverName: String) -> Unit
) {
    var truckNumber by remember(existingVehicle) { mutableStateOf(existingVehicle?.vehicleNumber ?: "") }
    var modelName by remember(existingVehicle) { mutableStateOf(existingVehicle?.modelName ?: "") }
    var driverName by remember(existingVehicle) { mutableStateOf(existingVehicle?.driverName ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.LocalShipping, contentDescription = null) },
        title = {
            Text(
                text = if (existingVehicle == null) "Naya Truck Add Karein" else "Truck Details Edit Karein",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = truckNumber,
                    onValueChange = {
                        truckNumber = it.uppercase()
                        errorText = null
                    },
                    label = { Text("Vehicle Number (e.g. RJ-14-GT-4521) *") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("truck_number_input")
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Truck Model / Tyre (Optional)") },
                    placeholder = { Text("e.g. Tata 12-Tyre / Ashok Leyland") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("Driver Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = truckNumber.trim()
                    if (cleaned.length < 3) {
                        errorText = "Kam se kam 3 akshar ka truck number daalein"
                    } else {
                        onSave(cleaned, modelName.trim(), driverName.trim())
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_truck_button")
            ) {
                Text(if (isSaving) "Saving..." else "Save Truck")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PartnerFleetSettingsDialog(
    fleet: Fleet,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveSettings: (fleetName: String, p1: String, p2: String, p3: String) -> Unit,
    onJoinFleet: (inviteCode: String) -> Unit,
    onCopiedInviteCode: () -> Unit,
    onSignOut: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val semantic = LocalTruckSemanticColors.current

    var fleetName by remember(fleet) { mutableStateOf(fleet.fleetName) }
    var p1Name by remember(fleet) { mutableStateOf(fleet.partner1Name) }
    var p2Name by remember(fleet) { mutableStateOf(fleet.partner2Name) }
    var p3Name by remember(fleet) { mutableStateOf(fleet.partner3Name) }
    var joinCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("3-Partner Sync & Settings", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Share Invite Code Card
                Surface(
                    color = semantic.amberContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fleet Invite Code (${fleet.memberUids.size}/3 Partners Connected)",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.onAmberContainer
                            )
                            Text(
                                text = fleet.inviteCode,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = semantic.onAmberContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Doosre partners ko ye code WhatsApp par bhejein",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onAmberContainer.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(fleet.inviteCode))
                                onCopiedInviteCode()
                            },
                            modifier = Modifier.testTag("copy_invite_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy invite code",
                                tint = semantic.onAmberContainer
                            )
                        }
                    }
                }

                // Edit Fleet & 3 Partner Names
                OutlinedTextField(
                    value = fleetName,
                    onValueChange = { fleetName = it },
                    label = { Text("Transport / Fleet Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p1Name,
                    onValueChange = { p1Name = it },
                    label = { Text("Partner 1 Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p2Name,
                    onValueChange = { p2Name = it },
                    label = { Text("Partner 2 Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p3Name,
                    onValueChange = { p3Name = it },
                    label = { Text("Partner 3 Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSaveSettings(
                            fleetName.trim(),
                            p1Name.trim().ifBlank { "Partner 1" },
                            p2Name.trim().ifBlank { "Partner 2" },
                            p3Name.trim().ifBlank { "Partner 3" }
                        )
                    },
                    enabled = !isSaving && fleetName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_partner_names_button")
                ) {
                    Text(if (isSaving) "Saving..." else "Partner Names Save Karein")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // Join Partner's Fleet via Invite Code
                Text(
                    text = "Kisi Partner ka Fleet Join Karein",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase() },
                        label = { Text("Invite Code (e.g. TRK842)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_invite_code_input")
                    )
                    Button(
                        onClick = { onJoinFleet(joinCode) },
                        enabled = !isSaving && joinCode.trim().length >= 4,
                        modifier = Modifier.testTag("join_fleet_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out Karein")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band Karein")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    initialStartIso: String,
    initialEndIso: String,
    onDismiss: () -> Unit,
    onApply: (startIso: String, endIso: String) -> Unit
) {
    var startIso by remember { mutableStateOf(initialStartIso) }
    var endIso by remember { mutableStateOf(initialEndIso) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    if (pickingStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.isoToMillis(startIso))
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { startIso = DateUtils.millisToIso(it) }
                        pickingStart = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.isoToMillis(endIso))
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { endIso = DateUtils.millisToIso(it) }
                        pickingEnd = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
        title = { Text("Custom Date Range Chunein", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { pickingStart = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Start Date: ${DateUtils.formatIsoDisplay(startIso)}")
                }
                OutlinedButton(
                    onClick = { pickingEnd = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("End Date: ${DateUtils.formatIsoDisplay(endIso)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(startIso, endIso) },
                modifier = Modifier.testTag("apply_custom_date_button")
            ) {
                Text("Apply Filter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    entryTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entry Delete Karein?") },
        text = {
            Text("Kya aap pakka \"$entryTitle\" ko delete karna chahte hain? Sabhi partners ke phone se ye record turant hat jayega.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.kharcha),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Haan, Delete Karein")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
