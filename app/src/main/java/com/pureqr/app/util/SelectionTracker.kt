package com.pureqr.app.util

import kotlin.math.hypot

/** Where a detected code sits in the camera image. */
data class CodePosition(val text: String, val x: Float, val y: Float)

/**
 * Follows the code the user picked from one camera frame to the next. Codes are matched by text,
 * and when several carry the same text the one nearest to where it was wins, so only that one is
 * highlighted instead of every copy.
 */
object SelectionTracker {

    /** Index in [candidates] of the new position of [selected], or null if its text is not in view. */
    fun nearestIndex(selected: CodePosition, candidates: List<CodePosition>): Int? =
        candidates.withIndex()
            .filter { it.value.text == selected.text }
            .minByOrNull { hypot(it.value.x - selected.x, it.value.y - selected.y) }
            ?.index
}
