package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BhadaEntry
import com.example.model.FleetWorkspace
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PlayComplianceAccountCard
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.DateUtils
import com.example.util.InrFormatter
import com.example.util.LocalAppStrings
import com.example.util.PaymentMatchStatus
import com.example.util.SupplierLedgerMatcher
import com.example.util.SupplierMatchedLedger
import com.example.util.SupplierStatementRow
import kotlin.math.abs
import kotlin.math.roundToLong

private val SupNavyHeader = Color(0xFF162A5B)
private val SupTableBorder = Color(0xFFCBD5E1)
private val SupCashGreen = Color(0xFF15803D)
private val SupPhonePeBlue = Color(0xFF1D4ED8)
private val SupBankIndigo = Color(0xFF4338CA)

private val ColDateW = 76.dp
private val ColMaterialW = 92.dp
private val ColLoadingW = 88.dp
private val ColUnloadingW = 90.dp
private val ColWeightRateW = 98.dp
private val ColAmountW = 82.dp
private val ColJamaW = 166.dp

/**
 * Clean, zero-clutter Supplier / Party Portal Screen:
 * - NO bottom navigation bar, NO fleet switcher, NO owner clutter.
 * - Shows ALL matched material trips for this Supplier in the exact 7-column Navy format
 *   with BOTH Cash (नकद) and PhonePe stacked inside "जमा विवरण (माध्यम एवं राशि)".
 * - Live Auto-Match check comparing Party Cash/PhonePe vs Driver's Nagad/PhonePe entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierSimpleScreen(
    workspace: FleetWorkspace?,
    supplierAccess: SupplierAccess,
    bhadaEntries: List<BhadaEntry>,
    supplierEntries: List<SupplierEntry>,
    onTapAddUnloadEntry: () -> Unit,
    onSharePdf: () -> Unit,
    onResubmitEntry: (SupplierEntry) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val strings = LocalAppStrings.current
    var activeSection by rememberSaveable { mutableIntStateOf(0) } // 0 = सभी माल ट्रिप, 1 = मेरी एंट्री

    val matchedLedger = remember(bhadaEntries, supplierEntries) {
        SupplierLedgerMatcher.buildMatchedLedger(
            bhadaEntries = bhadaEntries,
            supplierEntries = supplierEntries,
            includePendingSupplierPayments = true
        )
    }

    val pendingCount = remember(supplierEntries) {
        supplierEntries.count { it.status == SupplierEntryStatus.PENDING }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Compact Focused Supplier Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspace?.firmName?.ifBlank { supplierAccess.firmName } ?: supplierAccess.firmName,
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.amberAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = supplierAccess.supplierName.ifBlank { "पार्टी खाता" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LanguageSwitcherPill(
                            onClick = onOpenLanguagePicker,
                            onDarkBackground = true
                        )
                        Surface(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("supplier_sign_out_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = strings.logout,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.logout,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Primary Actions Row: + माल खाली / जमा एंट्री  +  PDF शेयर
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onTapAddUnloadEntry,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.profit,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("supplier_add_hisab_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "माल खाली / नकद-PhonePe एंट्री",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onSharePdf,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("supplier_share_pdf_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "PDF शेयर करें",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 2. Simple 2-Pill Top Switcher (NO bottom menu!)
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SegmentedButton(
                    selected = activeSection == 0,
                    onClick = { activeSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("supplier_seg_trips")
                ) {
                    Text(
                        text = "सभी माल ट्रिप (${matchedLedger.tripCount})",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                SegmentedButton(
                    selected = activeSection == 1,
                    onClick = { activeSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("supplier_seg_entries")
                ) {
                    val label = if (pendingCount > 0) "मेरी एंट्री ($pendingCount)" else "मेरी एंट्री (${supplierEntries.size})"
                    Text(
                        text = label,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (activeSection == 0) {
            // 3A. Auto-Match Financial Summary Card (माल, नकद, PhonePe, बाकी + ड्राइवर मिलान)
            item {
                SupplierMatchSummaryCard(
                    ledger = matchedLedger,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 3B. Exact 7-Column Navy Statement Table (दिनांक | माल का विवरण | लोडिंग स्थान | अनलोडिंग स्थान | वजन × भाव | कुल राशि | जमा विवरण Cash+PhonePe)
            item {
                SupplierSevenColumnTable(
                    ledger = matchedLedger,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 3C. Easy-to-read Mobile Trip Cards below table
            if (matchedLedger.rows.isNotEmpty()) {
                item {
                    Text(
                        text = "ट्रिप अनुसार पूरा मिलान (Trip-wise Match)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(matchedLedger.rows.reversed(), key = { "card_${it.id}" }) { row ->
                    SupplierTripMatchCard(
                        row = row,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        } else {
            // Section 2: Supplier's Own Submitted Entries (Approve / Edit / Reject / Resubmit)
            if (supplierEntries.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalShipping,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "अभी आपने कोई एंट्री नहीं डाली है। ऊपर 'माल खाली / नकद-PhonePe एंट्री' बटन से अपना हिसाब डालें।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(supplierEntries, key = { it.id }) { entry ->
                    SupplierSubmittedEntryCard(
                        entry = entry,
                        onResubmit = { onResubmitEntry(entry) },
                        onViewPhoto = {
                            if (entry.parchiPhotoBase64.isNotBlank()) {
                                onViewParchiPhoto("${entry.itemTitle} • ${entry.truckNumber}", entry.parchiPhotoBase64)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item {
                PlayComplianceAccountCard(
                    onOpenTerms = onOpenTerms,
                    onOpenPrivacy = onOpenPrivacy,
                    onRequestDeleteAccount = onRequestDeleteAccount,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun SupplierMatchSummaryCard(
    ledger: SupplierMatchedLedger,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SupNavyHeader.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("supplier_match_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top 3 KPIs: कुल माल | कुल जमा | शेष बकाया
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कुल माल / भाड़ा",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = InrFormatter.format(ledger.totalMalAmount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "कुल जमा",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = InrFormatter.format(ledger.totalPaid),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = semantic.profit
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (ledger.balanceDue >= 0) "शेष बकाया" else "एडवांस जमा",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = InrFormatter.format(abs(ledger.balanceDue)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (ledger.balanceDue > 0) semantic.kharcha else semantic.profit
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Explicit Dual-Channel Payment Box matching Screenshot 2 (Cash नकद + PhonePe)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, SupTableBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cash (नकद)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = SupCashGreen
                            )
                            Text(
                                text = "ड्राइवर को नकद दिया",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "₹ ${formatIndianAmt(ledger.totalCashPaid)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    DashedLineDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "PhonePe",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = SupPhonePeBlue
                            )
                            Text(
                                text = "PhonePe / UPI डाला",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "₹ ${formatIndianAmt(ledger.totalPhonePePaid)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (ledger.totalBankPaid > 0.0) {
                        DashedLineDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bank",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SupBankIndigo
                            )
                            Text(
                                text = "₹ ${formatIndianAmt(ledger.totalBankPaid)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live Auto-Match Status Banner (Party vs Driver Nagad/PhonePe)
            MatchStatusBanner(ledger = ledger)
        }
    }
}

@Composable
private fun MatchStatusBanner(ledger: SupplierMatchedLedger) {
    val semantic = LocalTruckSemanticColors.current
    val (bg, fg, icon, title, detail) = when (ledger.overallMatchStatus) {
        PaymentMatchStatus.MATCHED -> SupplierMatchBannerStyle(
            semantic.profitContainer,
            semantic.onProfitContainer,
            Icons.Filled.CheckCircle,
            "✓ हिसाब आपस में मैच है (Driver & Party Matched)",
            "नकद: ₹${formatIndianAmt(ledger.partyRecordedCash)} • PhonePe: ₹${formatIndianAmt(ledger.partyRecordedPhonePe)} — ड्राइवर एंट्री से बिल्कुल सही मिलान!"
        )
        PaymentMatchStatus.MISMATCH -> {
            val diffNotes = buildList {
                if (abs(ledger.cashDiff) > 1.0) {
                    add("नकद अंतर: पार्टी ₹${formatIndianAmt(ledger.partyRecordedCash)} vs ड्राइवर ₹${formatIndianAmt(ledger.driverReportedCash)}")
                }
                if (ledger.driverReportedPhonePe > 0.5 && abs(ledger.phonePeDiff) > 1.0) {
                    add("PhonePe अंतर: पार्टी ₹${formatIndianAmt(ledger.partyRecordedPhonePe)} vs ड्राइवर ₹${formatIndianAmt(ledger.driverReportedPhonePe)}")
                }
            }.joinToString(" | ")
            SupplierMatchBannerStyle(
                semantic.kharchaContainer,
                semantic.onKharchaContainer,
                Icons.Filled.Warning,
                "⚠ ड्राइवर व पार्टी हिसाब में अंतर (Mismatch)",
                diffNotes.ifBlank { "नकद या PhonePe राशि में अंतर है — कृपया मालिक से जाँच करें।" }
            )
        }
        PaymentMatchStatus.DRIVER_ONLY -> SupplierMatchBannerStyle(
            semantic.fastagContainer,
            semantic.onFastagContainer,
            Icons.Filled.HourglassTop,
            "ड्राइवर ने नकद/PhonePe एंट्री डाली है",
            "ड्राइवर एंट्री — Cash: ₹${formatIndianAmt(ledger.driverReportedCash)}, PhonePe: ₹${formatIndianAmt(ledger.driverReportedPhonePe)}। मिलान के लिए अपनी जमा एंट्री डालें।"
        )
        PaymentMatchStatus.PARTY_ONLY -> SupplierMatchBannerStyle(
            semantic.profitContainer.copy(alpha = 0.7f),
            semantic.onProfitContainer,
            Icons.Filled.CheckCircle,
            "जमा हिसाब दर्ज है (Cash व PhonePe)",
            "नकद: ₹${formatIndianAmt(ledger.partyRecordedCash)} • PhonePe: ₹${formatIndianAmt(ledger.partyRecordedPhonePe)}"
        )
        PaymentMatchStatus.NO_PAYMENT -> SupplierMatchBannerStyle(
            semantic.amberContainer,
            semantic.onAmberContainer,
            Icons.Filled.HourglassTop,
            "अभी कोई नकद / PhonePe जमा दर्ज नहीं है",
            "माल खाली होने पर ऊपर बटन से नकद और PhonePe दोनों डालें।"
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_auto_match_banner")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.9f)
                )
            }
        }
    }
}

/**
 * Exact 7-Column Navy Statement Table matching Screenshots 1 & 2:
 * दिनांक | माल का विवरण | लोडिंग स्थान | अनलोडिंग स्थान | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि)
 * Every row's जमा विवरण cell explicitly shows BOTH Cash (नकद) in green + dashed divider + PhonePe in blue!
 */
@Composable
private fun SupplierSevenColumnTable(
    ledger: SupplierMatchedLedger,
    modifier: Modifier = Modifier
) {
    val hScroll = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SupNavyHeader.copy(alpha = 0.4f)),
        color = Color.White,
        modifier = modifier
            .fillMaxWidth()
            .testTag("supplier_7col_ledger_table")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SupNavyHeader.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "खाता विवरण — सभी माल ट्रिप (←→ स्क्रॉल करें)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SupNavyHeader
                )
                Text(
                    text = "नकद + PhonePe",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = SupPhonePeBlue
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
            ) {
                // Navy Header matching Screenshot 1 word-for-word
                Row(
                    modifier = Modifier
                        .background(SupNavyHeader)
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SupHeaderCell("दिनांक", ColDateW)
                    SupHeaderCell("माल का\nविवरण", ColMaterialW)
                    SupHeaderCell("लोडिंग\nस्थान", ColLoadingW)
                    SupHeaderCell("अनलोडिंग\nस्थान", ColUnloadingW)
                    SupHeaderCell("वजन × भाव", ColWeightRateW)
                    SupHeaderCell("कुल राशि\n(₹)", ColAmountW, TextAlign.End)
                    SupHeaderCell("जमा विवरण (माध्यम एवं राशि)", ColJamaW)
                }

                if (ledger.rows.isEmpty()) {
                    BoxEmptyTableRow()
                } else {
                    ledger.rows.forEachIndexed { idx, row ->
                        val rowBg = if (idx % 2 == 1) Color(0xFFF8FAFC) else Color.White
                        Row(
                            modifier = Modifier
                                .background(rowBg)
                                .border(0.5.dp, SupTableBorder)
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SupBodyCell(
                                text = if (row.isFirstRowOfDateGroup) formatShortDate(row.dateIso) else "",
                                width = ColDateW,
                                fontWeight = FontWeight.Bold
                            )
                            SupBodyCell(
                                text = row.materialLabel,
                                width = ColMaterialW,
                                color = if (row.totalAmount <= 0.0) SupCashGreen else Color(0xFF0F172A),
                                fontWeight = FontWeight.Medium
                            )
                            SupBodyCell(
                                text = row.loadingLocation,
                                width = ColLoadingW,
                                color = if (row.loadingLocation == "—") Color(0xFF94A3B8) else Color(0xFF1E293B)
                            )
                            SupBodyCell(
                                text = row.unloadingLocation,
                                width = ColUnloadingW,
                                color = if (row.unloadingLocation == "—") Color(0xFF94A3B8) else Color(0xFF1E293B)
                            )
                            SupBodyCell(
                                text = row.weightRateLabel,
                                width = ColWeightRateW
                            )
                            SupBodyCell(
                                text = if (row.totalAmount > 0.0) formatIndianAmt(row.totalAmount) else "—",
                                width = ColAmountW,
                                align = TextAlign.End,
                                fontWeight = FontWeight.Bold
                            )
                            // Col 7: Exact Screenshot 2 Dual-Channel Jama Vivaran (Cash + PhonePe)
                            DualJamaVivaranCell(
                                row = row,
                                width = ColJamaW
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxEmptyTableRow() {
    Row(
        modifier = Modifier
            .width(ColDateW + ColMaterialW + ColLoadingW + ColUnloadingW + ColWeightRateW + ColAmountW + ColJamaW)
            .padding(16.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = "अभी कोई माल ट्रिप या जमा एंट्री उपलब्ध नहीं है।",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF64748B)
        )
    }
}

@Composable
private fun SupHeaderCell(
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
private fun SupBodyCell(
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

/**
 * Exact Screenshot 2 cell layout inside "जमा विवरण (माध्यम एवं राशि)":
 *   Cash (नकद)         ₹ 16,500
 *   - - - - - - - - - - - - - -
 *   PhonePe                 ₹ 7
 */
@Composable
private fun DualJamaVivaranCell(
    row: SupplierStatementRow,
    width: Dp
) {
    Column(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cash (नकद)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SupCashGreen,
                maxLines = 1
            )
            Text(
                text = "₹ ${formatIndianAmt(row.cashAmount)}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (row.cashAmount > 0.0) Color(0xFF0F172A) else Color(0xFF94A3B8),
                maxLines = 1
            )
        }

        DashedLineDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PhonePe",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SupPhonePeBlue,
                maxLines = 1
            )
            Text(
                text = "₹ ${formatIndianAmt(row.phonePeAmount)}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (row.phonePeAmount > 0.0) Color(0xFF0F172A) else Color(0xFF94A3B8),
                maxLines = 1
            )
        }

        if (row.bankAmount > 0.0) {
            DashedLineDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bank",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SupBankIndigo,
                    maxLines = 1
                )
                Text(
                    text = "₹ ${formatIndianAmt(row.bankAmount)}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A),
                    maxLines = 1
                )
            }
        }

        if (row.isDriverReportedPayment || row.isPendingPartyPayment || row.matchStatus == PaymentMatchStatus.MISMATCH) {
            val tagText = when {
                row.matchStatus == PaymentMatchStatus.MISMATCH -> "⚠ ड्राइवर से अंतर"
                row.isDriverReportedPayment -> "ड्राइवर एंट्री"
                else -> "Pending Approval"
            }
            val tagColor = when {
                row.matchStatus == PaymentMatchStatus.MISMATCH -> Color(0xFFB91C1C)
                row.isDriverReportedPayment -> SupPhonePeBlue
                else -> Color(0xFFB45309)
            }
            Text(
                text = tagText,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = tagColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DashedLineDivider(color: Color = Color(0xFFCBD5E1)) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        )
    }
}

@Composable
private fun SupplierTripMatchCard(
    row: SupplierStatementRow,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val matchLabel = when (row.matchStatus) {
        PaymentMatchStatus.MATCHED -> "✓ मैच"
        PaymentMatchStatus.MISMATCH -> "⚠ अंतर"
        PaymentMatchStatus.DRIVER_ONLY -> "ड्राइवर एंट्री"
        PaymentMatchStatus.PARTY_ONLY -> "जमा दर्ज"
        PaymentMatchStatus.NO_PAYMENT -> if (row.totalAmount > 0.0) "बाकी" else ""
    }
    val matchBg = when (row.matchStatus) {
        PaymentMatchStatus.MATCHED -> semantic.profitContainer
        PaymentMatchStatus.MISMATCH -> semantic.kharchaContainer
        PaymentMatchStatus.DRIVER_ONLY -> semantic.fastagContainer
        PaymentMatchStatus.PARTY_ONLY -> semantic.profitContainer.copy(alpha = 0.7f)
        PaymentMatchStatus.NO_PAYMENT -> semantic.amberContainer
    }
    val matchFg = when (row.matchStatus) {
        PaymentMatchStatus.MATCHED -> semantic.onProfitContainer
        PaymentMatchStatus.MISMATCH -> semantic.onKharchaContainer
        PaymentMatchStatus.DRIVER_ONLY -> semantic.onFastagContainer
        PaymentMatchStatus.PARTY_ONLY -> semantic.onProfitContainer
        PaymentMatchStatus.NO_PAYMENT -> semantic.onAmberContainer
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = DateUtils.formatDisplayDate(row.dateIso),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SupNavyHeader
                        )
                        if (row.truckNumber != "—") {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.fastagContainer
                            ) {
                                Text(
                                    text = row.truckNumber,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onFastagContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (matchLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = matchBg
                            ) {
                                Text(
                                    text = matchLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = matchFg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = row.materialLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (row.loadingLocation != "—" || row.unloadingLocation != "—") {
                        Text(
                            text = "${row.loadingLocation} → ${row.unloadingLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (row.weightRateLabel != "—") {
                        Text(
                            text = "वजन × भाव: ${row.weightRateLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (row.totalAmount > 0.0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "कुल राशि",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = InrFormatter.format(row.totalAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (row.isFirstRowOfDateGroup) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cash (नकद)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = SupCashGreen)
                            Text("₹ ${formatIndianAmt(row.cashAmount)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        DashedLineDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("PhonePe", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = SupPhonePeBlue)
                            Text("₹ ${formatIndianAmt(row.phonePeAmount)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        if (row.matchStatus == PaymentMatchStatus.MISMATCH) {
                            DashedLineDivider(color = semantic.kharcha.copy(alpha = 0.5f))
                            Text(
                                text = "ड्राइवर एंट्री: Cash ₹${formatIndianAmt(row.driverCashForDate)}, PhonePe ₹${formatIndianAmt(row.driverPhonePeForDate)} • पार्टी: Cash ₹${formatIndianAmt(row.partyCashForDate)}, PhonePe ₹${formatIndianAmt(row.partyPhonePeForDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.kharcha,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierSubmittedEntryCard(
    entry: SupplierEntry,
    onResubmit: () -> Unit,
    onViewPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    val isPayment = entry.entryType == SupplierEntryTypes.PAYMENT
    val payCategory = if (isPayment) SupplierLedgerMatcher.classifyPaymentCategory("${entry.itemTitle} ${entry.note}") else ""
    val badgeLabel = when {
        !isPayment -> "माल / बिल"
        payCategory == "UPI" -> "PhonePe जमा"
        payCategory == "BANK" -> "Bank जमा"
        else -> "Cash (नकद) जमा"
    }
    val badgeColor = when {
        !isPayment -> SupNavyHeader
        payCategory == "UPI" -> SupPhonePeBlue
        payCategory == "BANK" -> SupBankIndigo
        else -> SupCashGreen
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("supplier_own_entry_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$badgeLabel • ${entry.truckNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                        if (entry.status == SupplierEntryStatus.APPROVED || entry.status == SupplierEntryStatus.EDITED) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.profit, modifier = Modifier.size(13.dp))
                        }
                    }
                    Text(
                        text = entry.itemTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = DateUtils.formatDisplayDate(entry.dateIso) +
                            if (entry.billNumber.isNotBlank()) " • बिल #${entry.billNumber}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.format(entry.amount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPayment) SupCashGreen else MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge(status = entry.status)
                }
            }

            if (entry.status == SupplierEntryStatus.EDITED) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.fastagContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = semantic.onFastagContainer, modifier = Modifier.size(14.dp))
                            Text(
                                text = "मालिक ने एडिट किया: ${InrFormatter.format(entry.originalAmount)} → ${InrFormatter.format(entry.amount)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onFastagContainer
                            )
                        }
                        if (entry.ownerEditNote.isNotBlank()) {
                            Text(
                                text = "नोट: ${entry.ownerEditNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onFastagContainer
                            )
                        }
                    }
                }
            } else if (entry.status == SupplierEntryStatus.REJECTED && entry.rejectionReason.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.kharchaContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "रिजेक्ट कारण: ${entry.rejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onKharchaContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (entry.parchiPhotoBase64.isNotBlank() || entry.status == SupplierEntryStatus.REJECTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (entry.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("पर्ची फोटो")
                        }
                    }
                    if (entry.status == SupplierEntryStatus.REJECTED) {
                        Button(
                            onClick = onResubmit,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.amberAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("resubmit_supplier_entry_btn_${entry.id}")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("सुधार कर भेजें")
                        }
                    }
                }
            }
        }
    }
}

private data class SupplierMatchBannerStyle<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

private fun formatShortDate(iso: String): String {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return iso
    val y = parts[0].takeLast(2)
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].toIntOrNull() ?: return iso
    return "$d-$m-$y"
}

private fun formatIndianAmt(amount: Double): String {
    val rounded = abs(amount).roundToLong()
    val s = rounded.toString()
    if (s.length <= 3) return s
    val last3 = s.takeLast(3)
    val prefix = s.dropLast(3)
    val grouped = prefix.reversed().chunked(2).joinToString(",").reversed()
    return "$grouped,$last3"
}
