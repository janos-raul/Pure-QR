package com.pureqr.app.util

import com.pureqr.app.model.EyeCenterShape
import com.pureqr.app.model.EyeFrameShape
import com.pureqr.app.model.ModuleShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Where shapes are drawn to: an Android path, a Compose path or SVG text. Units are QR modules. */
interface PathSink {
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float)
    fun close()
}

/**
 * The geometry of every QR shape, written once so the on-screen code, the PNG/PDF and the SVG all
 * look the same. Everything is measured in modules (one dark square of the code is 1 x 1).
 */
object QrShapes {

    private const val K = 0.5522847f // cubic Bezier constant for a quarter circle

    /** A rectangle with a separate rounding (absolute size) for each corner. */
    fun roundedRect(
        s: PathSink, x: Float, y: Float, w: Float, h: Float,
        tl: Float, tr: Float, br: Float, bl: Float
    ) {
        s.moveTo(x + tl, y)
        s.lineTo(x + w - tr, y)
        if (tr > 0f) s.cubicTo(x + w - tr + tr * K, y, x + w, y + tr - tr * K, x + w, y + tr)
        s.lineTo(x + w, y + h - br)
        if (br > 0f) s.cubicTo(x + w, y + h - br + br * K, x + w - br + br * K, y + h, x + w - br, y + h)
        s.lineTo(x + bl, y + h)
        if (bl > 0f) s.cubicTo(x + bl - bl * K, y + h, x, y + h - bl + bl * K, x, y + h - bl)
        s.lineTo(x, y + tl)
        if (tl > 0f) s.cubicTo(x, y + tl - tl * K, x + tl - tl * K, y, x + tl, y)
        s.close()
    }

    private fun polygon(s: PathSink, pts: List<Pair<Float, Float>>) {
        pts.forEachIndexed { i, p -> if (i == 0) s.moveTo(p.first, p.second) else s.lineTo(p.first, p.second) }
        s.close()
    }

    private fun star(s: PathSink, cx: Float, cy: Float, outer: Float, inner: Float, points: Int) {
        val pts = (0 until points * 2).map { i ->
            val r = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + i * PI / points
            (cx + r * cos(a)).toFloat() to (cy + r * sin(a)).toFloat()
        }
        polygon(s, pts)
    }

    /**
     * One data module at column [x], row [y]. [has] tells whether another dark data module sits at a
     * given column and row, so connected styles (liquid, bars) can join their neighbors.
     */
    fun module(s: PathSink, shape: ModuleShape, x: Int, y: Int, has: (Int, Int) -> Boolean = { _, _ -> false }) {
        val fx = x.toFloat()
        val fy = y.toFloat()
        val left = has(x - 1, y)
        val right = has(x + 1, y)
        val up = has(x, y - 1)
        val down = has(x, y + 1)
        when (shape) {
            ModuleShape.SQUARE -> roundedRect(s, fx, fy, 1f, 1f, 0f, 0f, 0f, 0f)
            ModuleShape.ROUNDED -> roundedRect(s, fx, fy, 1f, 1f, 0.3f, 0.3f, 0.3f, 0.3f)
            ModuleShape.DOT -> roundedRect(s, fx + 0.05f, fy + 0.05f, 0.9f, 0.9f, 0.45f, 0.45f, 0.45f, 0.45f)
            ModuleShape.LIQUID -> {
                // A corner is rounded only where no neighbor touches it
                fun r(a: Boolean, b: Boolean) = if (!a && !b) 0.5f else 0f
                roundedRect(s, fx, fy, 1f, 1f, r(left, up), r(right, up), r(right, down), r(left, down))
            }
            ModuleShape.BARS_H -> {
                val l = if (left) 0f else 0.45f
                val r = if (right) 0f else 0.45f
                roundedRect(s, fx, fy + 0.07f, 1f, 0.86f, l, r, r, l)
            }
            ModuleShape.BARS_V -> {
                val t = if (up) 0f else 0.45f
                val b = if (down) 0f else 0.45f
                roundedRect(s, fx + 0.07f, fy, 0.86f, 1f, t, t, b, b)
            }
            ModuleShape.DIAMOND -> {
                val cx = fx + 0.5f
                val cy = fy + 0.5f
                polygon(s, listOf(cx to cy - 0.62f, cx + 0.62f to cy, cx to cy + 0.62f, cx - 0.62f to cy))
            }
            ModuleShape.SMALL -> roundedRect(s, fx + 0.12f, fy + 0.12f, 0.76f, 0.76f, 0.1f, 0.1f, 0.1f, 0.1f)
        }
    }

    /** Corner roundings for an eye, mirrored so the pointed corner faces outward. */
    private fun mirrored(radii: FloatArray, right: Boolean, bottom: Boolean): FloatArray {
        var (tl, tr, br, bl) = radii.toList()
        if (right) { val a = tl; tl = tr; tr = a; val b = bl; bl = br; br = b }
        if (bottom) { val a = tl; tl = bl; bl = a; val b = tr; tr = br; br = b }
        return floatArrayOf(tl, tr, br, bl)
    }

    /** The 7 x 7 ring of an eye whose top-left module is ([x], [y]). Fill it with the even-odd rule. */
    fun eyeFrame(s: PathSink, shape: EyeFrameShape, x: Int, y: Int, right: Boolean, bottom: Boolean) {
        val r = mirrored(shape.radii, right, bottom)
        val fx = x.toFloat()
        val fy = y.toFloat()
        roundedRect(s, fx, fy, 7f, 7f, r[0] * 7f, r[1] * 7f, r[2] * 7f, r[3] * 7f)
        roundedRect(s, fx + 1f, fy + 1f, 5f, 5f, r[0] * 5f, r[1] * 5f, r[2] * 5f, r[3] * 5f)
    }

    /** The 3 x 3 center of an eye whose top-left module is ([x], [y]). */
    fun eyeCenter(s: PathSink, shape: EyeCenterShape, x: Int, y: Int, right: Boolean, bottom: Boolean) {
        val bx = x + 2f
        val by = y + 2f
        val cx = bx + 1.5f
        val cy = by + 1.5f
        when (shape) {
            EyeCenterShape.SQUARE -> roundedRect(s, bx, by, 3f, 3f, 0f, 0f, 0f, 0f)
            EyeCenterShape.ROUNDED -> roundedRect(s, bx, by, 3f, 3f, 0.85f, 0.85f, 0.85f, 0.85f)
            EyeCenterShape.CIRCLE -> roundedRect(s, bx, by, 3f, 3f, 1.5f, 1.5f, 1.5f, 1.5f)
            EyeCenterShape.DROP -> {
                val r = mirrored(floatArrayOf(0f, 0.5f, 0.5f, 0.5f), right, bottom)
                roundedRect(s, bx, by, 3f, 3f, r[0] * 3f, r[1] * 3f, r[2] * 3f, r[3] * 3f)
            }
            // The shapes below are kept plump on purpose: scanners find the corner squares by the
            // 1:1:3:1:1 stripe pattern, which thin stars and crosses break (see QrShapesScanTest).
            EyeCenterShape.SUNBURST -> star(s, cx, cy, 1.65f, 1.45f, 14)
            EyeCenterShape.STAR -> star(s, cx, cy, 1.75f, 1.2f, 5)
            EyeCenterShape.DIAMOND -> polygon(s, listOf(cx to cy - 1.95f, cx + 1.95f to cy, cx to cy + 1.95f, cx - 1.95f to cy))
            EyeCenterShape.CROSS -> polygon(
                s, listOf(
                    bx + 0.45f to by, bx + 2.55f to by, bx + 2.55f to by + 0.45f, bx + 3f to by + 0.45f,
                    bx + 3f to by + 2.55f, bx + 2.55f to by + 2.55f, bx + 2.55f to by + 3f, bx + 0.45f to by + 3f,
                    bx + 0.45f to by + 2.55f, bx to by + 2.55f, bx to by + 0.45f, bx + 0.45f to by + 0.45f
                )
            )
        }
    }

    /** True when module ([x], [y]) belongs to one of the three eyes of a code with [n] modules per side. */
    fun isEye(x: Int, y: Int, n: Int): Boolean =
        (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)

    /** The top-left module and mirror flags of the three eyes. */
    fun eyes(n: Int): List<Triple<Pair<Int, Int>, Boolean, Boolean>> = listOf(
        Triple(0 to 0, false, false),
        Triple((n - 7) to 0, true, false),
        Triple(0 to (n - 7), false, true)
    )
}
