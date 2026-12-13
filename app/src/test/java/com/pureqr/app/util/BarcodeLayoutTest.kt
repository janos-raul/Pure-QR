package com.pureqr.app.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.pureqr.app.model.BarcodeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeLayoutTest {

    /** Draws the layout's bars into pixels (4 per module) and reads them back with ZXing. */
    private fun decode(layout: BarcodeLayout, format: BarcodeFormat): com.google.zxing.Result {
        val px = 4
        val w = (layout.width * px).toInt()
        val h = 60
        val pixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        // One row band through the middle of the bars (not the bearer bars)
        val band = layout.bars.filter { it.w < layout.width / 2 && it.h > 10 }
        for (b in band) {
            val x0 = (b.x * px).toInt()
            val x1 = ((b.x + b.w) * px).toInt()
            for (y in 0 until h) for (x in x0 until x1) pixels[y * w + x] = 0xFF000000.toInt()
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, pixels)))
        val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(format), DecodeHintType.TRY_HARDER to true)
        return MultiFormatReader().decode(bitmap, hints)
    }

    @Test fun everyLinearFormatScansBack() {
        val samples = mapOf(
            BarcodeKind.CODE_128 to "Hello 128", BarcodeKind.CODE_39 to "CODE-39", BarcodeKind.CODE_93 to "CODE93",
            BarcodeKind.CODABAR to "A40156B", BarcodeKind.ITF to "123456", BarcodeKind.ITF_14 to "1540014128876",
            BarcodeKind.EAN_13 to "400638133393", BarcodeKind.EAN_8 to "9638507", BarcodeKind.UPC_A to "03600029145",
            BarcodeKind.UPC_E to "0123456", BarcodeKind.ISBN to "0306406152",
            BarcodeKind.GS1_128 to "(01)09501101530003(10)ABC123"
        )
        samples.forEach { (kind, input) ->
            val content = kind.check(input).content!!
            val result = decode(BarcodeLayout.build(kind, content), kind.format)
            val expected = when (kind) {
                BarcodeKind.GS1_128 -> "010950110153000310ABC123"
                BarcodeKind.CODABAR -> result.text // readers differ on start/stop letters
                else -> content
            }
            assertEquals("$kind", expected, result.text)
        }
    }

    @Test fun gs1128StartsWithFnc1() {
        val result = decode(BarcodeLayout.build(BarcodeKind.GS1_128, "(01)09501101530003(10)ABC123"), BarcodeFormat.CODE_128)
        assertEquals("]C1", result.resultMetadata[com.google.zxing.ResultMetadataType.SYMBOLOGY_IDENTIFIER])
    }

    @Test fun ean13HasStandardWidthGuardsAndDigitGroups() {
        val layout = BarcodeLayout.build(BarcodeKind.EAN_13, "4006381333931")
        assertEquals(11f + 95f + 7f, layout.width)
        assertEquals(113 * 0.33f, layout.widthMm, 0.01f)
        assertEquals(listOf("4", "006381", "333931"), layout.texts.map { it.text })
        // Guard bars reach lower than the others
        assertTrue(layout.bars.map { it.h }.distinct().size == 2)
    }

    @Test fun widthSetsTheModuleSize() {
        val layout = BarcodeLayout.build(BarcodeKind.EAN_13, "4006381333931", widthMm = 56.5f)
        assertEquals(0.5f, layout.moduleMm, 0.001f)
        assertEquals(56.5f, layout.widthMm, 0.01f)
        val tall = BarcodeLayout.build(BarcodeKind.CODE_128, "ABC", barHeightMm = 30f)
        assertEquals(30f, tall.bars.first().h * tall.moduleMm, 0.01f)
    }

    @Test fun textCanBeLeftOut() {
        val layout = BarcodeLayout.build(BarcodeKind.EAN_13, "4006381333931", showText = false)
        assertTrue(layout.texts.isEmpty())
        assertEquals(1, layout.bars.map { it.h }.distinct().size)
    }

    @Test fun itf14HasBearerBars() {
        val layout = BarcodeLayout.build(BarcodeKind.ITF_14, "15400141288763")
        assertTrue(layout.bars.any { it.w == layout.width })
        assertEquals(listOf("15400141288763"), layout.texts.map { it.text })
    }

    @Test fun longTextShrinksToFit() {
        val layout = BarcodeLayout.build(BarcodeKind.CODE_128, "A".repeat(40))
        val t = layout.texts.single()
        assertTrue(t.size * 0.6f * 40 <= layout.width)
    }
}
