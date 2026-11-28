package com.pureqr.app.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Size
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.pureqr.app.util.BarcodeParser
import com.pureqr.app.util.QrActions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import kotlinx.coroutines.launch

@ExperimentalGetImage
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel = viewModel(),
    analysisSize: Size = Size(1280, 720),
    onCodeScanned: (Barcode) -> Unit,
    onBack: () -> Unit,
    onWifiConnect: (String) -> Unit = {},
    onSaveContact: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    // Resource Management
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            scanner.close()
        }
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var manualZoom by remember { mutableFloatStateOf(0f) }
    var isManualZoom by remember { mutableStateOf(false) }
    var showZoomLabel by remember { mutableStateOf(false) }
    var zoomJob by remember { mutableStateOf<Job?>(null) }

    // Zoom smoothly to [target] (0..1), show the zoom label for a few seconds, then hand control
    // back to auto-zoom. A new request replaces the previous one so its timer cannot reset us early.
    val zoomTo: (Float) -> Unit = zoomTo@{ target ->
        isManualZoom = true
        manualZoom = target
        showZoomLabel = true
        val cam = camera ?: return@zoomTo
        val currentZoom = cam.cameraInfo.zoomState.value?.linearZoom ?: 0f
        zoomJob?.cancel()
        zoomJob = coroutineScope.launch {
            val steps = 15
            val stepDelay = 200L / steps
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                cam.cameraControl.setLinearZoom((currentZoom + (target - currentZoom) * eased).coerceIn(0f, 1f))
                delay(stepDelay)
            }
            delay(4000)
            isManualZoom = false
            showZoomLabel = false
            manualZoom = 0f
        }
    }

    // Step the zoom up or down from where the camera really is, so + and - always do what they say
    // (auto-zoom may have moved the camera since the last manual change).
    val zoomBy: (Float) -> Unit = { delta ->
        val actual = camera?.cameraInfo?.zoomState?.value?.linearZoom ?: manualZoom
        val from = if (zoomJob?.isActive == true) manualZoom else actual
        zoomTo((from + delta).coerceIn(0f, 1f))
    }

    // Permission Handling
    var hasCameraPermission by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted -> hasCameraPermission = isGranted }

    LaunchedEffect(Unit) {
        launcher.launch(Manifest.permission.CAMERA)
    }

    // Decode a code from a picture (screenshot, photo). The photo picker needs no storage permission
    // and the image never leaves the device.
    var imagePickerOpen by remember { mutableStateOf(false) } // ignore extra taps while it is opening
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        imagePickerOpen = false
        if (uri != null) {
            try {
                scanner.process(InputImage.fromFilePath(context, uri))
                    .addOnSuccessListener { barcodes ->
                        if (barcodes.isEmpty()) {
                            Toast.makeText(context, "No QR code or barcode found in this image", Toast.LENGTH_LONG).show()
                        } else {
                            viewModel.onBarcodeSelected(barcodes[0])
                            viewModel.onTabSelected(1)
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Could not read this image", Toast.LENGTH_LONG).show()
                    }
            } catch (_: Exception) {
                Toast.makeText(context, "Could not read this image", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Confirm a detected code with a short tap
    LaunchedEffect(viewModel.lastScannedBarcode?.rawValue) {
        if (viewModel.lastScannedBarcode != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Vibration Logic
    val vibrator = rememberVibrator(context)
    LaunchedEffect(viewModel.detectedBarcodes) {
        val newHighRisk = viewModel.getNewHighRiskBarcodes()
        if (newHighRisk.isNotEmpty()) {
            vibrator.vibrateRisk()
        }
    }

    var lastTargetZoom by remember { mutableFloatStateOf(-1f) }

    LaunchedEffect(viewModel.detectedBarcodes, viewModel.imageSize) {
        if (isManualZoom) return@LaunchedEffect
        val cam = camera ?: return@LaunchedEffect
        val imgSize = viewModel.imageSize ?: return@LaunchedEffect
        val barcodes = viewModel.detectedBarcodes

        delay(80)

        val targetZoom = if (barcodes.isEmpty()) {
            0f
        } else {
            val box = barcodes.maxByOrNull {
                (it.boundingBox?.width() ?: 0) * (it.boundingBox?.height() ?: 0)
            }?.boundingBox

            if (box == null) 0f
            else {
                val imageArea = imgSize.width * imgSize.height
                val ratio = (box.width() * box.height()).toFloat() / imageArea.toFloat()
                when {
                    ratio < 0.005f -> 0.6f
                    ratio < 0.01f  -> 0.4f
                    ratio < 0.03f  -> 0.2f
                    else           -> 0f
                }
            }
        }

        if (kotlin.math.abs(targetZoom - lastTargetZoom) < 0.05f) return@LaunchedEffect
        lastTargetZoom = targetZoom

        val currentZoom = cam.cameraInfo.zoomState.value?.linearZoom ?: 0f
        val steps = 20
        val stepDelay = 300L / steps

        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            val zoom = currentZoom + (targetZoom - currentZoom) * eased
            cam.cameraControl.setLinearZoom(zoom.coerceIn(0f, 1f))
            delay(stepDelay)
        }
    }

    Scaffold(
        topBar = {
            ScannerTopBar(
                selectedTab = viewModel.selectedTab,
                hasCameraPermission = hasCameraPermission,
                isFlashOn = viewModel.isFlashOn,
                onBack = onBack,
                onToggleFlash = { viewModel.toggleFlash() },
                onPickImage = {
                    if (!imagePickerOpen) {
                        imagePickerOpen = true
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
            )
        },
        bottomBar = {
            ScannerBottomBar(
                selectedTab = viewModel.selectedTab,
                onTabSelected = { viewModel.onTabSelected(it) }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (hasCameraPermission) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    lifecycleOwner = lifecycleOwner,
                    cameraExecutor = cameraExecutor,
                    scanner = scanner,
                    isFlashOn = viewModel.isFlashOn,
                    scanSucceeded = viewModel.scanSucceeded,
                    analysisSize = analysisSize,
                    onCameraReady = { camera = it },
                    currentZoomRatio = manualZoom,
                    showZoomLabel = showZoomLabel,
                    onBarcodesDetected = { barcodes, size ->
                        viewModel.onBarcodesDetected(barcodes, size)
                    }
                )

                if (viewModel.selectedTab == 0) {
                    ScannerOverlay(
                        detectedBarcodes = viewModel.detectedBarcodes,
                        imageSize = viewModel.imageSize,
                        selectedBarcode = viewModel.lastScannedBarcode,
                        onBarcodeSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.onBarcodeSelected(it)
                        },
                        onTapThrough = { zoomBy(0.2f) }
                    )

                    viewModel.lastScannedBarcode?.let { barcode ->
                        BarcodeActionCard(
                            barcode = barcode,
                            onInspect = { viewModel.onTabSelected(1) },
                            onUse = {
                                viewModel.markScanSucceeded()
                                onCodeScanned(barcode)
                            }
                        )
                    } ?: ScannerInstructions()

                    ZoomButtons(
                        onZoomIn = { zoomBy(0.2f) },
                        onZoomOut = { zoomBy(-0.2f) },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                } else {
                    InspectorView(
                        lastScannedBarcode = viewModel.lastScannedBarcode,
                        onUse = {
                            viewModel.lastScannedBarcode?.let {
                                viewModel.markScanSucceeded()
                                onCodeScanned(it)
                            }
                        },
                        onGoBack = { viewModel.onTabSelected(0) },
                        onWifiConnect = onWifiConnect,
                        onSaveContact = onSaveContact
                    )
                }
            } else {
                PermissionRequiredView()
            }
        }
    }
}

@Composable
fun rememberVibrator(context: Context): VibratorHelper {
    return remember(context) { VibratorHelper(context) }
}

class VibratorHelper(context: Context) {
    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    fun vibrateRisk() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 150, 100, 150), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 150, 100, 150), -1)
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    cameraExecutor: ExecutorService,
    scanner: BarcodeScanner,
    isFlashOn: Boolean,
    scanSucceeded: Boolean,
    analysisSize: Size = Size(1280, 720),
    onBarcodesDetected: (List<Barcode>, Size) -> Unit,
    onCameraReady: (Camera) -> Unit = {},
    currentZoomRatio: Float = 0f,
    showZoomLabel: Boolean = false
) {
    val context = LocalContext.current
    var localCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(isFlashOn, localCamera) {
        localCamera?.cameraControl?.enableTorch(isFlashOn)
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            modifier = Modifier
                .fillMaxSize(),

            update = { previewView ->
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                analysisSize,
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setResolutionSelector(resolutionSelector)
                        .build()

                    imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        processImageProxy(imageProxy, scanner, scanSucceeded, onBarcodesDetected)
                    }

                    try {
                        cameraProvider.unbindAll()
                        val cam = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageAnalysis
                        )
                        localCamera = cam
                        val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
                        val point = factory.createPoint(0.5f, 0.5f)
                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                            .setAutoCancelDuration(2, java.util.concurrent.TimeUnit.SECONDS)
                            .build()
                        cam.cameraControl.startFocusAndMetering(action)
                        onCameraReady(cam)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        )

        // Zoom label
        AnimatedVisibility(
            visible = showZoomLabel,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
        ) {
            val zoomInfo = localCamera?.cameraInfo?.zoomState?.value
            val minRatio = zoomInfo?.minZoomRatio ?: 1f
            val maxRatio = zoomInfo?.maxZoomRatio ?: 4f
            val currentRatio = minRatio + (maxRatio - minRatio) * currentZoomRatio
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = "%.1f×".format(currentRatio),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@ExperimentalGetImage
private fun processImageProxy(
    imageProxy: ImageProxy,
    scanner: BarcodeScanner,
    scanSucceeded: Boolean,
    onBarcodesDetected: (List<Barcode>, Size) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage != null && !scanSucceeded) {
        val rotation = imageProxy.imageInfo.rotationDegrees
        val image = InputImage.fromMediaImage(mediaImage, rotation)
        
        val size = if (rotation == 90 || rotation == 270) {
            Size(imageProxy.height, imageProxy.width)
        } else {
            Size(imageProxy.width, imageProxy.height)
        }

        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                onBarcodesDetected(barcodes, size)
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } else {
        imageProxy.close()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerTopBar(
    selectedTab: Int,
    hasCameraPermission: Boolean,
    isFlashOn: Boolean,
    onBack: () -> Unit,
    onToggleFlash: () -> Unit,
    onPickImage: () -> Unit = {}
) {
    TopAppBar(
        title = { Text(if (selectedTab == 0) "Scan QR / Barcode" else "Payload Inspector") },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            if (selectedTab == 0) {
                IconButton(onClick = onPickImage) {
                    Icon(Icons.Filled.Image, contentDescription = "Scan from image")
                }
            }
            if (selectedTab == 0 && hasCameraPermission) {
                IconButton(onClick = onToggleFlash) {
                    Icon(
                        if (isFlashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Toggle Flashlight"
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Black.copy(alpha = 0.7f),
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White
        )
    )
}

@Composable
fun ScannerBottomBar(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = Color.Black.copy(alpha = 0.7f),
        contentColor = Color.White
    ) {
        val items = listOf(
            Triple(0, Icons.Default.QrCodeScanner, "Scanner"),
            Triple(1, Icons.Default.Code, "Inspector")
        )
        items.forEach { (index, icon, label) ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onTabSelected(index) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = Color.Gray,
                    unselectedTextColor = Color.Gray,
                    indicatorColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
fun BarcodeActionCard(
    barcode: Barcode,
    onInspect: () -> Unit,
    onUse: () -> Unit
) {
    val risk = SecurityUtils.calculateRisk(barcode.rawValue ?: "")
    val isMalicious = risk == RiskLevel.HIGH
    val isCaution = risk == RiskLevel.MEDIUM

    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
                .padding(16.dp)
        ) {
            Surface(
                color = when {
                    isMalicious -> Color.Red.copy(alpha = 0.9f)
                    isCaution -> Color(0xFFF57C00).copy(alpha = 0.95f)
                    else -> Color(0xFF4CAF50).copy(alpha = 0.9f)
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isMalicious || isCaution) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isMalicious -> "MALICIOUS PAYLOAD"
                            isCaution -> "USE CAUTION"
                            else -> "SAFE PAYLOAD"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onInspect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect")
                }

                Button(
                    onClick = onUse,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            isMalicious -> Color(0xFFD32F2F)
                            isCaution -> Color(0xFFF57C00)
                            else -> Color(0xFF2E7D32)
                        },
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text(if (isMalicious) "Use Anyway" else "Use Code")
                }
            }
        }
    }
}

/**
 * Zoom buttons on the right edge, outside the scan frame. Half transparent so they stay out of the
 * way but can still be found. They must be drawn above [ScannerOverlay], which covers the screen
 * and would otherwise take every tap for itself.
 */
@Composable
fun ZoomButtons(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalIconButton(
            onClick = onZoomIn,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.4f),
                contentColor = Color.White.copy(alpha = 0.85f)
            )
        ) {
            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
        }
        FilledTonalIconButton(
            onClick = onZoomOut,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.4f),
                contentColor = Color.White.copy(alpha = 0.85f)
            )
        ) {
            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
        }
    }
}

@Composable
fun ScannerInstructions() {
    Box(
        modifier = Modifier.fillMaxSize().padding(bottom = 80.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                "Point your camera at a QR / Barcode",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Tap the screen or use + to zoom in",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun InspectorView(
    lastScannedBarcode: Barcode?,
    onUse: () -> Unit,
    onGoBack: () -> Unit,
    onWifiConnect: (String) -> Unit,
    onSaveContact: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PayloadInspector(
            rawValue = lastScannedBarcode?.rawValue,
            onUse = onUse,
            onGoBack = onGoBack,
            onWifiConnect = onWifiConnect,
            onSaveContact = onSaveContact
        )
    }
}

@Composable
fun PermissionRequiredView() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Camera permission required")
    }
}

@Composable
fun PayloadInspector(
    rawValue: String?,
    onUse: () -> Unit,
    onGoBack: () -> Unit,
    onWifiConnect: (String) -> Unit = {},
    onSaveContact: (String) -> Unit = {}
) {
    if (rawValue == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No code scanned yet", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onGoBack) {
                    Text("Return to Scanner")
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                SecurityScoreBadge(rawValue)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Raw Content",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = rawValue,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                    )
                }
                Spacer(Modifier.height(24.dp))
                SecurityAnalysisSection(
                    rawValue = rawValue,
                    onWifiConnect = onWifiConnect,
                    onSaveContact = onSaveContact
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onGoBack,
                    modifier = Modifier.weight(1f).shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text("Go Back")
                }
                Button(
                    onClick = onUse,
                    modifier = Modifier.weight(1f).shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Use Code")
                }
            }
        }
    }
}

@Composable
fun SecurityScoreBadge(rawValue: String) {
    val risk = SecurityUtils.calculateRisk(rawValue)
    
    Surface(
        color = risk.color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, risk.color.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when(risk) {
                    RiskLevel.HIGH -> Icons.Default.Warning
                    RiskLevel.MEDIUM -> Icons.Default.Security
                    RiskLevel.LOW -> Icons.Default.CheckCircle
                    RiskLevel.INFO -> Icons.Default.Info
                },
                contentDescription = null,
                tint = risk.color
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = risk.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = risk.color,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = SecurityUtils.getRiskDescription(risk),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SecurityAnalysisSection(
    rawValue: String,
    onWifiConnect: (String) -> Unit = {},
    onSaveContact: (String) -> Unit = {}
) {
    val findings = SecurityUtils.analyzePayload(rawValue)
    
    Text(
        "Payload Analysis",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(8.dp))
    
    if (findings.isEmpty()) {
        ListItem(
            leadingContent = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF81C784)) }
        ) {
            Text("No suspicious patterns detected")
        }
    } else {
        findings.forEach { finding ->
            ListItem(
                supportingContent = { Text(finding.description) },
                leadingContent = { Icon(finding.icon, contentDescription = null, tint = finding.risk.color) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                Text(finding.title)
            }
        }
    }

    if (rawValue.startsWith("WIFI:", ignoreCase = true)) {
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { onWifiConnect(rawValue) },
            modifier = Modifier.fillMaxWidth().shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Icon(Icons.Default.Wifi, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Connect to Network")
        }
    } else if (rawValue.startsWith("BEGIN:VCARD", ignoreCase = true)) {
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { onSaveContact(rawValue) },
            modifier = Modifier.fillMaxWidth().shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Icon(Icons.Default.Person, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save Contact")
        }
    } else {
        val parsed = remember(rawValue) { BarcodeParser.parseContent(rawValue) }
        val actionLabel = parsed?.let { QrActions.label(it.first) }
        if (parsed != null && actionLabel != null) {
            val context = LocalContext.current
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { QrActions.launch(context, parsed.first, parsed.second) },
                modifier = Modifier.fillMaxWidth().shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ScannerOverlay(
    detectedBarcodes: List<Barcode>,
    imageSize: Size?,
    selectedBarcode: Barcode?,
    onBarcodeSelected: (Barcode) -> Unit,
    onTapThrough: (Offset) -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scanning")
    val linePosition by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "linePosition"
    )

    val currentBarcodes by rememberUpdatedState(detectedBarcodes)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(imageSize) {
                detectTapGestures { offset ->
                    imageSize?.let { imgSize ->
                        val scale = maxOf(size.width / imgSize.width.toFloat(), size.height / imgSize.height.toFloat())
                        val offsetX = (size.width - imgSize.width * scale) / 2f
                        val offsetY = (size.height - imgSize.height * scale) / 2f

                        val tappedBarcode = currentBarcodes.find { barcode ->
                            barcode.boundingBox?.let { box ->
                                val left = box.left * scale + offsetX
                                val top = box.top * scale + offsetY
                                val right = box.right * scale + offsetX
                                val bottom = box.bottom * scale + offsetY
                                val pad = 50f
                                offset.x in (left - pad)..(right + pad) && offset.y in (top - pad)..(bottom + pad)
                            } ?: false
                        }

                        if (tappedBarcode != null) {
                            onBarcodeSelected(tappedBarcode)
                        } else {
                            // No barcode tapped — forward to zoom
                            onTapThrough(offset)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawDimmedOverlay()
            drawScanningLine(linePosition)

            imageSize?.let { imgSize ->
                val scale = maxOf(size.width / imgSize.width.toFloat(), size.height / imgSize.height.toFloat())
                val offsetX = (size.width - imgSize.width * scale) / 2f
                val offsetY = (size.height - imgSize.height * scale) / 2f

                detectedBarcodes.forEach { barcode ->
                    drawBarcodeHighlight(barcode, scale, offsetX, offsetY, selectedBarcode)
                }
            }
        }
    }
}

private fun DrawScope.drawDimmedOverlay() {
    val width = size.width
    val height = size.height
    val overlaySize = width * 0.7f
    val left = (width - overlaySize) / 2
    val top = (height - overlaySize) / 2
    
    val rect = Rect(left, top, left + overlaySize, top + overlaySize)
    val roundRect = RoundRect(rect, CornerRadius(24.dp.toPx()))
    
    val path = Path().apply {
        addRect(Rect(0f, 0f, width, height))
        addRoundRect(roundRect)
        fillType = PathFillType.EvenOdd
    }
    drawPath(path, Color.Black.copy(alpha = 0.5f))

    // Corner brackets for a cleaner viewfinder
    val bracket = 36.dp.toPx()
    val stroke = 4.dp.toPx()
    val r = 24.dp.toPx()
    fun corner(cx: Float, cy: Float, dx: Float, dy: Float) {
        val bracketPath = Path().apply {
            moveTo(cx, cy + dy * bracket)
            lineTo(cx, cy + dy * r)
            quadraticTo(cx, cy, cx + dx * r, cy)
            lineTo(cx + dx * bracket, cy)
        }
        drawPath(bracketPath, Color.White, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
    corner(left, top, 1f, 1f)
    corner(left + overlaySize, top, -1f, 1f)
    corner(left, top + overlaySize, 1f, -1f)
    corner(left + overlaySize, top + overlaySize, -1f, -1f)
}

private fun DrawScope.drawScanningLine(position: Float) {
    val width = size.width
    val height = size.height
    val overlaySize = width * 0.7f
    val left = (width - overlaySize) / 2
    val top = (height - overlaySize) / 2
    val primaryColor = Color(0xFFA8C7FF)
    
    val lineY = top + (overlaySize * position)
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, primaryColor, Color.Transparent)
        ),
        start = Offset(left + 8.dp.toPx(), lineY),
        end = Offset(left + overlaySize - 8.dp.toPx(), lineY),
        strokeWidth = 3.dp.toPx()
    )
}

private fun DrawScope.drawBarcodeHighlight(
    barcode: Barcode,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    selectedBarcode: Barcode?
) {
    barcode.boundingBox?.let { box ->
        val rawValue = barcode.rawValue ?: ""
        val risk = SecurityUtils.calculateRisk(rawValue)
        val isSelected = selectedBarcode != null && rawValue == selectedBarcode.rawValue
        
        val leftF = box.left * scale + offsetX
        val topF = box.top * scale + offsetY
        val rightF = box.right * scale + offsetX

        val rectColor = if (isSelected) {
            when (risk) {
                RiskLevel.HIGH -> Color.Red
                RiskLevel.MEDIUM -> Color(0xFFF57C00)
                else -> Color.Green
            }
        } else {
            if (risk == RiskLevel.HIGH) Color.Red.copy(alpha = 0.99f) else Color.Blue.copy(alpha = 0.98f)
        }

        val strokeWidth = if (isSelected) 6.dp.toPx() else 2.dp.toPx()

        drawRoundRect(
            color = rectColor,
            topLeft = Offset(leftF, topF),
            size = androidx.compose.ui.geometry.Size(rightF - leftF, (box.bottom * scale + offsetY) - topF),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )
        
        if (isSelected) {
            drawSelectionLabel(leftF, topF, rightF, risk)
        } else if (risk == RiskLevel.HIGH) {
            drawCircle(
                color = Color.Red.copy(alpha = 0.6f),
                radius = 8.dp.toPx(),
                center = Offset(leftF, topF)
            )
        }
    }
}

private fun DrawScope.drawSelectionLabel(
    leftF: Float, topF: Float, rightF: Float,
    risk: RiskLevel
) {
    val themeColor = when (risk) {
        RiskLevel.HIGH -> Color.Red
        RiskLevel.MEDIUM -> Color(0xFFF57C00)
        else -> Color.Green
    }
    val label = when (risk) {
        RiskLevel.HIGH -> "RISKY !"
        RiskLevel.MEDIUM -> "CAUTION"
        else -> "SAFE"
    }
    val centerX = leftF + (rightF - leftF) / 2f

    val textPaint = Paint().apply {
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    val textWidth = textPaint.measureText(label)
    val fontMetrics = textPaint.fontMetrics
    val textHeight = fontMetrics.descent - fontMetrics.ascent

    val paddingH = 12.dp.toPx()
    val paddingV = 6.dp.toPx()
    val boxWidth = textWidth + paddingH * 2
    val boxHeight = textHeight + paddingV * 2

    val boxTop = topF - 36.dp.toPx() - boxHeight
    val boxRect = Rect(centerX - boxWidth / 2f, boxTop, centerX + boxWidth / 2f, boxTop + boxHeight)

    drawRoundRect(
        color = themeColor,
        topLeft = Offset(boxRect.left, boxRect.top),
        size = androidx.compose.ui.geometry.Size(boxRect.width, boxRect.height),
        cornerRadius = CornerRadius(8.dp.toPx())
    )

    val arrowPath = Path().apply {
        moveTo(centerX, topF - 8.dp.toPx())
        lineTo(centerX - 10.dp.toPx(), boxTop + boxHeight)
        lineTo(centerX + 10.dp.toPx(), boxTop + boxHeight)
        close()
    }
    drawPath(arrowPath, themeColor)

    drawContext.canvas.nativeCanvas.apply {
        textPaint.color = android.graphics.Color.WHITE
        drawText(label, centerX, boxTop + paddingV - fontMetrics.ascent, textPaint)
    }
}
