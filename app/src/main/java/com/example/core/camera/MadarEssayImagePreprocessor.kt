package com.example.core.camera

import android.graphics.Bitmap
import android.graphics.Matrix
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

    data class LineBounds(val left: Int, val top: Int, val width: Int, val height: Int)
    data class LineCrop(val order: Int, val bounds: LineBounds, val bitmap: Bitmap)
    data class LineSegmentationResult(
        val status: String,
        val lines: List<LineCrop>,
        val reason: String? = null,
    ) {
        val isReliableProposal: Boolean get() = status == "SEGMENTED" && lines.isNotEmpty()
    }

    /**
     * Conservative horizontal-projection line proposals.
     *
     * It never deletes or paints over pixels. Each result is a crop from the original answer
     * region, padded vertically to retain Arabic dots/diacritics and descenders. If the projection
     * is too sparse, excessive, or ambiguous, it returns UNCLEAR instead of inventing lines.
     * Ruled lines are ignored as segmentation evidence but remain inside the returned crops.
     */
    fun segmentHandwritingLines(
        source: Bitmap,
        inkThreshold: Int = 205,
        maximumLines: Int = 30,
    ): LineSegmentationResult {
        require(!source.isRecycled && source.width >= 24 && source.height >= 24) {
            "LINE_SEGMENTATION_SOURCE_INVALID"
        }
        require(inkThreshold in 32..245 && maximumLines in 1..50) {
            "LINE_SEGMENTATION_ARGUMENT_INVALID"
        }

        val width = source.width
        val height = source.height
        val rowInk = IntArray(height)
        val minimumInkPerRow = maxOf(2, (width * 0.0015f).toInt())
        val rulingLineRatio = 0.90f

        for (y in 0 until height) {
            var ink = 0
            for (x in 0 until width) {
                val pixel = source.getPixel(x, y)
                val red = (pixel shr 16) and 0xFF
                val green = (pixel shr 8) and 0xFF
                val blue = pixel and 0xFF
                val luminance = (77 * red + 150 * green + 29 * blue) shr 8
                if (luminance <= inkThreshold) ink++
            }
            // Full-width horizontal rules are not text-line evidence. They are not erased.
            rowInk[y] = if (ink >= (width * rulingLineRatio).toInt()) 0 else ink
        }

        val maxMergeGap = maxOf(3, (height * 0.008f).toInt())
        val rawBands = mutableListOf<Pair<Int, Int>>()
        var start = -1
        var lastInk = -1
        for (y in 0 until height) {
            if (rowInk[y] >= minimumInkPerRow) {
                if (start < 0) start = y
                if (lastInk >= 0 && y - lastInk - 1 > maxMergeGap) {
                    rawBands += start to lastInk
                    start = y
                }
                lastInk = y
            }
        }
        if (start >= 0 && lastInk >= start) rawBands += start to lastInk

        if (rawBands.isEmpty()) {
            return LineSegmentationResult("UNCLEAR", emptyList(), "NO_STABLE_TEXT_ROWS")
        }
        if (rawBands.size > maximumLines) {
            return LineSegmentationResult("UNCLEAR", emptyList(), "TOO_MANY_LINE_PROPOSALS")
        }

        val verticalPadding = maxOf(2, (height * 0.012f).toInt())
        val horizontalPadding = maxOf(1, (width * 0.004f).toInt())
        val lineCrops = mutableListOf<LineCrop>()

        rawBands.forEachIndexed { index, band ->
            val top = (band.first - verticalPadding).coerceAtLeast(0)
            val bottomExclusive = (band.second + verticalPadding + 1).coerceAtMost(height)
            var left = width
            var right = -1
            for (y in band.first..band.second) {
                for (x in 0 until width) {
                    val pixel = source.getPixel(x, y)
                    val red = (pixel shr 16) and 0xFF
                    val green = (pixel shr 8) and 0xFF
                    val blue = pixel and 0xFF
                    val luminance = (77 * red + 150 * green + 29 * blue) shr 8
                    if (luminance <= inkThreshold) {
                        if (x < left) left = x
                        if (x > right) right = x
                    }
                }
            }
            if (right < left) return LineSegmentationResult("UNCLEAR", emptyList(), "LINE_BOUNDS_UNSTABLE")
            left = (left - horizontalPadding).coerceAtLeast(0)
            val rightExclusive = (right + horizontalPadding + 1).coerceAtMost(width)
            val lineHeight = bottomExclusive - top
            val lineWidth = rightExclusive - left
            if (lineHeight < 3 || lineWidth < 3 || lineHeight > height * 0.45f) {
                lineCrops.forEach { it.bitmap.recycle() }
                return LineSegmentationResult("UNCLEAR", emptyList(), "LINE_PROPOSAL_DIMENSIONS_INVALID")
            }
            val crop = Bitmap.createBitmap(source, left, top, lineWidth, lineHeight)
            lineCrops += LineCrop(
                order = index + 1,
                bounds = LineBounds(left, top, lineWidth, lineHeight),
                bitmap = crop,
            )
        }

        return LineSegmentationResult("SEGMENTED", lineCrops)
    }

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
        require(corners.all {
            it.x.isFinite() && it.y.isFinite() &&
                it.x >= 0f && it.y >= 0f && it.x < source.width && it.y < source.height
        }) { "PERSPECTIVE_CORNER_OUT_OF_BOUNDS" }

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
            val values = solvePerspectiveTransform(sourcePoints, destinationPoints)
                ?: throw IllegalArgumentException("PERSPECTIVE_TRANSFORM_INVALID")
            val transform = Matrix().apply { setValues(values) }
            val transformed = Bitmap.createBitmap(
                boundedCrop,
                0,
                0,
                boundedCrop.width,
                boundedCrop.height,
                transform,
                true,
            )
            // Normalize the raster bounds to the measured quadrilateral dimensions. The
            // transformed bitmap may include an extra border pixel because Bitmap coordinates
            // address pixel centers while the output size is measured corner-to-corner.
            val sized = if (transformed.width != outputWidth || transformed.height != outputHeight) {
                Bitmap.createScaledBitmap(transformed, outputWidth, outputHeight, true)
            } else {
                transformed
            }
            if (transformed !== boundedCrop && transformed !== sized) transformed.recycle()

            // Android may return the input bitmap for an identity transform. The bounded crop is
            // released below, so return an independent copy in that case.
            if (sized === boundedCrop) {
                sized.copy(sized.config ?: Bitmap.Config.ARGB_8888, true)
            } else {
                sized
            }
        } finally {
            if (boundedCrop !== source) boundedCrop.recycle()
        }
    }

    /**
     * Solves the eight homography coefficients for four ordered point correspondences.
     * Solving explicitly avoids platform implementations that only support affine (three-point)
     * poly-to-poly transforms and lets us reject degenerate quadrilaterals deterministically.
     */
    private fun solvePerspectiveTransform(source: FloatArray, destination: FloatArray): FloatArray? {
        if (source.size != 8 || destination.size != 8 ||
            source.any { !it.isFinite() } || destination.any { !it.isFinite() }
        ) return null

        val rows = Array(8) { DoubleArray(9) }
        for (index in 0 until 4) {
            val x = source[index * 2].toDouble()
            val y = source[index * 2 + 1].toDouble()
            val u = destination[index * 2].toDouble()
            val v = destination[index * 2 + 1].toDouble()
            val first = index * 2
            rows[first] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            rows[first + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }

        for (column in 0 until 8) {
            var pivotRow = column
            for (candidate in column + 1 until 8) {
                if (kotlin.math.abs(rows[candidate][column]) >
                    kotlin.math.abs(rows[pivotRow][column])
                ) pivotRow = candidate
            }
            val pivotMagnitude = kotlin.math.abs(rows[pivotRow][column])
            if (!pivotMagnitude.isFinite() || pivotMagnitude < 1e-10) return null

            if (pivotRow != column) {
                val temporary = rows[column]
                rows[column] = rows[pivotRow]
                rows[pivotRow] = temporary
            }

            val pivot = rows[column][column]
            for (entry in column until 9) rows[column][entry] /= pivot
            for (row in 0 until 8) {
                if (row == column) continue
                val factor = rows[row][column]
                if (factor == 0.0) continue
                for (entry in column until 9) {
                    rows[row][entry] -= factor * rows[column][entry]
                }
            }
        }

        val coefficients = DoubleArray(8) { rows[it][8] }
        if (coefficients.any { !it.isFinite() || kotlin.math.abs(it) > Float.MAX_VALUE }) return null
        return floatArrayOf(
            coefficients[0].toFloat(),
            coefficients[1].toFloat(),
            coefficients[2].toFloat(),
            coefficients[3].toFloat(),
            coefficients[4].toFloat(),
            coefficients[5].toFloat(),
            coefficients[6].toFloat(),
            coefficients[7].toFloat(),
            1f,
        )
    }
    fun deskew(source: Bitmap, angleDegrees: Float, maxAbsAngle: Float = 12f): Bitmap {
        require(!source.isRecycled) { "SOURCE_BITMAP_INVALID" }
        require(angleDegrees.isFinite() && maxAbsAngle in 0.1f..45f) { "DESKEW_ARGUMENT_INVALID" }
        val bounded = angleDegrees.coerceIn(-maxAbsAngle, maxAbsAngle)
        if (kotlin.math.abs(bounded) < 0.05f) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
                ?: throw IllegalStateException("DESKEW_COPY_FAILED")
        }

        // Use an explicit inverse-mapped raster transform instead of Matrix.createBitmap.
        // This keeps the derived Bitmap readable by both Android and Robolectric implementations
        // and avoids legacy shadow bitmaps with an uninitialized backing image.
        val width = source.width
        val height = source.height
        val sourcePixels = IntArray(width * height)
        source.getPixels(sourcePixels, 0, width, 0, 0, width, height)
        val outputPixels = IntArray(width * height) { android.graphics.Color.WHITE }
        val radians = Math.toRadians(bounded.toDouble())
        val cosine = kotlin.math.cos(radians)
        val sine = kotlin.math.sin(radians)
        val centerX = (width - 1) / 2.0
        val centerY = (height - 1) / 2.0

        for (y in 0 until height) {
            val relativeY = y - centerY
            for (x in 0 until width) {
                val relativeX = x - centerX
                val sourceX = (cosine * relativeX + sine * relativeY + centerX).roundToInt()
                val sourceY = (-sine * relativeX + cosine * relativeY + centerY).roundToInt()
                if (sourceX in 0 until width && sourceY in 0 until height) {
                    outputPixels[y * width + x] = sourcePixels[sourceY * width + sourceX]
                }
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(outputPixels, 0, width, 0, 0, width, height)
        }
    }

    /**
     * Mild linear contrast adjustment for a derived crop. No thresholding or binarization is
     * used, preserving dots and light pencil strokes as much as possible.
     */
    fun enhanceContrast(source: Bitmap, contrast: Float = 1.08f, brightness: Float = 0f): Bitmap {
        require(!source.isRecycled && contrast in 0.75f..1.35f && brightness in -24f..24f) {
            "CONTRAST_ARGUMENT_INVALID"
        }
        val pixelCount = source.width * source.height
        val pixels = IntArray(pixelCount)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)

        for (index in pixels.indices) {
            val pixel = pixels[index]
            val alpha = pixel ushr 24
            val red = (((pixel ushr 16) and 0xFF) - 128f)
                .let { (it * contrast + 128f + brightness).roundToInt().coerceIn(0, 255) }
            val green = (((pixel ushr 8) and 0xFF) - 128f)
                .let { (it * contrast + 128f + brightness).roundToInt().coerceIn(0, 255) }
            val blue = ((pixel and 0xFF) - 128f)
                .let { (it * contrast + 128f + brightness).roundToInt().coerceIn(0, 255) }
            pixels[index] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
        }

        return Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        }
    }

    private fun distance(first: PointF, second: PointF): Float =
        hypot((first.x - second.x).toDouble(), (first.y - second.y).toDouble()).toFloat()
}
