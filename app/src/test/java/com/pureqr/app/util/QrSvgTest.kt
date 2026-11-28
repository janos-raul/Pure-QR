package com.pureqr.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrSvgTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun qrSvgIsWellFormedAndUsesColors() {
        val svg = QrSvg.generate("https://example.com", isBarcode = false, foreground = 0xFF1A237E.toInt(), background = white)!!
        assertTrue(svg.contains("<svg xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue(svg.contains("fill=\"#1A237E\""))
        assertTrue(svg.contains("fill=\"#FFFFFF\""))
        assertTrue(svg.trimEnd().endsWith("</svg>"))
    }

    @Test
    fun qrSvgIsSquare() {
        val svg = QrSvg.generate("hello", isBarcode = false, foreground = black, background = white)!!
        val viewBox = Regex("viewBox=\"0 0 (\\d+) (\\d+)\"").find(svg)!!.groupValues
        assertEquals(viewBox[1], viewBox[2])
    }

    @Test
    fun barcodeSvgIsWiderThanTall() {
        val svg = QrSvg.generate("12345", isBarcode = true, foreground = black, background = white)!!
        val viewBox = Regex("viewBox=\"0 0 (\\d+) (\\d+)\"").find(svg)!!.groupValues
        assertTrue(viewBox[1].toInt() > viewBox[2].toInt())
    }

    @Test
    fun emptyContentGivesNull() {
        assertNull(QrSvg.generate("", isBarcode = false, foreground = black, background = white))
    }
}
