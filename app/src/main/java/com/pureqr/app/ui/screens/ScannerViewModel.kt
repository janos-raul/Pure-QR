package com.pureqr.app.ui.screens

import android.util.Size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.pureqr.app.ui.screens.SecurityUtils.calculateRisk

class ScannerViewModel : ViewModel() {
    var selectedTab by mutableIntStateOf(0)
        private set

    var lastScannedBarcode by mutableStateOf<Barcode?>(null)
        private set

    var detectedBarcodes by mutableStateOf<List<Barcode>>(emptyList())
        private set

    var imageSize by mutableStateOf<Size?>(null)
        private set

    var scanSucceeded by mutableStateOf(false)
        private set

    var isFlashOn by mutableStateOf(false)
        private set

    private var highRiskSeen = setOf<String>()

    fun onTabSelected(index: Int) {
        selectedTab = index
    }

    fun onBarcodesDetected(barcodes: List<Barcode>, size: Size) {
        detectedBarcodes = barcodes.take(10)
        imageSize = size
        
        if (barcodes.isNotEmpty() && !scanSucceeded && lastScannedBarcode == null) {
            lastScannedBarcode = barcodes[0]
        }
    }

    fun onBarcodeSelected(barcode: Barcode) {
        lastScannedBarcode = barcode
    }

    fun toggleFlash() {
        isFlashOn = !isFlashOn
    }

    fun markScanSucceeded() {
        scanSucceeded = true
    }

    fun resetScan() {
        scanSucceeded = false
        lastScannedBarcode = null
    }

    fun getNewHighRiskBarcodes(): List<Barcode> {
        val newHighRisk = detectedBarcodes.filter {
            val rawValue = it.rawValue ?: ""
            calculateRisk(rawValue) == RiskLevel.HIGH && rawValue !in highRiskSeen
        }
        if (newHighRisk.isNotEmpty()) {
            highRiskSeen = highRiskSeen + newHighRisk.mapNotNull { it.rawValue }
        }
        return newHighRisk
    }
}
