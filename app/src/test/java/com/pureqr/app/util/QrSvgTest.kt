package com.pureqr.app.util

import com.pureqr.app.model.BarcodeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrSvgTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun qrSvgIsWellFormedAndUsesColors() {
        val svg = QrSvg.generate("https://example.com", kind = null, foreground = 0xFF1A237E.toInt(), background = white)!!
        assertTrue(svg.contains("<svg xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue(svg.contains("fill=\"#1A237E\""))
        assertTrue(svg.contains("fill=\"#FFFFFF\""))
        assertTrue(svg.trimEnd().endsWith("</svg>"))
    }

    @Test
    fun qrSvgIsSquare() {
        val svg = QrSvg.generate("hello", kind = null, foreground = black, background = white)!!
        val viewBox = Regex("viewBox=\"0 0 (\\d+) (\\d+)\"").find(svg)!!.groupValues
        assertEquals(viewBox[1], viewBox[2])
    }

    @Test
    fun barcodeSvgIsWiderThanTall() {
        val svg = QrSvg.generate("12345", kind = BarcodeKind.CODE_128, foreground = black, background = white)!!
        val viewBox = Regex("viewBox=\"0 0 (\\d+) (\\d+)\"").find(svg)!!.groupValues
        assertTrue(viewBox[1].toInt() > viewBox[2].toInt())
    }

    @Test
    fun emptyContentGivesNull() {
        assertNull(QrSvg.generate("", kind = null, foreground = black, background = white))
    }

    @Test
    fun everyBarcodeFormatProducesAnSvg() {
        val samples = mapOf(
            BarcodeKind.CODE_128 to "Hello123",
            BarcodeKind.EAN_13 to "4006381333931",
            BarcodeKind.UPC_A to "036000291452",
            BarcodeKind.EAN_8 to "96385074",
            BarcodeKind.CODE_39 to "ABC-123",
            BarcodeKind.ITF to "123456",
            BarcodeKind.DATA_MATRIX to "Hello, Data Matrix",
            BarcodeKind.AZTEC to "Hello, Aztec",
            BarcodeKind.PDF_417 to "Hello, PDF417"
        )
        for ((kind, text) in samples) {
            val svg = QrSvg.generate(text, kind = kind, foreground = black, background = white)
            assertTrue("${kind.label} gave no SVG", svg != null && svg.contains("<path"))
        }
    }
}
