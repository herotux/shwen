# SHWEN roadmap

This roadmap is the source of truth for delivery order. Work is tracked in GitHub Issues; each phase must satisfy its acceptance criteria before being marked complete. A checkbox means implementation **and verification** are complete, not merely designed.

## Delivery rules

- Work in small, reviewable branches and pull requests; do not merge without review and green required checks.
- Every change must have a linked issue, tests, and updated documentation where behavior or security changes.
- CI runs JVM unit tests and assembles a debug APK. It does **not** boot an emulator.
- Android Keystore, BiometricPrompt, CameraX, notifications, and device lifecycle behavior are verified on physical devices using [the device checklist](device-verification.md).
- Never place real documents, secrets, passwords, signing keys, or recovery material in this public repository.
- Do not import real personal documents into SHWEN until the security, database encryption, attachment encryption, and portable backup/restore gates all pass.

## Phase 1 — Project foundation

- [x] Establish repository identity and package name
- [x] Add Android Gradle and Compose bootstrap
- [x] Add Persian and English resource baselines
- [x] Document architecture and security requirements
- [x] Verify baseline CI without an emulator: unit tests, debug APK assembly, and artifact upload passed in [run #49](https://github.com/herotux/shwen/actions/runs/51274354841); latest security changes are being re-verified in [run #54](https://github.com/herotux/shwen/actions/runs/51274927531)
- [ ] Add Gradle wrapper binaries, pin distribution checksum, and validate clean-checkout build (Issue [#10](https://github.com/herotux/shwen/issues/10))

## Phase 2 — Vault and key lifecycle

Tracking: [Issue #3 — Security gate](https://github.com/herotux/shwen/issues/3)

- [ ] Complete threat model and independent security review
- [x] Master-password enrollment and verification (Argon2id + AES-256-GCM envelope)
- [x] Versioned vault-key envelope and password-based key wrapping
- [x] Android Keystore biometric-gated key wrapper
- [x] Compose first-run vault creation and master-password unlock screens
- [x] BiometricPrompt enrollment and unlock flow with master-password fallback
- [x] Lock the in-memory session when the app leaves the foreground
- [x] Protect app snapshots in the task switcher with FLAG_SECURE
- [ ] Verify CI unit tests and APK artifact for the latest security-hardening commit ([run #54](https://github.com/herotux/shwen/actions/runs/51274927531))
- [ ] Verify strong-biometric behavior and Keystore backing on a physical device
- [ ] Add configurable idle-timeout locking and lifecycle/memory stress tests
- [ ] Complete cryptographic implementation review and threat-model remediation

## Phase 3 — Data foundation

Tracking: [Issue #4 — Room, SQLCipher and database-key lifecycle](https://github.com/herotux/shwen/issues/4)

- [x] Initial Room entities and DAO contracts (people, document types, documents, custom fields; runtime verification pending)
- [ ] Room schema export committed and migration tests (version-1 schema committed; migration coverage still pending)
- [ ] SQLCipher-backed Room entry point and vault-scoped close lifecycle implemented (runtime verification pending)
- [ ] SQLCipher instrumentation harness covers same-key reopen, encrypted-file sentinel check and wrong-key rejection; CI packaging and physical-device execution pending (PR [#21](https://github.com/herotux/shwen/pull/21))
- [x] Encrypted attachment storage: streaming AES-256-GCM file format, attachment-purpose HKDF key, authenticated attachment ID, atomic ciphertext writes, and authenticated private-cache decryption implemented in PR [#22](https://github.com/herotux/shwen/pull/22); CI and device verification pending
- [ ] MVP dashboard and basic create/import flows implemented in PR [#23](https://github.com/herotux/shwen/pull/23); CI and physical-device verification pending
- [ ] Database integrity, corruption, wrong-key and interrupted-migration tests

## Phase 4 — Family and documents

Tracking: [Issue #5 — Family and document domain](https://github.com/herotux/shwen/issues/5)

- [ ] Family member profiles and archive behavior without cascading document deletion
- [ ] Document types, categories, and custom fields
- [ ] Document create, edit, archive, restore, and history
- [ ] Favorites, tags, and relations
- [ ] Document metadata encryption and search-index policy

## Phase 5 — Capture and discovery

Tracking: [Issue #6 — Capture, PDF, search and Persian OCR](https://github.com/herotux/shwen/issues/6)

- [ ] CameraX document capture
- [ ] Multi-page scan and PDF generation
- [ ] Search and duplicate detection
- [ ] Evaluate on-device OCR, including actual Persian support and offline licensing
- [ ] Verify image orientation, crop, temporary-file cleanup and PDF output on physical devices

## Phase 6 — Reminders and recovery

- [ ] Jalali/Gregorian date presentation and conversion tests
- [ ] Expiry reminders and reboot-safe scheduling (Issue [#7](https://github.com/herotux/shwen/issues/7))
- [ ] Versioned encrypted .shwenbak format (Issue [#8](https://github.com/herotux/shwen/issues/8))
- [ ] Backup validation, preview, restore, rollback and device migration
- [ ] Backup compatibility and tamper-resistance tests

## Phase 7 — Release readiness

Tracking: [Issue #9 — Release readiness](https://github.com/herotux/shwen/issues/9)

- [ ] Accessibility and RTL/LTR review
- [ ] Security, migration and recovery test suite
- [ ] Performance and storage tests
- [ ] Release signing and reproducible release notes
- [ ] APK install, upgrade and smoke test on physical devices
- [ ] Final go/no-go review; no open critical/high security findings

## Current execution checkpoint

- Current working branch: `feature/installable-vault-mvp`
- Current pull request: [#23](https://github.com/herotux/shwen/pull/23) (draft; stacked on encrypted attachment storage PR #22; intentionally not merged)
- The first testable vault UI now supports family-member creation, basic document records, encrypted file import and optional biometric enrollment. This is an MVP for synthetic-data testing, not a production release.
- Attachment metadata is stored in Room schema version 2 with an explicit 1→2 migration; CI schema export and device migration verification remain required.
- Emulator-based instrumentation test has been removed from the required CI workflow by design. Device-specific checks remain required on real hardware.
- The CI workflow now uploads the debug APK as a short-lived artifact after tests/build succeed.
- The first run of the revised workflow must be observed before CI is marked green.

## GitHub tracking

- [All open SHWEN issues](https://github.com/herotux/shwen/issues)
- [Pull requests](https://github.com/herotux/shwen/pulls)
- [Actions](https://github.com/herotux/shwen/actions)
- [Device verification checklist](device-verification.md)
