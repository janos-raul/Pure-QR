package com.pureqr.app.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Converts between the text users type ("yyyy-MM-dd HH:mm" or "yyyy-MM-dd" for all-day)
 * and the iCalendar date formats used inside QR codes. Times are floating local time.
 */
object EventDates {
    private const val DATE_TIME = "yyyy-MM-dd HH:mm"
    private const val DATE_ONLY = "yyyy-MM-dd"

    private fun parse(text: String, pattern: String): Date? {
        val format = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
        val pos = ParsePosition(0)
        val date = format.parse(text, pos)
        return if (date != null && pos.index == text.length) date else null
    }

    fun isAllDay(text: String): Boolean = parse(text.trim(), DATE_ONLY) != null

    fun isValid(text: String): Boolean =
        text.isBlank() || parse(text.trim(), DATE_TIME) != null || isAllDay(text)

    /** Returns (property parameter suffix, iCalendar value), or null when blank or invalid. */
    fun toIcal(text: String): Pair<String, String>? {
        val t = text.trim()
        parse(t, DATE_TIME)?.let {
            return "" to SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).format(it)
        }
        parse(t, DATE_ONLY)?.let {
            return ";VALUE=DATE" to SimpleDateFormat("yyyyMMdd", Locale.US).format(it)
        }
        return null
    }

    /** Turns an iCalendar value (20260131T093000, 20260131T093000Z or 20260131) into the editable text form. */
    fun fromIcal(value: String): String {
        val v = value.trim().removeSuffix("Z")
        return when {
            Regex("\\d{8}T\\d{4,6}").matches(v) ->
                "${v.substring(0, 4)}-${v.substring(4, 6)}-${v.substring(6, 8)} ${v.substring(9, 11)}:${v.substring(11, 13)}"
            Regex("\\d{8}").matches(v) ->
                "${v.substring(0, 4)}-${v.substring(4, 6)}-${v.substring(6, 8)}"
            else -> value.trim()
        }
    }

    fun toMillis(text: String): Long? {
        val t = text.trim()
        return (parse(t, DATE_TIME) ?: parse(t, DATE_ONLY))?.time
    }
}
