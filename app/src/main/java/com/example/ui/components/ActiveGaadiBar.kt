package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Truck
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage

/**
 * Sticky app-wide Active Gaadi Switcher Bar.
 * Tapping any truck (e.g., RJ32GE9192 or RJ32GE3992) scopes the ENTIRE app —
 * Dashboard KPIs, Approvals, Ledger, Staff Cash-in-Hand, Supplier Hisab, and Quick Entry forms —
 * exclusively to that truck. Tapping "All Gaadi" returns to the combined fleet view.
 */
@Composable
fun ActiveGaadiSwitcherBar(
    trucks: List<Truck>,
    selectedTruckId: String?,
    onSelectTruck: (String?) -> Unit,
    onTapAddTruck: (() -> Unit)? = null
) {
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current
    val activeTruck = trucks.firstOrNull { it.id == selectedTruckId }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_gaadi_switcher_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Active status caption strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalShipping,
                        contentDescription = null,
                        tint = if (activeTruck != null) semantic.profit else semantic.heroStart,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (activeTruck != null) {
                            activeSingleTruckBanner(language, activeTruck.truckNumber)
                        } else {
                            allTrucksBanner(language, trucks.size)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (activeTruck != null) semantic.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (activeTruck != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.profitContainer,
                        modifier = Modifier
                            .clickable { onSelectTruck(null) }
                            .testTag("clear_active_gaadi_pill")
                    ) {
                        Text(
                            text = allGaadiChipLabel(language),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onProfitContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Horizontal 48dp touch-target truck selector pills
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // "All Gaadi" pill
                item(key = "all_trucks") {
                    val isAllSelected = selectedTruckId.isNullOrBlank()
                    GaadiSelectorPill(
                        label = "${allGaadiChipLabel(language)} (${trucks.size})",
                        selected = isAllSelected,
                        accentColor = semantic.heroStart,
                        showTruckIcon = false,
                        onClick = { onSelectTruck(null) },
                        testTag = "gaadi_switcher_all"
                    )
                }

                // One pill per truck (e.g., RJ32GE9192, RJ32GE3992)
                items(trucks, key = { it.id }) { truck ->
                    val isSelected = selectedTruckId == truck.id
                    GaadiSelectorPill(
                        label = truck.truckNumber,
                        selected = isSelected,
                        accentColor = semantic.profit,
                        showTruckIcon = true,
                        onClick = { onSelectTruck(truck.id) },
                        testTag = "gaadi_switcher_${truck.truckNumber}"
                    )
                }

                // Owner "+ Add Gaadi" pill right inside the top bar
                if (onTapAddTruck != null) {
                    item(key = "add_truck_btn") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clickable(onClick = onTapAddTruck)
                                .testTag("gaadi_switcher_add_truck")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = addGaadiChipLabel(language),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = addGaadiChipLabel(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun GaadiSelectorPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    showTruckIcon: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            } else if (showTruckIcon) {
                Icon(
                    imageVector = Icons.Filled.LocalShipping,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.DirectionsBus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

private fun allGaadiChipLabel(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "सभी गाड़ी"
    AppLanguage.EN -> "All Trucks"
    AppLanguage.PA -> "ਸਾਰੀਆਂ ਗੱਡੀਆਂ"
    AppLanguage.GU -> "બધી ગાડી"
    AppLanguage.MR -> "सर्व गाड्या"
    AppLanguage.BN -> "সব গাড়ি"
    AppLanguage.TA -> "அனைத்து வண்டிகள்"
    AppLanguage.TE -> "అన్ని వాహనాలు"
    AppLanguage.KN -> "ಎಲ್ಲಾ ವಾಹನಗಳು"
    AppLanguage.ML -> "എല്ലാ വണ്ടികളും"
    AppLanguage.OR -> "ସବୁ ଗାଡ଼ି"
}

private fun addGaadiChipLabel(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "गाड़ी जोड़ें"
    AppLanguage.EN -> "Add Truck"
    AppLanguage.PA -> "ਗੱਡੀ ਜੋੜੋ"
    AppLanguage.GU -> "ગાડી ઉમેરો"
    AppLanguage.MR -> "गाडी जोडा"
    AppLanguage.BN -> "গাড়ি যোগ"
    AppLanguage.TA -> "வண்டி சேர்"
    AppLanguage.TE -> "వాహనం జోడించు"
    AppLanguage.KN -> "ವಾಹನ ಸೇರಿಸಿ"
    AppLanguage.ML -> "വണ്ടി ചേർക്കുക"
    AppLanguage.OR -> "ଗାଡ଼ି ଯୋଡ଼ନ୍ତୁ"
}

private fun activeSingleTruckBanner(language: AppLanguage, truckNumber: String): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "चालू गाड़ी: $truckNumber (पूरा हिसाब इसी गाड़ी का)"
    AppLanguage.EN -> "Active Truck: $truckNumber (Whole app scoped)"
    AppLanguage.PA -> "ਚਾਲੂ ਗੱਡੀ: $truckNumber (ਪੂਰਾ ਹਿਸਾਬ ਇਸ ਗੱਡੀ ਦਾ)"
    AppLanguage.GU -> "ચાલુ ગાડી: $truckNumber (આખો હિસાબ આ ગાડીનો)"
    AppLanguage.MR -> "सुरू गाडी: $truckNumber (संपूर्ण हिशोब या गाडीचा)"
    AppLanguage.BN -> "সক্রিয় গাড়ি: $truckNumber (সম্পূর্ণ হিসাব এই গাড়ির)"
    AppLanguage.TA -> "தேர்ந்தெடுத்த வண்டி: $truckNumber"
    AppLanguage.TE -> "ఎంచుకున్న వాహనం: $truckNumber"
    AppLanguage.KN -> "ಆಯ್ಕೆ ಮಾಡಿದ ವಾಹನ: $truckNumber"
    AppLanguage.ML -> "തിരഞ്ഞെടുത്ത വണ്ടി: $truckNumber"
    AppLanguage.OR -> "ଚାଲୁ ଗାଡ଼ି: $truckNumber (ଏହି ଗାଡ଼ିର ହିସାବ)"
}

private fun allTrucksBanner(language: AppLanguage, count: Int): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "गाड़ी चुनें — जिस गाड़ी पर टैप करेंगे उसी का हिसाब चलेगा ($count)"
    AppLanguage.EN -> "Tap a Truck to view its separate Hisab ($count trucks)"
    AppLanguage.PA -> "ਗੱਡੀ ਚੁਣੋ — ਜਿਸ ਗੱਡੀ ਤੇ ਟੈਪ ਕਰੋਗੇ ਉਸਦਾ ਹਿਸਾਬ ਚੱਲੇਗਾ ($count)"
    AppLanguage.GU -> "ગાડી પસંદ કરો — જે ગાડી પર ટેપ કરશો તેનો હિસાબ દેખાશે ($count)"
    AppLanguage.MR -> "गाडी निवडा — ज्या गाडीवर टॅप कराल तिचा हिशोब दिसेल ($count)"
    AppLanguage.BN -> "গাড়ি বেছে নিন — যে গাড়িতে ট্যাপ করবেন তার হিসাব চলবে ($count)"
    AppLanguage.TA -> "வண்டியைத் தேர்ந்தெடுக்கவும் ($count)"
    AppLanguage.TE -> "వాహనాన్ని ఎంచుకోండి ($count)"
    AppLanguage.KN -> "ವಾಹನವನ್ನು ಆಯ್ಕೆ ಮಾಡಿ ($count)"
    AppLanguage.ML -> "വണ്ടി തിരഞ്ഞെടുക്കുക ($count)"
    AppLanguage.OR -> "ଗାଡ଼ି ବାଛନ୍ତୁ — ଯେଉଁ ଗାଡ଼ିରେ ଟ୍ୟାପ୍ କରିବେ ତାହାର ହିସାବ ($count)"
}
