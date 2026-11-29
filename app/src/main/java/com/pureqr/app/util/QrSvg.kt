package com.pureqr.app.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.MultiFormatWriter
import com.pureqr.app.model.BarcodeKind
import com.pureqr.app.model.BarcodeShape
import com.pureqr.app.model.QrStyle
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale

/**
 * Vector (SVG) export of the code itself: modules in the chosen colors. Frames and center logos
 * are only part of the PNG/PDF exports.
 */
object QrSvg {

    /** [kind] is the barcode format, or null for a QR code. */
    fun generate(content: String, kind: BarcodeKind?, foreground: Int, background: Int, style: QrStyle = QrStyle()): String? {
        if (content.isEmpty()) return null
        return try {
            when {
                kind == null && style != QrStyle() -> styledQr(content, foreground, background, style)
                kind == null -> qr(content, foreground, background)
                kind.shape == BarcodeShape.BARS -> barcode(content, kind.format, foreground, background)
                else -> matrix(content, kind.format, foreground, background)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun qr(content: String, fg: Int, bg: Int): String {
        val hints = mapOf(
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        // A requested size of 1 makes ZXing return the smallest matrix: one cell per module plus the quiet zone.
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 1, 1, hints)
        val path = StringBuilder()
        for (y in 0 until matrix.height) {
            var x = 0
            while (x < matrix.width) {
                if (matrix.get(x, y)) {
                    val start = x
                    while (x < matrix.width && matrix.get(x, y)) x++
                    path.append("M$start ${y}h${x - start}v1h-${x - start}z")
                } else {
                    x++
                }
            }
        }
        return svg(matrix.width, matrix.height, fg, bg, path.toString())
    }

    /** 2D symbols (Data Matrix, Aztec, PDF417): one square per module, like the QR code. */
    private fun matrix(content: String, format: BarcodeFormat, fg: Int, bg: Int): String {
        val hints = mapOf(EncodeHintType.MARGIN to 4, EncodeHintType.CHARACTER_SET to "UTF-8")
        val matrix = MultiFormatWriter().encode(content, format, 1, 1, hints)
        val path = StringBuilder()
        for (y in 0 until matrix.height) {
            var x = 0
            while (x < matrix.width) {
                if (matrix.get(x, y)) {
                    val start = x
                    while (x < matrix.width && matrix.get(x, y)) x++
                    path.append("M$start ${y}h${x - start}v1h-${x - start}z")
                } else {
                    x++
                }
            }
        }
        return svg(matrix.width, matrix.height, fg, bg, path.toString())
    }

    private fun barcode(content: String, format: BarcodeFormat, fg: Int, bg: Int): String {
        val matrix: BitMatrix = MultiFormatWriter().encode(content, format, 1, 1)
        val quiet = 10
        val width = matrix.width + quiet * 2
        val height = maxOf(30, width / 3)
        val path = StringBuilder()
        var x = 0
        while (x < matrix.width) {
            if (matrix.get(x, 0)) {
                val start = x
                while (x < matrix.width && matrix.get(x, 0)) x++
                path.append("M${start + quiet} ${quiet}h${x - start}v${height - quiet * 2}h-${x - start}z")
            } else {
                x++
            }
        }
        return svg(width, height, fg, bg, path.toString())
    }

    /** SVG text for paths in module units. */
    private class SvgSink(val sb: StringBuilder) : PathSink {
        private fun f(v: Float): String = String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.')
        override fun moveTo(x: Float, y: Float) { sb.append("M${f(x)} ${f(y)}") }
        override fun lineTo(x: Float, y: Float) { sb.append("L${f(x)} ${f(y)}") }
        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
            sb.append("C${f(x1)} ${f(y1)} ${f(x2)} ${f(y2)} ${f(x)} ${f(y)}")
        }
        override fun close() { sb.append("Z") }
    }

    /** A QR code with custom module and eye shapes, drawn from the same geometry as the PNG. */
    private fun styledQr(content: String, fg: Int, bg: Int, style: QrStyle): String {
        val hints = mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 1, 1, hints)
        val n = matrix.width
        val quiet = 1
        val total = n + quiet * 2
        val data = StringBuilder()
        val dataSink = SvgSink(data)
        val has = { cx: Int, cy: Int -> cx in 0 until n && cy in 0 until n && matrix.get(cx, cy) && !QrShapes.isEye(cx, cy, n) }
        // Shapes are drawn in padded coordinates, so ask about neighbors in padded coordinates too
        val hasPadded = { cx: Int, cy: Int -> has(cx - quiet, cy - quiet) }
        for (y in 0 until n) for (x in 0 until n) {
            if (has(x, y)) QrShapes.module(dataSink, style.module, x + quiet, y + quiet, hasPadded)
        }
        val frame = StringBuilder()
        val center = StringBuilder()
        QrShapes.eyes(n).forEach { (pos, right, bottom) ->
            QrShapes.eyeFrame(SvgSink(frame), style.eyeFrame, pos.first + quiet, pos.second + quiet, right, bottom)
            QrShapes.eyeCenter(SvgSink(center), style.eyeCenter, pos.first + quiet, pos.second + quiet, right, bottom)
        }
        val gradient = style.gradientEnd?.let {
            "<defs><linearGradient id=\"g\" gradientUnits=\"userSpaceOnUse\" x1=\"$quiet\" y1=\"$quiet\" " +
                "x2=\"${quiet + n}\" y2=\"${quiet + n}\"><stop offset=\"0\" stop-color=\"${hex(fg)}\"/>" +
                "<stop offset=\"1\" stop-color=\"${hex(it)}\"/></linearGradient></defs>\n"
        }.orEmpty()
        fun fill(color: Int?) = if (color != null) hex(color) else if (gradient.isNotEmpty()) "url(#g)" else hex(fg)
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $total $total\" " +
            "width=\"${total * 10}\" height=\"${total * 10}\">\n" +
            gradient +
            (if (style.transparentBackground) "" else "<rect width=\"$total\" height=\"$total\" fill=\"${hex(bg)}\"/>\n") +
            "<path fill=\"${fill(null)}\" d=\"$data\"/>\n" +
            "<path fill=\"${fill(style.eyeFrameColor)}\" fill-rule=\"evenodd\" d=\"$frame\"/>\n" +
            "<path fill=\"${fill(style.eyeCenterColor)}\" d=\"$center\"/>\n" +
            "</svg>\n"
    }

    private fun svg(width: Int, height: Int, fg: Int, bg: Int, path: String): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $width $height\" " +
            "width=\"${width * 10}\" height=\"${height * 10}\" shape-rendering=\"crispEdges\">\n" +
            "<rect width=\"$width\" height=\"$height\" fill=\"${hex(bg)}\"/>\n" +
            "<path fill=\"${hex(fg)}\" d=\"$path\"/>\n" +
            "</svg>\n"

    private fun hex(color: Int): String = String.format(Locale.US, "#%06X", color and 0xFFFFFF)
}
