package com.example.core.util

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class PersistedRecitationDraft(
    val idempotencyKey: String,
    val attemptId: String? = null,
    val storagePrefix: String? = null,
    val localAudioPath: String? = null,
    val originalFileName: String? = null,
    val mimeType: String? = null,
    val durationSeconds: Int = 0,
    val studentNote: String = "",
)

data class PersistedExamDraft(
    val idempotencyKey: String,
    val attemptId: String? = null,
    val startedAtMillis: Long = 0L,
    val expiresAtMillis: Long? = null,
)

/**
 * Persists deterministic idempotency keys, server-issued attempt identifiers, and local
 * pending recitation audio references across app restarts and process death.
 *
 * All data stays strictly inside the app's private storage scoped to (studentId, targetId).
 * Local recordings are NEVER deleted until the server explicitly confirms submission.
 */
object OnlineAttemptPersistence {

    private const val PREFS_NAME = "madar_online_attempts_v1"
    private const val PENDING_AUDIO_DIR = "pending_recitations"

    private fun scopeKey(kind: String, studentId: String, targetId: String): String =
        "${kind}_${sanitize(studentId)}_${sanitize(targetId)}"

    private fun sanitize(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    fun pendingAudioDirectory(context: Context): File =
        File(context.filesDir, PENDING_AUDIO_DIR).apply { if (!exists()) mkdirs() }

    fun newPendingRecordingFile(context: Context, studentId: String, targetId: String): File =
        File(
            pendingAudioDirectory(context),
            "rec_${sanitize(studentId)}_${sanitize(targetId)}_${System.currentTimeMillis()}.m4a",
        )

    fun getOrCreateExamIdempotencyKey(
        context: Context,
        studentId: String,
        targetId: String,
        attemptSequence: Int,
    ): String {
        val key = scopeKey("exam_idem_seq${attemptSequence}", studentId, targetId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(key, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(key, created).apply()
        return created
    }

    fun saveExamDraft(
        context: Context,
        studentId: String,
        targetId: String,
        draft: PersistedExamDraft,
    ) {
        val prefix = scopeKey("exam", studentId, targetId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("${prefix}_idem", draft.idempotencyKey)
            .putString("${prefix}_attempt", draft.attemptId)
            .putLong("${prefix}_started", draft.startedAtMillis)
            .apply {
                if (draft.expiresAtMillis != null) putLong("${prefix}_expires", draft.expiresAtMillis)
                else remove("${prefix}_expires")
            }
            .apply()
    }

    fun loadExamDraft(context: Context, studentId: String, targetId: String): PersistedExamDraft? {
        val prefix = scopeKey("exam", studentId, targetId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idem = prefs.getString("${prefix}_idem", null) ?: return null
        return PersistedExamDraft(
            idempotencyKey = idem,
            attemptId = prefs.getString("${prefix}_attempt", null)?.takeIf { it.isNotBlank() },
            startedAtMillis = prefs.getLong("${prefix}_started", 0L),
            expiresAtMillis = if (prefs.contains("${prefix}_expires")) prefs.getLong("${prefix}_expires", 0L) else null,
        )
    }

    fun clearExamDraft(context: Context, studentId: String, targetId: String) {
        val prefix = scopeKey("exam", studentId, targetId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("${prefix}_idem")
            .remove("${prefix}_attempt")
            .remove("${prefix}_started")
            .remove("${prefix}_expires")
            .apply()
    }

    fun getOrCreateRecitationIdempotencyKey(
        context: Context,
        studentId: String,
        targetId: String,
        attemptsCount: Int,
    ): String {
        val key = scopeKey("rec_idem_att${attemptsCount}", studentId, targetId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(key, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(key, created).apply()
        return created
    }

    fun saveRecitationDraft(
        context: Context,
        studentId: String,
        targetId: String,
        draft: PersistedRecitationDraft,
    ) {
        val prefix = scopeKey("rec", studentId, targetId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("${prefix}_idem", draft.idempotencyKey)
            .putString("${prefix}_attempt", draft.attemptId)
            .putString("${prefix}_storage", draft.storagePrefix)
            .putString("${prefix}_audio", draft.localAudioPath)
            .putString("${prefix}_fname", draft.originalFileName)
            .putString("${prefix}_mime", draft.mimeType)
            .putInt("${prefix}_dur", draft.durationSeconds)
            .putString("${prefix}_note", draft.studentNote)
            .apply()
    }

    fun loadRecitationDraft(
        context: Context,
        studentId: String,
        targetId: String,
    ): PersistedRecitationDraft? {
        val prefix = scopeKey("rec", studentId, targetId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idem = prefs.getString("${prefix}_idem", null) ?: return null
        val path = prefs.getString("${prefix}_audio", null)?.takeIf { File(it).exists() }
        return PersistedRecitationDraft(
            idempotencyKey = idem,
            attemptId = prefs.getString("${prefix}_attempt", null)?.takeIf { it.isNotBlank() },
            storagePrefix = prefs.getString("${prefix}_storage", null)?.takeIf { it.isNotBlank() },
            localAudioPath = path,
            originalFileName = prefs.getString("${prefix}_fname", null)?.takeIf { it.isNotBlank() },
            mimeType = prefs.getString("${prefix}_mime", null)?.takeIf { it.isNotBlank() },
            durationSeconds = prefs.getInt("${prefix}_dur", 0),
            studentNote = prefs.getString("${prefix}_note", "").orEmpty(),
        )
    }

    /**
     * Call ONLY after the server RPC confirms submission succeeded (or when the user
     * explicitly chooses to discard a local recording before submission).
     */
    fun clearRecitationDraft(
        context: Context,
        studentId: String,
        targetId: String,
        deleteLocalAudio: Boolean,
    ) {
        val existing = loadRecitationDraft(context, studentId, targetId)
        if (deleteLocalAudio && !existing?.localAudioPath.isNullOrBlank()) {
            runCatching { File(existing!!.localAudioPath!!).delete() }
        }
        val prefix = scopeKey("rec", studentId, targetId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("${prefix}_idem")
            .remove("${prefix}_attempt")
            .remove("${prefix}_storage")
            .remove("${prefix}_audio")
            .remove("${prefix}_fname")
            .remove("${prefix}_mime")
            .remove("${prefix}_dur")
            .remove("${prefix}_note")
            .apply()
    }

    fun clearIdempotencyKeyForRecitation(
        context: Context,
        studentId: String,
        targetId: String,
        attemptsCount: Int,
    ) {
        val key = scopeKey("rec_idem_att${attemptsCount}", studentId, targetId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(key)
            .apply()
    }

    fun clearAllForStudent(context: Context, studentId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val marker = "_${sanitize(studentId)}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.contains(marker) }.forEach(editor::remove)
        editor.apply()
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16_384)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }
}
