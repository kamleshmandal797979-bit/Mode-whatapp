# Mode WhatsApp

Mode WhatsApp is an independent Android messaging app project. It is not a modified WhatsApp client and is not affiliated with WhatsApp or Meta.

## Current app
- Chats, Status, Calls, and Settings screens.
- Local chat shortcuts and saved text status.
- Dark/light theme.
- Firebase Authentication and Cloud Firestore SDKs are included.
- `FirebaseChatService.kt` provides email registration/sign-in, sign-out, one-to-one message sending, and realtime message-listener methods.

## Firebase setup required for live accounts and chat
The Firebase service is a code foundation; online accounts and messages will not work until a Firebase project is configured and the account/chat screens are connected to it.

1. Create a project in the Firebase Console.
2. Add an Android app with package name `com.modewhatsapp.app`.
3. In Authentication, enable the Email/Password provider.
4. Create a Cloud Firestore database.
5. Copy the Firebase API key, App ID, and Project ID from the project settings.
6. Call `FirebaseChatService.configure(context, apiKey, applicationId, projectId)` once before using account or messaging methods.
7. Publish Firestore security rules that require authentication and verify that only room participants can read/write each room. Do not deploy open test rules.

The service supports email/password authentication; it does not imitate WhatsApp login or collect WhatsApp OTPs. Never put service-account private keys in the Android app.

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
The Firebase service is not yet wired into the visible screens and no live backend is provisioned by this repository. Real-time chat requires the Firebase project setup above and the UI integration. Calls, media sharing, and WhatsApp account integration are not implemented.
