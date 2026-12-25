package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Offline document image processing implemented with Android graphics APIs.
 * Manual perspective correction and image adjustments remain available without OpenCV.
 */
data class CropPoint(val x: Double, val y: Double)

object CardImageProcessor {
    fun detectCorners(bitmap: Bitmap): List<CropPoint>? = null

    fun isValidQuadrilateral(points: List<CropPoint>, imageWidth: Int, imageHeight: Int): Boolean {
        if (points.size != 4 || imageWidth < 2 || imageHeight < 2) return false
        val crosses = (0..3).map { index ->
            val a = points[index]
            val b = points[(index + 1) % 4]
            val c = points[(index + 2) % 4]
            (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
        }
        if (crosses.any { abs(it) < 1.0 }) return false
        if (!(crosses.all { it > 0.0 } || crosses.all { it < 0.0 })) return false
        val area = abs((0..3).sumOf { index ->
            val a = points[index]
            val b = points[(index + 1) % 4]
            a.x * b.y - b.x * a.y
        }) / 2.0
        if (area < imageWidth.toDouble() * imageHeight * 0.03) return false
        val minEdge = min(imageWidth, imageHeight) * 0.015
        return (0..3).all { distance(points[it], points[(it + 1) % 4]) >= minEdge }
    }

    fun render(
        bitmap: Bitmap,
        corners: List<CropPoint>,
        brightness: Double,
        contrast: Double,
        sharpness: Double,
        grayscale: Boolean,
        rotation: Int
    ): Bitmap {
        require(isValidQuadrilateral(corners, bitmap.width, bitmap.height)) {
            "The selected crop corners do not form a valid quadrilateral"
        }
        val width = max(distance(corners[0], corners[1]), distance(corners[3], corners[2]))
            .toInt().coerceIn(1, MAX_OUTPUT_EDGE)
        val height = max(distance(corners[0], corners[3]), distance(corners[1], corners[2]))
            .toInt().coerceIn(1, MAX_OUTPUT_EDGE)

        val source = floatArrayOf(
            corners[0].x.toFloat(), corners[0].y.toFloat(),
            corners[1].x.toFloat(), corners[1].y.toFloat(),
            corners[2].x.toFloat(), corners[2].y.toFloat(),
            corners[3].x.toFloat(), corners[3].y.toFloat()
        )
        val destination = floatArrayOf(
            0f, 0f, width - 1f, 0f,
            width - 1f, height - 1f, 0f, height - 1f
        )
        val perspective = Matrix()
        check(perspective.setPolyToPoly(source, 0, destination, 0, 4)) {
            "Could not calculate perspective transform"
        }

        val colorMatrix = ColorMatrix()
        val c = contrast.coerceIn(0.5, 2.0).toFloat()
        val b = brightness.coerceIn(-100.0, 100.0).toFloat()
        colorMatrix.set(floatArrayOf(
            c, 0f, 0f, 0f, b,
            0f, c, 0f, 0f, b,
            0f, 0f, c, 0f, b,
            0f, 0f, 0f, 1f, 0f
        ))
        if (grayscale) colorMatrix.postConcat(ColorMatrix().apply { setSaturation(0f) })

        val cropped = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        Canvas(cropped).drawBitmap(bitmap, perspective, paint)

        val sharpened = sharpen(cropped, sharpness.coerceIn(0.0, 1.0).toFloat())
        if (sharpened !== cropped) cropped.recycle()

        val normalizedRotation = ((rotation % 360) + 360) % 360
        if (normalizedRotation == 0) return sharpened
        val rotateMatrix = Matrix().apply { postRotate(normalizedRotation.toFloat()) }
        val rotated = Bitmap.createBitmap(sharpened, 0, 0, sharpened.width, sharpened.height, rotateMatrix, true)
        if (rotated !== sharpened) sharpened.recycle()
        return rotated
    }

    fun fullFrame(bitmap: Bitmap) = listOf(
        CropPoint(0.0, 0.0),
        CropPoint((bitmap.width - 1).toDouble(), 0.0),
        CropPoint((bitmap.width - 1).toDouble(), (bitmap.height - 1).toDouble()),
        CropPoint(0.0, (bitmap.height - 1).toDouble())
    )

    private fun sharpen(source: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.001f || source.width < 3 || source.height < 3) return source
        val width = source.width
        val height = source.height
        val input = IntArray(width * height)
        val output = IntArray(input.size)
        source.getPixels(input, 0, width, 0, 0, width, height)
        input.copyInto(output)
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val i = y * width + x
                val center = input[i]
                fun channel(shift: Int): Int {
                    val value = ((center ushr shift) and 255) * (1f + 4f * amount) -
                        (((input[i - 1] ushr shift) and 255) +
                         ((input[i + 1] ushr shift) and 255) +
                         ((input[i - width] ushr shift) and 255) +
                         ((input[i + width] ushr shift) and 255)) * amount
                    return value.toInt().coerceIn(0, 255)
                }
                output[i] = Color.argb(
                    Color.alpha(center),
                    channel(16), channel(8), channel(0)
                )
            }
        }
        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun distance(a: CropPoint, b: CropPoint) = hypot(a.x - b.x, a.y - b.y)
    private const val MAX_OUTPUT_EDGE = 2400
}
