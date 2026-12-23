package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
    var sharpness by remember(bitmap) { mutableFloatStateOf(0f) }
    var grayscale by remember(bitmap) { mutableStateOf(false) }
    var rotation by remember(bitmap) { mutableIntStateOf(0) }
    var processing by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var processingError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bitmap) {
        try {
            val detected = withContext(Dispatchers.Default) {
                CardImageProcessor.detectCorners(bitmap)
            }
            if (detected != null) {
                corners = detected
                autoStatus = "لبه‌های کارت پیدا شدند؛ اگر لازم بود گوشه‌ها را جابه‌جا کن."
            } else {
                corners = CardImageProcessor.fullFrame(bitmap)
                autoStatus = "لبه کارت با اطمینان پیدا نشد؛ چهار گوشه را دستی تنظیم کن."
            }
        } catch (_: Exception) {
            corners = CardImageProcessor.fullFrame(bitmap)
            autoStatus = "تشخیص خودکار انجام نشد؛ چهار گوشه را دستی تنظیم کن."
        }
    }

    LaunchedEffect(processing) {
        if (processing) {
            try {
                val result = withContext(Dispatchers.Default) {
                    CardImageProcessor.render(
                        bitmap = bitmap,
                        corners = corners,
                        brightness = brightness.toDouble(),
                        contrast = contrast.toDouble(),
                        sharpness = sharpness.toDouble(),
                        grayscale = grayscale,
                        rotation = rotation
                    )
                }
                preview?.recycle()
                preview = result
                processingError = null
            } catch (_: Exception) {
                processingError = "ساخت پیش‌نمایش انجام نشد. گوشه‌ها را بررسی کن و دوباره تلاش کن."
            } finally {
                processing = false
            }
        }
    }

    Dialog(onDismissRequest = {
        if (!processing) {
            preview?.recycle()
            preview = null
            onCancel()
        }
    }) {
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
                Text(
                    if (preview == null) autoStatus else "پیش‌نمایش برش و اصلاح تصویر",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (preview == null) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                        val imageWidth = minOf(maxWidth, 390.dp * aspect)
                        val imageHeight = imageWidth / aspect
                        Box(
                            Modifier.fillMaxWidth().height(imageHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.width(imageWidth).height(imageHeight).background(Color.Black)) {
                                Image(
                                    bitmap.asImageBitmap(),
                                    "تصویر اصلی مدرک",
                                    Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                Canvas(
                                    Modifier.fillMaxSize().pointerInput(corners, imageWidth, imageHeight) {
                                        detectDragGestures { change, drag ->
                                            val scaleX = size.width.toFloat() / bitmap.width
                                            val scaleY = size.height.toFloat() / bitmap.height
                                            val current = corners.toMutableList()
                                            val active = current.indices.minByOrNull { index ->
                                                hypot(
                                                    current[index].x * scaleX - change.position.x,
                                                    current[index].y * scaleY - change.position.y
                                                )
                                            } ?: 0
                                            current[active] = Point(
                                                (current[active].x + drag.x / scaleX).coerceIn(0.0, (bitmap.width - 1).toDouble()),
                                                (current[active].y + drag.y / scaleY).coerceIn(0.0, (bitmap.height - 1).toDouble())
                                            )
                                            corners = current
                                        }
                                    }
                                ) {
                                    if (corners.size == 4) {
                                        val points = corners.map {
                                            Offset(
                                                it.x.toFloat() / bitmap.width * size.width,
                                                it.y.toFloat() / bitmap.height * size.height
                                            )
                                        }
                                        for (index in 0..3) {
                                            drawLine(Color(0xFFB69A6B), points[index], points[(index + 1) % 4], strokeWidth = 3.dp.toPx())
                                        }
                                        points.forEach {
                                            drawCircle(Color.White, 11.dp.toPx(), it)
                                            drawCircle(Color(0xFF23483D), 6.dp.toPx(), it)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text("برای تنظیم برش، دایره‌های گوشه کارت را بکش.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                corners = CardImageProcessor.fullFrame(bitmap)
                                brightness = 0f
                                contrast = 1f
                                sharpness = 0f
                                grayscale = false
                                rotation = 0
                                processingError = null
                                autoStatus = "تصویر به حالت اولیه برگشت."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("بازنشانی") }
                        OutlinedButton(
                            onClick = { rotation = (rotation + 90) % 360 },
                            modifier = Modifier.weight(1f)
                        ) { Text("چرخش ۹۰°") }
                    }

                    Text("روشنایی", style = MaterialTheme.typography.labelLarge)
                    Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)
                    Text("کنتراست", style = MaterialTheme.typography.labelLarge)
                    Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.8f)
                    Text("وضوح", style = MaterialTheme.typography.labelLarge)
                    Slider(value = sharpness, onValueChange = { sharpness = it }, valueRange = 0f..1f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = grayscale, onCheckedChange = { grayscale = it })
                        Text("حالت سیاه‌وسفید / اسکن")
                    }
                    processingError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = {
                            preview?.recycle()
                            preview = null
                            onCancel()
                        }, enabled = !processing, modifier = Modifier.weight(1f)) { Text("انصراف") }
                        Button(
                            onClick = {
                                if (!CardImageProcessor.isValidQuadrilateral(corners, bitmap.width, bitmap.height)) {
                                    processingError = "گوشه‌ها روی هم افتاده‌اند یا محدوده برش معتبر نیست."
                                } else {
                                    processing = true
                                }
                            },
                            enabled = !processing,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (processing) "در حال پردازش…" else "پیش‌نمایش نتیجه") }
                    }
                } else {
                    Image(
                        bitmap = preview!!.asImageBitmap(),
                        contentDescription = "پیش‌نمایش تصویر ویرایش‌شده",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
                        contentScale = ContentScale.Fit
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                preview?.recycle()
                                preview = null
                                processingError = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("بازگشت به ویرایش") }
                        Button(
                            onClick = {
                                val result = preview
                                preview = null
                                if (result != null) onSave(result)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("ذخیره نسخه") }
                    }
                }
            }
        }
    }
}
