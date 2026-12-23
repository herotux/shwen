# ADR 0001: Encrypted Room database and key derivation

- Status: Accepted for implementation; API/build verification remains open
- Date: 2026-12-23
- Related: [Issue #4](https://github.com/herotux/shwen/issues/4)

## Context

SHWEN must keep its database encrypted at rest and must not persist a raw database key in preferences, files, or Android Keystore-only storage. The existing vault data key (VDK) is random, 256-bit, and unlocked through the master-password envelope. Password rotation re-wraps the same VDK, so database access must remain stable across password changes.

The legacy `android-database-sqlcipher` package is deprecated. Zetetic's maintained `sqlcipher-android` is the long-term replacement. Its current Community Edition release is 4.22.0, and its Room integration supports both Room 2 and Room 3. Room 2 integration uses `SupportOpenHelperFactory`; SQLCipher's native library must be loaded before use.

## Decision

1. Use SQLCipher for Android Community Edition `net.zetetic:sqlcipher-android:4.22.0@aar`, not the deprecated `android-database-sqlcipher` package and not SQLCipher 5 release candidates.
2. Use AndroidX SQLite `2.7.0` and stable Room 2 `2.8.5` initially. Room 2 avoids taking the Room 3 / compile SDK 37 migration at the same time as the first encrypted database integration.
3. Integrate Room 2 through SQLCipher's `SupportOpenHelperFactory` and explicitly load `sqlcipher` before database initialization.
4. Derive a dedicated 256-bit database passphrase from the VDK using HKDF-SHA-256 with a versioned, domain-separated info label (for example `SHWEN/database/v1`). Attachment encryption will use a different label and key. Do not reuse the VDK directly for SQLCipher or attachments.
5. Derive keys only after a VaultSession is unlocked. Keep derived key bytes in memory for the shortest possible time; clear app-owned byte arrays on all success and failure paths. Do not persist derived keys in SharedPreferences, DataStore, plaintext files, or Android Keystore.
6. Treat Room database lifetime as subordinate to VaultSession lifetime: close the Room database before closing the session, reject new database work while closing/locked, and clear key buffers after close.
7. Enable encrypted database journaling/WAL only after validating that the main database, WAL, SHM and journal files remain encrypted and are removed/handled safely on lock. Do not claim encryption solely because the main database file is unreadable.
8. Keep schema migrations explicit and versioned. Destructive migration is forbidden for user data. Exported Room schemas are committed and migration tests cover every released version.

## Consequences

- Password changes do not require re-encrypting the database because the VDK is unchanged.
- Future VDK rotation requires an explicit data re-encryption/backup migration and must not be implemented as a silent key replacement.
- Database key derivation is deterministic and recoverable from the unlocked VDK; device transfer depends on the portable vault backup design, not the old device's Keystore.
- SQLCipher's API behavior, passphrase buffer ownership, Room 2.8.5 compatibility, and native ABI packaging must be verified by a clean CI build and tests before release.

## Verification required before closing Issue #4

- [ ] Verify SQLCipher 4.22.0 + Room 2.8.5 + AndroidX SQLite 2.7.0 dependency resolution and APK packaging.
- [ ] Verify the exact `SupportOpenHelperFactory` constructor and passphrase-clearing behavior from the selected artifact.
- [ ] Add HKDF known-answer tests and domain-separation tests.
- [ ] Add encrypted Room open/create/reopen/wrong-key tests.
- [ ] Inspect database, WAL, SHM and journal files at rest on a physical device.
- [ ] Verify close-on-lock and key-buffer cleanup.
- [ ] Export Room schemas and test all migrations.

## References

- [SQLCipher for Android README](https://github.com/sqlcipher/sqlcipher-android/blob/master/README.md)
- [SQLCipher 4.22.0 release notes](https://www.zetetic.net/blog/2026/12/15/sqlcipher-4-22-0-and-5-0-0-rc-1-release/)
- [Zetetic migration guide](https://www.zetetic.net/sqlcipher/sqlcipher-for-android-migration/)
- [AndroidX Room release notes](https://developer.android.com/jetpack/androidx/releases/room)
