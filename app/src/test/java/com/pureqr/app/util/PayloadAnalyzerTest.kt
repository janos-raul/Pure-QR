package com.pureqr.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayloadAnalyzerTest {

    private fun titles(raw: String) = PayloadAnalyzer.analyze(raw).map { it.title }
    private fun severity(raw: String, title: String) =
        PayloadAnalyzer.analyze(raw).first { it.title == title }.severity

    // ---- clean payloads stay clean

    @Test fun plainHttpsSiteHasNoFindings() {
        assertEquals(emptyList<String>(), titles("https://www.example.com/products/shoes"))
    }

    @Test fun plainTextHasNoFindings() {
        assertEquals(emptyList<String>(), titles("Meet me at 5, bring the reference guide"))
    }

    @Test fun realBrandDomainsAreNotImpersonation() {
        listOf(
            "https://www.paypal.com/signin",
            "https://accounts.google.com/o/oauth2",
            "https://www.amazon.co.uk/dp/123",
            "https://support.apple.com/en-us",
            "https://login.microsoftonline.com/",
            "https://web.whatsapp.com/"
        ).forEach { assertFalse(it, "Possible Impersonation" in titles(it)) }
    }

    @Test fun wordsContainingBrandNamesAreFine() {
        assertFalse("Possible Impersonation" in titles("https://pineapple.com/menu"))
    }

    // ---- links

    @Test fun httpIsUnencrypted() {
        assertEquals(Severity.MEDIUM, severity("http://example.com", "Unencrypted Link"))
    }

    @Test fun ipAddressIsFlagged() {
        assertTrue("Raw IP Address" in titles("https://203.0.113.9/login"))
        assertTrue("Raw IP Address" in titles("http://192.168.1.1/admin"))
        assertTrue("Raw IP Address" in titles("http://3232235777/"))
    }

    @Test fun userInfoTrickIsHigh() {
        assertEquals(Severity.HIGH, severity("https://paypal.com@evil.example/login", "Misleading Link"))
    }

    @Test fun shortenersAreFlagged() {
        assertTrue("Shortened Link" in titles("https://bit.ly/3abcd"))
        assertTrue("Shortened Link" in titles("https://tinyurl.com/x"))
    }

    @Test fun abusedTldIsFlagged() {
        assertTrue("Risky Domain Ending" in titles("https://free-prizes.xyz/win"))
    }

    @Test fun brandOnWrongDomainIsFlagged() {
        assertTrue("Possible Impersonation" in titles("https://paypal.com.secure-login.example/verify"))
        assertTrue("Possible Impersonation" in titles("https://paypal-support.com/help"))
    }

    @Test fun punycodeIsFlagged() {
        assertTrue("International Domain Name" in titles("https://xn--mnchen-3ya.de/"))
    }

    @Test fun mixedScriptsAreHigh() {
        // Latin letters with a Cyrillic "\u0430"
        assertEquals(Severity.HIGH, severity("https://p\u0430ypal.com/", "Look-Alike Domain"))
    }

    @Test fun redirectParameterIsFlagged() {
        assertTrue("Redirect Inside Link" in titles("https://example.com/out?next=https%3A%2F%2Fevil.example%2Fx"))
    }

    @Test fun nonStandardPortIsInfo() {
        assertEquals(Severity.INFO, severity("https://example.com:8443/", "Non-Standard Port"))
    }

    // ---- files

    @Test fun apkIsHighByExtension() {
        assertEquals(Severity.HIGH, severity("https://example.com/files/app.apk", "Executable File"))
        assertEquals(Severity.HIGH, severity("https://example.com/dl?file=setup.exe", "Executable File"))
    }

    @Test fun archivesAreMedium() {
        assertEquals(Severity.MEDIUM, severity("https://example.com/photos.zip", "Archive or Macro Document"))
    }

    @Test fun wordsThatMerelyContainAnExtensionAreIgnored() {
        assertEquals(emptyList<String>(), titles("https://example.com/zipcode-lookup"))
        assertEquals(emptyList<String>(), titles("https://example.com/execute"))
    }

    // ---- tracking

    @Test fun trackingParametersAreFoundExactly() {
        val found = PayloadAnalyzer.analyze("https://example.com/?utm_source=a&fbclid=b").first { it.title == "Tracking Detected" }
        assertTrue(found.description.contains("utm_source") && found.description.contains("fbclid"))
    }

    @Test fun lookalikeWordsAreNotTracking() {
        assertFalse("Tracking Detected" in titles("https://example.com/reference?guide=1&preferred=yes"))
    }

    // ---- phone, sms, payments, wifi

    @Test fun ussdCodeIsHigh() {
        assertEquals(Severity.HIGH, severity("tel:*21*5551234#", "Phone Service Code"))
        assertEquals(Severity.HIGH, severity("tel:%2321%23", "Phone Service Code"))
    }

    @Test fun normalCallIsMedium() {
        assertEquals(Severity.MEDIUM, severity("tel:+40123456789", "Phone Call Action"))
    }

    @Test fun shortCodeSmsIsFlagged() {
        assertTrue("Short Code Number" in titles("SMSTO:81234:JOIN"))
        assertFalse("Short Code Number" in titles("SMSTO:+40123456789:hi"))
        assertTrue("SMS Action" in titles("sms:+40123456789?body=hi"))
    }

    @Test fun paymentRequestsAreFlagged() {
        assertTrue("Payment Request" in titles("bitcoin:bc1qexampleaddress?amount=0.1"))
        assertTrue("Payment Request" in titles("upi://pay?pa=a@b&am=10"))
    }

    @Test fun twoFactorSecretIsFlagged() {
        assertTrue("Two-Factor Secret" in titles("otpauth://totp/Example:me?secret=ABC"))
    }

    @Test fun wifiChecks() {
        assertTrue("Open Wi-Fi Network" in titles("WIFI:S:Cafe;T:nopass;;"))
        assertTrue("Outdated Wi-Fi Security" in titles("WIFI:S:Old;T:WEP;P:12345;;"))
        assertTrue("Hidden Network" in titles("WIFI:S:Quiet;T:WPA;P:secret123;H:true;;"))
        assertEquals(emptyList<String>(), titles("WIFI:S:Home;T:WPA;P:secret123;;"))
    }

    @Test fun dangerousSchemesAreHigh() {
        assertEquals(Severity.HIGH, severity("javascript:alert(1)", "Dangerous Link Type"))
        assertEquals(Severity.HIGH, severity("data:text/html;base64,PGgxPg==", "Dangerous Link Type"))
    }

    // ---- hidden characters and links inside other payloads

    @Test fun bidiOverrideIsHigh() {
        assertEquals(Severity.HIGH, severity("https://example.com/\u202Egpj.exe", "Hidden Text Direction"))
    }

    @Test fun zeroWidthIsMedium() {
        assertEquals(Severity.MEDIUM, severity("hello\u200Bworld", "Invisible Characters"))
    }

    @Test fun linksInsidePlainTextAreChecked() {
        assertTrue("Shortened Link" in titles("Claim your prize at https://bit.ly/abc123 today"))
    }

    @Test fun findingsAreSortedMostSevereFirst() {
        val result = PayloadAnalyzer.analyze("http://203.0.113.9/app.apk?utm_source=x")
        assertEquals(Severity.HIGH, result.first().severity)
        assertEquals(Severity.INFO, result.last().severity)
    }
}
