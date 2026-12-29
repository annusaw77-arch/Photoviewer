# PhotoSocial (Android)

A native Java Android photo-sharing starter built with Supabase.

## Included
- Email/password sign-up and sign-in
- User profile basics (display name and bio)
- Public photo/video feed
- Upload images and short videos
- Like and comment on posts
- Follow users and search usernames
- Activity notifications for likes, comments and follows
- Supabase Row Level Security on application tables
- Separate public Storage buckets for avatars and post media

## Backend
Supabase project: `PhotoViewer-Social`
Region: `ap-south-1`
The Android app uses the project's publishable key. Never put a Supabase secret/service-role key in an Android app.

The database schema and storage policies are provisioned by the project setup. Auth email confirmation can be configured in Supabase Dashboard under Authentication.

## Build
GitHub Actions builds a debug APK and release AAB on pushes to `main` and manual workflow dispatch.

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`

The release AAB is unsigned by default. Configure a private upload keystore and GitHub Actions secrets before Play Store release.

## Current limitations
- This is an early functional build, not a production-scale social network.
- Video playback is delegated to an installed Android video player.
- Media size limits are enforced in the app; additional server-side moderation, reporting, blocking, pagination, push notifications and privacy controls are future work.
- Public media URLs are used for community posts. Do not upload sensitive/private media.
