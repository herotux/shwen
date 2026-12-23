package io.github.herotux.shwen.security

import android.content.Context
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Owns creation, unlock, and password rotation for the random vault data key.
 *
 * Password arrays are consumed and cleared by every public operation.
 * Returned sessions must be closed when the vault is locked.
 */
class VaultKeyManager(context: Context) {
    private val store = VaultEnvelopeStore(FileLocations.vaultDirectory(context))
    private val random = SecureRandom()

    @Synchronized
    fun isVaultInitialized(): Boolean = store.exists()

    @Synchronized
    fun createVault(password: CharArray): VaultSession {
        try {
            validateNewPassword(password)
            if (store.exists()) throw VaultAlreadyInitializedException()

            val vaultKey = ByteArray(VaultEnvelope.VAULT_KEY_BYTES).also(random::nextBytes)
            try {
                val envelope = wrapVaultKey(vaultKey, password)
                val encodedEnvelope = VaultEnvelope.encode(envelope)
                try {
                    store.write(encodedEnvelope)
                } finally {
                    encodedEnvelope.fill(0)
                }
                return VaultSession(vaultKey.copyOf())
            } finally {
                vaultKey.fill(0)
            }
        } finally {
            password.fill('\u0000')
        }
    }

    @Synchronized
    fun unlock(password: CharArray): VaultSession {
        try {
            if (password.size > MAX_PASSWORD_LENGTH) throw VaultPasswordTooLongException()
            if (!store.exists()) throw VaultNotInitializedException()
            val encodedEnvelope = store.read()
            val envelope = try {
                VaultEnvelope.decode(encodedEnvelope)
            } finally {
                encodedEnvelope.fill(0)
            }
            try {
                val wrappingKey = deriveWrappingKey(password, envelope)
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        SecretKeySpec(wrappingKey, "AES"),
                        GCMParameterSpec(GCM_TAG_BITS, envelope.nonce)
                    )
                    cipher.updateAAD(envelope.authenticatedMetadata())
                    val vaultKey = try {
                        cipher.doFinal(envelope.wrappedVaultKey)
                    } catch (error: AEADBadTagException) {
                        throw VaultAuthenticationException()
                    }
                    if (vaultKey.size != VaultEnvelope.VAULT_KEY_BYTES) {
                        vaultKey.fill(0)
                        throw VaultEnvelopeFormatException("Unexpected vault key size")
                    }
                    return VaultSession(vaultKey)
                } finally {
                    wrappingKey.fill(0)
                }
            } finally {
                envelope.salt.fill(0)
                envelope.nonce.fill(0)
                envelope.wrappedVaultKey.fill(0)
            }
        } finally {
            password.fill('\u0000')
        }
    }

    /**
     * Re-wraps the same random vault key with a fresh salt and nonce.
     * Existing encrypted data therefore remains decryptable.
     */
    @Synchronized
    fun changePassword(
        currentPassword: CharArray,
        newPassword: CharArray
    ): VaultSession {
        try {
            validateNewPassword(newPassword)
            val currentSession = unlock(currentPassword)
            try {
                val vaultKey = currentSession.copyKeyForInternalUse()
                try {
                    val updated = wrapVaultKey(vaultKey, newPassword)
                    val encodedEnvelope = VaultEnvelope.encode(updated)
                    try {
                        store.write(encodedEnvelope)
                    } finally {
                        encodedEnvelope.fill(0)
                    }
                    return VaultSession(vaultKey.copyOf())
                } finally {
                    vaultKey.fill(0)
                }
            } finally {
                currentSession.close()
            }
        } finally {
            // unlock() already clears currentPassword; clearing twice is intentional.
            currentPassword.fill('\u0000')
            newPassword.fill('\u0000')
        }
    }

    private fun wrapVaultKey(
        vaultKey: ByteArray,
        password: CharArray
    ): VaultEnvelope {
        val salt = ByteArray(VaultEnvelope.SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(VaultEnvelope.NONCE_BYTES).also(random::nextBytes)
        val metadata = VaultEnvelope(
            formatVersion = VaultEnvelope.FORMAT_VERSION,
            kdfId = VaultEnvelope.KDF_ARGON2ID,
            iterations = VaultEnvelope.ARGON2_ITERATIONS,
            memoryKiB = VaultEnvelope.ARGON2_MEMORY_KIB,
            parallelism = VaultEnvelope.ARGON2_PARALLELISM,
            salt = salt,
            nonce = nonce,
            wrappedVaultKey = ByteArray(VaultEnvelope.VAULT_KEY_BYTES + VaultEnvelope.GCM_TAG_BYTES)
        )
        val wrappingKey = deriveWrappingKey(password, metadata)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(wrappingKey, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, nonce)
            )
            cipher.updateAAD(metadata.authenticatedMetadata())
            return metadata.copy(wrappedVaultKey = cipher.doFinal(vaultKey))
        } finally {
            wrappingKey.fill(0)
        }
    }

    private fun deriveWrappingKey(
        password: CharArray,
        envelope: VaultEnvelope
    ): ByteArray {
        val passwordBytes = encodePassword(password)
        val derivedKey = ByteArray(WRAPPING_KEY_BYTES)
        try {
            val parameters = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withIterations(envelope.iterations)
                .withMemoryAsKB(envelope.memoryKiB)
                .withParallelism(envelope.parallelism)
                .withSalt(envelope.salt)
                .build()
            Argon2BytesGenerator().apply { init(parameters) }
                .generateBytes(passwordBytes, derivedKey)
            return derivedKey
        } catch (error: RuntimeException) {
            derivedKey.fill(0)
            throw error
        } finally {
            passwordBytes.fill(0)
        }
    }

    private fun encodePassword(password: CharArray): ByteArray {
        val encoded = StandardCharsets.UTF_8.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .encode(CharBuffer.wrap(password))
        val bytes = ByteArray(encoded.remaining())
        encoded.get(bytes)
        if (encoded.hasArray()) encoded.array().fill(0)
        return bytes
    }

    private fun validateNewPassword(password: CharArray) {
        if (password.size < MIN_PASSWORD_LENGTH) {
            throw WeakVaultPasswordException()
        }
        if (password.size > MAX_PASSWORD_LENGTH) {
            throw VaultPasswordTooLongException()
        }
    }

    private object FileLocations {
        fun vaultDirectory(context: Context): java.io.File =
            java.io.File(context.noBackupFilesDir, "vault")
    }

    companion object {
        private const val GCM_TAG_BITS = 128
        private const val WRAPPING_KEY_BYTES = 32
        const val MIN_PASSWORD_LENGTH = 10
        const val MAX_PASSWORD_LENGTH = 1024
    }
}

/**
 * A short-lived in-memory handle to the unlocked vault key.
 * close() overwrites the owned key bytes; useKey() supplies a temporary copy.
 */
class VaultSession internal constructor(key: ByteArray) : AutoCloseable {
    private var keyBytes: ByteArray? = key

    @Synchronized
    fun <T> useKey(block: (ByteArray) -> T): T {
        val current = keyBytes ?: throw IllegalStateException("Vault session is closed")
        val temporary = current.copyOf()
        return try {
            block(temporary)
        } finally {
            temporary.fill(0)
        }
    }

    @Synchronized
    override fun close() {
        keyBytes?.fill(0)
        keyBytes = null
    }

    @Synchronized
    internal fun copyKeyForInternalUse(): ByteArray =
        keyBytes?.copyOf() ?: throw IllegalStateException("Vault session is closed")
}

class VaultAlreadyInitializedException :
    IllegalStateException("Vault is already initialized")

class VaultNotInitializedException :
    IllegalStateException("Vault has not been initialized")

class WeakVaultPasswordException :
    IllegalArgumentException("Vault password must contain at least 10 characters")

class VaultPasswordTooLongException :
    IllegalArgumentException("Vault password is too long")

class VaultAuthenticationException :
    GeneralSecurityException("Unable to unlock vault. Check the password or vault integrity.")
