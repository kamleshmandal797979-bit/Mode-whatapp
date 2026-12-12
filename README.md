# Mode WhatsApp

Mode WhatsApp is an independent Android messaging app project. It is not a modified WhatsApp client and is not affiliated with WhatsApp or Meta.

## App status
- Chats, Status, Calls, and Settings screens.
- Local chat shortcuts and saved text status.
- Dark/light theme.
- Supabase Kotlin SDK dependencies are configured for Auth, Postgres, and Realtime.
- Supabase database schema and Row Level Security policies are in `supabase/schema.sql`.
- Live account and chat screens still need to be connected to the Supabase client and configured with a real Supabase project.

## Supabase setup
1. Create a Supabase project.
2. Open **SQL Editor** in the Supabase Dashboard.
3. Run the complete contents of `supabase/schema.sql`.
4. In Project Settings / Connect, copy the Project URL and publishable key (or legacy anon key).
5. Provide the Project URL and publishable key to configure the Android app. Never put a service-role/secret key in an APK or share it in chat.

The database uses authenticated-user policies. Users can only read conversations and messages where they are members. A production app should also validate invitation/member creation server-side before public launch.

## Build an APK
GitHub Actions builds a debug APK on every push to `main`, or when started manually from the Actions tab.

1. Open the repository's **Actions** tab.
2. Select **Android APK** and run the workflow, or wait for a push build to finish.
3. Open the completed workflow run.
4. Download the `mode-whatsapp-debug-apk` artifact ZIP and extract the APK.

For a local build with JDK 17 and Gradle 8.9:
```bash
gradle assembleDebug
```

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Important
The current visible screens are still a local prototype and WhatsApp shortcuts. Supabase SDK and schema are groundwork, not proof of a working online messenger. Live signup, sign-in, conversations, message sending, realtime updates, media, voice/video calls, and push notifications must be implemented and tested before calling the app complete. The app does not collect WhatsApp passwords or OTPs.
