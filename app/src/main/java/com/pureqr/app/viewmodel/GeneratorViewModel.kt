package com.pureqr.app.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pureqr.app.model.BarcodeData
import com.pureqr.app.model.BarcodeKind
import com.pureqr.app.model.BarcodeShape
import com.pureqr.app.util.BarcodeLayout
import com.pureqr.app.model.ContactData
import com.pureqr.app.model.EmailData
import com.pureqr.app.model.EventData
import com.pureqr.app.model.LocationData
import com.pureqr.app.model.SmsData
import com.pureqr.app.model.HistoryItem
import java.util.UUID
//import com.pureqr.app.model.QrColor
import com.pureqr.app.model.QrFrame
import com.pureqr.app.model.QrType
import com.pureqr.app.model.WifiData
import com.pureqr.app.util.ImageLoader
import com.pureqr.app.util.LogoPreset
import com.pureqr.app.util.QrGenerator
import com.pureqr.app.util.QrSvg
import com.pureqr.app.model.QrStyle
import com.pureqr.app.model.PhraseFont
import com.pureqr.app.model.ModuleShape
import com.pureqr.app.model.EyeFrameShape
import com.pureqr.app.model.EyeCenterShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which logo sits in the middle of the code. */
sealed interface LogoChoice {
    /** The default of the code type (Wi-Fi, Contact and Crypto have one); nothing for other types. */
    data object Auto : LogoChoice
    data object None : LogoChoice
    data class Preset(val preset: LogoPreset) : LogoChoice
    /** The image the user picked, kept in [GeneratorUiState.logoBitmap]. */
    data object Custom : LogoChoice
}

data class GeneratorUiState(
    val qrType: QrType = QrType.TEXT,
    val textContent: String = "",
    val urlContent: String = "",
    val wifiData: WifiData = WifiData(),
    val contactData: ContactData = ContactData(),
    val emailData: EmailData = EmailData(),
    val smsData: SmsData = SmsData(),
    val phoneContent: String = "",
    val locationData: LocationData = LocationData(),
    val eventData: EventData = EventData(),
    val cryptoContent: String = "",
    val barcodeContent: String = "",
    val barcodeFormat: BarcodeKind = BarcodeKind.CODE_128,
    /** Linear barcodes: the digits or text under the bars. */
    val barcodeShowText: Boolean = true,
    /** Linear barcodes: printed width (quiet zones included) and bar height; null = standard size. */
    val barcodeWidthMm: Float? = null,
    val barcodeHeightMm: Float? = null,
    /** The drawn linear barcode's geometry (its real size). */
    val barcodeLayout: BarcodeLayout? = null,
    /** QR codes and 2D barcodes: printed width of the whole image, frame included; null = no print size. */
    val qrWidthMm: Float? = null,
    /** Resolution of [qrBitmap] that prints it at its size; null when no size is set (PDFs fill the page). */
    val imageDpi: Float? = null,
    val qrBitmap: Bitmap? = null,
    val logoBitmap: Bitmap? = null,
    val logoChoice: LogoChoice = LogoChoice.Auto,
    val logoColor: Int? = null, // null keeps each ready-made logo in its own color
    val qrSize: Int = 1024,
    val foregroundColor: Int = Color.BLACK,
    val backgroundColor: Int = Color.WHITE,
    val frameType: QrFrame = QrFrame.ROUNDED,
    val frameColor: Int = Color.BLACK,
    val style: QrStyle = QrStyle(),
    val framePhrase: String = "",
    val phraseFont: PhraseFont = PhraseFont.SANS,
    val isGenerating: Boolean = false,
    val scannedUrls: List<String> = emptyList()
)

class GeneratorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    var onSaveToHistory: ((HistoryItem) -> Unit)? = null
    private var historySaveJob: Job? = null

    /**
     * The drawing in progress. A new one cancels it: two quick changes (a color preset sets the
     * foreground and then the background) would otherwise race, and the older picture could land last.
     */
    private var generateJob: Job? = null

    /** A cancelled drawing still owes a history save: the one that replaces it makes it. */
    private var historyPending = false

    /**
     * The History entry of the code being edited. Every save while typing replaces this one entry,
     * so a pause halfway (a title typed, the date not yet) leaves no partial copies behind. A new
     * entry starts with a new screen, an emptied form, or after the code is saved, shared or printed.
     */
    private var historyEntryId: String? = null

    /** The entry waiting out the debounce, so it can be written at once when the code is exported. */
    private var pendingHistoryItem: HistoryItem? = null

    fun setQrType(type: QrType) {
        _uiState.update { it.copy(qrType = type) }
        // Only opening the screen: content the user did not type must not be saved again
        generateQr(skipHistory = true)
    }

    /**
     * Opening a screen from the home screen starts a new code: empty fields and the default style.
     * Nothing typed or styled for another code carries over (a gradient or shape picked for one
     * code would otherwise turn up, unasked, on the next).
     */
    fun startNew(type: QrType) {
        startNewHistoryEntry()
        _uiState.update { fresh(it, type) }
        generateQr(skipHistory = true)
    }

    private fun fresh(old: GeneratorUiState, type: QrType) = GeneratorUiState(
        qrType = type,
        qrSize = old.qrSize, // the image size, not part of the look
        qrWidthMm = old.qrWidthMm // the print size suits the next code too
    )

    fun loadScannedData(type: QrType, data: Any, saveToHistory: Boolean = false) {
        startNewHistoryEntry()
        _uiState.update { old ->
            val state = fresh(old, type)
            val newState = when (type) {
                QrType.TEXT -> state.copy(qrType = type, textContent = data as String)
                QrType.URL -> state.copy(qrType = type, urlContent = data as String)
                QrType.WIFI -> state.copy(qrType = type, wifiData = data as WifiData)
                QrType.CONTACT -> state.copy(qrType = type, contactData = data as ContactData)
                QrType.EMAIL -> state.copy(qrType = type, emailData = data as EmailData)
                QrType.SMS -> state.copy(qrType = type, smsData = data as SmsData)
                QrType.PHONE -> state.copy(qrType = type, phoneContent = data as String)
                QrType.LOCATION -> state.copy(qrType = type, locationData = data as LocationData)
                QrType.EVENT -> state.copy(qrType = type, eventData = data as EventData)
                QrType.CRYPTO -> state.copy(qrType = type, cryptoContent = data as String)
                QrType.BARCODE -> {
                    val barcode = data as? BarcodeData ?: BarcodeData(data as String)
                    state.copy(qrType = type, barcodeContent = barcode.content, barcodeFormat = barcode.kind)
                }
            }
            
            // Extract URLs from the data if it's text-based
            val urls = extractUrls(data)
            newState.copy(scannedUrls = urls)
        }
        generateQr(skipHistory = !saveToHistory)
    }

    private fun extractUrls(data: Any): List<String> {
        val text = when (data) {
            is String -> data
            is ContactData -> data.website
            else -> ""
        }
        
        if (text.isBlank()) return emptyList()
        
        val urlRegex = "(https?://[\\w-]+(\\.[\\w-]+)+(/[\\w- ./?%&=]*)?)".toRegex(RegexOption.IGNORE_CASE)
        return urlRegex.findAll(text).map { it.value }.toList().distinct()
    }

    fun updateText(content: String) {
        val urls = extractUrls(content)
        _uiState.update { it.copy(textContent = content, scannedUrls = urls) }
        generateQr()
    }

    fun updateUrl(content: String) {
        val urls = extractUrls(content)
        _uiState.update { it.copy(urlContent = content, scannedUrls = urls) }
        generateQr()
    }

    fun updateWifi(data: WifiData) {
        _uiState.update { it.copy(wifiData = data, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updateContact(data: ContactData) {
        val urls = extractUrls(data)
        _uiState.update { it.copy(contactData = data, scannedUrls = urls) }
        generateQr()
    }

    fun updateEmail(data: EmailData) {
        _uiState.update { it.copy(emailData = data, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updateSms(data: SmsData) {
        _uiState.update { it.copy(smsData = data, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updatePhone(content: String) {
        _uiState.update { it.copy(phoneContent = content, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updateLocation(data: LocationData) {
        _uiState.update { it.copy(locationData = data, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updateEvent(data: EventData) {
        _uiState.update { it.copy(eventData = data, scannedUrls = emptyList()) }
        generateQr()
    }

    fun updateCrypto(content: String) {
        val urls = extractUrls(content)
        _uiState.update { it.copy(cryptoContent = content, scannedUrls = urls) }
        generateQr()
    }

    fun updateBarcode(content: String) {
        val clean = _uiState.value.barcodeFormat.sanitize(content)
        val urls = extractUrls(clean)
        _uiState.update { it.copy(barcodeContent = clean, scannedUrls = urls) }
        generateQr()
    }

    fun setBarcodeFormat(kind: BarcodeKind) {
        // Another format has another number of bars: its own standard size fits it best
        _uiState.update {
            it.copy(
                barcodeFormat = kind,
                barcodeContent = kind.sanitize(it.barcodeContent),
                barcodeWidthMm = null,
                barcodeHeightMm = null
            )
        }
        generateQr()
    }

    fun setBarcodeShowText(show: Boolean) {
        _uiState.update { it.copy(barcodeShowText = show) }
        generateQr()
    }

    /** Printed size of a linear barcode; null for either goes back to the standard size. */
    fun setBarcodeSize(widthMm: Float?, heightMm: Float?) {
        _uiState.update { it.copy(barcodeWidthMm = widthMm, barcodeHeightMm = heightMm) }
        generateQr()
    }

    private var appContext: Context? = null
    private val presetBitmaps = mutableMapOf<Pair<LogoPreset, Int?>, Bitmap>()

    /** Needed to draw the ready-made logos. Safe to call on every screen start. */
    fun attachContext(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    fun setLogo(context: Context, uri: Uri) {
        viewModelScope.launch {
            val logo = withContext(Dispatchers.IO) { ImageLoader.loadScaled(context, uri, 256) }
            if (logo != null) {
                _uiState.update { it.copy(logoBitmap = logo, logoChoice = LogoChoice.Custom) }
                generateQr(skipHistory = true)
            }
        }
    }

    /** Color of the ready-made logos; null puts each one back to its own color. */
    fun setLogoColor(color: Int?) {
        _uiState.update { it.copy(logoColor = color) }
        generateQr(skipHistory = true)
    }

    fun selectLogo(choice: LogoChoice) {
        _uiState.update { it.copy(logoChoice = choice) }
        generateQr(skipHistory = true)
    }

    private fun presetBitmap(preset: LogoPreset, color: Int?): Bitmap? {
        val context = appContext ?: return null
        return presetBitmaps.getOrPut(preset to color) { preset.render(context, colorOverride = color) }
    }

    /** The logo that is actually drawn for the current state. */
    private fun effectiveLogo(state: GeneratorUiState): Bitmap? {
        if (state.qrType == QrType.BARCODE) return null
        return when (val choice = state.logoChoice) {
            LogoChoice.Auto -> LogoPreset.defaultFor(state.qrType)?.let { presetBitmap(it, state.logoColor) }
            LogoChoice.None -> null
            is LogoChoice.Preset -> presetBitmap(choice.preset, state.logoColor)
            LogoChoice.Custom -> state.logoBitmap
        }
    }

    /** Print width in mm of QR codes and 2D barcodes; null removes the print size. */
    fun setQrWidthMm(widthMm: Float?) {
        _uiState.update { it.copy(qrWidthMm = widthMm) }
        generateQr(skipHistory = true)
    }

    fun updateQrSize(size: Int) {
        _uiState.update { it.copy(qrSize = size) }
        generateQr()
    }

    fun updateForegroundColor(color: Int) {
        _uiState.update { it.copy(foregroundColor = color) }
        generateQr()
    }

    fun updateBackgroundColor(color: Int) {
        _uiState.update { it.copy(backgroundColor = color) }
        generateQr()
    }

    fun updateFrameType(frame: QrFrame) {
        _uiState.update { it.copy(frameType = frame) }
        generateQr()
    }

    private fun updateStyle(change: (QrStyle) -> QrStyle) {
        _uiState.update { it.copy(style = change(it.style)) }
        generateQr()
    }

    fun setFramePhrase(text: String) {
        _uiState.update { it.copy(framePhrase = text.take(24)) }
        generateQr()
    }

    fun setPhraseFont(font: PhraseFont) {
        _uiState.update { it.copy(phraseFont = font) }
        generateQr()
    }

    fun setModuleShape(shape: ModuleShape) = updateStyle { it.copy(module = shape) }
    fun setEyeFrame(shape: EyeFrameShape) = updateStyle { it.copy(eyeFrame = shape) }
    fun setEyeCenter(shape: EyeCenterShape) = updateStyle { it.copy(eyeCenter = shape) }
    fun setEyeFrameColor(color: Int?) = updateStyle { it.copy(eyeFrameColor = color) }
    fun setEyeCenterColor(color: Int?) = updateStyle { it.copy(eyeCenterColor = color) }
    fun setGradientEnd(color: Int?) = updateStyle { it.copy(gradientEnd = color) }
    fun setTransparentBackground(on: Boolean) = updateStyle { it.copy(transparentBackground = on) }

    fun updateFrameColor(color: Int) {
        _uiState.update { it.copy(frameColor = color) }
        generateQr()
    }

    private fun contentFor(state: GeneratorUiState): String = when (state.qrType) {
        QrType.TEXT -> state.textContent
        QrType.URL -> state.urlContent
        QrType.WIFI -> QrGenerator.formatWifiContent(state.wifiData)
        QrType.CONTACT -> QrGenerator.formatVCardContent(state.contactData)
        QrType.EMAIL -> QrGenerator.formatEmailContent(state.emailData)
        QrType.SMS -> QrGenerator.formatSmsContent(state.smsData)
        QrType.PHONE -> QrGenerator.formatPhoneContent(state.phoneContent)
        QrType.LOCATION -> QrGenerator.formatLocationContent(state.locationData)
        QrType.EVENT -> QrGenerator.formatEventContent(state.eventData)
        QrType.CRYPTO -> state.cryptoContent
        QrType.BARCODE -> state.barcodeFormat.check(state.barcodeContent).content.orEmpty()
    }

    /** SVG of the current code, or null when there is nothing to encode. */
    fun buildSvg(): String? {
        val state = _uiState.value
        return QrSvg.generate(
            contentFor(state),
            kind = if (state.qrType == QrType.BARCODE) state.barcodeFormat else null,
            foreground = state.foregroundColor,
            background = state.backgroundColor,
            style = state.style,
            layout = state.barcodeLayout,
            widthMm = state.qrWidthMm
        )
    }

    private fun generateQr(skipHistory: Boolean = false) {
        if (!skipHistory) historyPending = true
        generateJob?.cancel()
        generateJob = viewModelScope.launch {
            val state = _uiState.value
            val content = contentFor(state)

            if (content.isBlank()) {
                historyPending = false
                historyEntryId = null // what is typed next is another code
                _uiState.update { it.copy(qrBitmap = null, barcodeLayout = null, imageDpi = null, isGenerating = false) }
                return@launch
            }

            _uiState.update { it.copy(isGenerating = true) }

            // Move heavy generation to a background thread
            var layout: BarcodeLayout? = null
            var dpi: Float? = null
            val bitmap = withContext(Dispatchers.Default) {
                if (state.qrType == QrType.BARCODE) {
                    val kind = state.barcodeFormat
                    if (kind.shape == BarcodeShape.BARS) {
                        layout = runCatching {
                            BarcodeLayout.build(kind, content, state.barcodeShowText, state.barcodeWidthMm, state.barcodeHeightMm)
                        }.getOrNull()
                        layout?.let {
                            QrGenerator.drawBarcode(
                                it,
                                foregroundColor = state.foregroundColor,
                                backgroundColor = state.backgroundColor,
                                frameType = state.frameType,
                                frameColor = state.frameColor
                            )
                        }?.also { dpi = it.dpi }?.bitmap
                    } else if (kind.shape == BarcodeShape.SQUARE) {
                        QrGenerator.generateQrCode(
                            content,
                            QrGenerator.printPixels(state.qrWidthMm, state.qrSize),
                            frameType = state.frameType,
                            frameColor = state.frameColor,
                            foregroundColor = state.foregroundColor,
                            backgroundColor = state.backgroundColor,
                            format = kind.format
                        )
                    } else {
                        // The image adds 60 px of margin on each side
                        val width = QrGenerator.printPixels(state.qrWidthMm, 920) - 120
                        QrGenerator.generateBarcode(
                            content,
                            width = width,
                            height = width * 3 / 8,
                            foregroundColor = state.foregroundColor,
                            backgroundColor = state.backgroundColor,
                            frameType = state.frameType,
                            frameColor = state.frameColor,
                            format = kind.format,
                            showText = false
                        )
                    }
                } else {
                    QrGenerator.generateQrCode(
                        content,
                        QrGenerator.printPixels(state.qrWidthMm, state.qrSize),
                        frameType = state.frameType,
                        frameColor = state.frameColor,
                        foregroundColor = state.foregroundColor,
                        backgroundColor = state.backgroundColor,
                        logo = effectiveLogo(state),
                        style = state.style,
                        phrase = state.framePhrase,
                        phraseFont = state.phraseFont
                    )
                }
            }

            if (layout == null && bitmap != null) dpi = QrGenerator.dpiFor(bitmap.width, state.qrWidthMm)
            _uiState.update { it.copy(qrBitmap = bitmap, barcodeLayout = layout, imageDpi = dpi, isGenerating = false) }

            if (historyPending) {
                historyPending = false
                scheduleSaveToHistory(content, state.qrType, state.barcodeFormat.name.takeIf { state.qrType == QrType.BARCODE })
            }
        }
    }

    private fun scheduleSaveToHistory(content: String, type: QrType, format: String?) {
        historySaveJob?.cancel()
        val id = historyEntryId ?: UUID.randomUUID().toString().also { historyEntryId = it }
        pendingHistoryItem = HistoryItem(id = id, content = content, type = type, isGenerated = true, format = format)
        historySaveJob = viewModelScope.launch {
            delay(2000) // Debounce 2 seconds
            writePendingHistory()
        }
    }

    private fun writePendingHistory() {
        pendingHistoryItem?.let { onSaveToHistory?.invoke(it) }
        pendingHistoryItem = null
    }

    /** Writes a waiting save now; the next save makes a new History entry. */
    private fun startNewHistoryEntry() {
        historySaveJob?.cancel()
        writePendingHistory()
        historyEntryId = null
    }

    /**
     * The code was saved, shared or printed: it goes to History as it is now, and later edits
     * become a new entry instead of changing the one that matches the exported file.
     */
    fun commitHistoryEntry() = startNewHistoryEntry()
}
