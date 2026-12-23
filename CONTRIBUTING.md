# Development guide

## Before changing code

- Read the architecture overview and security model.
- Keep the application offline; do not add the INTERNET permission.
- Never add real personal documents, credentials, signing files, or recovery material.
- Prefer small, reviewable commits.
- Add tests for persistence, encryption, migrations, backup parsing, and destructive operations.
- Do not claim a security feature is complete until its failure paths have been tested.

## Local build

Requirements:
- JDK 17
- Android SDK Platform 36
- Android Gradle Plugin-compatible Gradle 8.13

Run:

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

The Gradle wrapper is not checked in yet. It must be generated and verified in a trusted Android/Gradle environment before CI relies on it.

## Pull requests

Describe:
- What changed and why
- Security and privacy implications
- Tests run and their results
- Known limitations and follow-up work


## GitHub delivery workflow

1. Open or select a GitHub issue with a clear scope and acceptance criteria.
2. Create a focused branch from the latest reviewed development base.
3. Keep each pull request small enough to review. Link the issue with `Closes #N` only when the issue is fully completed.
4. Keep the PR as draft until implementation and self-review are complete.
5. Update `docs/roadmap.md`, architecture/security docs, and tests whenever implementation or behavior changes.
6. Do not merge while CI is red, pending, or missing required checks.

## CI and physical-device testing

Required CI runs JVM unit tests, assembles the debug APK, and uploads a short-lived artifact. CI intentionally does not boot an Android emulator.

Checks that require Android hardware must be recorded in `docs/device-verification.md` with device model, Android version, commit SHA, date, exact steps, and result. This includes Android Keystore, BiometricPrompt, camera, notification delivery, and hardware-backed key verification.

## Security rules

- Never commit real documents, personal information, passwords, recovery codes, signing keys, or device-specific secrets.
- Do not add the `INTERNET` permission without a documented security review and explicit product decision.
- Never store raw vault/database/attachment keys in preferences or plaintext files.
- Do not log document content, sensitive metadata, passphrases, keys, or decrypted paths.
- Do not use destructive Room migrations for user data.
- Do not mark security or recovery work complete based on code review alone; include tests and physical-device evidence.
- Do not use real personal documents until the release gates in the roadmap are approved.
