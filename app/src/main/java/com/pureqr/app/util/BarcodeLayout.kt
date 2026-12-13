package com.pureqr.app.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.pureqr.app.model.BarcodeKind
import com.pureqr.app.model.Gs1

/**
 * The drawing of a linear barcode, in modules (the width of the narrowest bar): bars, the digits
 * under them, quiet zones and bearer bars. The PNG, PDF and SVG exports all draw this one layout,
 * so they match, and [moduleMm] ties it to a printed size.
 */
data class BarcodeLayout(
    /** Total width, quiet zones (and bearer bars) included. */
    val width: Float,
    /** Total height. */
    val height: Float,
    val bars: List<Bar>,
    val texts: List<TextRun>,
    /** Printed size of one module. */
    val moduleMm: Float
) {
    data class Bar(val x: Float, val y: Float, val w: Float, val h: Float)

    /** [x] is the center of the text, [baseline] its baseline, [size] the font size (em). */
    data class TextRun(val text: String, val x: Float, val baseline: Float, val size: Float)

    val widthMm: Float get() = width * moduleMm
    val heightMm: Float get() = height * moduleMm

    companion object {
        /** Standard module (100% magnification for EAN/UPC); fine for the other formats too. */
        const val DEFAULT_MODULE_MM = 0.33f

        /** Narrower bars than this often fail on phone cameras and cheap scanners. */
        const val THIN_MODULE_MM = 0.25f

        /** The text is drawn this many modules tall (em); about 2.75 mm digits at 0.33 mm modules. */
        private const val TEXT_SIZE = 10f

        /** Monospace digits are about this wide, in em. */
        private const val CHAR_WIDTH = 0.6f

        /** Space above the bars, in modules. */
        private const val TOP = 4f

        /** Space under the bars or the text, in modules. */
        private const val BOTTOM = 3f

        private const val BEARER = 4f

        /**
         * The layout of [content] (as [BarcodeKind.check] returns it) in [kind]. [widthMm] is the
         * printed width, quiet zones included; [barHeightMm] the height of the bars. Null for
         * either means the standard size.
         */
        fun build(
            kind: BarcodeKind,
            content: String,
            showText: Boolean = true,
            widthMm: Float? = null,
            barHeightMm: Float? = null
        ): BarcodeLayout {
            val bits = bitsFor(kind, content)
            val (quietLeft, quietRight) = quietZones(kind)
            val bearer = if (kind == BarcodeKind.ITF_14) BEARER else 0f
            val width = bearer + quietLeft + bits.size + quietRight + bearer
            val moduleMm = widthMm?.let { it / width } ?: DEFAULT_MODULE_MM
            val barH = (barHeightMm ?: defaultBarHeightMm(kind)) / moduleMm

            val left = bearer + quietLeft
            val top = TOP + bearer
            val bars = mutableListOf<BarcodeLayout.Bar>()
            val texts = mutableListOf<TextRun>()
            val guards = if (showText && kind.isRetail) guardModules(kind, bits.size) else emptySet()
            val guardDrop = TEXT_SIZE / 2
            var x = 0
            while (x < bits.size) {
                if (bits[x]) {
                    val start = x
                    while (x < bits.size && bits[x]) x++
                    val long = start in guards
                    bars += Bar(left + start, top, (x - start).toFloat(), barH + if (long) guardDrop else 0f)
                } else {
                    x++
                }
            }

            var bottom = top + barH
            if (bearer > 0) {
                // A box around the bars and their quiet zones keeps a skewed scan line from reading half a code
                bars += Bar(0f, TOP, width, bearer)
                bars += Bar(0f, bottom, width, bearer)
                bars += Bar(0f, TOP, bearer, bottom + bearer - TOP)
                bars += Bar(width - bearer, TOP, bearer, bottom + bearer - TOP)
                bottom += bearer
            }

            if (showText) {
                if (kind.isRetail) {
                    texts += retailText(kind, content, left, bits.size, bottom)
                } else {
                    val shown = content
                    val room = width - 2f
                    val size = minOf(TEXT_SIZE, room / (CHAR_WIDTH * shown.length).coerceAtLeast(1f))
                    texts += TextRun(shown, width / 2, bottom + 1.5f + size * 0.75f, size)
                }
                bottom = texts.maxOf { it.baseline } + 0.25f * TEXT_SIZE
            }
            return BarcodeLayout(width, bottom + BOTTOM, bars, texts, moduleMm)
        }

        /** The standard bar height of each format, in mm. */
        fun defaultBarHeightMm(kind: BarcodeKind): Float = when (kind) {
            BarcodeKind.EAN_13, BarcodeKind.ISBN, BarcodeKind.UPC_A, BarcodeKind.UPC_E -> 22.85f
            BarcodeKind.EAN_8 -> 18.23f
            BarcodeKind.ITF_14 -> 32f
            else -> 15f
        }

        /** The modules ZXing draws for [content]: bars are true, spaces false. */
        fun bitsFor(kind: BarcodeKind, content: String): BooleanArray {
            val hints = mapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to 0)
            // A leading FNC1 is what makes a Code 128 a GS1-128
            val text = if (kind == BarcodeKind.GS1_128) Gs1.FNC1 + Gs1.toZxing(Gs1.parse(content).elements) else content
            val matrix = MultiFormatWriter().encode(text, kind.format, 0, 0, hints)
            return BooleanArray(matrix.width) { matrix.get(it, 0) }
        }

        /** Blank space each side, in modules: the standard minimum for each format. */
        private fun quietZones(kind: BarcodeKind): Pair<Float, Float> = when (kind.format) {
            BarcodeFormat.EAN_13 -> 11f to 7f
            BarcodeFormat.EAN_8 -> 7f to 7f
            BarcodeFormat.UPC_A -> 9f to 9f
            BarcodeFormat.UPC_E -> 9f to 7f
            else -> 10f to 10f
        }

        /** Where the guard bars start (and, for UPC-A, the bars of its first and last digit). */
        private fun guardModules(kind: BarcodeKind, size: Int): Set<Int> {
            val starts = mutableSetOf<Int>()
            fun span(from: Int, to: Int) { for (i in from..to) starts += i }
            when (kind.format) {
                BarcodeFormat.EAN_13 -> { span(0, 2); span(45, 49); span(92, 94) }
                BarcodeFormat.EAN_8 -> { span(0, 2); span(31, 35); span(64, 66) }
                BarcodeFormat.UPC_A -> { span(0, 9); span(45, 49); span(85, 94) }
                BarcodeFormat.UPC_E -> { span(0, 2); span(45, size - 1) }
                else -> {}
            }
            return starts
        }

        /** Digits in their standard places: grouped under each half, the outer ones beside the bars. */
        private fun retailText(kind: BarcodeKind, code: String, left: Float, size: Int, barBottom: Float): List<TextRun> {
            val baseline = barBottom + 1f + TEXT_SIZE * 0.75f
            val small = TEXT_SIZE * 0.8f
            fun group(text: String, from: Int, to: Int) = TextRun(text, left + (from + to) / 2f, baseline, TEXT_SIZE)
            fun outside(text: String, x: Float) = TextRun(text, x, baseline, small)
            return when (kind.format) {
                BarcodeFormat.EAN_13 -> listOf(
                    outside(code.substring(0, 1), left - 5f),
                    group(code.substring(1, 7), 3, 45),
                    group(code.substring(7, 13), 50, 92)
                )
                BarcodeFormat.EAN_8 -> listOf(group(code.substring(0, 4), 3, 31), group(code.substring(4, 8), 36, 64))
                BarcodeFormat.UPC_A -> listOf(
                    outside(code.substring(0, 1), left - 4.5f),
                    group(code.substring(1, 6), 10, 45),
                    group(code.substring(6, 11), 50, 85),
                    outside(code.substring(11, 12), left + size + 4.5f)
                )
                BarcodeFormat.UPC_E -> listOf(
                    outside(code.substring(0, 1), left - 4.5f),
                    group(code.substring(1, 7), 3, 45),
                    outside(code.substring(7, 8), left + size + 3.5f)
                )
                else -> emptyList()
            }
        }
    }
}
