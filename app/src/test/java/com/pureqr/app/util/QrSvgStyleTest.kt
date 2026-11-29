package com.pureqr.app.util

import com.pureqr.app.model.EyeCenterShape
import com.pureqr.app.model.EyeFrameShape
import com.pureqr.app.model.ModuleShape
import com.pureqr.app.model.QrStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

class QrSvgStyleTest {

    private fun parse(svg: String) =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(svg.toByteArray()))

    @Test
    fun styledSvgIsWellFormedAndUsesEyeColors() {
        val style = QrStyle(ModuleShape.DOT, EyeFrameShape.CIRCLE, EyeCenterShape.STAR, 0x112233, 0xAA00BB)
        val svg = QrSvg.generate("https://example.com", null, 0x000000, 0xFFFFFF, style)
        assertNotNull(svg)
        val doc = parse(svg!!)
        assertEquals(4, doc.getElementsByTagName("path").length + 1) // 3 paths + background rect
        assertTrue(svg.contains("#112233"))
        assertTrue(svg.contains("#AA00BB"))
        assertTrue(svg.contains("fill-rule=\"evenodd\""))
        assertTrue(!svg.contains("NaN"))
    }

    @Test
    fun defaultStyleKeepsTheSimpleSquareSvg() {
        val svg = QrSvg.generate("example.com", null, 0x000000, 0xFFFFFF)!!
        assertTrue(svg.contains("crispEdges"))
        parse(svg)
    }

    @Test
    fun gradientAndTransparentBackgroundAreWrittenToSvg() {
        val style = QrStyle(ModuleShape.LIQUID, gradientEnd = 0x2255CC, transparentBackground = true)
        val svg = QrSvg.generate("https://example.com", null, 0x000000, 0xFFFFFF, style)!!
        parse(svg)
        assertTrue(svg.contains("<linearGradient"))
        assertTrue(svg.contains("url(#g)"))
        assertTrue(!svg.contains("<rect"))
    }
}
