package com.pureqr.app.util

import java.net.IDN
import java.net.URLDecoder

enum class Severity { HIGH, MEDIUM, INFO }

data class PayloadFinding(val title: String, val description: String, val severity: Severity)

/**
 * Offline heuristics that look inside a scanned payload. Pure Kotlin so it can be unit tested.
 * Nothing here touches the network: every check works on the text of the code itself.
 */
object PayloadAnalyzer {

    fun analyze(raw: String): List<PayloadFinding> {
        val out = mutableListOf<PayloadFinding>()
        hiddenCharacters(raw, out)

        val text = raw.trim()
        val scheme = SCHEME.find(text)?.groupValues?.get(1)?.lowercase().orEmpty()

        when (scheme) {
            "http", "https", "ftp" -> analyzeUrl(text, out)
            "javascript", "data", "vbscript", "file", "content" -> out += PayloadFinding(
                "Dangerous Link Type",
                "A \"$scheme:\" link can run code or read files on your device instead of opening a website.",
                Severity.HIGH
            )
            "intent" -> out += PayloadFinding(
                "System Intent",
                "Attempts to trigger a deep-link action in a specific app.",
                Severity.MEDIUM
            )
            "market", "android-app" -> out += PayloadFinding(
                "App Store Link",
                "Opens an app listing. Check that the app and publisher are the ones you expect before installing.",
                Severity.INFO
            )
            "tel" -> analyzePhone(text, out)
            "sms", "smsto", "mms", "mmsto" -> analyzeSms(text, scheme, out)
            "mailto" -> out += PayloadFinding(
                "Email Action",
                "Opens your email app addressed to ${text.substring(7).substringBefore("?").ifBlank { "an unknown recipient" }}.",
                Severity.INFO
            )
            "wifi" -> analyzeWifi(text, out)
            "otpauth" -> out += PayloadFinding(
                "Two-Factor Secret",
                "Contains the secret key for a login code generator. Anyone who has it can create your codes, so treat it like a password.",
                Severity.MEDIUM
            )
            in PAYMENT_SCHEMES.keys -> out += PayloadFinding(
                "Payment Request",
                "Opens a ${PAYMENT_SCHEMES.getValue(scheme)} payment with details filled in. Check the recipient and amount before paying.",
                Severity.MEDIUM
            )
        }

        // Links inside other payloads (plain text, calendar events, contact cards)
        if (scheme !in setOf("http", "https", "ftp")) {
            URL_IN_TEXT.findAll(text).map { it.value }.distinct().take(3).forEach { analyzeUrl(it, out) }
        }

        return out.distinctBy { it.title + it.description }.sortedBy { it.severity.ordinal }
    }

    // ---------------------------------------------------------------- links

    private fun analyzeUrl(url: String, out: MutableList<PayloadFinding>) {
        val parts = URL_PARTS.matchEntire(url) ?: return
        val scheme = parts.groupValues[1].lowercase()
        val authority = parts.groupValues[2]
        val path = parts.groupValues[3]
        val query = parts.groupValues[4]

        val at = authority.lastIndexOf('@')
        val userInfo = if (at >= 0) authority.substring(0, at) else null
        val hostPort = if (at >= 0) authority.substring(at + 1) else authority
        val host: String
        var port: Int? = null
        if (hostPort.startsWith("[")) {
            host = hostPort.substringBefore("]").removePrefix("[")
        } else {
            val maybePort = hostPort.substringAfterLast(':', "")
            if (hostPort.contains(':') && maybePort.all { it.isDigit() } && maybePort.isNotEmpty()) {
                port = maybePort.toIntOrNull()
                host = hostPort.substringBeforeLast(':')
            } else {
                host = hostPort
            }
        }
        val cleanHost = host.lowercase().trimEnd('.')

        if (scheme == "http" || scheme == "ftp") {
            out += PayloadFinding(
                "Unencrypted Link",
                "Uses $scheme instead of https, so anyone on the network could read or change what you see.",
                Severity.MEDIUM
            )
        }

        if (userInfo != null && cleanHost.isNotEmpty()) {
            out += PayloadFinding(
                "Misleading Link",
                "The text before the @ is not the destination. This link really goes to $cleanHost.",
                if (userInfo.contains('.')) Severity.HIGH else Severity.MEDIUM
            )
        }

        if (port != null && port != 80 && port != 443) {
            out += PayloadFinding("Non-Standard Port", "Connects to $cleanHost on port $port.", Severity.INFO)
        }

        analyzeHost(cleanHost, out)
        analyzePathAndQuery(path, query, out)
    }

    private fun analyzeHost(host: String, out: MutableList<PayloadFinding>) {
        if (host.isEmpty()) return

        // Raw addresses
        val isIpv6 = host.contains(':')
        val isIpv4 = IPV4.matches(host)
        val isNumeric = NUMERIC_HOST.matches(host)
        if (isIpv6 || isIpv4 || isNumeric) {
            val local = isIpv4 && isPrivateIpv4(host)
            out += PayloadFinding(
                "Raw IP Address",
                if (local) "Points to a device on a local network ($host), not a normal website."
                else "Uses a numeric address ($host) instead of a domain name. Legitimate sites rarely do this.",
                Severity.MEDIUM
            )
            return
        }

        // Look-alike characters
        val unicodeHost = try { IDN.toUnicode(host) } catch (_: Exception) { host }
        val hasPunycode = host.split('.').any { it.startsWith("xn--") }
        val nonAscii = unicodeHost.any { it.code > 127 }
        if (hasPunycode || nonAscii) {
            val mixed = unicodeHost.split('.').any { label ->
                label.codePoints().toArray()
                    .filter { Character.isLetter(it) }
                    .map { Character.UnicodeScript.of(it) }
                    .filter { it != Character.UnicodeScript.COMMON && it != Character.UnicodeScript.INHERITED }
                    .distinct().size > 1
            }
            out += if (mixed) PayloadFinding(
                "Look-Alike Domain",
                "The domain mixes alphabets (for example Latin and Cyrillic letters) to imitate another site: $unicodeHost.",
                Severity.HIGH
            ) else PayloadFinding(
                "International Domain Name",
                "Uses non-English characters. It is shown as $unicodeHost but the real address is $host.",
                Severity.MEDIUM
            )
        }

        val labels = host.split('.')
        val tld = labels.last()

        if (SHORTENERS.any { host == it || host.endsWith(".$it") }) {
            out += PayloadFinding(
                "Shortened Link",
                "Hides the real destination behind a link shortener. You cannot see where it leads until it opens.",
                Severity.MEDIUM
            )
        }

        if (tld in ABUSED_TLDS) {
            out += PayloadFinding(
                "Risky Domain Ending",
                "The \".$tld\" ending is often used for scams and short-lived sites.",
                Severity.MEDIUM
            )
        }

        brandImpersonation(labels)?.let { (brand, registered) ->
            out += PayloadFinding(
                "Possible Impersonation",
                "The address mentions \"$brand\" but belongs to $registered, which is not $brand's own domain.",
                Severity.MEDIUM
            )
        }
    }

    private fun analyzePathAndQuery(path: String, query: String, out: MutableList<PayloadFinding>) {
        val params = query.split('&').filter { it.isNotEmpty() }.map {
            decode(it.substringBefore('=')).lowercase() to decode(it.substringAfter('=', ""))
        }

        // Files, judged by their extension instead of any text match
        val candidates = listOf(decode(path).substringAfterLast('/')) + params.map { it.second.substringAfterLast('/') }
        val extensions = candidates.mapNotNull { name ->
            if (name.contains('.')) name.substringAfterLast('.').lowercase().takeIf { it.length in 1..8 } else null
        }.distinct()
        extensions.firstOrNull { it in EXECUTABLE_EXTENSIONS }?.let {
            out += PayloadFinding(
                "Executable File",
                "Links to a program or app installer (.$it). Use extreme caution.",
                Severity.HIGH
            )
        }
        extensions.firstOrNull { it in RISKY_FILE_EXTENSIONS }?.let {
            out += PayloadFinding(
                "Archive or Macro Document",
                "Links to a file (.$it) that can hide other files or run macros. Only open it if you expected it.",
                Severity.MEDIUM
            )
        }

        // Redirects
        params.firstOrNull { (k, v) -> k in REDIRECT_PARAMS && (v.startsWith("http://") || v.startsWith("https://") || v.startsWith("//")) }
            ?.let { (_, v) ->
                val target = v.removePrefix("https://").removePrefix("http://").removePrefix("//").substringBefore('/').substringBefore('?')
                out += PayloadFinding(
                    "Redirect Inside Link",
                    "After it opens, the page can send you on to $target.",
                    Severity.MEDIUM
                )
            }

        // Tracking
        val trackers = params.map { it.first }.filter { k ->
            k.startsWith("utm_") || k in TRACKING_PARAMS
        }.distinct()
        if (trackers.isNotEmpty()) {
            out += PayloadFinding(
                "Tracking Detected",
                "Contains markers used to track your behavior (${trackers.take(5).joinToString(", ")}).",
                Severity.INFO
            )
        }

        // Personal data
        if (EMAIL.containsMatchIn(decode(query)) || EMAIL.containsMatchIn(decode(path))) {
            out += PayloadFinding(
                "Personal Data in Link",
                "The link contains an email address. Opening it can tell the sender who you are.",
                Severity.INFO
            )
        }
    }

    // ---------------------------------------------------------------- other payloads

    private fun analyzePhone(text: String, out: MutableList<PayloadFinding>) {
        val number = decode(text.substring(4))
        if (number.contains('*') || number.contains('#')) {
            out += PayloadFinding(
                "Phone Service Code",
                "Codes starting with * or # can change settings or run carrier services such as call forwarding. Never dial one you do not recognise.",
                Severity.HIGH
            )
        } else {
            out += PayloadFinding(
                "Phone Call Action",
                "Triggers a phone call. May lead to unauthorized charges.",
                Severity.MEDIUM
            )
        }
    }

    private fun analyzeSms(text: String, scheme: String, out: MutableList<PayloadFinding>) {
        val rest = text.substring(scheme.length + 1)
        val recipient = decode(rest.substringBefore(':').substringBefore('?').substringBefore(';')).ifBlank { "Unknown" }
        out += PayloadFinding(
            "SMS Action",
            "Triggers an SMS to $recipient. Verify message body before sending.",
            Severity.MEDIUM
        )
        if (recipient.all { it.isDigit() } && recipient.length in 3..6) {
            out += PayloadFinding(
                "Short Code Number",
                "$recipient is a short code. Messages to short codes can be billed as premium services.",
                Severity.MEDIUM
            )
        }
    }

    private fun analyzeWifi(text: String, out: MutableList<PayloadFinding>) {
        val fields = text.substring(5).split(Regex("(?<!\\\\);")).mapNotNull {
            val i = it.indexOf(':')
            if (i > 0) it.substring(0, i).uppercase() to it.substring(i + 1) else null
        }.toMap()
        val type = fields["T"].orEmpty()
        when {
            type.isEmpty() || type.equals("nopass", true) || type.equals("none", true) -> out += PayloadFinding(
                "Open Wi-Fi Network",
                "This network has no password, so traffic on it is not encrypted. Avoid sensitive logins.",
                Severity.MEDIUM
            )
            type.equals("WEP", true) -> out += PayloadFinding(
                "Outdated Wi-Fi Security",
                "WEP encryption is broken and can be cracked in minutes.",
                Severity.MEDIUM
            )
        }
        if (fields["H"].equals("true", true)) {
            out += PayloadFinding("Hidden Network", "The network does not broadcast its name.", Severity.INFO)
        }
    }

    private fun hiddenCharacters(raw: String, out: MutableList<PayloadFinding>) {
        if (raw.any { it in BIDI_CONTROLS }) {
            out += PayloadFinding(
                "Hidden Text Direction",
                "Contains characters that reverse how text is shown, a trick used to disguise links and file names.",
                Severity.HIGH
            )
        }
        if (raw.any { it in INVISIBLE_CHARS }) {
            out += PayloadFinding(
                "Invisible Characters",
                "Contains zero-width characters that you cannot see, sometimes used to hide or split text.",
                Severity.MEDIUM
            )
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: Exception) {
        s
    }

    private fun isPrivateIpv4(host: String): Boolean {
        val p = host.split('.').map { it.toIntOrNull() ?: return false }
        return p[0] == 10 || p[0] == 127 || (p[0] == 192 && p[1] == 168) ||
            (p[0] == 172 && p[1] in 16..31) || (p[0] == 169 && p[1] == 254)
    }

    /** The (brand, registered domain) when a host imitates a well-known name, else null. */
    private fun brandImpersonation(labels: List<String>): Pair<String, String>? {
        if (labels.size < 2) return null
        val registeredSize =
            if (labels.size >= 3 && labels.last().length == 2 && labels[labels.size - 2] in SECOND_LEVEL) 3 else 2
        val registered = labels.takeLast(registeredSize)
        val registeredName = registered.first()
        val registeredText = registered.joinToString(".")
        val namesToCheck = labels.dropLast(1) // everything except the ending

        for ((brand, extras) in BRANDS) {
            if (registeredName == brand || registeredName in extras) continue
            val hit = namesToCheck.any { label ->
                label.split('-', '_').any { it == brand } || (brand.length >= 6 && label.contains(brand))
            }
            if (hit) return brand to registeredText
        }
        return null
    }

    // ---------------------------------------------------------------- data

    private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.\\-]*):")
    private val URL_PARTS = Regex("^([A-Za-z][A-Za-z0-9+.\\-]*)://([^/?#]*)([^?#]*)(?:\\?([^#]*))?(?:#.*)?$")
    private val URL_IN_TEXT = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val NUMERIC_HOST = Regex("^(0x[0-9a-f]+|\\d{8,10})$", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val SECOND_LEVEL = setOf("co", "com", "org", "net", "gov", "edu", "ac", "or", "ne")

    private val PAYMENT_SCHEMES = mapOf(
        "upi" to "UPI",
        "bitcoin" to "Bitcoin",
        "bitcoincash" to "Bitcoin Cash",
        "ethereum" to "Ethereum",
        "litecoin" to "Litecoin",
        "monero" to "Monero",
        "solana" to "Solana",
        "dogecoin" to "Dogecoin",
        "lightning" to "Lightning"
    )

    private val BIDI_CONTROLS = setOf('\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069')
    private val INVISIBLE_CHARS = setOf('\u200B', '\u200C', '\u200D', '\u2060', '\uFEFF')

    private val SHORTENERS = setOf(
        "bit.ly", "bitly.com", "tinyurl.com", "t.co", "goo.gl", "is.gd", "v.gd", "ow.ly", "buff.ly",
        "cutt.ly", "rebrand.ly", "shorturl.at", "tiny.cc", "rb.gy", "t.ly", "bl.ink", "lnkd.in",
        "adf.ly", "qrco.de", "qr.ae", "s.id", "clck.ru", "urlz.fr"
    )

    private val ABUSED_TLDS = setOf(
        "zip", "mov", "tk", "ml", "ga", "cf", "gq", "top", "xyz", "click", "icu", "cyou", "buzz", "rest", "quest"
    )

    private val EXECUTABLE_EXTENSIONS = setOf(
        "apk", "xapk", "apks", "exe", "msi", "bat", "cmd", "scr", "jar", "ps1", "vbs", "sh",
        "dmg", "pkg", "deb", "rpm", "appimage", "lnk"
    )
    private val RISKY_FILE_EXTENSIONS = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "iso", "docm", "xlsm", "pptm"
    )

    private val REDIRECT_PARAMS = setOf(
        "redirect", "redirect_uri", "redirect_url", "redir", "url", "next", "goto", "return",
        "returnurl", "return_to", "continue", "dest", "destination", "target", "link", "forward"
    )

    private val TRACKING_PARAMS = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "ttclid", "twclid", "igshid", "yclid", "mc_eid", "mc_cid",
        "_hsenc", "_hsmi", "ref", "ref_src", "ref_url", "click_id", "clickid", "affiliate_id", "aff_id", "uid"
    )

    /** Brand name to other names that really belong to the same company. */
    private val BRANDS: Map<String, Set<String>> = mapOf(
        "paypal" to setOf("paypalobjects"),
        "apple" to setOf("icloud", "mzstatic"),
        "microsoft" to setOf("microsoftonline", "office", "outlook", "live", "windows", "xbox", "bing", "azure", "msn", "skype"),
        "google" to setOf("googleapis", "googleusercontent", "gstatic", "gmail", "youtube", "withgoogle", "goo"),
        "amazon" to setOf("amazonaws", "amazon", "amzn", "audible"),
        "netflix" to setOf("nflxext"),
        "facebook" to setOf("fb", "fbcdn", "messenger", "meta"),
        "instagram" to setOf("cdninstagram"),
        "whatsapp" to setOf("wa"),
        "linkedin" to setOf("licdn"),
        "dropbox" to setOf("dropboxusercontent"),
        "docusign" to emptySet(),
        "binance" to emptySet(),
        "coinbase" to emptySet(),
        "metamask" to emptySet(),
        "ledger" to emptySet(),
        "trezor" to emptySet(),
        "fedex" to emptySet(),
        "dhl" to emptySet(),
        "usps" to emptySet(),
        "chase" to emptySet(),
        "wellsfargo" to emptySet(),
        "revolut" to emptySet(),
        "spotify" to setOf("scdn"),
        "steam" to setOf("steampowered", "steamcommunity", "steamstatic"),
        "discord" to setOf("discordapp"),
        "telegram" to setOf("t", "telegra")
    )
}
