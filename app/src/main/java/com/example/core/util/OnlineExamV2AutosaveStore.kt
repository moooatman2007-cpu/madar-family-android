package com.example.core.util

import android.content.Context
import android.os.SystemClock
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.QuestionAnswerDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant

/**
 * Full per-attempt autosave state persisted in app-private SharedPreferences.
 *
 * Uses a **server-authoritative monotonic clock**:
 * - When the server returns `expires_at` (and optionally `server_now`), we record
 *   [serverRemainingAtAnchorMs] = max(0, expiresAt - serverNow) and anchor it to
 *   [monotonicAnchorElapsedMs] = `SystemClock.elapsedRealtime()`.
 * - Remaining time is computed from monotonic elapsed delta — changing the device wall clock
 *   cannot extend exam time.
 * - Local essay images are NEVER deleted until [submissionConfirmed] is true.
 */
@Serializable
data class PersistedExamSessionV2(
    val studentId: String,
    val targetId: String,
    val assessmentId: String,
    val attemptId: String,
    val idempotencyKey: String,
    val serverStartedAtIso: String? = null,
    val serverExpiresAtIso: String? = null,
    val serverRemainingAtAnchorMs: Long? = null,
    val monotonicAnchorElapsedMs: Long = 0L,
    val currentQuestionIndex: Int = 0,
    val answersByQuestionId: Map<String, QuestionAnswerDraft> = emptyMap(),
    val pendingServerSync: Boolean = false,
    val timedOut: Boolean = false,
    val autoSubmitTriggered: Boolean = false,
    val submissionConfirmed: Boolean = false,
    val lastSavedAtMillis: Long = 0L,
) {
    fun hasAnySavedAnswers(): Boolean = answersByQuestionId.values.any { it.hasAnswer() }

    /**
     * Computes remaining seconds using the monotonic anchor when available so wall-clock jumps
     * cannot extend exam time. Returns null if the assessment has no time limit or deadline.
     */
    fun computeRemainingSeconds(
        currentElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        currentWallClockMs: Long = System.currentTimeMillis(),
    ): Int? {
        val anchorRem = serverRemainingAtAnchorMs
        if (anchorRem != null) {
            if (anchorRem <= 0L) return 0
            if (monotonicAnchorElapsedMs > 0L) {
                val elapsed = (currentElapsedRealtimeMs - monotonicAnchorElapsedMs).coerceAtLeast(0L)
                return ((anchorRem - elapsed) / 1000L).coerceAtLeast(0L).toInt()
            }
        }
        val expiresMs = serverExpiresAtIso?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: return null
        return ((expiresMs - currentWallClockMs) / 1000L).coerceAtLeast(0L).toInt()
    }
}

object OnlineExamV2AutosaveStore {

    private const val PREFS_NAME = "madar_exam_v2_autosave"
    private const val ESSAY_ROOT_DIR = "exam_answers"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun sanitize(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    private fun keyFor(studentId: String, targetId: String): String =
        "v2_session_${sanitize(studentId)}_${sanitize(targetId)}"

    /**
     * App-private directory strictly scoped to `(studentId, attemptId, questionId)`.
     * Never uses shared storage or public URLs.
     */
    fun essayPagesDir(
        context: Context,
        studentId: String,
        attemptId: String,
        questionId: String,
    ): File = File(
        context.filesDir,
        "$ESSAY_ROOT_DIR/${sanitize(studentId)}/${sanitize(attemptId)}/${sanitize(questionId)}",
    ).apply { if (!exists()) mkdirs() }

    /**
     * Creates a server-authoritative monotonic timer anchor from server timestamps.
     * Falls back cleanly to `timeLimitMinutes` only when the server returned no `expires_at`.
     */
    fun computeServerRemainingAtAnchorMs(
        serverExpiresAtIso: String?,
        serverNowIso: String?,
        serverStartedAtIso: String?,
        timeLimitMinutes: Int?,
        fallbackWallClockMs: Long = System.currentTimeMillis(),
    ): Long? {
        val serverNowMs = serverNowIso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: fallbackWallClockMs
        val expiresMs = serverExpiresAtIso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        if (expiresMs != null) {
            return (expiresMs - serverNowMs).coerceAtLeast(0L)
        }
        val limit = timeLimitMinutes?.takeIf { it > 0 } ?: return null
        val startedMs = serverStartedAtIso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: serverNowMs
        return ((startedMs + limit * 60_000L) - serverNowMs).coerceAtLeast(0L)
    }

    fun save(context: Context, session: PersistedExamSessionV2) {
        if (session.studentId.isBlank() || session.targetId.isBlank()) return
        val payload = json.encodeToString(session.copy(lastSavedAtMillis = System.currentTimeMillis()))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(keyFor(session.studentId, session.targetId), payload)
            .apply()
    }

    fun load(
        context: Context,
        studentId: String,
        targetId: String,
    ): PersistedExamSessionV2? {
        if (studentId.isBlank() || targetId.isBlank()) return null
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(keyFor(studentId, targetId), null) ?: return null
        return runCatching { json.decodeFromString<PersistedExamSessionV2>(raw) }.getOrNull()
    }

    /**
     * Marks a session as confirmed submitted by the server and removes its persisted draft
     * and local essay photos.
     *
     * Safety rule: refuses to delete photos unless [serverConfirmedReceipt] is explicitly `true`.
     */
    fun clearAfterServerConfirmation(
        context: Context,
        studentId: String,
        targetId: String,
        attemptId: String,
        serverConfirmedReceipt: Boolean,
    ) {
        if (!serverConfirmedReceipt) return
        val existing = load(context, studentId, targetId)
        if (existing != null && existing.attemptId == attemptId) {
            existing.answersByQuestionId.values
                .flatMap(QuestionAnswerDraft::essayPages)
                .forEach { page ->
                    runCatching { File(page.localPath).delete() }
                }
        }
        val attemptDir = File(context.filesDir, "$ESSAY_ROOT_DIR/${sanitize(studentId)}/${sanitize(attemptId)}")
        if (attemptDir.exists()) {
            runCatching { attemptDir.deleteRecursively() }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(keyFor(studentId, targetId))
            .apply()
    }

    /** Updates answer draft strictly for [questionId] without affecting any other question. */
    fun updateQuestionDraft(
        session: PersistedExamSessionV2,
        questionId: String,
        transform: (QuestionAnswerDraft) -> QuestionAnswerDraft,
    ): PersistedExamSessionV2 {
        val current = session.answersByQuestionId[questionId] ?: QuestionAnswerDraft(questionId = questionId)
        val updated = transform(current).copy(questionId = questionId)
        val nextMap = session.answersByQuestionId.toMutableMap().apply { put(questionId, updated) }
        return session.copy(
            answersByQuestionId = nextMap,
            pendingServerSync = true,
        )
    }

    /** Moves an essay page strictly within [questionId]'s own ordered list. */
    fun reorderEssayPage(
        pages: List<EssayAnswerPage>,
        fromIndex: Int,
        toIndex: Int,
    ): List<EssayAnswerPage> {
        if (fromIndex == toIndex || fromIndex !in pages.indices || toIndex !in pages.indices) {
            return pages
        }
        val mutable = pages.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable.mapIndexed { idx, page -> page.copy(pageOrder = idx + 1) }
    }

    /** Removes a page strictly within [questionId] and re-indexes remaining pages. */
    fun removeEssayPage(
        pages: List<EssayAnswerPage>,
        pageId: String,
    ): Pair<List<EssayAnswerPage>, EssayAnswerPage?> {
        val removed = pages.firstOrNull { it.pageId == pageId }
        val remaining = pages.filterNot { it.pageId == pageId }
            .mapIndexed { idx, page -> page.copy(pageOrder = idx + 1) }
        return remaining to removed
    }
}
