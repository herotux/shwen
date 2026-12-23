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
