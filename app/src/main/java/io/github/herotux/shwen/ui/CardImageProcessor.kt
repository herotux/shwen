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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object CardImageProcessor {
    fun detectCorners(bitmap: Bitmap): List<Point> {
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
                if (area < imageArea * 0.08 || area > imageArea * 0.98 || area < bestArea) continue
                val curve = MatOfPoint2f(*contour.toArray())
                val approx = MatOfPoint2f()
                try {
                    val perimeter = Imgproc.arcLength(curve, true)
                    Imgproc.approxPolyDP(curve, approx, perimeter * 0.025, true)
                    val points = approx.toArray()
                    if (points.size == 4 && Imgproc.isContourConvex(MatOfPoint(*points))) {
                        best = order(points.toList())
                        bestArea = area
                    }
                } finally {
                    curve.release()
                    approx.release()
                }
            }
            return best ?: fullFrame(bitmap)
        } finally {
            source.release(); gray.release(); blurred.release(); edges.release(); hierarchy.release()
            contours.forEach { it.release() }
        }
    }

    fun render(
        bitmap: Bitmap,
        corners: List<Point>,
        brightness: Double,
        contrast: Double,
        grayscale: Boolean,
        rotation: Int
    ): Bitmap {
        ensureOpenCv()
        require(corners.size == 4)
        val width = max(
            distance(corners[0], corners[1]),
            distance(corners[3], corners[2])
        ).toInt().coerceAtLeast(1)
        val height = max(
            distance(corners[0], corners[3]),
            distance(corners[1], corners[2])
        ).toInt().coerceAtLeast(1)
        val source = Mat()
        val warped = Mat()
        val adjusted = Mat()
        val rotated = Mat()
        val grayOutput = Mat()
        val srcPoints = org.opencv.core.MatOfPoint2f(*corners.toTypedArray())
        val dstPoints = org.opencv.core.MatOfPoint2f(
            Point(0.0, 0.0), Point((width - 1).toDouble(), 0.0),
            Point((width - 1).toDouble(), (height - 1).toDouble()), Point(0.0, (height - 1).toDouble())
        )
        val transform = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
        try {
            Utils.bitmapToMat(bitmap, source)
            Imgproc.warpPerspective(source, warped, transform, Size(width.toDouble(), height.toDouble()))
            Core.convertScaleAbs(warped, adjusted, contrast.coerceIn(0.5, 2.0), brightness.coerceIn(-100.0, 100.0))
            if (grayscale) {
                Imgproc.cvtColor(adjusted, grayOutput, Imgproc.COLOR_RGBA2GRAY)
                Imgproc.cvtColor(grayOutput, adjusted, Imgproc.COLOR_GRAY2RGBA)
            }
            when (((rotation % 360) + 360) % 360) {
                90 -> Core.rotate(adjusted, rotated, Core.ROTATE_90_CLOCKWISE)
                180 -> Core.rotate(adjusted, rotated, Core.ROTATE_180)
                270 -> Core.rotate(adjusted, rotated, Core.ROTATE_90_COUNTERCLOCKWISE)
                else -> adjusted.copyTo(rotated)
            }
            val output = Bitmap.createBitmap(rotated.cols(), rotated.rows(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rotated, output)
            return output
        } finally {
            source.release(); warped.release(); adjusted.release(); rotated.release(); grayOutput.release()
            srcPoints.release(); dstPoints.release(); transform.release()
        }
    }

    fun fullFrame(bitmap: Bitmap) = listOf(
        Point(0.0, 0.0), Point((bitmap.width - 1).toDouble(), 0.0),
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
}
