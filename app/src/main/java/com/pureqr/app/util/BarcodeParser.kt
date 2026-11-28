package com.pureqr.app.util

import com.google.mlkit.vision.barcode.common.Barcode
import android.net.Uri
import com.pureqr.app.model.BarcodeData
import com.pureqr.app.model.BarcodeKind
import com.pureqr.app.model.BarcodeShape
import com.pureqr.app.model.ContactData
import com.pureqr.app.model.EmailData
import com.pureqr.app.model.EventData
import com.pureqr.app.model.HistoryItem
import com.pureqr.app.model.LocationData
import com.pureqr.app.model.QrType
import com.pureqr.app.model.SmsData
import com.pureqr.app.model.WifiData

object BarcodeParser {

    fun parseHistoryItem(item: HistoryItem): Pair<QrType, Any>? {
        if (item.type == QrType.BARCODE) {
            val kind = item.format?.let { runCatching { BarcodeKind.valueOf(it) }.getOrNull() } ?: BarcodeKind.CODE_128
            return QrType.BARCODE to BarcodeData(item.content, kind)
        }
        return parseContent(item.content)
    }

    fun parseBarcode(barcode: Barcode): Pair<QrType, Any>? {
        val raw = barcode.rawValue ?: ""
        val kind = BarcodeKind.fromMlKitFormat(barcode.format)

        // 1D barcodes (and the ones we cannot generate) are kept as barcodes with their format
        if (kind != null && kind.shape == BarcodeShape.BARS) {
            return QrType.BARCODE to BarcodeData(raw, kind)
        }
        if (kind == null && is1DBarcode(barcode.format)) {
            return QrType.BARCODE to BarcodeData(raw)
        }
        // 2D symbols other than QR: a link, Wi-Fi or contact inside is shown as such, the rest as a barcode
        if (kind != null) {
            val structured = parseContent(raw)
            return if (structured != null && structured.first != QrType.TEXT) structured
            else QrType.BARCODE to BarcodeData(raw, kind)
        }

        return when (barcode.valueType) {
            Barcode.TYPE_WIFI -> {
                val wifi = barcode.wifi
                QrType.WIFI to WifiData(
                    ssid = wifi?.ssid ?: "",
                    password = wifi?.password ?: "",
                    encryption = when (wifi?.encryptionType) {
                        Barcode.WiFi.TYPE_OPEN -> "None"
                        Barcode.WiFi.TYPE_WEP -> "WEP"
                        else -> "WPA"
                    }
                )
            }
            Barcode.TYPE_CONTACT_INFO -> {
                val contact = barcode.contactInfo
                QrType.CONTACT to ContactData(
                    firstName = contact?.name?.first ?: "",
                    lastName = contact?.name?.last ?: "",
                    phone = contact?.phones?.firstOrNull()?.number ?: "",
                    email = contact?.emails?.firstOrNull()?.address ?: "",
                    organization = contact?.organization ?: "",
                    jobTitle = contact?.title ?: "",
                    website = contact?.urls?.firstOrNull() ?: "",
                    address = contact?.addresses?.firstOrNull()?.addressLines?.joinToString(" ") ?: ""
                )
            }
            Barcode.TYPE_URL -> {
                QrType.URL to (barcode.url?.url ?: barcode.rawValue ?: "")
            }
            else -> {
                val content = barcode.rawValue ?: ""
                parseContent(content)
            }
        }
    }

    private fun is1DBarcode(format: Int): Boolean {
        return format == Barcode.FORMAT_CODE_128 ||
               format == Barcode.FORMAT_CODE_39 ||
               format == Barcode.FORMAT_CODE_93 ||
               format == Barcode.FORMAT_CODABAR ||
               format == Barcode.FORMAT_EAN_13 ||
               format == Barcode.FORMAT_EAN_8 ||
               format == Barcode.FORMAT_ITF ||
               format == Barcode.FORMAT_UPC_A ||
               format == Barcode.FORMAT_UPC_E
    }

    fun parseContent(content: String): Pair<QrType, Any>? {
        return when {
            content.startsWith("WIFI:", ignoreCase = true) -> {
                QrType.WIFI to parseWifi(content)
            }
            content.startsWith("BEGIN:VCARD", ignoreCase = true) -> {
                QrType.CONTACT to parseVCard(content)
            }
            content.startsWith("mailto:", ignoreCase = true) ||
            content.startsWith("MATMSG:", ignoreCase = true) -> {
                QrType.EMAIL to parseEmail(content)
            }
            content.startsWith("smsto:", ignoreCase = true) ||
            content.startsWith("sms:", ignoreCase = true) -> {
                QrType.SMS to parseSms(content)
            }
            content.startsWith("tel:", ignoreCase = true) -> {
                QrType.PHONE to content.substring(4).trim()
            }
            content.startsWith("geo:", ignoreCase = true) -> {
                parseLocation(content)?.let { QrType.LOCATION to it } ?: (QrType.TEXT to content)
            }
            content.contains("BEGIN:VEVENT", ignoreCase = true) -> {
                QrType.EVENT to parseEvent(content)
            }
            content.startsWith("http://", ignoreCase = true) ||
            content.startsWith("https://", ignoreCase = true) -> {
                QrType.URL to content
            }
            else -> QrType.TEXT to content
        }
    }

    fun parseWifi(content: String): WifiData {
        var ssid = ""
        var password = ""
        var encryption = "WPA"

        val parts = content.removePrefix("WIFI:").split(";")
        for (part in parts) {
            when {
                part.startsWith("S:") -> ssid = part.substring(2)
                part.startsWith("P:") -> password = part.substring(2)
                part.startsWith("T:") -> encryption = part.substring(2)
            }
        }
        return WifiData(ssid, password, encryption)
    }

    fun parseVCard(content: String): ContactData {
        var firstName = ""
        var lastName = ""
        var phone = ""
        var email = ""
        var organization = ""
        var jobTitle = ""
        var website = ""
        var address = ""

        val lines = content.split("\n")
        for (line in lines) {
            when {
                line.startsWith("FN:") -> {
                    val full = line.substring(3)
                    val split = full.split(" ")
                    if (split.size > 1) {
                        firstName = split[0]
                        lastName = split.drop(1).joinToString(" ")
                    } else {
                        firstName = full
                    }
                }
                line.startsWith("TEL:") -> phone = line.substring(4)
                line.startsWith("EMAIL:") -> email = line.substring(6)
                line.startsWith("ORG:") -> organization = line.substring(4)
                line.startsWith("TITLE:") -> jobTitle = line.substring(6)
                line.startsWith("URL:") -> website = line.substring(4)
                line.startsWith("ADR:") -> {
                    address = line.substring(4).replace(";", " ").trim()
                }
            }
        }
        return ContactData(firstName, lastName, phone, email, "", organization, jobTitle, website, address)
    }

    fun parseEmail(content: String): EmailData {
        if (content.startsWith("MATMSG:", ignoreCase = true)) {
            var to = ""
            var subject = ""
            var body = ""
            for (part in content.substring(7).split(";")) {
                when {
                    part.startsWith("TO:", ignoreCase = true) -> to = part.substring(3)
                    part.startsWith("SUB:", ignoreCase = true) -> subject = part.substring(4)
                    part.startsWith("BODY:", ignoreCase = true) -> body = part.substring(5)
                }
            }
            return EmailData(to, subject, body)
        }
        val rest = content.substring(7)
        val to = Uri.decode(rest.substringBefore("?"))
        var subject = ""
        var body = ""
        if (rest.contains("?")) {
            for (pair in rest.substringAfter("?").split("&")) {
                val key = pair.substringBefore("=").lowercase()
                val value = Uri.decode(pair.substringAfter("=", ""))
                when (key) {
                    "subject" -> subject = value
                    "body" -> body = value
                }
            }
        }
        return EmailData(to, subject, body)
    }

    fun parseSms(content: String): SmsData {
        if (content.startsWith("smsto:", ignoreCase = true)) {
            val rest = content.substring(6)
            return SmsData(rest.substringBefore(":"), rest.substringAfter(":", ""))
        }
        // sms:+123456?body=Hello
        val rest = content.substring(4)
        val number = Uri.decode(rest.substringBefore("?"))
        var message = ""
        if (rest.contains("?")) {
            for (pair in rest.substringAfter("?").split("&")) {
                if (pair.substringBefore("=").equals("body", ignoreCase = true)) {
                    message = Uri.decode(pair.substringAfter("=", ""))
                }
            }
        }
        return SmsData(number, message)
    }

    fun parseLocation(content: String): LocationData? {
        val coords = content.substring(4).substringBefore("?").substringBefore(";").split(",")
        val lat = coords.getOrNull(0)?.trim()?.toDoubleOrNull() ?: return null
        val lon = coords.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
        return LocationData(lat.toString(), lon.toString())
    }

    fun parseEvent(content: String): EventData {
        // Unfold continuation lines, then read the first VEVENT's properties.
        val lines = content.replace("\r\n", "\n").replace("\n ", "").split("\n")
        var title = ""
        var start = ""
        var end = ""
        var location = ""
        var description = ""
        for (line in lines) {
            val key = line.substringBefore(":").substringBefore(";").uppercase()
            val value = line.substringAfter(":", "")
            when (key) {
                "SUMMARY" -> title = unescapeIcal(value)
                "DTSTART" -> start = EventDates.fromIcal(value)
                "DTEND" -> end = EventDates.fromIcal(value)
                "LOCATION" -> location = unescapeIcal(value)
                "DESCRIPTION" -> description = unescapeIcal(value)
            }
        }
        return EventData(title, start, end, location, description)
    }

    private fun unescapeIcal(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                val n = text[i + 1]
                out.append(if (n == 'n' || n == 'N') '\n' else n)
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
