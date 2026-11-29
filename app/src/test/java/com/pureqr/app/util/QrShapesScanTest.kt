package com.pureqr.app.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.pureqr.app.model.EyeCenterShape
import com.pureqr.app.model.EyeFrameShape
import com.pureqr.app.model.ModuleShape
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage

/** Every shape combination must still decode, since shapes are only worth having if codes scan. */
class QrShapesScanTest {

    private class AwtSink(val path: Path2D.Float, val ox: Float, val m: Float) : PathSink {
        override fun moveTo(x: Float, y: Float) = path.moveTo(ox + x * m, ox + y * m)
        override fun lineTo(x: Float, y: Float) = path.lineTo(ox + x * m, ox + y * m)
        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
            path.curveTo(ox + x1 * m, ox + y1 * m, ox + x2 * m, ox + y2 * m, ox + x * m, ox + y * m)
        override fun close() = path.closePath()
    }

    private fun render(
        content: String, module: ModuleShape, frame: EyeFrameShape, center: EyeCenterShape, px: Int
    ): BufferedImage {
        val hints = mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 1, 1, hints)
        val n = matrix.width
        val cells = n + 2
        val img = BufferedImage(cells * px, cells * px, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color.WHITE
        g.fillRect(0, 0, img.width, img.height)
        g.color = Color.BLACK

        val data = Path2D.Float()
        val dataSink = AwtSink(data, px.toFloat(), px.toFloat())
        val has = { cx: Int, cy: Int -> cx in 0 until n && cy in 0 until n && matrix.get(cx, cy) && !QrShapes.isEye(cx, cy, n) }
        for (y in 0 until n) for (x in 0 until n) {
            if (has(x, y)) QrShapes.module(dataSink, module, x, y, has)
        }
        g.fill(data)

        val ring = Path2D.Float(Path2D.WIND_EVEN_ODD)
        val core = Path2D.Float()
        QrShapes.eyes(n).forEach { (pos, right, bottom) ->
            QrShapes.eyeFrame(AwtSink(ring, px.toFloat(), px.toFloat()), frame, pos.first, pos.second, right, bottom)
            QrShapes.eyeCenter(AwtSink(core, px.toFloat(), px.toFloat()), center, pos.first, pos.second, right, bottom)
        }
        g.fill(ring)
        g.fill(core)
        g.dispose()
        return img
    }

    private fun decodes(img: BufferedImage, expected: String): Boolean = try {
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(img.width, img.height, img.getRGB(0, 0, img.width, img.height, null, 0, img.width))))
        val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
        MultiFormatReader().decode(bitmap, hints).text == expected
    } catch (e: Exception) {
        false
    }

    @Test
    fun everyShapeCombinationDecodes() {
        // A tiny code (version 1), a medium one and a dense one with alignment patterns
        val contents = listOf(
            "example.com",
            "https://example.com/pure-qr?id=12345&ref=shape-test",
            "BEGIN:VCARD\nVERSION:3.0\nFN:Jane Example\nORG:Example Ltd\nTEL:+40123456789\nEMAIL:jane@example.com\nURL:https://example.com\nEND:VCARD"
        )
        val failures = mutableListOf<String>()
        for (content in contents) for (m in ModuleShape.entries) for (f in EyeFrameShape.entries) for (c in EyeCenterShape.entries) {
            if (!decodes(render(content, m, f, c, 10), content)) failures += "${content.length} chars: $m / $f / $c"
        }
        println("Failed combinations: ${failures.size} of ${3 * ModuleShape.entries.size * EyeFrameShape.entries.size * EyeCenterShape.entries.size}")
        failures.forEach { println("  $it") }
        assertTrue("These combinations do not decode: $failures", failures.isEmpty())
    }
}
