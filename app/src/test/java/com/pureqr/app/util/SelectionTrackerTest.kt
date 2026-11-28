package com.pureqr.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionTrackerTest {

    private fun pos(text: String, x: Float, y: Float) = CodePosition(text, x, y)

    @Test fun picksTheCopyNearestToWhereItWas() {
        val selected = pos("Pure-QR 128", 100f, 100f)
        val frame = listOf(pos("Pure-QR 128", 600f, 500f), pos("Pure-QR 128", 110f, 95f), pos("Pure-QR 128", 300f, 300f))
        assertEquals(1, SelectionTracker.nearestIndex(selected, frame))
    }

    @Test fun followsTheCodeWhenTheCameraMoves() {
        val selected = pos("A", 100f, 100f)
        val moved = listOf(pos("A", 140f, 120f), pos("A", 700f, 700f))
        assertEquals(0, SelectionTracker.nearestIndex(selected, moved))
    }

    @Test fun ignoresCodesWithOtherText() {
        val selected = pos("A", 100f, 100f)
        val frame = listOf(pos("B", 101f, 101f), pos("A", 900f, 900f))
        assertEquals(1, SelectionTracker.nearestIndex(selected, frame))
    }

    @Test fun nullWhenTheTextIsNoLongerInView() {
        assertNull(SelectionTracker.nearestIndex(pos("A", 0f, 0f), listOf(pos("B", 0f, 0f))))
        assertNull(SelectionTracker.nearestIndex(pos("A", 0f, 0f), emptyList()))
    }
}
