# Changelog

All notable changes to Pure-QR are listed here, newest first.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.5] - Unreleased

### Added
- New code types: **Email**, **SMS**, **Phone**, **Location** and **Calendar event**. The scanner recognises them and offers a button to open your own email, messaging, dialer, maps or calendar app. Nothing is sent from Pure-QR itself.
- **Scan from image:** decode a QR code or barcode from a screenshot or photo using the system photo picker. Processed on the device.
- **Custom center logo:** use any image instead of the automatic icon.
- **SVG export** (vector) of the code in your chosen colors. Frames and logos are only part of PNG and PDF exports.
- **History:** search, favorites (pinned, kept when clearing history and when the 100-item limit is reached) and a Favorite column in the CSV and JSON exports.
- **Home screen shortcuts** (Scan, History) and a one-tap **scan widget**.
- **Payload Inspector:** many more checks, all offline. Look-alike and mixed-alphabet domains, `user@host` tricks, raw IP addresses, link shorteners, risky domain endings, brand impersonation, hidden redirects and unencrypted links; apps, installers, archives and macro documents by real file type; `javascript:` and `data:` links; phone service codes and premium short-code SMS; payment requests and 2FA secrets; open, WEP and hidden Wi-Fi; invisible or text-reversing characters.

### Changed
- The scanner badge now has a **Use caution** state for moderate risk. Before, anything that was not dangerous showed as safe.
- The Payload Inspector help screen in Settings is rewritten: risk levels explained and every check listed.
- Updated for Android 17: `targetSdk` 37, `compileSdk` 37.1.
- Updated build tooling and libraries: Android Gradle Plugin 9.5, Kotlin 2.4, Gradle 9.9, Compose BOM 2026.11, CameraX 1.7 and other AndroidX libraries.
- Privacy policy and website updated to cover image selection, local history storage and the new actions.

### Fixed
- Tracking detection no longer reacts to ordinary words such as "reference"; it matches exact link parameters only.
- Fast double taps no longer open a picker twice, stack a screen twice, or leave a black screen after tapping the back arrow.
- Shortcuts and shared text are no longer handled a second time when the screen is rotated.

## [1.3]

### Added
- New frame styles: Rounded, Thick, Modern and Dotted.
- Custom foreground, background and frame colors.
- Payload Inspector: audit raw code content and detect tracking parameters (UTM, ref, fbclid) locally.

### Fixed
- FileSaver cache-path bug.
