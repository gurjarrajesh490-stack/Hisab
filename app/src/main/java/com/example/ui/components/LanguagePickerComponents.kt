package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AppLanguage
import com.example.util.ExpenseCodeHelper
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.stringsFor

/**
 * Full-screen Indian language selector prompted immediately after login on first run.
 */
@Composable
fun LanguageSelectionScreen(
    currentLanguage: AppLanguage,
    onConfirmLanguage: (AppLanguage) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var selected by remember(currentLanguage) { mutableStateOf(currentLanguage) }
    val previewStrings = remember(selected) { stringsFor(selected) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(semantic.heroStart, semantic.heroEnd, MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = semantic.amberAccent,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = "Language",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = previewStrings.chooseLanguageTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Choose Language • अपनी भाषा चुनें",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Text(
                text = previewStrings.chooseLanguageSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(AppLanguage.entries, key = { it.code }) { lang ->
                    val isSelected = selected == lang
                    LanguageChoiceTile(
                        language = lang,
                        isSelected = isSelected,
                        onClick = { selected = lang }
                    )
                }
            }

            Button(
                onClick = { onConfirmLanguage(selected) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.profit,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("language_continue_button")
            ) {
                Text(
                    text = "${previewStrings.continueLabel} (${selected.nativeName})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
    }
}

/**
 * In-app modal dialog to switch language anytime from anywhere inside the app.
 */
@Composable
fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.chooseLanguageTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AppLanguage.entries, key = { it.code }) { lang ->
                    LanguageChoiceTile(
                        language = lang,
                        isSelected = currentLanguage == lang,
                        onClick = {
                            onSelectLanguage(lang)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun LanguageChoiceTile(
    language: AppLanguage,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val bgColor = if (isSelected) semantic.profitContainer else MaterialTheme.colorScheme.surface
    val borderColor = if (isSelected) semantic.profit else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        tonalElevation = if (isSelected) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .testTag("lang_option_${language.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = language.nativeName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) semantic.onProfitContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = language.englishName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) semantic.onProfitContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = semantic.profit,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Compact 48dp-accessible Language Switcher button for headers (dark hero or light surface).
 */
@Composable
fun LanguageSwitcherPill(
    onClick: () -> Unit,
    onDarkBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val currentLanguage = LocalAppLanguage.current
    val bgColor = if (onDarkBackground) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
    val fgColor = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = if (onDarkBackground) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .testTag("open_language_picker_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Translate,
                contentDescription = "Change Language",
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = currentLanguage.nativeName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Reusable Driver-friendly Numbered Expense Code Quick-Finder & Coded Chip List.
 * Displays "(1) डीजल", "(2) टायर / पंक्चर", etc. and allows typing "1" or "2" to immediately
 * preview and open the corresponding expense form.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseCodeQuickCard(
    expenseItems: List<String>,
    onSelectExpense: (canonicalName: String) -> Unit,
    showAddCustomButton: Boolean = false,
    onTapAddExpenseName: (() -> Unit)? = null
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    var codeQuery by remember { mutableStateOf("") }
    val matchedPair = remember(codeQuery, expenseItems) {
        ExpenseCodeHelper.findByCode(codeQuery, expenseItems)
    }
    val hasInvalidCode = codeQuery.isNotBlank() && matchedPair == null

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                        text = strings.quickExpenseTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.quickExpenseSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showAddCustomButton && onTapAddExpenseName != null) {
                    OutlinedButton(
                        onClick = onTapAddExpenseName,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("add_expense_name_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addExpenseName, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Fast numeric code input row (Driver types 1 -> Diesel, 2 -> Tyre)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = codeQuery,
                    onValueChange = { raw ->
                        codeQuery = ExpenseCodeHelper.normalizeDigits(raw).take(3)
                    },
                    label = { Text(strings.expenseCodeLabel) },
                    placeholder = { Text(strings.expenseCodeHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            matchedPair?.let { (_, canonical) ->
                                codeQuery = ""
                                onSelectExpense(canonical)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("expense_code_quick_input")
                )

                if (matchedPair != null) {
                    Button(
                        onClick = {
                            val canonical = matchedPair.second
                            codeQuery = ""
                            onSelectExpense(canonical)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.profit,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("expense_code_open_button")
                    ) {
                        Text(strings.openExpenseBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Live match preview banner when driver enters a code number
            if (matchedPair != null) {
                val (code, canonical) = matchedPair
                val codedLabel = ExpenseCodeHelper.formatCodedLabel(code, canonical, language)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.profitContainer,
                    border = BorderStroke(1.5.dp, semantic.profit),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            codeQuery = ""
                            onSelectExpense(canonical)
                        }
                        .testTag("expense_code_match_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = expenseIconFor(canonical),
                                contentDescription = null,
                                tint = semantic.onProfitContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = codedLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onProfitContainer
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = strings.openExpenseBtn,
                            tint = semantic.onProfitContainer
                        )
                    }
                }
            } else if (hasInvalidCode) {
                Text(
                    text = "${strings.codeRangeError} (1 - ${expenseItems.size})",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.kharcha
                )
            }

            // All Coded Quick-Tap Expense Chips: (1) डीजल, (2) टायर, (3) पंक्चर, ... (30) ब्रोकर कमीशन
            var showAllCodes by remember { mutableStateOf(false) }
            val collapsedCount = 12
            val hasMoreCodes = expenseItems.size > collapsedCount
            val visibleItems = if (showAllCodes || !hasMoreCodes) {
                expenseItems
            } else {
                expenseItems.take(collapsedCount)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                visibleItems.forEachIndexed { index, itemName ->
                    val code = index + 1
                    CodedQuickExpenseChip(
                        code = code,
                        canonicalName = itemName,
                        highlighted = matchedPair?.first == code,
                        onClick = { onSelectExpense(itemName) }
                    )
                }
            }

            if (hasMoreCodes) {
                OutlinedButton(
                    onClick = { showAllCodes = !showAllCodes },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("toggle_all_expense_codes_button")
                ) {
                    Icon(
                        imageVector = if (showAllCodes) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (showAllCodes) {
                            showLessCodesLabel(language)
                        } else {
                            showAllCodesLabel(language, expenseItems.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CodedQuickExpenseChip(
    code: Int,
    canonicalName: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val localized = ExpenseCodeHelper.localizedName(canonicalName, language)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) semantic.profitContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) semantic.profit else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("quick_expense_chip_code_$code")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (highlighted) semantic.profit else semantic.heroStart,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$code",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
            Icon(
                imageVector = expenseIconFor(canonicalName),
                contentDescription = null,
                tint = if (highlighted) semantic.onProfitContainer else semantic.heroStart,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "($code) $localized",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) semantic.onProfitContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun showAllCodesLabel(language: AppLanguage, total: Int): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "सभी कोड देखें (1 - $total)"
    AppLanguage.EN -> "Show All Codes (1 - $total)"
    AppLanguage.PA -> "ਸਾਰੇ ਕੋਡ ਵੇਖੋ (1 - $total)"
    AppLanguage.GU -> "બધા કોડ જુઓ (1 - $total)"
    AppLanguage.MR -> "सर्व कोड पहा (1 - $total)"
    AppLanguage.BN -> "সব কোড দেখুন (1 - $total)"
    AppLanguage.TA -> "அனைத்து கோடுகள் (1 - $total)"
    AppLanguage.TE -> "అన్ని కోడ్‌లు చూడండి (1 - $total)"
    AppLanguage.KN -> "ಎಲ್ಲಾ ಕೋಡ್‌ಗಳು (1 - $total)"
    AppLanguage.ML -> "എല്ലാ കോഡുകളും (1 - $total)"
    AppLanguage.OR -> "ସବୁ କୋଡ୍ ଦେଖନ୍ତୁ (1 - $total)"
}

private fun showLessCodesLabel(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "कम कोड दिखाएँ"
    AppLanguage.EN -> "Show Fewer Codes"
    AppLanguage.PA -> "ਘੱਟ ਕੋਡ ਵੇਖੋ"
    AppLanguage.GU -> "ઓછા કોડ જુઓ"
    AppLanguage.MR -> "कमी कोड पहा"
    AppLanguage.BN -> "কম কোড দেখুন"
    AppLanguage.TA -> "குறைவாக காட்டு"
    AppLanguage.TE -> "తక్కువ చూపించు"
    AppLanguage.KN -> "ಕಡಿಮೆ ತೋರಿಸಿ"
    AppLanguage.ML -> "കുറച്ച് കാണിക്കുക"
    AppLanguage.OR -> "କମ୍ କୋଡ୍ ଦେଖନ୍ତୁ"
}

/**
 * Shandaar 5-to-6-per-row Expense Category Picker Dialog.
 * Opens on tapping the Expense ("खर्चा लिखें") tab instead of cluttering the bottom of the Home screen.
 */
@Composable
fun ExpenseCategoryPickerDialog(
    expenseItems: List<String>,
    truckLabel: String? = null,
    showAddCustomButton: Boolean = false,
    onTapAddExpenseName: (() -> Unit)? = null,
    onSelectExpense: (canonicalName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    var query by remember { mutableStateOf("") }
    val normalizedDigits = remember(query) { ExpenseCodeHelper.normalizeDigits(query) }
    val matchedByCode = remember(normalizedDigits, expenseItems) {
        if (normalizedDigits.isNotBlank() && query.trim().all { it.isDigit() || it in '०'..'९' }) {
            ExpenseCodeHelper.findByCode(normalizedDigits, expenseItems)
        } else null
    }

    val indexedItems = remember(expenseItems, query, language) {
        val cleanQ = query.trim().lowercase()
        expenseItems.mapIndexed { idx, name -> (idx + 1) to name }.filter { (code, canonical) ->
            if (cleanQ.isBlank()) true
            else if (matchedByCode != null) true
            else {
                val loc = ExpenseCodeHelper.localizedName(canonical, language).lowercase()
                code.toString() == normalizedDigits ||
                    canonical.lowercase().contains(cleanQ) ||
                    loc.contains(cleanQ)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 700.dp)
                .testTag("expense_category_picker_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Shandaar Dark-Gold Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A1428),
                                    Color(0xFF15294B),
                                    Color(0xFF2B1C12)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "खर्चा चुनें (Expense Menu)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (!truckLabel.isNullOrBlank()) {
                                    "$truckLabel • किसी भी आइकन पर टैप करें"
                                } else {
                                    "आइकन पर टैप करें या कोड नंबर लिखें (1-${expenseItems.size})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showAddCustomButton && onTapAddExpenseName != null) {
                                Surface(
                                    onClick = {
                                        onDismiss()
                                        onTapAddExpenseName()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFF59E0B),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("picker_add_expense_name_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = strings.addExpenseName,
                                            tint = Color(0xFF0B1324),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "नया",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0B1324)
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("expense_picker_close_button")
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Compact Search / Code Number Input Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(28) },
                        placeholder = {
                            Text(
                                text = "कोड (1, 2, 4) या नाम खोजें...",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val target = matchedByCode?.second ?: indexedItems.firstOrNull()?.second
                                if (target != null) onSelectExpense(target)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_picker_search_input")
                    )

                    if (matchedByCode != null) {
                        Button(
                            onClick = { onSelectExpense(matchedByCode.second) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.profit,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("expense_picker_code_open_button")
                        ) {
                            Text(
                                text = "खोलें",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Shandaar 5-or-6 Per Row Colorful Squircle Icon Grid
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 10.dp)
                ) {
                    val columns = if (maxWidth >= 400.dp) 6 else 5
                    if (indexedItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "कोई खर्चा नहीं मिला",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 480.dp)
                                .testTag("expense_picker_grid")
                        ) {
                            items(
                                items = indexedItems,
                                key = { (code, name) -> "${code}_$name" }
                            ) { (code, canonicalName) ->
                                ExpenseGridIconTile(
                                    code = code,
                                    canonicalName = canonicalName,
                                    highlighted = matchedByCode?.first == code,
                                    onClick = { onSelectExpense(canonicalName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseGridIconTile(
    code: Int,
    canonicalName: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val language = LocalAppLanguage.current
    val localized = ExpenseCodeHelper.localizedName(canonicalName, language)
    val (gradStart, gradEnd) = expenseGradientFor(canonicalName)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 1.dp)
            .testTag("expense_grid_tile_$code")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp)
        ) {
            // Vibrant Glossy Gradient Icon Squircle
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = if (highlighted) 2.2.dp else 1.dp,
                    color = if (highlighted) Color.White else gradEnd.copy(alpha = 0.55f)
                ),
                shadowElevation = if (highlighted) 6.dp else 2.dp,
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        brush = Brush.linearGradient(
                            if (highlighted) listOf(gradStart, gradEnd)
                            else listOf(gradStart.copy(alpha = 0.88f), gradEnd.copy(alpha = 0.72f))
                        ),
                        shape = RoundedCornerShape(15.dp)
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = expenseIconFor(canonicalName),
                        contentDescription = localized,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Crisp Corner Number Badge
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.90f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(19.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$code",
                        fontSize = 8.5.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFDE68A),
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = localized,
            fontSize = 10.sp,
            lineHeight = 12.5.sp,
            fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (highlighted) gradEnd else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun expenseGradientFor(canonicalName: String): Pair<Color, Color> = when {
    canonicalName.contains("Diesel", ignoreCase = true) ||
        canonicalName.contains("Urea", ignoreCase = true) ||
        canonicalName.contains("Oil", ignoreCase = true) -> Color(0xFFEA580C) to Color(0xFFF59E0B)
    canonicalName.contains("Toll", ignoreCase = true) ||
        canonicalName.contains("FASTag", ignoreCase = true) -> Color(0xFF0D9488) to Color(0xFF14B8A6)
    canonicalName.contains("Tyre", ignoreCase = true) ||
        canonicalName.contains("Puncture", ignoreCase = true) ||
        canonicalName.contains("Repair", ignoreCase = true) ||
        canonicalName.contains("Spare", ignoreCase = true) ||
        canonicalName.contains("Grease", ignoreCase = true) ||
        canonicalName.contains("Battery", ignoreCase = true) ||
        canonicalName.contains("Wash", ignoreCase = true) -> Color(0xFF2563EB) to Color(0xFF38BDF8)
    canonicalName.contains("Driver", ignoreCase = true) ||
        canonicalName.contains("Cleaner", ignoreCase = true) -> Color(0xFF7C3AED) to Color(0xFFA855F7)
    canonicalName.contains("Khuraki", ignoreCase = true) ||
        canonicalName.contains("Food", ignoreCase = true) ||
        canonicalName.contains("Tea", ignoreCase = true) -> Color(0xFFDB2777) to Color(0xFFF472B6)
    canonicalName.contains("Loading", ignoreCase = true) ||
        canonicalName.contains("Unloading", ignoreCase = true) ||
        canonicalName.contains("Kanta", ignoreCase = true) ||
        canonicalName.contains("Tarpaulin", ignoreCase = true) ||
        canonicalName.contains("Rope", ignoreCase = true) -> Color(0xFF059669) to Color(0xFF34D399)
    canonicalName.contains("Police", ignoreCase = true) ||
        canonicalName.contains("RTO", ignoreCase = true) ||
        canonicalName.contains("Challan", ignoreCase = true) ||
        canonicalName.contains("Border", ignoreCase = true) ||
        canonicalName.contains("Insurance", ignoreCase = true) ||
        canonicalName.contains("Permit", ignoreCase = true) ||
        canonicalName.contains("Fitness", ignoreCase = true) -> Color(0xFFDC2626) to Color(0xFFF87171)
    canonicalName.contains("Parking", ignoreCase = true) -> Color(0xFF4F46E5) to Color(0xFF818CF8)
    else -> Color(0xFF0284C7) to Color(0xFF38BDF8)
}

private fun expenseIconFor(canonicalName: String): ImageVector = when {
    canonicalName.contains("Diesel", ignoreCase = true) ||
        canonicalName.contains("Urea", ignoreCase = true) ||
        canonicalName.contains("Oil", ignoreCase = true) -> Icons.Filled.LocalGasStation
    canonicalName.contains("Toll", ignoreCase = true) ||
        canonicalName.contains("FASTag", ignoreCase = true) -> Icons.Filled.Toll
    canonicalName.contains("Tyre", ignoreCase = true) ||
        canonicalName.contains("Puncture", ignoreCase = true) ||
        canonicalName.contains("Repair", ignoreCase = true) ||
        canonicalName.contains("Spare", ignoreCase = true) ||
        canonicalName.contains("Grease", ignoreCase = true) ||
        canonicalName.contains("Battery", ignoreCase = true) -> Icons.Filled.Build
    canonicalName.contains("Khuraki", ignoreCase = true) ||
        canonicalName.contains("Food", ignoreCase = true) ||
        canonicalName.contains("Tea", ignoreCase = true) -> Icons.Filled.Restaurant
    canonicalName.contains("Loading", ignoreCase = true) ||
        canonicalName.contains("Unloading", ignoreCase = true) ||
        canonicalName.contains("Kanta", ignoreCase = true) -> Icons.Filled.LocalShipping
    canonicalName.contains("Parking", ignoreCase = true) -> Icons.Filled.LocalParking
    canonicalName.contains("Police", ignoreCase = true) ||
        canonicalName.contains("RTO", ignoreCase = true) ||
        canonicalName.contains("Challan", ignoreCase = true) ||
        canonicalName.contains("Insurance", ignoreCase = true) ||
        canonicalName.contains("Permit", ignoreCase = true) ||
        canonicalName.contains("Fitness", ignoreCase = true) -> Icons.Filled.Shield
    canonicalName.contains("Driver", ignoreCase = true) ||
        canonicalName.contains("Cleaner", ignoreCase = true) -> Icons.Filled.DirectionsCar
    else -> Icons.Filled.ReceiptLong
}
