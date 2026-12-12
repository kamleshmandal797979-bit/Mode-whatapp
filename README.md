# Mode WhatsApp

An independent Android companion app starter. It provides a simple home screen and opens the official WhatsApp app when installed.

## Build an APK

The GitHub Actions workflow builds a debug APK on every push to `main`, or when started manually from the Actions tab.

1. Open the repository's **Actions** tab.
2. Select **Android APK** and run the workflow, or wait for a push build.
3. Open the completed workflow run.
4. Download the `mode-whatsapp-debug-apk` artifact.

For a local build with JDK 17 and Gradle 8.9:
```bash
gradle assembleDebug
```

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Important

This is not a modified WhatsApp client and is not affiliated with WhatsApp or Meta. It does not imitate WhatsApp sign-in or collect passwords, verification codes, or OTPs. Real WhatsApp account access remains inside the official WhatsApp app.
