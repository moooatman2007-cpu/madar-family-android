package com.example.core.util

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.data.EncryptedSessionReadOutcome
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.ExamTimerState
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.QuestionAnswerDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

sealed interface ExamSessionLoadResult {
    data object Missing : ExamSessionLoadResult
    data class Loaded(
        val session: PersistedExamSessionV2,
        val migratedFromLegacy: Boolean = false,
    ) : ExamSessionLoadResult
    data class Corrupted(
        val errorCode: String,
        val legacyPreserved: Boolean,
        val canRecoverFromServer: Boolean = true,
    ) : ExamSessionLoadResult
}

/**
 * Full per-attempt V2 exam state encrypted at rest via Android Keystore AES-256-GCM.
 *
 * Security & reliability invariants:
 * - Persists the **frozen `questions` snapshot** returned by `start_student_online_assessment_v2`
 *   so teacher edits/reorders/deletions mid-attempt never alter the student's active attempt.
 * - Uses a **reboot-safe server-authoritative monotonic clock** anchored by `(bootCount, elapsedRealtime)`:
 *   - Same boot (`bootCount` matches and `currentElapsed >= anchor`): monotonic delta is used; device
 *     wall-clock or timezone jumps CANNOT extend or corrupt exam time.
 *   - Different boot / reboot / monotonic clock reset / missing anchor: returns
 *     [ExamTimerState.NeedsServerResync] — NEVER trusts old remaining time or device wall clock!
 * - Encrypted essay photos are NEVER deleted until [serverConfirmedReceipt] is `true`.
 * - Never logs student answers, MCQ selections, essay metadata, or paths.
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
    val serverNowIso: String? = null,
    val serverRemainingAtAnchorMs: Long? = null,
    val monotonicAnchorElapsedMs: Long = 0L,
    val bootCount: Int = -1,
    val needsServerTimeSync: Boolean = false,
    val frozenQuestions: List<OnlineQuestionV2> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val answersByQuestionId: Map<String, QuestionAnswerDraft> = emptyMap(),
    val pendingServerSync: Boolean = false,
    val syncStatus: String = SYNC_IDLE,
    val lastErrorCode: String? = null,
    val submissionReason: String? = null,
    val timedOut: Boolean = false,
    val autoSubmitTriggered: Boolean = false,
    val submissionConfirmed: Boolean = false,
    val pendingExplicitExitRequestKey: String? = null,
    val pendingExplicitExitExpectedCount: Int? = null,
    val pendingExplicitReturnRequestKey: String? = null,
    val serverExplicitExitCount: Int = 0,
    val serverReturnRecorded: Boolean = false,
    val serverLifecycleStatus: String? = null,
    val serverLifecycleFetched: Boolean = false,
    val lastSavedAtMillis: Long = 0L,
) {
    fun hasAnySavedAnswers(): Boolean = answersByQuestionId.values.any { it.hasAnswer() }

    /**
     * Evaluates timer trustworthiness and remaining time without ever trusting the device wall
     * clock when a reboot or monotonic reset has occurred.
     */
    fun computeTimerState(
        currentElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        currentBootCount: Int = bootCount,
    ): ExamTimerState {
        if (needsServerTimeSync) {
            return ExamTimerState.NeedsServerResync("SESSION_FLAGGED_FOR_RESYNC")
        }
        val anchorRem = serverRemainingAtAnchorMs
        if (anchorRem == null) {
            return if (serverExpiresAtIso.isNullOrBlank()) {
                ExamTimerState.NoLimit
            } else {
                // Deadline exists, but we have no trusted monotonic server anchor.
                ExamTimerState.NeedsServerResync("MISSING_SERVER_ANCHOR")
            }
        }
        if (anchorRem <= 0L) return ExamTimerState.Expired

        // Reboot detection: boot count changed OR legacy session without bootCount meets real bootCount.
        if (bootCount != currentBootCount && (bootCount >= 0 || currentBootCount >= 0)) {
            return ExamTimerState.NeedsServerResync("DEVICE_REBOOTED")
        }

        if (monotonicAnchorElapsedMs > 0L && currentElapsedRealtimeMs < monotonicAnchorElapsedMs) {
            return ExamTimerState.NeedsServerResync("MONOTONIC_CLOCK_RESET")
        }

        if (monotonicAnchorElapsedMs <= 0L) {
            return ExamTimerState.NeedsServerResync("MISSING_MONOTONIC_ANCHOR")
        }

        val elapsed = (currentElapsedRealtimeMs - monotonicAnchorElapsedMs).coerceAtLeast(0L)
        val remainingMs = anchorRem - elapsed
        return if (remainingMs <= 0L) {
            ExamTimerState.Expired
        } else {
            ExamTimerState.Active((remainingMs / 1000L).toInt())
        }
    }

    /**
     * Compatibility convenience returning remaining seconds for same-boot active timers, `0` when
     * expired, and `null` when unlimited OR requiring server resync.
     * Callers enforcing UI locks MUST inspect [computeTimerState] directly.
     */
    fun computeRemainingSeconds(
        currentElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        @Suppress("UNUSED_PARAMETER") currentWallClockMs: Long = System.currentTimeMillis(),
        currentBootCount: Int = bootCount,
    ): Int? = when (val st = computeTimerState(currentElapsedRealtimeMs, currentBootCount)) {
        is ExamTimerState.Active -> st.remainingSeconds
        ExamTimerState.Expired -> 0
        ExamTimerState.NoLimit,
        is ExamTimerState.NeedsServerResync -> null
    }

    companion object {
        const val SYNC_IDLE = "IDLE"
        const val SYNC_SAVED_LOCAL = "SAVED_LOCAL"
        const val SYNC_QUEUED_OUTBOX = "QUEUED_OUTBOX"
        const val SYNC_UPLOADING = "UPLOADING"
        const val SYNC_CONFIRMED = "CONFIRMED"
        const val SYNC_FAILED_PERMANENT = "FAILED_PERMANENT"
    }
}

object OnlineExamV2AutosaveStore {

    private const val PREFS_NAME = "madar_exam_v2_autosave"
    private const val ESSAY_ROOT_DIR = "exam_answers_v2"
    private const val LEGACY_ESSAY_ROOT_DIR = "exam_answers"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun sanitize(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    private fun legacyKeyFor(studentId: String, targetId: String): String =
        "v2_session_${sanitize(studentId)}_${sanitize(targetId)}"

    private fun encryptedKeyFor(studentId: String, targetId: String): String =
        "enc_v2_session_${sanitize(studentId)}_${sanitize(targetId)}"

    /**
     * Reads Android's monotonic boot epoch counter (`Settings.Global.BOOT_COUNT`).
     * Returns `-1` if unavailable (e.g., older ROMs or JVM unit tests).
     */
    fun readBootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    /**
     * App-private non-backed-up directory strictly scoped to `(studentId, attemptId, questionId)`.
     * Stores encrypted `.enc` essay answer images only.
     */
    fun essayPagesDir(
        context: Context,
        studentId: String,
        attemptId: String,
        questionId: String,
    ): File = File(
        context.noBackupFilesDir,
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
        val serverNowMs = MadarDateTimeFormatter.parseInstantEpochMillis(serverNowIso)
            ?: fallbackWallClockMs
        val expiresMs = MadarDateTimeFormatter.parseInstantEpochMillis(serverExpiresAtIso)
        if (expiresMs != null) {
            return (expiresMs - serverNowMs).coerceAtLeast(0L)
        }
        val limit = timeLimitMinutes?.takeIf { it > 0 } ?: return null
        val startedMs = MadarDateTimeFormatter.parseInstantEpochMillis(serverStartedAtIso)
            ?: serverNowMs
        return ((startedMs + limit * 60_000L) - serverNowMs).coerceAtLeast(0L)
    }

    /**
     * Encrypts and persists the full session (answers, frozen questions, essay metadata, timer anchor,
     * outbox status, idempotency key) using Android Keystore AES-256-GCM.
     */
    fun save(context: Context, session: PersistedExamSessionV2): Result<Unit> {
        if (session.studentId.isBlank() || session.targetId.isBlank()) {
            return Result.failure(IllegalArgumentException("SESSION_SCOPE_MISSING"))
        }
        val toPersist = session.copy(lastSavedAtMillis = System.currentTimeMillis())
        val payload = json.encodeToString(toPersist)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ExamV2PhotoStorageBridge.saveEncryptedSession(
            prefs = prefs,
            encKey = encryptedKeyFor(session.studentId, session.targetId),
            plainJson = payload,
        )
    }

    /**
     * Loads an encrypted session or performs the restart-safe 7-step migration from legacy
     * plaintext storage. NEVER treats corrupt/unreadable sessions as empty.
     */
    fun loadSessionResult(
        context: Context,
        studentId: String,
        targetId: String,
    ): ExamSessionLoadResult {
        if (studentId.isBlank() || targetId.isBlank()) return ExamSessionLoadResult.Missing
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val outcome = ExamV2PhotoStorageBridge.loadOrMigrateSession(
            prefs = prefs,
            encKey = encryptedKeyFor(studentId, targetId),
            legacyKey = legacyKeyFor(studentId, targetId),
            validator = { candidateJson ->
                runCatching {
                    val decoded = json.decodeFromString<PersistedExamSessionV2>(candidateJson)
                    decoded.studentId == studentId && decoded.targetId == targetId
                }.getOrDefault(false)
            },
        )
        return when (outcome) {
            EncryptedSessionReadOutcome.Missing -> ExamSessionLoadResult.Missing
            is EncryptedSessionReadOutcome.Corrupted -> ExamSessionLoadResult.Corrupted(
                errorCode = outcome.errorCode,
                legacyPreserved = outcome.legacyPreserved,
                canRecoverFromServer = outcome.canRecoverFromServer,
            )
            is EncryptedSessionReadOutcome.Loaded -> {
                runCatching {
                    json.decodeFromString<PersistedExamSessionV2>(outcome.json)
                }.fold(
                    onSuccess = { session ->
                        ExamSessionLoadResult.Loaded(
                            session = session,
                            migratedFromLegacy = outcome.migratedFromLegacy,
                        )
                    },
                    onFailure = {
                        ExamSessionLoadResult.Corrupted(
                            errorCode = "SESSION_JSON_DECODE_FAILED",
                            legacyPreserved = prefs.contains(legacyKeyFor(studentId, targetId)),
                        )
                    },
                )
            }
        }
    }

    fun load(
        context: Context,
        studentId: String,
        targetId: String,
    ): PersistedExamSessionV2? =
        (loadSessionResult(context, studentId, targetId) as? ExamSessionLoadResult.Loaded)?.session

    /**
     * Marks a session as confirmed submitted by the server and removes its encrypted draft
     * and encrypted essay photos.
     *
     * Safety rule: refuses to delete anything unless [serverConfirmedReceipt] is explicitly `true`.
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
                    ExamV2PhotoStorageBridge.deleteSingleEncryptedPage(page.localPath)
                }
        }
        ExamV2PhotoStorageBridge.deleteAttemptPhotosIfConfirmed(
            context = context,
            studentId = studentId,
            attemptId = attemptId,
            serverConfirmedReceipt = true,
        )
        val legacyAttemptDir = File(
            context.filesDir,
            "$LEGACY_ESSAY_ROOT_DIR/${sanitize(studentId)}/${sanitize(attemptId)}",
        )
        if (legacyAttemptDir.exists()) {
            runCatching { legacyAttemptDir.deleteRecursively() }
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ExamV2PhotoStorageBridge.removeConfirmedSession(
            prefs = prefs,
            encKey = encryptedKeyFor(studentId, targetId),
            legacyKey = legacyKeyFor(studentId, targetId),
        )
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
            syncStatus = PersistedExamSessionV2.SYNC_SAVED_LOCAL,
        )
    }

    /**
     * Appends or updates an essay page immediately inside [questionId]'s list without duplicating
     * an already-recorded [EssayAnswerPage.pageId].
     */
    fun upsertEssayPageImmediately(
        session: PersistedExamSessionV2,
        questionId: String,
        page: EssayAnswerPage,
    ): PersistedExamSessionV2 = updateQuestionDraft(session, questionId) { draft ->
        val withoutExisting = draft.essayPages.filterNot { it.pageId == page.pageId }
        val next = (withoutExisting + page.copy(questionId = questionId))
            .mapIndexed { idx, p -> p.copy(questionId = questionId, pageOrder = idx + 1) }
        draft.copy(essayPages = next)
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
