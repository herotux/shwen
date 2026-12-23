# Physical-device verification checklist

This checklist is for checks that cannot be established by JVM unit tests or APK assembly. Do not mark an item complete until the exact device, Android version, result, and date are recorded in the linked GitHub issue or PR.

## Test record

- Device model:
- Android version / security patch:
- SHWEN commit:
- Test date:
- Tester:

## Vault and Android Keystore

- [ ] Create a vault with a valid master password.
- [ ] Reject a password shorter than the documented minimum.
- [ ] Unlock with the correct password; reject an incorrect password without revealing which validation step failed.
- [ ] Force-stop and relaunch; verify the vault remains locked and unlock works.
- [ ] Background the app and return; verify the configured lock policy is enforced.
- [ ] Verify the task switcher does not reveal the vault screen.
- [ ] Enroll strong biometrics and complete biometric unlock.
- [ ] Cancel biometric prompt; verify safe fallback to master password.
- [ ] Trigger biometric lockout/unavailability; verify fallback and no unrecoverable state.
- [ ] Change biometric enrollment; verify invalidated wrapper is discarded and master-password recovery works.
- [ ] Record whether the Keystore key is hardware-backed where the platform exposes that information; do not claim hardware backing when it cannot be verified.
- [ ] Rotate the master password; verify new password works and old password fails.
- [ ] Exercise low-storage/interrupted-write behavior where safely testable.

## Database and attachments (after implementation)

- [ ] Run `SqlCipherRoomVerificationTest` on a physical Android device; confirm same-key close/reopen, absence of the test sentinel in the encrypted database bytes, and wrong-key rejection without deletion.
- [ ] Record the test APK commit, device model, Android version, test output and database-file inspection result. CI only compiles/packages this instrumentation test; it does not execute it.
- [ ] Create a fresh vault and database under the app's no-backup private directory; verify Android Auto Backup cannot include the database and no plaintext SQLite fallback is used.
- [ ] Insert test-only people, document types, documents and custom fields; close the database handle and reopen with the same vault.
- [ ] Verify all inserted records survive close/reopen and that archived people/documents remain recoverable.
- [ ] Attempt to open a copied test database with a different derived key; verify it fails closed without destructive recovery.
- [ ] Corrupt a disposable copy of the database; verify a safe error and preserve the original test database.
- [ ] Inspect the database file and any rollback-journal/temporary sidecars for a unique plaintext sentinel placed only in test metadata.
- [ ] Verify TRUNCATE journal mode leaves no persistent WAL/SHM files after close; if sidecars appear, inspect and document their contents.
- [ ] Lock the vault through the actual app lifecycle; verify the database handle closes before the vault session is cleared and DAO use after close fails.
- [ ] Verify repeated close is safe and the same database handle cannot be reused after lock.
- [ ] Confirm attachment files are encrypted before persistent write; inspect encrypted bytes for a unique test-only plaintext sentinel.
- [ ] Verify a large attachment is encrypted/decrypted in bounded-memory streaming operation.
- [ ] Verify wrong vault key, modified ciphertext, modified header, truncated file and unsupported format all fail closed.
- [ ] Verify authenticated decryption does not return a plaintext handle before GCM tag validation succeeds.
- [ ] Verify closing the decrypted attachment deletes its private-cache plaintext file; verify failed decryption removes partial plaintext.
- [ ] Confirm cancelled/failed capture removes temporary plaintext files, including after app restart where feasible.

## MVP functional smoke test

- [ ] Create a test vault, lock it, force-stop and unlock again.
- [ ] Add a synthetic family member and confirm it remains after relaunch.
- [ ] Add a synthetic document and confirm it remains after relaunch.
- [ ] Import a non-sensitive test file; inspect the persistent attachment bytes for absence of a known plaintext sentinel.
- [ ] Confirm the attachment metadata is present in SQLCipher and that locking closes Room before the vault session.
- [ ] If supported, enroll strong biometrics, lock, and unlock with biometrics; verify master-password fallback.

## Camera, PDF and reminders (after implementation)

- [ ] Capture a page in portrait and landscape.
- [ ] Verify rotation, crop, edge detection and multi-page order.
- [ ] Export/preview PDF and verify readable output.
- [ ] Verify reminder scheduling, edits, cancellation and reboot recovery.
- [ ] Confirm lock-screen notifications reveal no sensitive document details.

## Backup and recovery (after implementation)

- [ ] Create an encrypted backup using a dedicated backup password.
- [ ] Restore on a different physical device without the original Keystore.
- [ ] Reject wrong-password, tampered, truncated and oversized backup files.
- [ ] Interrupt restore safely and verify the previous vault remains recoverable.
- [ ] Verify restored document metadata, attachments, relations and reminders.

## Sign-off

- [ ] All applicable checks pass.
- [ ] Failures are recorded as GitHub issues with reproduction steps.
- [ ] No real personal documents are used in test fixtures.
- [ ] Security and recovery release gates are approved.
