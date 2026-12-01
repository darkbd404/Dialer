# Salam Caller — Dual-SIM & SIP/VoIP Android Dialer

Modern Android Phone Dialer and SIP/VoIP Calling application built with Jetpack Compose (Material 3) and a native Java SIP/Telecom engine.

## Features
- **3-Channel Call Routing**: Dial via **SIM 1**, **SIM 2** (via `TelecomManager` & `PhoneAccountHandle`), or **SIP / VoIP** (`SipEngine` + `IPDialConnectionService`), with per-contact last-used channel memory.
- **SIP Account & Live Balance**: Real-time SIP UDP registration, Digest authentication, RTP G.711 PCMU audio, DTMF, and provider balance API synchronization.
- **Contacts & Recents**: Searchable `ContactsContract` integration with last-used channel badges, alphabetical grouping, and call history filtering.
- **Call Recording with Legal Disclosure**: Ongoing status-bar notification and in-call disclosure banner whenever recording is active, optional start beep, plus playback, delete, and `FileProvider` export.
- **Background Reliability**: `IPDialBackgroundService` foreground service with `ConnectivityManager.NetworkCallback` auto-reconnect, `BOOT_COMPLETED` receiver, and battery-optimization exemption support.

## Building the APK

### Option 1: GitHub Actions
Push this repository to GitHub (`main` or `master` branch) and download the built APK from the **Actions** tab (`salam-caller-debug-apk`).

### Option 2: Local / Android Studio
1. Open the project in Android Studio (JDK 17, Android SDK 36).
2. Or build from terminal:
   ```bash
   ./gradlew assembleDebug
   ```
   The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
