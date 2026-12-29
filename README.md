# PhotoSocial — Expo + React Native

A cross-platform photo-sharing app converted from the original PhotoViewer Android project. Built with Expo, React Native, TypeScript and Supabase.

## Features
- Email/password registration and sign-in
- Public photo and video feed
- Upload photos and videos to the existing Supabase `post-media` bucket
- Like and comment on posts
- Search profiles and follow users
- Activity notifications
- Me profile tab with profile editing, post grid, and follower/following counts

## Supabase configuration
Create `.env` from `.env.example` and fill in the existing Supabase project's URL and publishable key:

```env
EXPO_PUBLIC_SUPABASE_URL=https://YOUR_PROJECT.supabase.co
EXPO_PUBLIC_SUPABASE_ANON_KEY=YOUR_SUPABASE_PUBLISHABLE_KEY
```

Never use a Supabase service-role key in a mobile app. The app expects the existing `profiles`, `posts`, `likes`, `comments`, `follows`, and `notifications` tables and the public Storage bucket named `post-media`.

## Run on your Android phone
1. Install Node.js on a computer or use a supported terminal environment.
2. Run `npm install`.
3. Run `npx expo start`.
4. Install Expo Go on your phone and scan the QR code. For production-like native testing, use an EAS development build.

## Connect Expo EAS
1. Create/sign in to your account at https://expo.dev.
2. In this project run `npx eas-cli login`.
3. Run `npx eas-cli init` and choose/create the Expo project.
4. Copy the generated project UUID into `expo.extra.eas.projectId` in `app.json`, replacing `REPLACE_WITH_EAS_PROJECT_ID`.
5. Configure `EXPO_PUBLIC_SUPABASE_URL` and `EXPO_PUBLIC_SUPABASE_ANON_KEY` in the Expo project's EAS environment variables.

## Connect GitHub Actions
1. Create an Expo access token at https://expo.dev/accounts/[your-account]/settings/access-tokens.
2. In GitHub open **Settings → Secrets and variables → Actions → New repository secret**.
3. Add the secret named `EXPO_TOKEN` and paste the Expo access token.
4. Push to `expo-react-native` to trigger an Android preview APK build.
5. To build a Play Store AAB, open **Actions → Expo EAS Android Build → Run workflow** and select `production`.

The workflow checks TypeScript, validates the EAS project ID, then starts a cloud build. GitHub Actions cannot sign in to Expo or create the user's Expo project automatically; the one-time account setup above is required.

## Branches
- `main`: existing native Android project, unchanged by this Expo conversion.
- `expo-react-native`: Expo React Native conversion and EAS workflow.
