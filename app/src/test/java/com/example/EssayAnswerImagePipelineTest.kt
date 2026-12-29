package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import com.example.core.camera.EssayAnswerImageQualityAnalyzer
import com.example.core.camera.MadarEssayImagePreprocessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EssayAnswerImagePipelineTest {
    private fun bitmap(width: Int = 160, height: Int = 120, color: Int = Color.WHITE): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawColor(color)
        }

    @Test
    fun qualityAnalyzerTreatsBlankSheetAsImageMetricNotHandwritingDecision() {
        val image = bitmap()
        val result = EssayAnswerImageQualityAnalyzer.analyze(image)
        assertEquals(EssayAnswerImageQualityAnalyzer.POOR, result.status)
        assertTrue(result.isAdvisoryOnly)
        assertEquals(255f, result.brightnessMean, 1f)
        assertEquals(0f, result.contrastStdDev, 0.1f)
        assertFalse(image.isRecycled)
        image.recycle()
    }

    @Test
    fun qualityAnalyzerReportsMeasurableDetailOnHighContrastAnswerCrop() {
        val image = bitmap(160, 120)
        val canvas = Canvas(image)
        val paint = Paint()
        for (y in 0 until 120 step 8) {
            for (x in 0 until 160 step 8) {
                paint.color = if ((x / 8 + y / 8) % 2 == 0) Color.BLACK else Color.WHITE
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + 8).toFloat(), (y + 8).toFloat(), paint)
            }
        }
        val result = EssayAnswerImageQualityAnalyzer.analyze(image)
        assertTrue(result.status == EssayAnswerImageQualityAnalyzer.GOOD ||
            result.status == EssayAnswerImageQualityAnalyzer.FAIR)
        assertTrue(result.contrastStdDev > 80f)
        assertTrue(result.laplacianVariance >= 0f)
        assertTrue(result.clippedPixelRatio in 0f..1f)
        image.recycle()
    }

    @Test
    fun qualityAnalyzerFailsClosedForMissingOrInvalidBitmaps() {
        assertEquals(EssayAnswerImageQualityAnalyzer.UNCLEAR, EssayAnswerImageQualityAnalyzer.analyze(null).status)
        val tiny = bitmap(8, 8)
        assertEquals(EssayAnswerImageQualityAnalyzer.UNCLEAR, EssayAnswerImageQualityAnalyzer.analyze(tiny).status)
        tiny.recycle()
    }

    @Test
    fun answerRegionCropUsesNormalizedCoordinatesAndPreservesOriginal() {
        val image = bitmap(200, 100, Color.WHITE)
        val crop = MadarEssayImagePreprocessor.cropAnswerRegion(
            image,
            MadarEssayImagePreprocessor.NormalizedRect(0.25f, 0.2f, 0.5f, 0.6f),
        )
        assertEquals(100, crop.width)
        assertEquals(60, crop.height)
        assertFalse(image.isRecycled)
        assertNotSame(image, crop)
        crop.recycle()
        image.recycle()
    }

    @Test
    fun perspectiveCorrectionAcceptsOrderedFourCornerAnswerRegion() {
        val image = bitmap(120, 90, Color.WHITE)
        val corrected = MadarEssayImagePreprocessor.correctPerspective(
            image,
            listOf(
                PointF(10f, 10f),
                PointF(110f, 10f),
                PointF(110f, 80f),
                PointF(10f, 80f),
            ),
        )
        assertEquals(100, corrected.width)
        assertEquals(70, corrected.height)
        assertFalse(image.isRecycled)
        corrected.recycle()
        image.recycle()
    }

    @Test
    fun perspectiveCorrectionRejectsMalformedCorners() {
        val image = bitmap()
        var rejected = false
        try {
            MadarEssayImagePreprocessor.correctPerspective(image, listOf(PointF(0f, 0f), PointF(10f, 0f)))
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
        image.recycle()
    }

    @Test
    fun deskewAndContrastCreateDerivedImagesWithoutMutatingSource() {
        val image = bitmap(120, 80, Color.rgb(130, 130, 130))
        val deskewed = MadarEssayImagePreprocessor.deskew(image, 2.5f)
        val contrasted = MadarEssayImagePreprocessor.enhanceContrast(deskewed, 1.08f, 0f)
        assertNotSame(image, deskewed)
        assertNotSame(deskewed, contrasted)
        assertTrue(deskewed.width > 0 && deskewed.height > 0)
        assertFalse(image.isRecycled)
        contrasted.recycle()
        deskewed.recycle()
        image.recycle()
    }

    @Test
    fun conservativeLineSegmentationReturnsOrderedCropsWithoutChangingOriginal() {
        val image = bitmap(240, 160, Color.WHITE)
        val canvas = Canvas(image)
        val ink = Paint().apply { color = Color.BLACK; strokeWidth = 3f }
        canvas.drawLine(30f, 42f, 190f, 42f, ink)
        canvas.drawLine(35f, 47f, 150f, 47f, ink)
        canvas.drawLine(28f, 88f, 205f, 88f, ink)
        canvas.drawLine(40f, 93f, 180f, 93f, ink)

        val result = MadarEssayImagePreprocessor.segmentHandwritingLines(image)
        assertTrue(result.isReliableProposal)
        assertEquals(2, result.lines.size)
        assertEquals(listOf(1, 2), result.lines.map { it.order })
        assertTrue(result.lines[0].bounds.top < result.lines[1].bounds.top)
        assertTrue(result.lines.all { it.bitmap.width > 100 && it.bitmap.height >= 8 })
        assertFalse(image.isRecycled)
        result.lines.forEach { it.bitmap.recycle() }
        image.recycle()
    }

    @Test
    fun conservativeLineSegmentationDoesNotInventLinesForBlankPage() {
        val image = bitmap(240, 160, Color.WHITE)
        val result = MadarEssayImagePreprocessor.segmentHandwritingLines(image)
        assertEquals("UNCLEAR", result.status)
        assertTrue(result.lines.isEmpty())
        assertFalse(image.isRecycled)
        image.recycle()
    }

    @Test
    fun conservativeLineSegmentationTreatsFullWidthRulesAsNonTextEvidence() {
        val image = bitmap(240, 160, Color.WHITE)
        val canvas = Canvas(image)
        val ink = Paint().apply { color = Color.BLACK; strokeWidth = 2f }
        canvas.drawLine(20f, 40f, 200f, 40f, ink)
        canvas.drawLine(0f, 65f, 239f, 65f, ink)
        canvas.drawLine(25f, 92f, 210f, 92f, ink)
        val result = MadarEssayImagePreprocessor.segmentHandwritingLines(image)
        assertEquals(2, result.lines.size)
        result.lines.forEach { it.bitmap.recycle() }
        image.recycle()
    }

    @Test
    fun mildContrastPreservesSmallInkDots() {
        val image = bitmap(32, 32, Color.WHITE)
        val canvas = Canvas(image)
        val paint = Paint().apply { color = Color.BLACK }
        canvas.drawCircle(15f, 15f, 1.5f, paint)
        val enhanced = MadarEssayImagePreprocessor.enhanceContrast(image, 1.08f, 0f)
        val before = image.getPixel(15, 15)
        val after = enhanced.getPixel(15, 15)
        assertEquals(Color.BLACK, before)
        assertTrue(Color.red(after) < 32)
        image.recycle()
        enhanced.recycle()
    }
}
