# SHWEN roadmap

## Phase 1 — Project foundation
- [x] Establish repository identity and package name
- [x] Add Android Gradle and Compose bootstrap
- [x] Add Persian and English resource baselines
- [x] Document architecture and security requirements
- [ ] Verify build on a clean Android SDK environment
- [ ] Add Gradle wrapper binaries and wrapper validation

## Phase 2 — Vault and key lifecycle
- [ ] Threat model and independent security review
- [x] Master password enrollment and verification (Argon2id + AES-256-GCM envelope)
- [x] Versioned vault-key envelope and password-based key wrapping
- [x] Android Keystore biometric-gated key wrapper
- [x] Compose first-run vault creation and master-password unlock screens
- [x] BiometricPrompt enrollment and unlock flow with master-password fallback
- [x] Lock the in-memory session when the app leaves the foreground
- [x] Protect app snapshots in the task switcher with FLAG_SECURE
- [ ] Verify build and automated tests in CI
- [ ] Verify strong-biometric behavior and Keystore backing on physical devices
- [ ] Add configurable idle-timeout locking and lifecycle/memory stress tests
- [ ] Complete threat-model review and cryptographic implementation review

## Phase 3 — Data foundation
- [ ] Domain entities and repository contracts
- [ ] Room schema and migration tests
- [ ] SQLCipher integration and database-key lifecycle
- [ ] Encrypted attachment storage
- [ ] Database integrity, corruption, and wrong-key tests

## Phase 4 — Family and documents
- [ ] Family member profiles and archive behavior
- [ ] Document types, categories, and custom fields
- [ ] Document create, edit, archive, restore, and history
- [ ] Favorites, tags, and relations
- [ ] Document metadata encryption and search-index policy

## Phase 5 — Capture and discovery
- [ ] CameraX document capture
- [ ] Multi-page scan and PDF generation
- [ ] Search and duplicate detection
- [ ] Evaluate on-device OCR, including actual Persian support
- [ ] Verify image orientation, crop, and PDF output on physical devices

## Phase 6 — Reminders and recovery
- [ ] Jalali/Gregorian date presentation
- [ ] Expiry reminders and reboot-safe scheduling
- [ ] Versioned encrypted backup format
- [ ] Backup validation, preview, restore, and device migration
- [ ] Backup compatibility and tamper-resistance tests

## Phase 7 — Release readiness
- [ ] Accessibility and RTL/LTR review
- [ ] Security, migration, and recovery test suite
- [ ] Performance and storage tests
- [ ] Release signing and reproducible release notes
- [ ] APK install and smoke test on physical devices

A checklist item is complete only after implementation and verification, not merely because it has been designed. UI implementation does not count as device verification, and no real personal documents should be imported until all security and recovery gates pass.
