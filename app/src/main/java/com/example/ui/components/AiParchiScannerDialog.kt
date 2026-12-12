package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import com.example.ai.AiPageScanResult
import com.example.ai.ScannedBhadaDraft
import com.example.ai.ScannedExpenseDraft
import com.example.ai.ScannedPaymentDraft
import com.example.model.BhadaEntry
import com.example.model.CollectionTypes
import com.example.model.MaterialTypes
import com.example.model.SupplierAccess
import com.example.model.SupplierEntry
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
    allBhadaEntries: List<BhadaEntry> = emptyList(),
    allSupplierEntries: List<SupplierEntry> = emptyList(),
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
    ) -> Unit,
    onSharePartyLedgerPdf: ((partyName: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalTruckSemanticColors.current
    val language = LocalAppLanguage.current

    var isDirectEntryMode by remember { mutableStateOf(false) }

    var selectedTruck by remember {
        mutableStateOf(trucks.firstOrNull { it.id == preselectedTruckId } ?: trucks.firstOrNull())
    }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPdfFileName by remember { mutableStateOf<String?>(null) }
    var compressedBase64 by remember { mutableStateOf("") }
    var typedCodeText by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showZoomPhoto by remember { mutableStateOf(false) }

    var detectedPartyName by remember { mutableStateOf("") }
    var detectedRouteLocation by remember { mutableStateOf("") }
    var detectedRatePerTon by remember { mutableStateOf(0.0) }
    var autoCreateParty by remember { mutableStateOf(true) }

    val editableExpenses = remember { mutableStateListOf<ScannedExpenseDraft>() }
    val editableBhada = remember { mutableStateListOf<ScannedBhadaDraft>() }
    val editablePayments = remember { mutableStateListOf<ScannedPaymentDraft>() }
    var activeEditBhadaId by remember { mutableStateOf<String?>(null) }
    var activeEditPaymentId by remember { mutableStateOf<String?>(null) }

    // Direct Old Bill Entry state (manual entry with photo, material, tons/rate, received amount)
    var directMaterial by remember { mutableStateOf("") }
    var directLoadingLocation by remember { mutableStateOf("") }
    var directUnloadingLocation by remember { mutableStateOf("") }
    var directTonsText by remember { mutableStateOf("") }
    var directRateText by remember { mutableStateOf("") }
    var directAmountText by remember { mutableStateOf("") }
    var directDateIso by remember { mutableStateOf(DateUtils.todayIso()) }
    var directNote by remember { mutableStateOf("") }
    var directCollectionType by remember { mutableStateOf(CollectionTypes.BANK_CREDIT) }
    var directReceivedText by remember { mutableStateOf("") }
    var directReceivedMode by remember { mutableStateOf("Cash") }
    val directAddedBills = remember { mutableStateListOf<ScannedBhadaDraft>() }

    // Populate editable review lists chronologically whenever AI scan succeeds
    LaunchedEffect(scanState) {
        if (scanState is AiScanUiState.Success) {
            val res = scanState.result
            editableExpenses.clear()
            editableExpenses.addAll(res.entries)
            editableBhada.clear()
            editablePayments.clear()

            val detectedDistinctParties = (res.bhadaEntries.map { it.partyName.trim() } +
                res.paymentsReceived.map { it.partyName.trim() })
                .filter { it.isNotBlank() && !it.equals("Old Hisab Party", ignoreCase = true) }
                .distinctBy { it.lowercase() }
            val multiPartyDetected = detectedDistinctParties.size > 1

            if (multiPartyDetected) {
                editableBhada.addAll(res.bhadaEntries)
                editablePayments.addAll(res.paymentsReceived)
                detectedPartyName = ""
                autoCreateParty = isOwner
            } else {
                editableBhada.addAll(res.bhadaEntries.sortedBy { it.dateIso })
                editablePayments.addAll(res.paymentsReceived.sortedBy { it.dateIso })
                val fallbackFromPdf = extractPartyNameFromPdfFileName(selectedPdfFileName)
                val resolvedParty = res.detectedPartyName.trim().ifBlank {
                    detectedDistinctParties.firstOrNull().orEmpty()
                }.ifBlank { fallbackFromPdf }
                detectedPartyName = resolvedParty
                val alreadyExists = existingSuppliers.any {
                    it.supplierName.trim().equals(resolvedParty.trim(), ignoreCase = true)
                }
                autoCreateParty = isOwner && resolvedParty.isNotBlank() && !alreadyExists
            }
            activeEditBhadaId = null
            activeEditPaymentId = null
            detectedRouteLocation = res.detectedRouteLocation
            detectedRatePerTon = res.detectedRatePerTon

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

    val distinctScannedParties = remember(editableBhada.toList(), editablePayments.toList()) {
        (editableBhada.filter { it.selected }.map { it.partyName.trim() } +
            editablePayments.filter { it.selected }.map { it.partyName.trim() })
            .filter { it.isNotBlank() && !it.equals("Old Hisab Party", ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }
    val isMultiPartyScan = distinctScannedParties.size > 1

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
        selectedPdfFileName = null
        localError = null
        scope.launch {
            compressedBase64 = ParchiPhotoHelper.compressUriToBase64(context, uri).getOrDefault("")
        }
    }

    fun handlePickedPdfUri(uri: Uri) {
        selectedImageUri = uri
        compressedBase64 = ""
        localError = null
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "खाता_विवरण.pdf"
        selectedPdfFileName = displayName
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handlePickedPdfUri(uri)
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
                                    text = "फोटो या PDF डालते ही ऑटो पार्टी Add + सारा हिसाब + कितना आया सब लिखेगा",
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

                // Mode Switcher Bar: AI Auto Reader vs Direct Old Bill Entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isDirectEntryMode,
                        onClick = {
                            isDirectEntryMode = false
                            localError = null
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text("AI ऑटो रीडर", fontWeight = FontWeight.Bold, maxLines = 1)
                        },
                        modifier = Modifier.weight(1f).testTag("old_hisab_tab_ai")
                    )
                    FilterChip(
                        selected = isDirectEntryMode,
                        onClick = {
                            isDirectEntryMode = true
                            localError = null
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text("सीधे बिल लिखें", fontWeight = FontWeight.Bold, maxLines = 1)
                        },
                        modifier = Modifier.weight(1f).testTag("old_hisab_tab_direct")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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

                    // Camera, Gallery & PDF Statement Picker Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4F46E5),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("कैमरा", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                localError = null
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("गैलरी", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                localError = null
                                pdfLauncher.launch(arrayOf("application/pdf"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.2.dp, semantic.profit),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.profit),
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF खाता", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    // Selected PDF File Preview Pill
                    if (selectedPdfFileName != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.profitContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, semantic.profit),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_selected_pdf_preview")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    tint = semantic.profit,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedPdfFileName.orEmpty(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onProfitContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "PDF चुनी गई — नीचे 'AI से पूरा हिसाब पढ़ें' दबाएं",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onProfitContainer.copy(alpha = 0.85f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        selectedImageUri = null
                                        selectedPdfFileName = null
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove PDF",
                                        tint = semantic.onProfitContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Selected Photo Thumbnail Preview (KB size + Tap to Zoom Full-Screen)
                    if (photoPreview != null) {
                        val photoSizeKb = remember(compressedBase64) { ParchiPhotoHelper.formatSizeKb(compressedBase64) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0B1324))
                                .clickable { showZoomPhoto = true }
                        ) {
                            Image(
                                bitmap = photoPreview,
                                contentDescription = "Scanned old hisab page preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                            )
                            if (photoSizeKb.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = semantic.profit,
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                ) {
                                    Text(
                                        text = "✓ $photoSizeKb",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.68f),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                            ) {
                                Text(
                                    text = "टैप कर बड़ा देखें",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clickable {
                                        selectedImageUri = null
                                        selectedPdfFileName = null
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

                    if (isDirectEntryMode) {
                        // --- DIRECT OLD BILL ENTRY MODE (Works 100% offline/sideloaded with Photo + Material + Auto Old Bills) ---
                        if (existingSuppliers.isNotEmpty()) {
                            Text(
                                text = "पार्टी चुनें (या नया नाम लिखें)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                existingSuppliers.take(10).forEach { sup ->
                                    FilterChip(
                                        selected = detectedPartyName.trim().equals(sup.supplierName.trim(), ignoreCase = true),
                                        onClick = {
                                            detectedPartyName = sup.supplierName
                                            if (sup.routeLocation.isNotBlank()) detectedRouteLocation = sup.routeLocation
                                            if (sup.ratePerTon > 0.0 && directRateText.isBlank()) {
                                                directRateText = if (sup.ratePerTon % 1.0 == 0.0) {
                                                    sup.ratePerTon.toLong().toString()
                                                } else sup.ratePerTon.toString()
                                            }
                                        },
                                        label = { Text(sup.supplierName, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = detectedPartyName,
                            onValueChange = { detectedPartyName = it },
                            label = { Text("पार्टी का नाम (Party Name) *") },
                            placeholder = { Text("जैसे: AR Tender / Balaji Crusher") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("direct_old_bill_party_input")
                        )

                        if (isOwner && detectedPartyName.isNotBlank() && !partyAlreadyExists) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "नई पार्टी ऑटो Add करें",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Switch(
                                    checked = autoCreateParty,
                                    onCheckedChange = { autoCreateParty = it }
                                )
                            }
                        }

                        // Auto-show existing Purane Bills of this Party!
                        PartyOldBillsAutoCard(
                            partyName = detectedPartyName,
                            allBhadaEntries = allBhadaEntries,
                            allSupplierEntries = allSupplierEntries,
                            onApplyPreviousBill = { prevMat, prevRate, prevTons ->
                                if (prevMat.isNotBlank()) directMaterial = prevMat
                                if (prevRate > 0.0) {
                                    directRateText = if (prevRate % 1.0 == 0.0) prevRate.toLong().toString() else prevRate.toString()
                                    val t = directTonsText.toDoubleOrNull() ?: prevTons
                                    if (t > 0.0) {
                                        if (directTonsText.isBlank()) {
                                            directTonsText = if (t % 1.0 == 0.0) t.toLong().toString() else t.toString()
                                        }
                                        val total = t * prevRate
                                        directAmountText = if (total % 1.0 == 0.0) total.toLong().toString() else String.format("%.2f", total)
                                    }
                                }
                            },
                            onSharePartyLedgerPdf = onSharePartyLedgerPdf?.let { share ->
                                { share(detectedPartyName.trim()) }
                            }
                        )

                        // Material / Saman Quick Selector
                        MaterialSelectorSection(
                            selectedMaterial = directMaterial,
                            onMaterialSelected = { directMaterial = it },
                            title = "पार्टी के पास क्या सामान गया? (Dust / Nili Dust / Safed Dust / 20mm / Any)"
                        )

                        // Tons x Rate/Ton or Direct Amount
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = directTonsText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { it.isDigit() || it == '.' }
                                    directTonsText = clean
                                    val w = clean.toDoubleOrNull() ?: 0.0
                                    val r = directRateText.toDoubleOrNull() ?: 0.0
                                    if (w > 0.0 && r > 0.0) {
                                        val tot = w * r
                                        directAmountText = if (tot % 1.0 == 0.0) tot.toLong().toString() else String.format("%.2f", tot)
                                    }
                                },
                                label = { Text("वज़न (टन)") },
                                placeholder = { Text("e.g. 25") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = directRateText,
                                onValueChange = { raw ->
                                    val clean = raw.filter { it.isDigit() || it == '.' }
                                    directRateText = clean
                                    val w = directTonsText.toDoubleOrNull() ?: 0.0
                                    val r = clean.toDoubleOrNull() ?: 0.0
                                    if (w > 0.0 && r > 0.0) {
                                        val tot = w * r
                                        directAmountText = if (tot % 1.0 == 0.0) tot.toLong().toString() else String.format("%.2f", tot)
                                    }
                                },
                                label = { Text("रेट / टन (₹)") },
                                placeholder = { Text("e.g. 350") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = directAmountText,
                                onValueChange = { directAmountText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("बिल रकम (₹) *") },
                                placeholder = { Text("e.g. 8750") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("direct_old_bill_amount_input")
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                DatePickerField(
                                    label = "बिल तारीख",
                                    dateIso = directDateIso,
                                    onDateSelected = { directDateIso = it }
                                )
                            }
                        }

                        if (isOwner) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = directCollectionType == CollectionTypes.BANK_CREDIT,
                                    onClick = { directCollectionType = CollectionTypes.BANK_CREDIT },
                                    label = { Text("पार्टी खाता / उधार") }
                                )
                                FilterChip(
                                    selected = directCollectionType == CollectionTypes.NAGAD_CASH,
                                    onClick = { directCollectionType = CollectionTypes.NAGAD_CASH },
                                    label = { Text("नकद (Nagad)") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = directLoadingLocation,
                                onValueChange = { directLoadingLocation = it },
                                label = { Text("लोडिंग स्थान") },
                                placeholder = { Text("क्रेशर / खदान") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = directUnloadingLocation,
                                onValueChange = { directUnloadingLocation = it },
                                label = { Text("अनलोडिंग स्थान") },
                                placeholder = { Text("साइट / शहर") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = directNote,
                            onValueChange = { directNote = it },
                            label = { Text("चालान नं / नोट (Optional)") },
                            placeholder = { Text("जैसे: चालान 42") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = {
                                val w = directTonsText.toDoubleOrNull() ?: 0.0
                                val r = directRateText.toDoubleOrNull() ?: 0.0
                                val amt = (directAmountText.toDoubleOrNull() ?: 0.0).takeIf { it > 0.0 }
                                    ?: (if (w > 0.0 && r > 0.0) w * r else 0.0)
                                if (detectedPartyName.trim().isBlank()) {
                                    localError = "पहले पार्टी का नाम लिखें।"
                                } else if (amt <= 0.0) {
                                    localError = "सही बिल रकम (₹) या वज़न × रेट लिखें।"
                                } else {
                                    localError = null
                                    directAddedBills += ScannedBhadaDraft(
                                        id = "direct_${System.currentTimeMillis()}_${directAddedBills.size}",
                                        partyName = detectedPartyName.trim(),
                                        materialType = directMaterial.trim(),
                                        loadingLocation = directLoadingLocation.trim(),
                                        unloadingLocation = directUnloadingLocation.trim(),
                                        routeNote = directNote.trim(),
                                        weightTons = w,
                                        ratePerTon = r,
                                        amount = amt,
                                        collectionType = directCollectionType,
                                        dateIso = directDateIso,
                                        rawLine = "",
                                        selected = true
                                    )
                                    directTonsText = ""
                                    directAmountText = ""
                                    directNote = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("direct_add_another_bill_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("लिस्ट में जोड़ें (+ एक और पुराना बिल लिखें)", fontWeight = FontWeight.Bold)
                        }

                        if (directAddedBills.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.profitContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "जुड़े हुए पुराने बिल (${directAddedBills.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onProfitContainer
                                    )
                                    directAddedBills.forEachIndexed { idx, item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${DateUtils.formatDisplayDate(item.dateIso)}${if (item.materialType.isNotBlank()) " • ${MaterialTypes.displayLabel(item.materialType)}" else ""}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (item.weightTons > 0.0 && item.ratePerTon > 0.0) {
                                                    Text(
                                                        text = "${item.weightTons} टन × ${InrFormatter.format(item.ratePerTon)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Text(
                                                text = InrFormatter.format(item.amount),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.profit
                                            )
                                            IconButton(onClick = { directAddedBills.removeAt(idx) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Remove Bill", tint = semantic.kharcha, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Optional Received Money ("कितना आया / जमा")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "पार्टी से कितना आया / जमा (वैकल्पिक)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = directReceivedText,
                            onValueChange = { directReceivedText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("कितना आया / जमा (₹)") },
                            placeholder = { Text("जैसे: 20000 (खाली छोड़ें अगर अभी नहीं आया)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("direct_old_bill_received_input")
                        )
                        if ((directReceivedText.toDoubleOrNull() ?: 0.0) > 0.0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Cash", "Bank", "UPI").forEach { m ->
                                    FilterChip(
                                        selected = directReceivedMode == m,
                                        onClick = { directReceivedMode = m },
                                        label = { Text(m) }
                                    )
                                }
                            }
                        }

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
                    } else {
                        // --- AI AUTO READER MODE (Genuine Firebase AI Logic) ---
                        // Optional quick text / code input
                        OutlinedTextField(
                            value = typedCodeText,
                            onValueChange = { typedCodeText = it },
                            label = { Text("या सीधे पुराना हिसाब / कोड लिखें (वैकल्पिक)") },
                            placeholder = { Text("जैसे: AR Tender 25 टन नीली डस्ट @ 350, जमा 5000") },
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
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Button(
                                            onClick = {
                                                localError = null
                                                isDirectEntryMode = true
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = semantic.profit,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .testTag("switch_to_direct_bill_button")
                                        ) {
                                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("सीधे पुराना बिल लिखें (फोटो व सामान के साथ)", fontWeight = FontWeight.Bold)
                                        }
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
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = scanState.result.summaryNote.ifBlank {
                                                "इस फोटो में कोई ट्रिप, जमा रकम या खर्चा स्पष्ट नहीं मिला। कृपया साफ रोशनी में दोबारा फोटो लें या नीचे सीधे बिल लिखें।"
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Button(
                                            onClick = {
                                                localError = null
                                                isDirectEntryMode = true
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = semantic.profit,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                        ) {
                                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("सीधे पुराना बिल लिखें (फोटो व सामान के साथ)", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                if (scanState.result.summaryNote.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF4F46E5).copy(alpha = 0.10f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = scanState.result.summaryNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                // 1. AUTO PARTY DETECTION & AUTO-ADD CARD (Single-Party OR Multi-Party!)
                                if (isOwner && isMultiPartyScan) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semantic.profitContainer.copy(alpha = 0.42f),
                                        border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth().testTag("ai_multi_party_summary_card")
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
                                                    text = "मल्टी-पार्टी PDF — ${distinctScannedParties.size} अलग पार्टियाँ मिलीं",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = semantic.onProfitContainer
                                                )
                                            }
                                            Text(
                                                text = "हर पार्टी का हिसाब उसके अपने नाम के अलग खाते में ऑटो सेव होगा:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onProfitContainer.copy(alpha = 0.85f)
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                distinctScannedParties.forEachIndexed { pIdx, pName ->
                                                    val pCount = editableBhada.count { it.selected && it.partyName.trim().equals(pName, ignoreCase = true) }
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.White,
                                                        border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.45f))
                                                    ) {
                                                        Text(
                                                            text = "${pIdx + 1}. $pName ($pCount)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF0F172A),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "नई पार्टियाँ ऑटो Add करें",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "जो पार्टी लिस्ट में नहीं है, बिना Gmail के ऑटो जुड़ जाएगी",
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
                                } else if (isOwner && (detectedPartyName.isNotBlank() || editableBhada.isNotEmpty() || editablePayments.isNotEmpty())) {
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
                                            if (existingSuppliers.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    existingSuppliers.take(8).forEach { sup ->
                                                        FilterChip(
                                                            selected = detectedPartyName.trim().equals(sup.supplierName.trim(), ignoreCase = true),
                                                            onClick = {
                                                                detectedPartyName = sup.supplierName
                                                                localError = null
                                                            },
                                                            label = { Text(sup.supplierName, style = MaterialTheme.typography.labelSmall) }
                                                        )
                                                    }
                                                }
                                            }
                                            OutlinedTextField(
                                                value = detectedPartyName,
                                                onValueChange = {
                                                    detectedPartyName = it
                                                    if (it.isNotBlank()) localError = null
                                                },
                                                label = { Text("पार्टी का नाम *") },
                                                placeholder = { Text("जैसे: राकेश / मुकेश / Balaji Crusher") },
                                                isError = detectedPartyName.isBlank(),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("ai_detected_party_input")
                                            )
                                            if (detectedPartyName.isBlank()) {
                                                Text(
                                                    text = "कृपया पार्टी का सही नाम लिखें (ताकि खाता सही पार्टी के नाम से दिखे)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = semantic.kharcha
                                                )
                                            }
                                            if (partyAlreadyExists) {
                                                Text(
                                                    text = "✓ यह पार्टी पहले से आपकी लिस्ट में मौजूद है — सारा हिसाब इसी पार्टी से जुड़ जाएगा।",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = semantic.profit
                                                )
                                                if (onSharePartyLedgerPdf != null && detectedPartyName.isNotBlank()) {
                                                    OutlinedButton(
                                                        onClick = { onSharePartyLedgerPdf(detectedPartyName.trim()) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        modifier = Modifier.fillMaxWidth().height(38.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = "${detectedPartyName.trim()} को खाता PDF शेयर करें",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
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

                                // 2.5 CHRONOLOGICAL 7-COLUMN STATEMENT TABLE PREVIEW (Matches PDF Layout)
                                if (editableBhada.isNotEmpty() || editablePayments.isNotEmpty()) {
                                    ScannedLedgerStatementTable(
                                        bhadaList = editableBhada,
                                        paymentsList = editablePayments,
                                        activeEditBhadaId = activeEditBhadaId,
                                        activeEditPaymentId = activeEditPaymentId,
                                        onSelectTripToEdit = { tripId ->
                                            activeEditPaymentId = null
                                            activeEditBhadaId = if (activeEditBhadaId == tripId) null else tripId
                                        },
                                        onSelectPaymentToEdit = { payId ->
                                            activeEditBhadaId = null
                                            activeEditPaymentId = if (activeEditPaymentId == payId) null else payId
                                        }
                                    )
                                }

                                // 3. TRIPS / BHADA LIST (Chronological + Full Inline Edit + Add Trip)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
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
                                    TextButton(
                                        onClick = {
                                            val newId = "manual_trip_${System.currentTimeMillis()}"
                                            val lastDate = editableBhada.lastOrNull()?.dateIso ?: DateUtils.todayIso()
                                            editableBhada.add(
                                                ScannedBhadaDraft(
                                                    id = newId,
                                                    partyName = detectedPartyName.trim().ifBlank { "पार्टी" },
                                                    materialType = MaterialTypes.SAFED_DUST,
                                                    loadingLocation = "",
                                                    unloadingLocation = "",
                                                    routeNote = "",
                                                    weightTons = 0.0,
                                                    ratePerTon = 0.0,
                                                    amount = 0.0,
                                                    collectionType = CollectionTypes.BANK_CREDIT,
                                                    dateIso = lastDate,
                                                    rawLine = "",
                                                    selected = true
                                                )
                                            )
                                            activeEditPaymentId = null
                                            activeEditBhadaId = newId
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("add_scanned_trip_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("नई ट्रिप", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                editableBhada.forEachIndexed { idx, b ->
                                    EditableScannedTripCard(
                                        index = idx,
                                        draft = b,
                                        isExpanded = activeEditBhadaId == b.id,
                                        onToggleExpand = {
                                            activeEditPaymentId = null
                                            activeEditBhadaId = if (activeEditBhadaId == b.id) null else b.id
                                        },
                                        onUpdate = { updated ->
                                            val dateChanged = updated.dateIso != b.dateIso
                                            editableBhada[idx] = updated
                                            if (dateChanged) {
                                                val sorted = editableBhada.sortedBy { it.dateIso }
                                                editableBhada.clear()
                                                editableBhada.addAll(sorted)
                                            }
                                        },
                                        onDelete = {
                                            if (activeEditBhadaId == b.id) activeEditBhadaId = null
                                            editableBhada.removeAt(idx)
                                        }
                                    )
                                }

                                // 4. PAYMENTS RECEIVED ("कितना आया / जमा") LIST (Chronological + Full Inline Edit + Add Payment)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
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
                                    TextButton(
                                        onClick = {
                                            val newId = "manual_pay_${System.currentTimeMillis()}"
                                            val lastDate = editablePayments.lastOrNull()?.dateIso
                                                ?: editableBhada.lastOrNull()?.dateIso
                                                ?: DateUtils.todayIso()
                                            editablePayments.add(
                                                ScannedPaymentDraft(
                                                    id = newId,
                                                    partyName = detectedPartyName.trim().ifBlank { "पार्टी" },
                                                    amount = 0.0,
                                                    mode = "Cash",
                                                    dateIso = lastDate,
                                                    note = "",
                                                    rawLine = "",
                                                    selected = true
                                                )
                                            )
                                            activeEditBhadaId = null
                                            activeEditPaymentId = newId
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("add_scanned_payment_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("नया जमा", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                editablePayments.forEachIndexed { idx, p ->
                                    EditableScannedPaymentCard(
                                        index = idx,
                                        draft = p,
                                        isExpanded = activeEditPaymentId == p.id,
                                        onToggleExpand = {
                                            activeEditBhadaId = null
                                            activeEditPaymentId = if (activeEditPaymentId == p.id) null else p.id
                                        },
                                        onUpdate = { updated ->
                                            val dateChanged = updated.dateIso != p.dateIso
                                            editablePayments[idx] = updated
                                            if (dateChanged) {
                                                val sorted = editablePayments.sortedBy { it.dateIso }
                                                editablePayments.clear()
                                                editablePayments.addAll(sorted)
                                            }
                                        },
                                        onDelete = {
                                            if (activeEditPaymentId == p.id) activeEditPaymentId = null
                                            editablePayments.removeAt(idx)
                                        }
                                    )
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
                }

                // Footer Action Bar (Direct Entry Save OR AI Scan Confirm)
                val readyExpenses = editableExpenses.filter { it.selected && it.amount > 0 }
                val readyBhada = editableBhada.filter { it.selected && it.amount > 0 }
                val readyPayments = editablePayments.filter { it.selected && it.amount > 0 }
                val totalSelectedCount = readyExpenses.size + readyBhada.size + readyPayments.size

                if (isDirectEntryMode) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                                val cleanParty = detectedPartyName.trim()
                                val finalBills = directAddedBills.toMutableList()

                                val w = directTonsText.toDoubleOrNull() ?: 0.0
                                val r = directRateText.toDoubleOrNull() ?: 0.0
                                val currentAmt = (directAmountText.toDoubleOrNull() ?: 0.0).takeIf { it > 0.0 }
                                    ?: (if (w > 0.0 && r > 0.0) w * r else 0.0)
                                if (currentAmt > 0.0 && cleanParty.isNotBlank()) {
                                    finalBills += ScannedBhadaDraft(
                                        id = "direct_cur_${System.currentTimeMillis()}",
                                        partyName = cleanParty,
                                        materialType = directMaterial.trim(),
                                        loadingLocation = directLoadingLocation.trim(),
                                        unloadingLocation = directUnloadingLocation.trim(),
                                        routeNote = directNote.trim(),
                                        weightTons = w,
                                        ratePerTon = r,
                                        amount = currentAmt,
                                        collectionType = directCollectionType,
                                        dateIso = directDateIso,
                                        rawLine = "",
                                        selected = true
                                    )
                                }

                                val recAmt = directReceivedText.toDoubleOrNull() ?: 0.0
                                val finalPayments = if (recAmt > 0.0) {
                                    listOf(
                                        ScannedPaymentDraft(
                                            id = "direct_pay_${System.currentTimeMillis()}",
                                            partyName = cleanParty.ifBlank { "Old Hisab Party" },
                                            amount = recAmt,
                                            mode = directReceivedMode,
                                            dateIso = directDateIso,
                                            note = "पुराना हिसाब जमा ($directReceivedMode)",
                                            rawLine = "",
                                            selected = true
                                        )
                                    )
                                } else emptyList()

                                when {
                                    truck == null -> localError = "कृपया पहले गाड़ी चुनें।"
                                    cleanParty.isBlank() -> localError = "कृपया पार्टी का नाम लिखें।"
                                    finalBills.isEmpty() && finalPayments.isEmpty() ->
                                        localError = "कम से कम 1 बिल रकम या जमा रकम लिखें।"
                                    else -> {
                                        val effectiveRate = finalBills.firstOrNull { it.ratePerTon > 0.0 }?.ratePerTon ?: 0.0
                                        onConfirmAutoAdd(
                                            truck,
                                            cleanParty,
                                            isOwner && autoCreateParty && !partyAlreadyExists,
                                            detectedRouteLocation.trim(),
                                            effectiveRate,
                                            emptyList(),
                                            finalBills,
                                            finalPayments,
                                            compressedBase64
                                        )
                                        onResetScan()
                                        onDismiss()
                                    }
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
                                .testTag("direct_old_bill_save_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("पुराना हिसाब सेव करें", fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (scanState is AiScanUiState.Success && totalSelectedCount > 0) {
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
                                val cleanParty = if (isMultiPartyScan) "" else detectedPartyName.trim()
                                if (truck == null) {
                                    localError = "कृपया पहले गाड़ी चुनें।"
                                } else if (isOwner && !isMultiPartyScan && (readyBhada.isNotEmpty() || readyPayments.isNotEmpty()) && cleanParty.isBlank()) {
                                    localError = "कृपया ऊपर पार्टी का नाम लिखें (जैसे: राकेश / मुकेश)।"
                                } else {
                                    onConfirmAutoAdd(
                                        truck,
                                        cleanParty,
                                        isOwner && autoCreateParty && (isMultiPartyScan || (!partyAlreadyExists && cleanParty.isNotBlank())),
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
                                text = when {
                                    isOwner && isMultiPartyScan -> "${distinctScannedParties.size} पार्टियों में अलग सेव करें ($totalSelectedCount)"
                                    isOwner -> "सब ऑटो सेव करें ($totalSelectedCount)"
                                    else -> "मंजूरी के लिए भेजें ($totalSelectedCount)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showZoomPhoto && compressedBase64.isNotBlank()) {
        ParchiPhotoViewerDialog(
            title = detectedPartyName.ifBlank { "अपलोड किया गया बिल / पर्ची फोटो" },
            base64Photo = compressedBase64,
            onDismiss = { showZoomPhoto = false }
        )
    }
}

/**
 * Extracts a clean party name from PDF file names such as:
 * "राकेश खाता विवरण (Rakesh Ledger) (1).pdf" -> "राकेश"
 * "Rakesh_Ledger_2026.pdf" -> "Rakesh"
 */
private fun extractPartyNameFromPdfFileName(fileName: String?): String {
    if (fileName.isNullOrBlank()) return ""
    var s = fileName.trim()
        .replace(Regex("(?i)\\.pdf$"), "")
        .replace(Regex("\\(\\d+\\)"), " ")
        .replace('_', ' ')
        .trim()
    // Strip standard ledger/statement boilerplate words
    val beforeParen = s.substringBefore("(").trim()
    val inParen = s.substringAfter("(", "").substringBefore(")").trim()

    fun stripBoilerplate(raw: String): String {
        return raw
            .replace(Regex("खा\\s*ता\\s*वि\\s*[वब]\\s*र\\s*[णन]?"), " ")
            .replace(Regex("(?i)\\b(party|ledger|statement|report|hisab|khata|account|old|bill|doc|wa\\d+|\\d{4}[-.]\\d{2}[-.]\\d{2}|\\d{6,})\\b"), " ")
            .replace(Regex("[—–\\-:_=|~()]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    val primary = stripBoilerplate(beforeParen)
    if (primary.length >= 2 && primary.any { it.isLetter() } && !primary.equals("खाता विवरण", ignoreCase = true)) {
        return primary.take(50)
    }
    val secondary = stripBoilerplate(inParen)
    if (secondary.length >= 2 && secondary.any { it.isLetter() }) {
        return secondary.take(50)
    }
    return ""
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
