package com.example.core.components

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.example.domain.model.MessageAttachment
import java.io.File

/**
 * Records a short AAC/M4A voice note in the app cache. The caller owns the
 * RECORD_AUDIO permission flow and must call cancel() when the screen closes.
 */
class MadarVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun start() {
        check(recorder == null) { "التسجيل الصوتي يعمل بالفعل." }
        val file = File(context.cacheDir, "madar_voice_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setAudioEncodingBitRate(96_000)
            mediaRecorder.setMaxDuration(120_000)
            mediaRecorder.setMaxFileSize(MessageAttachment.MAX_BYTES.toLong())
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            outputFile = file
        } catch (error: Throwable) {
            runCatching { mediaRecorder.reset() }
            runCatching { mediaRecorder.release() }
            file.delete()
            throw error
        }
    }

    fun stop(): MessageAttachment? {
        val activeRecorder = recorder ?: return null
        val file = outputFile
        recorder = null
        outputFile = null
        return try {
            activeRecorder.stop()
            file?.takeIf { it.exists() && it.length() > 0L && it.length() <= MessageAttachment.MAX_BYTES }
                ?.let { recorded ->
                    val bytes = recorded.readBytes()
                    MessageAttachment(
                        fileName = recorded.name,
                        mimeType = "audio/mp4",
                        byteSize = bytes.size,
                        content = bytes,
                    ).takeIf { it.isAllowed() }
                }
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
            file?.delete()
        }
    }

    fun cancel() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        file?.delete()
    }
}
