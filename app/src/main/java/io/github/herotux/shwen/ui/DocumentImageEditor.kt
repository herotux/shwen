package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.core.Point
import kotlin.math.hypot

@Composable
fun DocumentImageEditor(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onSave: (Bitmap) -> Unit
) {
    var corners by remember(bitmap) { mutableStateOf(CardImageProcessor.fullFrame(bitmap)) }
    var autoStatus by remember(bitmap) { mutableStateOf("در حال تشخیص لبه‌های کارت…") }
    var brightness by remember(bitmap) { mutableFloatStateOf(0f) }
    var contrast by remember(bitmap) { mutableFloatStateOf(1f) }
    var grayscale by remember(bitmap) { mutableStateOf(false) }
    var rotation by remember(bitmap) { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var processingError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bitmap) {
        try {
            corners = withContext(Dispatchers.Default) { CardImageProcessor.detectCorners(bitmap) }
            autoStatus = "لبه‌ها شناسایی شدند؛ در صورت نیاز گوشه‌ها را جابه‌جا کن."
        } catch (_: Exception) {
            corners = CardImageProcessor.fullFrame(bitmap)
            autoStatus = "تشخیص خودکار انجام نشد؛ گوشه‌ها را دستی تنظیم کن."
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 760.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ویرایش تصویر مدرک", style = MaterialTheme.typography.titleLarge)
                Text(autoStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val imageHeight = (maxWidth / (bitmap.width.toFloat() / bitmap.height)).coerceAtMost(390.dp)
                    Box(Modifier.fillMaxWidth().height(imageHeight).background(Color.Black)) {
                        Image(bitmap.asImageBitmap(), "تصویر اصلی مدرک", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        Canvas(
                            Modifier.fillMaxSize().pointerInput(corners, imageHeight) {
                                detectDragGestures { change, drag ->
                                    val scaleX = size.width.toFloat() / bitmap.width
                                    val scaleY = size.height.toFloat() / bitmap.height
                                    val current = corners.toMutableList()
                                    val active = current.indices.minByOrNull { i ->
                                        hypot(
                                            current[i].x * scaleX.toDouble() - change.position.x.toDouble(),
                                            current[i].y * scaleY.toDouble() - change.position.y.toDouble()
                                        )
                                    } ?: 0
                                    current[active] = Point(
                                        (current[active].x + drag.x.toDouble() / scaleX.toDouble()).coerceIn(0.0, (bitmap.width - 1).toDouble()),
                                        (current[active].y + drag.y.toDouble() / scaleY.toDouble()).coerceIn(0.0, (bitmap.height - 1).toDouble())
                                    )
                                    corners = current
                                }
                            }
                        ) {
                            if (corners.size == 4) {
                                val pts = corners.map { Offset((it.x.toFloat() / bitmap.width * size.width), (it.y.toFloat() / bitmap.height * size.height)) }
                                for (i in 0..3) drawLine(Color(0xFFB69A6B), pts[i], pts[(i + 1) % 4], strokeWidth = 3.dp.toPx())
                                pts.forEach { drawCircle(Color.White, 9.dp.toPx(), it); drawCircle(Color(0xFF23483D), 5.dp.toPx(), it) }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        corners = CardImageProcessor.fullFrame(bitmap)
                        brightness = 0f
                        contrast = 1f
                        grayscale = false
                        rotation = 0
                        processingError = null
                        autoStatus = "ویرایش‌ها به حالت اولیه برگشتند."
                    }, modifier = Modifier.weight(1f)) { Text("بازنشانی ویرایش") }
                    OutlinedButton(onClick = { rotation = (rotation + 90) % 360 }) { Text("چرخش ۹۰°") }
                }
                Text("روشنایی", style = MaterialTheme.typography.labelLarge)
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)
                Text("کنتراست", style = MaterialTheme.typography.labelLarge)
                Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.8f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = grayscale, onCheckedChange = { grayscale = it })
                    Text("حالت سیاه‌وسفید / اسکن")
                }
                processingError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onCancel, enabled = !busy, modifier = Modifier.weight(1f)) { Text("انصراف") }
                    Button(
                        onClick = {
                            busy = true
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (busy) "در حال پردازش…" else "اعمال و ذخیره") }
                }
                LaunchedEffect(busy) {
                    if (busy) {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                CardImageProcessor.render(bitmap, corners, brightness.toDouble(), contrast.toDouble(), grayscale, rotation)
                            }
                            onSave(result)
                        } catch (_: Exception) {
                            processingError = "پردازش تصویر انجام نشد. دوباره تلاش کن یا گوشه‌ها را بازنشانی کن."
                            busy = false
                        }
                    }
                }
            }
        }
    }
}
