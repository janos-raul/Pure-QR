package com.pureqr.app.util

import com.pureqr.app.model.LocationData
import java.net.URLDecoder
import java.util.Locale

/**
 * Reads coordinates out of map links and pasted text, fully offline: Google Maps, the link WhatsApp
 * sends for a shared location, Apple Maps, OpenStreetMap, Waze, geo: links and plain "lat, lon".
 * Short links (maps.app.goo.gl) carry no coordinates, so they can only be resolved online.
 */
object LocationLinkParser {

    private const val NUM = "-?\\d{1,3}(?:\\.\\d+)?"
    private const val PAIR = "($NUM)\\s*,\\s*($NUM)"

    // Most precise first: the place pin in a Google data block beats the map center after "@"
    private val patterns = listOf(
        Regex("geo:\\s*$PAIR", RegexOption.IGNORE_CASE),
        Regex("!3d($NUM)!4d($NUM)"),
        Regex("@$PAIR"),
        Regex("[?&](?:q|query|ll|sll|center|destination|daddr|saddr|viewpoint|map_action=map&center)=\\s*$PAIR", RegexOption.IGNORE_CASE),
        Regex("[?&]mlat=($NUM)&(?:amp;)?mlon=($NUM)", RegexOption.IGNORE_CASE),
        Regex("#map=\\d{1,2}/($NUM)/($NUM)")
    )
    private val plain = Regex("^\\s*($NUM)\\s*[,;\\s]\\s*($NUM)\\s*$")

    private val shortLinkHosts = listOf("maps.app.goo.gl", "goo.gl/maps", "g.co/kgs", "share.google", "bit.ly", "t.co/")
    private val mapHosts = listOf(
        "google.com/maps", "google.ro/maps", "maps.google.", "maps.apple.com", "openstreetmap.org",
        "waze.com", "bing.com/maps", "here.com", "yandex.com/maps"
    )

    /** Coordinates found in [text], or null. */
    fun parse(text: String): LocationData? {
        val cleaned = decode(text.trim())
        if (cleaned.isEmpty()) return null
        for (pattern in patterns) {
            pattern.find(cleaned)?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
        }
        plain.find(cleaned)?.let { m -> valid(m.groupValues[1], m.groupValues[2])?.let { return it } }
        return null
    }

    /**
     * Like [parse], but for text another app shares to us: only when it clearly is a place, so an
     * ordinary link or sentence that happens to contain numbers still opens as a link or text.
     */
    fun parseShared(text: String): LocationData? {
        val lower = text.lowercase(Locale.ROOT)
        val isPlace = lower.contains("geo:") || mapHosts.any { lower.contains(it) } || plain.matches(text.trim())
        return if (isPlace) parse(text) else null
    }

    /** True for shortened map links, which only resolve with an internet connection. */
    fun isShortLink(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return shortLinkHosts.any { lower.contains(it) }
    }

    private fun decode(text: String): String =
        try {
            URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
        } catch (e: IllegalArgumentException) {
            text
        }

    private fun valid(latText: String, lonText: String): LocationData? {
        val lat = latText.toDoubleOrNull() ?: return null
        val lon = lonText.toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return LocationData(trim(lat), trim(lon))
    }

    private fun trim(v: Double): String =
        String.format(Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')
}
