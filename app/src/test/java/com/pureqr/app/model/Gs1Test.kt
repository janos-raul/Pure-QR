package com.pureqr.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Gs1Test {

    @Test fun parsesBracketedParts() {
        val p = Gs1.parse("(01)09501101530003(17)261231(10)ABC123")
        assertNull(p.problem)
        assertEquals(listOf("01", "17", "10"), p.elements.map { it.ai })
        assertEquals("ABC123", p.elements.last().value)
    }

    @Test fun fnc1OnlyAfterVariableLengthValuesThatAreNotLast() {
        val f = Gs1.FNC1
        // (01) and (17) are fixed length: no separator; (10) is last
        assertEquals("010950110153000317261231" + "10ABC123", Gs1.toZxing(Gs1.parse("(01)09501101530003(17)261231(10)ABC123").elements))
        // (10) in the middle is variable length: FNC1 after it
        assertEquals("10ABC123${f}17261231", Gs1.toZxing(Gs1.parse("(10)ABC123(17)261231").elements))
    }

    @Test fun productNumberGetsItsCheckDigit() {
        assertEquals("09501101530003", Gs1.parse("(01)0950110153000").elements.single().value)
        val wrong = Gs1.parse("(01)09501101530004")
        assertTrue(wrong.isError)
        assertTrue(wrong.problem!!.contains("should be 3"))
    }

    @Test fun incompleteInputIsAHintNotAnError() {
        listOf("(", "(0", "(01", "(01)", "(17)2612").forEach {
            val p = Gs1.parse(it)
            assertTrue("$it should not be drawable", p.problem != null)
            assertFalse("$it is only incomplete", p.isError)
        }
    }

    @Test fun badInputIsAnError() {
        assertTrue(Gs1.parse("0109501101530003").isError) // no brackets
        assertTrue(Gs1.parse("(17)26123A").isError) // letters in a date
        assertTrue(Gs1.parse("(17)2612311").isError) // too long
        assertTrue(Gs1.parse("(10)AB C").isError) // space is not allowed
        assertTrue(Gs1.parse("(310)123456").isError) // weight AIs have four digits
    }
}
