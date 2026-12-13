package com.pureqr.app.util

import android.graphics.Bitmap
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.pureqr.app.model.ContactData
import com.pureqr.app.model.QrFrame
import com.pureqr.app.model.QrStyle
import com.pureqr.app.model.PhraseFont
import com.pureqr.app.model.EmailData
import com.pureqr.app.model.EventData
import com.pureqr.app.model.LocationData
import com.pureqr.app.model.SmsData
import com.pureqr.app.model.WifiData

object QrGenerator {

    fun generateQrCode(
        content: String,
        sizePx: Int,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        frameType: QrFrame = QrFrame.ROUNDED,
        frameColor: Int = Color.BLACK,
        logo: Bitmap? = null,
        format: BarcodeFormat = BarcodeFormat.QR_CODE,
        style: QrStyle = QrStyle(),
        phrase: String = "",
        phraseFont: PhraseFont = PhraseFont.SANS
    ): Bitmap? {
        if (content.isEmpty()) return null
        
        return try {
            val writer = MultiFormatWriter()
            
            val hints = mutableMapOf<EncodeHintType, Any>(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            
            val needsOverlay = logo != null
            
            if (needsOverlay && format == BarcodeFormat.QR_CODE) {
                // Use Level H (30% recovery) to compensate for the center overlay and ensure complex data like V-Cards scan correctly
                hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.H
            }
            
            val hasFrame = frameType != QrFrame.NONE
            val framePadding = if (hasFrame) (sizePx * 0.15f).toInt() else (sizePx * 0.05f).toInt()
            val qrSize = sizePx - (framePadding * 2)
            
            val bitmap = createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            if (!style.transparentBackground) {
                drawBackground(canvas, sizePx.toFloat(), sizePx.toFloat(), backgroundColor, frameType)
            }

            if (hasFrame) {
                val borderMargin = sizePx * 0.05f
                val rect = RectF(borderMargin, borderMargin, sizePx - borderMargin, sizePx - borderMargin)
                drawGenericFrame(canvas, rect, frameType, frameColor, sizePx.toFloat())
            }

            if (format == BarcodeFormat.QR_CODE) {
                drawStyledModules(canvas, content, hints, framePadding, qrSize, foregroundColor, style)
            } else {
                // The smallest matrix (one cell per module), then one square per dark module: fast
                // at print sizes, where setting pixels one by one took seconds.
                val matrix = writer.encode(content, format, 0, 0, hints)
                val scale = minOf(qrSize.toFloat() / matrix.width, qrSize.toFloat() / matrix.height)
                val left = framePadding + (qrSize - matrix.width * scale) / 2f
                val top = framePadding + (qrSize - matrix.height * scale) / 2f
                val paint = Paint().apply { color = foregroundColor; isAntiAlias = false } // FILL is the default style
                for (y in 0 until matrix.height) {
                    for (x in 0 until matrix.width) {
                        if (matrix.get(x, y)) {
                            // Rounded edges, so neighbouring squares meet without gaps
                            canvas.drawRect(
                                Math.round(left + x * scale).toFloat(), Math.round(top + y * scale).toFloat(),
                                Math.round(left + (x + 1) * scale).toFloat(), Math.round(top + (y + 1) * scale).toFloat(),
                                paint
                            )
                        }
                    }
                }
            }

            if (logo != null) {
                drawLogo(canvas, sizePx.toFloat(), backgroundColor, logo)
            }

            if (phrase.isNotBlank() && format == BarcodeFormat.QR_CODE) {
                val bandColor = if (hasFrame) frameColor else foregroundColor
                addPhrase(bitmap, phrase.trim(), phraseFont, bandColor, backgroundColor, style.transparentBackground, frameType)
            } else {
                bitmap
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /** Puts a colored band with [phrase] under the finished code and returns the taller bitmap. */
    private fun addPhrase(
        code: Bitmap, phrase: String, font: PhraseFont,
        bandColor: Int, backgroundColor: Int, transparent: Boolean, frameType: QrFrame
    ): Bitmap {
        val w = code.width
        val bandHeight = (w * 0.17f).toInt()
        val result = createBitmap(w, code.height + bandHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        // Same rounded corners as the code itself, so a square fill never pokes out past them
        if (!transparent) drawBackground(canvas, w.toFloat(), result.height.toFloat(), backgroundColor, frameType)
        canvas.drawBitmap(code, 0f, 0f, null)

        val margin = w * 0.05f
        val band = RectF(margin, code.height.toFloat() - margin * 0.2f, w - margin, (code.height + bandHeight).toFloat() - margin)
        canvas.drawRoundRect(band, band.height() * 0.28f, band.height() * 0.28f, Paint().apply {
            color = bandColor
            isAntiAlias = true
        })

        val text = Paint().apply {
            color = if (androidx.core.graphics.ColorUtils.calculateLuminance(bandColor) > 0.5) Color.BLACK else Color.WHITE
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(font.family, if (font.bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = band.height() * 0.6f
        }
        // Shrink long phrases until they fit inside the band
        val maxWidth = band.width() * 0.9f
        val measured = text.measureText(phrase)
        if (measured > maxWidth) text.textSize *= maxWidth / measured
        val baseline = band.centerY() - (text.descent() + text.ascent()) / 2f
        canvas.drawText(phrase, band.centerX(), baseline, text)
        return result
    }

    /** Android path that takes module units and scales them to pixels. */
    private class AndroidSink(val path: android.graphics.Path, val ox: Float, val oy: Float, val m: Float) : PathSink {
        override fun moveTo(x: Float, y: Float) = path.moveTo(ox + x * m, oy + y * m)
        override fun lineTo(x: Float, y: Float) = path.lineTo(ox + x * m, oy + y * m)
        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
            path.cubicTo(ox + x1 * m, oy + y1 * m, ox + x2 * m, oy + y2 * m, ox + x * m, oy + y * m)
        override fun close() = path.close()
    }

    /**
     * Draws the QR modules module by module: whole-pixel module size so the edges stay sharp, one
     * module of quiet zone on each side, and the three big corner squares in their own shape/colors.
     */
    private fun drawStyledModules(
        canvas: Canvas, content: String, hints: Map<EncodeHintType, Any>,
        framePadding: Int, area: Int, foreground: Int, style: QrStyle
    ) {
        val modHints = hints.toMutableMap().apply { put(EncodeHintType.MARGIN, 0) }
        // A requested size of 1 makes ZXing return one cell per module
        val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 1, 1, modHints)
        val n = matrix.width
        val cells = n + 2 // one module of quiet zone each side
        val m = maxOf(1, area / cells)
        val origin = framePadding + (area - m * cells) / 2f + m

        // One gradient across the whole code; eyes without their own color follow it
        val shader = style.gradientEnd?.let {
            android.graphics.LinearGradient(
                origin, origin, origin + m * n, origin + m * n, foreground, it, android.graphics.Shader.TileMode.CLAMP
            )
        }
        fun paint(color: Int?) = Paint().apply {
            if (color != null) this.color = color else this.shader = shader ?: run { this.color = foreground; null }
            this.style = Paint.Style.FILL
            isAntiAlias = true
        }

        val dataPath = android.graphics.Path()
        val dataSink = AndroidSink(dataPath, origin, origin, m.toFloat())
        val has = { cx: Int, cy: Int -> cx in 0 until n && cy in 0 until n && matrix.get(cx, cy) && !QrShapes.isEye(cx, cy, n) }
        for (y in 0 until n) {
            for (x in 0 until n) {
                if (has(x, y)) QrShapes.module(dataSink, style.module, x, y, has)
            }
        }
        canvas.drawPath(dataPath, paint(null))

        val framePath = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
        val centerPath = android.graphics.Path()
        val frameSink = AndroidSink(framePath, origin, origin, m.toFloat())
        val centerSink = AndroidSink(centerPath, origin, origin, m.toFloat())
        QrShapes.eyes(n).forEach { (pos, right, bottom) ->
            QrShapes.eyeFrame(frameSink, style.eyeFrame, pos.first, pos.second, right, bottom)
            QrShapes.eyeCenter(centerSink, style.eyeCenter, pos.first, pos.second, right, bottom)
        }
        canvas.drawPath(framePath, paint(style.eyeFrameColor))
        canvas.drawPath(centerPath, paint(style.eyeCenterColor))
    }

    /** Draws a user logo, center-cropped into a rounded square on a background-colored pad. */
    private fun drawLogo(canvas: Canvas, size: Float, bgColor: Int, logo: Bitmap) {
        val center = size / 2f
        val half = size * 0.2f / 2f
        val padding = half * 0.12f
        val pad = Paint().apply {
            color = bgColor
            isAntiAlias = true
        }
        val outer = RectF(center - half, center - half, center + half, center + half)
        canvas.drawRoundRect(outer, half * 0.25f, half * 0.25f, pad)

        val target = RectF(outer).apply { inset(padding, padding) }
        val side = minOf(logo.width, logo.height)
        val srcLeft = (logo.width - side) / 2
        val srcTop = (logo.height - side) / 2
        val src = android.graphics.Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)

        val layer = canvas.saveLayer(target, null)
        canvas.drawRoundRect(target, half * 0.2f, half * 0.2f, Paint(Paint.ANTI_ALIAS_FLAG))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(logo, src, target, paint)
        canvas.restoreToCount(layer)
    }

    private fun drawBackground(canvas: Canvas, width: Float, height: Float, backgroundColor: Int, frameType: QrFrame) {
        val paint = Paint().apply {
            color = backgroundColor
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        when (frameType) {
            QrFrame.ROUNDED, QrFrame.THICK_ROUNDED, QrFrame.DOUBLE_BORDER, QrFrame.DOTS -> {
                canvas.drawRoundRect(RectF(0f, 0f, width, height), 50f, 50f, paint)
            }
            else -> {
                canvas.drawColor(backgroundColor)
            }
        }
    }

    private fun drawGenericFrame(canvas: Canvas, rect: RectF, frameType: QrFrame, frameColor: Int, referenceSize: Float) {
        val paint = Paint().apply {
            color = frameColor
            style = Paint.Style.STROKE
            isAntiAlias = true
        }
        when (frameType) {
            QrFrame.ROUNDED -> {
                paint.strokeWidth = (referenceSize * 0.015f).coerceAtLeast(6f)
                canvas.drawRoundRect(rect, 40f, 40f, paint)
            }
            QrFrame.THICK_ROUNDED -> {
                paint.strokeWidth = (referenceSize * 0.04f).coerceAtLeast(12f)
                canvas.drawRoundRect(rect, 50f, 50f, paint)
            }
            QrFrame.DOUBLE_BORDER -> {
                paint.strokeWidth = (referenceSize * 0.01f).coerceAtLeast(4f)
                canvas.drawRoundRect(rect, 40f, 40f, paint)
                val innerMargin = referenceSize * 0.025f
                val innerRect = RectF(rect.left + innerMargin, rect.top + innerMargin, rect.right - innerMargin, rect.bottom - innerMargin)
                canvas.drawRoundRect(innerRect, 30f, 30f, paint)
            }
            QrFrame.DOTS -> {
                paint.strokeWidth = (referenceSize * 0.015f).coerceAtLeast(6f)
                paint.pathEffect = DashPathEffect(floatArrayOf(20f, 20f), 0f)
                canvas.drawRoundRect(rect, 40f, 40f, paint)
            }
            QrFrame.MODERN -> {
                paint.strokeWidth = (referenceSize * 0.02f).coerceAtLeast(8f)
                val cornerLength = referenceSize * 0.2f
                canvas.drawLine(rect.left, rect.top, rect.left + cornerLength, rect.top, paint)
                canvas.drawLine(rect.left, rect.top, rect.left, rect.top + cornerLength, paint)
                canvas.drawLine(rect.right, rect.top, rect.right - cornerLength, rect.top, paint)
                canvas.drawLine(rect.right, rect.top, rect.right, rect.top + cornerLength, paint)
                canvas.drawLine(rect.left, rect.bottom, rect.left + cornerLength, rect.bottom, paint)
                canvas.drawLine(rect.left, rect.bottom, rect.left, rect.bottom - cornerLength, paint)
                canvas.drawLine(rect.right, rect.bottom, rect.right - cornerLength, rect.bottom, paint)
                canvas.drawLine(rect.right, rect.bottom, rect.right, rect.bottom - cornerLength, paint)
            }
            QrFrame.NONE -> {}
        }
    }

    /** A drawn linear barcode and the resolution it was drawn at, so it prints at its real size. */
    data class BarcodeImage(val bitmap: Bitmap, val dpi: Float)

    /** QR codes and 2D barcodes given a print size are drawn at about this resolution. */
    const val PRINT_DPI = 600f

    /** Limits for a code drawn at a print size: a 400 mm poster code still fits in memory. */
    private const val MIN_PRINT_PX = 256
    private const val MAX_PRINT_PX = 2400

    /**
     * The image width in pixels to draw a code that prints [widthMm] wide; [fallbackPx] without a
     * print size. The image's dpi is then its real width over [widthMm] (see [dpiFor]).
     */
    fun printPixels(widthMm: Float?, fallbackPx: Int): Int =
        if (widthMm == null || widthMm <= 0f) fallbackPx
        else Math.round(widthMm / 25.4f * PRINT_DPI).coerceIn(MIN_PRINT_PX, MAX_PRINT_PX)

    /** The dpi that makes an image [widthPx] wide print [widthMm] wide; null without a print size. */
    fun dpiFor(widthPx: Int, widthMm: Float?): Float? =
        if (widthMm == null || widthMm <= 0f) null else widthPx * 25.4f / widthMm

    /** Linear barcodes are drawn at about this resolution: sharp on paper, light enough for the preview. */
    private const val BARCODE_DPI = 600f

    /** No barcode image gets wider than this, however long its content. */
    private const val MAX_BARCODE_PX = 8000

    /**
     * Draws a linear barcode from its [layout] (bars, digits, quiet zones, bearer bars). Each module
     * is a whole number of pixels, so bars keep their exact proportions; the returned dpi makes the
     * image print at the layout's size. A frame, if any, is added around it.
     */
    fun drawBarcode(
        layout: BarcodeLayout,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        frameType: QrFrame = QrFrame.NONE,
        frameColor: Int = Color.BLACK
    ): BarcodeImage? {
        return try {
            val wanted = Math.round(layout.moduleMm * BARCODE_DPI / 25.4f)
            val px = wanted.coerceAtMost((MAX_BARCODE_PX / layout.width).toInt()).coerceAtLeast(1)
            val pad = if (frameType == QrFrame.NONE) 0 else (8 * px).coerceAtLeast(40)
            val width = Math.ceil((layout.width * px).toDouble()).toInt() + pad * 2
            val height = Math.ceil((layout.height * px).toDouble()).toInt() + pad * 2
            val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawBackground(canvas, width.toFloat(), height.toFloat(), backgroundColor, frameType)
            if (frameType != QrFrame.NONE) {
                val inset = pad * 0.25f
                val rect = RectF(inset, inset, width - inset, height - inset)
                drawGenericFrame(canvas, rect, frameType, frameColor, height.toFloat())
            }
            val barPaint = Paint().apply { color = foregroundColor; style = Paint.Style.FILL; isAntiAlias = false }
            layout.bars.forEach { b ->
                canvas.drawRect(pad + b.x * px, pad + b.y * px, pad + (b.x + b.w) * px, pad + (b.y + b.h) * px, barPaint)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = foregroundColor
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            layout.texts.forEach { t ->
                textPaint.textSize = t.size * px
                canvas.drawText(t.text, pad + t.x * px, pad + t.baseline * px, textPaint)
            }
            BarcodeImage(bitmap, px * 25.4f / layout.moduleMm)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /** Draws a wide stacked symbol (PDF417). [width] and [height] are the wanted size of the symbol. */
    fun generateBarcode(
        content: String,
        width: Int,
        height: Int,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        frameType: QrFrame = QrFrame.ROUNDED,
        frameColor: Int = Color.BLACK,
        format: BarcodeFormat = BarcodeFormat.CODE_128,
        showText: Boolean = true
    ): Bitmap? {
        if (content.isEmpty()) return null
        return try {
            // Linear barcodes keep their standard quiet zone (about 10 modules each side): scanners
            // reject codes with less blank space, ITF being the strictest. Only the stacked PDF417
            // takes a margin hint (in pixels).
            val hints = buildMap<EncodeHintType, Any> {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                if (format == BarcodeFormat.PDF_417) put(EncodeHintType.MARGIN, 10)
            }
            val bitMatrix = MultiFormatWriter().encode(content, format, width, height, hints)
            // Use the real size: a stacked symbol may come back rotated or scaled
            val matrixWidth = bitMatrix.width
            val matrixHeight = bitMatrix.height
            val textAreaHeight = if (showText) 60 else 0
            val verticalPadding = 60
            val horizontalPadding = 60
            val finalWidth = matrixWidth + (horizontalPadding * 2)
            val finalHeight = matrixHeight + textAreaHeight + (verticalPadding * 2)
            val bitmap = createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawBackground(canvas, finalWidth.toFloat(), finalHeight.toFloat(), backgroundColor, frameType)
            if (frameType != QrFrame.NONE) {
                val borderMargin = 15f
                val rect = RectF(borderMargin, borderMargin, finalWidth - borderMargin, finalHeight - borderMargin)
                drawGenericFrame(canvas, rect, frameType, frameColor, finalHeight.toFloat())
            }
            // One rectangle per run of dark pixels in a row: quick even at print sizes
            val barPaint = Paint().apply { color = foregroundColor; style = Paint.Style.FILL; isAntiAlias = false }
            for (y in 0 until matrixHeight) {
                var x = 0
                while (x < matrixWidth) {
                    if (bitMatrix.get(x, y)) {
                        val start = x
                        while (x < matrixWidth && bitMatrix.get(x, y)) x++
                        canvas.drawRect(
                            (start + horizontalPadding).toFloat(), (y + verticalPadding).toFloat(),
                            (x + horizontalPadding).toFloat(), (y + verticalPadding + 1).toFloat(), barPaint
                        )
                    } else {
                        x++
                    }
                }
            }
            if (showText) {
                val textPaint = Paint().apply {
                    color = foregroundColor
                    textSize = 35f
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.MONOSPACE
                }
                canvas.drawText(content, (finalWidth / 2).toFloat(), (verticalPadding + matrixHeight + 50).toFloat(), textPaint)
            }
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun formatWifiContent(data: WifiData): String {
        if (data.ssid.isBlank()) return ""
        return "WIFI:S:${data.ssid};T:${data.encryption};P:${data.password};;"
    }

    fun formatVCardContent(data: ContactData): String {
        val allEmpty = listOf(
            data.firstName, data.lastName, data.phone, data.email, data.organization,
            data.jobTitle, data.address, data.website, data.note
        ).all { it.isBlank() }
        if (allEmpty) return ""
        val builder = StringBuilder("BEGIN:VCARD\r\nVERSION:3.0\r\n")
        if (data.lastName.isNotBlank() || data.firstName.isNotBlank()) {
            builder.append("N:${data.lastName};${data.firstName};;;\r\n")
            builder.append("FN:${data.firstName} ${data.lastName}\r\n")
        }
        if (data.phone.isNotBlank()) builder.append("TEL:${data.phone}\r\n")
        if (data.email.isNotBlank()) builder.append("EMAIL:${data.email}\n")
        if (data.organization.isNotBlank()) builder.append("ORG:${data.organization}\r\n")
        if (data.jobTitle.isNotBlank()) builder.append("TITLE:${data.jobTitle}\r\n")
        if (data.address.isNotBlank()) builder.append("ADR:;;${data.address};;;;\r\n")
        if (data.website.isNotBlank()) builder.append("URL:${data.website}\r\n")
        if (data.note.isNotBlank()) builder.append("NOTE:${data.note}\r\n")
        builder.append("END:VCARD")
        return builder.toString()
    }

    fun formatEmailContent(data: EmailData): String {
        if (data.to.isBlank()) return ""
        val query = buildList {
            if (data.subject.isNotBlank()) add("subject=${Uri.encode(data.subject)}")
            if (data.body.isNotBlank()) add("body=${Uri.encode(data.body)}")
        }
        val suffix = if (query.isEmpty()) "" else "?" + query.joinToString("&")
        return "mailto:${data.to.trim()}$suffix"
    }

    fun formatSmsContent(data: SmsData): String {
        if (data.number.isBlank()) return ""
        return "SMSTO:${data.number.trim()}:${data.message}"
    }

    fun formatPhoneContent(number: String): String {
        if (number.isBlank()) return ""
        return "tel:${number.trim()}"
    }

    fun formatLocationContent(data: LocationData): String {
        val lat = data.latitude.trim().toDoubleOrNull() ?: return ""
        val lon = data.longitude.trim().toDoubleOrNull() ?: return ""
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return ""
        return "geo:$lat,$lon"
    }

    fun formatEventContent(data: EventData): String {
        if (data.title.isBlank()) return ""
        val start = EventDates.toIcal(data.start) ?: return ""
        val end = EventDates.toIcal(data.end)
        val builder = StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\n")
        builder.append("SUMMARY:${escapeIcal(data.title)}\r\n")
        builder.append("DTSTART${start.first}:${start.second}\r\n")
        if (end != null) builder.append("DTEND${end.first}:${end.second}\r\n")
        if (data.location.isNotBlank()) builder.append("LOCATION:${escapeIcal(data.location)}\r\n")
        if (data.description.isNotBlank()) builder.append("DESCRIPTION:${escapeIcal(data.description)}\r\n")
        builder.append("END:VEVENT\r\nEND:VCALENDAR")
        return builder.toString()
    }

    private fun escapeIcal(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
}
