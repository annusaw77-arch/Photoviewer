# Orbit Chat

Kotlin + Jetpack Compose Android chat app.

## Firebase Realtime Messaging setup (free Spark plan)

The repository includes Firebase Authentication and Realtime Database client support. To activate it:

1. Open https://console.firebase.google.com/ and create a Firebase project. Keep its plan on **Spark (no-cost)**. Do not upgrade to Blaze or attach billing.
2. Add an Android app with package name `com.annur.photo_viewer`.
3. Download `google-services.json` and put it in the repository's `app/` directory (the file must be named exactly `google-services.json`).
4. In Firebase Authentication > Sign-in method, enable **Email/Password**.
5. In Build > Realtime Database, create a database. Choose a nearby region and publish the contents of `database.rules.json` from this repository in the Rules tab.
6. Build the Android app again. The Google Services Gradle plugin is applied automatically when `app/google-services.json` exists.

### Realtime client API

`FirebaseChatRepository` provides email/password account creation and sign-in, sign-out, current-user access, sending messages to `rooms/{roomId}/messages`, and live observation of the latest 100 messages. Use the same room ID on both devices to join the same conversation. Call the listener cleanup function when leaving a chat screen.

The included rules require authentication, permit signed-in users to read room messages, and permit users to create messages only under their own authenticated UID. For a production one-to-one or group chat, add explicit room membership and restrict reads/writes to room members before launch.

### Cost and billing

This adds Firebase Authentication (email/password) and Realtime Database SDKs only. It does not add Cloud Functions, paid APIs, or billing configuration. Remain on the Spark plan and monitor the Firebase console's quotas and usage.

The Firebase config file is intentionally not committed by this change. Add your own downloaded `google-services.json` to `app/` before running the app against Firebase.

## Build

GitHub Actions builds APK and AAB artifacts.
