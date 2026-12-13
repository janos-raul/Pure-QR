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

/** How the format picker groups the formats. */
enum class BarcodeGroup(val label: String) {
    GENERAL("General and logistics"),
    PRODUCTS("Products (retail)"),
    TWO_D("2D")
}

/**
 * The barcode formats the generator offers, with the input rules of each. History stores the
 * constant's name, so names must never change; new formats can be added anywhere.
 */
enum class BarcodeKind(
    val label: String,
    val format: BarcodeFormat,
    val shape: BarcodeShape,
    val group: BarcodeGroup,
    /** What the format is used for, shown in the format picker. */
    val use: String,
    val maxLength: Int,
    val hint: String,
    val digitsOnly: Boolean = false
) {
    CODE_128("Code 128", BarcodeFormat.CODE_128, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Any text: shipping, labels, inventory", 48, "Letters, numbers and symbols."),
    GS1_128("GS1-128", BarcodeFormat.CODE_128, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Product number, batch, expiry date: shipping labels", 90,
        "Parts as (AI)value, e.g. (01)09501101530003(10)ABC123. A 13-digit (01) gets its check digit."),
    CODE_39("Code 39", BarcodeFormat.CODE_39, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Industry, ID badges, automotive", 40, "Capital letters, numbers and - . \$ / + % space."),
    CODE_93("Code 93", BarcodeFormat.CODE_93, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "A more compact Code 39: logistics, postal", 40, "Letters, numbers and symbols."),
    CODABAR("Codabar", BarcodeFormat.CODABAR, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Libraries, blood banks, parcels", 40,
        "Digits and - \$ : / . + Start and stop letters A to D are optional, at both ends."),
    ITF("ITF", BarcodeFormat.ITF, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Pairs of digits: warehouses, industry", 40, "Digits only, and an even number of them.", true),
    ITF_14("ITF-14", BarcodeFormat.ITF, BarcodeShape.BARS, BarcodeGroup.GENERAL,
        "Cartons and cases (GTIN-14), with bearer bars", 14,
        "Needs all 13 digits to draw. The 14th, the check digit, is added for you.", true),
    EAN_13("EAN-13", BarcodeFormat.EAN_13, BarcodeShape.BARS, BarcodeGroup.PRODUCTS,
        "Products worldwide, books (ISBN)", 13,
        "Needs all 12 digits to draw. The 13th, the check digit, is added for you.", true),
    EAN_8("EAN-8", BarcodeFormat.EAN_8, BarcodeShape.BARS, BarcodeGroup.PRODUCTS,
        "Small products", 8, "Needs all 7 digits to draw. The 8th, the check digit, is added for you.", true),
    UPC_A("UPC-A", BarcodeFormat.UPC_A, BarcodeShape.BARS, BarcodeGroup.PRODUCTS,
        "Products in North America", 12,
        "Needs all 11 digits to draw. The 12th, the check digit, is added for you.", true),
    UPC_E("UPC-E", BarcodeFormat.UPC_E, BarcodeShape.BARS, BarcodeGroup.PRODUCTS,
        "Small products in North America", 8,
        "Needs all 7 digits to draw, starting with 0 or 1. The 8th, the check digit, is added for you.", true),
    ISBN("ISBN", BarcodeFormat.EAN_13, BarcodeShape.BARS, BarcodeGroup.PRODUCTS,
        "Books: an ISBN-10 or ISBN-13 becomes its EAN-13", 13,
        "Type an ISBN-10 or ISBN-13 (hyphens are dropped). The check digit is added for you.", true),
    DATA_MATRIX("Data Matrix", BarcodeFormat.DATA_MATRIX, BarcodeShape.SQUARE, BarcodeGroup.TWO_D,
        "Small parts, electronics, healthcare", 300, "Any text."),
    AZTEC("Aztec", BarcodeFormat.AZTEC, BarcodeShape.SQUARE, BarcodeGroup.TWO_D,
        "Tickets and boarding passes", 300, "Any text."),
    PDF_417("PDF417", BarcodeFormat.PDF_417, BarcodeShape.WIDE, BarcodeGroup.TWO_D,
        "ID cards, boarding passes: lots of text", 300, "Any text.");

    /** True for the 2D symbols. */
    val is2D: Boolean get() = shape != BarcodeShape.BARS

    /** True for EAN/UPC: the last digit is a check digit the app can add. */
    val hasCheckDigit: Boolean get() = this == EAN_13 || this == UPC_A || this == EAN_8 || this == UPC_E || this == ITF_14

    /** Retail symbols: digits printed in groups under the bars, guard bars drawn longer. */
    val isRetail: Boolean get() = format == BarcodeFormat.EAN_13 || format == BarcodeFormat.EAN_8 ||
        format == BarcodeFormat.UPC_A || format == BarcodeFormat.UPC_E

    /** The length to show in the counter: without the check digit until the user types it. */
    fun counterLimit(length: Int): Int = if (hasCheckDigit && length < maxLength) maxLength - 1 else maxLength

    /** Removes characters this format cannot hold and cuts the text to its maximum length. */
    fun sanitize(input: String): String {
        val kept = when {
            this == ISBN -> input.uppercase().filter { it in '0'..'9' || it == 'X' }
            digitsOnly -> input.filter { it in '0'..'9' }
            this == CODE_39 -> input.uppercase().filter { it in CODE_39_CHARS }
            this == CODE_128 || this == CODE_93 -> input.filter { it.code in 32..126 }
            this == GS1_128 -> input.filter { it.code in 33..126 }
            this == CODABAR -> input.uppercase().filter { it in CODABAR_CHARS || it in CODABAR_GUARDS }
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
            ITF_14 -> checkDigits(input, 13)
            ISBN -> checkIsbn(input)
            GS1_128 -> Gs1.parse(input).let {
                if (it.problem != null) BarcodeInput(null, it.problem, it.isError)
                else BarcodeInput(Gs1.humanReadable(it.elements), hint, false)
            }
            UPC_E -> if (input.first() == '0' || input.first() == '1') checkDigits(input, 7, ::upcECheckDigit)
            else BarcodeInput(null, "UPC-E starts with 0 or 1.", true)
            CODABAR -> checkCodabar(input)
            ITF -> if (input.length % 2 == 0) BarcodeInput(input, hint, false)
            else BarcodeInput(null, "Add one more digit: ITF needs an even number.", false)
            else -> BarcodeInput(input, null, false)
        }
    }

    /** [dataLength] digits get their check digit appended; one more digit must already be correct. */
    private fun checkDigits(input: String, dataLength: Int, digitFor: (String) -> Char = ::checkDigit): BarcodeInput {
        return when (input.length) {
            dataLength -> BarcodeInput(input + digitFor(input), hint, false)
            dataLength + 1 -> {
                val expected = digitFor(input.dropLast(1))
                if (input.last() == expected) BarcodeInput(input, hint, false)
                else BarcodeInput(null, "The last digit should be $expected. Remove it and it is added for you.", true)
            }
            else -> {
                val missing = dataLength - input.length
                BarcodeInput(null, "${input.length}/$dataLength digits: type $missing more to draw the code.", false)
            }
        }
    }

    /**
     * ISBN: an ISBN-10 (9 digits, or 10 with its own check digit, X for 10) becomes 978 and its first
     * nine digits; an ISBN-13 starts with 978 or 979. Both end with the EAN-13 check digit.
     */
    private fun checkIsbn(input: String): BarcodeInput {
        val xAt = input.indexOf('X')
        if (xAt >= 0 && (xAt != 9 || input.length != 10)) {
            return BarcodeInput(null, "X can only be the last character of an ISBN-10.", true)
        }
        val isbn13Start = input.startsWith("978") || input.startsWith("979")
        val n = input.length
        if (n == 10 && isbn10Valid(input)) return BarcodeInput(ean13Of(input.take(9)), hint, false)
        if (isbn13Start && n < 12) return BarcodeInput(null, "$n/12 digits of an ISBN-13: type ${12 - n} more.", false)
        return when (n) {
            9 -> BarcodeInput(ean13Of(input), hint, false)
            10 -> {
                val expected = isbn10CheckChar(input.take(9))
                BarcodeInput(null, "The last character of this ISBN-10 should be $expected.", true)
            }
            12, 13 -> if (!isbn13Start) BarcodeInput(null, "An ISBN-13 starts with 978 or 979.", true)
            else checkDigits(input, 12)
            11 -> BarcodeInput(null, "An ISBN has 10 or 13 digits.", true)
            else -> BarcodeInput(null, "$n digits: an ISBN-10 has 10, an ISBN-13 has 13.", false)
        }
    }

    /** Codabar: the start and stop letters A to D come as a pair, at both ends, or not at all. */
    private fun checkCodabar(input: String): BarcodeInput {
        val guards = input.indices.filter { input[it] in CODABAR_GUARDS }
        return when {
            guards.isEmpty() -> BarcodeInput(input, hint, false)
            guards == listOf(0, input.lastIndex) -> BarcodeInput(input, hint, false)
            guards == listOf(0) -> BarcodeInput(null, "Started with ${input.first()}: end with a letter A to D too.", false)
            else -> BarcodeInput(null, "The letters A to D can only start and end the code.", true)
        }
    }

    companion object {
        private const val CODE_39_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-. \$/+%"
        private const val CODABAR_CHARS = "0123456789-\$:/.+"
        private const val CODABAR_GUARDS = "ABCD"

        /** ISBN-10 check character: weights 10 down to 2, mod 11; 10 is written X. */
        fun isbn10CheckChar(nine: String): Char {
            val sum = nine.mapIndexed { i, c -> (c - '0') * (10 - i) }.sum()
            val v = (11 - sum % 11) % 11
            return if (v == 10) 'X' else '0' + v
        }

        private fun isbn10Valid(ten: String): Boolean =
            ten.take(9).all { it in '0'..'9' } && ten.last() == isbn10CheckChar(ten.take(9))

        /** The EAN-13 of an ISBN-10's first nine digits. */
        private fun ean13Of(nine: String): String = ("978" + nine).let { it + checkDigit(it) }

        /** The groups in picker order, each with its formats. */
        val grouped: List<Pair<BarcodeGroup, List<BarcodeKind>>>
            get() = BarcodeGroup.entries.map { g -> g to entries.filter { it.group == g } }

        /**
         * UPC-E check digit, from [digits] (the number system 0 or 1 and six digits): it is the
         * check digit of the UPC-A number the UPC-E code stands for.
         */
        fun upcECheckDigit(digits: String): Char =
            checkDigit(com.google.zxing.oned.UPCEReader.convertUPCEtoUPCA(digits))

        /** EAN/UPC check digit: from the right, digits alternate weights 3 and 1, starting with 3. */
        fun checkDigit(digits: String): Char {
            val sum = digits.reversed().mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 3 else 1 }.sum()
            return '0' + (10 - sum % 10) % 10
        }

        /** The kind for a format reported by the scanner, or null if the app cannot generate it. */
        fun fromMlKitFormat(mlKitFormat: Int): BarcodeKind? = when (mlKitFormat) {
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_128 -> CODE_128
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_39 -> CODE_39
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_93 -> CODE_93
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODABAR -> CODABAR
            com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_E -> UPC_E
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
