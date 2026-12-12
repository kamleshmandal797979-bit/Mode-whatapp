# Mode WhatsApp

Mode WhatsApp is an independent Android companion app that provides quick shortcuts to the official WhatsApp apps.

## Features
- Open the official WhatsApp Messenger app.
- Open WhatsApp Business.
- Start a WhatsApp chat using an international phone number without saving it to contacts (opens WhatsApp's official `wa.me` flow).
- Share typed text using Android's share sheet and choose WhatsApp.
- No account sign-in, password collection, OTP collection, or special permissions.

## Build an APK
The GitHub Actions workflow builds a debug APK on every push to `main`, or when started manually from the Actions tab.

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
This is not a modified WhatsApp client and is not affiliated with WhatsApp or Meta. It does not imitate WhatsApp sign-in or collect passwords, verification codes, or OTPs. Messaging and account functions are handled by the official WhatsApp app.
