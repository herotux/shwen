package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Fully on-device document image processing. No network or ML model is used.
 */
object CardImageProcessor {
    fun detectCorners(bitmap: Bitmap): List<Point>? {
        ensureOpenCv()
        val source = Mat()
        val gray = Mat()
        val blurred = Mat()
        val edges = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()
        try {
            Utils.bitmapToMat(bitmap, source)
            Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.Canny(blurred, edges, 55.0, 165.0)
            Imgproc.findContours(edges, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)

            val imageArea = bitmap.width.toDouble() * bitmap.height
            var best: List<Point>? = null
            var bestArea = 0.0
            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area < imageArea * 0.08 || area > imageArea * 0.98 || area <= bestArea) continue
                val curve = MatOfPoint2f(*contour.toArray())
                val approx = MatOfPoint2f()
                try {
                    val perimeter = Imgproc.arcLength(curve, true)
                    Imgproc.approxPolyDP(curve, approx, perimeter * 0.025, true)
                    val points = approx.toArray()
                    if (points.size == 4) {
                        val polygon = MatOfPoint(*points)
                        val convex = try {
                            Imgproc.isContourConvex(polygon)
                        } finally {
                            polygon.release()
                        }
                        if (convex) {
                            val ordered = order(points.toList())
                            if (isValidQuadrilateral(ordered, bitmap.width, bitmap.height)) {
                                best = ordered
                                bestArea = area
                            }
                        }
                    }
                } finally {
                    curve.release()
                    approx.release()
                }
            }
            return best
        } finally {
            source.release()
            gray.release()
            blurred.release()
            edges.release()
            hierarchy.release()
            contours.forEach { it.release() }
        }
    }

    fun isValidQuadrilateral(points: List<Point>, imageWidth: Int, imageHeight: Int): Boolean {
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
        corners: List<Point>,
        brightness: Double,
        contrast: Double,
        sharpness: Double,
        grayscale: Boolean,
        rotation: Int
    ): Bitmap {
        ensureOpenCv()
        require(isValidQuadrilateral(corners, bitmap.width, bitmap.height)) {
            "The selected crop corners do not form a valid quadrilateral"
        }

        val width = max(
            distance(corners[0], corners[1]),
            distance(corners[3], corners[2])
        ).toInt().coerceIn(1, MAX_OUTPUT_EDGE)
        val height = max(
            distance(corners[0], corners[3]),
            distance(corners[1], corners[2])
        ).toInt().coerceIn(1, MAX_OUTPUT_EDGE)

        val source = Mat()
        val warped = Mat()
        val adjusted = Mat()
        val blurred = Mat()
        val sharpened = Mat()
        val rotated = Mat()
        val grayOutput = Mat()
        val srcPoints = MatOfPoint2f(*corners.toTypedArray())
        val dstPoints = MatOfPoint2f(
            Point(0.0, 0.0),
            Point((width - 1).toDouble(), 0.0),
            Point((width - 1).toDouble(), (height - 1).toDouble()),
            Point(0.0, (height - 1).toDouble())
        )
        val transform = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
        try {
            Utils.bitmapToMat(bitmap, source)
            Imgproc.warpPerspective(source, warped, transform, Size(width.toDouble(), height.toDouble()))

            // convertTo applies a normal affine adjustment; convertScaleAbs would
            // incorrectly fold negative values back into positive brightness.
            warped.convertTo(
                adjusted,
                -1,
                contrast.coerceIn(0.5, 2.0),
                brightness.coerceIn(-100.0, 100.0)
            )

            val amount = sharpness.coerceIn(0.0, 1.0)
            if (amount > 0.001) {
                Imgproc.GaussianBlur(adjusted, blurred, Size(0.0, 0.0), 2.0)
                Core.addWeighted(adjusted, 1.0 + amount, blurred, -amount, 0.0, sharpened)
            } else {
                adjusted.copyTo(sharpened)
            }

            if (grayscale) {
                Imgproc.cvtColor(sharpened, grayOutput, Imgproc.COLOR_RGBA2GRAY)
                Imgproc.cvtColor(grayOutput, sharpened, Imgproc.COLOR_GRAY2RGBA)
            }

            when (((rotation % 360) + 360) % 360) {
                90 -> Core.rotate(sharpened, rotated, Core.ROTATE_90_CLOCKWISE)
                180 -> Core.rotate(sharpened, rotated, Core.ROTATE_180)
                270 -> Core.rotate(sharpened, rotated, Core.ROTATE_90_COUNTERCLOCKWISE)
                else -> sharpened.copyTo(rotated)
            }

            val output = Bitmap.createBitmap(rotated.cols(), rotated.rows(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rotated, output)
            return output
        } finally {
            source.release()
            warped.release()
            adjusted.release()
            blurred.release()
            sharpened.release()
            rotated.release()
            grayOutput.release()
            srcPoints.release()
            dstPoints.release()
            transform.release()
        }
    }

    fun fullFrame(bitmap: Bitmap) = listOf(
        Point(0.0, 0.0),
        Point((bitmap.width - 1).toDouble(), 0.0),
        Point((bitmap.width - 1).toDouble(), (bitmap.height - 1).toDouble()),
        Point(0.0, (bitmap.height - 1).toDouble())
    )

    private fun order(points: List<Point>): List<Point> {
        val sum = points.map { it.x + it.y }
        val diff = points.map { it.x - it.y }
        return listOf(
            points[sum.indices.minBy { sum[it] }],
            points[diff.indices.maxBy { diff[it] }],
            points[sum.indices.maxBy { sum[it] }],
            points[diff.indices.minBy { diff[it] }]
        )
    }

    private fun distance(a: Point, b: Point) = hypot(a.x - b.x, a.y - b.y)

    private fun ensureOpenCv() {
        check(OpenCVLoader.initLocal()) { "OpenCV could not be initialized" }
    }

    private const val MAX_OUTPUT_EDGE = 2400
}
