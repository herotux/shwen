# SHWEN

**شوون — جای امن چیزهای مهم**

SHWEN is an offline-first, privacy-focused Android document vault for individuals and families. It is designed to keep identity cards, personal documents, scans, and important records securely on the device.

> Project status: foundation in progress. Do not store real personal documents or secrets in this repository.

## Product principles

- **Offline by default:** the app does not require an account, server, or internet connection.
- **Local-first privacy:** document content and attachments stay in the app's private storage.
- **Encrypted vault:** database and files are protected with independently managed cryptographic keys.
- **Family-aware:** multiple people can have separate document ownership within one shared vault.
- **Portable recovery:** encrypted backups can be restored on another device using a backup password independent from the device.
- **Persian and English:** Persian is the initial language; English is supported. Jalali and Gregorian date presentation are planned.
- **Explicit sharing:** nothing is exported or shared without a deliberate user action.

## Security foundation status

The initial vault-key lifecycle is implemented in the source tree:
- Random 256-bit vault data key
- Argon2id password-based wrapping and AES-256-GCM authentication
- Versioned envelope storage with atomic writes and password rotation
- Optional Android Keystore wrapper prepared for strong-biometric authentication

The BiometricPrompt screen, auto-lock policy, encrypted database/files, and portable backup are still under development. This is not yet a production-ready secure vault; do not store real documents until the release security gates pass. CI is configured to run unit tests, assemble the debug APK, and execute Android instrumentation tests.

## Technology

- Kotlin and Android
- Jetpack Compose and Material 3
- MVVM with clean architecture boundaries
- Room / SQLite with SQLCipher integration planned
- Android Keystore and Android BiometricPrompt
- CameraX for document capture
- WorkManager and Android notifications

Security-sensitive components will be implemented and reviewed before the app is used with real documents.

## Repository layout

The initial Android application lives in `app/`. Domain, data, security, storage, backup, scanner, localization, and feature boundaries are kept explicit so they can be extracted into Gradle modules as the codebase stabilizes.

See:
- [Architecture](docs/architecture/overview.md)
- [Security model](docs/security/security-model.md)
- [Roadmap](docs/roadmap.md)
- [Development guide](CONTRIBUTING.md)

## Build

Open the project in a recent Android Studio release with JDK 17 or newer and Android SDK 36 installed. The Gradle wrapper will be added when its binary wrapper files can be generated and verified. For now, use a local Gradle 8.13 installation:

```bash
gradle :app:assembleDebug
```

## License

All rights reserved for now. A project license will be selected before public distribution.
