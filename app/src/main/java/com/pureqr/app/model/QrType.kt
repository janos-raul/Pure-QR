package com.pureqr.app.model

enum class QrType(val label: String) {
    TEXT("Text"),
    URL("URL"),
    WIFI("WiFi"),
    CONTACT("Contact (vCard)"),
    EMAIL("Email"),
    SMS("SMS"),
    PHONE("Phone"),
    LOCATION("Location"),
    EVENT("Calendar Event"),
    CRYPTO("Crypto Address"),
    BARCODE("Barcode (Code 128)")
}
