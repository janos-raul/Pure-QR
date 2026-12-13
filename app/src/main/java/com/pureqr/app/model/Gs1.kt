package com.pureqr.app.model

/**
 * GS1-128 data as people write it: Application Identifiers in parentheses, each followed by its
 * value, e.g. "(01)09501101530003(17)261231(10)ABC123".
 */
object Gs1 {

    /** One "(AI)value" part. */
    data class Element(val ai: String, val value: String)

    /** What [parse] made of the text: the parts, or why they cannot be encoded yet. */
    data class Parsed(val elements: List<Element>, val problem: String?, val isError: Boolean)

    /** ZXing's escape for the FNC1 separator inside Code 128 content. */
    const val FNC1 = 'ñ'

    /**
     * Total length (AI digits included) of the elements whose length is fixed, by the AI's first two
     * digits (GS1 General Specifications, the predefined-length table). These need no separator after
     * them; every other element does, unless it is the last.
     */
    private val PREDEFINED = mapOf(
        "00" to 20, "01" to 16, "02" to 16, "03" to 16, "04" to 18,
        "11" to 8, "12" to 8, "13" to 8, "14" to 8, "15" to 8, "16" to 8, "17" to 8, "18" to 8, "19" to 8,
        "20" to 4, "31" to 10, "32" to 10, "33" to 10, "34" to 10, "35" to 10, "36" to 10, "41" to 16
    )

    /** Characters GS1 allows in a value (its "CSET 82" set). */
    private const val ALLOWED = "!\"%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz"

    /** How many digits the AI itself has: 2 for 00–20, 4 for 31–36, 3 for 41x; others 2 to 4 as typed. */
    private fun aiLength(ai: String): Int? = when (ai.take(2)) {
        in listOf("00", "01", "02", "03", "04", "11", "12", "13", "15", "16", "17", "18", "19", "20") -> 2
        in listOf("31", "32", "33", "34", "35", "36") -> 4
        "41" -> 3
        else -> null
    }

    private val PART = Regex("""\((\d{2,4})\)([^()]*)""")

    fun parse(input: String): Parsed {
        if (input.isEmpty()) return Parsed(emptyList(), null, false)
        if (!input.startsWith("(")) {
            return Parsed(emptyList(), "Start with an AI in brackets, like (01) for a product number.", true)
        }
        val elements = mutableListOf<Element>()
        var pos = 0
        while (pos < input.length) {
            val match = PART.matchAt(input, pos)
            if (match == null) {
                // An AI still being typed, like "(01)0950…(1" or "(0"
                val rest = input.substring(pos)
                return if (Regex("""\(\d{0,4}\)?""").matches(rest)) {
                    Parsed(elements, "Type the AI's digits, then ) and its value.", false)
                } else {
                    Parsed(elements, "Write each part as (AI)value, e.g. (01)09501101530003(10)ABC123.", true)
                }
            }
            val ai = match.groupValues[1]
            val value = match.groupValues[2]
            val expectedAi = aiLength(ai)
            if (expectedAi != null && ai.length != expectedAi) {
                return Parsed(elements, "AI ($ai) should have $expectedAi digits.", true)
            }
            if (value.isEmpty()) {
                return Parsed(elements, "Type the value after ($ai).", false)
            }
            value.firstOrNull { it !in ALLOWED }?.let {
                return Parsed(elements, "\"$it\" is not allowed in GS1 data.", true)
            }
            elements += Element(ai, value)
            pos = match.range.last + 1
        }
        // Fixed-length values: right length and digits only; a product number can get its check digit
        val checked = elements.map { e ->
            val total = PREDEFINED[e.ai.take(2)] ?: return@map e
            val length = total - e.ai.length
            if (e.value.any { it !in '0'..'9' }) {
                return Parsed(elements, "(${e.ai}) takes digits only.", true)
            }
            val isGtin = e.ai == "01" || e.ai == "02"
            when {
                isGtin && e.value.length == length - 1 -> e.copy(value = e.value + BarcodeKind.checkDigit(e.value))
                e.value.length == length -> {
                    if (isGtin) {
                        val expected = BarcodeKind.checkDigit(e.value.dropLast(1))
                        if (e.value.last() != expected) {
                            return Parsed(elements, "The last digit of (${e.ai}) should be $expected.", true)
                        }
                    }
                    e
                }
                e.value.length < length -> return Parsed(elements, "(${e.ai}) needs $length digits; ${e.value.length} so far.", false)
                else -> return Parsed(elements, "(${e.ai}) takes $length digits, not ${e.value.length}.", true)
            }
        }
        return Parsed(checked, null, false)
    }

    /** The text printed under the bars, and stored: "(01)…(10)…". */
    fun humanReadable(elements: List<Element>): String = elements.joinToString("") { "(${it.ai})${it.value}" }

    /**
     * The content for ZXing's Code 128 writer, after the leading FNC1 the caller adds: AIs and
     * values without brackets, FNC1 after each variable-length value but the last.
     */
    fun toZxing(elements: List<Element>): String = buildString {
        elements.forEachIndexed { i, e ->
            append(e.ai).append(e.value)
            val fixed = PREDEFINED.containsKey(e.ai.take(2))
            if (!fixed && i < elements.lastIndex) append(FNC1)
        }
    }
}
