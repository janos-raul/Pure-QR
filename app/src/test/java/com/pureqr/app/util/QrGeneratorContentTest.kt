package com.pureqr.app.util

import com.pureqr.app.model.ContactData
import com.pureqr.app.model.WifiData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrGeneratorContentTest {

    @Test fun emptyWifiFormMakesNoCode() {
        assertEquals("", QrGenerator.formatWifiContent(WifiData()))
        assertEquals("", QrGenerator.formatWifiContent(WifiData(ssid = "  ", password = "x")))
    }

    @Test fun wifiWithANameMakesACode() {
        assertEquals("WIFI:S:Home;T:WPA;P:secret;;", QrGenerator.formatWifiContent(WifiData("Home", "secret")))
    }

    @Test fun emptyContactFormMakesNoCode() {
        assertEquals("", QrGenerator.formatVCardContent(ContactData()))
    }

    @Test fun contactWithAnyFieldMakesACard() {
        val card = QrGenerator.formatVCardContent(ContactData(phone = "+40123456789"))
        assertTrue(card.startsWith("BEGIN:VCARD") && card.contains("TEL:+40123456789") && card.endsWith("END:VCARD"))
    }
}
