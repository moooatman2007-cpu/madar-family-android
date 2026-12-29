package com.example.core.camera

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Lightweight document-quality preflight. It only measures the supplied bitmap and never edits it.
 *
 * The score is advisory: a low score may prompt a clearer retake, but it is not proof that an
 * answer is blank, printed, fraudulent, or unreadable. The encrypted original remains unchanged.
 */
data class EssayImageQualityMetrics(
    val status: String,
    val brightnessMean: Float,
    val contrastStdDev: Float,
    val laplacianVariance: Float,
    val clippedPixelRatio: Float,
    val sampledWidth: Int,
    val sampledHeight: Int,
) {
    val isAdvisoryOnly: Boolean = true
}

object EssayAnswerImageQualityAnalyzer {
    const val GOOD = "GOOD"
    const val FAIR = "FAIR"
    const val POOR = "POOR"
    const val UNCLEAR = "UNCLEAR"

    private const val MAX_SAMPLE_DIMENSION = 192

    fun analyze(bitmap: Bitmap?): EssayImageQualityMetrics {
        if (bitmap == null || bitmap.isRecycled || bitmap.width < 16 || bitmap.height < 16) {
            return EssayImageQualityMetrics(UNCLEAR, 0f, 0f, 0f, 0f, 0, 0)
        }

        val step = ceil(
            maxOf(bitmap.width, bitmap.height).toDouble() / MAX_SAMPLE_DIMENSION.toDouble(),
        ).toInt().coerceAtLeast(1)
        val width = (bitmap.width + step - 1) / step
        val height = (bitmap.height + step - 1) / step
        if (width < 3 || height < 3) {
            return EssayImageQualityMetrics(UNCLEAR, 0f, 0f, 0f, 0f, width, height)
        }

        val luminance = IntArray(width * height)
        var sum = 0.0
        var sumSquares = 0.0
        var clipped = 0
        var sampleCount = 0

        for (sampleY in 0 until height) {
            val y = (sampleY * step).coerceAtMost(bitmap.height - 1)
            for (sampleX in 0 until width) {
                val x = (sampleX * step).coerceAtMost(bitmap.width - 1)
                val pixel = bitmap.getPixel(x, y)
                val red = (pixel shr 16) and 0xFF
                val green = (pixel shr 8) and 0xFF
                val blue = pixel and 0xFF
                val value = (77 * red + 150 * green + 29 * blue) shr 8
                luminance[sampleY * width + sampleX] = value
                sum += value
                sumSquares += value.toDouble() * value.toDouble()
                if (value <= 8 || value >= 247) clipped++
                sampleCount++
            }
        }

        if (sampleCount == 0) return EssayImageQualityMetrics(UNCLEAR, 0f, 0f, 0f, 0f, width, height)

        val mean = sum / sampleCount
        val variance = (sumSquares / sampleCount - mean * mean).coerceAtLeast(0.0)
        val contrast = sqrt(variance)
        val clippedRatio = clipped.toDouble() / sampleCount.toDouble()

        // A simple Laplacian response is used as a blur indicator, not an OCR-confidence score.
        // It is intentionally advisory because blank paper and low-text answers can also score low.
        var laplacianSum = 0.0
        var laplacianSquares = 0.0
        var laplacianCount = 0
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val index = y * width + x
                val center = luminance[index]
                val laplacian = 4 * center -
                    luminance[index - 1] -
                    luminance[index + 1] -
                    luminance[index - width] -
                    luminance[index + width]
                val value = abs(laplacian).toDouble()
                laplacianSum += value
                laplacianSquares += value * value
                laplacianCount++
            }
        }
        val laplacianMean = if (laplacianCount == 0) 0.0 else laplacianSum / laplacianCount
        val laplacianVariance = if (laplacianCount == 0) 0.0 else
            (laplacianSquares / laplacianCount - laplacianMean * laplacianMean).coerceAtLeast(0.0)

        val poorLighting = mean < 28.0 || mean > 232.0
        val lowContrast = contrast < 15.0
        val lowDetail = laplacianVariance < 5.0
        val highClipping = clippedRatio > 0.40

        // Black ink on white paper naturally contains many extreme luminance samples.
        // Treat clipping as a severe issue only when the page also has low overall contrast;
        // otherwise it remains a caution signal rather than misclassifying a clear document.
        val severeClipping = highClipping && contrast < 28.0
        val status = when {
            poorLighting || lowContrast || severeClipping -> POOR
            mean < 48.0 || mean > 215.0 || contrast < 28.0 ||
                laplacianVariance < 18.0 || clippedRatio > 0.18 -> FAIR
            lowDetail -> FAIR
            else -> GOOD
        }

        return EssayImageQualityMetrics(
            status = status,
            brightnessMean = mean.toFloat(),
            contrastStdDev = contrast.toFloat(),
            laplacianVariance = laplacianVariance.toFloat(),
            clippedPixelRatio = clippedRatio.toFloat(),
            sampledWidth = width,
            sampledHeight = height,
        )
    }
}
