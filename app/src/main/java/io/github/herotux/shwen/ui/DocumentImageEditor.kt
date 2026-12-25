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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.opencv.core.Point
import kotlin.math.hypot
import kotlin.math.max

@Composable
fun DocumentImageEditor(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onSave: (Bitmap) -> Unit
) {
    var corners by remember(bitmap) { mutableStateOf(CardImageProcessor.fullFrame(bitmap)) }
    var autoStatus by remember(bitmap) { mutableStateOf("در حال تشخیص خودکار لبه‌های مدرک…") }
    var brightness by remember(bitmap) { mutableFloatStateOf(0f) }
    var contrast by remember(bitmap) { mutableFloatStateOf(1f) }
    var sharpness by remember(bitmap) { mutableFloatStateOf(0f) }
    var grayscale by remember(bitmap) { mutableStateOf(false) }
    var rotation by remember(bitmap) { mutableIntStateOf(0) }
    var livePreview by remember(bitmap) { mutableStateOf<Bitmap?>(null) }
    var processing by remember { mutableStateOf(false) }
    var processingError by remember { mutableStateOf<String?>(null) }

    // OpenCV is deliberately initialized and used here (not just packaged as a dependency).
    // Detection runs on a bounded copy to avoid allocating full-resolution native Mats.
    LaunchedEffect(bitmap) {
        val detected = withContext(Dispatchers.Default) {
            try {
                val longest = max(bitmap.width, bitmap.height)
                val factor = if (longest > 1600) 1600f / longest else 1f
                val sample = if (factor < 1f) Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * factor).toInt().coerceAtLeast(1),
                    (bitmap.height * factor).toInt().coerceAtLeast(1),
                    true
                ) else bitmap
                val points = CardImageProcessor.detectCorners(sample)
                if (points == null) null else points.map {
                    Point(it.x / factor, it.y / factor)
                }
            } catch (_: Throwable) {
                null
            }
        }
        if (detected != null && CardImageProcessor.isValidQuadrilateral(detected, bitmap.width, bitmap.height)) {
            corners = detected
            autoStatus = "لبه‌های مدرک شناسایی شد؛ در صورت نیاز گوشه‌ها را جابه‌جا کن."
        } else {
            corners = CardImageProcessor.fullFrame(bitmap)
            autoStatus = "لبه مشخصی پیدا نشد؛ محدوده برش را دستی تنظیم کن."
        }
    }

    // Re-render after every edit with a short debounce, so rotation and adjustments
    // are visible immediately instead of waiting for a separate Preview button.
    LaunchedEffect(bitmap, corners, brightness, contrast, sharpness, grayscale, rotation) {
        processing = true
        try {
            delay(140)
            if (!CardImageProcessor.isValidQuadrilateral(corners, bitmap.width, bitmap.height)) {
                processingError = "محدوده برش معتبر نیست."
                return@LaunchedEffect
            }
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
            livePreview = result
            processingError = null
        } catch (_: Throwable) {
            processingError = "پردازش تصویر انجام نشد؛ محدوده برش یا اندازه تصویر را تغییر بده."
        } finally {
            processing = false
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 780.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ویرایش تصویر مدرک", style = MaterialTheme.typography.titleLarge)
                Text(autoStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text("تنظیم محدوده برش", style = MaterialTheme.typography.titleSmall)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                    val imageWidth = minOf(maxWidth, 390.dp * aspect)
                    val imageHeight = imageWidth / aspect
                    Box(Modifier.fillMaxWidth().height(imageHeight), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(imageWidth).height(imageHeight).background(Color.Black)) {
                            Image(
                                bitmap.asImageBitmap(),
                                "تصویر اصلی مدرک",
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                            Canvas(
                                Modifier.fillMaxSize().pointerInput(corners, imageWidth, imageHeight) {
                                    var activeCorner = -1
                                    detectDragGestures(
                                        onDragStart = { touch ->
                                            val scaleX = size.width.toFloat() / bitmap.width
                                            val scaleY = size.height.toFloat() / bitmap.height
                                            activeCorner = corners.indices.minByOrNull { index ->
                                                hypot(
                                                    corners[index].x * scaleX - touch.x,
                                                    corners[index].y * scaleY - touch.y
                                                )
                                            } ?: -1
                                            val hitRadius = 36.dp.toPx()
                                            if (activeCorner >= 0) {
                                                val point = corners[activeCorner]
                                                if (hypot((point.x.toFloat() * scaleX - touch.x).toDouble(), (point.y.toFloat() * scaleY - touch.y).toDouble()) > hitRadius.toDouble()) activeCorner = -1
                                            }
                                        },
                                        onDragEnd = { activeCorner = -1 },
                                        onDragCancel = { activeCorner = -1 }
                                    ) { change, drag ->
                                        if (activeCorner >= 0) {
                                            val scaleX = size.width.toFloat() / bitmap.width
                                            val scaleY = size.height.toFloat() / bitmap.height
                                            val current = corners.toMutableList()
                                            current[activeCorner] = Point(
                                                (current[activeCorner].x + drag.x / scaleX).coerceIn(0.0, (bitmap.width - 1).toDouble()),
                                                (current[activeCorner].y + drag.y / scaleY).coerceIn(0.0, (bitmap.height - 1).toDouble())
                                            )
                                            corners = current
                                            change.consume()
                                        }
                                    }
                                }
                            ) {
                                val points = corners.map {
                                    Offset(it.x.toFloat() / bitmap.width * size.width, it.y.toFloat() / bitmap.height * size.height)
                                }
                                for (index in 0..3) drawLine(Color(0xFFB69A6B), points[index], points[(index + 1) % 4], strokeWidth = 3.dp.toPx())
                                points.forEach {
                                    drawCircle(Color.White, 18.dp.toPx(), it)
                                    drawCircle(Color(0xFF23483D), 11.dp.toPx(), it)
                                }
                            }
                        }
                    }
                }
                Text("گوشه‌های مشخص‌شده را بکش تا کادر دقیقاً دور مدرک قرار بگیرد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            corners = CardImageProcessor.fullFrame(bitmap)
                            brightness = 0f
                            contrast = 1f
                            sharpness = 0f
                            grayscale = false
                            rotation = 0
                        },
                        modifier = Modifier.weight(1f)
                    ) { EditorButtonLabel("بازنشانی") }
                    OutlinedButton(
                        onClick = { rotation = (rotation + 90) % 360 },
                        modifier = Modifier.weight(1f)
                    ) { EditorButtonLabel("چرخش ۹۰ درجه") }
                }

                Text("پیش‌نمایش زنده", style = MaterialTheme.typography.titleSmall)
                Box(
                    Modifier.fillMaxWidth().height(210.dp).background(Color(0xFF101512), MaterialTheme.shapes.large),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        livePreview != null -> Image(
                            livePreview!!.asImageBitmap(),
                            "پیش‌نمایش زنده تصویر اصلاح‌شده",
                            Modifier.fillMaxSize().padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                        processing -> CircularProgressIndicator()
                        else -> Text("در حال آماده‌سازی پیش‌نمایش…", color = Color.White)
                    }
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
                processingError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { EditorButtonLabel("انصراف") }
                    Button(
                        onClick = { livePreview?.let(onSave) },
                        enabled = livePreview != null && !processing,
                        modifier = Modifier.weight(1f)
                    ) { EditorButtonLabel(if (processing) "در حال اصلاح…" else "ذخیره نسخه اصلاح‌شده") }
                }
            }
        }
    }
}

@Composable
private fun EditorButtonLabel(value: String) {
    Text(
        value,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
