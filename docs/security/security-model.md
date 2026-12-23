# Security model

## Non-negotiable principles

1. Offline by default. The Android manifest must not request the INTERNET permission.
2. Never commit real documents, personal data, passwords, signing keys, recovery keys, or device-specific secrets.
3. Encrypt document attachments before they are written to persistent storage.
4. Use authenticated encryption (AES-256-GCM) with a unique nonce for each encryption operation.
5. Keep the vault data-encryption key random and independent from the user's login password.
6. Derive password-based wrapping keys with a memory-hard KDF such as Argon2id. Parameters and format versions must be stored with the encrypted envelope and reviewed before release.
7. Use Android Keystore to protect device-bound key material. Do not treat biometric templates as app-accessible data.
8. Use Android BiometricPrompt; retain a master-password recovery path.
9. Backups must be portable: backup encryption must not depend on the old device's Keystore. Use a separate backup password and a versioned authenticated format.
10. Do not log document content, identifiers, passwords, key material, or decrypted file paths.

## Threats to address

- Unauthorized physical access to an unlocked or locked device
- App data extraction, backup leakage, and temporary-file leakage
- Malformed or tampered backup files
- Weak or reused passwords
- Biometric enrollment changes and Keystore key invalidation
- Screenshots, task-switcher previews, clipboard, and exported files
- Interrupted writes, storage exhaustion, and corrupted databases

## Implemented in the current foundation

- A random 256-bit vault key is generated independently of the master password.
- The vault key is wrapped with a key derived using Argon2id (version 1.3, 3 iterations, 64 MiB, one lane) and AES-256-GCM.
- The envelope is versioned, validates KDF bounds, authenticates its metadata, and is stored with Android AtomicFile under noBackupFilesDir.
- Password rotation re-wraps the same vault key with a fresh salt and nonce.\n- An optional Android Keystore AES-GCM wrapper is prepared for per-operation strong-biometric authentication through BiometricPrompt CryptoObject. The device-bound wrapper is excluded from backup and is invalidated when biometric enrollment changes.
- Password character arrays, derived keys, and temporary session key copies are cleared on a best-effort basis.

## Planned controls

- SQLCipher-backed database after dependency and key-management review
- AES-GCM encrypted attachment container
- Android Keystore/BiometricPrompt UI integration, invalidation recovery UX, and physical-device verification
- Configurable auto-lock and secure task-switcher preview
- Exclude vault data from Android cloud backup and device transfer
- Explicit, user-initiated exports only
- Temporary plaintext files avoided; where unavoidable, tightly scoped and removed after use

## Important implementation boundary

The current key manager is an initial implementation, not a completed security certification. Android Keystore integration, biometric authentication, lockout policy, in-memory lifecycle review, backup/recovery, and on-device performance testing remain open. The app must not yet be used as the sole storage location for real documents.

## Release gate

Do not use real personal documents until key lifecycle, lockout/recovery, backup restore, tamper detection, migration, log inspection, and device-transfer tests pass. Security claims must match verified implementation; this document describes requirements, not completed controls.
