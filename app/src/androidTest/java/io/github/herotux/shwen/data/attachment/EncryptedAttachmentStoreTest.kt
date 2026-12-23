package io.github.herotux.shwen.data.attachment

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.herotux.shwen.security.VaultSession
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class EncryptedAttachmentStoreTest {

    @Test
    fun roundTripAuthenticatesAndDeletesTemporaryPlaintextOnClose() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "attachment-test/${UUID.randomUUID()}")
        val encryptedDirectory = File(root, "encrypted")
        val temporaryDirectory = File(context.cacheDir, "shwen-attachment-test/${UUID.randomUUID()}")
        val store = EncryptedAttachmentStore(encryptedDirectory, temporaryDirectory)
        val session = VaultSession(ByteArray(32) { (it + 3).toByte() })
        val plaintext = ByteArray(180_000) { (it % 239).toByte() }
        val sentinel = "SHWEN_ATTACHMENT_SENTINEL_81C2".toByteArray()
        sentinel.copyInto(plaintext, destinationOffset = 20)
        val encryptedFile = File(encryptedDirectory, "attachment-1.shwen")

        try {
            store.encrypt(session, "attachment-1", ByteArrayInputStream(plaintext))
            assertTrue(encryptedFile.isFile)
            assertFalse(
                "Plaintext sentinel found in encrypted attachment",
                encryptedFile.readBytes().toString(Charsets.ISO_8859_1)
                    .contains(String(sentinel, Charsets.UTF_8))
            )

            val decrypted = store.decryptToTemporaryFile(session, "attachment-1")
            try {
                assertArrayEquals(plaintext, decrypted.file.readBytes())
                assertTrue(decrypted.file.isFile)
            } finally {
                decrypted.close()
            }
            assertFalse(decrypted.file.exists())
            assertTrue(temporaryDirectory.listFiles().orEmpty().isEmpty())
        } finally {
            session.close()
            root.deleteRecursively()
            temporaryDirectory.deleteRecursively()
            plaintext.fill(0)
            sentinel.fill(0)
        }
    }

    @Test
    fun rejectsWrongVaultKeyAndTamperedCiphertextWithoutLeavingPlaintext() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "attachment-tamper/${UUID.randomUUID()}")
        val encryptedDirectory = File(root, "encrypted")
        val temporaryDirectory = File(context.cacheDir, "shwen-attachment-tamper/${UUID.randomUUID()}")
        val store = EncryptedAttachmentStore(encryptedDirectory, temporaryDirectory)
        val correctSession = VaultSession(ByteArray(32) { (it + 9).toByte() })
        val wrongSession = VaultSession(ByteArray(32) { (it + 39).toByte() })

        try {
            store.encrypt(
                correctSession,
                "tamper-case",
                ByteArrayInputStream("confidential test payload".toByteArray())
            )

            assertThrows(Exception::class.java) {
                store.decryptToTemporaryFile(wrongSession, "tamper-case")
            }
            assertTrue(temporaryDirectory.listFiles().orEmpty().isEmpty())

            val encryptedFile = File(encryptedDirectory, "tamper-case.shwen")
            val tampered = encryptedFile.readBytes()
            tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x40).toByte()
            encryptedFile.writeBytes(tampered)
            tampered.fill(0)

            assertThrows(Exception::class.java) {
                store.decryptToTemporaryFile(correctSession, "tamper-case")
            }
            assertTrue(temporaryDirectory.listFiles().orEmpty().isEmpty())
            assertTrue(encryptedFile.isFile)
        } finally {
            correctSession.close()
            wrongSession.close()
            root.deleteRecursively()
            temporaryDirectory.deleteRecursively()
        }
    }

    @Test
    fun startupCleanupRemovesOnlyAbandonedPreviewFiles() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "attachment-cleanup/${UUID.randomUUID()}")
        val encryptedDirectory = File(root, "encrypted")
        val temporaryDirectory = File(context.cacheDir, "shwen-attachment-cleanup/${UUID.randomUUID()}")
        assertTrue(temporaryDirectory.mkdirs())
        val abandoned = File(temporaryDirectory, "shwen-plain-abandoned.tmp").apply {
            writeText("temporary plaintext")
        }
        val unrelated = File(temporaryDirectory, "keep-me.txt").apply {
            writeText("unrelated cache file")
        }

        try {
            EncryptedAttachmentStore(encryptedDirectory, temporaryDirectory).cleanupTemporaryFiles()
            assertFalse(abandoned.exists())
            assertTrue(unrelated.isFile)
        } finally {
            root.deleteRecursively()
            temporaryDirectory.deleteRecursively()
        }
    }

    @Test
    fun rejectsPathTraversalAttachmentIds() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "attachment-id-test/${UUID.randomUUID()}")
        val store = EncryptedAttachmentStore(File(root, "encrypted"), File(root, "temporary"))
        val session = VaultSession(ByteArray(32) { 1 })

        try {
            assertThrows(IllegalArgumentException::class.java) {
                store.encrypt(session, "../outside", ByteArrayInputStream(byteArrayOf(1, 2, 3)))
            }
            assertTrue(!root.exists())
        } finally {
            session.close()
            root.deleteRecursively()
        }
    }
}
