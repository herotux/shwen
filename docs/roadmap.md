# SHWEN roadmap

## Phase 1 — Project foundation
- [x] Establish repository identity and package name
- [x] Add Android Gradle and Compose bootstrap
- [x] Add Persian and English resource baselines
- [x] Document architecture and security requirements
- [ ] Verify build on a clean Android SDK environment
- [ ] Add Gradle wrapper binaries and wrapper validation

## Phase 2 — Vault and key lifecycle
- [ ] Threat model and security review
- [x] Master password enrollment and verification (Argon2id + AES-256-GCM envelope)
- [x] Versioned vault-key envelope and password-based key wrapping\n- [x] Android Keystore biometric-gated key wrapper (CryptoObject-ready API)\n- [ ] Android Keystore device-bound wrapping
- [ ] BiometricPrompt screen integration and physical-device verification
- [ ] Auto-lock and secure task-switcher behavior

## Phase 3 — Data foundation
- [ ] Domain entities and repository contracts
- [ ] Room schema and migration tests
- [ ] SQLCipher integration and database-key lifecycle
- [ ] Encrypted attachment storage

## Phase 4 — Family and documents
- [ ] Family member profiles and archive behavior
- [ ] Document types, categories, and custom fields
- [ ] Document create, edit, archive, restore, and history
- [ ] Favorites, tags, and relations

## Phase 5 — Capture and discovery
- [ ] CameraX document capture
- [ ] Multi-page scan and PDF generation
- [ ] Search and duplicate detection
- [ ] Evaluate on-device OCR, including actual Persian support

## Phase 6 — Reminders and recovery
- [ ] Jalali/Gregorian date presentation
- [ ] Expiry reminders and reboot-safe scheduling
- [ ] Versioned encrypted backup format
- [ ] Backup validation, preview, restore, and device migration

## Phase 7 — Release readiness
- [ ] Accessibility and RTL/LTR review
- [ ] Security, migration, and recovery test suite
- [ ] Performance and storage tests
- [ ] Release signing and reproducible release notes
- [ ] APK install and smoke test on physical devices

A checklist item is complete only after implementation and verification, not merely because it has been designed.
