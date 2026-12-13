package com.pureqr.app.ui.screens

import androidx.compose.foundation.BorderStroke
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.Crossfade
import androidx.core.graphics.ColorUtils
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CropOriginal


import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pureqr.app.R
import com.pureqr.app.model.LocationData
import com.pureqr.app.util.LocationLinkParser
import androidx.compose.ui.text.font.FontFamily
import com.pureqr.app.model.PhraseFont
import com.pureqr.app.model.EyeCenterShape
import com.pureqr.app.model.EyeFrameShape
import com.pureqr.app.model.ModuleShape
import com.pureqr.app.util.QrShapes
import com.pureqr.app.util.PathSink
import com.pureqr.app.util.QrGenerator
import com.pureqr.app.model.QrColor
import com.pureqr.app.model.QrFrame
import com.pureqr.app.model.QrType
import com.pureqr.app.model.BarcodeInput
import com.pureqr.app.model.BarcodeKind
import com.pureqr.app.model.BarcodeShape
import com.pureqr.app.util.EventDates
import com.pureqr.app.util.LogoPreset
import com.pureqr.app.viewmodel.LogoChoice
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.pureqr.app.util.FileSaver
import com.pureqr.app.util.PdfExporter
import com.pureqr.app.viewmodel.GeneratorUiState
import com.pureqr.app.util.BarcodeLayout
import com.pureqr.app.viewmodel.GeneratorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    LaunchedEffect(type) {
        viewModel.attachContext(context)
        viewModel.setQrType(type)
    }

    val handleImmediateExport: (ExportType) -> Unit = { selectedType ->
        uiState.qrBitmap?.let { bitmap ->
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val defaultName = "QR_${type.label}_$timestamp"
            val title = qrTitle(type, uiState)

            when (selectedType) {
                ExportType.PRINT -> {
                    viewModel.commitHistoryEntry()
                    val uri = PdfExporter.generateQrPdf(context, bitmap, title, defaultName, uiState.imageDpi)
                    uri?.let { PdfExporter.printPdf(context, it, defaultName) }
                }
                ExportType.SHARE -> {
                    viewModel.commitHistoryEntry()
                    FileSaver.shareQrCode(context, bitmap, defaultName, uiState.imageDpi)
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
            // A slim bar: the code and the form need the room, more so with the keyboard up
            TopAppBar(
                title = { Text(type.label, style = MaterialTheme.typography.titleMedium) },
                expandedHeight = 48.dp,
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
                    viewModel = viewModel
                )
                
                SpacerPadding(24)
                QrCustomizationSection(
                    uiState = uiState,
                    viewModel = viewModel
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
                QrPreviewCard(uiState.qrBitmap, type, uiState.barcodeFormat, barcodeNote(uiState))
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
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
        ) {
            if (useTwoPane) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        inputSection(Modifier)
                    }
                    previewSection(Modifier.weight(1f))
                }
            } else {
                // While the keyboard is up it covers most of the screen: a small preview stays
                // pinned on top so the code can be watched while typing.
                val keyboardOpen = WindowInsets.isImeVisible
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (keyboardOpen) {
                        QrPreviewCard(uiState.qrBitmap, type, uiState.barcodeFormat, barcodeNote(uiState), compact = true)
                        SpacerPadding(8)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!keyboardOpen) {
                            QrPreviewCard(uiState.qrBitmap, type, uiState.barcodeFormat, barcodeNote(uiState))
                            SpacerPadding(16)
                        }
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
    }

    if (showNamingDialog && exportType != null) {
        val defaultNamePrefix = qrFilePrefix(type)
        
        FileNamingDialog(
            defaultName = defaultNamePrefix,
            onDismiss = { showNamingDialog = false },
            onConfirm = { fileName ->
                val currentExportType = exportType
                showNamingDialog = false
                viewModel.commitHistoryEntry()
                val finalName = "QR_${defaultNamePrefix}_$fileName"
                
                if (currentExportType != null) {
                    when (currentExportType) {
                        ExportType.SAVE_PNG -> {
                            uiState.qrBitmap?.let { bitmap ->
                                val uri = FileSaver.saveQrToGallery(context, bitmap, finalName, uiState.imageDpi)
                                if (uri != null) {
                                    scope.launch { snackBarHostState.showSnackbar("Saved to Pictures: $finalName") }
                                }
                            }
                        }
                        ExportType.PDF -> {
                            uiState.qrBitmap?.let { bitmap ->
                                val title = qrTitle(type, uiState)
                                val uri = PdfExporter.generateQrPdf(context, bitmap, title, finalName, uiState.imageDpi)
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
                        ExportType.SVG -> {
                            val svg = viewModel.buildSvg()
                            val uri = svg?.let { FileSaver.saveSvgToDocuments(context, it, finalName) }
                            scope.launch {
                                if (uri != null) {
                                    val result = snackBarHostState.showSnackbar(
                                        message = "SVG saved to Documents/Pure-QR: $finalName",
                                        actionLabel = "Share",
                                        duration = SnackbarDuration.Long
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        FileSaver.shareFile(context, uri, "image/svg+xml")
                                    }
                                } else {
                                    snackBarHostState.showSnackbar("Could not create SVG")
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
    SAVE_PNG, SHARE, PDF, PRINT, SVG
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
    val confirm = {
        onConfirm(fileName.ifBlank { SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()) })
    }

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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!isInvalid) confirm() })
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { confirm() }, enabled = !isInvalid) {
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
private fun SpacerPadding(size: Int) {
    Spacer(modifier = Modifier.height(size.dp))
}

@Composable
fun QrActionButtons(
    uiState: GeneratorUiState,
    onExport: (ExportType) -> Unit
) {
    val enabled = uiState.qrBitmap != null
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { onExport(ExportType.SAVE_PNG) },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = enabled
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.save_png))
            }

            FilledTonalButton(
                onClick = { onExport(ExportType.SHARE) },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = enabled
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.share))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExportChip("PDF", Icons.Default.PictureAsPdf, enabled, Modifier.weight(1f)) { onExport(ExportType.PDF) }
            ExportChip("SVG", Icons.Default.Image, enabled, Modifier.weight(1f)) { onExport(ExportType.SVG) }
            ExportChip("Print", Icons.Default.Print, enabled, Modifier.weight(1f)) { onExport(ExportType.PRINT) }
        }
    }
}

@Composable
private fun ExportChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label)
    }
}

@Composable
fun QrPreviewCard(
    bitmap: Bitmap?,
    type: QrType,
    barcodeKind: BarcodeKind = BarcodeKind.CODE_128,
    /** Shown in place of "Start typing" when a barcode cannot be drawn yet (too few digits, wrong check digit). */
    note: BarcodeInput? = null,
    /** A small version, pinned above the form while the keyboard is open. */
    compact: Boolean = false
) {
    // Stripes and stacked symbols are wide; Data Matrix and Aztec are square like a QR code
    val isBarcode = type == QrType.BARCODE && barcodeKind.shape != BarcodeShape.SQUARE
    // The box takes the picture's own shape (a phrase under a QR code makes it taller than wide),
    // so no blank band is left around it
    val ratio = bitmap?.let { it.width.toFloat() / it.height } ?: if (isBarcode) 2f else 1f

    Surface(
        modifier = Modifier.padding(if (compact) 4.dp else 8.dp),
        shape = RoundedCornerShape(if (compact) 20.dp else 28.dp),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Box(
            modifier = Modifier.padding(if (compact) 8.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetModifier = when {
                compact && bitmap == null -> Modifier.fillMaxWidth().height(56.dp)
                compact -> Modifier.height(if (isBarcode) 140.dp else 150.dp).aspectRatio(ratio)
                isBarcode -> Modifier.fillMaxWidth().aspectRatio(ratio)
                else -> Modifier.width(280.dp).aspectRatio(ratio)
            }

            Box(
                modifier = targetModifier,
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = bitmap, label = "qr-preview") { shown ->
                    if (shown != null) {
                        Image(
                            bitmap = shown.asImageBitmap(),
                            contentDescription = stringResource(R.string.qr_preview),
                            modifier = Modifier.fillMaxSize(),
                            filterQuality = FilterQuality.None // keep the QR edges sharp
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!compact) {
                                Icon(
                                    Icons.Default.QrCode,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = Color.LightGray
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            Text(
                                note?.message ?: stringResource(R.string.start_typing),
                                color = if (note?.isError == true) MaterialTheme.colorScheme.error else Color.Gray,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Why a barcode is not drawn yet, for the preview: the field's own hint hides under the keyboard.
 * Digit formats (EAN, UPC, ITF) state their rule before anything is typed, as they draw only when complete.
 */
private fun barcodeNote(state: GeneratorUiState): BarcodeInput? {
    if (state.qrType != QrType.BARCODE) return null
    val kind = state.barcodeFormat
    if (state.barcodeContent.isEmpty() && !kind.digitsOnly) return null
    return kind.check(state.barcodeContent).takeIf { it.content == null }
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
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Icon(
                    Icons.Default.OpenInBrowser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (urls.size > 1) "Links Found" else "Link Found",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            urls.forEach { url ->
                Surface(
                    onClick = { onUrlClick(url) },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QrCustomizationSection(
    uiState: GeneratorUiState,
    viewModel: GeneratorViewModel
) {
    val context = LocalContext.current
    // Ignore extra taps while the picker is already opening
    var logoPickerOpen by remember { mutableStateOf(false) }
    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        logoPickerOpen = false
        uri?.let { viewModel.setLogo(context, it) }
    }

    val hasLogoTab = uiState.qrType != QrType.BARCODE
    val isLinearBarcode = uiState.qrType == QrType.BARCODE && uiState.barcodeFormat.shape == BarcodeShape.BARS
    val tabs = when {
        hasLogoTab -> listOf("Colors", "Shape", "Frame", "Logo", "Size")
        else -> listOf("Colors", "Frame", "Size")
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    if (selectedTab >= tabs.size) selectedTab = 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.ColorLens,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Style",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            // Five tabs are wider than a phone card: the row scrolls sideways
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                tabs.forEachIndexed { index, title ->
                    FilterChip(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(title) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (tabs[selectedTab]) {
                    "Colors" -> {
                        ColorPresets(
                            foreground = uiState.foregroundColor,
                            background = uiState.backgroundColor,
                            onPreset = { fg, bg ->
                                viewModel.updateForegroundColor(fg)
                                viewModel.updateBackgroundColor(bg)
                                // A preset restyles the whole code, eyes included
                                viewModel.setEyeFrameColor(null)
                                viewModel.setEyeCenterColor(null)
                            }
                        )
                        ColorField(
                            title = "Foreground color",
                            color = uiState.foregroundColor,
                            onColorSelected = { viewModel.updateForegroundColor(it) }
                        )
                        val isQr = uiState.qrType != QrType.BARCODE
                        if (isQr) {
                            // Gradient fades the code from the foreground color to a second color
                            val gradientEnd = uiState.style.gradientEnd
                            ToggleRow(
                                title = "Gradient",
                                checked = gradientEnd != null,
                                onChange = { on ->
                                    viewModel.setGradientEnd(if (on) 0xFF1E5BD8.toInt() else null)
                                }
                            )
                            if (gradientEnd != null) {
                                ColorField(
                                    title = "Gradient end color",
                                    color = gradientEnd,
                                    onColorSelected = { viewModel.setGradientEnd(it) }
                                )
                            }
                        }
                        ColorField(
                            title = "Background color",
                            color = uiState.backgroundColor,
                            onColorSelected = { viewModel.updateBackgroundColor(it) }
                        )
                        if (isQr) {
                            ToggleRow(
                                title = "Transparent background",
                                checked = uiState.style.transparentBackground,
                                onChange = { viewModel.setTransparentBackground(it) }
                            )
                            if (uiState.style.transparentBackground) {
                                Text(
                                    "Saved images keep a see-through background. Place the code on a light surface so it stays readable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    "Shape" -> ShapeSection(uiState, viewModel)
                    "Size" -> if (isLinearBarcode) BarcodeSizeSection(uiState, viewModel) else QrSizeSection(uiState, viewModel)
                    "Frame" -> {
                        FrameSelection(
                            selectedFrame = uiState.frameType,
                            foreground = uiState.foregroundColor,
                            background = uiState.backgroundColor,
                            frameColor = uiState.frameColor,
                            onFrameSelected = { viewModel.updateFrameType(it) }
                        )
                        if (uiState.frameType != QrFrame.NONE) {
                            ColorField(
                                title = "Frame color",
                                color = uiState.frameColor,
                                onColorSelected = { viewModel.updateFrameColor(it) }
                            )
                        }
                        if (uiState.qrType != QrType.BARCODE) {
                            PhraseSection(
                                phrase = uiState.framePhrase,
                                font = uiState.phraseFont,
                                onPhrase = { viewModel.setFramePhrase(it) },
                                onFont = { viewModel.setPhraseFont(it) }
                            )
                        }
                    }
                    else -> LogoPicker(
                        qrType = uiState.qrType,
                        choice = uiState.logoChoice,
                        logoColor = uiState.logoColor,
                        onLogoColor = { viewModel.setLogoColor(it) },
                        customLogo = uiState.logoBitmap,
                        onSelect = { viewModel.selectLogo(it) },
                        onPickImage = {
                            if (!logoPickerOpen) {
                                logoPickerOpen = true
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogoPicker(
    qrType: QrType,
    choice: LogoChoice,
    logoColor: Int?,
    onLogoColor: (Int?) -> Unit,
    customLogo: Bitmap?,
    onSelect: (LogoChoice) -> Unit,
    onPickImage: () -> Unit
) {
    val context = LocalContext.current
    val autoPreset = LogoPreset.defaultFor(qrType)
    // The preset that is currently shown in the code, if any
    val shownPreset = when (choice) {
        LogoChoice.Auto -> autoPreset
        is LogoChoice.Preset -> choice.preset
        else -> null
    }
    val noneSelected = choice == LogoChoice.None || (choice == LogoChoice.Auto && autoPreset == null)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Center Logo",
            style = MaterialTheme.typography.titleSmall
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LogoTile(selected = noneSelected, description = "No logo", onClick = { onSelect(LogoChoice.None) }) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
            LogoPreset.entries.forEach { preset ->
                val bitmap = remember(preset, logoColor) { preset.render(context, 112, logoColor) }
                LogoTile(
                    selected = shownPreset == preset,
                    description = preset.label,
                    onClick = { onSelect(LogoChoice.Preset(preset)) }
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().padding(4.dp)
                    )
                }
            }
            // Your own picture shows up as a tile once you have chosen one
            if (customLogo != null) {
                LogoTile(
                    selected = choice == LogoChoice.Custom,
                    description = "Your own image",
                    onClick = { onSelect(LogoChoice.Custom) }
                ) {
                    Image(
                        bitmap = customLogo.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().padding(4.dp).clip(CircleShape)
                    )
                }
            }
        }
        // A clear button instead of a small tile, so adding your own picture is easy to find
        FilledTonalButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(if (customLogo != null) "Change your own image" else "Use your own image")
        }
        // The color applies to the ready-made logos; a picture of your own keeps its colors
        if (shownPreset != null) {
            ColorField(
                title = "Logo color",
                color = logoColor ?: shownPreset.color,
                onColorSelected = { onLogoColor(it) }
            )
            if (logoColor != null) {
                TextButton(onClick = { onLogoColor(null) }) { Text("Back to the original color") }
            }
        }
        Text(
            text = if (autoPreset != null && choice == LogoChoice.Auto)
                "The ${autoPreset.label} logo is added automatically. Pick another, or the cross to remove it."
            else
                "Shown in the middle of the code, which stays scannable. Use the button to add a picture from your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LogoTile(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun ColorSelection(
    title: String,
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") isBackground: Boolean = false
) {
    var showPicker by remember { mutableStateOf(false) }
    val isCustom = QrColor.entries.none { it.color == selectedColor }

    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "#%06X".format(selectedColor and 0xFFFFFF),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QrColor.entries.forEach { qrColor ->
                Swatch(
                    color = qrColor.color,
                    selected = selectedColor == qrColor.color,
                    description = qrColor.label,
                    onClick = { onColorSelected(qrColor.color) }
                )
            }
            if (isCustom) {
                Swatch(
                    color = selectedColor,
                    selected = true,
                    description = "Custom color",
                    onClick = { showPicker = true }
                )
            }
            // "+" opens the custom color picker
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clip(CircleShape)
                    .clickable { showPicker = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Pick a custom color",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showPicker) {
        ColorPickerDialog(
            initial = selectedColor,
            onDismiss = { showPicker = false },
            onConfirm = {
                onColorSelected(it)
                showPicker = false
            }
        )
    }
}

@Composable
private fun Swatch(color: Int, selected: Boolean, description: String, onClick: () -> Unit) {
    val onSwatch = if (ColorUtils.calculateLuminance(color) > 0.5) Color.Black else Color.White
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(Color(color), CircleShape)
            .border(
                width = if (selected) 3.dp else 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "$description selected",
                tint = onSwatch,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private val colorPresets = listOf(
    "Classic" to (android.graphics.Color.BLACK to android.graphics.Color.WHITE),
    "Ocean" to (android.graphics.Color.parseColor("#1A237E") to android.graphics.Color.parseColor("#D6E3FF")),
    "Forest" to (android.graphics.Color.parseColor("#1B5E20") to android.graphics.Color.parseColor("#E8F5E9")),
    "Ember" to (android.graphics.Color.parseColor("#B71C1C") to android.graphics.Color.parseColor("#FFF8E1")),
    "Slate" to (android.graphics.Color.parseColor("#212121") to android.graphics.Color.parseColor("#F5F5F5")),
    "Sunset" to (android.graphics.Color.parseColor("#E65100") to android.graphics.Color.WHITE)
)

/** One-tap foreground/background pairs, plus a swap and a scan-safety hint. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPresets(
    foreground: Int,
    background: Int,
    onPreset: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Presets", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            colorPresets.forEach { (name, pair) ->
                val selected = pair.first == foreground && pair.second == background
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Use $name colors") { onPreset(pair.first, pair.second) }
                        .padding(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(pair.second), RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(Color(pair.first), RoundedCornerShape(5.dp))
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(name, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val contrast = ColorUtils.calculateContrast(foreground, background)
        val inverted = ColorUtils.calculateLuminance(foreground) > ColorUtils.calculateLuminance(background)
        val warning = when {
            contrast < 3.0 -> "Low contrast: this code may be hard to scan."
            inverted -> "Light-on-dark codes are not read by every scanner app."
            else -> null
        }
        if (warning != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun GradientTrack(brush: Brush) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(brush)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    val hue = rememberSliderState(start[0], 0, 0f..360f)
    val sat = rememberSliderState(start[1], 0, 0f..1f)
    val bright = rememberSliderState(start[2], 0, 0f..1f)

    val color = android.graphics.Color.HSVToColor(floatArrayOf(hue.value, sat.value, bright.value))
    val current = Triple(hue.value, sat.value, bright.value)

    // Text the user typed, kept only while the sliders have not moved since
    var typed by remember { mutableStateOf<Pair<String, Triple<Float, Float, Float>>?>(null) }
    val hexShown = typed?.takeIf { it.second == current }?.first ?: "%06X".format(color and 0xFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(Color(color), RoundedCornerShape(16.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                )
                val fullHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.value, 1f, 1f)))
                val hueColors = remember {
                    (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }
                }
                Text("Hue", style = MaterialTheme.typography.labelMedium)
                Slider(
                    state = hue,
                    onValueChange = { hue.value = it },
                    track = { GradientTrack(Brush.horizontalGradient(hueColors)) }
                )
                Text("Saturation", style = MaterialTheme.typography.labelMedium)
                Slider(
                    state = sat,
                    onValueChange = { sat.value = it },
                    track = { GradientTrack(Brush.horizontalGradient(listOf(Color.White, fullHue))) }
                )
                Text("Brightness", style = MaterialTheme.typography.labelMedium)
                Slider(
                    state = bright,
                    onValueChange = { bright.value = it },
                    track = { GradientTrack(Brush.horizontalGradient(listOf(Color.Black, fullHue))) }
                )
                OutlinedTextField(
                    value = hexShown,
                    onValueChange = { input ->
                        val cleaned = input.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        if (cleaned.length == 6) {
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(android.graphics.Color.parseColor("#$cleaned"), hsv)
                            hue.value = hsv[0]; sat.value = hsv[1]; bright.value = hsv[2]
                        }
                        typed = cleaned to Triple(hue.value, sat.value, bright.value)
                    },
                    label = { Text("Hex") },
                    prefix = { Text("#") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(color) }) { Text("Use color") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FrameSelection(
    selectedFrame: QrFrame,
    foreground: Int,
    background: Int,
    frameColor: Int,
    onFrameSelected: (QrFrame) -> Unit
) {
    Column {
        Text(
            text = "Frame style",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        // Each tile draws the real frame around a small sample code, so you see what you pick
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(QrFrame.entries.toList()) { frame ->
                val preview = remember(frame, foreground, background, frameColor) {
                    QrGenerator.generateQrCode(
                        "Pure-QR",
                        160,
                        foregroundColor = foreground,
                        backgroundColor = background,
                        frameType = frame,
                        frameColor = frameColor
                    )
                }
                PreviewTile(
                    selected = selectedFrame == frame,
                    description = frame.label,
                    onClick = { onFrameSelected(frame) }
                ) {
                    if (frame == QrFrame.NONE) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    } else if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * A rounded square tile for picking one option by its picture. Pass [background] when the picture
 * must sit on a fixed color (the code's own background), so it stays visible in dark mode too.
 */
@Composable
fun PreviewTile(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    background: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val fill = background
        ?: if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.surface
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(shape)
            .background(fill, shape)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * A color shown as one tidy row: a swatch and its hex value. Tapping it opens a bottom sheet with
 * the palette and the custom picker, so the card itself stays short.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorField(
    title: String,
    color: Int,
    onColorSelected: (Int) -> Unit
) {
    var showSheet by remember { mutableStateOf(false) }
    Surface(
        onClick = { showSheet = true },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Color(color), CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "#%06X".format(color and 0xFFFFFF),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Default.Edit,
                contentDescription = "Change $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                ColorSelection(
                    title = title,
                    selectedColor = color,
                    onColorSelected = onColorSelected
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { showSheet = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
fun QrInputFields(
    modifier: Modifier = Modifier,
    type: QrType,
    uiState: GeneratorUiState,
    viewModel: GeneratorViewModel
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
            QrType.EMAIL -> {
                val d = uiState.emailData
                QrTextField(d.to, { viewModel.updateEmail(d.copy(to = it)) }, "To (email address)", KeyboardType.Email)
                SpacerPadding(12)
                QrTextField(d.subject, { viewModel.updateEmail(d.copy(subject = it)) }, "Subject")
                SpacerPadding(12)
                QrTextField(d.body, { viewModel.updateEmail(d.copy(body = it)) }, "Message", singleLine = false)
            }
            QrType.SMS -> {
                val d = uiState.smsData
                QrTextField(d.number, { viewModel.updateSms(d.copy(number = it)) }, "Phone number", KeyboardType.Phone)
                SpacerPadding(12)
                QrTextField(d.message, { viewModel.updateSms(d.copy(message = it)) }, "Message", singleLine = false)
            }
            QrType.PHONE -> {
                QrTextField(uiState.phoneContent, { viewModel.updatePhone(it) }, "Phone number", KeyboardType.Phone)
            }
            QrType.LOCATION -> {
                val d = uiState.locationData
                LocationPasteButton(onFound = { viewModel.updateLocation(it) })
                SpacerPadding(12)
                // Pasting a whole map link into a field works too
                val fromLink = { text: String ->
                    text.takeIf { it.length > 8 && it.any { c -> c.isLetter() || c == '/' } }
                        ?.let { LocationLinkParser.parse(it) }
                }
                QrTextField(
                    d.latitude,
                    { text -> viewModel.updateLocation(fromLink(text) ?: d.copy(latitude = text)) },
                    "Latitude",
                    KeyboardType.Decimal, error = d.latitude.isNotBlank() && d.latitude.trim().toDoubleOrNull()?.let { v -> v in -90.0..90.0 } != true
                )
                SpacerPadding(12)
                QrTextField(
                    d.longitude,
                    { text -> viewModel.updateLocation(fromLink(text) ?: d.copy(longitude = text)) },
                    "Longitude",
                    KeyboardType.Decimal, error = d.longitude.isNotBlank() && d.longitude.trim().toDoubleOrNull()?.let { v -> v in -180.0..180.0 } != true
                )
            }
            QrType.EVENT -> {
                val d = uiState.eventData
                QrTextField(d.title, { viewModel.updateEvent(d.copy(title = it)) }, "Title")
                SpacerPadding(12)
                QrTextField(
                    d.start, { viewModel.updateEvent(d.copy(start = it)) }, "Start (2026-12-31 18:30)",
                    error = !EventDates.isValid(d.start), hint = "Format: yyyy-MM-dd HH:mm, or yyyy-MM-dd for all day"
                )
                SpacerPadding(12)
                QrTextField(
                    d.end, { viewModel.updateEvent(d.copy(end = it)) }, "End (optional)",
                    error = !EventDates.isValid(d.end)
                )
                SpacerPadding(12)
                QrTextField(d.location, { viewModel.updateEvent(d.copy(location = it)) }, "Location")
                SpacerPadding(12)
                QrTextField(d.description, { viewModel.updateEvent(d.copy(description = it)) }, "Description", singleLine = false)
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
                val kind = uiState.barcodeFormat
                val result = kind.check(uiState.barcodeContent)

                BarcodeFormatPicker(selected = kind, onSelected = { viewModel.setBarcodeFormat(it) })
                SpacerPadding(8)

                OutlinedTextField(
                    value = uiState.barcodeContent,
                    onValueChange = { viewModel.updateBarcode(it) },
                    label = { Text("Barcode Content") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    isError = result.isError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (kind.digitsOnly) KeyboardType.Number else KeyboardType.Text
                    ),
                    supportingText = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(result.message ?: kind.hint, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            val length = uiState.barcodeContent.length
                            Text("$length/${kind.counterLimit(length)}")
                        }
                    }
                )
            }
        }
    }
}

/** The barcode format, picked from a menu grouped by use: one line on screen instead of a wall of chips. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarcodeFormatPicker(selected: BarcodeKind, onSelected: (BarcodeKind) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Format") },
            supportingText = { Text(selected.use) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            BarcodeKind.grouped.forEachIndexed { index, (group, kinds) ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(
                    group.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                kinds.forEach { kind ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(kind.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    kind.use,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        trailingIcon = if (kind == selected) {
                            { Icon(Icons.Default.Check, contentDescription = "Selected") }
                        } else null,
                        onClick = {
                            onSelected(kind)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun QrTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    error: Boolean = false,
    hint: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = singleLine,
        isError = error,
        supportingText = hint?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
    )
}

internal fun qrTitle(type: QrType, state: GeneratorUiState): String = when (type) {
    QrType.TEXT -> state.textContent
    QrType.URL -> state.urlContent
    QrType.WIFI -> "Wi-Fi: ${state.wifiData.ssid}"
    QrType.CONTACT -> "Contact: ${state.contactData.firstName} ${state.contactData.lastName}"
    QrType.EMAIL -> "Email: ${state.emailData.to}"
    QrType.SMS -> "SMS: ${state.smsData.number}"
    QrType.PHONE -> "Phone: ${state.phoneContent}"
    QrType.LOCATION -> "Location: ${state.locationData.latitude}, ${state.locationData.longitude}"
    QrType.EVENT -> "Event: ${state.eventData.title}"
    QrType.CRYPTO -> "Crypto Address"
    QrType.BARCODE -> "${state.barcodeFormat.label}: ${state.barcodeContent}"
}

internal fun qrFilePrefix(type: QrType): String = when (type) {
    QrType.TEXT -> "Text"
    QrType.URL -> "Link"
    QrType.WIFI -> "Wi-fi"
    QrType.CONTACT -> "Contact"
    QrType.EMAIL -> "Email"
    QrType.SMS -> "SMS"
    QrType.PHONE -> "Phone"
    QrType.LOCATION -> "Location"
    QrType.EVENT -> "Event"
    QrType.CRYPTO -> "Crypto"
    QrType.BARCODE -> "Barcode"
}

private class ComposeSink(
    val path: androidx.compose.ui.graphics.Path,
    val ox: Float, val oy: Float, val m: Float
) : PathSink {
    override fun moveTo(x: Float, y: Float) = path.moveTo(ox + x * m, oy + y * m)
    override fun lineTo(x: Float, y: Float) = path.lineTo(ox + x * m, oy + y * m)
    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        path.cubicTo(ox + x1 * m, oy + y1 * m, ox + x2 * m, oy + y2 * m, ox + x * m, oy + y * m)
    override fun close() = path.close()
}

/** One corner eye of a QR code, drawn from the same geometry the real code uses. */
@Composable
private fun EyePreview(frame: EyeFrameShape, center: EyeCenterShape, frameColor: Int, centerColor: Int) {
    androidx.compose.foundation.Canvas(Modifier.size(44.dp)) {
        val m = size.width / 7f
        val ring = androidx.compose.ui.graphics.Path().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }
        val core = androidx.compose.ui.graphics.Path()
        QrShapes.eyeFrame(ComposeSink(ring, 0f, 0f, m), frame, 0, 0, right = false, bottom = false)
        QrShapes.eyeCenter(ComposeSink(core, 0f, 0f, m), center, 0, 0, right = false, bottom = false)
        drawPath(ring, Color(frameColor))
        drawPath(core, Color(centerColor))
    }
}

/** A small sample of data modules in the given shape, so connected styles show how they join. */
@Composable
private fun ModulePreview(shape: ModuleShape, color: Int) {
    androidx.compose.foundation.Canvas(Modifier.size(44.dp)) {
        val pattern = listOf("11011", "10111", "01110", "11011", "10101")
        val has = { x: Int, y: Int -> y in pattern.indices && x in 0 until pattern[y].length && pattern[y][x] == '1' }
        val m = size.width / 5f
        val path = androidx.compose.ui.graphics.Path()
        val sink = ComposeSink(path, 0f, 0f, m)
        for (y in pattern.indices) for (x in 0 until 5) if (has(x, y)) QrShapes.module(sink, shape, x, y, has)
        drawPath(path, Color(color))
    }
}

@Composable
private fun ShapeSection(uiState: GeneratorUiState, viewModel: GeneratorViewModel) {
    val style = uiState.style
    val frameColor = style.eyeFrameColor ?: uiState.foregroundColor
    val centerColor = style.eyeCenterColor ?: uiState.foregroundColor
    // Draw the samples on the code's own background, so they look like the real code and stay
    // readable in dark mode. If the colors are too close to it (or it is see-through), use a neutral.
    val shown = listOf(uiState.foregroundColor, frameColor, centerColor)
    val codeBackground = if (style.transparentBackground) android.graphics.Color.WHITE else uiState.backgroundColor
    val tileBackground = Color(
        if (shown.all { ColorUtils.calculateContrast(it, codeBackground) >= 2.0 }) codeBackground
        else if (ColorUtils.calculateLuminance(uiState.foregroundColor) > 0.5) 0xFF202124.toInt()
        else android.graphics.Color.WHITE
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Dots", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ModuleShape.entries.toList()) { shape ->
                PreviewTile(
                    selected = style.module == shape,
                    description = "${shape.label} dots",
                    onClick = { viewModel.setModuleShape(shape) },
                    background = tileBackground
                ) { ModulePreview(shape, uiState.foregroundColor) }
            }
        }

        Text("Corner border", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(EyeFrameShape.entries.toList()) { shape ->
                PreviewTile(
                    selected = style.eyeFrame == shape,
                    description = "${shape.label} corner border",
                    onClick = { viewModel.setEyeFrame(shape) },
                    background = tileBackground
                ) { EyePreview(shape, style.eyeCenter, frameColor, centerColor) }
            }
        }
        ColorField(
            title = "Border color",
            color = frameColor,
            onColorSelected = { viewModel.setEyeFrameColor(it) }
        )

        Text("Corner center", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(EyeCenterShape.entries.toList()) { shape ->
                PreviewTile(
                    selected = style.eyeCenter == shape,
                    description = "${shape.label} corner center",
                    onClick = { viewModel.setEyeCenter(shape) },
                    background = tileBackground
                ) { EyePreview(style.eyeFrame, shape, frameColor, centerColor) }
            }
        }
        ColorField(
            title = "Center color",
            color = centerColor,
            onColorSelected = { viewModel.setEyeCenterColor(it) }
        )

        Text(
            "Fancy shapes can be harder for some scanners to read. Test your code before you print it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Linear barcodes: the text under the bars, and the printed size. The fields show the size in use;
 * a valid number applies at once, and the PDF, PNG (its dpi) and SVG all keep that size.
 */
@Composable
private fun BarcodeSizeSection(uiState: GeneratorUiState, viewModel: GeneratorViewModel) {
    val kind = uiState.barcodeFormat
    val layout = uiState.barcodeLayout
    // What the user typed; null shows the size in use (the standard one until they change it)
    var widthInput by remember(kind) { mutableStateOf<String?>(null) }
    var heightInput by remember(kind) { mutableStateOf<String?>(null) }
    fun mm(v: Float) = String.format(Locale.US, "%.1f", v)
    fun parse(text: String) = text.replace(',', '.').toFloatOrNull()
    val widthRange = 10f..400f
    val heightRange = 3f..150f
    val widthValue = widthInput?.let(::parse)
    val heightValue = heightInput?.let(::parse)
    val widthBad = widthInput != null && (widthValue == null || widthValue !in widthRange)
    val heightBad = heightInput != null && (heightValue == null || heightValue !in heightRange)

    fun apply(w: String?, h: String?) {
        val wv = w?.let(::parse)?.takeIf { it in widthRange } ?: uiState.barcodeWidthMm
        val hv = h?.let(::parse)?.takeIf { it in heightRange } ?: uiState.barcodeHeightMm
        viewModel.setBarcodeSize(wv, hv)
    }

    ToggleRow(
        title = if (kind.isRetail) "Digits under the bars" else "Text under the bars",
        checked = uiState.barcodeShowText,
        onChange = { viewModel.setBarcodeShowText(it) }
    )
    Text("Print size", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = widthInput ?: layout?.let { mm(it.widthMm) }.orEmpty(),
            onValueChange = { widthInput = it; apply(it, heightInput) },
            label = { Text("Width (mm)") },
            supportingText = { Text(if (widthBad) "10 to 400" else "Margins included") },
            isError = widthBad,
            singleLine = true,
            enabled = layout != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = heightInput ?: mm(uiState.barcodeHeightMm ?: BarcodeLayout.defaultBarHeightMm(kind)),
            onValueChange = { heightInput = it; apply(widthInput, it) },
            label = { Text("Bar height (mm)") },
            supportingText = { Text(if (heightBad) "3 to 150" else "Without the text") },
            isError = heightBad,
            singleLine = true,
            enabled = layout != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
    }
    if (layout != null) {
        val thin = layout.moduleMm < BarcodeLayout.THIN_MODULE_MM
        Text(
            if (thin) "The narrowest bars are only ${String.format(Locale.US, "%.2f", layout.moduleMm)} mm: they may not scan. Make the code wider or its content shorter."
            else "Narrowest bar ${String.format(Locale.US, "%.2f", layout.moduleMm)} mm. PDF and print use this size; PNG and SVG keep it too.",
            style = MaterialTheme.typography.bodySmall,
            color = if (thin) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Text(
            "Type the barcode's content to set its size.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (uiState.barcodeWidthMm != null || uiState.barcodeHeightMm != null) {
        TextButton(onClick = {
            widthInput = null
            heightInput = null
            viewModel.setBarcodeSize(null, null)
        }) { Text("Back to the standard size") }
    }
}

/**
 * QR codes and 2D barcodes: an optional print width. Unset, images are drawn at a fixed size and
 * PDFs fill the page; set, the PNG (its dpi), the PDF and the SVG all keep that width.
 */
@Composable
private fun QrSizeSection(uiState: GeneratorUiState, viewModel: GeneratorViewModel) {
    // What the user typed; null shows the width in use
    var input by remember { mutableStateOf<String?>(null) }
    fun mm(v: Float) = String.format(Locale.US, "%.1f", v).removeSuffix(".0")
    val range = 10f..400f
    val typed = input?.replace(',', '.')?.toFloatOrNull()
    val bad = !input.isNullOrBlank() && (typed == null || typed !in range)
    val width = uiState.qrWidthMm
    val isQr = uiState.qrType != QrType.BARCODE

    Text("Print size", style = MaterialTheme.typography.titleSmall)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        listOf(20f, 30f, 50f, 100f).forEach { preset ->
            FilterChip(
                selected = width == preset,
                onClick = { input = null; viewModel.setQrWidthMm(preset) },
                label = { Text("${mm(preset / 10f)} cm") }
            )
        }
    }
    OutlinedTextField(
        value = input ?: width?.let(::mm).orEmpty(),
        onValueChange = { text ->
            input = text
            val v = text.replace(',', '.').toFloatOrNull()
            when {
                text.isBlank() -> viewModel.setQrWidthMm(null)
                v != null && v in range -> viewModel.setQrWidthMm(v)
            }
        },
        label = { Text("Width (mm)") },
        placeholder = { Text("Not set") },
        supportingText = { Text(if (bad) "10 to 400" else "The whole image, frame included") },
        isError = bad,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    val bitmap = uiState.qrBitmap
    val dpi = uiState.imageDpi
    val readout = when {
        width == null -> "No print size: images are ${bitmap?.width ?: uiState.qrSize} px wide and PDFs fill the page. " +
            "Set a width to print the code at its real size."
        bitmap == null -> "Type the content to draw the code at this size."
        else -> buildString {
            append("Image ${bitmap.width} × ${bitmap.height} px at ${dpi?.let { Math.round(it) } ?: "?"} dpi. ")
            append("PNG, PDF and SVG keep this size.")
            // Rule of thumb: a phone reads a code from about ten times its width
            if (isQr) append(" Phones read it from up to about ${mm(width)} cm away.")
        }
    }
    Text(readout, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (width != null && width < 20f) {
        Text(
            "Codes this small need short content. Test a print before you print many.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    if (width != null) {
        TextButton(onClick = { input = null; viewModel.setQrWidthMm(null) }) { Text("No print size") }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Text under the code, such as "SCAN ME", in a band that takes the frame color. */
@Composable
private fun PhraseSection(
    phrase: String,
    font: PhraseFont,
    onPhrase: (String) -> Unit,
    onFont: (PhraseFont) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = phrase,
            onValueChange = onPhrase,
            label = { Text("Frame phrase") },
            placeholder = { Text("SCAN ME") },
            supportingText = { Text("Shown under the code. Leave empty for none.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (phrase.isNotBlank()) {
            Text("Phrase font", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PhraseFont.entries.toList()) { option ->
                    FilterChip(
                        selected = option == font,
                        onClick = { onFont(option) },
                        label = {
                            Text(
                                option.label,
                                fontFamily = FontFamily(
                                    android.graphics.Typeface.create(
                                        option.family,
                                        if (option.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
                                    )
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * Fills latitude and longitude from a copied map link or "lat, lon" text. Everything is read from the
 * text on the phone; nothing is looked up online, which is why short links cannot be followed.
 */
@Composable
private fun LocationPasteButton(onFound: (LocationData) -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = {
                val text = clipboard.getText()?.text.orEmpty()
                val found = LocationLinkParser.parse(text)
                if (found != null) {
                    onFound(found)
                    message = null
                } else {
                    message = when {
                        text.isBlank() -> "Nothing copied yet. Copy a map link or coordinates first."
                        LocationLinkParser.isShortLink(text) ->
                            "This is a short link, and Pure-QR works offline so it cannot follow it. " +
                                "Open it in your browser, then copy the full link or the coordinates and paste again."
                        else -> "No coordinates found in the copied text."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Paste location link")
        }
        Text(
            message ?: "Copy a link from Google Maps, WhatsApp, Apple Maps or OpenStreetMap, then paste it here. " +
                "The coordinates are read on your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
