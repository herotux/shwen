package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.herotux.shwen.data.attachment.EncryptedAttachmentStore
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.security.VaultSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Full-screen, offline document viewer. The preview is decoded from the encrypted
 * attachment into memory only; the encrypted source file is never modified.
 */
@Composable
fun DocumentImageViewer(
    files: List<DocumentFileEntity>,
    initialFileId: String,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onDismiss: () -> Unit,
    onEdit: () -> Unit = {},
    onShare: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val images = remember(files) { files.filter { it.mimeType.startsWith("image/") } }
    var page by remember(images, initialFileId) {
        mutableIntStateOf(images.indexOfFirst { it.id == initialFileId }.coerceAtLeast(0))
    }
    val current = images.getOrNull(page)
    var bitmap by remember(current?.id) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(current?.id) { mutableStateOf(true) }
    var failed by remember(current?.id) { mutableStateOf(false) }
    var scale by remember(current?.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(current?.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(current?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(current?.id, session) {
        // Keep old decoded bitmaps valid until Compose has dropped its painter.
        bitmap = null
        loading = true
        failed = false
        val decoded = try {
            current?.let { file ->
                withContext(Dispatchers.IO) {
                    attachmentStore.decryptToTemporaryFile(session, file.encryptedFileId).use { decrypted ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                        var sample = 1
                        val maxEdge = 4096
                        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxEdge) sample *= 2
                        BitmapFactory.decodeFile(
                            decrypted.file.absolutePath,
                            BitmapFactory.Options().apply {
                                inSampleSize = sample
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                            }
                        )
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
        bitmap = decoded
        failed = decoded == null
        loading = false
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 5f)
        scale = next
        if (next <= 1f) {
            offsetX = 0f
            offsetY = 0f
        } else {
            offsetX += panChange.x
            offsetY += panChange.y
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF090D0B),
            contentColor = Color.White,
            shape = androidx.compose.ui.graphics.RectangleShape
        ) {
            Column(Modifier.fillMaxSize().background(Color(0xFF090D0B))) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Text("×", color = Color.White, style = MaterialTheme.typography.headlineMedium) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(current?.displayName ?: "نمایش مدرک", color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            if (images.size > 1) "صفحه ${page + 1} از ${images.size}" else "نمایش با وضوح بالا",
                            color = Color(0xFFB8C2BC),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }) { Text("۱:۱", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                }

                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val maxX = with(density) { maxWidth.toPx() } * (scale - 1f) / 2f
                    val maxY = with(density) { maxHeight.toPx() } * (scale - 1f) / 2f
                    when {
                        loading -> Text("در حال بازکردن مدرک…", color = Color(0xFFB8C2BC))
                        failed -> Text("نمایش این تصویر انجام نشد.", color = Color.White)
                        bitmap != null -> Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = current?.displayName ?: "تصویر مدرک",
                            modifier = Modifier.fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX.coerceIn(-maxX, maxX)
                                    translationY = offsetY.coerceIn(-maxY, maxY)
                                }
                                .transformable(transformState)
                                .pointerInput(current?.id) {
                                    detectTapGestures(onDoubleTap = {
                                        if (scale > 1f) {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            scale = 2.5f
                                        }
                                    })
                                },
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onEdit) { Text("ویرایش") }
                    TextButton(onClick = onShare) { Text("اشتراک‌گذاری") }
                    TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFFF8A80)) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("برای بزرگ‌نمایی دو انگشت را باز کن یا دوبار لمس کن.", color = Color(0xFFB8C2BC), style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = page > 0,
                            onClick = { page--; scale = 1f; offsetX = 0f; offsetY = 0f }
                        ) { Text("‹", color = if (page > 0) Color.White else Color.Gray, style = MaterialTheme.typography.headlineMedium) }
                        IconButton(
                            enabled = page < images.lastIndex,
                            onClick = { page++; scale = 1f; offsetX = 0f; offsetY = 0f }
                        ) { Text("›", color = if (page < images.lastIndex) Color.White else Color.Gray, style = MaterialTheme.typography.headlineMedium) }
                    }
                }
            }
        }
    }
}
