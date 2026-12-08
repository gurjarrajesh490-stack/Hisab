package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ai.AiPageScanResult
import com.example.ai.ScannedBhadaDraft
import com.example.ai.ScannedExpenseDraft
import com.example.ai.ScannedPaymentDraft
import com.example.model.SupplierAccess
import com.example.model.Truck
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AppLanguage
import com.example.util.DateUtils
import com.example.util.ExpenseCodeHelper
import com.example.util.InrFormatter
import com.example.util.LocalAppLanguage
import com.example.util.ParchiPhotoHelper
import kotlinx.coroutines.launch
import java.io.File

sealed interface AiScanUiState {
    data object Idle : AiScanUiState
    data object Scanning : AiScanUiState
    data class Success(val result: AiPageScanResult) : AiScanUiState
    data class Error(val message: String) : AiScanUiState
}

/**
 * Prominent AI Old Hisab & Handwritten Page Scanner launch banner.
 */
@Composable
fun AiScanEntryBannerCard(
    onClick: () -> Unit
) {
    val language = LocalAppLanguage.current
    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("open_ai_page_scanner_button")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = aiBannerTitle(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = aiBannerSubtitle(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = aiBannerTitle(language),
                    tint = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiParchiScannerDialog(
    trucks: List<Truck>,
    preselectedTruckId: String?,
    expenseItems: List<String>,
    existingSuppliers: List<SupplierAccess> = emptyList(),
    isOwner: Boolean,
    scanState: AiScanUiState,
    onStartScan: (imageUri: Uri?, typedText: String) -> Unit,
    onResetScan: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmAutoAdd: (
        truck: Truck,
        partyName: String,
        autoCreateParty: Boolean,
        routeLocation: String,
        ratePerTon: Double,
        expenses: List<ScannedExpenseDraft>,
        bhadaList: List<ScannedBhadaDraft>,
        paymentsList: List<ScannedPaymentDraft>,
        parchiPhotoBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current

    var selectedTruck by remember {
        mutableStateOf(trucks.firstOrNull { it.id == preselectedTruckId } ?: trucks.firstOrNull())
    }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var compressedBase64 by remember { mutableStateOf("") }
    var typedCodeText by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    var detectedPartyName by remember { mutableStateOf("") }
    var detectedRouteLocation by remember { mutableStateOf("") }
    var detectedRatePerTon by remember { mutableStateOf(0.0) }
    var autoCreateParty by remember { mutableStateOf(true) }

    val editableExpenses = remember { mutableStateListOf<ScannedExpenseDraft>() }
    val editableBhada = remember { mutableStateListOf<ScannedBhadaDraft>() }
    val editablePayments = remember { mutableStateListOf<ScannedPaymentDraft>() }

    // Populate editable review lists whenever AI scan succeeds
    LaunchedEffect(scanState) {
        if (scanState is AiScanUiState.Success) {
            val res = scanState.result
            editableExpenses.clear()
            editableExpenses.addAll(res.entries)
            editableBhada.clear()
            editableBhada.addAll(res.bhadaEntries)
            editablePayments.clear()
            editablePayments.addAll(res.paymentsReceived)

            detectedPartyName = res.detectedPartyName
            detectedRouteLocation = res.detectedRouteLocation
            detectedRatePerTon = res.detectedRatePerTon
            val alreadyExists = existingSuppliers.any {
                it.supplierName.trim().equals(res.detectedPartyName.trim(), ignoreCase = true)
            }
            autoCreateParty = isOwner && res.detectedPartyName.isNotBlank() && !alreadyExists

            val detected = res.detectedTruckNumber
            if (detected.isNotBlank()) {
                val matchedTruck = trucks.firstOrNull {
                    it.truckNumber.replace(" ", "").equals(detected.replace(" ", ""), ignoreCase = true)
                }
                if (matchedTruck != null) {
                    selectedTruck = matchedTruck
                }
            }
        }
    }

    val partyAlreadyExists = remember(detectedPartyName, existingSuppliers) {
        detectedPartyName.isNotBlank() && existingSuppliers.any {
            it.supplierName.trim().equals(detectedPartyName.trim(), ignoreCase = true)
        }
    }

    val photoPreview = remember(compressedBase64) {
        if (compressedBase64.isNotBlank()) ParchiPhotoHelper.decodeBase64ToImageBitmap(compressedBase64) else null
    }

    fun handlePickedUri(uri: Uri) {
        selectedImageUri = uri
        localError = null
        scope.launch {
            compressedBase64 = ParchiPhotoHelper.compressUriToBase64(context, uri).getOrDefault("")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedUri(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            handlePickedUri(uri)
        }
    }

    fun launchCameraNow() {
        val uri = createTempScanUri(context)
        if (uri == null) {
            localError = "Camera file create nahi ho payi."
            return
        }
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraNow()
        } else {
            localError = "Camera permission deny ho gayi — aap Gallery se purane hisab ki photo chun sakte hain."
        }
    }

    Dialog(
        onDismissRequest = {
            onResetScan()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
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
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFDE68A))
                            Column {
                                Text(
                                    text = "पुराना हिसाब — AI ऑटो रीडर",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "फोटो डालते ही ऑटो पार्टी Add + सारा हिसाब + कितना आया सब लिखेगा",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onResetScan()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("close_ai_scanner_dialog")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Truck selector
                    Text("गाड़ी चुनें (Truck) *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    if (trucks.isEmpty()) {
                        Text("पहले कम से कम 1 गाड़ी जोड़ें।", color = semantic.kharcha, style = MaterialTheme.typography.bodySmall)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            trucks.forEach { t ->
                                FilterChip(
                                    selected = selectedTruck?.id == t.id,
                                    onClick = { selectedTruck = t },
                                    label = { Text(t.truckNumber, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }

                    // Camera & Gallery Capture Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                localError = null
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    launchCameraNow()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4F46E5),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("कैमरा फोटो", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                localError = null
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("गैलरी पन्ना", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    // Selected Photo Thumbnail Preview
                    if (photoPreview != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = photoPreview,
                                contentDescription = "Scanned old hisab page preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0B1324))
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clickable {
                                        selectedImageUri = null
                                        compressedBase64 = ""
                                    }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove Photo",
                                    tint = Color.White,
                                    modifier = Modifier.padding(6.dp).size(16.dp)
                                )
                            }
                        }
                    }

                    // Optional quick text / code input
                    OutlinedTextField(
                        value = typedCodeText,
                        onValueChange = { typedCodeText = it },
                        label = { Text("या सीधे पुराना हिसाब / कोड लिखें (वैकल्पिक)") },
                        placeholder = { Text("जैसे: AR Tender 25 टन @ 350, जमा 5000, 1 2000rs") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_scan_code_text_input")
                    )

                    if (localError != null) {
                        Surface(
                            color = semantic.kharchaContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = localError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onKharchaContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Run AI Scan CTA
                    Button(
                        onClick = {
                            if (selectedImageUri == null && typedCodeText.isBlank()) {
                                localError = "पहले पुराने हिसाब के पन्ने की फोटो लें या नीचे टेक्स्ट लिखें।"
                            } else {
                                localError = null
                                onStartScan(selectedImageUri, typedCodeText)
                            }
                        },
                        enabled = scanState !is AiScanUiState.Scanning,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.heroStart,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("ai_scan_run_button")
                    ) {
                        if (scanState is AiScanUiState.Scanning) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("AI पूरा पुराना हिसाब पढ़ रहा है...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("AI से पूरा हिसाब पढ़ें", fontWeight = FontWeight.Bold)
                        }
                    }

                    // AI Result Section
                    when (scanState) {
                        is AiScanUiState.Error -> {
                            Surface(
                                color = semantic.kharchaContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, semantic.kharcha),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "AI स्कैन में समस्या आई",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onKharchaContainer
                                    )
                                    Text(
                                        text = scanState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.onKharchaContainer
                                    )
                                }
                            }
                        }

                        is AiScanUiState.Success -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val hasAny = editableBhada.isNotEmpty() || editablePayments.isNotEmpty() || editableExpenses.isNotEmpty()

                            if (!hasAny) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "इस फोटो में कोई ट्रिप, जमा रकम या खर्चा स्पष्ट नहीं मिला। कृपया साफ रोशनी में दोबारा फोटो लें।",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                if (scanState.result.summaryNote.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF4F46E5).copy(alpha = 0.10f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "AI सारांश: ${scanState.result.summaryNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                // 1. AUTO PARTY DETECTION & AUTO-ADD CARD
                                if (isOwner && (detectedPartyName.isNotBlank() || editableBhada.isNotEmpty() || editablePayments.isNotEmpty())) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semantic.profitContainer.copy(alpha = 0.42f),
                                        border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Filled.Storefront, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "ऑटो पार्टी पहचान (Auto Party)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantic.onProfitContainer
                                                )
                                            }
                                            OutlinedTextField(
                                                value = detectedPartyName,
                                                onValueChange = { detectedPartyName = it },
                                                label = { Text("पार्टी का नाम") },
                                                placeholder = { Text("जैसे: AR Tender / Balaji Crusher") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("ai_detected_party_input")
                                            )
                                            if (partyAlreadyExists) {
                                                Text(
                                                    text = "✓ यह पार्टी पहले से आपकी लिस्ट में मौजूद है — सारा हिसाब इसी पार्टी से जुड़ जाएगा।",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = semantic.profit
                                                )
                                            } else if (detectedPartyName.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "नई पार्टी ऑटो Add करें",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "पार्टी लिस्ट में अपने-आप जुड़ जाएगी",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Switch(
                                                        checked = autoCreateParty,
                                                        onCheckedChange = { autoCreateParty = it }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2. FOUR-METRIC OLD HISAB SUMMARY BOX (Includes कितना आया & बाकी)
                                val selBhadaTotal = editableBhada.filter { it.selected && it.amount > 0 }.sumOf { it.amount }
                                val selPaidTotal = editablePayments.filter { it.selected && it.amount > 0 }.sumOf { it.amount }
                                val selExpTotal = editableExpenses.filter { it.selected && it.amount > 0 }.sumOf { it.amount }
                                val remainingBalance = selBhadaTotal - selPaidTotal

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = semantic.heroStart,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "पन्ने का पूरा हिसाब सारांश",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SummaryMiniTile(
                                                title = "कुल भाड़ा / बिल",
                                                value = InrFormatter.format(selBhadaTotal),
                                                accent = Color(0xFF93C5FD),
                                                modifier = Modifier.weight(1f)
                                            )
                                            SummaryMiniTile(
                                                title = "कितना आया (जमा)",
                                                value = InrFormatter.format(selPaidTotal),
                                                accent = Color(0xFF6EE7B7),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SummaryMiniTile(
                                                title = "कुल खर्चा",
                                                value = InrFormatter.format(selExpTotal),
                                                accent = Color(0xFFFCA5A5),
                                                modifier = Modifier.weight(1f)
                                            )
                                            SummaryMiniTile(
                                                title = if (remainingBalance >= 0) "बाकी लेना है" else "एडवांस जमा",
                                                value = InrFormatter.format(remainingBalance),
                                                accent = Color(0xFFFDE68A),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                // 3. TRIPS / BHADA LIST
                                if (editableBhada.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = semantic.fastag, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "ट्रिप / भाड़ा / माल (${editableBhada.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.fastag
                                        )
                                    }
                                    editableBhada.forEachIndexed { idx, b ->
                                        ScannedBhadaReviewCard(
                                            draft = b,
                                            onToggle = { checked -> editableBhada[idx] = b.copy(selected = checked) },
                                            onChangeAmount = { newAmt -> editableBhada[idx] = b.copy(amount = newAmt) }
                                        )
                                    }
                                }

                                // 4. PAYMENTS RECEIVED ("कितना आया / जमा") LIST
                                if (editablePayments.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.profit, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "कितना आया / जमा (${editablePayments.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.profit
                                        )
                                    }
                                    editablePayments.forEachIndexed { idx, p ->
                                        ScannedPaymentReviewCard(
                                            draft = p,
                                            onToggle = { checked -> editablePayments[idx] = p.copy(selected = checked) },
                                            onChangeAmount = { newAmt -> editablePayments[idx] = p.copy(amount = newAmt) }
                                        )
                                    }
                                }

                                // 5. EXPENSES LIST
                                if (editableExpenses.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = semantic.kharcha, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "खर्चा एंट्री (${editableExpenses.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.kharcha
                                        )
                                    }
                                    editableExpenses.forEachIndexed { idx, draft ->
                                        ScannedEntryReviewCard(
                                            draft = draft,
                                            expenseItems = expenseItems,
                                            language = language,
                                            onToggle = { checked ->
                                                editableExpenses[idx] = draft.copy(selected = checked)
                                            },
                                            onChangeCode = { newCode ->
                                                if (newCode in 1..expenseItems.size) {
                                                    editableExpenses[idx] = draft.copy(
                                                        codeNumber = newCode,
                                                        canonicalExpenseName = expenseItems[newCode - 1]
                                                    )
                                                }
                                            },
                                            onChangeAmount = { newAmt ->
                                                editableExpenses[idx] = draft.copy(amount = newAmt)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }

                // Footer Action Bar when any items extracted
                val readyExpenses = editableExpenses.filter { it.selected && it.amount > 0 }
                val readyBhada = editableBhada.filter { it.selected && it.amount > 0 }
                val readyPayments = editablePayments.filter { it.selected && it.amount > 0 }
                val totalSelectedCount = readyExpenses.size + readyBhada.size + readyPayments.size

                if (scanState is AiScanUiState.Success && totalSelectedCount > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(
                        color = semantic.amberContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_scan_accuracy_notice")
                    ) {
                        Text(
                            text = "AI सूचना: सेव करने से पहले पार्टी का नाम, ट्रिप, जमा और खर्चा रकम एक बार जरूर मिला लें।",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onAmberContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onResetScan()
                                onDismiss()
                            }
                        ) {
                            Text("रद्द करें")
                        }
                        Button(
                            onClick = {
                                val truck = selectedTruck
                                if (truck == null) {
                                    localError = "कृपया पहले गाड़ी चुनें।"
                                } else {
                                    onConfirmAutoAdd(
                                        truck,
                                        detectedPartyName.trim(),
                                        isOwner && autoCreateParty && !partyAlreadyExists && detectedPartyName.isNotBlank(),
                                        detectedRouteLocation.trim(),
                                        detectedRatePerTon,
                                        readyExpenses,
                                        readyBhada,
                                        readyPayments,
                                        compressedBase64
                                    )
                                    onResetScan()
                                    onDismiss()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.profit,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("ai_scan_confirm_auto_add_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isOwner) {
                                    "सब ऑटो सेव करें ($totalSelectedCount)"
                                } else {
                                    "मंजूरी के लिए भेजें ($totalSelectedCount)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun ScannedBhadaReviewCard(
    draft: ScannedBhadaDraft,
    onToggle: (Boolean) -> Unit,
    onChangeAmount: (Double) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var amtText by remember(draft.id) {
        mutableStateOf(
            if (draft.amount % 1.0 == 0.0) draft.amount.toLong().toString() else draft.amount.toString()
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (draft.selected) semantic.fastagContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (draft.selected) semantic.fastag else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(checked = draft.selected, onCheckedChange = onToggle)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${draft.partyName} • ${DateUtils.formatDisplayDate(draft.dateIso)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (draft.weightTons > 0.0 && draft.ratePerTon > 0.0) {
                        val tStr = if (draft.weightTons % 1.0 == 0.0) draft.weightTons.toLong().toString() else draft.weightTons.toString()
                        Text(
                            text = "$tStr टन × ${InrFormatter.format(draft.ratePerTon)}/टन",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.fastag
                        )
                    }
                    val sub = draft.routeNote.ifBlank { draft.rawLine }
                    if (sub.isNotBlank()) {
                        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            OutlinedTextField(
                value = amtText,
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() || it == '.' }
                    amtText = clean
                    clean.toDoubleOrNull()?.let { if (it > 0) onChangeAmount(it) }
                },
                label = { Text("ट्रिप भाड़ा रकम (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScannedPaymentReviewCard(
    draft: ScannedPaymentDraft,
    onToggle: (Boolean) -> Unit,
    onChangeAmount: (Double) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var amtText by remember(draft.id) {
        mutableStateOf(
            if (draft.amount % 1.0 == 0.0) draft.amount.toLong().toString() else draft.amount.toString()
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (draft.selected) semantic.profitContainer.copy(alpha = 0.40f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (draft.selected) semantic.profit else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(checked = draft.selected, onCheckedChange = onToggle)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "पैसा आया (${draft.mode}) • ${DateUtils.formatDisplayDate(draft.dateIso)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.profit
                    )
                    if (draft.note.isNotBlank()) {
                        Text(draft.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            OutlinedTextField(
                value = amtText,
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() || it == '.' }
                    amtText = clean
                    clean.toDoubleOrNull()?.let { if (it > 0) onChangeAmount(it) }
                },
                label = { Text("कितना आया / जमा (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScannedEntryReviewCard(
    draft: ScannedExpenseDraft,
    expenseItems: List<String>,
    language: AppLanguage,
    onToggle: (Boolean) -> Unit,
    onChangeCode: (Int) -> Unit,
    onChangeAmount: (Double) -> Unit
) {
    val semantic = LocalTruckSemanticColors.current
    var codeText by remember(draft.id, draft.codeNumber) { mutableStateOf(draft.codeNumber.toString()) }
    var amtText by remember(draft.id) {
        mutableStateOf(
            if (draft.amount % 1.0 == 0.0) draft.amount.toLong().toString() else draft.amount.toString()
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (draft.selected) semantic.kharchaContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (draft.selected) semantic.kharcha else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(checked = draft.selected, onCheckedChange = onToggle)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ExpenseCodeHelper.formatCodedLabel(draft.codeNumber, draft.canonicalExpenseName, language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (draft.rawLine.isNotBlank()) {
                        Text(
                            text = "पन्ने पर: ${draft.rawLine}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { raw ->
                        val clean = ExpenseCodeHelper.normalizeDigits(raw).take(2)
                        codeText = clean
                        clean.toIntOrNull()?.let { c ->
                            if (c in 1..expenseItems.size) onChangeCode(c)
                        }
                    },
                    label = { Text("कोड (1-${expenseItems.size})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.42f)
                )
                OutlinedTextField(
                    value = amtText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        amtText = clean
                        clean.toDoubleOrNull()?.let { if (it > 0) onChangeAmount(it) }
                    },
                    label = { Text("खर्चा रकम (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.58f)
                )
            }
        }
    }
}

private fun createTempScanUri(context: Context): Uri? {
    return try {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(dir, "parchi_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
}

private fun aiBannerTitle(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "पुराना हिसाब — AI फोटो ऑटो रीड"
    AppLanguage.EN -> "Old Hisab — AI Auto Reader"
    AppLanguage.PA -> "ਪੁਰਾਣਾ ਹਿਸਾਬ — AI ਫੋਟੋ ਆਟੋ ਰੀਡ"
    AppLanguage.GU -> "જૂનો હિસાબ — AI ફોટો ઓટો રીડ"
    AppLanguage.MR -> "जुना हिशोब — AI फोटो ऑटो रीड"
    AppLanguage.BN -> "পুরানো হিসাব — AI ফটো অটো রিড"
    AppLanguage.TA -> "பழைய கணக்கு — AI ஆட்டோ ஸ்கேன்"
    AppLanguage.TE -> "పాత లెక్క — AI ఆటో స్కానర్"
    AppLanguage.KN -> "ಹಳೆಯ ಲೆಕ್ಕ — AI ಆಟೋ ಸ್ಕ್ಯಾನರ್"
    AppLanguage.ML -> "പഴയ കണക്ക് — AI ഓട്ടോ സ്കാനർ"
    AppLanguage.OR -> "ପୁରୁଣା ହିସାବ — AI ଅଟୋ ସ୍କାନର୍"
}

private fun aiBannerSubtitle(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "फोटो डालते ही ऑटो पार्टी Add, सारा हिसाब और कितना आया खुद लिखेगा"
    AppLanguage.EN -> "Upload old ledger photo to auto-add party, all trips, payments received & expenses"
    else -> "फोटो डालते ही ऑटो पार्टी Add, सारा हिसाब और कितना आया खुद लिखेगा"
}
