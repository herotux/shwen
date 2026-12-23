package io.github.herotux.shwen.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultSubkeyDeriverTest {
    @Test
    fun hkdfMatchesRfc5869Sha256TestCaseOne() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val info = hex("f0f1f2f3f4f5f6f7f8f9")
        val expected = hex(
            "3cb25f25faacd57a90434f64d0362f2a" +
                "2d2d0a90cf1a5a4c5db02d56ecc4c5bf" +
                "34007208d5b887185865"
        )

        val actual = VaultSubkeyDeriver.hkdfSha256(ikm, salt, info, 42)
        try {
            assertArrayEquals(expected, actual)
        } finally {
            ikm.fill(0)
            salt.fill(0)
            info.fill(0)
            expected.fill(0)
            actual.fill(0)
        }
    }

    @Test
    fun databaseAndAttachmentKeysAreDomainSeparated() {
        val session = VaultSession(ByteArray(32) { it.toByte() })
        val databaseKey = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.DATABASE)
        val attachmentKey = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.ATTACHMENTS)
        val repeatedDatabaseKey = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.DATABASE)

        try {
            assertFalse(databaseKey.contentEquals(attachmentKey))
            assertArrayEquals(databaseKey, repeatedDatabaseKey)
        } finally {
            databaseKey.fill(0)
            attachmentKey.fill(0)
            repeatedDatabaseKey.fill(0)
            session.close()
        }
    }

    @Test
    fun derivationRejectsClosedVaultSession() {
        val session = VaultSession(ByteArray(32) { 7 })
        session.close()

        assertThrows(IllegalStateException::class.java) {
            VaultSubkeyDeriver.derive(session, VaultKeyPurpose.DATABASE)
        }
    }

    @Test
    fun hkdfRejectsOutputLongerThanRfcLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            VaultSubkeyDeriver.hkdfSha256(
                inputKeyMaterial = byteArrayOf(1),
                salt = byteArrayOf(),
                info = byteArrayOf(),
                outputLength = 255 * 32 + 1
            )
        }
    }

    private fun hex(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
