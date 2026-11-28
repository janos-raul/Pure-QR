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

### Changed
- Updated for Android 17: `targetSdk` 37, `compileSdk` 37.1.
- Updated build tooling and libraries: Android Gradle Plugin 9.5, Kotlin 2.4, Gradle 9.9, Compose BOM 2026.11, CameraX 1.7 and other AndroidX libraries.
- Privacy policy and website updated to cover image selection, local history storage and the new actions.

### Fixed
- Shortcuts and shared text are no longer handled a second time when the screen is rotated.

## [1.3]

### Added
- New frame styles: Rounded, Thick, Modern and Dotted.
- Custom foreground, background and frame colors.
- Payload Inspector: audit raw code content and detect tracking parameters (UTM, ref, fbclid) locally.

### Fixed
- FileSaver cache-path bug.
