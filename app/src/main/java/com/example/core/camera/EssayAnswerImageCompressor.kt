package com.example.core.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.example.core.util.OnlineAttemptPersistence
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses CameraX-captured essay answer photos in memory, computes SHA-256 over the final
 * compressed JPEG bytes, encrypts them with Android Keystore AES-256-GCM, and atomically writes
 * ONLY the encrypted `.enc` file into `context.noBackupFilesDir/exam_answers_v2/...`.
 *
 * Security invariants:
 * - Zero persistent plaintext JPEG copies remain on disk.
 * - Temporary raw capture file is ALWAYS deleted in `finally`.
 * - Compressed bytes are validated against 25 MiB per-page cap.
 */
object EssayAnswerImageCompressor {

    const val MAX_DIMENSION_PX = 1600
    const val JPEG_QUALITY = 82
    private const val MAX_PLAIN_JPEG_BYTES = 25 * 1024 * 1024

    fun compressCapturedFileToQuestionPage(
        context: Context,
        sourceFile: File,
        studentId: String,
        attemptId: String,
        questionId: String,
        pageOrder: Int,
        pageId: String = UUID.randomUUID().toString(),
        deleteSourceAfterSave: Boolean = true,
    ): Result<EssayAnswerPage> = try {
        runCatching {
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
            val quality = EssayAnswerImageQualityAnalyzer.analyze(scaled)

            val jpegBytes = try {
                ByteArrayOutputStream().use { out ->
                    val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    check(ok) { "تعذر ضغط الصورة الملتقطة." }
                    out.toByteArray()
                }
            } finally {
                if (scaled !== rotated) scaled.recycle()
                if (rotated !== decoded) rotated.recycle()
                decoded.recycle()
            }

            require(jpegBytes.isNotEmpty() && jpegBytes.size <= MAX_PLAIN_JPEG_BYTES) {
                "حجم الصورة المضغوطة يتجاوز الحد المسموح (25 ميجابايت)."
            }

            val sha256 = OnlineAttemptPersistence.sha256Hex(jpegBytes)
            val encryptedFile = ExamV2PhotoStorageBridge.saveEncryptedPageBytes(
                context = context,
                studentId = studentId,
                attemptId = attemptId,
                questionId = questionId,
                pageId = pageId,
                plainJpegBytes = jpegBytes,
            ).getOrThrow()

            EssayAnswerPage(
                pageId = pageId,
                questionId = questionId,
                localPath = encryptedFile.absolutePath,
                pageOrder = pageOrder,
                mimeType = "image/jpeg",
                byteSize = jpegBytes.size.toLong(),
                sha256 = sha256,
                originalFileName = "q_${questionId.take(8)}_page_$pageOrder.jpg",
                isUploaded = false,
                uploadConfirmed = false,
                syncState = EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED,
                localImageQuality = quality.status,
                localBrightnessMean = quality.brightnessMean,
                localContrastStdDev = quality.contrastStdDev,
                localLaplacianVariance = quality.laplacianVariance,
                localClippedPixelRatio = quality.clippedPixelRatio,
            )
        }
    } finally {
        if (deleteSourceAfterSave && sourceFile.exists()) {
            runCatching { sourceFile.delete() }
        }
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
