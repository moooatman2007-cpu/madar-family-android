package com.example.core.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.core.util.OnlineAttemptPersistence
import com.example.domain.model.OnlineRecitationValidation
import java.io.File
import java.util.Locale

data class RecordedAudioMetadata(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long,
    val durationSeconds: Int,
)

/**
 * Professional recitation voice recorder using Android MediaRecorder.
 *
 * - Records AAC inside MPEG-4 (.m4a) container.
 * - Compatible with API 24–36 (uses MediaRecorder(context) on API 31+).
 * - Enforces 15-minute max duration and 25 MiB max file size.
 * - Supports pause() and resume() (API 24+).
 * - Saves directly into app-private filesDir/pending_recitations so temporary failures
 *   before upload never discard the student's recording.
 * - Always releases MediaRecorder safely on stop/cancel/error.
 */
class RecitationMediaRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var isPausedState: Boolean = false
    private var onLimitReachedCallback: (() -> Unit)? = null

    val isRecording: Boolean get() = recorder != null && !isPausedState
    val isPaused: Boolean get() = recorder != null && isPausedState
    val currentFile: File? get() = outputFile

    fun start(
        studentId: String,
        targetId: String,
        onLimitReached: () -> Unit = {},
    ): File {
        check(recorder == null) { "التسجيل الصوتي يعمل بالفعل." }
        val file = OnlineAttemptPersistence.newPendingRecordingFile(context, studentId, targetId)
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        onLimitReachedCallback = onLimitReached
        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            // 22.05 kHz / 64 kbps mono AAC: clear voice quality and ~7.2 MB for a full 15-min recitation.
            mediaRecorder.setAudioChannels(1)
            mediaRecorder.setAudioSamplingRate(22_050)
            mediaRecorder.setAudioEncodingBitRate(64_000)
            mediaRecorder.setMaxDuration(OnlineRecitationValidation.MAX_DURATION_MILLIS.toInt())
            mediaRecorder.setMaxFileSize(OnlineRecitationValidation.MAX_FILE_BYTES.toLong())
            mediaRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED ||
                    what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED
                ) {
                    onLimitReachedCallback?.invoke()
                }
            }
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            outputFile = file
            isPausedState = false
            return file
        } catch (error: Throwable) {
            runCatching { mediaRecorder.reset() }
            runCatching { mediaRecorder.release() }
            runCatching { file.delete() }
            recorder = null
            outputFile = null
            isPausedState = false
            onLimitReachedCallback = null
            throw error
        }
    }

    fun pause() {
        val active = recorder ?: return
        if (isPausedState) return
        active.pause()
        isPausedState = true
    }

    fun resume() {
        val active = recorder ?: return
        if (!isPausedState) return
        active.resume()
        isPausedState = false
    }

    /** Normalized microphone amplitude in [0f, 1f] for waveform rendering. */
    fun readNormalizedAmplitude(): Float {
        val active = recorder ?: return 0f
        if (isPausedState) return 0f
        return runCatching {
            val raw = active.maxAmplitude.coerceIn(0, 32_767)
            (raw / 22_000f).coerceIn(0.06f, 1f)
        }.getOrDefault(0.06f)
    }

    /**
     * Stops recording and keeps the private .m4a file intact for preview & upload.
     * Returns metadata on success or null if the recording was too short/corrupt.
     */
    fun stopAndKeepFile(fallbackDurationSeconds: Int): RecordedAudioMetadata? {
        val active = recorder ?: return null
        val file = outputFile
        recorder = null
        outputFile = null
        isPausedState = false
        onLimitReachedCallback = null
        return try {
            runCatching { active.stop() }
            val saved = file?.takeIf { it.exists() && it.length() > 0L } ?: return null
            val detectedDuration = readAudioDurationSeconds(saved).takeIf { it > 0 } ?: fallbackDurationSeconds
            RecordedAudioMetadata(
                file = saved,
                fileName = OnlineRecitationValidation.RECORDING_FILE_NAME,
                mimeType = OnlineRecitationValidation.RECORDING_MIME_TYPE,
                byteSize = saved.length(),
                durationSeconds = detectedDuration.coerceAtLeast(1),
            )
        } finally {
            runCatching { active.reset() }
            runCatching { active.release() }
        }
    }

    /** Safely stops & releases resources, optionally deleting the uncommitted file. */
    fun release(deleteFile: Boolean = false) {
        val active = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        isPausedState = false
        onLimitReachedCallback = null
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
        if (deleteFile) {
            runCatching { file?.delete() }
        }
    }
}

/**
 * Lightweight local audio preview player for reviewing a recitation recording before upload.
 */
class RecitationAudioPlayer {
    private var player: MediaPlayer? = null
    private var preparedPath: String? = null

    val isPlaying: Boolean
        get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    val currentPositionMillis: Int
        get() = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)

    val durationMillis: Int
        get() = runCatching { player?.duration ?: 0 }.getOrDefault(0)

    fun togglePlay(
        file: File,
        onPrepared: (durationMillis: Int) -> Unit = {},
        onCompletion: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        if (!file.exists()) {
            onError("ملف التسجيل غير موجود على الجهاز.")
            return
        }
        val active = player
        if (active != null && preparedPath == file.absolutePath) {
            if (active.isPlaying) {
                runCatching { active.pause() }
            } else {
                runCatching { active.start() }.onFailure {
                    onError("تعذر تشغيل التسجيل الصوتي.")
                }
            }
            return
        }
        release()
        val mp = MediaPlayer()
        try {
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener { onCompletion() }
            mp.setOnErrorListener { _, _, _ ->
                onError("تعذر تشغيل هذا الملف الصوتي.")
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            preparedPath = file.absolutePath
            onPrepared(mp.duration)
        } catch (_: Throwable) {
            runCatching { mp.reset() }
            runCatching { mp.release() }
            player = null
            preparedPath = null
            onError("تعذر فتح الملف الصوتي للمعاينة.")
        }
    }

    fun pause() {
        runCatching {
            if (player?.isPlaying == true) player?.pause()
        }
    }

    fun seekTo(positionMillis: Int) {
        runCatching {
            player?.seekTo(positionMillis.coerceAtLeast(0))
        }
    }

    fun release() {
        val active = player
        player = null
        preparedPath = null
        if (active != null) {
            runCatching { if (active.isPlaying) active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
    }
}

fun readAudioDurationSeconds(file: File): Int {
    if (!file.exists()) return 0
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val rawMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        ((rawMs + 500L) / 1000L).toInt().coerceAtLeast(0)
    } catch (_: Throwable) {
        0
    } finally {
        runCatching { retriever.release() }
    }
}

fun formatDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatFileSizeReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 ك.ب"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f ك.ب", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f م.ب", mb)
}
