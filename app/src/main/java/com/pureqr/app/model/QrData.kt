package com.pureqr.app.model

data class WifiData(
    val ssid: String = "",
    val password: String = "",
    val encryption: String = "WPA" // WPA, WEP, or None
)

data class ContactData(
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val email: String = "",
    val note: String = "",
    val organization: String = "",
    val jobTitle: String = "",
    val website: String = "",
    val address: String = ""
)

data class EmailData(
    val to: String = "",
    val subject: String = "",
    val body: String = ""
)

data class SmsData(
    val number: String = "",
    val message: String = ""
)

data class LocationData(
    val latitude: String = "",
    val longitude: String = ""
)

/**
 * Dates are kept as the text the user types: "yyyy-MM-dd HH:mm", or "yyyy-MM-dd" for an all-day event.
 */
data class EventData(
    val title: String = "",
    val start: String = "",
    val end: String = "",
    val location: String = "",
    val description: String = ""
)
