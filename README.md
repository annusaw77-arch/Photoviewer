# Orbit Chat — Android

A native Android chat-app starter built with Kotlin and Jetpack Compose.

## Current build

- Kotlin 2.0.21 and Jetpack Compose Material 3
- Modern conversation inbox with avatars, presence labels and unread counts
- Search conversations
- One-to-one conversation screen
- Send messages in the interactive local demo
- Message timestamps, day separators and message bubbles
- Calls-to-action for new chats, attachments and profile
- Light, clean visual design with a dark navy accent

## Run

Open this repository in Android Studio or import it into a compatible Android Gradle environment. Use JDK 17 and Android SDK 35, then run:

```bash
gradle assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds a debug APK and release AAB on pushes to `main` and manual workflow dispatch.

## Important

This first milestone is an interactive UI prototype. Messages are held in memory on the device and are not yet delivered to other users. Authentication, server-side conversations, push notifications, media uploads and end-to-end encryption are not connected. Do not treat the sample conversations as real user data.

The existing PhotoSocial Java activity has been replaced by the Kotlin activity. The original repository history remains available on the `main` branch.
