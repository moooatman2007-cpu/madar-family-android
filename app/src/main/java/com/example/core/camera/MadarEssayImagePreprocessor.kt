package com.example.core.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure Android Bitmap preprocessing helpers for answer-region images.
 *
 * Every operation returns a derived bitmap. Callers must retain the encrypted original page.
 * Denoising and shadow removal are deliberately not applied by default: both can erase Arabic
 * dots, hamza marks, pencil strokes, or thin scientific symbols without a measured benchmark.
 */
object MadarEssayImagePreprocessor {
    data class NormalizedRect(val x: Float, val y: Float, val width: Float, val height: Float)

    fun cropAnswerRegion(source: Bitmap, region: NormalizedRect): Bitmap {
        require(!source.isRecycled && source.width > 0 && source.height > 0) { "SOURCE_BITMAP_INVALID" }
        require(
            region.x >= 0f && region.y >= 0f && region.width > 0f && region.height > 0f &&
                region.x + region.width <= 1.001f && region.y + region.height <= 1.001f,
        ) { "ANSWER_REGION_INVALID" }

        val left = (region.x * source.width).roundToInt().coerceIn(0, source.width - 1)
        val top = (region.y * source.height).roundToInt().coerceIn(0, source.height - 1)
        val right = ((region.x + region.width) * source.width).roundToInt().coerceIn(left + 1, source.width)
        val bottom = ((region.y + region.height) * source.height).roundToInt().coerceIn(top + 1, source.height)
        return Bitmap.createBitmap(source, left, top, right - left, bottom - top)
    }

    /**
     * Maps a four-corner quadrilateral to a rectangular output. Points are in source bitmap
     * pixels, ordered top-left, top-right, bottom-right, bottom-left.
     */
    fun correctPerspective(source: Bitmap, corners: List<PointF>): Bitmap {
        require(!source.isRecycled) { "SOURCE_BITMAP_INVALID" }
        require(corners.size == 4) { "PERSPECTIVE_REQUIRES_FOUR_CORNERS" }
        require(corners.all { it.x >= 0f && it.y >= 0f && it.x < source.width && it.y < source.height }) {
            "PERSPECTIVE_CORNER_OUT_OF_BOUNDS"
        }

        val left = corners.minOf { it.x }.toInt().coerceIn(0, source.width - 1)
        val top = corners.minOf { it.y }.toInt().coerceIn(0, source.height - 1)
        val right = (corners.maxOf { it.x }).toInt().plus(1).coerceIn(left + 1, source.width)
        val bottom = (corners.maxOf { it.y }).toInt().plus(1).coerceIn(top + 1, source.height)
        val boundedCrop = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
        val adjusted = corners.map { PointF(it.x - left, it.y - top) }

        return try {
            val topLeft = adjusted[0]
            val topRight = adjusted[1]
            val bottomRight = adjusted[2]
            val bottomLeft = adjusted[3]
            val outputWidth = maxOf(
                distance(topLeft, topRight),
                distance(bottomLeft, bottomRight),
            ).roundToInt().coerceIn(1, boundedCrop.width * 2)
            val outputHeight = maxOf(
                distance(topLeft, bottomLeft),
                distance(topRight, bottomRight),
            ).roundToInt().coerceIn(1, boundedCrop.height * 2)

            val sourcePoints = floatArrayOf(
                topLeft.x, topLeft.y,
                topRight.x, topRight.y,
                bottomRight.x, bottomRight.y,
                bottomLeft.x, bottomLeft.y,
            )
            val destinationPoints = floatArrayOf(
                0f, 0f,
                outputWidth.toFloat(), 0f,
                outputWidth.toFloat(), outputHeight.toFloat(),
                0f, outputHeight.toFloat(),
            )
            val transform = Matrix()
            require(transform.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 4)) {
                "PERSPECTIVE_TRANSFORM_INVALID"
            }
            Bitmap.createBitmap(boundedCrop, 0, 0, boundedCrop.width, boundedCrop.height, transform, true)
        } finally {
            if (boundedCrop !== source) boundedCrop.recycle()
        }
    }
    fun deskew(source: Bitmap, angleDegrees: Float, maxAbsAngle: Float = 12f): Bitmap {
        require(!source.isRecycled) { "SOURCE_BITMAP_INVALID" }
        require(angleDegrees.isFinite() && maxAbsAngle in 0.1f..45f) { "DESKEW_ARGUMENT_INVALID" }
        val bounded = angleDegrees.coerceIn(-maxAbsAngle, maxAbsAngle)
        if (kotlin.math.abs(bounded) < 0.05f) return source.copy(source.config ?: Bitmap.Config.ARGB_8888, true)
        val transform = Matrix().apply {
            postRotate(-bounded, source.width / 2f, source.height / 2f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
    }

    /**
     * Mild linear contrast adjustment for a derived crop. No thresholding or binarization is
     * used, preserving dots and light pencil strokes as much as possible.
     */
    fun enhanceContrast(source: Bitmap, contrast: Float = 1.08f, brightness: Float = 0f): Bitmap {
        require(!source.isRecycled && contrast in 0.75f..1.35f && brightness in -24f..24f) {
            "CONTRAST_ARGUMENT_INVALID"
        }
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val offset = 128f * (1f - contrast) + brightness
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, offset,
                0f, contrast, 0f, 0f, offset,
                0f, 0f, contrast, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun distance(first: PointF, second: PointF): Float =
        hypot((first.x - second.x).toDouble(), (first.y - second.y).toDouble()).toFloat()
}
