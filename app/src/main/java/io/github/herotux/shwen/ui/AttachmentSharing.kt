package io.github.herotux.shwen.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.herotux.shwen.data.attachment.EncryptedAttachmentStore
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.security.VaultSession
import java.io.File

/**
 * Creates a short-lived private plaintext copy only after explicit user action,
 * then grants read access to Android's Sharesheet recipient.
 */
suspend fun shareEncryptedAttachment(
    context: Context,
    session: VaultSession,
    store: EncryptedAttachmentStore,
    attachment: DocumentFileEntity
) {
    val directory = File(context.cacheDir, "shared-images")
    check(directory.isDirectory || directory.mkdirs())
    val extension = attachment.displayName.substringAfterLast('.', "jpg")
        .filter { it.isLetterOrDigit() }.take(8).ifBlank { "jpg" }
    val output = File.createTempFile("shwen-share-", ".$extension", directory)
    try {
        store.decryptToTemporaryFile(session, attachment.encryptedFileId).use { decrypted ->
            decrypted.file.copyTo(output, overwrite = true)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            output
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = attachment.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newUri(context.contentResolver, attachment.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری تصویر"))
    } catch (error: Throwable) {
        output.delete()
        throw error
    }
}
