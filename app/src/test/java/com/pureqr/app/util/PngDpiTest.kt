package com.pureqr.app.util

import java.nio.ByteBuffer
import java.util.zip.CRC32
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PngDpiTest {

    private fun chunk(type: String, data: ByteArray): ByteArray {
        val t = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(t); update(data) }.value.toInt()
        return ByteBuffer.allocate(12 + data.size).putInt(data.size).put(t).put(data).putInt(crc).array()
    }

    /** The smallest PNG layout: signature, IHDR, IDAT, IEND (the pixels do not matter here). */
    private fun png(): ByteArray {
        val sig = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10)
        val ihdr = ByteBuffer.allocate(13).putInt(1).putInt(1).put(8).put(6).put(0).put(0).put(0).array()
        return sig + chunk("IHDR", ihdr) + chunk("IDAT", ByteArray(4)) + chunk("IEND", ByteArray(0))
    }

    @Test fun writesAndReadsTheResolution() {
        val plain = png()
        assertNull(PngDpi.readDpi(plain))
        val marked = PngDpi.withDpi(plain, 600f)
        assertEquals(600f, PngDpi.readDpi(marked)!!, 0.05f)
        assertEquals(plain.size + 21, marked.size)
    }

    @Test fun theChunkComesRightAfterTheHeader() {
        val marked = PngDpi.withDpi(png(), 300f)
        assertEquals("pHYs", String(marked, 8 + 25 + 4, 4, Charsets.US_ASCII))
    }
}
