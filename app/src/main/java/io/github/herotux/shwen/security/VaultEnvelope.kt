package io.github.herotux.shwen.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Versioned, authenticated metadata for the password-wrapped vault key.
 *
 * The envelope contains no document data. Its binary encoding is deliberately
 * strict so malformed or future formats fail closed.
 */
internal data class VaultEnvelope(
    val formatVersion: Int,
    val kdfId: Int,
    val iterations: Int,
    val memoryKiB: Int,
    val parallelism: Int,
    val salt: ByteArray,
    val nonce: ByteArray,
    val wrappedVaultKey: ByteArray
) {
    fun authenticatedMetadata(): ByteArray {
        val metadata = ByteBuffer.allocate(24 + salt.size).order(ByteOrder.BIG_ENDIAN)
        metadata.putInt(MAGIC)
        metadata.putInt(formatVersion)
        metadata.putInt(kdfId)
        metadata.putInt(iterations)
        metadata.putInt(memoryKiB)
        metadata.putInt(parallelism)
        metadata.put(salt)
        return metadata.array()
    }

    companion object {
        const val FORMAT_VERSION = 1
        const val KDF_ARGON2ID = 1
        const val ARGON2_ITERATIONS = 3
        const val ARGON2_MEMORY_KIB = 64 * 1024
        const val ARGON2_PARALLELISM = 1
        const val SALT_BYTES = 16
        const val NONCE_BYTES = 12
        const val VAULT_KEY_BYTES = 32
        const val GCM_TAG_BYTES = 16

        private const val MAGIC = 0x53485756 // SHWV
        private const val MAX_ENVELOPE_BYTES = 1024

        fun encode(envelope: VaultEnvelope): ByteArray {
            validate(envelope)
            val output = ByteArrayOutputStream()
            DataOutputStream(output).use { data ->
                data.writeInt(MAGIC)
                data.writeInt(envelope.formatVersion)
                data.writeInt(envelope.kdfId)
                data.writeInt(envelope.iterations)
                data.writeInt(envelope.memoryKiB)
                data.writeInt(envelope.parallelism)
                data.writeInt(envelope.salt.size)
                data.writeInt(envelope.nonce.size)
                data.writeInt(envelope.wrappedVaultKey.size)
                data.write(envelope.salt)
                data.write(envelope.nonce)
                data.write(envelope.wrappedVaultKey)
            }
            return output.toByteArray()
        }

        fun decode(encoded: ByteArray): VaultEnvelope {
            if (encoded.size !in 48..MAX_ENVELOPE_BYTES) {
                throw VaultEnvelopeFormatException("Invalid envelope size")
            }

            try {
                DataInputStream(ByteArrayInputStream(encoded)).use { data ->
                    if (data.readInt() != MAGIC) {
                        throw VaultEnvelopeFormatException("Unrecognized vault envelope")
                    }
                    val version = data.readInt()
                    val kdf = data.readInt()
                    val iterations = data.readInt()
                    val memory = data.readInt()
                    val parallelism = data.readInt()
                    val saltLength = data.readInt()
                    val nonceLength = data.readInt()
                    val wrappedLength = data.readInt()

                    if (saltLength != SALT_BYTES ||
                        nonceLength != NONCE_BYTES ||
                        wrappedLength != VAULT_KEY_BYTES + GCM_TAG_BYTES
                    ) {
                        throw VaultEnvelopeFormatException("Invalid envelope fields")
                    }

                    val salt = ByteArray(saltLength)
                    val nonce = ByteArray(nonceLength)
                    val wrapped = ByteArray(wrappedLength)
                    data.readFully(salt)
                    data.readFully(nonce)
                    data.readFully(wrapped)

                    if (data.available() != 0) {
                        throw VaultEnvelopeFormatException("Unexpected trailing data")
                    }

                    return VaultEnvelope(
                        formatVersion = version,
                        kdfId = kdf,
                        iterations = iterations,
                        memoryKiB = memory,
                        parallelism = parallelism,
                        salt = salt,
                        nonce = nonce,
                        wrappedVaultKey = wrapped
                    ).also(::validate)
                }
            } catch (error: VaultEnvelopeFormatException) {
                throw error
            } catch (error: IOException) {
                throw VaultEnvelopeFormatException("Unable to read vault envelope", error)
            }
        }

        private fun validate(envelope: VaultEnvelope) {
            if (envelope.formatVersion != FORMAT_VERSION ||
                envelope.kdfId != KDF_ARGON2ID
            ) {
                throw VaultEnvelopeFormatException("Unsupported vault envelope version")
            }
            // Format v1 accepts only the parameters emitted by this app version.
            // Never let an untrusted envelope request excessive KDF memory or CPU.
            if (envelope.iterations != ARGON2_ITERATIONS ||
                envelope.memoryKiB != ARGON2_MEMORY_KIB ||
                envelope.parallelism != ARGON2_PARALLELISM
            ) {
                throw VaultEnvelopeFormatException("Unsupported KDF parameters")
            }
            if (envelope.salt.size != SALT_BYTES ||
                envelope.nonce.size != NONCE_BYTES ||
                envelope.wrappedVaultKey.size != VAULT_KEY_BYTES + GCM_TAG_BYTES
            ) {
                throw VaultEnvelopeFormatException("Invalid cryptographic field length")
            }
        }
    }
}

class VaultEnvelopeFormatException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
