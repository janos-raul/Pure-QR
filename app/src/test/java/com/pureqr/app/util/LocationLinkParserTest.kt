package com.pureqr.app.util

import com.pureqr.app.model.LocationData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationLinkParserTest {

    private val cluj = LocationData("46.770439", "23.591423")

    @Test
    fun googleMapsLinks() {
        assertEquals(cluj, LocationLinkParser.parse("https://www.google.com/maps/@46.770439,23.591423,17z"))
        assertEquals(cluj, LocationLinkParser.parse("https://www.google.com/maps?q=46.770439,23.591423"))
        assertEquals(cluj, LocationLinkParser.parse("https://www.google.com/maps/search/?api=1&query=46.770439%2C23.591423"))
        assertEquals(cluj, LocationLinkParser.parse("https://www.google.com/maps/place/Cluj/@46.9,23.9,12z/data=!3m1!4b1!4m5!3m4!1s0x0:0x0!8m2!3d46.770439!4d23.591423"))
    }

    @Test
    fun whatsappAndOtherApps() {
        assertEquals(cluj, LocationLinkParser.parse("https://maps.google.com/?q=46.770439,23.591423&ll=46.770439,23.591423&z=16"))
        assertEquals(cluj, LocationLinkParser.parse("https://maps.apple.com/?ll=46.770439,23.591423&q=Meeting"))
        assertEquals(cluj, LocationLinkParser.parse("https://www.openstreetmap.org/?mlat=46.770439&mlon=23.591423#map=16/46.77/23.59"))
        assertEquals(LocationData("46.77", "23.59"), LocationLinkParser.parse("https://www.openstreetmap.org/#map=16/46.77/23.59"))
        assertEquals(cluj, LocationLinkParser.parse("https://waze.com/ul?ll=46.770439,23.591423&navigate=yes"))
        assertEquals(cluj, LocationLinkParser.parse("geo:46.770439,23.591423?z=16"))
    }

    @Test
    fun plainCoordinatesAndNegatives() {
        assertEquals(cluj, LocationLinkParser.parse("46.770439, 23.591423"))
        assertEquals(LocationData("-33.8688", "151.2093"), LocationLinkParser.parse("  -33.8688 , 151.2093 "))
        assertEquals(LocationData("40.7", "-74"), LocationLinkParser.parse("40.7;-74"))
    }

    @Test
    fun rejectsWhatIsNotACoordinate() {
        assertNull(LocationLinkParser.parse("https://maps.app.goo.gl/abc123"))
        assertNull(LocationLinkParser.parse("hello world"))
        assertNull(LocationLinkParser.parse("95.5, 23.5")) // latitude out of range
        assertNull(LocationLinkParser.parse("40.5, 190.5")) // longitude out of range
        assertNull(LocationLinkParser.parse(""))
    }

    @Test
    fun shortLinksAreRecognised() {
        assertTrue(LocationLinkParser.isShortLink("Cafe\nhttps://maps.app.goo.gl/abc123"))
        assertTrue(LocationLinkParser.isShortLink("https://goo.gl/maps/xyz"))
        assertFalse(LocationLinkParser.isShortLink("https://www.google.com/maps/@46.7,23.5,17z"))
    }

    @Test
    fun sharedTextOnlyCountsWhenItIsClearlyAPlace() {
        assertEquals(cluj, LocationLinkParser.parseShared("https://maps.google.com/?q=46.770439,23.591423"))
        assertEquals(cluj, LocationLinkParser.parseShared("46.770439, 23.591423"))
        // An ordinary link or sentence with numbers stays a link or text
        assertNull(LocationLinkParser.parseShared("https://example.com/page?q=46.77,23.59"))
        assertNull(LocationLinkParser.parseShared("Meet at 5, then 6"))
        assertNull(LocationLinkParser.parseShared("https://maps.app.goo.gl/abc123"))
    }
}
