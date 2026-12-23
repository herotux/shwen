package io.github.herotux.shwen.security

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException

/**
 * Stores only the encrypted key envelope in app-private, no-backup storage.
 * The caller supplies context.noBackupFilesDir/vault as the directory.
 */
internal class VaultEnvelopeStore(directory: File) {
    private val envelopeFile = AtomicFile(File(directory, ENVELOPE_FILE))

    init {
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Unable to create private vault directory")
        }
        if (!directory.isDirectory) {
            throw IllegalStateException("Vault storage path is not a directory")
        }
    }

    fun exists(): Boolean = try {
        envelopeFile.openRead().use { true }
    } catch (_: FileNotFoundException) {
        false
    }

    @Synchronized
    fun read(): ByteArray {
        if (!exists()) throw FileNotFoundException("Vault has not been initialized")
        return envelopeFile.openRead().use { input -> input.readBytes() }
    }

    @Synchronized
    fun write(encodedEnvelope: ByteArray) {
        val output = envelopeFile.startWrite()
        try {
            output.write(encodedEnvelope)
            output.fd.sync()
            envelopeFile.finishWrite(output)
        } catch (error: Exception) {
            envelopeFile.failWrite(output)
            throw error
        }
    }

    companion object {
        private const val ENVELOPE_FILE = "vault.envelope"
    }
}
