# SHWEN

**شوون — جای امن چیزهای مهم**

SHWEN is an offline-first, privacy-focused Android document vault for individuals and families. It is designed to keep identity cards, personal documents, scans, and important records securely on the device.

> Project status: early foundation. Do not store real personal documents or secrets in this repository or in the app until the security and recovery release gates pass.

## Product principles

- **Offline by default:** the app does not require an account, server, or internet connection.
- **Local-first privacy:** document content and attachments stay in the app's private storage.
- **Encrypted vault:** database and files will be protected with independently managed cryptographic keys.
- **Family-aware:** multiple people can have separate document ownership within one shared vault.
- **Portable recovery:** encrypted backups are designed to restore on another device using a backup password independent from the device.
- **Persian and English:** Persian is the initial language; English is supported. Jalali and Gregorian date presentation are planned.
- **Explicit sharing:** nothing is exported or shared without a deliberate user action.

## Implemented foundation

- Random 256-bit vault data key.
- Argon2id password-based wrapping and AES-256-GCM authenticated encryption.
- Versioned vault-key envelope, atomic storage, and password rotation.
- Compose first-run vault creation and master-password unlock.
- Optional Android Keystore strong-biometric wrapper connected to AndroidX BiometricPrompt.
- Master-password fallback when biometric authentication is unavailable or invalidated.
- Foreground-exit session lock and Android task-switcher screenshot protection.
- No `INTERNET` permission in the Android manifest.

## Not yet production-ready

- Latest CI verification after the emulator-free workflow change (pending first run).
- Physical-device verification of BiometricPrompt and Keystore backing.
- Configurable idle timeout and full lifecycle/memory review.
- SQLCipher database, encrypted attachments, family/document features, scanner, reminders, and portable encrypted backup.
- Independent threat-model and security review.

**Do not use this build to store real identity documents.** The app is still a security foundation, not a finished or independently audited vault.

## Technology

- Kotlin and Android
- Jetpack Compose and Material 3
- MVVM with clean architecture boundaries
- Argon2id, AES-256-GCM, Android Keystore, and AndroidX BiometricPrompt
- Room / SQLite with SQLCipher integration planned
- CameraX for document capture
- WorkManager and Android notifications

See:
- [Physical-device verification checklist](docs/device-verification.md)
- [Architecture](docs/architecture/overview.md)
- [Security model](docs/security/security-model.md)
- [Key lifecycle](docs/security/key-lifecycle.md)
- [Roadmap](docs/roadmap.md)
- [Development guide](CONTRIBUTING.md)

## Build

Open the project in Android Studio with JDK 17 or newer and Android SDK 36 installed. A verified Gradle wrapper is not yet committed. With Gradle 8.13 installed locally (the Gradle Wrapper is tracked in [Issue #10](https://github.com/herotux/shwen/issues/10)):

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

## License

All rights reserved for now. A project license will be selected before public distribution.
