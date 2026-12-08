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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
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
import com.example.ai.ScannedExpenseDraft
import com.example.model.Truck
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.AppLanguage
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
 * Prominent AI Handwritten Page & Code Scanner launch banner placed on Owner & Staff dashboards.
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
    isOwner: Boolean,
    scanState: AiScanUiState,
    onStartScan: (imageUri: Uri?, typedText: String) -> Unit,
    onResetScan: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmAutoAdd: (truck: Truck, entries: List<ScannedExpenseDraft>, parchiPhotoBase64: String) -> Unit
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

    val editableEntries = remember { mutableStateListOf<ScannedExpenseDraft>() }

    // Populate editable review list whenever AI scan succeeds
    LaunchedEffect(scanState) {
        if (scanState is AiScanUiState.Success) {
            editableEntries.clear()
            editableEntries.addAll(scanState.result.entries)
            val detected = scanState.result.detectedTruckNumber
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
            localError = "Camera permission deny ho gayi — aap Gallery se parchi photo chun sakte hain."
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
                .heightIn(max = 760.dp)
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
                                    text = aiBannerTitle(language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "1 → डीजल, 4 → टोल, लिखा पन्ना या कोड फोटो",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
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
                                contentDescription = "Scanned handwritten page preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(12.dp))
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

                    // Optional quick code shorthand / text input
                    OutlinedTextField(
                        value = typedCodeText,
                        onValueChange = { typedCodeText = it },
                        label = { Text("या सीधे कोड / पन्ना लिखें (वैकल्पिक)") },
                        placeholder = { Text("जैसे: 1 500rs, 4 120rs, 16 300") },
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
                                localError = "पहले लिखे हुए पन्ने की फोटो लें या नीचे कोड (जैसे 1 500rs) लिखें।"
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
                            Text("AI पन्ना और कोड पढ़ रहा है...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("AI से पन्ना स्कैन करें", fontWeight = FontWeight.Bold)
                        }
                    }

                    // AI State Result Section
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
                            if (editableEntries.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "इस फोटो या टेक्स्ट में कोई खर्चा रकम नहीं मिली। कृपया साफ फोटो लें या '1 500rs' जैसा कोड लिखें।",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                val selectedList = editableEntries.filter { it.selected && it.amount > 0 }
                                val totalAmt = selectedList.sumOf { it.amount }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AI ने ${editableEntries.size} खर्चे पकड़े:",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.profit
                                    )
                                    Text(
                                        text = "कुल: ${InrFormatter.format(totalAmt)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.heroStart
                                    )
                                }

                                editableEntries.forEachIndexed { idx, draft ->
                                    ScannedEntryReviewCard(
                                        draft = draft,
                                        expenseItems = expenseItems,
                                        language = language,
                                        onToggle = { checked ->
                                            editableEntries[idx] = draft.copy(selected = checked)
                                        },
                                        onChangeCode = { newCode ->
                                            if (newCode in 1..expenseItems.size) {
                                                editableEntries[idx] = draft.copy(
                                                    codeNumber = newCode,
                                                    canonicalExpenseName = expenseItems[newCode - 1]
                                                )
                                            }
                                        },
                                        onChangeAmount = { newAmt ->
                                            editableEntries[idx] = draft.copy(amount = newAmt)
                                        }
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }
                }

                // Footer Action Bar when items extracted
                val readyItems = editableEntries.filter { it.selected && it.amount > 0 }
                if (scanState is AiScanUiState.Success && readyItems.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(
                        color = semantic.amberContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_scan_accuracy_notice")
                    ) {
                        Text(
                            text = "AI सूचना: AI द्वारा पढ़ी गई रकम और कोड केवल ड्राफ़्ट हैं — सेव करने से पहले मिलान ज़रूर करें।",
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
                                    onConfirmAutoAdd(truck, readyItems, compressedBase64)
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
                                    "सभी ऑटो ऐड करें (${readyItems.size})"
                                } else {
                                    "मंजूरी के लिए भेजें (${readyItems.size})"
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
        color = if (draft.selected) semantic.profitContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (draft.selected) semantic.profit else MaterialTheme.colorScheme.outlineVariant),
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
                    label = { Text("रकम (₹)") },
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
    AppLanguage.HI, AppLanguage.RAJ -> "AI पन्ना स्कैनर (ऑटो खर्चा)"
    AppLanguage.EN -> "AI Page Scanner (Auto Add)"
    AppLanguage.PA -> "AI ਪੰਨਾ ਸਕੈਨਰ (ਆਟੋ ਖਰਚਾ)"
    AppLanguage.GU -> "AI પાનું સ્કેનર (ઓટો ખર્ચ)"
    AppLanguage.MR -> "AI पान स्कॅनर (ऑटो खर्च)"
    AppLanguage.BN -> "AI পাতা স্ক্যানার (অটো খরচ)"
    AppLanguage.TA -> "AI தாள் ஸ்கேனர் (தானியங்கி)"
    AppLanguage.TE -> "AI పేజీ స్కానర్ (ఆటో ఖర్చు)"
    AppLanguage.KN -> "AI ಪುಟ ಸ್ಕ್ಯಾನರ್ (ಆಟೋ ಖರ್ಚು)"
    AppLanguage.ML -> "AI പേജ് സ്കാനർ (ഓട്ടോ ചെലവ്)"
    AppLanguage.OR -> "AI ପୃଷ୍ଠା ସ୍କାନର୍ (ଅଟୋ ଖର୍ଚ୍ଚ)"
}

private fun aiBannerSubtitle(language: AppLanguage): String = when (language) {
    AppLanguage.HI, AppLanguage.RAJ -> "लिखे हुए पन्ने या कोड (1 500rs → डीजल, 4 120rs → टोल) की फोटो लें, AI खुद जोड़ देगा"
    AppLanguage.EN -> "Snap handwritten page or codes (1 500rs -> Diesel, 4 120rs -> Toll) to auto-add"
    AppLanguage.PA -> "ਲਿਖੇ ਪੰਨੇ ਜਾਂ ਕੋਡ (1 500rs → ਡੀਜ਼ਲ, 4 120rs → ਟੋਲ) ਦੀ ਫੋਟੋ ਲਓ, AI ਆਪ ਜੋੜੇਗਾ"
    AppLanguage.GU -> "લખેલા પાના કે કોડ (1 500rs → ડીઝલ, 4 120rs → ટોલ) નો ફોટો લો, AI જાતે ઉમેરશે"
    AppLanguage.MR -> "लिहिलेल्या पानाचा किंवा कोडचा (1 500rs → डिझेल, 4 120rs → टोल) फोटो घ्या"
    AppLanguage.BN -> "হাতে লেখা পাতা বা কোডের (1 500rs → ডিজেল, 4 120rs → টোল) ছবি তুলুন"
    AppLanguage.TA -> "எழுதிய தாள் அல்லது கோடு (1 500rs -> டீசல், 4 120rs -> டோல்) படம் எடுக்கவும்"
    AppLanguage.TE -> "రాసిన కాగితం లేదా కోడ్ (1 500rs -> డీజిల్, 4 120rs -> టోల్) ఫోటో తీయండి"
    AppLanguage.KN -> "ಬರೆದ ಹಾಳೆ ಅಥವಾ ಕೋಡ್ (1 500rs -> ಡೀಸೆಲ್, 4 120rs -> ಟೋಲ್) ಫೋಟೋ ತೆಗೆಯಿರಿ"
    AppLanguage.ML -> "എഴുതിയ പേജ് അല്ലെങ്കിൽ കോഡ് (1 500rs -> ഡീസൽ, 4 120rs -> ടോൾ) ഫോട്ടോ എടുക്കൂ"
    AppLanguage.OR -> "ଲେଖା ପୃଷ୍ଠା କିମ୍ବା କୋଡ୍ (1 500rs → ଡିଜେଲ୍, 4 120rs → ଟୋଲ୍) ଫଟୋ ନିଅନ୍ତୁ"
}
