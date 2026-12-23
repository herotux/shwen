# Architecture overview

## Architectural direction

SHWEN follows clean architecture with MVVM at the presentation boundary. The first commit keeps a single Android Gradle module to make the bootstrap small and buildable; package boundaries are established before extracting stable areas into independent Gradle modules.

### Intended dependency direction

- Presentation and feature UI depend on domain contracts.
- Domain contains entities, repository interfaces, and use cases; it must not depend on Android, Compose, Room, or file-system APIs.
- Data implements domain repository contracts and owns Room/data-source mappings.
- Security and crypto expose narrow interfaces; features never manipulate encryption keys or encrypted files directly.
- Platform adapters isolate Android Keystore, BiometricPrompt, CameraX, notifications, and WorkManager.

## Planned package boundaries

`core/common`, `core/security`, `core/crypto`, `core/database`, `core/storage`, `core/backup`, `core/datetime`, `core/localization`, `domain`, `data`, and `feature/*`.

## Data model direction

The model is document-type-driven rather than one database table per document kind. Initial domain concepts:

- Person
- Document and DocumentType
- Category and DocumentField
- DocumentFile
- DocumentRelation
- Reminder
- Tag and DocumentTag
- Favorite
- SecurityEvent and DocumentHistory
- AppSetting and BackupHistory

Identifiers should be random and non-semantic. Document numbers must be strings to preserve leading zeroes. Sensitive values must not be logged or stored as plaintext.

## Lifecycle and deletion

Archive a person without deleting their documents. Use recoverable deletion for documents and attachments. Destructive operations must be transactional and have an explicit confirmation path.

## Date and language

Store dates in a canonical machine-readable representation. Render Jalali or Gregorian dates at the presentation boundary. Persian is RTL; English is LTR. Locale changes must not mutate stored data.
