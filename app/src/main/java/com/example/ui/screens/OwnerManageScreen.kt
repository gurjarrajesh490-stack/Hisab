package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AccessStatus
import com.example.model.FleetSummary
import com.example.model.FleetWorkspace
import com.example.model.ManageSection
import com.example.model.OwnerWithdrawal
import com.example.model.PartnerProfitBreakdown
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffCashSummary
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.BhadaEntry
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PartyDirectoryRowCard
import com.example.ui.components.PartyKhataStatementDetail
import com.example.ui.components.PartyOldBillsAutoCard
import com.example.ui.components.PlayComplianceAccountCard
import com.example.ui.components.buildPartyDirectory
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AutoEmiManager
import com.example.util.DateUtils
import com.example.util.DriverTruckCodec
import com.example.util.InrFormatter
import com.example.util.LocalAppStrings
import com.example.util.StaffSalaryTagHelper

@Composable
fun OwnerManageScreen(
    workspace: FleetWorkspace,
    summary: FleetSummary,
    staffList: List<StaffAccess>,
    supplierList: List<SupplierAccess>,
    supplierEntries: List<SupplierEntry>,
    bhadaEntries: List<BhadaEntry> = emptyList(),
    trucks: List<com.example.model.Truck> = emptyList(),
    withdrawals: List<OwnerWithdrawal>,
    onTapAddStaff: () -> Unit,
    onEditStaffSalary: (StaffAccess) -> Unit,
    onPayStaffSalary: (StaffAccess, StaffCashSummary?) -> Unit,
    onApproveStaff: (StaffAccess) -> Unit,
    onRejectStaff: (StaffAccess) -> Unit,
    onBlockStaff: (StaffAccess) -> Unit,
    onTapAddSupplier: () -> Unit,
    onEditSupplier: (SupplierAccess) -> Unit,
    onApproveSupplier: (SupplierAccess) -> Unit,
    onRejectSupplier: (SupplierAccess) -> Unit,
    onBlockSupplier: (SupplierAccess) -> Unit,
    onSharePartyLedgerPdf: (SupplierAccess) -> Unit = {},
    onSharePartyLedgerPdfByName: (partyName: String, supplierId: String, supplierEmail: String) -> Unit = { _, _, _ -> },
    onAddPartyOrder: (
        partyName: String,
        supplierId: String,
        supplierEmail: String,
        truck: com.example.model.Truck?,
        dateIso: String,
        loadingLocation: String,
        unloadingLocation: String,
        materialType: String,
        quantityTons: Double,
        ratePerTon: Double,
        gstPercent: Double,
        totalAmount: Double,
        cashReceived: Double,
        phonePeReceived: Double,
        extraNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onEditBhada: (BhadaEntry) -> Unit = {},
    onEditBhadaWithPayments: (BhadaEntry, List<SupplierEntry>) -> Unit = { b, _ -> onEditBhada(b) },
    onAddPartyJama: (partyName: String, supplierEmail: String, dateIso: String, cashAmt: Double, phonePeAmt: Double, bankAmt: Double, note: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteBhada: (String) -> Unit = {},
    onEditSupplierEntry: (SupplierEntry) -> Unit = {},
    onDeleteSupplierEntry: (String) -> Unit = {},
    onDeletePartyAllRecords: (partyName: String, bhadaIds: List<String>, supplierEntryIds: List<String>) -> Unit = { _, _, _ -> },
    onRenamePartyRecords: (oldName: String, newName: String, bhadaIds: List<String>, supplierEntryIds: List<String>, linkedSupplierId: String) -> Unit = { _, _, _, _, _ -> },
    onTapAddPartner: () -> Unit,
    onDeletePartner: (String) -> Unit,
    onShareAllPartiesBillPdf: (PartnerProfitBreakdown?) -> Unit = {},
    onTapAddOwnerNikasi: () -> Unit,
    onEditOwnerNikasi: (OwnerWithdrawal) -> Unit,
    onDeleteOwnerNikasi: (String) -> Unit,
    activeSection: ManageSection = ManageSection.STAFF,
    onSelectSection: (ManageSection) -> Unit = {},
    isDeviceOnline: Boolean = true,
    hasPendingBackup: Boolean = false,
    lastBackupMillis: Long = 0L,
    isAutoSyncing: Boolean = false,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
    onViewParchiPhoto: (title: String, base64: String) -> Unit = { _, _ -> },
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    var selectedPartyKey by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(activeSection) {
        if (activeSection != ManageSection.SUPPLIERS) {
            selectedPartyKey = null
        }
    }

    val partyDirectory = remember(supplierList, bhadaEntries, supplierEntries) {
        buildPartyDirectory(
            suppliers = supplierList,
            bhadaEntries = bhadaEntries,
            supplierEntries = supplierEntries
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.manageHeading, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${workspace.firmName} • ${workspace.ownerEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageSwitcherPill(
                        onClick = onOpenLanguagePicker,
                        onDarkBackground = false
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(44.dp).testTag("owner_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.logout, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.logout, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }

        // Segmented Tabs: Staff | Suppliers | Partners | Owner Nikasi
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ManageSection.entries.forEachIndexed { idx, section ->
                    SegmentedButton(
                        selected = activeSection == section,
                        onClick = { onSelectSection(section) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = ManageSection.entries.size),
                        modifier = Modifier.testTag("manage_segment_${section.name.lowercase()}")
                    ) {
                        Text(section.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        when (activeSection) {
            ManageSection.STAFF -> {
                if (staffList.isNotEmpty()) {
                    item(key = "all_staff_salary_overview") {
                        AllStaffSalaryOverviewCard(
                            staffList = staffList,
                            staffCashSummaries = summary.staffCashSummaries,
                            onPayStaffSalary = onPayStaffSalary
                        )
                    }
                }

                item {
                    Button(
                        onClick = onTapAddStaff,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("manage_add_staff_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "+ नया स्टाफ / ड्राइवर जोड़ें (बिना ईमेल भी)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                    }
                }

                if (staffList.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "अभी कोई स्टाफ / ड्राइवर नहीं जुड़ा है। ऊपर बटन दबाकर नाम व सैलरी प्लान जोड़ें — ड्राइवर का ईमेल / लॉगिन ज़रूरी नहीं है।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(staffList, key = { it.id }) { staff ->
                        val cash = summary.staffCashSummaries.firstOrNull {
                            it.staffId == staff.id ||
                                (staff.email.isNotBlank() && it.staffEmail.equals(staff.email, ignoreCase = true))
                        }
                        StaffAccessCard(
                            staff = staff,
                            cashSummary = cash,
                            onEditSalary = { onEditStaffSalary(staff) },
                            onPaySalary = { onPayStaffSalary(staff, cash) },
                            onApprove = { onApproveStaff(staff) },
                            onReject = { onRejectStaff(staff) },
                            onBlock = { onBlockStaff(staff) }
                        )
                    }
                }
            }

            ManageSection.SUPPLIERS -> {
                val selectedParty = selectedPartyKey?.let { key ->
                    partyDirectory.firstOrNull { it.key == key }
                }

                if (selectedParty != null) {
                    item(key = "party_khata_detail_${selectedParty.key}") {
                        PartyKhataStatementDetail(
                            party = selectedParty,
                            firmName = workspace.firmName,
                            trucks = trucks,
                            onBack = { selectedPartyKey = null },
                            onSharePdf = {
                                onSharePartyLedgerPdfByName(
                                    selectedParty.displayName,
                                    selectedParty.linkedSupplier?.id.orEmpty(),
                                    selectedParty.supplierEmail
                                )
                            },
                            onRenameParty = { newName ->
                                onRenamePartyRecords(
                                    selectedParty.displayName,
                                    newName,
                                    selectedParty.bhadaEntries.map { it.id },
                                    selectedParty.supplierEntries.map { it.id },
                                    selectedParty.linkedSupplier?.id.orEmpty()
                                )
                                selectedPartyKey = newName.trim().lowercase(java.util.Locale.US).replace(Regex("\\s+"), " ")
                            },
                            onAddPartyOrder = { truck, dateIso, loadLoc, unloadLoc, mat, qty, rate, gst, total, cash, phonePe, note ->
                                onAddPartyOrder(
                                    selectedParty.displayName,
                                    selectedParty.linkedSupplier?.id.orEmpty(),
                                    selectedParty.supplierEmail,
                                    truck,
                                    dateIso,
                                    loadLoc,
                                    unloadLoc,
                                    mat,
                                    qty,
                                    rate,
                                    gst,
                                    total,
                                    cash,
                                    phonePe,
                                    note
                                )
                            },
                            onEditBhada = onEditBhada,
                            onEditBhadaWithPayments = onEditBhadaWithPayments,
                            onAddPartyJama = { dateIso, cashAmt, phonePeAmt, bankAmt, note ->
                                onAddPartyJama(
                                    selectedParty.displayName,
                                    selectedParty.supplierEmail,
                                    dateIso,
                                    cashAmt,
                                    phonePeAmt,
                                    bankAmt,
                                    note
                                )
                            },
                            onDeleteBhada = onDeleteBhada,
                            onEditSupplierEntry = onEditSupplierEntry,
                            onDeleteSupplierEntry = onDeleteSupplierEntry,
                            onDeleteAllPartyRecords = { pName, bIds, sIds ->
                                onDeletePartyAllRecords(pName, bIds, sIds)
                                selectedPartyKey = null
                            },
                            onViewParchiPhoto = onViewParchiPhoto
                        )
                    }

                    selectedParty.linkedSupplier?.let { sup ->
                        item(key = "party_linked_supplier_${sup.id}") {
                            SupplierAccessCard(
                                supplier = sup,
                                entries = selectedParty.supplierEntries,
                                allBhadaEntries = bhadaEntries,
                                onEdit = { onEditSupplier(sup) },
                                onApprove = { onApproveSupplier(sup) },
                                onReject = { onRejectSupplier(sup) },
                                onBlock = { onBlockSupplier(sup) },
                                onSharePartyLedgerPdf = { onSharePartyLedgerPdf(sup) }
                            )
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onTapAddSupplier,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().testTag("manage_add_supplier_button")
                            ) {
                                Icon(Icons.Filled.Storefront, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "+ नई पार्टी जोड़ें (Add Party)",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2
                                )
                            }
                            if (partyDirectory.isNotEmpty()) {
                                val allPartyBillTotal = partyDirectory.sumOf { it.totalMalAmount }
                                OutlinedButton(
                                    onClick = { onShareAllPartiesBillPdf(null) },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("party_tab_share_all_parties_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "सभी पार्टी का कुल बिल PDF शेयर करें", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "सभी पार्टी कुल बिल PDF शेयर करें (${InrFormatter.format(allPartyBillTotal)})",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    if (partyDirectory.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Abhi koi Party / Supplier add nahi hai. '+ Add Party' dabayein ya AI Scanner / Bhada se party entry karein.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            Text(
                                text = "कुल ${partyDirectory.size} पार्टियां — किसी भी पार्टी पर टैप कर पूरा खाता व एडिट/डिलीट देखें",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        items(partyDirectory, key = { it.key }) { party ->
                            PartyDirectoryRowCard(
                                party = party,
                                onOpenKhata = { selectedPartyKey = party.key },
                                onSharePdf = {
                                    onSharePartyLedgerPdfByName(
                                        party.displayName,
                                        party.linkedSupplier?.id.orEmpty(),
                                        party.supplierEmail
                                    )
                                },
                                onRenameParty = { newName ->
                                    onRenamePartyRecords(
                                        party.displayName,
                                        newName,
                                        party.bhadaEntries.map { it.id },
                                        party.supplierEntries.map { it.id },
                                        party.linkedSupplier?.id.orEmpty()
                                    )
                                }
                            )
                        }
                    }
                }
            }

            ManageSection.PARTNERS -> {
                item {
                    val allPartiesBill = partyDirectory.sumOf { it.totalMalAmount }
                    val allPartiesPaid = partyDirectory.sumOf { it.totalPaid }
                    val allPartiesDue = allPartiesBill - allPartiesPaid
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Prominent All-Party Total Bill PDF Share Card for Partners!
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF162A5B)),
                            modifier = Modifier.fillMaxWidth()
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "पार्टनर को भेजें — सभी पार्टी का कुल बिल",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${partyDirectory.size} पार्टियाँ • कुल बिल ${InrFormatter.format(allPartiesBill)} • शेष ${InrFormatter.format(kotlin.math.abs(allPartiesDue))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onShareAllPartiesBillPdf(null) },
                                    enabled = partyDirectory.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.profit,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_share_all_parties_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "पार्टनर को सभी पार्टी बिल PDF शेयर करें", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "All Party Total Bill PDF शेयर करें",
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onTapAddPartner,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("manage_add_partner_button")
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+ Add Partner (Truck / Overall Fleet)",
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                        }
                    }
                }

                if (summary.partnerBreakdowns.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Abhi koi Partner add nahi hai. Kisi specific Gaadi ya Overall Fleet par Partner share aur investment track karne ke liye '+ Add Partner' dabayein.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(summary.partnerBreakdowns, key = { it.partner.id }) { pb ->
                        PartnerBreakdownCard(
                            breakdown = pb,
                            hasParties = partyDirectory.isNotEmpty(),
                            onShareAllPartiesPdf = { onShareAllPartiesBillPdf(pb) },
                            onDelete = { onDeletePartner(pb.partner.id) }
                        )
                    }
                }
            }

            ManageSection.NIKASI -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = semantic.amberContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.onAmberContainer)
                                Text(
                                    text = "Owner Salary / Personal Nikasi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onAmberContainer
                                )
                            }
                            Text(
                                text = InrFormatter.format(summary.totalOwnerNikasi),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onAmberContainer
                            )
                            Text(
                                text = "Ye Truck Operating Expenses se bilkul alag ledger hai. Isse Gaadi ka operating profit kharab nahi hota.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onAmberContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = onTapAddOwnerNikasi,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("manage_add_nikasi_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("+ Record Owner Salary / Nikasi", fontWeight = FontWeight.Bold)
                    }
                }

                if (withdrawals.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Abhi koi Owner Nikasi entry nahi hai.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(withdrawals, key = { it.id }) { w ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${w.category} (${w.mode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(DateUtils.formatDisplayDate(w.dateIso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (w.note.isNotBlank()) Text(w.note, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = InrFormatter.format(w.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.amberAccent
                                )
                                IconButton(
                                    onClick = { onEditOwnerNikasi(w) },
                                    modifier = Modifier.testTag("edit_nikasi_${w.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Nikasi", tint = semantic.heroStart)
                                }
                                IconButton(onClick = { onDeleteOwnerNikasi(w.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Nikasi", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            com.example.ui.components.OfflineCloudBackupCard(
                isDeviceOnline = isDeviceOnline,
                hasPendingBackup = hasPendingBackup,
                lastBackupMillis = lastBackupMillis,
                isAutoSyncing = isAutoSyncing
            )
        }

        item {
            PlayComplianceAccountCard(
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy,
                onRequestDeleteAccount = onRequestDeleteAccount
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AllStaffSalaryOverviewCard(
    staffList: List<StaffAccess>,
    staffCashSummaries: List<StaffCashSummary>,
    onPayStaffSalary: (StaffAccess, StaffCashSummary?) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val paired = staffList.map { staff ->
        val cash = staffCashSummaries.firstOrNull {
            it.staffId == staff.id ||
                (staff.email.isNotBlank() && it.staffEmail.equals(staff.email, ignoreCase = true))
        }
        staff to cash
    }
    val totalEarned = paired.sumOf { (st, c) -> c?.estimatedSalaryEarned ?: st.baseSalaryAmount }
    val totalPaid = paired.sumOf { (_, c) -> c?.salaryPaidAmount ?: 0.0 }
    val totalDue = (totalEarned - totalPaid).coerceAtLeast(0.0)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth().testTag("all_staff_salary_overview_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "स्टाफ सैलरी हिसाब (${staffList.size} स्टाफ)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "सभी स्टाफ के नाम व किसे कितनी सैलरी गई",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = Color(0xFFC4B5FD),
                    modifier = Modifier.size(26.dp)
                )
            }

            // 3 Top KPI Boxes: कुल गई सैलरी | कुल बनी | कुल बकाया
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF065F46),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "कुल गई सैलरी",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7F3D0)
                        )
                        Text(
                            text = InrFormatter.format(totalPaid),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "कुल बनी",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            text = InrFormatter.format(totalEarned),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (totalDue > 0.0) Color(0xFF92400E) else Color(0xFF14532D),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "बकाया",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A)
                        )
                        Text(
                            text = InrFormatter.format(totalDue),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // All Staff Names + Paid Salary Rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                paired.forEachIndexed { idx, (staff, cash) ->
                    val earned = cash?.estimatedSalaryEarned ?: staff.baseSalaryAmount
                    val paid = cash?.salaryPaidAmount ?: 0.0
                    val paidCount = cash?.salaryPaidCount ?: 0
                    val due = (earned - paid).coerceAtLeast(0.0)
                    val trips = cash?.tripCount ?: 0
                    val days = cash?.workingDaysCount ?: 0

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_salary_summary_row_${staff.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${idx + 1}. ${staff.staffName} (${staff.designation})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = buildString {
                                        append(SalaryTypes.shortLabel(staff.salaryType))
                                        if (trips > 0) append(" • $trips ट्रिप ($days दिन)")
                                        if (paidCount > 0) append(" • $paidCount बार पेमेंट")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "गई: ${InrFormatter.format(paid)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF6EE7B7)
                                )
                                Text(
                                    text = if (due > 0.0) "बाकी: ${InrFormatter.format(due)}" else "बनी: ${InrFormatter.format(earned)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due > 0.0) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.75f)
                                )
                            }
                            Button(
                                onClick = { onPayStaffSalary(staff, cash) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.profit,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("overview_pay_staff_${staff.id}")
                            ) {
                                Text("दें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffAccessCard(
    staff: StaffAccess,
    cashSummary: StaffCashSummary?,
    onEditSalary: () -> Unit,
    onPaySalary: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onBlock: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val hasLoginEmail = staff.email.isNotBlank()
    val (bg, fg) = when {
        !hasLoginEmail -> semantic.fastagContainer to semantic.onFastagContainer
        staff.status == AccessStatus.APPROVED -> semantic.profitContainer to semantic.onProfitContainer
        staff.status == AccessStatus.PENDING -> semantic.amberContainer to semantic.onAmberContainer
        else -> semantic.kharchaContainer to semantic.onKharchaContainer
    }
    val statusBadgeText = if (!hasLoginEmail) "बिना लॉगिन" else staff.status

    val salarySummaryText = buildString {
        if (staff.baseSalaryAmount > 0.0) {
            append(InrFormatter.format(staff.baseSalaryAmount))
            when (staff.salaryType) {
                SalaryTypes.MONTHLY -> append("/माह")
                SalaryTypes.PER_TRIP -> append("/ट्रिप (रोटी+कमीशन सब)")
                SalaryTypes.COMMISSION -> append(" बेस")
            }
        }
        if (staff.salaryType != SalaryTypes.PER_TRIP && staff.fixedTripCommission > 0.0) {
            if (isNotEmpty()) append(" + ")
            append("${InrFormatter.format(staff.fixedTripCommission)}/ट्रिप कमीशन")
        }
        if (staff.salaryType != SalaryTypes.PER_TRIP && staff.dailyFoodAllowance > 0.0) {
            if (isNotEmpty()) append(" + ")
            append("${InrFormatter.format(staff.dailyFoodAllowance)}/दिन खाना")
        }
        if (staff.commissionPercent > 0.0) {
            if (isNotEmpty()) append(" + ")
            append("${InrFormatter.formatPercent(staff.commissionPercent)} कमीशन")
        }
        if (isEmpty()) {
            append("सैलरी रेट सेट नहीं (Edit करें)")
        }
    }

    val earnedTotal = cashSummary?.estimatedSalaryEarned ?: staff.baseSalaryAmount
    val paidTotal = cashSummary?.salaryPaidAmount ?: 0.0
    val paidCount = cashSummary?.salaryPaidCount ?: 0
    val remainingDue = (earnedTotal - paidTotal).coerceAtLeast(0.0)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("staff_card_${staff.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                val assignedTruckNum = DriverTruckCodec.extractAssignedTruckNumber(staff.salaryNote)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${staff.staffName} • ${staff.designation}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = staff.email.ifBlank { "बिना लॉगिन (सिर्फ मालिक हिसाब)" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (assignedTruckNum.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = semantic.fastagContainer
                        ) {
                            Text(
                                text = "गाड़ी: $assignedTruckNum",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 3-Column Salary Payout Status Strip: कुल बनी | गई सैलरी | बकाया
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("कुल बनी", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = InrFormatter.format(earnedTotal),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (paidCount > 0) "गई सैलरी ($paidCount)" else "गई सैलरी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = InrFormatter.format(paidTotal),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.profit
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("बकाया", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = InrFormatter.format(remainingDue),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingDue > 0.0) semantic.kharcha else semantic.profit
                        )
                    }
                }
            }

            // Salary Plan, Fixed Trip Commission & Daily Khana Breakdown Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.profitContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = semantic.profit.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = SalaryTypes.label(staff.salaryType),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onProfitContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = salarySummaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onProfitContainer
                    )

                    if (cashSummary != null && (cashSummary.tripCount > 0 || earnedTotal > 0.0)) {
                        Text(
                            text = "${cashSummary.tripCount} ट्रिप (${cashSummary.workingDaysCount} दिन) • भाड़ा: ${InrFormatter.format(cashSummary.totalBhadaHandled)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onProfitContainer.copy(alpha = 0.85f)
                        )
                        val parts = buildList {
                            if (staff.salaryType == SalaryTypes.MONTHLY && staff.baseSalaryAmount > 0.0) {
                                add("सैलरी: ${InrFormatter.format(staff.baseSalaryAmount)}")
                            }
                            if (staff.salaryType == SalaryTypes.PER_TRIP && cashSummary.tripCount > 0) {
                                add("प्रति ट्रिप (${cashSummary.tripCount} ट्रिप): ${InrFormatter.format(cashSummary.estimatedSalaryEarned)}")
                            }
                            if (cashSummary.fixedCommissionEarned > 0.0) {
                                add("ट्रिप कमीशन (${cashSummary.tripCount} ट्रिप): ${InrFormatter.format(cashSummary.fixedCommissionEarned)}")
                            }
                            if (cashSummary.dailyFoodEarned > 0.0) {
                                add("खाना (${cashSummary.workingDaysCount} दिन • 1 बार/दिन): ${InrFormatter.format(cashSummary.dailyFoodEarned)}")
                            }
                            if (cashSummary.commissionEarned > 0.0) {
                                add("% कमीशन: ${InrFormatter.format(cashSummary.commissionEarned)}")
                            }
                        }
                        if (parts.isNotEmpty()) {
                            Text(
                                text = parts.joinToString("  •  "),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onProfitContainer
                            )
                        }
                    }

                    val cleanSalaryNote = DriverTruckCodec.cleanDisplayNote(staff.salaryNote)
                    if (cleanSalaryNote.isNotBlank()) {
                        Text(
                            text = "नोट: $cleanSalaryNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onProfitContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Recent Paid Salary History for this staff member
            if (cashSummary != null && cashSummary.salaryPayments.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.fastagContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "गई सैलरी का रिकॉर्ड (${cashSummary.salaryPayments.size} एंट्री)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onFastagContainer
                        )
                        cashSummary.salaryPayments.take(4).forEach { exp ->
                            val cleanNote = StaffSalaryTagHelper.stripTag(AutoEmiManager.stripEmiTag(exp.note))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildString {
                                        append(DateUtils.formatDisplayDate(exp.dateIso))
                                        if (cleanNote.isNotBlank()) append(" • $cleanNote")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onFastagContainer.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                val paidAmt = if (exp.approvedAmount > 0.0) exp.approvedAmount else exp.amount
                                Text(
                                    text = InrFormatter.format(paidAmt),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.profit
                                )
                            }
                        }
                        if (cashSummary.salaryPayments.size > 4) {
                            Text(
                                text = "+${cashSummary.salaryPayments.size - 4} और पेमेंट (खर्चा हिस्ट्री में देखें)",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onFastagContainer.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }

            if (cashSummary != null && (hasLoginEmail || cashSummary.cashInHand != 0.0)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("हाथ में नकद (मालिक को देना बाकी):", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = InrFormatter.format(cashSummary.cashInHand),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (cashSummary.cashInHand > 0) semantic.kharcha else semantic.profit
                        )
                    }
                }
            }

            if (staff.statusNote.isNotBlank()) {
                Text("Note: ${staff.statusNote}", style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
            }

            // Salary Edit & Quick Pay Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEditSalary,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(44.dp).testTag("edit_staff_salary_${staff.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("एडिट करें", maxLines = 1)
                }
                Button(
                    onClick = onPaySalary,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.heroStart, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(44.dp).testTag("pay_staff_salary_${staff.id}")
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("सैलरी दें", maxLines = 1)
                }
            }

            if (hasLoginEmail) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (staff.status != AccessStatus.APPROVED) {
                        Button(
                            onClick = onApprove,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (staff.status == AccessStatus.BLOCKED) "Unblock" else "Approve")
                        }
                    }
                    if (staff.status == AccessStatus.PENDING) {
                        OutlinedButton(
                            onClick = onReject,
                            border = BorderStroke(1.dp, semantic.kharcha),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject")
                        }
                    }
                    if (staff.status != AccessStatus.BLOCKED) {
                        OutlinedButton(
                            onClick = onBlock,
                            border = BorderStroke(1.dp, semantic.kharcha),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Block")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerBreakdownCard(
    breakdown: PartnerProfitBreakdown,
    hasParties: Boolean = true,
    onShareAllPartiesPdf: () -> Unit = {},
    onDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val p = breakdown.partner
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.partnerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${p.linkedTruckNumber} • Share: ${InrFormatter.formatPercent(p.sharePercent)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.fastag,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (p.contactInfo.isNotBlank()) {
                        Text(p.contactInfo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete Partner", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Investment", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(InrFormatter.format(p.investmentAmount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Scope Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(InrFormatter.format(breakdown.scopeNetProfit), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Partner Share", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = InrFormatter.format(breakdown.partnerProfitShare),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (breakdown.partnerProfitShare >= 0) semantic.profit else semantic.kharcha
                    )
                }
            }
            if (p.notes.isNotBlank()) {
                Text(p.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onShareAllPartiesPdf,
                enabled = hasParties,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF162A5B), contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("partner_card_share_bill_pdf_${p.id}")
            ) {
                Icon(Icons.Filled.Share, contentDescription = "${p.partnerName} को सभी पार्टी का कुल बिल PDF भेजें", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${p.partnerName} को All Party Bill PDF शेयर करें",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SupplierAccessCard(
    supplier: SupplierAccess,
    entries: List<SupplierEntry>,
    allBhadaEntries: List<BhadaEntry>,
    onEdit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onBlock: () -> Unit,
    onSharePartyLedgerPdf: () -> Unit = {}
) {
    val semantic = LocalTruckSemanticColors.current
    val (bg, fg) = when (supplier.status) {
        AccessStatus.APPROVED -> semantic.profitContainer to semantic.onProfitContainer
        AccessStatus.PENDING -> semantic.amberContainer to semantic.onAmberContainer
        else -> semantic.kharchaContainer to semantic.onKharchaContainer
    }
    val approvedBills = entries.filter {
        it.entryType == SupplierEntryTypes.BILL &&
            (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
    }.sumOf { it.amount }
    val approvedPayments = entries.filter {
        it.entryType == SupplierEntryTypes.PAYMENT &&
            (it.status == SupplierEntryStatus.APPROVED || it.status == SupplierEntryStatus.EDITED)
    }.sumOf { it.amount }
    val pendingCount = entries.count { it.status == SupplierEntryStatus.PENDING }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("supplier_card_${supplier.email}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${supplier.supplierName} • ${supplier.category}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (supplier.email.endsWith("@party.truckhisab.app", ignoreCase = true) || supplier.email.isBlank()) {
                            "बिना Gmail पार्टी (सिर्फ खाता रिकॉर्ड)"
                        } else {
                            supplier.email
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                    Text(
                        text = supplier.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Route / Distance & Driver Kharcha Rate Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.amberContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val locText = supplier.routeLocation.ifBlank { "रूट / शहर सेट नहीं" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "रूट: $locText",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onAmberContainer
                        )
                        OutlinedButton(
                            onClick = onEdit,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp).testTag("edit_supplier_${supplier.email}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Rate", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "ट्रिप ड्राइवर खर्चा",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onAmberContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = if (supplier.tripDriverKharcha > 0.0) InrFormatter.format(supplier.tripDriverKharcha) else "सेट नहीं",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onAmberContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "सैलरी पर अतिरिक्त खर्चा",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onAmberContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = if (supplier.salaryDriverKharcha > 0.0) InrFormatter.format(supplier.salaryDriverKharcha) else "सेट नहीं",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onAmberContainer
                            )
                        }
                    }
                    if (supplier.ratePerTon > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.profitContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "माल रेट (प्रति टन)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onProfitContainer
                                )
                                Text(
                                    text = "${InrFormatter.format(supplier.ratePerTon)} / टन",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.profit
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Approved/Edited Bills", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(InrFormatter.format(approvedBills), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.kharcha)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Payments", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(InrFormatter.format(approvedPayments), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.profit)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$pendingCount", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.amberAccent)
                    }
                }
            }

            // Auto-visible Purane Bills (Trips + Material + Tons x Rate + Balance) for this Party
            PartyOldBillsAutoCard(
                partyName = supplier.supplierName,
                supplierId = supplier.id,
                supplierEmail = supplier.email,
                allBhadaEntries = allBhadaEntries,
                allSupplierEntries = entries,
                maxPreviewItems = 3,
                onSharePartyLedgerPdf = onSharePartyLedgerPdf
            )

            // Always allow 1-tap sharing of this Party's Hindi Khata Vivaran PDF (WhatsApp / Share)
            OutlinedButton(
                onClick = onSharePartyLedgerPdf,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("supplier_share_pdf_${supplier.email}")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("पार्टी को खाता विवरण PDF शेयर करें", fontWeight = FontWeight.Bold)
            }

            if (supplier.statusNote.isNotBlank()) {
                Text("Note: ${supplier.statusNote}", style = MaterialTheme.typography.bodySmall, color = semantic.kharcha)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (supplier.status != AccessStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.profit, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (supplier.status == AccessStatus.BLOCKED) "Unblock" else "Approve")
                    }
                }
                if (supplier.status == AccessStatus.PENDING) {
                    OutlinedButton(
                        onClick = onReject,
                        border = BorderStroke(1.dp, semantic.kharcha),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
                if (supplier.status != AccessStatus.BLOCKED) {
                    OutlinedButton(
                        onClick = onBlock,
                        border = BorderStroke(1.dp, semantic.kharcha),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Block")
                    }
                }
            }
        }
    }
}

