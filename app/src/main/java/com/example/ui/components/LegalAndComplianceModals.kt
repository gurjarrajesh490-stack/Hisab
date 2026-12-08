package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTruckSemanticColors

enum class LegalPolicyTab(val label: String) {
    TERMS("Terms & Conditions"),
    PRIVACY("Privacy Policy")
}

@Composable
fun LegalPoliciesDialog(
    initialTab: LegalPolicyTab = LegalPolicyTab.TERMS,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val semantic = LocalTruckSemanticColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (activeTab == LegalPolicyTab.TERMS) Icons.Filled.Gavel else Icons.Filled.Policy,
                    contentDescription = null,
                    tint = semantic.heroStart
                )
                Text(
                    text = if (activeTab == LegalPolicyTab.TERMS) "Terms & Conditions" else "Privacy Policy",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    LegalPolicyTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(index, LegalPolicyTab.entries.size),
                            modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }

                if (activeTab == LegalPolicyTab.TERMS) {
                    LegalSectionCard(
                        title = "1. ऐप का उपयोग (App Purpose)",
                        body = "Truck Hisab एक ट्रांसपोर्ट फ़्लीट हिसाब-किताब ऐप है जिसे ट्रक मालिक (Owner), ड्राइवर/मुनीम (Staff) और सप्लायर (Supplier) के दैनिक भाड़ा, खर्चा, सैलरी, कमीशन और कैश हैंडओवर रिकॉर्ड करने के लिए बनाया गया है। यह कोई बैंक, लोन, पेमेंट गेटवे या सरकारी टैक्स फाइलिंग ऐप नहीं है।"
                    )
                    LegalSectionCard(
                        title = "2. अकाउंट और रोल नियंत्रण (Owner Responsibility)",
                        body = "ऐप में Google Email ID से लॉगिन किया जाता है। Owner को Staff और Supplier जोड़ने, Approve, Reject या Block करने का पूरा अधिकार है। Owner यह सुनिश्चित करने के लिए ज़िम्मेदार है कि वह केवल अधिकृत व्यक्तियों की Email ID को ही एक्सेस दे।"
                    )
                    LegalSectionCard(
                        title = "3. AI पन्ना स्कैनर डिस्क्लेमर (AI Accuracy Notice)",
                        body = "AI पन्ना और कोड स्कैनर केवल सहायक (Assistant) टूल है। AI द्वारा पढ़े गए कोड, खर्चा नाम या रकम केवल ड्राफ़्ट होते हैं — हर एंट्री सेव करने से पहले रकम और श्रेणी की जाँच व पुष्टि करना यूज़र की ज़िम्मेदारी है।"
                    )
                    LegalSectionCard(
                        title = "4. वित्तीय रिकॉर्ड और बैकअप",
                        body = "सही हिसाब, सैलरी भुगतान, पार्टनर शेयर और टैक्स/जीएसटी अनुपालन की अंतिम ज़िम्मेदारी यूज़र/मालिक की है। ज़रूरत पड़ने पर आप Ledger से PDF एक्सपोर्ट करके रिकॉर्ड रख सकते हैं।"
                    )
                    LegalSectionCard(
                        title = "5. अकाउंट बंद करना (Account Termination)",
                        body = "आप किसी भी समय ऐप के अंदर 'Delete Account & Data' विकल्प से अपना अकाउंट और डेटा स्थायी रूप से हटा सकते हैं।"
                    )
                } else {
                    LegalSectionCard(
                        title = "1. हम कौन-सा डेटा एकत्र करते हैं (Data Collected)",
                        body = "• Google अकाउंट जानकारी: आपका नाम और Email ID (केवल लॉगिन और रोल पहचान के लिए)।\n• ट्रांसपोर्ट रिकॉर्ड: गाड़ियों के नंबर, भाड़ा, खर्चे, सैलरी/कमीशन, पार्टनर और सप्लायर हिसाब।\n• वैकल्पिक बिल/पर्ची फोटो: केवल तब जब आप खुद फोटो चुनते या खींचते हैं।"
                    )
                    LegalSectionCard(
                        title = "2. कैमरा और फोटो परमिशन (Permissions Minimization)",
                        body = "• Camera: केवल तब इस्तेमाल होता है जब आप AI पन्ना स्कैनर में बिल/पर्ची की फोटो खींचना चुनते हैं।\n• Photo Picker: गैलरी से फोटो चुनने के लिए Android Photo Picker का उपयोग होता है — ऐप आपकी पूरी फ़ोन स्टोरेज या अन्य फ़ाइलों को नहीं पढ़ता।"
                    )
                    LegalSectionCard(
                        title = "3. AI प्रोसेसिंग और क्लाउड सुरक्षा (Data Security)",
                        body = "आपका डेटा Google Firebase (Auth व Cloud Firestore) पर एन्क्रिप्टेड रूप से सुरक्षित रहता है और प्रत्येक Owner का डेटा केवल उनके और उनके द्वारा Approved Staff/Supplier तक ही सीमित रहता है। AI स्कैन दबाने पर केवल चुना गया बिल फोटो/टेक्स्ट सुरक्षित रूप से Google AI सेवा को भेजा जाता है।"
                    )
                    LegalSectionCard(
                        title = "4. कोई विज्ञापन या डेटा बिक्री नहीं (No Data Selling)",
                        body = "हम आपका व्यक्तिगत या वित्तीय डेटा किसी तीसरे पक्ष (Third-Party) को बेचते या विज्ञापन (Ads) के लिए साझा नहीं करते।"
                    )
                    LegalSectionCard(
                        title = "5. डेटा डिलीट करने का अधिकार (Account & Data Deletion)",
                        body = "Google Play पॉलिसी के अनुसार आप किसी भी समय ऐप में 'Privacy, Terms & Account' सेक्शन में जाकर 'Delete Account & Data' द्वारा अपना अकाउंट और उससे जुड़ा सारा क्लाउड डेटा स्थायी रूप से डिलीट कर सकते हैं।"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("legal_dialog_close_button")
            ) {
                Text("समझ गया (Close)")
            }
        }
    )
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DeleteAccountConfirmDialog(
    isOwner: Boolean,
    userEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var acknowledged by remember { mutableStateOf(false) }
    var confirmWord by remember { mutableStateOf("") }
    val canDelete = acknowledged && confirmWord.trim().equals("DELETE", ignoreCase = true) && !isBusy

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.kharcha)
                Text("Delete Account & Data", fontWeight = FontWeight.Bold, color = semantic.kharcha)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.kharchaContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOwner) {
                            "चेतावनी: आपका Owner अकाउंट ($userEmail) और इससे जुड़ा पूरा ट्रांसपोर्ट डेटा (सभी गाड़ियाँ, खर्चे, भाड़ा, कैश हैंडओवर, सप्लायर, स्टाफ एक्सेस, पार्टनर और निकासी) स्थायी रूप से डिलीट हो जाएगा। इसे वापस नहीं लाया जा सकता।"
                        } else {
                            "चेतावनी: आपका लॉगिन अकाउंट ($userEmail) Truck Hisab ऐप से स्थायी रूप से हटा दिया जाएगा। Owner के फ़्लीट रिकॉर्ड सुरक्षित रहेंगे।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onKharchaContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = acknowledged,
                        onCheckedChange = { acknowledged = it },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("delete_account_checkbox")
                    )
                    Text(
                        text = "मैं समझता/समझती हूँ कि यह डेटा हमेशा के लिए डिलीट हो जाएगा।",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = confirmWord,
                    onValueChange = { confirmWord = it },
                    enabled = !isBusy,
                    label = { Text("पुष्टि के लिए DELETE लिखें") },
                    placeholder = { Text("DELETE") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = canDelete,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.kharcha, contentColor = Color.White),
                modifier = Modifier.testTag("delete_account_confirm_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Deleting...")
                } else {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Permanently")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PlayComplianceAccountCard(
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth().testTag("play_compliance_account_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = semantic.heroStart)
                Column {
                    Text(
                        text = "Privacy, Terms & Account Control",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Truck Hisab • नियम, गोपनीयता नीति व अकाउंट डिलीट विकल्प",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenTerms,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_terms_button")
                ) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Terms", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenPrivacy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_privacy_button")
                ) {
                    Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Privacy", maxLines = 1)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedButton(
                onClick = onRequestDeleteAccount,
                border = BorderStroke(1.dp, semantic.kharcha),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.kharcha),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_open_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete Account & Data", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
