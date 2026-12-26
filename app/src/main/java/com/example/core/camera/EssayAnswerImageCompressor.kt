package com.example.core.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.domain.model.EssayAnswerPage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses CameraX-captured essay answer photos into app-private storage while preserving
 * handwriting legibility (max side 1600px, JPEG 82%, EXIF orientation corrected).
 */
object EssayAnswerImageCompressor {

    const val MAX_DIMENSION_PX = 1600
    const val JPEG_QUALITY = 82

    fun compressCapturedFileToQuestionPage(
        context: Context,
        sourceFile: File,
        studentId: String,
        attemptId: String,
        questionId: String,
        pageOrder: Int,
        deleteSourceAfterSave: Boolean = true,
    ): Result<EssayAnswerPage> = runCatching {
        require(sourceFile.exists() && sourceFile.length() > 0L) { "لم يتم حفظ الصورة الملتقطة." }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        require(srcW > 0 && srcH > 0) { "تعذر قراءة أبعاد الصورة." }

        val sampleSize = computeInSampleSize(srcW, srcH, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
            ?: error("تعذر معالجة الصورة الملتقطة.")

        val rotated = applyExifRotation(decoded, sourceFile.absolutePath)
        val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION_PX)

        val targetDir = OnlineExamV2AutosaveStore.essayPagesDir(context, studentId, attemptId, questionId)
        val pageId = UUID.randomUUID().toString()
        val fileName = "page_${pageOrder}_${pageId.take(8)}.jpg"
        val destFile = File(targetDir, fileName)

        FileOutputStream(destFile).use { out ->
            val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            check(ok) { "تعذر حفظ الصورة المضغوطة." }
            out.flush()
        }

        if (scaled !== rotated) scaled.recycle()
        if (rotated !== decoded) rotated.recycle()
        decoded.recycle()

        if (deleteSourceAfterSave && sourceFile.absolutePath != destFile.absolutePath) {
            runCatching { sourceFile.delete() }
        }

        val sha256 = OnlineAttemptPersistence.sha256Hex(destFile)
        EssayAnswerPage(
            pageId = pageId,
            questionId = questionId,
            localPath = destFile.absolutePath,
            pageOrder = pageOrder,
            mimeType = "image/jpeg",
            byteSize = destFile.length(),
            sha256 = sha256,
            originalFileName = "q_${questionId.take(8)}_page_$pageOrder.jpg",
            uploadConfirmed = false,
        )
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while ((largest / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val dstW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
    }

    private fun applyExifRotation(bitmap: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }
}
