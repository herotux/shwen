package io.github.herotux.shwen.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultEnvelopeTest {
    @Test
    fun encodeDecodePreservesAllFields() {
        val envelope = VaultEnvelope(
            formatVersion = VaultEnvelope.FORMAT_VERSION,
            kdfId = VaultEnvelope.KDF_ARGON2ID,
            iterations = VaultEnvelope.ARGON2_ITERATIONS,
            memoryKiB = VaultEnvelope.ARGON2_MEMORY_KIB,
            parallelism = VaultEnvelope.ARGON2_PARALLELISM,
            salt = ByteArray(VaultEnvelope.SALT_BYTES) { it.toByte() },
            nonce = ByteArray(VaultEnvelope.NONCE_BYTES) { (it + 1).toByte() },
            wrappedVaultKey = ByteArray(
                VaultEnvelope.VAULT_KEY_BYTES + VaultEnvelope.GCM_TAG_BYTES
            ) { (it + 2).toByte() }
        )

        val decoded = VaultEnvelope.decode(VaultEnvelope.encode(envelope))

        assertEquals(envelope.formatVersion, decoded.formatVersion)
        assertEquals(envelope.kdfId, decoded.kdfId)
        assertEquals(envelope.iterations, decoded.iterations)
        assertEquals(envelope.memoryKiB, decoded.memoryKiB)
        assertEquals(envelope.parallelism, decoded.parallelism)
        assertArrayEquals(envelope.salt, decoded.salt)
        assertArrayEquals(envelope.nonce, decoded.nonce)
        assertArrayEquals(envelope.wrappedVaultKey, decoded.wrappedVaultKey)
    }

    @Test
    fun rejectsUnapprovedKdfParameters() {
        val envelope = VaultEnvelope(
            formatVersion = VaultEnvelope.FORMAT_VERSION,
            kdfId = VaultEnvelope.KDF_ARGON2ID,
            iterations = VaultEnvelope.ARGON2_ITERATIONS + 1,
            memoryKiB = VaultEnvelope.ARGON2_MEMORY_KIB,
            parallelism = VaultEnvelope.ARGON2_PARALLELISM,
            salt = ByteArray(VaultEnvelope.SALT_BYTES),
            nonce = ByteArray(VaultEnvelope.NONCE_BYTES),
            wrappedVaultKey = ByteArray(
                VaultEnvelope.VAULT_KEY_BYTES + VaultEnvelope.GCM_TAG_BYTES
            )
        )

        assertThrows(VaultEnvelopeFormatException::class.java) {
            VaultEnvelope.encode(envelope)
        }
    }

    @Test
    fun rejectsOversizedEnvelopeBeforeParsing() {
        val oversized = ByteArray(1025)
        assertThrows(VaultEnvelopeFormatException::class.java) {
            VaultEnvelope.decode(oversized)
        }
    }

    @Test
    fun rejectsTruncatedEnvelope() {
        val truncated = ByteArray(48)
        assertThrows(VaultEnvelopeFormatException::class.java) {
            VaultEnvelope.decode(truncated)
        }
    }

    @Test
    fun rejectsTrailingBytes() {
        val envelope = VaultEnvelope(
            formatVersion = VaultEnvelope.FORMAT_VERSION,
            kdfId = VaultEnvelope.KDF_ARGON2ID,
            iterations = VaultEnvelope.ARGON2_ITERATIONS,
            memoryKiB = VaultEnvelope.ARGON2_MEMORY_KIB,
            parallelism = VaultEnvelope.ARGON2_PARALLELISM,
            salt = ByteArray(VaultEnvelope.SALT_BYTES),
            nonce = ByteArray(VaultEnvelope.NONCE_BYTES),
            wrappedVaultKey = ByteArray(
                VaultEnvelope.VAULT_KEY_BYTES + VaultEnvelope.GCM_TAG_BYTES
            )
        )
        val encoded = VaultEnvelope.encode(envelope) + byteArrayOf(1)

        assertThrows(VaultEnvelopeFormatException::class.java) {
            VaultEnvelope.decode(encoded)
        }
    }
}
