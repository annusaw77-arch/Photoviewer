# Photo Viewer

A lightweight Android photo viewer. Select an image using Android's document picker; the app does not request broad storage access or upload photos.

## Features
- Minimal dark interface
- Open images from device storage
- Uses Android's system document picker
- No account, ads, analytics, or paid API
- Minimum Android version: Android 6.0 (API 23)

## Build
GitHub Actions builds a debug APK and a release AAB on every push to `main`, and when manually started from the Actions tab.

The release AAB produced by this starter workflow is unsigned. A Play Store release requires configuring an upload keystore and GitHub Actions secrets.

## Package
`com.annur.photo_viewer`
