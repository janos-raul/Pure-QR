package com.pureqr.app.model

import com.google.zxing.BarcodeFormat

/** How a code is drawn: stripes with the text below, a square symbol, or a wide stacked symbol. */
enum class BarcodeShape { BARS, SQUARE, WIDE }

/** What the user typed, after checking it against the rules of a format. */
data class BarcodeInput(
    /** The exact text to encode (check digit added where needed), or null when it cannot be drawn yet. */
    val content: String?,
    /** A hint or problem to show under the field. */
    val message: String?,
    val isError: Boolean
)

/** The barcode formats the generator offers, with the input rules of each. */
enum class BarcodeKind(
    val label: String,
    val format: BarcodeFormat,
    val shape: BarcodeShape,
    val maxLength: Int,
    val hint: String,
    val digitsOnly: Boolean = false
) {
    CODE_128("Code 128", BarcodeFormat.CODE_128, BarcodeShape.BARS, 48, "Letters, numbers and symbols."),
    EAN_13("EAN-13", BarcodeFormat.EAN_13, BarcodeShape.BARS, 13, "12 digits; the check digit is added for you. Or all 13.", true),
    UPC_A("UPC-A", BarcodeFormat.UPC_A, BarcodeShape.BARS, 12, "11 digits; the check digit is added for you. Or all 12.", true),
    EAN_8("EAN-8", BarcodeFormat.EAN_8, BarcodeShape.BARS, 8, "7 digits; the check digit is added for you. Or all 8.", true),
    CODE_39("Code 39", BarcodeFormat.CODE_39, BarcodeShape.BARS, 40, "Capital letters, numbers and - . \$ / + % space."),
    ITF("ITF", BarcodeFormat.ITF, BarcodeShape.BARS, 40, "Digits only, and an even number of them.", true),
    DATA_MATRIX("Data Matrix", BarcodeFormat.DATA_MATRIX, BarcodeShape.SQUARE, 300, "Any text."),
    AZTEC("Aztec", BarcodeFormat.AZTEC, BarcodeShape.SQUARE, 300, "Any text."),
    PDF_417("PDF417", BarcodeFormat.PDF_417, BarcodeShape.WIDE, 300, "Any text.");

    /** True for the 2D symbols. */
    val is2D: Boolean get() = shape != BarcodeShape.BARS

    /** Removes characters this format cannot hold and cuts the text to its maximum length. */
    fun sanitize(input: String): String {
        val kept = when {
            digitsOnly -> input.filter { it in '0'..'9' }
            this == CODE_39 -> input.uppercase().filter { it in CODE_39_CHARS }
            this == CODE_128 -> input.filter { it.code in 32..126 }
            else -> input
        }
        return kept.take(maxLength)
    }

    /** Checks the text and returns what to encode. */
    fun check(input: String): BarcodeInput {
        if (input.isEmpty()) return BarcodeInput(null, hint, false)
        return when (this) {
            EAN_13 -> checkDigits(input, 12)
            UPC_A -> checkDigits(input, 11)
            EAN_8 -> checkDigits(input, 7)
            ITF -> if (input.length % 2 == 0) BarcodeInput(input, hint, false)
            else BarcodeInput(null, "Add one more digit: ITF needs an even number.", false)
            else -> BarcodeInput(input, null, false)
        }
    }

    /** [dataLength] digits get their check digit appended; one more digit must already be correct. */
    private fun checkDigits(input: String, dataLength: Int): BarcodeInput {
        return when (input.length) {
            dataLength -> BarcodeInput(input + checkDigit(input), hint, false)
            dataLength + 1 -> {
                val expected = checkDigit(input.dropLast(1))
                if (input.last() == expected) BarcodeInput(input, hint, false)
                else BarcodeInput(null, "The last digit should be $expected. Remove it and it is added for you.", true)
            }
            else -> BarcodeInput(null, "${input.length}/$dataLength digits. $hint", false)
        }
    }

    companion object {
        private const val CODE_39_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-. \$/+%"

        /** EAN/UPC check digit: from the right, digits alternate weights 3 and 1, starting with 3. */
        fun checkDigit(digits: String): Char {
            val sum = digits.reversed().mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 3 else 1 }.sum()
            return '0' + (10 - sum % 10) % 10
        }

        /** The kind for a format reported by the scanner, or null if the app cannot generate it. */
        fun fromMlKitFormat(mlKitFormat: Int): BarcodeKind? = when (mlKitFormat) {
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_128 -> CODE_128
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_39 -> CODE_39
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13 -> EAN_13
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_8 -> EAN_8
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A -> UPC_A
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_ITF -> ITF
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_DATA_MATRIX -> DATA_MATRIX
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_AZTEC -> AZTEC
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_PDF417 -> PDF_417
            else -> null
        }
    }
}

/** A scanned or saved barcode: its text and format. */
data class BarcodeData(val content: String, val kind: BarcodeKind = BarcodeKind.CODE_128)
