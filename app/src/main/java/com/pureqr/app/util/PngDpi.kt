package com.pureqr.app.util

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32

/**
 * Writes the resolution into a PNG (its pHYs chunk), which Android's encoder leaves out. Print and
 * layout apps read it, so a barcode saved for a 38 mm label prints 38 mm wide.
 */
object PngDpi {

    private const val IHDR_END = 8 + 4 + 4 + 13 + 4 // signature, then IHDR's length, type, data and CRC

    fun withDpi(png: ByteArray, dpi: Float): ByteArray {
        if (png.size < IHDR_END || dpi <= 0f) return png
        val pixelsPerMetre = Math.round(dpi / 0.0254f)
        val data = ByteBuffer.allocate(9).putInt(pixelsPerMetre).putInt(pixelsPerMetre).put(1).array() // 1 = metre
        val type = "pHYs".toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(type); update(data) }.value.toInt()
        val chunk = ByteBuffer.allocate(4 + 4 + 9 + 4).putInt(9).put(type).put(data).putInt(crc).array()
        return ByteArrayOutputStream(png.size + chunk.size).apply {
            write(png, 0, IHDR_END)
            write(chunk)
            write(png, IHDR_END, png.size - IHDR_END)
        }.toByteArray()
    }

    /** The resolution stored in [png], or null if it has none. */
    fun readDpi(png: ByteArray): Float? {
        var pos = 8
        while (pos + 8 <= png.size) {
            val buf = ByteBuffer.wrap(png, pos, 8)
            val length = buf.int
            val type = String(png, pos + 4, 4, Charsets.US_ASCII)
            if (type == "pHYs" && pos + 8 + 9 <= png.size) {
                val ppm = ByteBuffer.wrap(png, pos + 8, 4).int
                return ppm * 0.0254f
            }
            if (type == "IDAT") return null
            pos += 12 + length
        }
        return null
    }
}
