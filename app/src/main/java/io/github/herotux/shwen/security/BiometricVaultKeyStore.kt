package io.github.herotux.shwen.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Device-bound, biometric-gated wrapper for the vault data key.
 *
 * The master-password envelope remains the recovery path. This key is
 * intentionally non-portable and can be invalidated by biometric enrollment
 * changes. No biometric template or biometric data is exposed to the app.
 */
class BiometricVaultKeyStore(context: Context) {
    private val directory = File(context.noBackupFilesDir, "vault")
    private val wrappedKeyFile = AtomicFile(File(directory, WRAPPED_KEY_FILE))

    init {
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Unable to create private vault directory")
        }
        if (!directory.isDirectory) {
            throw IllegalStateException("Vault storage path is not a directory")
        }
    }

    /** Create the cipher to pass to BiometricPrompt.CryptoObject for enrollment. */
    @Synchronized
    fun prepareEnrollment(): Cipher {
        if (hasWrappedKey()) {
            throw BiometricAlreadyEnrolledException()
        }
        val keyStore = loadKeyStore()
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        val key = generateBiometricKey()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
    }

    /**
     * Call only after BiometricPrompt reports successful authentication.
     * The supplied key is copied by Cipher; callers should pass a temporary
     * copy (VaultSession.useKey provides one and clears it after this call).
     */
    @Synchronized
    fun completeEnrollment(enrollmentCipher: Cipher, vaultKey: ByteArray) {
        require(vaultKey.size == VaultEnvelope.VAULT_KEY_BYTES) {
            "Unexpected vault key size"
        }
        val iv = enrollmentCipher.iv
        require(iv.size == VaultEnvelope.NONCE_BYTES) {
            "Unexpected biometric cipher IV"
        }
        val encryptedKey = enrollmentCipher.doFinal(vaultKey)
        val encoded = encodeWrappedKey(iv, encryptedKey)
        val output = try {
            wrappedKeyFile.startWrite()
        } catch (error: Exception) {
            encryptedKey.fill(0)
            encoded.fill(0)
            clearEnrollment()
            throw error
        }
        try {
            output.write(encoded)
            output.fd.sync()
            wrappedKeyFile.finishWrite(output)
        } catch (error: Exception) {
            wrappedKeyFile.failWrite(output)
            clearEnrollment()
            throw error
        } finally {
            encryptedKey.fill(0)
            encoded.fill(0)
        }
    }

    /** Prepare a decrypt cipher to pass to BiometricPrompt.CryptoObject. */
    @Synchronized
    fun prepareUnlock(): BiometricUnlockRequest {
        if (!hasWrappedKey()) {
            throw BiometricNotEnrolledException()
        }
        val encoded = wrappedKeyFile.openRead().use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(64)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_WRAPPER_BYTES) {
                    buffer.fill(0)
                    throw BiometricWrapperFormatException()
                }
                output.write(buffer, 0, count)
            }
            buffer.fill(0)
            output.toByteArray()
        }
        val (iv, encryptedKey) = try {
            decodeWrappedKey(encoded)
        } finally {
            encoded.fill(0)
        }
        var ownershipTransferred = false
        try {
            val keyStore = loadKeyStore()
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                throw BiometricEnrollmentInvalidatedException()
            }
            val key = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw BiometricEnrollmentInvalidatedException()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            return BiometricUnlockRequest(cipher, encryptedKey).also {
                ownershipTransferred = true
            }
        } catch (error: KeyPermanentlyInvalidatedException) {
            clearEnrollment()
            throw BiometricEnrollmentInvalidatedException(error)
        } catch (error: UnrecoverableKeyException) {
            clearEnrollment()
            throw BiometricEnrollmentInvalidatedException(error)
        } catch (error: BiometricEnrollmentInvalidatedException) {
            clearEnrollment()
            throw error
        } finally {
            iv.fill(0)
            if (!ownershipTransferred) encryptedKey.fill(0)
        }
    }

    /** Remove the optional biometric route; the master password remains valid. */
    @Synchronized
    fun clearEnrollment() {
        try {
            val keyStore = loadKeyStore()
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        } catch (_: Exception) {
            // Continue deleting the local wrapper even if Keystore is unavailable.
        }
        wrappedKeyFile.baseFile.delete()
        File(wrappedKeyFile.baseFile.path + ".bak").delete()
        File(wrappedKeyFile.baseFile.path + ".new").delete()
    }

    @Synchronized
    fun isEnrolled(): Boolean = hasWrappedKey()

    private fun generateBiometricKey(): SecretKey {
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun hasWrappedKey(): Boolean = try {
        wrappedKeyFile.openRead().use { true }
    } catch (_: java.io.FileNotFoundException) {
        false
    }

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun encodeWrappedKey(iv: ByteArray, encryptedKey: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { data ->
            data.writeInt(WRAPPED_MAGIC)
            data.writeInt(WRAPPED_VERSION)
            data.writeInt(iv.size)
            data.writeInt(encryptedKey.size)
            data.write(iv)
            data.write(encryptedKey)
        }
        return output.toByteArray()
    }

    private fun decodeWrappedKey(encoded: ByteArray): Pair<ByteArray, ByteArray> {
        if (encoded.size !in 32..128) throw BiometricWrapperFormatException()
        try {
            DataInputStream(ByteArrayInputStream(encoded)).use { data ->
                if (data.readInt() != WRAPPED_MAGIC ||
                    data.readInt() != WRAPPED_VERSION
                ) {
                    throw BiometricWrapperFormatException()
                }
                val ivSize = data.readInt()
                val encryptedSize = data.readInt()
                if (ivSize != VaultEnvelope.NONCE_BYTES ||
                    encryptedSize != VaultEnvelope.VAULT_KEY_BYTES + VaultEnvelope.GCM_TAG_BYTES
                ) {
                    throw BiometricWrapperFormatException()
                }
                val iv = ByteArray(ivSize)
                val encrypted = ByteArray(encryptedSize)
                data.readFully(iv)
                data.readFully(encrypted)
                if (data.available() != 0) throw BiometricWrapperFormatException()
                return iv to encrypted
            }
        } catch (error: BiometricWrapperFormatException) {
            throw error
        } catch (error: Exception) {
            throw BiometricWrapperFormatException(error)
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "io.github.herotux.shwen.vault.biometric.v1"
        private const val WRAPPED_KEY_FILE = "vault.biometric"
        private const val WRAPPED_MAGIC = 0x5348424B // SHBK
        private const val WRAPPED_VERSION = 1
        private const val GCM_TAG_BITS = 128
        private const val MAX_WRAPPER_BYTES = 128
    }
}

/**
 * The cipher is authenticated by BiometricPrompt before complete() is called.
 * A request is single-use; the ciphertext is cleared after completion.
 */
class BiometricUnlockRequest internal constructor(
    val cipher: Cipher,
    private val encryptedVaultKey: ByteArray
) : AutoCloseable {
    private var consumed = false

    @Synchronized
    override fun close() {
        if (!consumed) {
            consumed = true
            encryptedVaultKey.fill(0)
        }
    }

    @Synchronized
    fun complete(): VaultSession {
        check(!consumed) { "Biometric unlock request has already been used" }
        consumed = true
        return try {
            val key = try {
                cipher.doFinal(encryptedVaultKey)
            } catch (error: AEADBadTagException) {
                throw BiometricUnlockFailedException(error)
            }
            if (key.size != VaultEnvelope.VAULT_KEY_BYTES) {
                key.fill(0)
                throw BiometricWrapperFormatException()
            }
            VaultSession(key)
        } finally {
            encryptedVaultKey.fill(0)
        }
    }
}

class BiometricAlreadyEnrolledException :
    IllegalStateException("Biometric unlock is already enrolled")

class BiometricNotEnrolledException :
    IllegalStateException("Biometric unlock is not enrolled")

class BiometricEnrollmentInvalidatedException(
    cause: Throwable? = null
) : GeneralSecurityException("Biometric enrollment changed; use the master password", cause)

class BiometricUnlockFailedException(
    cause: Throwable? = null
) : GeneralSecurityException("Biometric unlock failed", cause)

class BiometricWrapperFormatException(
    cause: Throwable? = null
) : GeneralSecurityException("Biometric key wrapper is invalid", cause)
