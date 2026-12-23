package io.github.herotux.shwen.data.attachment

import android.util.AtomicFile
import io.github.herotux.shwen.security.VaultKeyPurpose
import io.github.herotux.shwen.security.VaultSession
import io.github.herotux.shwen.security.VaultSubkeyDeriver
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Stores attachment bytes as authenticated ciphertext in the app-private files area.
 *
 * The attachment key is purpose-derived from the unlocked vault session and is
 * never persisted. The caller owns [input] and remains responsible for closing it.
 *
 * Decryption is staged in the app-private cache and is not exposed until GCM
 * authentication succeeds. Always close [DecryptedAttachment] to delete plaintext.
 */
class EncryptedAttachmentStore(
    private val encryptedDirectory: File,
    private val temporaryDirectory: File,
    private val random: SecureRandom = SecureRandom()
) {
    fun encrypt(
        session: VaultSession,
        attachmentId: String,
        input: InputStream
    ): File {
        val idBytes = encodeAttachmentId(attachmentId)
        val key = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.ATTACHMENTS)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = encodeHeader(nonce)
        val aad = authenticatedData(header, idBytes)
        val target = encryptedFile(attachmentId)
        val atomicFile = AtomicFile(target)
        var output: FileOutputStream? = null

        try {
            ensureDirectory(encryptedDirectory)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, nonce)
            )
            cipher.updateAAD(aad)

            val stream = atomicFile.startWrite()
            output = stream
            stream.write(header)

            val buffer = ByteArray(COPY_BUFFER_BYTES)
            try {
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    val encrypted = cipher.update(buffer, 0, count)
                    if (encrypted != null && encrypted.isNotEmpty()) {
                        stream.write(encrypted)
                        encrypted.fill(0)
                    }
                }
                val finalBlock = cipher.doFinal()
                try {
                    stream.write(finalBlock)
                } finally {
                    finalBlock.fill(0)
                }
            } finally {
                buffer.fill(0)
            }

            atomicFile.finishWrite(output)
            output = null
            return target
        } catch (error: Throwable) {
            output?.let(atomicFile::failWrite)
            throw error
        } finally {
            key.fill(0)
            nonce.fill(0)
            header.fill(0)
            aad.fill(0)
            idBytes.fill(0)
        }
    }

    /**
     * Decrypts into a uniquely named private temporary file. The file is returned
     * only after the GCM tag has been checked. Closing the result deletes it.
     */
    fun decryptToTemporaryFile(
        session: VaultSession,
        attachmentId: String
    ): DecryptedAttachment {
        val idBytes = encodeAttachmentId(attachmentId)
        val key = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.ATTACHMENTS)
        val source = encryptedFile(attachmentId)
        var temporary: File? = null
        var completed = false
        var output: FileOutputStream? = null

        try {
            val createdTemporary = createTemporaryFile()
            temporary = createdTemporary
            FileInputStream(source).use { input ->
                val header = ByteArray(HEADER_BYTES)
                readFully(input, header)
                val nonce = header.copyOfRange(MAGIC.size + 1, HEADER_BYTES)
                val aad = authenticatedData(header, idBytes)
                try {
                    validateHeader(header)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        SecretKeySpec(key, AES_ALGORITHM),
                        GCMParameterSpec(GCM_TAG_BITS, nonce)
                    )
                    cipher.updateAAD(aad)

                    val stream = FileOutputStream(createdTemporary)
                    output = stream
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    try {
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            val plaintext = cipher.update(buffer, 0, count)
                            if (plaintext != null && plaintext.isNotEmpty()) {
                                stream.write(plaintext)
                                plaintext.fill(0)
                            }
                        }
                        val finalBlock = cipher.doFinal()
                        try {
                            stream.write(finalBlock)
                        } finally {
                            finalBlock.fill(0)
                        }
                        stream.fd.sync()
                    } finally {
                        buffer.fill(0)
                    }
                } finally {
                    output?.close()
                    output = null
                    header.fill(0)
                    nonce.fill(0)
                    aad.fill(0)
                }
            }
            completed = true
            return DecryptedAttachment(checkNotNull(temporary))
        } finally {
            output?.close()
            key.fill(0)
            idBytes.fill(0)
            if (!completed) temporary?.delete()
        }
    }

    fun delete(attachmentId: String) {
        encodeAttachmentId(attachmentId).fill(0)
        AtomicFile(encryptedFile(attachmentId)).delete()
    }

    /** Call during vault startup before opening any attachment preview. */
    fun cleanupTemporaryFiles() {
        if (!temporaryDirectory.isDirectory) return
        temporaryDirectory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.startsWith(TEMP_PREFIX) && it.name.endsWith(TEMP_SUFFIX) }
            .forEach { it.delete() }
    }

    private fun encryptedFile(attachmentId: String): File =
        File(encryptedDirectory, "$attachmentId$FILE_EXTENSION")

    private fun createTemporaryFile(): File {
        ensureDirectory(temporaryDirectory)
        return File.createTempFile(TEMP_PREFIX, TEMP_SUFFIX, temporaryDirectory)
    }

    private fun encodeAttachmentId(attachmentId: String): ByteArray {
        require(attachmentId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
            "Attachment ID must be a URL-safe opaque identifier"
        }
        return attachmentId.toByteArray(StandardCharsets.UTF_8)
    }

    private fun ensureDirectory(directory: File) {
        check((directory.isDirectory || directory.mkdirs()) && directory.isDirectory) {
            "Unable to prepare private attachment directory"
        }
    }

    private fun encodeHeader(nonce: ByteArray): ByteArray =
        ByteArray(HEADER_BYTES).also {
            MAGIC.copyInto(it)
            it[MAGIC.size] = FORMAT_VERSION.toByte()
            nonce.copyInto(it, MAGIC.size + 1)
        }

    private fun validateHeader(header: ByteArray) {
        if (header.size != HEADER_BYTES) throw AttachmentFormatException()
        for (index in MAGIC.indices) {
            if (header[index] != MAGIC[index]) throw AttachmentFormatException()
        }
        if ((header[MAGIC.size].toInt() and 0xff) != FORMAT_VERSION) {
            throw AttachmentFormatException()
        }
    }

    private fun authenticatedData(header: ByteArray, idBytes: ByteArray): ByteArray {
        val length = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
            .putInt(idBytes.size).array()
        return ByteArray(header.size + length.size + idBytes.size).also {
            header.copyInto(it, 0)
            length.copyInto(it, header.size)
            idBytes.copyInto(it, header.size + length.size)
            length.fill(0)
        }
    }

    private fun readFully(input: InputStream, destination: ByteArray) {
        var offset = 0
        while (offset < destination.size) {
            val count = input.read(destination, offset, destination.size - offset)
            if (count < 0) throw AttachmentFormatException()
            if (count == 0) continue
            offset += count
        }
    }

    companion object {
        private const val AES_ALGORITHM = "AES"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val NONCE_BYTES = 12
        private const val FORMAT_VERSION = 1
        private const val COPY_BUFFER_BYTES = 64 * 1024
        private const val FILE_EXTENSION = ".shwen"
        private const val TEMP_PREFIX = "shwen-plain-"
        private const val TEMP_SUFFIX = ".tmp"
        private val MAGIC = byteArrayOf(0x53, 0x48, 0x57, 0x45, 0x4e, 0x41, 0x54, 0x54)
        private const val HEADER_BYTES = 8 + 1 + NONCE_BYTES
    }
}

/** Plaintext preview handle. Its close operation deletes the temporary file. */
class DecryptedAttachment internal constructor(val file: File) : AutoCloseable {
    override fun close() {
        file.delete()
    }
}

class AttachmentFormatException :
    IllegalArgumentException("Attachment format is invalid or unsupported")
