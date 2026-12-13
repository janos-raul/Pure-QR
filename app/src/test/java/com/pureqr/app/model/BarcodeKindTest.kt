package com.pureqr.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeKindTest {

    @Test fun checkDigitsMatchKnownCodes() {
        assertEquals('1', BarcodeKind.checkDigit("400638133393"))   // EAN-13 4006381333931
        assertEquals('2', BarcodeKind.checkDigit("03600029145"))    // UPC-A 036000291452
        assertEquals('4', BarcodeKind.checkDigit("9638507"))        // EAN-8 96385074
    }

    @Test fun ean13AddsTheCheckDigit() {
        val r = BarcodeKind.EAN_13.check("400638133393")
        assertEquals("4006381333931", r.content)
        assertFalse(r.isError)
    }

    @Test fun ean13AcceptsACorrectFullCode() {
        assertEquals("4006381333931", BarcodeKind.EAN_13.check("4006381333931").content)
    }

    @Test fun ean13RejectsAWrongCheckDigit() {
        val r = BarcodeKind.EAN_13.check("4006381333930")
        assertNull(r.content)
        assertTrue(r.isError)
        assertTrue(r.message!!.contains("should be 1"))
    }

    @Test fun incompleteInputGivesNoCodeAndNoError() {
        val r = BarcodeKind.EAN_13.check("4006")
        assertNull(r.content)
        assertFalse(r.isError)
        assertTrue(r.message!!.contains("4/12"))
        assertTrue(r.message!!.contains("type 8 more"))
    }

    @Test fun upcAAndEan8() {
        assertEquals("036000291452", BarcodeKind.UPC_A.check("03600029145").content)
        assertEquals("96385074", BarcodeKind.EAN_8.check("9638507").content)
    }

    @Test fun emptyDigitFormatsSayAllDigitsAreNeeded() {
        val r = BarcodeKind.EAN_13.check("")
        assertNull(r.content)
        assertTrue(r.message!!.contains("all 12 digits"))
        assertTrue(BarcodeKind.UPC_A.check("").message!!.contains("all 11 digits"))
        assertTrue(BarcodeKind.EAN_8.check("").message!!.contains("all 7 digits"))
    }

    @Test fun counterLeavesOutTheCheckDigitUntilTyped() {
        assertEquals(12, BarcodeKind.EAN_13.counterLimit(5))
        assertEquals(13, BarcodeKind.EAN_13.counterLimit(13))
        assertEquals(7, BarcodeKind.EAN_8.counterLimit(0))
        assertEquals(48, BarcodeKind.CODE_128.counterLimit(5))
    }

    @Test fun itfNeedsAnEvenNumberOfDigits() {
        assertEquals("1234", BarcodeKind.ITF.check("1234").content)
        assertNull(BarcodeKind.ITF.check("123").content)
    }

    @Test fun sanitizeKeepsOnlyWhatAFormatCanHold() {
        assertEquals("123456", BarcodeKind.EAN_13.sanitize("12ab34-56"))
        assertEquals("AB-12", BarcodeKind.CODE_39.sanitize("ab-12!"))
        assertEquals("abc 123", BarcodeKind.CODE_128.sanitize("abc 123\u00E9"))
        assertEquals(13, BarcodeKind.EAN_13.sanitize("1".repeat(40)).length)
    }

    @Test fun freeTextFormatsPassThrough() {
        assertEquals("Hello, World", BarcodeKind.DATA_MATRIX.check("Hello, World").content)
        assertEquals("anything", BarcodeKind.PDF_417.check("anything").content)
    }

    @Test fun upcEAddsTheCheckDigitOfItsUpcANumber() {
        // UPC-E 01234565 stands for UPC-A 012345000065; 04252614 for 042100005264
        assertEquals("01234565", BarcodeKind.UPC_E.check("0123456").content)
        assertEquals("04252614", BarcodeKind.UPC_E.check("0425261").content)
        assertEquals("04252614", BarcodeKind.UPC_E.check("04252614").content)
        assertTrue(BarcodeKind.UPC_E.check("04252610").message!!.contains("should be 4"))
    }

    @Test fun upcEStartsWithZeroOrOne() {
        val r = BarcodeKind.UPC_E.check("2123456")
        assertNull(r.content)
        assertTrue(r.isError)
    }

    @Test fun codabarStartAndStopLettersComeInPairs() {
        assertEquals("12-34", BarcodeKind.CODABAR.check("12-34").content)
        assertEquals("A12B", BarcodeKind.CODABAR.check("A12B").content)
        val open = BarcodeKind.CODABAR.check("A12")
        assertNull(open.content)
        assertFalse(open.isError)
        val middle = BarcodeKind.CODABAR.check("1A2")
        assertNull(middle.content)
        assertTrue(middle.isError)
        assertEquals("A12:B", BarcodeKind.CODABAR.sanitize("a12:bx"))
    }

    @Test fun code93TakesPrintableText() {
        assertEquals("Code 93!", BarcodeKind.CODE_93.sanitize("Code 93!\u00E9"))
    }

    @Test fun everyFormatIsInOneGroup() {
        assertEquals(BarcodeKind.entries.toSet(), BarcodeKind.grouped.flatMap { it.second }.toSet())
        assertEquals(BarcodeKind.entries.size, BarcodeKind.grouped.sumOf { it.second.size })
    }

    @Test fun everyFormatDrawsWhatItsCheckAccepts() {
        val samples = mapOf(
            BarcodeKind.CODE_128 to "Hello 128", BarcodeKind.CODE_39 to "CODE-39", BarcodeKind.CODE_93 to "Code 93!",
            BarcodeKind.CODABAR to "A40156B", BarcodeKind.ITF to "1234", BarcodeKind.EAN_13 to "400638133393",
            BarcodeKind.EAN_8 to "9638507", BarcodeKind.UPC_A to "03600029145", BarcodeKind.UPC_E to "0123456",
            BarcodeKind.DATA_MATRIX to "dm", BarcodeKind.AZTEC to "az", BarcodeKind.PDF_417 to "pdf",
            BarcodeKind.ISBN to "0306406152", BarcodeKind.ITF_14 to "1540014128876",
            BarcodeKind.GS1_128 to "(01)09501101530003(17)261231(10)ABC123"
        )
        assertEquals(BarcodeKind.entries.toSet(), samples.keys)
        samples.forEach { (kind, input) ->
            val content = kind.check(input).content
            assertTrue("$kind refused $input", content != null)
            if (kind.shape == BarcodeShape.BARS) {
                assertTrue("$kind drew nothing", com.pureqr.app.util.BarcodeLayout.build(kind, content!!).bars.isNotEmpty())
            } else {
                val matrix = com.google.zxing.MultiFormatWriter().encode(content, kind.format, 200, 100)
                assertTrue("$kind drew nothing", matrix.width > 0)
            }
        }
    }

    @Test fun isbn10BecomesItsEan13() {
        // ISBN 0-306-40615-2 is EAN 9780306406157
        assertEquals("9780306406157", BarcodeKind.ISBN.check("0306406152").content)
        assertEquals("9780306406157", BarcodeKind.ISBN.check("030640615").content)
        assertEquals("9780306406157", BarcodeKind.ISBN.sanitize("0-306-40615-2").let { BarcodeKind.ISBN.check(it).content })
        // X stands for 10: ISBN 0-8044-2957-X
        assertEquals("9780804429573", BarcodeKind.ISBN.check("080442957X").content)
        assertTrue(BarcodeKind.ISBN.check("0306406153").isError)
    }

    @Test fun isbn13KeepsItsPrefix() {
        assertEquals("9780306406157", BarcodeKind.ISBN.check("978030640615").content)
        assertEquals("9780306406157", BarcodeKind.ISBN.check("9780306406157").content)
        val inProgress = BarcodeKind.ISBN.check("97803064")
        assertNull(inProgress.content)
        assertFalse(inProgress.isError)
        assertTrue(BarcodeKind.ISBN.check("123456789012").isError)
    }

    @Test fun itf14AddsTheGtinCheckDigit() {
        assertEquals("15400141288763", BarcodeKind.ITF_14.check("1540014128876").content)
        assertTrue(BarcodeKind.ITF_14.check("15400141288760").isError)
    }

    @Test fun gs1128KeepsTheBracketedForm() {
        val r = BarcodeKind.GS1_128.check("(01)0950110153000(10)ABC123")
        assertEquals("(01)09501101530003(10)ABC123", r.content)
    }

    @Test fun shapesAreRight() {
        assertFalse(BarcodeKind.CODE_128.is2D)
        assertTrue(BarcodeKind.DATA_MATRIX.is2D)
        assertEquals(BarcodeShape.WIDE, BarcodeKind.PDF_417.shape)
    }
}
