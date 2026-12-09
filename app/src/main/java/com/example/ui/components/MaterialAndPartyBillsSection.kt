package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.MaterialTypes
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter

/**
 * Reusable quick-tap Material / Saman picker:
 * Dust, Nili Dust, Safed Dust, 20mm, 10mm, 40mm/Gitti, Bajri/Reta, and "Any / अन्य" custom input.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialSelectorSection(
    selectedMaterial: String,
    onMaterialSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "क्या सामान जा रहा है? (Material / Saman)"
) {
    val semantic = LocalTruckSemanticColors.current
    val isPreset = remember(selectedMaterial) {
        MaterialTypes.PRESETS.any { it.first.equals(selectedMaterial.trim(), ignoreCase = true) }
    }
    var customMode by remember(selectedMaterial) {
        mutableStateOf(selectedMaterial.isNotBlank() && !isPreset)
    }
    var customText by remember(selectedMaterial) {
        mutableStateOf(if (!isPreset) selectedMaterial else "")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Inventory2,
                contentDescription = null,
                tint = semantic.amberAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MaterialTypes.PRESETS.forEach { (canonical, label) ->
                val active = !customMode && selectedMaterial.equals(canonical, ignoreCase = true)
                FilterChip(
                    selected = active,
                    onClick = {
                        customMode = false
                        onMaterialSelected(if (active) "" else canonical)
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("material_chip_${canonical.lowercase().replace(" ", "_")}")
                )
            }

            FilterChip(
                selected = customMode,
                onClick = {
                    customMode = !customMode
                    if (customMode) {
                        onMaterialSelected(customText.trim())
                    } else if (!isPreset) {
                        onMaterialSelected("")
                    }
                },
                label = {
                    Text(
                        text = "अन्य (Any)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (customMode) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("material_chip_any")
            )
        }

        if (customMode) {
            OutlinedTextField(
                value = customText,
                onValueChange = { raw ->
                    val cleaned = raw.take(60)
                    customText = cleaned
                    onMaterialSelected(cleaned.trim())
                },
                label = { Text("कोई भी सामान लिखें (Any Material)") },
                placeholder = { Text("जैसे: 12mm, M-Sand, Cement, Bricks, Rodi...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("material_custom_input")
            )
        }
    }
}

/**
 * Automatically matches and shows all previous bills (BhadaEntry) and payments (SupplierEntry)
 * for a given party so the user instantly sees Purane Bills (with Material, Tons x Rate, Date & Balance).
 */
@Composable
fun PartyOldBillsAutoCard(
    partyName: String,
    supplierId: String = "",
    supplierEmail: String = "",
    allBhadaEntries: List<BhadaEntry>,
    allSupplierEntries: List<SupplierEntry> = emptyList(),
    maxPreviewItems: Int = 4,
    onApplyPreviousBill: ((materialType: String, ratePerTon: Double, weightTons: Double) -> Unit)? = null,
    onSharePartyLedgerPdf: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cleanParty = partyName.trim()
    if (cleanParty.length < 2 && supplierId.isBlank()) return

    val matchedBhada = remember(cleanParty, supplierId, allBhadaEntries) {
        allBhadaEntries
            .filter { b ->
                val idMatch = supplierId.isNotBlank() && b.supplierId.equals(supplierId, ignoreCase = true)
                val nameMatch = cleanParty.length >= 2 && (
                    b.partyName.trim().equals(cleanParty, ignoreCase = true) ||
                        b.supplierName.trim().equals(cleanParty, ignoreCase = true) ||
                        (cleanParty.length >= 3 && (
                            b.partyName.contains(cleanParty, ignoreCase = true) ||
                                b.supplierName.contains(cleanParty, ignoreCase = true)
                            ))
                    )
                idMatch || nameMatch
            }
            .sortedByDescending { it.dateMillis }
    }

    val matchedSupplierEntries = remember(cleanParty, supplierEmail, allSupplierEntries) {
        allSupplierEntries
            .filter { se ->
                val validStatus = se.status == SupplierEntryStatus.APPROVED || se.status == SupplierEntryStatus.EDITED
                if (!validStatus) return@filter false
                val emailMatch = supplierEmail.isNotBlank() && se.supplierEmail.equals(supplierEmail, ignoreCase = true)
                val nameMatch = cleanParty.length >= 2 && (
                    se.supplierName.trim().equals(cleanParty, ignoreCase = true) ||
                        (cleanParty.length >= 3 && se.supplierName.contains(cleanParty, ignoreCase = true))
                    )
                emailMatch || nameMatch
            }
            .sortedByDescending { it.dateMillis }
    }

    if (matchedBhada.isEmpty() && matchedSupplierEntries.isEmpty()) return

    val semantic = LocalTruckSemanticColors.current
    var expanded by remember(cleanParty, supplierId) { mutableStateOf(false) }

    val totalBhadaBilled = matchedBhada.sumOf { it.amount }
    val totalSupplierBills = matchedSupplierEntries
        .filter { it.entryType == SupplierEntryTypes.BILL }
        .sumOf { it.amount }
    val totalReceived = matchedSupplierEntries
        .filter { it.entryType == SupplierEntryTypes.PAYMENT }
        .sumOf { it.amount }
    val totalBilledAll = totalBhadaBilled + totalSupplierBills
    val remainingBalance = totalBilledAll - totalReceived
    val latestBhada = matchedBhada.firstOrNull()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = semantic.fastagContainer.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("party_old_bills_auto_card")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = semantic.fastag,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "पुराने बिल (Auto • ${matchedBhada.size} ट्रिप)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onFastagContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (matchedBhada.size > maxPreviewItems) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = if (expanded) "कम देखें" else "सभी (${matchedBhada.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Compact 3-column summary: Total Bill | Received | Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "कुल बिल",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onFastagContainer.copy(alpha = 0.78f)
                    )
                    Text(
                        text = InrFormatter.format(totalBilledAll),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onFastagContainer
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "आया / जमा",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onFastagContainer.copy(alpha = 0.78f)
                    )
                    Text(
                        text = InrFormatter.format(totalReceived),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = semantic.profit
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (remainingBalance >= 0) "बाकी लेना" else "एडवांस",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onFastagContainer.copy(alpha = 0.78f)
                    )
                    Text(
                        text = InrFormatter.format(remainingBalance),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (remainingBalance > 0) semantic.amberAccent else semantic.profit
                    )
                }
            }

            // 1-tap Quick Apply last Material & Rate
            if (onApplyPreviousBill != null && latestBhada != null &&
                (latestBhada.materialType.isNotBlank() || latestBhada.ratePerTon > 0.0)
            ) {
                val hintParts = buildList {
                    if (latestBhada.materialType.isNotBlank()) add(MaterialTypes.displayLabel(latestBhada.materialType))
                    if (latestBhada.ratePerTon > 0.0) add("₹${formatCompactDecimal(latestBhada.ratePerTon)}/टन")
                }.joinToString(" • ")

                OutlinedButton(
                    onClick = {
                        onApplyPreviousBill(
                            latestBhada.materialType,
                            latestBhada.ratePerTon,
                            latestBhada.weightTons
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .testTag("apply_last_bill_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "पिछला सामान/रेट भरें: $hintParts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (matchedBhada.isNotEmpty()) {
                HorizontalDivider(color = semantic.fastag.copy(alpha = 0.25f))
                val visibleList = if (expanded) matchedBhada else matchedBhada.take(maxPreviewItems)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    visibleList.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = DateUtils.formatDisplayDate(b.dateIso),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semantic.onFastagContainer
                                    )
                                    if (b.materialType.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = semantic.amberContainer
                                        ) {
                                            Text(
                                                text = MaterialTypes.displayLabel(b.materialType),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.onAmberContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                val subDetail = buildString {
                                    if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                                        append("${formatCompactDecimal(b.weightTons)} टन × ₹${formatCompactDecimal(b.ratePerTon)}")
                                    } else if (b.routeNote.isNotBlank()) {
                                        append(b.routeNote)
                                    } else {
                                        append(b.truckNumber)
                                    }
                                }
                                if (subDetail.isNotBlank()) {
                                    Text(
                                        text = subDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onFastagContainer.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = InrFormatter.format(b.amount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.profit
                            )
                        }
                    }
                }
            }

            if (onSharePartyLedgerPdf != null) {
                Button(
                    onClick = onSharePartyLedgerPdf,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.heroStart,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("share_party_ledger_pdf_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "पार्टी को खाता विवरण (PDF) शेयर करें",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatCompactDecimal(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.2f", value).trimEnd('0').trimEnd('.')
}
