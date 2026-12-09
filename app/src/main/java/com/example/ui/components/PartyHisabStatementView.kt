package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.model.AccessStatus
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CollectionTypes
import com.example.model.MaterialTypes
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.Truck
import com.example.model.UserRoles
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.DriverTruckCodec
import com.example.util.InrFormatter
import com.example.util.RouteLocationCodec
import com.example.util.SupplierLedgerMatcher
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val NavyHeader = Color(0xFF162A5B)
private val GridLine = Color(0xFFCBD5E1)
private val CashGreen = Color(0xFF15803D)
private val PhonePeBlue = Color(0xFF1D4ED8)
private val BankIndigo = Color(0xFF4338CA)
private val DangerRed = Color(0xFFDC2626)

// Proportional full-width column weights so the ENTIRE statement fits on mobile width with ZERO horizontal scroll!
private const val ColDateWeight = 0.15f
private const val ColMatWeight = 0.26f
private const val ColAmtWeight = 0.16f
private const val ColPayWeight = 0.30f
private const val ColActionWeight = 0.13f

data class PartyDirectoryItem(
    val key: String,
    val displayName: String,
    val supplierEmail: String,
    val linkedSupplier: SupplierAccess?,
    val bhadaEntries: List<BhadaEntry>,
    val supplierEntries: List<SupplierEntry>,
    val tripCount: Int,
    val totalMalAmount: Double,
    val totalCashPaid: Double,
    val totalPhonePePaid: Double,
    val totalBankPaid: Double,
    val totalPaid: Double,
    val balanceDue: Double
)

/**
 * Gathers ALL parties across SupplierAccess, BhadaEntry, and SupplierEntry so tapping "Party"
 * immediately lists Rakesh, Mukesh, and every other party with their live Khata totals.
 */
fun buildPartyDirectory(
    suppliers: List<SupplierAccess>,
    bhadaEntries: List<BhadaEntry>,
    supplierEntries: List<SupplierEntry>
): List<PartyDirectoryItem> {
    data class MutableBucket(
        val key: String,
        var displayName: String,
        var email: String,
        var linkedSupplier: SupplierAccess? = null,
        val bhadas: MutableList<BhadaEntry> = mutableListOf(),
        val supEntries: MutableList<SupplierEntry> = mutableListOf()
    )

    val buckets = linkedMapOf<String, MutableBucket>()

    fun normKey(name: String): String = name.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")

    // 1. Seed with registered SupplierAccess entries
    suppliers.forEach { sup ->
        val name = sup.supplierName.trim().ifBlank { sup.email.substringBefore("@") }
        val k = normKey(name)
        val b = buckets.getOrPut(k) {
            MutableBucket(key = k, displayName = name, email = sup.email.trim().lowercase(), linkedSupplier = sup)
        }
        b.linkedSupplier = sup
        if (sup.email.isNotBlank()) b.email = sup.email.trim().lowercase()
    }

    fun findOrCreateBucket(rawName: String, rawEmail: String, rawSupId: String): MutableBucket {
        val cleanEmail = rawEmail.trim().lowercase()
        val cleanName = rawName.trim()
        // Match by supplierId first
        if (rawSupId.isNotBlank()) {
            buckets.values.firstOrNull { it.linkedSupplier?.id == rawSupId }?.let { return it }
        }
        // Match by email
        if (cleanEmail.isNotBlank()) {
            buckets.values.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }?.let { return it }
        }
        // Match by normalized name
        val k = normKey(cleanName.ifBlank { cleanEmail.substringBefore("@").ifBlank { "Party" } })
        buckets[k]?.let { return it }

        val display = cleanName.ifBlank { cleanEmail.substringBefore("@").ifBlank { "Party" } }
        return MutableBucket(key = k, displayName = display, email = cleanEmail).also {
            buckets[k] = it
        }
    }

    // 2. Attach all BhadaEntry records
    bhadaEntries.forEach { b ->
        val preferredName = b.partyName.trim().ifBlank { b.supplierName.trim() }
        val bucket = findOrCreateBucket(preferredName, b.supplierEmail, b.supplierId)
        bucket.bhadas += b
    }

    // 3. Attach all SupplierEntry records
    supplierEntries.forEach { se ->
        val preferredName = se.supplierName.trim()
        val bucket = findOrCreateBucket(preferredName, se.supplierEmail, "")
        bucket.supEntries += se
    }

    // 4. Compute exact matched ledger summary per party
    return buckets.values.map { bucket ->
        val ledger = SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = bucket.bhadas,
            supplierEntries = bucket.supEntries,
            includePendingSupplierPayments = false
        )
        PartyDirectoryItem(
            key = bucket.key,
            displayName = bucket.displayName,
            supplierEmail = bucket.email,
            linkedSupplier = bucket.linkedSupplier,
            bhadaEntries = bucket.bhadas.sortedWith(compareBy<BhadaEntry> { it.dateIso }.thenBy { it.dateMillis }),
            supplierEntries = bucket.supEntries.sortedWith(compareBy<SupplierEntry> { it.dateIso }.thenBy { it.dateMillis }),
            tripCount = ledger.tripCount,
            totalMalAmount = ledger.totalMalAmount,
            totalCashPaid = ledger.totalCashPaid,
            totalPhonePePaid = ledger.totalPhonePePaid,
            totalBankPaid = ledger.totalBankPaid,
            totalPaid = ledger.totalPaid,
            balanceDue = ledger.balanceDue
        )
    }.sortedWith(
        compareByDescending<PartyDirectoryItem> { it.tripCount + it.supplierEntries.size }
            .thenBy { it.displayName.lowercase(Locale.US) }
    )
}

/**
 * Clean Party Directory Card — shown immediately when Owner taps "Party" tab.
 * Tapping opens that Party's full Khata Statement with Edit & Delete on every row.
 */
@Composable
fun PartyDirectoryRowCard(
    party: PartyDirectoryItem,
    onOpenKhata: () -> Unit,
    onSharePdf: () -> Unit,
    onRenameParty: (newName: String) -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val isAdvance = party.balanceDue < -0.5
    val isPlaceholderName = party.displayName.equals("Old Hisab Party", ignoreCase = true)
    var showRenameDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenKhata)
            .testTag("party_directory_card_${party.displayName}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = party.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isPlaceholderName) semantic.amberContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clickable { showRenameDialog = true }
                                    .testTag("rename_party_btn_${party.displayName}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "पार्टी का नाम बदलें",
                                        tint = if (isPlaceholderName) semantic.onAmberContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isPlaceholderName) "नाम बदलें" else "नाम",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPlaceholderName) semantic.onAmberContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        val sub = buildString {
                            append("${party.tripCount} ट्रिप")
                            val payCount = party.supplierEntries.count {
                                it.entryType == SupplierEntryTypes.PAYMENT &&
                                    (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
                            }
                            if (payCount > 0) append(" • $payCount जमा")
                            party.linkedSupplier?.routeLocation?.takeIf { it.isNotBlank() }?.let {
                                append(" • $it")
                            }
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "खाता देखें",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // 3-Column Financial Snapshot
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("कुल माल", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = InrFormatter.format(party.totalMalAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("कुल जमा", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = InrFormatter.format(party.totalPaid),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CashGreen
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isAdvance) "एडवांस जमा" else "शेष बकाया",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = InrFormatter.format(abs(party.balanceDue)),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isAdvance || party.balanceDue <= 0.5) CashGreen else DangerRed
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenKhata,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyHeader, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(42.dp).testTag("open_party_khata_${party.displayName}")
                ) {
                    Text("खाता विवरण व एडिट", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (showRenameDialog) {
        RenamePartyDialog(
            currentName = party.displayName,
            onDismiss = { showRenameDialog = false },
            onConfirmRename = { newName ->
                onRenameParty(newName)
                showRenameDialog = false
            }
        )
    }
}

private sealed interface StatementActionTarget {
    data class TripBhada(val bhada: BhadaEntry) : StatementActionTarget
    data class SupplierRecord(val entry: SupplierEntry) : StatementActionTarget
}

private data class PartyStatementDisplayRow(
    val key: String,
    val dateIso: String,
    val isFirstOfDate: Boolean,
    val materialLabel: String,
    val routeSubLabel: String,
    val weightRateLabel: String,
    val totalAmount: Double,
    val paymentsOnRow: List<SupplierEntry>,
    val primaryTarget: StatementActionTarget
)

/**
 * Full Party Khata Statement View ("खाता विवरण — राकेश") matching the user's screenshot:
 * Navy Header: दिनांक | माल का विवरण | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि) | एडिट / डिलीट
 * with Edit (✏️) & Delete (🗑️) on EVERY row AND individual clickable payment lines!
 */
@Composable
fun PartyKhataStatementDetail(
    party: PartyDirectoryItem,
    firmName: String,
    onBack: () -> Unit,
    onSharePdf: () -> Unit,
    onRenameParty: (newName: String) -> Unit = {},
    onEditBhada: (BhadaEntry) -> Unit,
    onEditBhadaWithPayments: (BhadaEntry, List<SupplierEntry>) -> Unit = { b, _ -> onEditBhada(b) },
    onAddPartyJama: (dateIso: String, cashAmt: Double, phonePeAmt: Double, bankAmt: Double, note: String) -> Unit = { _, _, _, _, _ -> },
    onDeleteBhada: (String) -> Unit,
    onEditSupplierEntry: (SupplierEntry) -> Unit,
    onDeleteSupplierEntry: (String) -> Unit,
    onDeleteAllPartyRecords: (partyName: String, bhadaIds: List<String>, supplierEntryIds: List<String>) -> Unit
) {
    BackHandler { onBack() }

    val semantic = LocalTruckSemanticColors.current
    var pendingDeleteBhada by remember { mutableStateOf<BhadaEntry?>(null) }
    var pendingDeleteSupplierEntry by remember { mutableStateOf<SupplierEntry?>(null) }
    var activePaymentAction by remember { mutableStateOf<SupplierEntry?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showBakayaJamaDialog by remember { mutableStateOf(false) }

    // Build chronological statement rows preserving EVERY individual payment line (just like the screenshot)
    val statementRows = remember(party.bhadaEntries, party.supplierEntries) {
        val ownerTrips = party.bhadaEntries.filter { it.collectedByRole == UserRoles.OWNER }
        val driverTrips = party.bhadaEntries.filter { it.collectedByRole != UserRoles.OWNER }
        val ownerDates = ownerTrips.map { it.dateIso }.toSet()

        val validSupBills = party.supplierEntries.filter {
            it.entryType == SupplierEntryTypes.BILL &&
                (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
        }
        val validSupPayments = party.supplierEntries.filter {
            it.entryType == SupplierEntryTypes.PAYMENT &&
                (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
        }

        val allTrips = buildList<Triple<String, Long, StatementActionTarget>> {
            ownerTrips.forEach { add(Triple(it.dateIso, it.dateMillis, StatementActionTarget.TripBhada(it))) }
            validSupBills.forEach { add(Triple(it.dateIso, it.dateMillis, StatementActionTarget.SupplierRecord(it))) }
            driverTrips.filter { it.dateIso !in ownerDates }.forEach {
                add(Triple(it.dateIso, it.dateMillis, StatementActionTarget.TripBhada(it)))
            }
        }

        val allDates = (allTrips.map { it.first } + validSupPayments.map { it.dateIso }).distinct().sorted()
        val rows = mutableListOf<PartyStatementDisplayRow>()

        allDates.forEach { dateIso ->
            val dateTrips = allTrips.filter { it.first == dateIso }.sortedBy { it.second }
            val datePays = validSupPayments.filter { it.dateIso == dateIso }.sortedBy { it.dateMillis }

            if (dateTrips.isEmpty()) {
                // Payment-only row ("जमा प्राप्त | — | — | Cash/PhonePe...")
                if (datePays.isNotEmpty()) {
                    rows += PartyStatementDisplayRow(
                        key = "payrow_$dateIso",
                        dateIso = dateIso,
                        isFirstOfDate = true,
                        materialLabel = "जमा प्राप्त",
                        routeSubLabel = "",
                        weightRateLabel = "—",
                        totalAmount = 0.0,
                        paymentsOnRow = datePays,
                        primaryTarget = StatementActionTarget.SupplierRecord(datePays.first())
                    )
                }
            } else {
                dateTrips.forEachIndexed { idx, (_, _, target) ->
                    // Distribute same-date payments across rows cleanly without ever double-counting
                    val paysForRow = when {
                        dateTrips.size == 1 -> datePays
                        idx < dateTrips.lastIndex -> listOfNotNull(datePays.getOrNull(idx))
                        else -> if (datePays.size > idx) datePays.subList(idx, datePays.size) else emptyList()
                    }
                    when (target) {
                        is StatementActionTarget.TripBhada -> {
                            val b = target.bhada
                            val cleanRoute = DriverTruckCodec.stripPaymentModeTag(b.routeNote)
                            val decoded = RouteLocationCodec.decode(cleanRoute)
                            val matLabel = SupplierLedgerMatcher.materialToHindiLabel(b.materialType)
                                .ifBlank { "माल / ट्रिप" }
                            val routeSub = listOf(decoded.loadingLocation, decoded.unloadingLocation)
                                .filter { it.isNotBlank() }
                                .joinToString(" → ")
                            val wtRate = if (b.billingMode == BhadaBillingModes.PER_TON && b.weightTons > 0.0 && b.ratePerTon > 0.0) {
                                "${fmtCompactWt(b.weightTons)}×${fmtRt(b.ratePerTon)}"
                            } else "—"
                            rows += PartyStatementDisplayRow(
                                key = "bhada_${b.id}",
                                dateIso = dateIso,
                                isFirstOfDate = idx == 0,
                                materialLabel = matLabel,
                                routeSubLabel = routeSub,
                                weightRateLabel = wtRate,
                                totalAmount = b.amount,
                                paymentsOnRow = paysForRow,
                                primaryTarget = target
                            )
                        }
                        is StatementActionTarget.SupplierRecord -> {
                            val se = target.entry
                            rows += PartyStatementDisplayRow(
                                key = "supbill_${se.id}",
                                dateIso = dateIso,
                                isFirstOfDate = idx == 0,
                                materialLabel = SupplierLedgerMatcher.materialToHindiLabel(se.itemTitle).ifBlank { se.itemTitle },
                                routeSubLabel = "",
                                weightRateLabel = se.billNumber.takeIf { it.isNotBlank() }?.let { "बिल #$it" } ?: "पार्टी बिल",
                                totalAmount = se.amount,
                                paymentsOnRow = paysForRow,
                                primaryTarget = target
                            )
                        }
                    }
                }
            }
        }
        rows
    }

    val latestDateLabel = statementRows.lastOrNull()?.dateIso?.let { fmtShortDate(it) }.orEmpty()
    val isAdvance = party.balanceDue < -0.5

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Action Bar: Back to Party List + Share PDF + Bulk Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.height(40.dp).testTag("party_detail_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("सभी पार्टी", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyHeader, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(40.dp).testTag("party_detail_share_pdf_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("PDF शेयर", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
                if (party.bhadaEntries.isNotEmpty() || party.supplierEntries.isNotEmpty()) {
                    IconButton(
                        onClick = { showBulkDeleteConfirm = true },
                        modifier = Modifier.size(40.dp).testTag("party_detail_clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "पूरी पार्टी की एंट्री हटाएं",
                            tint = DangerRed
                        )
                    }
                }
            }
        }

        // Exact Statement Title Header ("खाता विवरण — राकेश") — High contrast in BOTH Light & Dark Mode + 1-Tap Rename!
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "खाता विवरण — ${party.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showRenameDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("party_detail_rename_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "पार्टी का नाम बदलें", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("नाम बदलें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = "माल आपूर्ति एवं जमा राशि (PhonePe व Cash) का विवरण • $firmName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
        }

        // Full Mobile-Width Navy Statement Table (ZERO horizontal scrolling — all 5 columns fit cleanly on screen!)
        if (statementRows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "इस पार्टी की अभी कोई माल ट्रिप या जमा एंट्री नहीं है।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showBakayaJamaDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CashGreen, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("party_bakaya_jama_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("बकाया / एडवांस जमा करें (Cash / PhonePe)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NavyHeader.copy(alpha = 0.45f)),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party_khata_statement_table")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "पूरा खाता एक स्क्रीन पर • किसी भी जमा राशि या ✏️/🗑️ पर टैप कर एडिट/डिलीट करें",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = NavyHeader,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavyHeader.copy(alpha = 0.08f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )

                    // Navy Table Header Row (Fits 100% mobile width!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavyHeader)
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatementHeaderCell("दिनांक", Modifier.weight(ColDateWeight))
                        StatementHeaderCell("माल व भाव", Modifier.weight(ColMatWeight))
                        StatementHeaderCell("राशि ₹", Modifier.weight(ColAmtWeight), TextAlign.End)
                        StatementHeaderCell("जमा विवरण", Modifier.weight(ColPayWeight))
                        StatementHeaderCell("एडिट", Modifier.weight(ColActionWeight), TextAlign.Center)
                    }

                    // Data Rows
                    statementRows.forEachIndexed { idx, row ->
                        val rowBg = if (idx % 2 == 1) Color(0xFFF8FAFC) else Color.White
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .border(0.5.dp, GridLine)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Compact Date ("4-11-26" — single line, zero wrap!)
                            Text(
                                text = if (row.isFirstOfDate) fmtCompactDate(row.dateIso) else "",
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier
                                    .weight(ColDateWeight)
                                    .padding(horizontal = 2.dp)
                            )

                            // 2. Material + Weight×Rate stacked cleanly
                            Column(
                                modifier = Modifier
                                    .weight(ColMatWeight)
                                    .padding(horizontal = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = row.materialLabel,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (row.totalAmount <= 0.0) CashGreen else Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (row.weightRateLabel != "—") {
                                    Text(
                                        text = row.weightRateLabel,
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (row.routeSubLabel.isNotBlank()) {
                                    Text(
                                        text = row.routeSubLabel,
                                        fontSize = 8.5.sp,
                                        lineHeight = 10.sp,
                                        color = Color(0xFF64748B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // 3. Total Amount (₹)
                            Text(
                                text = if (row.totalAmount > 0.0) fmtIndian(row.totalAmount) else "—",
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A),
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .weight(ColAmtWeight)
                                    .padding(horizontal = 2.dp)
                            )

                            // 4. जमा विवरण — Stacked Cash (green) & PhonePe (blue) lines; tap to Edit/Delete!
                            Column(
                                modifier = Modifier
                                    .weight(ColPayWeight)
                                    .padding(horizontal = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (row.paymentsOnRow.isEmpty()) {
                                    Text("—", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                } else {
                                    row.paymentsOnRow.forEachIndexed { pIdx, pay ->
                                        if (pIdx > 0) {
                                            HorizontalDivider(color = GridLine, thickness = 0.5.dp)
                                        }
                                        val cat = SupplierLedgerMatcher.classifyPaymentCategory("${pay.itemTitle} ${pay.note}")
                                        val (shortLabel, col) = when (cat) {
                                            "UPI" -> "PhonePe" to PhonePeBlue
                                            "BANK" -> "Bank" to BankIndigo
                                            else -> "Cash" to CashGreen
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { activePaymentAction = pay }
                                                .padding(vertical = 1.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = shortLabel,
                                                fontSize = 9.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = col,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = "₹${fmtIndian(pay.amount)}",
                                                fontSize = 9.5.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            // 5. LAST COLUMN: Compact stacked Edit (✏️) & Delete (🗑️) — ALWAYS visible!
                            Column(
                                modifier = Modifier
                                    .weight(ColActionWeight)
                                    .padding(horizontal = 1.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 22.dp)
                                        .clickable {
                                            when (val t = row.primaryTarget) {
                                                is StatementActionTarget.TripBhada -> onEditBhadaWithPayments(t.bhada, row.paymentsOnRow)
                                                is StatementActionTarget.SupplierRecord -> onEditSupplierEntry(t.entry)
                                            }
                                        }
                                        .testTag("party_row_edit_${row.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "एंट्री एडिट करें",
                                        tint = PhonePeBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 22.dp)
                                        .clickable {
                                            when (val t = row.primaryTarget) {
                                                is StatementActionTarget.TripBhada -> pendingDeleteBhada = t.bhada
                                                is StatementActionTarget.SupplierRecord -> pendingDeleteSupplierEntry = t.entry
                                            }
                                        }
                                        .testTag("party_row_delete_${row.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "एंट्री डिलीट करें",
                                        tint = DangerRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exact 3-Box Summary Footer matching Screenshot 1!
            Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                color = Color(0xFFF8FAFC),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (latestDateLabel.isNotBlank()) "कुल माल राशि ($latestDateLabel तक)" else "कुल माल राशि",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF334155)
                        )
                        Text(
                            text = "₹ ${fmtIndian(party.totalMalAmount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    HorizontalDivider(color = GridLine)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "कुल जमा",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155)
                            )
                            Text(
                                text = "PhonePe/UPI: ₹ ${fmtIndian(party.totalPhonePePaid)} + Cash: ₹ ${fmtIndian(party.totalCashPaid)}" +
                                    if (party.totalBankPaid > 0.0) " + Bank: ₹ ${fmtIndian(party.totalBankPaid)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                        }
                        Text(
                            text = "₹ ${fmtIndian(party.totalPaid)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    HorizontalDivider(color = GridLine)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isAdvance) "एडवांस जमा" else "शेष बकाया",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdvance || party.balanceDue <= 0.5) CashGreen else DangerRed
                        )
                        Text(
                            text = "₹ ${fmtIndian(abs(party.balanceDue))}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isAdvance || party.balanceDue <= 0.5) CashGreen else DangerRed
                        )
                    }
                    HorizontalDivider(color = GridLine)
                    Button(
                        onClick = { showBakayaJamaDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CashGreen, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("party_bakaya_jama_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "बकाया जमा करें (Cash + PhonePe)",
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        text = "अगले महीने या एक साथ बकाया जमा करने पर पुराने हिसाब में ऑटो जुड़ जाएगा",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color(0xFF475569),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Delete Trip Confirmation Dialog
    pendingDeleteBhada?.let { b ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBhada = null },
            title = { Text("ट्रिप एंट्री डिलीट करें?", fontWeight = FontWeight.Bold) },
            text = {
                Text("${fmtShortDate(b.dateIso)} • ${SupplierLedgerMatcher.materialToHindiLabel(b.materialType).ifBlank { b.partyName }} • ${InrFormatter.format(b.amount)} को हमेशा के लिए हटाना चाहते हैं?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBhada(b.id)
                        pendingDeleteBhada = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White)
                ) { Text("डिलीट करें") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBhada = null }) { Text("रद्द करें") }
            }
        )
    }

    // Delete Payment / SupplierEntry Confirmation Dialog
    pendingDeleteSupplierEntry?.let { se ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSupplierEntry = null },
            title = { Text("जमा / बिल एंट्री डिलीट करें?", fontWeight = FontWeight.Bold) },
            text = {
                Text("${fmtShortDate(se.dateIso)} • ${se.itemTitle} • ${InrFormatter.format(se.amount)} को हमेशा के लिए हटाना चाहते हैं?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSupplierEntry(se.id)
                        pendingDeleteSupplierEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White)
                ) { Text("डिलीट करें") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSupplierEntry = null }) { Text("रद्द करें") }
            }
        )
    }

    // Quick Edit / Delete Dialog when tapping any Cash / PhonePe payment line
    activePaymentAction?.let { pay ->
        val cat = SupplierLedgerMatcher.classifyPaymentCategory("${pay.itemTitle} ${pay.note}")
        val modeLabel = when (cat) {
            "UPI" -> "PhonePe / UPI"
            "BANK" -> "Bank"
            else -> "Cash (नकद)"
        }
        AlertDialog(
            onDismissRequest = { activePaymentAction = null },
            title = { Text("जमा एंट्री ($modeLabel)", fontWeight = FontWeight.Bold) },
            text = {
                Text("${fmtShortDate(pay.dateIso)} • ${InrFormatter.format(pay.amount)}\n${pay.note.ifBlank { pay.itemTitle }}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        activePaymentAction = null
                        onEditSupplierEntry(pay)
                    }
                ) { Text("एडिट करें") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            activePaymentAction = null
                            pendingDeleteSupplierEntry = pay
                        }
                    ) { Text("डिलीट करें", color = DangerRed, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { activePaymentAction = null }) { Text("बंद करें") }
                }
            }
        )
    }

    // Rename Party Dialog
    if (showRenameDialog) {
        RenamePartyDialog(
            currentName = party.displayName,
            onDismiss = { showRenameDialog = false },
            onConfirmRename = { newName ->
                onRenameParty(newName)
                showRenameDialog = false
            }
        )
    }

    // Bulk Clear Party Records Confirmation Dialog
    if (showBulkDeleteConfirm) {
        val totalCnt = party.bhadaEntries.size + party.supplierEntries.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("${party.displayName} का पूरा हिसाब डिलीट करें?", fontWeight = FontWeight.Bold) },
            text = {
                Text("इस पार्टी की कुल $totalCnt एंट्री (${party.bhadaEntries.size} ट्रिप + ${party.supplierEntries.size} जमा/बिल) डिलीट हो जाएंगी। क्या आप पक्का हटाना चाहते हैं?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllPartyRecords(
                            party.displayName,
                            party.bhadaEntries.map { it.id },
                            party.supplierEntries.map { it.id }
                        )
                        showBulkDeleteConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White)
                ) { Text("सभी डिलीट करें") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("रद्द करें") }
            }
        )
    }

    // Next-Month / Lump-Sum Bakaya Jama Dialog (Cash + PhonePe + Bank together!)
    if (showBakayaJamaDialog) {
        AddPartyJamaPaymentDialog(
            partyName = party.displayName,
            currentBalanceDue = party.balanceDue,
            onDismiss = { showBakayaJamaDialog = false },
            onSave = { dateIso, cashAmt, phonePeAmt, bankAmt, note ->
                onAddPartyJama(dateIso, cashAmt, phonePeAmt, bankAmt, note)
                showBakayaJamaDialog = false
            }
        )
    }
}

@Composable
private fun RenamePartyDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    var nameText by remember(currentName) {
        mutableStateOf(if (currentName.equals("Old Hisab Party", ignoreCase = true)) "" else currentName)
    }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("पार्टी का नाम बदलें", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "नया नाम डालें — इस पार्टी की सभी ट्रिप और जमा एंट्री पर नया नाम तुरंत अपडेट हो जाएगा।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = {
                        nameText = it
                        err = null
                    },
                    label = { Text("पार्टी का सही नाम *") },
                    placeholder = { Text("जैसे: राकेश / मुकेश") },
                    isError = err != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_party_name_input")
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = nameText.trim()
                    if (clean.length < 2) {
                        err = "कृपया सही नाम लिखें (कम से कम 2 अक्षर)"
                    } else {
                        onConfirmRename(clean)
                    }
                },
                modifier = Modifier.testTag("rename_party_confirm_button")
            ) { Text("नाम सेव करें") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

@Composable
private fun StatementHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 2.dp)
    )
}

/**
 * Lump-Sum / Next-Month Bakaya Jama Dialog — lets Owner record Cash, PhonePe/UPI, and/or Bank
 * payments together on any date (including next month) so it settles into the party's existing Khata.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPartyJamaPaymentDialog(
    partyName: String,
    currentBalanceDue: Double,
    onDismiss: () -> Unit,
    onSave: (dateIso: String, cashAmt: Double, phonePeAmt: Double, bankAmt: Double, note: String) -> Unit
) {
    var dateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var cashText by remember { mutableStateOf("") }
    var phonePeText by remember { mutableStateOf("") }
    var bankText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    val cashVal = cashText.toDoubleOrNull() ?: 0.0
    val phonePeVal = phonePeText.toDoubleOrNull() ?: 0.0
    val bankVal = bankText.toDoubleOrNull() ?: 0.0
    val enteringTotal = cashVal + phonePeVal + bankVal
    val remainingAfter = currentBalanceDue - enteringTotal

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("बकाया जमा करें", fontWeight = FontWeight.ExtraBold)
                Text(
                    text = partyName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (currentBalanceDue > 0.5) DangerRed.copy(alpha = 0.09f) else CashGreen.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (currentBalanceDue > 0.5) DangerRed.copy(alpha = 0.35f) else CashGreen.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentBalanceDue > 0.5) "मौजूदा शेष बकाया" else "मौजूदा एडवांस जमा",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (currentBalanceDue > 0.5) DangerRed else CashGreen
                        )
                        Text(
                            text = "₹ ${fmtIndian(abs(currentBalanceDue))}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (currentBalanceDue > 0.5) DangerRed else CashGreen
                        )
                    }
                }

                if (currentBalanceDue > 0.5) {
                    val dueRounded = currentBalanceDue.roundToLong().toString()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = cashText == dueRounded && phonePeText.isBlank(),
                            onClick = {
                                cashText = dueRounded
                                phonePeText = ""
                                bankText = ""
                                err = null
                            },
                            label = { Text("पूरा Cash भरें", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = phonePeText == dueRounded && cashText.isBlank(),
                            onClick = {
                                phonePeText = dueRounded
                                cashText = ""
                                bankText = ""
                                err = null
                            },
                            label = { Text("पूरा PhonePe भरें", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                DatePickerField(
                    label = "जमा तारीख (आज / अगला महीना)",
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                Text(
                    text = "जमा राशि (दोनों एक साथ डाल सकते हैं)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cashText,
                        onValueChange = {
                            cashText = it.filter { c -> c.isDigit() || c == '.' }
                            err = null
                        },
                        label = { Text("Cash (नकद) ₹", color = CashGreen, fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bakaya_jama_cash_input")
                    )
                    OutlinedTextField(
                        value = phonePeText,
                        onValueChange = {
                            phonePeText = it.filter { c -> c.isDigit() || c == '.' }
                            err = null
                        },
                        label = { Text("PhonePe / UPI ₹", color = PhonePeBlue, fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bakaya_jama_phonepe_input")
                    )
                }

                OutlinedTextField(
                    value = bankText,
                    onValueChange = {
                        bankText = it.filter { c -> c.isDigit() || c == '.' }
                        err = null
                    },
                    label = { Text("Bank / NEFT ₹ (Optional)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bakaya_jama_bank_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("विवरण / नोट (Optional)") },
                    placeholder = { Text("पिछला बकाया जमा") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (enteringTotal > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NavyHeader.copy(alpha = 0.07f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("अभी कुल जमा:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "₹ ${fmtIndian(enteringTotal)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CashGreen
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = when {
                                        remainingAfter < -0.5 -> "नया एडवांस जमा:"
                                        remainingAfter <= 0.5 -> "हिसाब स्थिति:"
                                        else -> "नया शेष बकाया:"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when {
                                        remainingAfter < -0.5 -> "₹ ${fmtIndian(abs(remainingAfter))}"
                                        remainingAfter <= 0.5 -> "पूरा हिसाब क्लियर (₹0)"
                                        else -> "₹ ${fmtIndian(remainingAfter)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (remainingAfter <= 0.5) CashGreen else DangerRed
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (enteringTotal <= 0.0) {
                        err = "कृपया Cash, PhonePe या Bank की राशि डालें"
                    } else {
                        onSave(dateIso, cashVal, phonePeVal, bankVal, noteText.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CashGreen, contentColor = Color.White),
                modifier = Modifier.testTag("bakaya_jama_save_button")
            ) { Text("जमा सेव करें", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

/**
 * Full Edit Dialog for any Trip / BhadaEntry — lets Owner edit Party Name, Date, Material,
 * Loading/Unloading Location, Weight x Rate (auto-computes Total), Total Amount, BOTH Cash &
 * PhonePe/UPI payments on that row, and Note!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditBhadaEntryDialog(
    entry: BhadaEntry,
    trucks: List<Truck>,
    existingRowPayments: List<SupplierEntry> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        entryId: String,
        truck: Truck?,
        partyName: String,
        materialType: String,
        loadingLocation: String,
        unloadingLocation: String,
        extraNote: String,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        amount: Double,
        collectionType: String,
        dateIso: String
    ) -> Unit,
    onSaveWithPayments: ((
        entryId: String,
        truck: Truck?,
        partyName: String,
        materialType: String,
        loadingLocation: String,
        unloadingLocation: String,
        extraNote: String,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        amount: Double,
        collectionType: String,
        dateIso: String,
        existingCashEntry: SupplierEntry?,
        newCashAmount: Double,
        existingPhonePeEntry: SupplierEntry?,
        newPhonePeAmount: Double
    ) -> Unit)? = null
) {
    val decoded = remember(entry.id) {
        RouteLocationCodec.decode(DriverTruckCodec.stripPaymentModeTag(entry.routeNote))
    }
    val existingCashEntry = remember(entry.id, existingRowPayments) {
        existingRowPayments.firstOrNull { pay ->
            val cat = SupplierLedgerMatcher.classifyPaymentCategory("${pay.itemTitle} ${pay.note}")
            cat != "UPI" && cat != "BANK"
        }
    }
    val existingPhonePeEntry = remember(entry.id, existingRowPayments) {
        existingRowPayments.firstOrNull { pay ->
            SupplierLedgerMatcher.classifyPaymentCategory("${pay.itemTitle} ${pay.note}") == "UPI"
        }
    }
    fun fmtInitialAmt(value: Double?): String {
        if (value == null || value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.roundToLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    var selectedTruck by remember { mutableStateOf(trucks.firstOrNull { it.id == entry.truckId } ?: trucks.firstOrNull()) }
    var partyName by remember { mutableStateOf(entry.partyName) }
    var dateIso by remember { mutableStateOf(entry.dateIso.ifBlank { DateUtils.todayIso() }) }
    var materialType by remember { mutableStateOf(entry.materialType) }
    var loadingLoc by remember { mutableStateOf(decoded.loadingLocation) }
    var unloadingLoc by remember { mutableStateOf(decoded.unloadingLocation) }
    var extraNote by remember { mutableStateOf(decoded.extraNote) }
    var weightText by remember { mutableStateOf(if (entry.weightTons > 0.0) fmtWt(entry.weightTons) else "") }
    var rateText by remember { mutableStateOf(if (entry.ratePerTon > 0.0) fmtRt(entry.ratePerTon) else "") }
    var amountText by remember { mutableStateOf(fmtInitialAmt(entry.amount)) }
    var cashAmountText by remember(existingCashEntry?.id) { mutableStateOf(fmtInitialAmt(existingCashEntry?.amount)) }
    var phonePeAmountText by remember(existingPhonePeEntry?.id) { mutableStateOf(fmtInitialAmt(existingPhonePeEntry?.amount)) }
    var err by remember { mutableStateOf<String?>(null) }

    val cashPreview = cashAmountText.toDoubleOrNull() ?: 0.0
    val phonePePreview = phonePeAmountText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ट्रिप व जमा विवरण एडिट करें", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text("पार्टी का नाम *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_bhada_party_input")
                )

                DatePickerField(
                    label = "दिनांक (Date)",
                    dateIso = dateIso,
                    onDateSelected = { dateIso = it }
                )

                Text("माल का विवरण (सामान)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MaterialTypes.PRESETS.forEach { (presetKey, presetLabel) ->
                        FilterChip(
                            selected = materialType.equals(presetKey, ignoreCase = true),
                            onClick = { materialType = presetKey },
                            label = { Text(presetLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = materialType,
                    onValueChange = { materialType = it },
                    label = { Text("माल का नाम (जैसे: सफेद डस्ट / 20 mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            weightText = clean
                            val w = clean.toDoubleOrNull() ?: 0.0
                            val r = rateText.toDoubleOrNull() ?: 0.0
                            if (w > 0.0 && r > 0.0) {
                                amountText = (w * r).roundToLong().toString()
                            }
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
                            if (w > 0.0 && r > 0.0) {
                                amountText = (w * r).roundToLong().toString()
                            }
                        },
                        label = { Text("भाव / रेट (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("कुल राशि (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("edit_bhada_amount_input")
                )

                // BOTH Cash (नकद) AND PhonePe / UPI editable right inside Trip Edit!
                if (onSaveWithPayments != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NavyHeader.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, NavyHeader.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "जमा विवरण (Cash + PhonePe)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NavyHeader
                                )
                                if (cashPreview + phonePePreview > 0.0) {
                                    Text(
                                        text = "कुल ₹${fmtIndian(cashPreview + phonePePreview)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CashGreen
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cashAmountText,
                                    onValueChange = { cashAmountText = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text("Cash (नकद) ₹", color = CashGreen, fontWeight = FontWeight.Bold) },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("edit_bhada_cash_input")
                                )
                                OutlinedTextField(
                                    value = phonePeAmountText,
                                    onValueChange = { phonePeAmountText = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text("PhonePe / UPI ₹", color = PhonePeBlue, fontWeight = FontWeight.Bold) },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("edit_bhada_phonepe_input")
                                )
                            }
                            Text(
                                text = "दोनों में से जो जमा आया है डालें (खाली या 0 छोड़ने पर वह भुगतान हट जाएगा)",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = loadingLoc,
                        onValueChange = { loadingLoc = it },
                        label = { Text("लोडिंग स्थान") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unloadingLoc,
                        onValueChange = { unloadingLoc = it },
                        label = { Text("अनलोडिंग स्थान") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (trucks.size > 1) {
                    Text("गाड़ी चुनें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        trucks.forEach { t ->
                            FilterChip(
                                selected = selectedTruck?.id == t.id,
                                onClick = { selectedTruck = t },
                                label = { Text(t.truckNumber, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = extraNote,
                    onValueChange = { extraNote = it },
                    label = { Text("नोट (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val w = weightText.toDoubleOrNull() ?: 0.0
                    val r = rateText.toDoubleOrNull() ?: 0.0
                    val newCash = cashAmountText.toDoubleOrNull() ?: 0.0
                    val newPhonePe = phonePeAmountText.toDoubleOrNull() ?: 0.0
                    when {
                        partyName.isBlank() -> err = "पार्टी का नाम लिखें"
                        amt <= 0.0 -> err = "सही राशि (₹) डालें"
                        else -> {
                            val mode = if (w > 0.0 && r > 0.0) BhadaBillingModes.PER_TON else BhadaBillingModes.FIXED
                            if (onSaveWithPayments != null) {
                                onSaveWithPayments(
                                    entry.id,
                                    selectedTruck,
                                    partyName.trim(),
                                    materialType.trim(),
                                    loadingLoc.trim(),
                                    unloadingLoc.trim(),
                                    extraNote.trim(),
                                    mode,
                                    w,
                                    r,
                                    amt,
                                    entry.collectionType,
                                    dateIso,
                                    existingCashEntry,
                                    newCash,
                                    existingPhonePeEntry,
                                    newPhonePe
                                )
                            } else {
                                onSave(
                                    entry.id,
                                    selectedTruck,
                                    partyName.trim(),
                                    materialType.trim(),
                                    loadingLoc.trim(),
                                    unloadingLoc.trim(),
                                    extraNote.trim(),
                                    mode,
                                    w,
                                    r,
                                    amt,
                                    entry.collectionType,
                                    dateIso
                                )
                            }
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("edit_bhada_save_button")
            ) { Text("अपडेट करें") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

private fun fmtShortDate(iso: String): String {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return iso
    val y = parts[0]
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].toIntOrNull() ?: return iso
    return "$d-$m-$y"
}

private fun fmtCompactDate(iso: String): String {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return iso
    val y = parts[0].takeLast(2)
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].toIntOrNull() ?: return iso
    return "$d-$m-$y"
}

private fun fmtWt(tons: Double): String {
    return if (tons % 1.0 == 0.0) tons.toLong().toString()
    else String.format(Locale.US, "%.3f", tons)
}

private fun fmtCompactWt(tons: Double): String {
    return if (tons % 1.0 == 0.0) tons.toLong().toString()
    else String.format(Locale.US, "%.3f", tons).trimEnd('0').trimEnd('.')
}

private fun fmtRt(rate: Double): String {
    return if (rate % 1.0 == 0.0) rate.toLong().toString()
    else String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
}

private fun fmtIndian(amount: Double): String {
    val rounded = abs(amount).roundToLong()
    val s = rounded.toString()
    if (s.length <= 3) return s
    val last3 = s.takeLast(3)
    val prefix = s.dropLast(3)
    val grouped = prefix.reversed().chunked(2).joinToString(",").reversed()
    return "$grouped,$last3"
}
