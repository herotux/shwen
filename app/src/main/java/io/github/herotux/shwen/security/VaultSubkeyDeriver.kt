package io.github.herotux.shwen.security

import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Derives purpose-specific keys from the unlocked vault data key.
 *
 * The returned key is owned by the caller and MUST be cleared after the
 * database/attachment component has copied it into its short-lived native
 * or cipher configuration. Never persist this value.
 */
enum class VaultKeyPurpose(internal val context: String) {
    DATABASE("SHWEN/database/v1"),
    ATTACHMENTS("SHWEN/attachments/v1")
}

object VaultSubkeyDeriver {
    const val DERIVED_KEY_BYTES = 32
    private const val HASH_BYTES = 32
    private const val HMAC_ALGORITHM = "HmacSHA256"

    /**
     * Derives a 256-bit subkey while keeping the vault key inside VaultSession.
     * Each purpose has a distinct, versioned HKDF info string.
     */
    fun derive(session: VaultSession, purpose: VaultKeyPurpose): ByteArray =
        session.useKey { vaultKey ->
            val info = purpose.context.toByteArray(StandardCharsets.UTF_8)
            try {
                hkdfSha256(
                    inputKeyMaterial = vaultKey,
                    salt = ByteArray(0),
                    info = info,
                    outputLength = DERIVED_KEY_BYTES
                )
            } finally {
                info.fill(0)
            }
        }

    /**
     * RFC 5869 HKDF using HMAC-SHA-256. Internal visibility allows known-answer
     * tests against the published RFC test vectors.
     */
    internal fun hkdfSha256(
        inputKeyMaterial: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        outputLength: Int
    ): ByteArray {
        require(outputLength in 1..(255 * HASH_BYTES)) {
            "HKDF output length is outside the RFC 5869 limit"
        }

        val effectiveSalt = if (salt.isEmpty()) ByteArray(HASH_BYTES) else salt
        val pseudoRandomKey = hmacSha256(effectiveSalt, inputKeyMaterial)
        val output = ByteArray(outputLength)
        var previousBlock = ByteArray(0)
        var offset = 0
        var blockIndex = 1

        try {
            while (offset < outputLength) {
                val input = ByteArray(previousBlock.size + info.size + 1)
                try {
                    previousBlock.copyInto(input, destinationOffset = 0)
                    info.copyInto(input, destinationOffset = previousBlock.size)
                    input[input.lastIndex] = blockIndex.toByte()
                    val nextBlock = hmacSha256(pseudoRandomKey, input)
                    previousBlock.fill(0)
                    previousBlock = nextBlock
                } finally {
                    input.fill(0)
                }

                val count = minOf(previousBlock.size, outputLength - offset)
                previousBlock.copyInto(output, destinationOffset = offset, endIndex = count)
                offset += count
                blockIndex++
            }
            return output
        } catch (error: Throwable) {
            output.fill(0)
            throw error
        } finally {
            pseudoRandomKey.fill(0)
            previousBlock.fill(0)
            if (salt.isEmpty()) effectiveSalt.fill(0)
        }
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        return try {
            mac.init(SecretKeySpec(key, HMAC_ALGORITHM))
            mac.doFinal(data)
        } finally {
            mac.reset()
        }
    }
}
