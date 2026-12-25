package io.github.herotux.shwen

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes crash-only diagnostics. It intentionally does not collect logcat,
 * document metadata, document contents, or attachment data.
 */
internal object CrashLogWriter {
    fun write(context: Context, thread: Thread, throwable: Throwable) {
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
        val fileName = "crash-$timestamp.txt"
        val report = buildReport(context, thread, throwable)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeToDownloads(context, fileName, report)?.let { return }
        }

        writeToAppStorage(context, fileName, report)
    }

    private fun writeToDownloads(context: Context, fileName: String, report: String): Uri? {
        val resolver = context.contentResolver
        var uri: Uri? = null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/SHWEN/CrashLogs"
                )
            }
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return null

            resolver.openOutputStream(uri, "w")?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(report)
                it.flush()
            } ?: throw IllegalStateException("Could not open crash log output stream")
            uri
        } catch (_: Throwable) {
            // Remove an incomplete public entry before falling back to app-specific storage.
            try {
                uri?.let { resolver.delete(it, null, null) }
            } catch (_: Throwable) {
                // Ignore cleanup failures; preserve the original crash.
            }
            null
        }
    }

    private fun writeToAppStorage(context: Context, fileName: String, report: String) {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: context.filesDir
        val directory = File(base, "SHWEN/CrashLogs")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Could not create crash log directory")
        }

        val file = File(directory, fileName)
        file.outputStream().bufferedWriter(Charsets.UTF_8).use {
            it.write(report)
            it.flush()
        }
    }

    private fun buildReport(context: Context, thread: Thread, throwable: Throwable): String {
        val stackTrace = StringWriter()
        throwable.printStackTrace(PrintWriter(stackTrace))

        val versionName = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        } catch (_: Throwable) {
            "unknown"
        }

        return buildString {
            appendLine("SHWEN crash report")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(Date())}")
            appendLine("App: $versionName")
            appendLine("Package: ${context.packageName}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine()
            appendLine("Exception:")
            append(stackTrace.toString())
        }
    }
}
