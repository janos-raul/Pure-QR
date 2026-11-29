package com.pureqr.app.model

/** Shape of the data modules (the small squares) of a QR code. */
enum class ModuleShape(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    DOT("Dots"),
    LIQUID("Liquid"),
    BARS_H("Horizontal bars"),
    BARS_V("Vertical bars"),
    DIAMOND("Diamonds"),
    SMALL("Small squares")
}

/**
 * Outer ring of the three big corner squares. [radii] are the corner roundings as a fraction of the
 * side (top-left, top-right, bottom-right, bottom-left) for the top-left eye; the other eyes are
 * mirrored so the pointed corner always faces the outside of the code.
 */
enum class EyeFrameShape(val label: String, val radii: FloatArray) {
    SQUARE("Square", floatArrayOf(0f, 0f, 0f, 0f)),
    SOFT("Soft", floatArrayOf(0.12f, 0.12f, 0.12f, 0.12f)),
    ROUNDED("Rounded", floatArrayOf(0.28f, 0.28f, 0.28f, 0.28f)),
    CIRCLE("Circle", floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)),
    DROP("Drop", floatArrayOf(0f, 0.4f, 0.4f, 0.4f)),
    LEAF("Leaf", floatArrayOf(0f, 0.5f, 0f, 0.5f)),
    PETAL("Petal", floatArrayOf(0.5f, 0f, 0.5f, 0f)),
    CORNER("Corner", floatArrayOf(0.35f, 0f, 0f, 0f))
}

/** Inner block of the three big corner squares. */
enum class EyeCenterShape(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    DROP("Drop"),
    SUNBURST("Sunburst"),
    STAR("Star"),
    DIAMOND("Diamond"),
    CROSS("Cross")
}

/**
 * How the code itself is drawn. A null eye color means "same as the code color". With a
 * [gradientEnd] color the code (and any eye without its own color) fades from the code color to it.
 */
data class QrStyle(
    val module: ModuleShape = ModuleShape.SQUARE,
    val eyeFrame: EyeFrameShape = EyeFrameShape.SQUARE,
    val eyeCenter: EyeCenterShape = EyeCenterShape.SQUARE,
    val eyeFrameColor: Int? = null,
    val eyeCenterColor: Int? = null,
    val gradientEnd: Int? = null,
    val transparentBackground: Boolean = false
)

/** Fonts for the phrase under a code ("SCAN ME"). [family] is an Android system font family. */
enum class PhraseFont(val label: String, val family: String, val bold: Boolean) {
    SANS("Sans", "sans-serif", true),
    SERIF("Serif", "serif", true),
    MONO("Mono", "monospace", true),
    CONDENSED("Condensed", "sans-serif-condensed", true),
    BLACK("Black", "sans-serif-black", false),
    CASUAL("Casual", "casual", false),
    CURSIVE("Cursive", "cursive", false)
}
