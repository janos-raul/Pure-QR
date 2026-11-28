package com.pureqr.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.CropOriginal
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
//import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
//import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
//import androidx.compose.ui.text.input.KeyboardType
//import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
//import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
//import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Link
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import com.pureqr.app.R
import com.pureqr.app.model.QrColor
import com.pureqr.app.model.QrFrame
import com.pureqr.app.model.QrType
import com.pureqr.app.util.FileSaver
import com.pureqr.app.util.PdfExporter
import com.pureqr.app.viewmodel.GeneratorUiState
import com.pureqr.app.viewmodel.GeneratorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    type: QrType,
    viewModel: GeneratorViewModel,
    useTwoPane: Boolean = false,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val snackBarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showNamingDialog by remember { mutableStateOf(false) }
    var exportType by remember { mutableStateOf<ExportType?>(null) }

    val contactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri: Uri? ->
        uri?.let { viewModel.importContact(context, it) }
    }

    val permissionDeniedMessage = stringResource(R.string.permission_denied_contacts)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            contactLauncher.launch(null)
        } else {
            scope.launch {
                snackBarHostState.showSnackbar(permissionDeniedMessage)
            }
        }
    }

    val onImportContact = {
        when (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)) {
            PackageManager.PERMISSION_GRANTED -> contactLauncher.launch(null)
            else -> permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    LaunchedEffect(type) {
        viewModel.setQrType(type)
    }

    val handleImmediateExport: (ExportType) -> Unit = { selectedType ->
        uiState.qrBitmap?.let { bitmap ->
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val defaultName = "QR_${type.label}_$timestamp"
            val title = when(type) {
                QrType.TEXT -> uiState.textContent
                QrType.URL -> uiState.urlContent
                QrType.WIFI -> "Wi-Fi: ${uiState.wifiData.ssid}"
                QrType.CONTACT -> "Contact: ${uiState.contactData.firstName} ${uiState.contactData.lastName}"
                QrType.CRYPTO -> "Crypto Address"
                QrType.BARCODE -> "Barcode: ${uiState.barcodeContent}"
            }

            when (selectedType) {
                ExportType.PRINT -> {
                    val uri = PdfExporter.generateQrPdf(context, bitmap, title, defaultName)
                    uri?.let { PdfExporter.printPdf(context, it, defaultName) }
                }
                ExportType.SHARE -> {
                    FileSaver.shareQrCode(context, bitmap, defaultName)
                }
                else -> {
                    exportType = selectedType
                    showNamingDialog = true
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackBarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(type.label) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        val inputSection = @Composable { modifier: Modifier ->
            Column(modifier = modifier) {
                QrInputFields(
                    type = type,
                    uiState = uiState,
                    viewModel = viewModel,
                    onImportContact = onImportContact
                )
                
                SpacerPadding(24)
                QrCustomizationSection(
                    uiState = uiState,
                    onFrameTypeChanged = { viewModel.updateFrameType(it) },
                    onFrameColorChanged = { viewModel.updateFrameColor(it) },
                    onForegroundColorChanged = { viewModel.updateForegroundColor(it) },
                    onBackgroundColorChanged = { viewModel.updateBackgroundColor(it) }
                )

                if (uiState.scannedUrls.isNotEmpty()) {
                    SpacerPadding(24)
                    ScannedUrlsSection(
                        urls = uiState.scannedUrls,
                        onUrlClick = { url ->
                            try {
                                uriHandler.openUri(url)
                            } catch (e: Exception) {
                                scope.launch {
                                    snackBarHostState.showSnackbar("Could not open link")
                                }
                            }
                        }
                    )
                }
            }
        }

        val previewSection = @Composable { modifier: Modifier ->
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                QrPreviewCard(uiState.qrBitmap, type)
                SpacerPadding(24)
                QrActionButtons(
                    uiState = uiState,
                    onExport = handleImmediateExport
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            if (useTwoPane) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())) {
                        inputSection(Modifier)
                    }
                    previewSection(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    QrPreviewCard(uiState.qrBitmap, type)
                    SpacerPadding(24)
                    inputSection(Modifier)
                    SpacerPadding(32)
                    QrActionButtons(
                        uiState = uiState,
                        onExport = handleImmediateExport
                    )
                }
            }
        }
    }

    if (showNamingDialog && exportType != null) {
        val defaultNamePrefix = when(type) {
            QrType.TEXT -> "Text"
            QrType.URL -> "Link"
            QrType.WIFI -> "Wi-fi"
            QrType.CONTACT -> "Contact"
            QrType.CRYPTO -> "Crypto"
            QrType.BARCODE -> "Barcode"
        }
        
        FileNamingDialog(
            defaultName = defaultNamePrefix,
            onDismiss = { showNamingDialog = false },
            onConfirm = { fileName ->
                val currentExportType = exportType
                showNamingDialog = false
                val finalName = "QR_${defaultNamePrefix}_$fileName"
                
                if (currentExportType != null) {
                    when (currentExportType) {
                        ExportType.SAVE_PNG -> {
                            uiState.qrBitmap?.let { bitmap ->
                                val uri = FileSaver.saveQrToGallery(context, bitmap, finalName)
                                if (uri != null) {
                                    scope.launch { snackBarHostState.showSnackbar("Saved to Pictures: $finalName") }
                                }
                            }
                        }
                        ExportType.PDF -> {
                            uiState.qrBitmap?.let { bitmap ->
                                val title = when(type) {
                                    QrType.TEXT -> uiState.textContent
                                    QrType.URL -> uiState.urlContent
                                    QrType.WIFI -> "Wi-Fi: ${uiState.wifiData.ssid}"
                                    QrType.CONTACT -> "Contact: ${uiState.contactData.firstName} ${uiState.contactData.lastName}"
                                    QrType.CRYPTO -> "Crypto Address"
                                    QrType.BARCODE -> "Barcode: ${uiState.barcodeContent}"
                                }
                                val uri = PdfExporter.generateQrPdf(context, bitmap, title, finalName)
                                if (uri != null) {
                                    scope.launch {
                                        val result = snackBarHostState.showSnackbar(
                                            message = "PDF Saved: $finalName",
                                            actionLabel = "Share",
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            FileSaver.shareFile(context, uri, "application/pdf")
                                        }
                                    }
                                }
                            }
                        }
                        else -> { /* SHARE and PRINT Handled directly in handleImmediateExport */ }
                    }
                }
            }
        )
    }
}

enum class ExportType {
    SAVE_PNG, SHARE, PDF, PRINT
}

@Composable
private fun SpacerPadding(size: Int) {
    Spacer(modifier = Modifier.height(size.dp))
}

@Composable
fun QrActionButtons(
    uiState: GeneratorUiState,
    onExport: (ExportType) -> Unit
) {
    // FIX: Removed manual .shadow() which causes clipping/artifacts on some devices
    // Used ButtonDefaults.elevatedButtonElevation for a smoother M3 look
    val buttonElevation = ButtonDefaults.elevatedButtonElevation(
        defaultElevation = 2.dp,
        pressedElevation = 4.dp,
        disabledElevation = 0.dp
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ElevatedButton(
                onClick = { onExport(ExportType.SAVE_PNG) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                enabled = uiState.qrBitmap != null,
                elevation = buttonElevation,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.save_png))
            }

            ElevatedButton(
                onClick = { onExport(ExportType.SHARE) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                enabled = uiState.qrBitmap != null,
                elevation = buttonElevation,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.share))
            }
        }

        ElevatedButton(
            onClick = { onExport(ExportType.PDF) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            enabled = uiState.qrBitmap != null,
            elevation = buttonElevation,
            colors = ButtonDefaults.elevatedButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.export_pdf))
        }

        ElevatedButton(
            onClick = { onExport(ExportType.PRINT) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            enabled = uiState.qrBitmap != null,
            elevation = buttonElevation,
            colors = ButtonDefaults.elevatedButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(Icons.Default.Print, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Print QR Code")
        }
    }
}

@Composable
fun QrPreviewCard(bitmap: Bitmap?, type: QrType) {
    val isBarcode = type == QrType.BARCODE

    Box(
        modifier = Modifier
            .padding(8.dp)
            .shadow(1.dp, RoundedCornerShape(24.dp)) // Subtle card shadow
            .background(Color.White, RoundedCornerShape(24.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        val targetModifier = if (isBarcode) {
            Modifier
                .fillMaxWidth()
                .height(280.dp)
        } else {
            Modifier.size(280.dp)
        }

        Box(
            modifier = targetModifier,
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.qr_preview),
                    modifier = Modifier.fillMaxSize(),
                    filterQuality = FilterQuality.None // Keep QR edges sharp
                )
            } else {
                Text(
                    stringResource(R.string.start_typing),
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun FileNamingDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var fileName by remember { mutableStateOf("") }
    val illegalChars = remember { listOf('/', '\\', ':', '*', '?', '"', '<', '>', '|') }
    val isInvalid = fileName.any { it in illegalChars }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export File") },
        text = {
            Column {
                Text(
                    text = "Enter a name for your file:",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { if (it.length <= 50) fileName = it },
                    placeholder = { Text("...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    prefix = { Text("QR_${defaultName}_") },
                    isError = isInvalid,
                    supportingText = {
                        if (isInvalid) {
                            Text("Contains invalid characters", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    // KEYBOARD HANDLING
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!isInvalid) onConfirm(fileName.ifBlank {
                                SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                            })
                        }
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(fileName.ifBlank {
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                })
                          },
                enabled = !isInvalid
            ) {
                Text("Export")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ScannedUrlsSection(
    urls: List<String>,
    onUrlClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Links detected", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            urls.forEach { url ->
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUrlClick(url) }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}
@Composable
fun QrCustomizationSection(
    uiState: GeneratorUiState,
    onFrameTypeChanged: (QrFrame) -> Unit,
    onFrameColorChanged: (Int) -> Unit,
    onForegroundColorChanged: (Int) -> Unit,
    onBackgroundColorChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 1. Use rememberSaveable to survive configuration changes
    var expanded by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        // 2. Add accessibility labels
                        onClickLabel = stringResource(if (expanded) R.string.show_less else R.string.show_more)
                    ) { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.ColorLens,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.customize_colors_styles),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null // Handled by Row's clickable label
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    FrameSelection(
                        selectedFrame = uiState.frameType,
                        onFrameSelected = onFrameTypeChanged
                    )

                    if (uiState.frameType != QrFrame.NONE) {
                        ColorSelection(
                            title = stringResource(R.string.frame_color),
                            selectedColor = uiState.frameColor,
                            onColorSelected = onFrameColorChanged
                        )
                    }

                    ColorSelection(
                        title = stringResource(R.string.foreground_color),
                        selectedColor = uiState.foregroundColor,
                        onColorSelected = onForegroundColorChanged
                    )

                    ColorSelection(
                        title = stringResource(R.string.background_color),
                        selectedColor = uiState.backgroundColor,
                        onColorSelected = onBackgroundColorChanged,
                        isBackground = true
                    )
                }
            }
        }
    }
}
@Composable
fun ColorSelection(
    title: String,
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isBackground: Boolean = false // Could be used to filter palette if needed
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ColorLens,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
            // 1. Use entries directly (List) and add a key for performance
            items(
                items = QrColor.entries,
                key = { it.name }
            ) { qrColor ->
                val isSelected = selectedColor == qrColor.color

                // 2. Use Box with semantics for better accessibility
                Box(
                    modifier = Modifier
                        .size(40.dp) // Larger touch target
                        .background(Color(qrColor.color), CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                // 3. Use theme-aware colors
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape
                        )
                        .clickable(
                            onClickLabel = "Select ${qrColor.label} color"
                        ) { onColorSelected(qrColor.color) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        // 4. Use a Checkmark icon for better visual feedback
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null, // Handled by parent clickable label
                            modifier = Modifier.size(20.dp),
                            tint = if (qrColor.color == android.graphics.Color.WHITE)
                                Color.Black else Color.White
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun FrameSelection(
    selectedFrame: QrFrame,
    onFrameSelected: (QrFrame) -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(
                Icons.Default.CropOriginal,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Frame Style",
                style = MaterialTheme.typography.titleSmall
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(QrFrame.entries) { frame ->
                val isSelected = selectedFrame == frame
                
                FilterChip(
                    selected = isSelected,
                    onClick = { onFrameSelected(frame) },
                    label = { Text(frame.label) },
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }
    }
}

@Composable
fun QrInputFields(
    modifier: Modifier = Modifier,
    type: QrType,
    uiState: GeneratorUiState,
    viewModel: GeneratorViewModel,
    onImportContact: () -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth()) {
        when (type) {
            QrType.TEXT -> {
                OutlinedTextField(
                    value = uiState.textContent,
                    onValueChange = { viewModel.updateText(it) },
                    label = { Text(stringResource(R.string.enter_text)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            QrType.URL -> {
                OutlinedTextField(
                    value = uiState.urlContent,
                    onValueChange = { viewModel.updateUrl(it) },
                    label = { Text(stringResource(R.string.enter_url)) },
                    placeholder = { Text("https://example.com") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            QrType.WIFI -> {
                OutlinedTextField(
                    value = uiState.wifiData.ssid,
                    onValueChange = { viewModel.updateWifi(uiState.wifiData.copy(ssid = it)) },
                    label = { Text("SSID (Network Name)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.wifiData.password,
                    onValueChange = { viewModel.updateWifi(uiState.wifiData.copy(password = it)) },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            QrType.CONTACT -> {
                OutlinedButton(
                    onClick = onImportContact,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Icon(Icons.Default.ContactPage, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import from Contacts")
                }
                SpacerPadding(16)
                OutlinedTextField(
                    value = uiState.contactData.firstName,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(firstName = it)) },
                    label = { Text("First Name") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.lastName,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(lastName = it)) },
                    label = { Text("Last Name") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.phone,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(phone = it)) },
                    label = { Text("Phone") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.organization,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(organization = it)) },
                    label = { Text("Organization") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.jobTitle,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(jobTitle = it)) },
                    label = { Text("Job Title") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.website,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(website = it)) },
                    label = { Text("Website") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                SpacerPadding(12)
                OutlinedTextField(
                    value = uiState.contactData.address,
                    onValueChange = { viewModel.updateContact(uiState.contactData.copy(address = it)) },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            QrType.CRYPTO -> {
                OutlinedTextField(
                    value = uiState.cryptoContent,
                    onValueChange = { viewModel.updateCrypto(it) },
                    label = { Text("Crypto Address") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            QrType.BARCODE -> {
                OutlinedTextField(
                    value = uiState.barcodeContent,
                    onValueChange = { 
                        if (it.length <= 48) viewModel.updateBarcode(it) 
                    },
                    label = { Text("Barcode Content") },
                    placeholder = { Text("Up to 48 characters") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    supportingText = {
                        Text("${uiState.barcodeContent.length}/48")
                    }
                )
            }
        }
    }
}
