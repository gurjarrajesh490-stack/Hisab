package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ApprovalStatus
import com.example.model.DateFilterMode
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AutoEmiManager
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.TruckEmiPlan
import java.util.Locale

private enum class ExpenseHubPeriod(val label: String, val mode: DateFilterMode) {
    THIS_MONTH("इस महीने", DateFilterMode.CURRENT_MONTH),
    LAST_MONTH("पिछला महीना", DateFilterMode.LAST_MONTH),
    ALL("सभी", DateFilterMode.ALL_TIME)
}

/**
 * Complete Owner Expense Hub ("खर्चा हिसाब"):
 * - Keeps Main Menu completely clean by moving all added expenses inside this hub.
 * - Tapping any expense category opens that category's expense list + "+ नया खर्चा जोड़ें" button.
 * - Includes Auto Monthly EMI setup inside the EMI tab (and via quick button) so fixed-date
 *   monthly EMIs are posted automatically until the loan tenure finishes.
 * - Pinned bottom button exports & shares ALL expenses of the selected month in a single PDF!
 */
@Composable
fun OwnerExpenseHubDialog(
    expenseItems: List<String>,
    expenses: List<TruckExpense>,
    trucks: List<Truck>,
    emiPlans: List<TruckEmiPlan>,
    preselectedTruckId: String?,
    onTapAddExpenseName: () -> Unit,
    onAddExpenseForCategory: (canonicalName: String, truckId: String?) -> Unit,
    onEditExpense: (TruckExpense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onViewParchiPhoto: (title: String, base64: String) -> Unit,
    onSaveEmiPlan: (TruckEmiPlan) -> Unit,
    onDeleteEmiPlan: (String) -> Unit,
    onShareMonthlyPdf: (periodLabel: String, truckLabel: String, filteredExpenses: List<TruckExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current

    var selectedPeriod by remember { mutableStateOf(ExpenseHubPeriod.THIS_MONTH) }
    // null = category grid, "__ALL__" = all expenses list, otherwise canonical category name
    var activeCategory by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showEmiEditor by remember { mutableStateOf(false) }
    var editingEmiPlan by remember { mutableStateOf<TruckEmiPlan?>(null) }

    val activeTruck = remember(trucks, preselectedTruckId) {
        preselectedTruckId?.let { tid -> trucks.firstOrNull { it.id == tid } }
    }
    val truckLabel = activeTruck?.truckNumber ?: "सभी गाड़ियाँ"

    val periodRange = remember(selectedPeriod) {
        DateUtils.resolveRange(selectedPeriod.mode, "", "")
    }
    val periodLabel = remember(selectedPeriod) {
        DateUtils.periodLabel(selectedPeriod.mode, "", "")
    }

    val truckScopedExpenses = remember(expenses, preselectedTruckId) {
        if (preselectedTruckId.isNullOrBlank()) expenses
        else expenses.filter { it.truckId == preselectedTruckId }
    }

    val periodExpenses = remember(truckScopedExpenses, periodRange) {
        truckScopedExpenses
            .filter { DateUtils.inRange(it.dateIso, periodRange) }
            .sortedWith(compareByDescending<TruckExpense> { it.dateIso }.thenByDescending { it.id })
    }

    val periodTotal = remember(periodExpenses) {
        periodExpenses
            .filter { it.status != ApprovalStatus.REJECTED }
            .sumOf { it.amount }
    }

    val scopedEmiPlans = remember(emiPlans, preselectedTruckId) {
        if (preselectedTruckId.isNullOrBlank()) emiPlans
        else emiPlans.filter { it.truckId == preselectedTruckId || it.truckId.isBlank() }
    }

    val categoryStatsMap = remember(periodExpenses) {
        periodExpenses
            .filter { it.status != ApprovalStatus.REJECTED }
            .groupBy { it.expenseName.trim().lowercase(Locale.US) }
            .mapValues { (_, list) -> list.size to list.sumOf { it.amount } }
    }

    val filteredCategories = remember(expenseItems, searchQuery, language) {
        val cleanQ = searchQuery.trim().lowercase(Locale.US)
        expenseItems.mapIndexed { idx, name -> (idx + 1) to name }.filter { (code, canonical) ->
            if (cleanQ.isBlank()) true
            else {
                val loc = ExpenseCodeHelper.localizedName(canonical, language).lowercase(Locale.US)
                code.toString() == cleanQ ||
                    canonical.lowercase(Locale.US).contains(cleanQ) ||
                    loc.contains(cleanQ)
            }
        }
    }

    val photoExpensesCount = remember(periodExpenses) {
        periodExpenses.count { it.parchiPhotoBase64.isNotBlank() || it.meterPhotoBase64.isNotBlank() }
    }

    val activeCategoryExpenses = remember(periodExpenses, activeCategory) {
        when (activeCategory) {
            null -> emptyList()
            "__ALL__" -> periodExpenses
            "__PHOTOS__" -> periodExpenses.filter { it.parchiPhotoBase64.isNotBlank() || it.meterPhotoBase64.isNotBlank() }
            else -> periodExpenses.filter { it.expenseName.equals(activeCategory, ignoreCase = true) }
        }
    }

    val activeCategoryTotal = remember(activeCategoryExpenses) {
        activeCategoryExpenses
            .filter { it.status != ApprovalStatus.REJECTED }
            .sumOf { it.amount }
    }

    Dialog(
        onDismissRequest = {
            if (activeCategory != null) {
                activeCategory = null
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(min = 520.dp, max = 760.dp)
                .testTag("owner_expense_hub_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A1628),
                                    Color(0xFF15294B),
                                    Color(0xFF311B11)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                if (activeCategory != null) {
                                    IconButton(
                                        onClick = { activeCategory = null },
                                        modifier = Modifier.size(36.dp).testTag("expense_hub_back_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "वापस",
                                            tint = Color.White
                                        )
                                    }
                                    if (activeCategory != "__ALL__" && activeCategory != "__PHOTOS__") {
                                        ExpenseCategoryLogoBox(
                                            canonicalName = activeCategory!!,
                                            contentDescription = ExpenseCodeHelper.localizedName(activeCategory!!, language),
                                            highlighted = true,
                                            boxSize = 36.dp,
                                            iconSize = 20.dp
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val headerTitle = when (activeCategory) {
                                        null -> "खर्चा हिसाब (Expenses)"
                                        "__ALL__" -> "सभी खर्चे (${activeCategoryExpenses.size})"
                                        "__PHOTOS__" -> "अपलोड फोटो (${activeCategoryExpenses.size})"
                                        else -> ExpenseCodeHelper.localizedName(activeCategory!!, language)
                                    }
                                    Text(
                                        text = headerTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$truckLabel • $periodLabel • कुल: ${InrFormatter.format(if (activeCategory == null) periodTotal else activeCategoryTotal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("expense_hub_close_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "बंद करें", tint = Color.White)
                            }
                        }

                        // Period Selector Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpenseHubPeriod.entries.forEach { period ->
                                val selected = selectedPeriod == period
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clickable { selectedPeriod = period }
                                        .testTag("expense_hub_period_${period.name.lowercase()}")
                                ) {
                                    Text(
                                        text = period.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color(0xFF0B1324) else Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Main Body
                if (activeCategory == null) {
                    // CATEGORY GRID VIEW
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Quick Actions Strip: All Expenses | Auto EMI | + Custom Category
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { activeCategory = "__ALL__" }
                                    .testTag("expense_hub_view_all_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "सभी खर्चे (${periodExpenses.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            if (photoExpensesCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = semantic.fastagContainer,
                                    border = BorderStroke(1.dp, semantic.fastag.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .clickable { activeCategory = "__PHOTOS__" }
                                        .testTag("expense_hub_view_photos_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Image,
                                            contentDescription = null,
                                            tint = semantic.onFastagContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "फोटो ($photoExpensesCount)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onFastagContainer
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.profitContainer,
                                border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { activeCategory = "EMI" }
                                    .testTag("expense_hub_auto_emi_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = semantic.onProfitContainer, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = if (scopedEmiPlans.isNotEmpty()) "ऑटो EMI (${scopedEmiPlans.size} चालू)" else "ऑटो EMI सेटअप",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onProfitContainer
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.amberContainer,
                                border = BorderStroke(1.dp, semantic.amberAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { onTapAddExpenseName() }
                                    .testTag("expense_hub_add_custom_name_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = semantic.onAmberContainer, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "नया नाम",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onAmberContainer
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("खर्चा खोजें (जैसे Diesel, Tyre, EMI)...", style = MaterialTheme.typography.bodySmall) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "साफ़ करें", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "जिस खर्चे पर टैप करेंगे, उसके सभी जोड़े गए खर्चे और जोड़ने का ऑप्शन खुलेगा:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filteredCategories, key = { (_, name) -> name }) { (code, canonical) ->
                                val localized = ExpenseCodeHelper.localizedName(canonical, language)
                                val stat = categoryStatsMap[canonical.trim().lowercase(Locale.US)]
                                val count = stat?.first ?: 0
                                val totalAmt = stat?.second ?: 0.0
                                val isEmi = canonical.equals("EMI", ignoreCase = true)

                                ExpenseCategoryHubTile(
                                    code = code,
                                    canonicalName = canonical,
                                    localizedName = localized,
                                    count = count,
                                    totalAmount = totalAmt,
                                    autoEmiBadge = isEmi && scopedEmiPlans.any { it.active },
                                    onClick = { activeCategory = canonical }
                                )
                            }
                        }
                    }
                } else {
                    // SELECTED CATEGORY (OR ALL) DETAIL VIEW
                    val isEmiCategory = activeCategory.equals("EMI", ignoreCase = true)
                    val isAllView = activeCategory == "__ALL__" || activeCategory == "__PHOTOS__"

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Primary "+ Add New [Category] Expense" button
                        if (!isAllView) {
                            item {
                                val catDisplay = ExpenseCodeHelper.localizedName(activeCategory!!, language)
                                Button(
                                    onClick = {
                                        onAddExpenseForCategory(activeCategory!!, preselectedTruckId)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFEA580C),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("expense_hub_add_in_category_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "+ नया $catDisplay खर्चा जोड़ें",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        // AUTO MONTHLY EMI MANAGEMENT SECTION (inside EMI tab)
                        if (isEmiCategory) {
                            item {
                                AutoEmiPlansSectionCard(
                                    plans = scopedEmiPlans,
                                    allExpenses = truckScopedExpenses,
                                    onAddPlan = {
                                        editingEmiPlan = null
                                        showEmiEditor = true
                                    },
                                    onEditPlan = { plan ->
                                        editingEmiPlan = plan
                                        showEmiEditor = true
                                    },
                                    onDeletePlan = onDeleteEmiPlan
                                )
                            }
                        }

                        // Section Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isAllView) {
                                        "दर्ज किए गए सभी खर्चे (${activeCategoryExpenses.size})"
                                    } else {
                                        "दर्ज किए गए खर्चे (${activeCategoryExpenses.size})"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "कुल: ${InrFormatter.format(activeCategoryTotal)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = semantic.kharcha
                                )
                            }
                        }

                        if (activeCategoryExpenses.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            text = "$periodLabel में कोई खर्चा दर्ज नहीं है",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isEmiCategory) {
                                                "ऊपर '+ ऑटो EMI सेट करें' या '+ नया किस्त (EMI) खर्चा जोड़ें' दबाएं।"
                                            } else {
                                                "ऊपर दिए गए बटन से नया खर्चा जोड़ें या अवधि बदलें।"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(activeCategoryExpenses, key = { "hub_exp_${it.id}" }) { exp ->
                                val codedName = ExpenseCodeHelper.formatExpenseWithCode(exp.expenseName, expenseItems, language)
                                ExpenseHubEntryCard(
                                    expense = exp,
                                    codedExpenseName = codedName,
                                    onEdit = { onEditExpense(exp) },
                                    onDelete = { onDeleteExpense(exp.id) },
                                    onViewPhoto = {
                                        if (exp.parchiPhotoBase64.isNotBlank()) {
                                            onViewParchiPhoto("${exp.truckNumber} • $codedName", exp.parchiPhotoBase64)
                                        }
                                    },
                                    onViewMeterPhoto = {
                                        if (exp.meterPhotoBase64.isNotBlank()) {
                                            onViewParchiPhoto("${exp.truckNumber} • डीजल पंप ⛽ मीटर फोटो", exp.meterPhotoBase64)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // 3. PINNED BOTTOM BAR — Share ALL Monthly Expenses PDF
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                onShareMonthlyPdf(periodLabel, truckLabel, periodExpenses)
                            },
                            enabled = periodExpenses.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.heroStart,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("expense_hub_share_monthly_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$periodLabel के सभी खर्चे PDF शेयर करें (${InrFormatter.format(periodTotal)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEmiEditor) {
        AddOrEditAutoEmiDialog(
            existingPlan = editingEmiPlan,
            trucks = trucks,
            preselectedTruckId = preselectedTruckId,
            onDismiss = {
                showEmiEditor = false
                editingEmiPlan = null
            },
            onSave = { plan ->
                onSaveEmiPlan(plan)
                showEmiEditor = false
                editingEmiPlan = null
            }
        )
    }
}

@Composable
private fun ExpenseCategoryHubTile(
    code: Int,
    canonicalName: String,
    localizedName: String,
    count: Int,
    totalAmount: Double,
    autoEmiBadge: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val hasSpend = count > 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                color = when {
                    hasSpend -> semantic.kharcha.copy(alpha = 0.12f)
                    autoEmiBadge -> semantic.profit.copy(alpha = 0.10f)
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("expense_hub_category_${canonicalName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(54.dp)
        ) {
            ExpenseCategoryLogoBox(
                canonicalName = canonicalName,
                contentDescription = localizedName,
                highlighted = hasSpend || autoEmiBadge,
                boxSize = 46.dp,
                iconSize = 23.dp
            )

            // Crisp Top-Right Number Badge (high contrast in both dark & light mode)
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.90f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$code",
                        fontSize = 8.sp,
                        lineHeight = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFDE68A),
                        maxLines = 1
                    )
                }
            }

            // Entry Count Dot (Top-Left) when expenses exist in this period
            if (hasSpend) {
                Surface(
                    shape = CircleShape,
                    color = semantic.kharcha,
                    border = BorderStroke(1.2.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (count > 99) "99" else "$count",
                            fontSize = 8.sp,
                            lineHeight = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            } else if (autoEmiBadge) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = semantic.profit,
                    border = BorderStroke(1.dp, Color.White),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Text(
                        text = "AUTO",
                        fontSize = 7.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Text(
            text = localizedName,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (hasSpend) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        if (hasSpend) {
            Text(
                text = InrFormatter.format(totalAmount),
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = semantic.kharcha,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AutoEmiPlansSectionCard(
    plans: List<TruckEmiPlan>,
    allExpenses: List<TruckExpense>,
    onAddPlan: () -> Unit,
    onEditPlan: (TruckEmiPlan) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = semantic.profitContainer.copy(alpha = 0.42f)),
        border = BorderStroke(1.2.dp, semantic.profit.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auto_emi_section_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = semantic.onProfitContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "ऑटो मासिक EMI (Auto Monthly EMI)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.onProfitContainer
                        )
                        Text(
                            text = "फिक्स तारीख व कुल महीने सेट करें — लोन खत्म होने तक हर महीने ऑटो EMI जुड़ेगी।",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onProfitContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Button(
                onClick = onAddPlan,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.profit,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("add_auto_emi_plan_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("+ ऑटो मासिक EMI प्लान जोड़ें", fontWeight = FontWeight.ExtraBold)
            }

            if (plans.isNotEmpty()) {
                HorizontalDivider(color = semantic.profit.copy(alpha = 0.25f))
                plans.forEach { plan ->
                    val postedCount = AutoEmiManager.countPostedInstallments(plan, allExpenses)
                    val remaining = (plan.totalMonths - postedCount).coerceAtLeast(0)
                    val isDone = AutoEmiManager.isPlanCompleted(plan, allExpenses)
                    val endMonthLabel = AutoEmiManager.formatYearMonthLabel(
                        AutoEmiManager.calculateEndMonthIso(plan.startMonthIso, plan.totalMonths)
                    )
                    val startMonthLabel = AutoEmiManager.formatYearMonthLabel(plan.startMonthIso)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_emi_plan_card_${plan.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${plan.truckNumber.ifBlank { "ट्रक" }} • ${plan.lenderName.ifBlank { "ट्रक EMI" }}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "हर महीने ${plan.dueDayOfMonth} तारीख • $startMonthLabel → $endMonthLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = InrFormatter.format(plan.monthlyAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = semantic.kharcha
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDone) semantic.profitContainer else semantic.amberContainer
                                ) {
                                    Text(
                                        text = if (isDone) {
                                            "सभी ${plan.totalMonths} किस्त पूरी ✓"
                                        } else {
                                            "किस्त $postedCount/${plan.totalMonths} पूरी • $remaining बाकी"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDone) semantic.onProfitContainer else semantic.onAmberContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { onEditPlan(plan) },
                                        modifier = Modifier.size(36.dp).testTag("edit_auto_emi_${plan.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "EMI प्लान एडिट करें", tint = semantic.heroStart, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeletePlan(plan.id) },
                                        modifier = Modifier.size(36.dp).testTag("delete_auto_emi_${plan.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "EMI प्लान हटाएं", tint = semantic.kharcha, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseHubEntryCard(
    expense: TruckExpense,
    codedExpenseName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewPhoto: () -> Unit,
    onViewMeterPhoto: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val isAutoEmi = AutoEmiManager.isAutoGeneratedEmi(expense)
    val cleanNote = com.example.util.StaffSalaryTagHelper.stripTag(AutoEmiManager.stripEmiTag(expense.note))
    val (statusLabel, statusBg, statusFg) = when (expense.status) {
        ApprovalStatus.APPROVED -> Triple("स्वीकृत", semantic.profitContainer, semantic.onProfitContainer)
        ApprovalStatus.REJECTED -> Triple("रिजेक्ट", semantic.kharchaContainer, semantic.onKharchaContainer)
        else -> Triple("पेंडिंग", semantic.amberContainer, semantic.onAmberContainer)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hub_expense_card_${expense.id}")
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = codedExpenseName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isAutoEmi) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.profitContainer
                            ) {
                                Text(
                                    text = "⚡ ऑटो EMI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onProfitContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusBg
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${DateUtils.formatDisplayDate(expense.dateIso)} • ${expense.truckNumber.ifBlank { "गाड़ी" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (expense.dieselLiters > 0.0 || expense.odometerKm > 0.0) {
                        val fuelInfo = listOfNotNull(
                            expense.dieselLiters.takeIf { it > 0.0 }?.let { "${InrFormatter.formatCompact(it)} लीटर" },
                            expense.odometerKm.takeIf { it > 0.0 }?.let { "मीटर: ${InrFormatter.formatCompact(it)} km" }
                        ).joinToString(" • ")
                        Text(
                            text = "⛽ $fuelInfo",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.amberAccent
                        )
                    }
                    if (cleanNote.isNotBlank()) {
                        Text(
                            text = cleanNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = InrFormatter.format(expense.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = semantic.kharcha
                )
            }

            // Inline clickable uploaded photo thumbnails with exact KB size (tap to zoom)
            if (expense.parchiPhotoBase64.isNotBlank() || expense.meterPhotoBase64.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        UploadedPhotoPreviewTile(
                            base64Photo = expense.parchiPhotoBase64,
                            label = "बिल / पर्ची",
                            accentColor = semantic.fastag,
                            onClick = onViewPhoto,
                            modifier = Modifier.testTag("hub_photo_thumb_${expense.id}")
                        )
                    }
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        UploadedPhotoPreviewTile(
                            base64Photo = expense.meterPhotoBase64,
                            label = "पंप ⛽ मीटर",
                            accentColor = semantic.amberAccent,
                            onClick = onViewMeterPhoto,
                            modifier = Modifier.testTag("hub_meter_thumb_${expense.id}")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("hub_edit_expense_${expense.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "खर्चा एडिट करें", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("एडिट", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    if (expense.meterPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewMeterPhoto,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("मीटर देखें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (expense.parchiPhotoBase64.isNotBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("फोटो देखें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("hub_delete_expense_${expense.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "खर्चा डिलीट करें", tint = semantic.kharcha)
                }
            }
        }
    }
}

@Composable
private fun AddOrEditAutoEmiDialog(
    existingPlan: TruckEmiPlan?,
    trucks: List<Truck>,
    preselectedTruckId: String?,
    onDismiss: () -> Unit,
    onSave: (TruckEmiPlan) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val initialTruck = remember(existingPlan, trucks, preselectedTruckId) {
        existingPlan?.let { ep -> trucks.firstOrNull { it.id == ep.truckId } }
            ?: preselectedTruckId?.let { tid -> trucks.firstOrNull { it.id == tid } }
            ?: trucks.firstOrNull()
    }
    var selectedTruckId by remember { mutableStateOf(initialTruck?.id.orEmpty()) }
    var lenderName by remember { mutableStateOf(existingPlan?.lenderName.orEmpty()) }
    var amountText by remember {
        mutableStateOf(existingPlan?.monthlyAmount?.takeIf { it > 0.0 }?.let { InrFormatter.formatCompact(it) }.orEmpty())
    }
    var dueDayText by remember { mutableStateOf((existingPlan?.dueDayOfMonth ?: 5).toString()) }
    var startMonthText by remember { mutableStateOf(existingPlan?.startMonthIso ?: AutoEmiManager.currentYearMonthIso()) }
    var totalMonthsText by remember { mutableStateOf((existingPlan?.totalMonths ?: 36).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val parsedDay = dueDayText.trim().toIntOrNull()?.coerceIn(1, 31) ?: 5
    val parsedMonths = totalMonthsText.trim().toIntOrNull()?.coerceIn(1, 180) ?: 0
    val previewEndMonth = remember(startMonthText, parsedMonths) {
        if (parsedMonths > 0) AutoEmiManager.formatYearMonthLabel(
            AutoEmiManager.calculateEndMonthIso(startMonthText, parsedMonths)
        ) else "—"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingPlan != null) "ऑटो EMI प्लान एडिट करें" else "नया ऑटो मासिक EMI सेट करें",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (trucks.isNotEmpty()) {
                    Text("गाड़ी चुनें (Truck)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        trucks.forEach { truck ->
                            FilterChip(
                                selected = selectedTruckId == truck.id,
                                onClick = { selectedTruckId = truck.id },
                                label = { Text(truck.truckNumber) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = lenderName,
                    onValueChange = { lenderName = it },
                    label = { Text("बैंक / फाइनेंस नाम (जैसे HDFC, Shriram)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emi_lender_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("हर महीने की EMI राशि (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emi_amount_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter(Char::isDigit).take(2) },
                        label = { Text("फिक्स तारीख (1-31) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("emi_due_day_input")
                    )
                    OutlinedTextField(
                        value = totalMonthsText,
                        onValueChange = { totalMonthsText = it.filter(Char::isDigit).take(3) },
                        label = { Text("कुल महीने (EMI) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("emi_total_months_input")
                    )
                }

                OutlinedTextField(
                    value = startMonthText,
                    onValueChange = { startMonthText = it.trim() },
                    label = { Text("शुरुआती महीना (YYYY-MM)") },
                    placeholder = { Text("2026-12") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emi_start_month_input")
                )

                if (parsedAmount > 0.0 && parsedMonths > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.profitContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "हर महीने $parsedDay तारीख को ${InrFormatter.format(parsedAmount)} ऑटो EMI जुड़ेगी",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onProfitContainer
                            )
                            Text(
                                text = "कुल $parsedMonths किस्त • खत्म: $previewEndMonth • कुल लोन EMI: ${InrFormatter.format(parsedAmount * parsedMonths)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onProfitContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosenTruck = trucks.firstOrNull { it.id == selectedTruckId } ?: trucks.firstOrNull()
                    if (chosenTruck == null) {
                        errorMsg = "पहले कम से कम एक गाड़ी (Truck) जोड़ें।"
                        return@Button
                    }
                    if (parsedAmount <= 0.0) {
                        errorMsg = "सही EMI राशि डालें।"
                        return@Button
                    }
                    val rawDay = dueDayText.trim().toIntOrNull()
                    if (rawDay == null || rawDay !in 1..31) {
                        errorMsg = "फिक्स तारीख 1 से 31 के बीच डालें।"
                        return@Button
                    }
                    val rawMonths = totalMonthsText.trim().toIntOrNull()
                    if (rawMonths == null || rawMonths !in 1..180) {
                        errorMsg = "कुल महीने 1 से 180 के बीच डालें।"
                        return@Button
                    }
                    val ymRegex = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
                    if (!ymRegex.matches(startMonthText.trim())) {
                        errorMsg = "शुरुआती महीना YYYY-MM फॉर्मेट में डालें (जैसे ${AutoEmiManager.currentYearMonthIso()})।"
                        return@Button
                    }
                    onSave(
                        TruckEmiPlan(
                            id = existingPlan?.id ?: java.util.UUID.randomUUID().toString().take(12),
                            truckId = chosenTruck.id,
                            truckNumber = chosenTruck.truckNumber,
                            lenderName = lenderName.trim().ifBlank { "ट्रक फाइनेंस EMI" },
                            monthlyAmount = parsedAmount,
                            dueDayOfMonth = rawDay,
                            startMonthIso = startMonthText.trim(),
                            totalMonths = rawMonths,
                            active = true
                        )
                    )
                },
                modifier = Modifier.testTag("save_auto_emi_plan_button")
            ) {
                Text("सेव करें (ऑटो चालू)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करें")
            }
        }
    )
}
