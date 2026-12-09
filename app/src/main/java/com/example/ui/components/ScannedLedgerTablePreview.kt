package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ScannedBhadaDraft
import com.example.ai.ScannedPaymentDraft
import com.example.model.MaterialTypes
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import java.util.Locale
import kotlin.math.roundToLong

private val NavyTableHeader = Color(0xFF162A5B)
private val TableGridBorder = Color(0xFFCBD5E1)
private val PaymentUpiBlue = Color(0xFF1D4ED8)
private val PaymentCashGreen = Color(0xFF15803D)
private val PaymentBankIndigo = Color(0xFF4338CA)

private val ColDateWidth = 78.dp
private val ColMaterialWidth = 96.dp
private val ColLoadingWidth = 96.dp
private val ColUnloadingWidth = 98.dp
private val ColWeightRateWidth = 104.dp
private val ColAmountWidth = 84.dp
private val ColPaymentWidth = 154.dp

/**
 * Interactive 7-Column Chronological Statement Table matching the Navy (#162A5B) layout:
 * दिनांक | माल का विवरण | लोडिंग स्थान | अनलोडिंग स्थान | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि)
 * Tapping any trip or payment row selects it for immediate inline editing below.
 */
@Composable
fun ScannedLedgerStatementTable(
    bhadaList: List<ScannedBhadaDraft>,
    paymentsList: List<ScannedPaymentDraft>,
    activeEditBhadaId: String?,
    activeEditPaymentId: String?,
    onSelectTripToEdit: (String) -> Unit,
    onSelectPaymentToEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hScroll = rememberScrollState()

    val sortedTrips = remember(bhadaList.toList()) {
        bhadaList.filter { it.selected }.sortedBy { it.dateIso }
    }
    val sortedPayments = remember(paymentsList.toList()) {
        paymentsList.filter { it.selected }.sortedBy { it.dateIso }
    }
    val allDates = remember(sortedTrips, sortedPayments) {
        (sortedTrips.map { it.dateIso } + sortedPayments.map { it.dateIso })
            .distinct()
            .sorted()
    }

    val totalBilled = sortedTrips.sumOf { it.amount }
    val totalPaid = sortedPayments.sumOf { it.amount }
    val balance = totalBilled - totalPaid

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NavyTableHeader.copy(alpha = 0.35f)),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .testTag("scanned_7col_statement_table")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Helper hint bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyTableHeader.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "क्रम से ट्रिप व जमा तालिका (←→ स्क्रॉल करें)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyTableHeader
                )
                Text(
                    text = "गलत हो तो टैप कर एडिट करें",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Horizontally scrollable 7-column table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
            ) {
                // Navy Header Row
                Row(
                    modifier = Modifier
                        .background(NavyTableHeader)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderTableCell("दिनांक", ColDateWidth)
                    HeaderTableCell("माल का\nविवरण", ColMaterialWidth)
                    HeaderTableCell("लोडिंग\nस्थान", ColLoadingWidth)
                    HeaderTableCell("अनलोडिंग\nस्थान", ColUnloadingWidth)
                    HeaderTableCell("वजन × भाव", ColWeightRateWidth)
                    HeaderTableCell("कुल राशि\n(₹)", ColAmountWidth, TextAlign.End)
                    HeaderTableCell("जमा विवरण (माध्यम एवं राशि)", ColPaymentWidth)
                }

                // Chronological Date-Grouped Rows
                allDates.forEachIndexed { dateIdx, dateIso ->
                    val dateTrips = sortedTrips.filter { it.dateIso == dateIso }
                    val datePays = sortedPayments.filter { it.dateIso == dateIso }
                    val displayDate = formatShortHindiDate(dateIso)

                    if (dateTrips.isEmpty()) {
                        val isPayActive = datePays.any { it.id == activeEditPaymentId }
                        Row(
                            modifier = Modifier
                                .background(
                                    if (isPayActive) Color(0xFFDCFCE7)
                                    else if (dateIdx % 2 == 1) Color(0xFFF8FAFC)
                                    else Color.White
                                )
                                .border(0.5.dp, TableGridBorder)
                                .clickable {
                                    datePays.firstOrNull()?.let { onSelectPaymentToEdit(it.id) }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BodyTableCell(displayDate, ColDateWidth, fontWeight = FontWeight.Bold)
                            BodyTableCell("जमा प्राप्त", ColMaterialWidth, color = PaymentCashGreen)
                            BodyTableCell("—", ColLoadingWidth, color = Color(0xFF64748B))
                            BodyTableCell("—", ColUnloadingWidth, color = Color(0xFF64748B))
                            BodyTableCell("—", ColWeightRateWidth, color = Color(0xFF64748B))
                            BodyTableCell("—", ColAmountWidth, TextAlign.End, color = Color(0xFF64748B))
                            PaymentColumnCell(
                                payments = datePays,
                                activePaymentId = activeEditPaymentId,
                                onSelectPayment = onSelectPaymentToEdit
                            )
                        }
                    } else {
                        dateTrips.forEachIndexed { idx, trip ->
                            val assignedPays = when {
                                dateTrips.size == 1 -> datePays
                                idx < dateTrips.lastIndex -> listOfNotNull(datePays.getOrNull(idx))
                                else -> if (datePays.size > idx) datePays.subList(idx, datePays.size) else emptyList()
                            }
                            val isTripActive = trip.id == activeEditBhadaId
                            val wtRateStr = if (trip.weightTons > 0.0 && trip.ratePerTon > 0.0) {
                                "${formatWeightShort(trip.weightTons)} × ${formatRateShort(trip.ratePerTon)}"
                            } else "—"

                            Row(
                                modifier = Modifier
                                    .background(
                                        if (isTripActive) Color(0xFFDBEAFE)
                                        else if (dateIdx % 2 == 1) Color(0xFFF8FAFC)
                                        else Color.White
                                    )
                                    .border(0.5.dp, TableGridBorder)
                                    .clickable { onSelectTripToEdit(trip.id) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BodyTableCell(
                                    text = if (idx == 0) displayDate else "",
                                    width = ColDateWidth,
                                    fontWeight = FontWeight.Bold
                                )
                                BodyTableCell(
                                    text = trip.materialType.takeIf { it.isNotBlank() }
                                        ?.let { MaterialTypes.displayLabel(it) } ?: "माल / ट्रिप",
                                    width = ColMaterialWidth
                                )
                                BodyTableCell(
                                    text = trip.loadingLocation.ifBlank { "—" },
                                    width = ColLoadingWidth,
                                    color = if (trip.loadingLocation.isBlank()) Color(0xFF94A3B8) else Color(0xFF1E293B)
                                )
                                BodyTableCell(
                                    text = trip.unloadingLocation.ifBlank { "—" },
                                    width = ColUnloadingWidth,
                                    color = if (trip.unloadingLocation.isBlank()) Color(0xFF94A3B8) else Color(0xFF1E293B)
                                )
                                BodyTableCell(text = wtRateStr, width = ColWeightRateWidth)
                                BodyTableCell(
                                    text = formatSimpleInr(trip.amount),
                                    width = ColAmountWidth,
                                    align = TextAlign.End,
                                    fontWeight = FontWeight.Bold
                                )
                                PaymentColumnCell(
                                    payments = assignedPays,
                                    activePaymentId = activeEditPaymentId,
                                    onSelectPayment = onSelectPaymentToEdit
                                )
                            }
                        }
                    }
                }
            }

            // Compact Summary Strip at bottom of table
            HorizontalDivider(color = NavyTableHeader.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF1F5F9))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("कुल माल (${sortedTrips.size})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    Text(InrFormatter.format(totalBilled), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyTableHeader)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("कुल जमा (${sortedPayments.size})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    Text(InrFormatter.format(totalPaid), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = PaymentCashGreen)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (balance >= 0) "शेष बकाया" else "एडवांस जमा", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    Text(
                        InrFormatter.format(kotlin.math.abs(balance)),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (balance > 0) Color(0xFFB91C1C) else PaymentCashGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderTableCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp)
    )
}

@Composable
private fun BodyTableCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = Color(0xFF0F172A)
) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = fontWeight,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp)
    )
}

@Composable
private fun PaymentColumnCell(
    payments: List<ScannedPaymentDraft>,
    activePaymentId: String?,
    onSelectPayment: (String) -> Unit
) {
    val cashPayments = payments.filter {
        val m = it.mode.lowercase(Locale.US)
        !m.contains("upi") && !m.contains("phone") && !m.contains("bank")
    }
    val phonePePayments = payments.filter {
        val m = it.mode.lowercase(Locale.US)
        m.contains("upi") || m.contains("phone")
    }
    val bankPayments = payments.filter {
        it.mode.lowercase(Locale.US).contains("bank")
    }

    val cashTotal = cashPayments.sumOf { it.amount }
    val phonePeTotal = phonePePayments.sumOf { it.amount }
    val bankTotal = bankPayments.sumOf { it.amount }

    val cashSelected = cashPayments.any { it.id == activePaymentId }
    val phonePeSelected = phonePePayments.any { it.id == activePaymentId }
    val bankSelected = bankPayments.any { it.id == activePaymentId }

    Column(
        modifier = Modifier
            .width(ColPaymentWidth)
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Line 1: Cash (नकद) — always shown in green
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (cashSelected) Color(0xFFBBF7D0) else Color.Transparent,
                    RoundedCornerShape(4.dp)
                )
                .clickable(enabled = cashPayments.isNotEmpty()) {
                    cashPayments.firstOrNull()?.let { onSelectPayment(it.id) }
                }
                .padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cash (नकद)",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = PaymentCashGreen,
                maxLines = 1
            )
            Text(
                text = "₹ ${formatSimpleInr(cashTotal)}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (cashTotal > 0.0) Color(0xFF0F172A) else Color(0xFF94A3B8),
                maxLines = 1
            )
        }

        HorizontalDivider(color = Color(0xFFCBD5E1), thickness = 0.6.dp)

        // Line 2: PhonePe — always shown in blue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (phonePeSelected) Color(0xFFDBEAFE) else Color.Transparent,
                    RoundedCornerShape(4.dp)
                )
                .clickable(enabled = phonePePayments.isNotEmpty()) {
                    phonePePayments.firstOrNull()?.let { onSelectPayment(it.id) }
                }
                .padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PhonePe",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = PaymentUpiBlue,
                maxLines = 1
            )
            Text(
                text = "₹ ${formatSimpleInr(phonePeTotal)}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (phonePeTotal > 0.0) Color(0xFF0F172A) else Color(0xFF94A3B8),
                maxLines = 1
            )
        }

        if (bankTotal > 0.0) {
            HorizontalDivider(color = Color(0xFFCBD5E1), thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (bankSelected) Color(0xFFE0E7FF) else Color.Transparent,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable(enabled = bankPayments.isNotEmpty()) {
                        bankPayments.firstOrNull()?.let { onSelectPayment(it.id) }
                    }
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bank",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaymentBankIndigo,
                    maxLines = 1
                )
                Text(
                    text = "₹ ${formatSimpleInr(bankTotal)}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Full Inline Editable Trip Card — lets user edit Date, Material, Loading Location,
 * Unloading Location, Weight, Rate/Ton, Total Amount, or Delete the trip before saving!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditableScannedTripCard(
    index: Int,
    draft: ScannedBhadaDraft,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onUpdate: (ScannedBhadaDraft) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current

    var weightText by remember(draft.id, draft.weightTons) {
        mutableStateOf(if (draft.weightTons > 0.0) formatWeightShort(draft.weightTons) else "")
    }
    var rateText by remember(draft.id, draft.ratePerTon) {
        mutableStateOf(if (draft.ratePerTon > 0.0) formatRateShort(draft.ratePerTon) else "")
    }
    var amtText by remember(draft.id, draft.amount) {
        mutableStateOf(if (draft.amount > 0.0) formatAmountInput(draft.amount) else "")
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isExpanded -> Color(0xFFEFF6FF)
            draft.selected -> semantic.fastagContainer.copy(alpha = 0.30f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) NavyTableHeader else if (draft.selected) semantic.fastag else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanned_trip_card_$index")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Compact summary row (always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onUpdate(draft.copy(selected = it)) }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${index + 1} • ${DateUtils.formatDisplayDate(draft.dateIso)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = NavyTableHeader
                        )
                        if (draft.materialType.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.amberContainer
                            ) {
                                Text(
                                    text = MaterialTypes.displayLabel(draft.materialType),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onAmberContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    if (draft.loadingLocation.isNotBlank() || draft.unloadingLocation.isNotBlank()) {
                        Text(
                            text = "${draft.loadingLocation.ifBlank { "—" }} → ${draft.unloadingLocation.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF334155),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (draft.weightTons > 0.0 && draft.ratePerTon > 0.0) {
                        Text(
                            text = "${formatWeightShort(draft.weightTons)} टन × ₹${formatRateShort(draft.ratePerTon)} = ${InrFormatter.format(draft.amount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.fastag
                        )
                    } else {
                        Text(
                            text = "कुल राशि: ${InrFormatter.format(draft.amount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.fastag
                        )
                    }
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("edit_scanned_trip_btn_$index")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.Edit,
                        contentDescription = "ट्रिप एडिट करें",
                        tint = NavyTableHeader,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_scanned_trip_btn_$index")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "ट्रिप हटाएं",
                        tint = semantic.kharcha,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Expanded FULL Inline Editor
            if (isExpanded) {
                HorizontalDivider(color = NavyTableHeader.copy(alpha = 0.2f))

                DatePickerField(
                    label = "दिनांक (Date)",
                    dateIso = draft.dateIso,
                    onDateSelected = { newIso -> onUpdate(draft.copy(dateIso = newIso)) }
                )

                // Material Quick Chips + Custom Input
                Text(
                    text = "माल का विवरण (सामान चुनें या लिखें)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = NavyTableHeader
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MaterialTypes.PRESETS.forEach { (presetKey, presetLabel) ->
                        FilterChip(
                            selected = draft.materialType.equals(presetKey, ignoreCase = true),
                            onClick = { onUpdate(draft.copy(materialType = presetKey)) },
                            label = { Text(presetLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = draft.materialType,
                    onValueChange = { onUpdate(draft.copy(materialType = it)) },
                    label = { Text("माल का नाम (जैसे: सफेद डस्ट / 20 mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Loading & Unloading Locations
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft.loadingLocation,
                        onValueChange = { onUpdate(draft.copy(loadingLocation = it)) },
                        label = { Text("लोडिंग स्थान") },
                        placeholder = { Text("जैसे: क्रेशर / खदान") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.unloadingLocation,
                        onValueChange = { onUpdate(draft.copy(unloadingLocation = it)) },
                        label = { Text("अनलोडिंग स्थान") },
                        placeholder = { Text("जैसे: साइट / शहर") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Weight x Rate -> Auto Total Amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            weightText = clean
                            val w = clean.toDoubleOrNull() ?: 0.0
                            val r = rateText.toDoubleOrNull() ?: 0.0
                            val newAmt = if (w > 0.0 && r > 0.0) kotlin.math.round(w * r) else draft.amount
                            if (w > 0.0 && r > 0.0) amtText = formatAmountInput(newAmt)
                            onUpdate(draft.copy(weightTons = w, amount = newAmt))
                        },
                        label = { Text("वजन (टन)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            rateText = clean
                            val w = weightText.toDoubleOrNull() ?: 0.0
                            val r = clean.toDoubleOrNull() ?: 0.0
                            val newAmt = if (w > 0.0 && r > 0.0) kotlin.math.round(w * r) else draft.amount
                            if (w > 0.0 && r > 0.0) amtText = formatAmountInput(newAmt)
                            onUpdate(draft.copy(ratePerTon = r, amount = newAmt))
                        },
                        label = { Text("भाव / रेट (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = amtText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        amtText = clean
                        clean.toDoubleOrNull()?.let { a ->
                            if (a >= 0.0) onUpdate(draft.copy(amount = a))
                        }
                    },
                    label = { Text("कुल राशि (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onToggleExpand,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("हो गया", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Full Inline Editable Payment Card — lets user edit Date, Mode (PhonePe/UPI, Cash, Bank),
 * Amount (₹), Note, or Delete the payment before saving!
 */
@Composable
fun EditableScannedPaymentCard(
    index: Int,
    draft: ScannedPaymentDraft,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onUpdate: (ScannedPaymentDraft) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var amtText by remember(draft.id, draft.amount) {
        mutableStateOf(if (draft.amount > 0.0) formatAmountInput(draft.amount) else "")
    }

    val modeColor = when {
        draft.mode.equals("UPI", ignoreCase = true) -> PaymentUpiBlue
        draft.mode.equals("Bank", ignoreCase = true) -> PaymentBankIndigo
        else -> PaymentCashGreen
    }
    val modeHindi = when {
        draft.mode.equals("UPI", ignoreCase = true) -> "PhonePe / UPI"
        draft.mode.equals("Bank", ignoreCase = true) -> "Bank"
        else -> "Cash (नकद)"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isExpanded -> Color(0xFFECFDF5)
            draft.selected -> semantic.profitContainer.copy(alpha = 0.36f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) PaymentCashGreen else if (draft.selected) semantic.profit else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanned_payment_card_$index")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onUpdate(draft.copy(selected = it)) }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = DateUtils.formatDisplayDate(draft.dateIso),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = modeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = modeHindi,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = modeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = InrFormatter.format(draft.amount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = modeColor
                    )
                    if (draft.note.isNotBlank()) {
                        Text(
                            text = draft.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("edit_scanned_payment_btn_$index")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.Edit,
                        contentDescription = "जमा एडिट करें",
                        tint = PaymentCashGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_scanned_payment_btn_$index")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "जमा हटाएं",
                        tint = semantic.kharcha,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (isExpanded) {
                HorizontalDivider(color = PaymentCashGreen.copy(alpha = 0.25f))

                DatePickerField(
                    label = "जमा तारीख (Date)",
                    dateIso = draft.dateIso,
                    onDateSelected = { newIso -> onUpdate(draft.copy(dateIso = newIso)) }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "UPI" to "PhonePe / UPI",
                        "Cash" to "Cash (नकद)",
                        "Bank" to "Bank"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = draft.mode.equals(code, ignoreCase = true),
                            onClick = { onUpdate(draft.copy(mode = code)) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amtText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        amtText = clean
                        clean.toDoubleOrNull()?.let { a ->
                            if (a >= 0.0) onUpdate(draft.copy(amount = a))
                        }
                    },
                    label = { Text("जमा राशि (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draft.note,
                    onValueChange = { onUpdate(draft.copy(note = it)) },
                    label = { Text("नोट (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onToggleExpand,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("हो गया", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatShortHindiDate(iso: String): String {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return iso
    val y = parts[0].takeLast(2)
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].toIntOrNull() ?: return iso
    return "$d-$m-$y"
}

private fun formatWeightShort(tons: Double): String {
    return if (tons % 1.0 == 0.0) tons.toLong().toString()
    else String.format(Locale.US, "%.3f", tons).trimEnd('0').trimEnd('.')
}

private fun formatRateShort(rate: Double): String {
    return if (rate % 1.0 == 0.0) rate.toLong().toString()
    else String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
}

private fun formatAmountInput(amount: Double): String {
    return if (amount % 1.0 == 0.0) amount.roundToLong().toString()
    else String.format(Locale.US, "%.2f", amount).trimEnd('0').trimEnd('.')
}

private fun formatSimpleInr(amount: Double): String {
    val rounded = kotlin.math.abs(amount).roundToLong()
    val s = rounded.toString()
    if (s.length <= 3) return s
    val last3 = s.takeLast(3)
    val prefix = s.dropLast(3)
    val grouped = prefix.reversed().chunked(2).joinToString(",").reversed()
    return "$grouped,$last3"
}
