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
    }

    @Test fun upcAAndEan8() {
        assertEquals("036000291452", BarcodeKind.UPC_A.check("03600029145").content)
        assertEquals("96385074", BarcodeKind.EAN_8.check("9638507").content)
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

    @Test fun shapesAreRight() {
        assertFalse(BarcodeKind.CODE_128.is2D)
        assertTrue(BarcodeKind.DATA_MATRIX.is2D)
        assertEquals(BarcodeShape.WIDE, BarcodeKind.PDF_417.shape)
    }
}
