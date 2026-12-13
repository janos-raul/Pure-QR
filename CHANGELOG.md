# Changelog

All notable changes to Pure-QR are listed here, newest first.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.7] - 2026-12-13

### Added
- **Six more barcode formats:** GS1-128, ITF-14, Code 93, Codabar, UPC-E and ISBN, for 15 in all. The format is picked from a menu grouped into General and logistics, Products and 2D.
- **Standard digits under EAN and UPC barcodes**, laid out as on retail packaging, and a switch to hide the text under any barcode.
- **Check digits** are added for EAN, UPC, ITF-14 and the GS1 (01) product number. An ISBN can be typed as ISBN-10 or ISBN-13 and becomes its 978/979 barcode. GS1-128 takes fields such as `(01)…(17)…(10)…` and checks each one.
- **Print size** for every code: the width in mm (2, 3, 5 or 10 cm, or any width), and for barcodes the bar height too. PNG images carry their print resolution, PDFs place the code at its real size, and SVGs are sized in mm. A warning shows when bars get too thin to scan.
- **Wallpaper colors** setting (Android 12 and newer), off by default.

### Changed
- **Indigo Night theme:** a navy dark theme with outlined cards that stand out from the background, a solid indigo Scan card, and a matching light theme. Pure-QR's own colors are used unless you turn on Wallpaper colors.
- Barcode screens tell you how many digits are still missing, and a compact preview stays visible above the keyboard while you type.
- Slimmer top bar on the generator screens.
- Every code opened from the home screen starts from the default style: a gradient or shape picked for one code no longer turns up on the next. The print size is kept.
- Saved QR images without a print size are 1024 px wide (they were 512 px).
- Updated build tooling and libraries: Kotlin 2.5, Compose BOM 2026.12 and Gradle 9.9.4.

### Fixed
- History no longer fills up with half-typed copies of a code when you pause while typing. The code you are editing stays one entry that updates as you type; saving, sharing or printing it, emptying the form or opening another screen starts a new one.
- Picking a color preset could leave the preview, and what you saved, in the old colors when the two colors were redrawn out of order.
- Large Data Matrix, Aztec and PDF417 codes are drawn much faster.

## [1.6] - 2026-11-29

### Added
- **Redesigned Style card** in the generator: frames are shown as small previews, and every color is one row with a swatch that opens a bottom sheet with the palette and the custom picker.
- **Shape tab** (QR codes): eight styles for the dots (square, rounded, dots, liquid, horizontal and vertical bars, diamonds, small squares), eight corner border shapes and eight corner center shapes (including sunburst, star, diamond and cross), with their own colors. Every combination is checked to still decode.
- **Gradient** from the code color to a second color, and a **transparent background** for PNG and SVG.
- **Frame phrase and font:** an optional text such as "SCAN ME" in a band under the code, in seven fonts. PDF export keeps the picture's proportions.
- **Logos:** the ready-made logos can be recolored, and there are 11 new ones (Electric, Power, Battery, Light, Chip, Circuit board, Tools, Home, Shop, Star and Heart). Adding your own picture is a clear button.
- **Location:** a **Paste location link** button and link pasting read the coordinates from Google Maps, WhatsApp, Apple Maps, OpenStreetMap, Waze and geo: links, or plain "lat, lon", offline. A place shared from a maps app opens as a Location code. Short links (maps.app.goo.gl) cannot be followed without internet, and the app says so.
- **Open source licenses** screen in Settings, with the third-party components and the full Apache 2.0 text, available offline.
- SVG export now includes the chosen dot and corner shapes, the gradient and the transparent background.

### Fixed
- Opening an item from History no longer saves it again as a new entry at the top.
- The PDF export no longer stretches wide codes (barcodes) into a square.

## [1.5] - 2026-11-28

### Added
- New code types: **Email**, **SMS**, **Phone**, **Location** and **Calendar event**. The scanner recognises them and offers a button to open your own email, messaging, dialer, maps or calendar app. Nothing is sent from Pure-QR itself.
- **Scan from image:** decode a QR code or barcode from a screenshot or photo using the system photo picker. Processed on the device.
- **Custom center logo:** use any image instead of the automatic icon.
- **SVG export** (vector) of the code in your chosen colors. Frames and logos are only part of PNG and PDF exports.
- **History:** search, favorites (pinned, kept when clearing history and when the 100-item limit is reached) and a Favorite column in the CSV and JSON exports.
- **Home screen shortcuts** (Scan, History) and a one-tap **scan widget**.
- **More barcode formats:** EAN-13, UPC-A, EAN-8, Code 39, ITF, Data Matrix, Aztec and PDF417 next to Code 128, chosen inside the Barcode screen (Linear and 2D groups). Each format checks what you type, adds the check digit for EAN and UPC, and a scanned barcode opens in its own format. History and the SVG export keep the format too.
- **Camera resolution** setting for the scanner: Standard (the default, as before), High and Maximum, for reading small or thin codes.
- **Ready-made center logos:** Link, Location, Email, Phone, Chat, Wi-Fi, Contact, Payment and Bitcoin, drawn on the device, plus a cross to remove the logo.
- **Payload Inspector:** many more checks, all offline. Look-alike and mixed-alphabet domains, `user@host` tricks, raw IP addresses, link shorteners, risky domain endings, brand impersonation, hidden redirects and unencrypted links; apps, installers, archives and macro documents by real file type; `javascript:` and `data:` links; phone service codes and premium short-code SMS; payment requests and 2FA secrets; open, WEP and hidden Wi-Fi; invisible or text-reversing characters.

### Changed
- Pure-QR is now free software under the **GNU General Public License, version 3 or later** (it was MIT). The LICENSE is replaced, a NOTICE adds the third-party components and an additional permission for Google ML Kit, and the name and logo are not covered by the license. Source code published before 28 November 2026 stays available under MIT.
- Risk levels have the same names everywhere (scanner badge, label on the code, result card and help): **Low risk**, **Worth a look**, **Use caution** and **High risk**. "Safe" is gone, because a check on the device cannot promise a code is safe.
- The **Import from Contacts** button is removed from the Contact (vCard) screen. You type the details yourself, and Pure-QR no longer asks for the Contacts permission at all.
- The automatic logos for Wi-Fi, Contact and Crypto codes use the same new badges instead of the old drawn icons, and can now be switched off.
- The "URL" type is now called "Link".
- The scanner badge now has a **Use caution** state for moderate risk. Before, anything that was not dangerous showed as safe.
- Wallpaper colors (Android 12 and newer) are used again. The blue brand palette from 1.4 is now the fallback for older Android versions.
- The Payload Inspector help screen in Settings is rewritten: risk levels explained and every check listed.
- Updated for Android 17: `targetSdk` 37, `compileSdk` 37.1.
- Updated build tooling and libraries: Android Gradle Plugin 9.5, Kotlin 2.4, Gradle 9.9, Compose BOM 2026.11, CameraX 1.7 and other AndroidX libraries.
- Privacy policy and website updated to cover image selection, local history storage and the new actions.

### Fixed
- With several codes of the same content in view, only the one you picked gets the box and label, instead of every copy.
- Text typed in one generator screen no longer shows up when you open that screen again or another one. Every screen opened from the home screen starts empty; your colors and frame stay.
- An empty Wi-Fi or Contact form no longer makes a code, so empty entries stop appearing in History.
- Tracking detection no longer reacts to ordinary words such as "reference"; it matches exact link parameters only.
- Fast double taps no longer open a picker twice, stack a screen twice, or leave a black screen after tapping the back arrow.
- Shortcuts and shared text are no longer handled a second time when the screen is rotated.

## [1.4] - April 2026 (build 6)

Reconstructed from the recovered source of the Google Play release. Changes before this build are not listed.

### Added
- **About** in Settings opens the website, pure-qr.eu.
- **Clear All History** in Settings, with a confirmation.
- **Zoom controls** in the scanner: tap to zoom, a zoom level label and a zoom-out button.
- A "Pure Blue" color swatch for codes.

### Changed
- Fixed blue brand colors replace the purple theme and the app no longer follows the wallpaper colors.
- Scanner state (selected code, tab, flash) is kept when the screen rotates.
- History export saves the file to Downloads/Pure-QR and confirms it, instead of opening the share sheet.
- Export file names are checked for invalid characters and limited to 50 characters.
- Sharper QR preview and subtle card shadows.

### Fixed
- The theme setting survives release builds (R8 keep rule).

## [1.3]

### Added
- New frame styles: Rounded, Thick, Modern and Dotted.
- Custom foreground, background and frame colors.
- Payload Inspector: audit raw code content and detect tracking parameters (UTM, ref, fbclid) locally.

### Fixed
- FileSaver cache-path bug.
