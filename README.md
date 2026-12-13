# Pure-QR 📱✨

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android)](https://www.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4+-7F52FF?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![License](https://img.shields.io/badge/License-GPLv3-blue?style=for-the-badge)](LICENSE)
[![Privacy](https://img.shields.io/badge/Privacy-100%25_Offline-success?style=for-the-badge)](public/Pure-QR_PrivacyPolicy.md)

**Pure-QR** is a minimalist, privacy-first Android application designed for generating and scanning QR codes and barcodes. Built with modern Android technologies, it ensures all data stays on your device—no internet, no tracking, no compromise.

---

## 📺 Feature Showcase

<table>
  <tr>
    <td align="center">
      <a href="https://www.youtube.com/watch?v=M7jd88qSAsY">
        <img src="https://img.youtube.com/vi/M7jd88qSAsY/0.jpg" alt="Watch the video" height="320">
      </a>
    </td>
    <td align="center">
      <a href="https://play.google.com/store/apps/details?id=com.pureqr.app">
        <img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80">
      </a>
    </td>
  </tr>
</table>

---

## 🚀 Key Features

### 🔍 Smart Scanner & Inspector
- **Scan from Image:** Decode screenshots and photos, fully on-device.
- **Auto-Detection:** Seamlessly switches between QR codes and barcodes.
- **Auto-Zoom:** Intelligent focus on small or distant codes using Google ML Kit.
- **Payload Inspector:** Audit raw code content before opening. Every scan gets a clear risk level (Low risk, Worth a look, Use caution, High risk) and a list of what was found: look-alike and mixed-alphabet domains, `user@host` tricks, raw IP addresses, link shorteners, hidden redirects, unencrypted links, risky file types, premium-rate SMS, payment requests and tracking parameters (UTM, fbclid, etc.). All checks run on the device.
- **Camera Resolution:** Choose Standard, High or Maximum to read small or thin codes.
- **Shortcuts & Widget:** Home screen shortcuts and a one-tap scan widget.
- **Visual Feedback:** Modern scanning animation with real-time feedback.

### ✍️ Advanced Generator
Generate high-quality, branded QR codes for:
- 📝 **Plain Text**
- 🔗 **URLs & Links**
- 📶 **WiFi Networks** (SSID, Password, Encryption)
- 📇 **Contacts** (vCard format, typed into the form; the app never reads your phonebook)
- 💰 **Crypto Addresses**
- ✉️ **Email, SMS, Phone, Location & Calendar Events**
- 📊 **Barcodes:** Code 128, GS1-128, Code 39, Code 93, Codabar, ITF, ITF-14, EAN-13, EAN-8, UPC-A, UPC-E, ISBN, Data Matrix, Aztec and PDF417. Check digits are added for you, and EAN/UPC codes carry the standard digits under the bars.

### 🎨 Deep Customization
- **Offline Branding:** Choose Foreground, Background, and Frame colors.
- **Dynamic Frames:** Multiple styles including Rounded, Thick, Modern, and Dotted.
- **Shapes & Effects:** Dot and corner shapes, gradients, a transparent background and a frame phrase such as "SCAN ME".
- **Center Logos:** Pick one of 20 ready-made logos in any color, or use your own image.
- **Print Size:** Set the real width in mm (and the bar height for barcodes). PNG, PDF and SVG print at exactly that size.
- **Indigo Night Theme:** A navy dark theme and a light theme, or your wallpaper colors on Android 12 and newer.

### 🗂 History
- **Search & Favorites:** Find past codes and pin the ones you want to keep.
- **Export:** Save your history as CSV or JSON.

### 📤 System Integration
- **Share-to-QR:** Generate codes directly from your browser or other apps via the Android Share sheet.
- **Export Formats:** Save as high-resolution PNG (with its print resolution), PDF at the real size, or scalable SVG in mm.

---

## 📝 What's New

See the [CHANGELOG](CHANGELOG.md).

---

## 🔒 Privacy First

We believe your data belongs to you. 
- **100% Offline:** No internet permission. The app cannot connect to the network at all.
- **No Contacts Permission:** Contact codes are built from what you type.
- **Zero Tracking:** No analytics, no ads, no background services.
- **Local Analysis:** The Payload Inspector identifies tracking links locally without external lookups.
- **[Read our full Privacy Policy](https://raw.githubusercontent.com/janos-raul/Pure-QR/refs/heads/main/public/Pure-QR_PrivacyPolicy.md)**

---

## 🛠 Tech Stack

- **UI:** Jetpack Compose (Material 3)
- **Navigation:** Compose Navigation
- **Camera:** CameraX API
- **ML Engine:** Google ML Kit Barcode Scanning
- **Generation Engine:** ZXing (Zebra Crossing)
- **Storage:** Jetpack DataStore (Preferences)

---

## 📄 License

Pure-QR is free software, licensed under the GNU General Public License, version 3 or (at your option) any later version. See [LICENSE](LICENSE) and [NOTICE](NOTICE), which also lists the third-party components and gives an additional permission for linking with Google ML Kit.

"Free" here means freedom, not price: you may build, study and change the source. The official build with updates, the one on Google Play, is a paid app.

Copyright (C) 2026 Janos Raul Szabo

Source code published before 28 November 2026 was released under the MIT License, and those copies remain available under it.

The only official Pure-QR build is on [Google Play](https://play.google.com/store/apps/details?id=com.pureqr.app).

## Contributing

Bug reports and ideas are welcome as issues. Pull requests are not being accepted for now, see [CONTRIBUTING](CONTRIBUTING.md) for why.

## Trademark

"Pure-QR" and the Pure-QR logo are not covered by the GPL. Forks and redistributed builds must use a different name and icon.

---

Icons in the ready-made logos are from [Material Icons](https://fonts.google.com/icons) (Apache License 2.0).

Developed with ❤️ for a cleaner, safer mobile experience.
