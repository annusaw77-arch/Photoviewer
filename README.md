# Orbit Chat

Kotlin + Jetpack Compose Android chat app using a separate Supabase project.

## Backend

- Project: Orbit-Chat
- Region: South Asia (Mumbai)
- URL: https://fekljxigumxlgcfyvvex.supabase.co
- Client key: Supabase publishable key (safe for Android clients; never use a secret/service-role key in the app)
- Database: PostgreSQL with Row Level Security enabled on every app table.
- Realtime: Supabase Realtime Postgres Changes on `public.messages`.

## Features in the backend

- Email/password sign-up and sign-in through Supabase Auth.
- User profiles created automatically after sign-up.
- One-to-one and group conversation data model.
- Conversation membership checks for reads.
- Messages limited to conversation members and sender-owned inserts.
- Realtime message event publication.

## Free-tier safeguards

Use the Supabase Free plan only. No paid add-ons, Edge Functions, external APIs, or Firebase dependencies are configured. Free projects may pause after inactivity and usage is subject to Supabase quotas. Monitor the dashboard before scaling.

## Android configuration

The project URL and publishable key are supplied as BuildConfig values in `app/build.gradle`. The publishable key is intended for client apps. Do not add a Supabase secret key or service-role key to this repository.

## Database schema

The `orbit_chat_core_schema` migration creates profiles, conversations, conversation_members, and messages. RLS is enabled on all four tables. The auth trigger creates each user's profile.

## Build

GitHub Actions builds a debug APK and release AAB on pushes to `kotlin-chat-app`.
