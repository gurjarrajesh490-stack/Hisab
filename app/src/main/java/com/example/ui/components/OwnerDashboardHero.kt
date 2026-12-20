package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FleetSummary
import com.example.util.InrFormatter
import com.example.util.LocalAppStrings

/**
 * Full-width curved deep-navy top header with greeting, initials badge,
 * notification bell, and 2x2 Monthly Summary KPIs.
 */
@Composable
fun OwnerNavyDashboardHeader(
    firmOrTruckName: String,
    ownerName: String,
    monthLabel: String,
    monthlySummary: FleetSummary,
    monthlyTripCount: Int,
    pendingApprovalsCount: Int,
    onOpenApprovals: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenMonthlyPnL: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isProfit = monthlySummary.netOperatingProfit >= 0.0
    val initials = computeFirmInitials(firmOrTruckName, ownerName)
    val profitColor = if (isProfit) Color(0xFF4ADE80) else Color(0xFFFCA5A5)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF13263E),
                        Color(0xFF1B3452),
                        Color(0xFF142A45)
                    )
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF22C55E).copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.88f),
                        radius = size.width * 0.52f
                    ),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * 0.92f, size.height * 0.88f)
                )
            }
            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 20.dp)
            .testTag("owner_navy_dashboard_header")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // Top bar: Avatar + Greeting + TH Brand Mark + Bell + Language + Logout
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome Back \uD83D\uDC4B",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = firmOrTruckName.ifBlank { "My Transport Fleet" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Compact TH brand monogram
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.35f)),
                        modifier = Modifier
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "T",
                                color = Color(0xFF4ADE80),
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "H",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Notification Bell -> Pending Approvals
                    IconButton(
                        onClick = onOpenApprovals,
                        modifier = Modifier.testTag("pending_approvals_banner_pill")
                    ) {
                        if (pendingApprovalsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = Color(0xFFF59E0B),
                                        contentColor = Color(0xFF0F172A)
                                    ) {
                                        Text(
                                            text = if (pendingApprovalsCount > 99) "99+" else "$pendingApprovalsCount",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Pending approvals",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Approvals",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Logout IconButton (48dp touch target)
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("owner_home_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = strings.logout,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Secondary row: Month caption + compact Language Switcher Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$monthLabel – Monthly Summary",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFD1DAE8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                LanguageSwitcherPill(
                    onClick = onOpenLanguagePicker,
                    onDarkBackground = true
                )
            }

            // 2x2 Monthly Metrics inside the Navy Header (matches reference phone mockup)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .clickable(onClick = onOpenMonthlyPnL)
                    .testTag("owner_monthly_pnl_hero_box"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    NavySummaryStat(
                        value = InrFormatter.formatShort(monthlySummary.totalBhada),
                        label = "This Month Revenue",
                        valueColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    NavySummaryStat(
                        value = "$monthlyTripCount",
                        label = "This Month Trips",
                        valueColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    NavySummaryStat(
                        value = InrFormatter.formatShort(monthlySummary.totalApprovedExpenses),
                        label = "This Month Expenses",
                        valueColor = Color.White,
                        onClick = onOpenExpenses,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_monthly_expense_tile")
                    )
                    NavySummaryStat(
                        value = InrFormatter.formatShort(monthlySummary.netOperatingProfit, includeSign = true),
                        label = if (isProfit) "This Month Profit" else "This Month Loss",
                        valueColor = profitColor,
                        onClick = onOpenMonthlyPnL,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavySummaryStat(
    value: String,
    label: String,
    valueColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
                else Modifier
            )
            .padding(vertical = 2.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp),
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = Color(0xFFB7C4D6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 2x2 Elevated White KPI Summary Grid matching the reference phone mockup:
 * Total Revenue | Total Expenses | Total Outstanding | Net Profit.
 */
@Composable
fun DashboardSummaryKpiGrid(
    totalRevenue: Double,
    totalExpenses: Double,
    totalOutstanding: Double,
    netProfit: Double,
    onOpenExpenses: () -> Unit,
    onOpenParties: () -> Unit,
    onOpenMonthlyPnL: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val isProfit = netProfit >= 0.0

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryKpiTile(
                value = InrFormatter.formatShort(totalRevenue),
                label = "Total Revenue",
                icon = Icons.Filled.CurrencyRupee,
                iconTint = Color(0xFF16A34A),
                iconBg = if (isDark) Color(0xFF0E2F1E) else Color(0xFFDCFCE7),
                valueColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
                onClick = onOpenMonthlyPnL,
                testTag = "kpi_total_revenue_card",
                modifier = Modifier.weight(1f)
            )
            SummaryKpiTile(
                value = InrFormatter.formatShort(totalExpenses),
                label = "Total Expenses",
                icon = Icons.Filled.AccountBalanceWallet,
                iconTint = Color(0xFFD97706),
                iconBg = if (isDark) Color(0xFF3A2706) else Color(0xFFFEF3C7),
                valueColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                onClick = onOpenExpenses,
                testTag = "kpi_total_expenses_card",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryKpiTile(
                value = InrFormatter.formatShort(totalOutstanding),
                label = "Total Outstanding",
                icon = Icons.AutoMirrored.Filled.TrendingDown,
                iconTint = Color(0xFFDC2626),
                iconBg = if (isDark) Color(0xFF3B1216) else Color(0xFFFEE2E2),
                valueColor = if (isDark) Color(0xFFF87171) else Color(0xFF0F172A),
                onClick = onOpenParties,
                testTag = "kpi_total_outstanding_card",
                modifier = Modifier.weight(1f)
            )
            SummaryKpiTile(
                value = InrFormatter.formatShort(netProfit, includeSign = true),
                label = if (isProfit) "Net Profit" else "Net Loss",
                icon = if (isProfit) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                iconTint = if (isProfit) Color(0xFF16A34A) else Color(0xFFDC2626),
                iconBg = if (isProfit) {
                    if (isDark) Color(0xFF0E2F1E) else Color(0xFFDCFCE7)
                } else {
                    if (isDark) Color(0xFF3B1216) else Color(0xFFFEE2E2)
                },
                valueColor = if (isProfit) {
                    if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A)
                } else {
                    if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
                },
                onClick = onOpenMonthlyPnL,
                testTag = "kpi_net_profit_card",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryKpiTile(
    value: String,
    label: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    valueColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(iconBg, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 4-column Quick Actions row with soft pastel icon boxes matching the reference phone mockup.
 */
@Composable
fun DashboardQuickActionsRow(
    onAddTrip: () -> Unit,
    onAddFuel: () -> Unit,
    onAddExpense: () -> Unit,
    onMaintenance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionSquare(
                label = "Add Trip",
                icon = Icons.Filled.LocalShipping,
                iconTint = Color(0xFF16A34A),
                bgColor = if (isDark) Color(0xFF0E2F1E) else Color(0xFFE8FAEE),
                onClick = onAddTrip,
                testTag = "quick_action_add_trip",
                modifier = Modifier.weight(1f)
            )
            QuickActionSquare(
                label = "Add Fuel",
                icon = Icons.Filled.LocalGasStation,
                iconTint = Color(0xFF0284C7),
                bgColor = if (isDark) Color(0xFF0B2A44) else Color(0xFFE6F4FE),
                onClick = onAddFuel,
                testTag = "quick_action_add_fuel",
                modifier = Modifier.weight(1f)
            )
            QuickActionSquare(
                label = "Add Expense",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconTint = Color(0xFFD97706),
                bgColor = if (isDark) Color(0xFF3A2706) else Color(0xFFFFF5E1),
                onClick = onAddExpense,
                testTag = "quick_action_add_expense",
                modifier = Modifier.weight(1f)
            )
            QuickActionSquare(
                label = "Maintenance",
                icon = Icons.Filled.Build,
                iconTint = Color(0xFF7C3AED),
                bgColor = if (isDark) Color(0xFF281748) else Color(0xFFF3ECFF),
                onClick = onMaintenance,
                testTag = "quick_action_maintenance",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickActionSquare(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    bgColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 86.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .background(bgColor, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 2x4 Feature Service Cards Grid matching the left half of the reference graphic:
 * Trip Entry, Diesel Entry, Expenses, Party/Driver Ledger,
 * Vehicle-wise Profit, Reports & Statements, Maintenance, Staff & Salary.
 */
@Composable
fun DashboardFeatureServiceGrid(
    monthlyProfitLabel: String,
    staffSubtitle: String,
    onTripEntry: () -> Unit,
    onDieselEntry: () -> Unit,
    onExpenses: () -> Unit,
    onPartyLedger: () -> Unit,
    onVehicleProfit: () -> Unit,
    onReports: () -> Unit,
    onMaintenance: () -> Unit,
    onStaffSalary: () -> Unit,
    onOpenAiScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "सभी सुविधाएँ (Fleet Services)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "आसान हिंदी उपयोग",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Row 1: Trip Entry | Diesel Entry
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureServiceTile(
                title = "Trip Entry",
                subtitle = "(ट्रिप जोड़ें) आसानी से",
                icon = Icons.Filled.LocalShipping,
                circleColor = Color(0xFFEF4444),
                onClick = onTripEntry,
                testTag = "hub_tab_trip",
                modifier = Modifier.weight(1f)
            )
            FeatureServiceTile(
                title = "Diesel Entry",
                subtitle = "(Fuel) का हिसाब",
                icon = Icons.Filled.LocalGasStation,
                circleColor = Color(0xFF16A34A),
                onClick = onDieselEntry,
                testTag = "hub_tab_diesel",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: Expenses | Party / Driver Ledger
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureServiceTile(
                title = "Expenses",
                subtitle = "सभी खर्चों का रिकॉर्ड",
                icon = Icons.Filled.CurrencyRupee,
                circleColor = Color(0xFF2563EB),
                onClick = onExpenses,
                testTag = "hub_tab_expense",
                modifier = Modifier.weight(1f)
            )
            FeatureServiceTile(
                title = "Party / Driver Ledger",
                subtitle = "(लेजर व बकाया)",
                icon = Icons.Filled.Calculate,
                circleColor = Color(0xFFF97316),
                onClick = onPartyLedger,
                testTag = "hub_tab_party",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 3: Vehicle-wise Profit | Reports & Statements
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureServiceTile(
                title = "Vehicle-wise Profit",
                subtitle = monthlyProfitLabel,
                icon = Icons.Filled.Groups,
                circleColor = Color(0xFF7C3AED),
                onClick = onVehicleProfit,
                testTag = "hub_tab_monthly_pnl",
                modifier = Modifier.weight(1f)
            )
            FeatureServiceTile(
                title = "Reports & Statements",
                subtitle = "(PDF / रिपोर्ट)",
                icon = Icons.Filled.BarChart,
                circleColor = Color(0xFF0F766E),
                onClick = onReports,
                testTag = "hub_tab_reports",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 4: Maintenance | Staff & Salary
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureServiceTile(
                title = "Maintenance",
                subtitle = "मरम्मत का रिकॉर्ड",
                icon = Icons.Filled.Settings,
                circleColor = Color(0xFFF59E0B),
                onClick = onMaintenance,
                testTag = "hub_tab_maintenance",
                modifier = Modifier.weight(1f)
            )
            FeatureServiceTile(
                title = "Staff & Salary",
                subtitle = staffSubtitle,
                icon = Icons.Filled.Groups,
                circleColor = Color(0xFFE11D48),
                onClick = onStaffSalary,
                testTag = "hub_tab_add_staff_owner_only",
                modifier = Modifier.weight(1f)
            )
        }

        // Compact AI Parchi Scanner action banner (preserves full existing feature prominently)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.35f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenAiScanner)
                .testTag("hub_tab_old_hisab_ai")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF4F46E5).copy(alpha = 0.08f),
                                Color(0xFFF59E0B).copy(alpha = 0.08f)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFFD97706))),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = "AI Scanner",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "पुराना हिसाब AI स्कैनर",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFF59E0B)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "AI",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                    }
                    Text(
                        text = "PDF या पर्ची की फोटो से ऑटो पार्टी + जमा एंट्री",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureServiceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    circleColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = modifier
            .heightIn(min = 114.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .background(circleColor, CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun computeFirmInitials(firmOrTruck: String, ownerName: String): String {
    val source = firmOrTruck.ifBlank { ownerName }.trim()
    if (source.isBlank()) return "TH"
    val words = source.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
        source.length >= 2 -> source.take(2).uppercase()
        else -> source.uppercase()
    }
}
