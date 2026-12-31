package com.example.presentation.screens.student

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import coil.compose.AsyncImage
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.data.MadarNetworkMonitor
import com.example.data.assessment.EssayManifestRecoveryFailure
import com.example.data.assessment.EssayPageManifestRecoveryCoordinator
import com.example.core.audio.formatDurationMmSs
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.ExamSessionLoadResult
import com.example.core.util.ExamTimerNotice
import com.example.core.util.ExamTimerNoticeResolver
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.ExamSubmitReason
import com.example.domain.model.ExamTimerState
import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentAttemptSnapshotV2
import com.example.domain.model.OnlineAssessmentAttemptLifecycleStateV1
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.hasCompleteStudentPrompt
import com.example.domain.model.prepareAnswerForSubmission
import com.example.domain.model.QuestionAnswerDraft
import com.example.domain.model.ScreenUiState
import com.example.domain.model.toV2Model
import com.example.presentation.state.StudentDashboardUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.util.UUID

/**
 * Single-question distraction-free mobile exam session screen (MADAR V2).
 *
 * Key guarantees:
 * - Shows ONE question at a time (no long vertical list of all questions).
 * - Immediate per-question local autosave across lock, rotation, process death & offline.
 * - Server-authoritative monotonic countdown anchored on `elapsedRealtime()`.
 * - In-app CameraX capture strictly tied to the active ESSAY `question_id`.
 * - Local essay images are NEVER deleted until server confirms receipt.
 * - On timeout: freezes editing, auto-submits ONCE with the same `attempt_id`, preserves local
 *   data and shows `"بانتظار تأكيد الخادم"` if offline or unconfirmed.
 * - Quiet Notification Focus Mode (`OnlineExamFocusController`, no DND permission).
 */
@Composable
fun StudentOnlineExamSessionScreen(
    targetId: String,
    uiState: StudentDashboardUiState,
    onSubmitAnswer: (OnlineAssessment, List<MessageAttachment>) -> Unit,
    onDismissNotice: () -> Unit,
    onExitSession: () -> Unit,
    onGetAttemptLifecycleStateV1: (
        attemptId: String,
        onLoaded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) -> Unit = { _, callback ->
        callback(Result.failure(IllegalStateException("حالة المحاولة غير متاحة.")))
    },
    onRecordExplicitExitV1: (
        attemptId: String,
        exitRequestKey: String,
        expectedExitCount: Int,
        onRecorded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) -> Unit = { _, _, _, callback ->
        callback(Result.failure(IllegalStateException("تسجيل المغادرة غير متاح.")))
    },
    onRecordExplicitReturnV1: (
        attemptId: String,
        returnRequestKey: String,
        expectedExitCount: Int,
        onRecorded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) -> Unit = { _, _, _, callback ->
        callback(Result.failure(IllegalStateException("تسجيل العودة غير متاح.")))
    },
    onOpenResult: (attemptId: String) -> Unit = {},
    onPersistSessionV2: ((PersistedExamSessionV2, (Result<Unit>) -> Unit) -> Unit)? = null,
    onClearSessionV2: ((studentId: String, targetId: String, attemptId: String) -> Unit)? = null,
    onSyncDraftV2: (attemptId: String, currentQuestionIndex: Int, answers: List<QuestionAnswerDraft>) -> Unit = { _, _, _ -> },
    onSubmitExamV2: (
        assessment: OnlineAssessmentV2,
        attemptId: String,
        idempotencyKey: String,
        reason: ExamSubmitReason,
        answers: List<QuestionAnswerDraft>,
        essayPages: List<EssayAnswerPage>,
        onServerConfirmed: (String) -> Unit,
        onPendingConfirmation: () -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onUploadEssayPageV1: suspend (
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ) -> Result<EssayAnswerPage> = { _, _, _ ->
        Result.failure(IllegalStateException("رفع صورة المقال غير متاح."))
    },
    onFinalizeQuestionPageManifestsV1: suspend (
        attemptId: String,
        pages: List<EssayAnswerPage>,
    ) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onQueueEssayPageUploadV2: suspend (
        studentId: String,
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ) -> Result<Unit> = { _, _, _, _ -> Result.success(Unit) },
    onRemoveEssayPageUploadV2: (studentId: String, attemptId: String, pageId: String) -> Unit = { _, _, _ -> },
    onResyncAfterReboot: (
        assessment: OnlineAssessmentV2,
        idempotencyKey: String,
        onResynced: (OnlineAssessmentAttemptSnapshotV2) -> Unit,
        onFailed: (String) -> Unit,
    ) -> Unit = { _, _, _, _ -> },
) {
    val context = LocalContext.current
    val isOnline by MadarNetworkMonitor.isOnline.collectAsState()
    val ext = MadarThemeTokens.colors
    val studentId = uiState.boundStudentId

    val assessmentV2: OnlineAssessmentV2? = remember(uiState.onlineAssessmentsV2, uiState.onlineAssessments, targetId) {
        val v2 = (uiState.onlineAssessmentsV2 as? ScreenUiState.Success)
            ?.data?.firstOrNull { it.targetId == targetId && !it.isDraft }
        v2 ?: (uiState.onlineAssessments as? ScreenUiState.Success)
            ?.data?.firstOrNull { it.targetId == targetId }?.toV2Model()
    }

    val activityLabel = if (assessmentV2?.activityType == OnlineAssessmentActivityType.RECITATION) "التسميع" else "الامتحان"
    val activityReference = if (assessmentV2?.activityType == OnlineAssessmentActivityType.RECITATION) "هذا التسميع" else "هذا الامتحان"
    val currentBootCount = remember(context) { OnlineExamV2AutosaveStore.readBootCount(context) }

    // Restore or initialize durable encrypted session state scoped strictly to (studentId, targetId).
    // NEVER silently treat a corrupted/unreadable encrypted session as empty!
    val initialLoadResult = remember(studentId, targetId, assessmentV2?.assessmentId) {
        if (studentId.isNotBlank()) {
            OnlineExamV2AutosaveStore.loadSessionResult(context, studentId, targetId)
        } else {
            ExamSessionLoadResult.Missing
        }
    }
    val corruptedSessionError = (initialLoadResult as? ExamSessionLoadResult.Corrupted)

    var sessionState by remember(studentId, targetId, assessmentV2?.assessmentId) {
        val existing = (initialLoadResult as? ExamSessionLoadResult.Loaded)?.session
        val resolved = when {
            corruptedSessionError != null -> null
            existing != null -> existing
            assessmentV2 != null -> {
                val legacyDraft = if (studentId.isNotBlank()) {
                    OnlineAttemptPersistence.loadExamDraft(context, studentId, targetId)
                } else null
                val idempotency = legacyDraft?.idempotencyKey
                    ?: if (studentId.isNotBlank()) {
                        OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(
                            context = context,
                            studentId = studentId,
                            targetId = targetId,
                            attemptSequence = assessmentV2.attemptSequence,
                        )
                    } else {
                        UUID.randomUUID().toString()
                    }
                val serverRemainingMs = OnlineExamV2AutosaveStore.computeServerRemainingAtAnchorMs(
                    serverExpiresAtIso = assessmentV2.endsAt,
                    serverNowIso = assessmentV2.serverNowAt,
                    serverStartedAtIso = null,
                    timeLimitMinutes = assessmentV2.timeLimitMinutes,
                )
                PersistedExamSessionV2(
                    studentId = studentId,
                    targetId = targetId,
                    assessmentId = assessmentV2.assessmentId,
                    attemptId = legacyDraft?.attemptId ?: assessmentV2.lastAttemptId.orEmpty(),
                    idempotencyKey = idempotency,
                    serverExpiresAtIso = assessmentV2.endsAt,
                    serverNowIso = assessmentV2.serverNowAt,
                    serverRemainingAtAnchorMs = serverRemainingMs,
                    monotonicAnchorElapsedMs = if (serverRemainingMs != null) SystemClock.elapsedRealtime() else 0L,
                    bootCount = currentBootCount,
                    frozenQuestions = assessmentV2.questions,
                )
            }
            else -> null
        }
        mutableStateOf(resolved)
    }

    // Frozen question snapshot invariant: ALWAYS render the attempt's frozen snapshot when present
    // so mid-attempt teacher edits/reorders/deletions never mutate the active exam.
    val questions = remember(sessionState?.frozenQuestions, assessmentV2?.questions) {
        sessionState?.frozenQuestions?.takeIf { it.isNotEmpty() } ?: assessmentV2?.questions.orEmpty()
    }
    val safeIndex = (sessionState?.currentQuestionIndex ?: 0).coerceIn(0, (questions.size - 1).coerceAtLeast(0))
    val currentQuestion = questions.getOrNull(safeIndex)
    val hasIncompleteQuestionPrompts = remember(questions) {
        questions.any { !it.hasCompleteStudentPrompt() }
    }
    val currentQuestionPromptIncomplete = currentQuestion?.hasCompleteStudentPrompt() == false

    var showNavigatorSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showCameraForQuestionId by remember { mutableStateOf<String?>(null) }
    var previewingPage by remember { mutableStateOf<Pair<EssayAnswerPage, String>?>(null) }
    var pendingServerConfirmationBanner by remember(sessionState?.attemptId, sessionState?.pendingServerSync) {
        mutableStateOf(sessionState?.pendingServerSync == true)
    }
    var submittedConfirmed by remember { mutableStateOf(sessionState?.submissionConfirmed == true) }
    var submitRequestInFlight by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var resyncErrorMessage by remember { mutableStateOf<String?>(null) }
    var isResyncingTime by remember { mutableStateOf(false) }
    var localSaveError by remember(studentId, targetId) { mutableStateOf(false) }
    var manifestFinalizationPending by remember(sessionState?.attemptId) {
        mutableStateOf(
            sessionState?.let { saved ->
                saved.submissionConfirmed &&
                    saved.answersByQuestionId.values.any { it.essayPages.isNotEmpty() }
            } == true,
        )
    }
    var manifestFinalizationInProgress by remember { mutableStateOf(false) }
    var manifestFinalizationMessage by remember { mutableStateOf<String?>(null) }
    var pageQueueWarningMessage by remember(sessionState?.attemptId) { mutableStateOf<String?>(null) }
    var pendingEssayPageSyncInProgress by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var pendingManifestAttemptId by remember(sessionState?.attemptId) {
        mutableStateOf(
            sessionState?.takeIf { saved ->
                saved.submissionConfirmed &&
                    saved.answersByQuestionId.values.any { answer -> answer.essayPages.isNotEmpty() }
            }?.attemptId,
        )
    }
    var pendingManifestPages by remember(sessionState?.attemptId) {
        mutableStateOf(
            sessionState?.takeIf { it.submissionConfirmed }?.answersByQuestionId?.values
                ?.flatMap { it.essayPages }
                ?.sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
                ?: emptyList(),
        )
    }
    var clearLocalAfterManifestFinalization by remember(sessionState?.attemptId) {
        mutableStateOf(
            sessionState?.submissionReason != ExamSubmitReason.AUTO_TIMEOUT.wireValue,
        )
    }
    var manifestFinalizedAttemptId by remember { mutableStateOf<String?>(null) }
    var manifestRecoveryAttempted by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var lastManifestOnlineState by remember { mutableStateOf<Boolean?>(null) }
    val manifestRetryScope = rememberCoroutineScope()
    var lifecycleState by remember(sessionState?.attemptId) {
        mutableStateOf<OnlineAssessmentAttemptLifecycleStateV1?>(null)
    }
    var isLifecycleStateLoading by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var exitRequestInFlight by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var returnRequestInFlight by remember(sessionState?.attemptId) { mutableStateOf(false) }
    var exitErrorMessage by remember(sessionState?.attemptId) { mutableStateOf<String?>(null) }

    // Fetch the authoritative exit count/status before allowing a confirmed leave.
    LaunchedEffect(sessionState?.attemptId, isOnline) {
        val attemptId = sessionState?.attemptId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (isOnline != true) return@LaunchedEffect
        isLifecycleStateLoading = true
        onGetAttemptLifecycleStateV1(attemptId) { result ->
            isLifecycleStateLoading = false
            result.onSuccess { state ->
                lifecycleState = state
                val active = sessionState
                if (active != null && active.attemptId == state.attemptId &&
                    (!active.serverLifecycleFetched ||
                        active.serverLifecycleStatus != state.status ||
                        active.serverExplicitExitCount != state.explicitExitCount ||
                        active.serverReturnRecorded != state.returnRecorded)) {
                    val updated = active.copy(
                        serverExplicitExitCount = state.explicitExitCount,
                        serverReturnRecorded = state.returnRecorded,
                        serverLifecycleStatus = state.status,
                        serverLifecycleFetched = true,
                    )
                    sessionState = updated
                    val persistOnIo = onPersistSessionV2
                    localSaveError = if (persistOnIo != null) {
                        persistOnIo(updated) { saved -> localSaveError = saved.isFailure }
                        false
                    } else {
                        OnlineExamV2AutosaveStore.save(context, updated).isFailure
                    }
                }
            }.onFailure { exitErrorMessage = it.message ?: "تعذر تحميل حالة المحاولة من الخادم." }
        }
    }

    // Publish the new state immediately. The production navigation host injects the
    // ViewModel's serialized IO writer. Standalone previews/tests keep the original local-store
    // behavior so callers without a ViewModel callback never silently lose their draft.
    val persistSession: (PersistedExamSessionV2) -> Unit = { updated ->
        sessionState = updated
        if (studentId.isNotBlank()) {
            val persistOnIo = onPersistSessionV2
            if (persistOnIo != null) {
                persistOnIo(updated) { result ->
                    localSaveError = result.isFailure
                }
            } else {
                localSaveError = OnlineExamV2AutosaveStore.save(context, updated).isFailure
            }
        }
    }

    // Submission must not reach Supabase until the exact frozen payload is durably encrypted
    // on-device. This closes the process-death window between scheduling an IO save and RPC.
    val persistSessionBeforeSubmit: (PersistedExamSessionV2, (Result<Unit>) -> Unit) -> Unit =
        { updated, onComplete ->
            sessionState = updated
            if (studentId.isBlank()) {
                onComplete(Result.success(Unit))
            } else {
                val persistOnIo = onPersistSessionV2
                if (persistOnIo != null) {
                    persistOnIo(updated) { result ->
                        localSaveError = result.isFailure
                        onComplete(result)
                    }
                } else {
                    val result = OnlineExamV2AutosaveStore.save(context, updated)
                    localSaveError = result.isFailure
                    onComplete(result)
                }
            }
        }

    suspend fun persistSessionAndAwait(updated: PersistedExamSessionV2): Result<Unit> {
        sessionState = updated
        if (studentId.isBlank()) return Result.success(Unit)

        val persistOnIo = onPersistSessionV2
        if (persistOnIo != null) {
            return suspendCancellableCoroutine { continuation ->
                persistOnIo(updated) { result ->
                    localSaveError = result.isFailure
                    if (continuation.isActive) continuation.resume(result)
                }
            }
        }

        val result = withContext(Dispatchers.IO) {
            OnlineExamV2AutosaveStore.save(context, updated)
        }
        localSaveError = result.isFailure
        return result
    }

    suspend fun syncPendingEssayPagesBeforeDeadline() {
        val active = sessionState ?: return
        if (isOnline != true || active.attemptId.isBlank() ||
            active.attemptId.startsWith("pending_") || active.submissionConfirmed ||
            submittedConfirmed || pendingEssayPageSyncInProgress
        ) return
        val pendingPages = active.answersByQuestionId.values.flatMap { it.essayPages }
            .filterNot { it.uploadConfirmed && it.isUploaded &&
                !it.uploadedStoragePath.isNullOrBlank() &&
                it.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED
            }
            .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
        if (pendingPages.isEmpty()) {
            pageQueueWarningMessage = null
            return
        }
        pendingEssayPageSyncInProgress = true
        var localReceiptPersistFailed = false
        try {
            for (candidate in pendingPages) {
                if (MadarNetworkMonitor.isOnline.value != true) break
                val current = sessionState ?: break
                if (current.attemptId != active.attemptId || current.submissionConfirmed || submittedConfirmed) break
                val page = current.answersByQuestionId.values.flatMap { it.essayPages }
                    .firstOrNull { it.pageId == candidate.pageId } ?: continue
                if (page.uploadConfirmed && page.isUploaded &&
                    !page.uploadedStoragePath.isNullOrBlank() &&
                    page.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED
                ) continue
                val queued = try {
                    onQueueEssayPageUploadV2(studentId, targetId, active.attemptId, page)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    Result.failure(java.io.IOException("ESSAY_PAGE_QUEUE_FAILED"))
                }
                val upload = try {
                    onUploadEssayPageV1(targetId, active.attemptId, page)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    Result.failure(java.io.IOException("ESSAY_PAGE_RECONNECT_UPLOAD_FAILED"))
                }
                val confirmedPage = upload.getOrNull()
                if (confirmedPage == null ||
                    confirmedPage.pageId != page.pageId ||
                    confirmedPage.questionId != page.questionId ||
                    confirmedPage.pageOrder != page.pageOrder ||
                    !confirmedPage.uploadConfirmed || !confirmedPage.isUploaded ||
                    confirmedPage.uploadedStoragePath.isNullOrBlank() ||
                    confirmedPage.syncState != EssayAnswerPage.SYNC_STATE_CONFIRMED
                ) {
                    pageQueueWarningMessage = "توجد صفحات محفوظة مشفرة تنتظر تأكيد الرفع. سيُعاد المحاولة عند عودة الاتصال؛ لم يُعلن اكتمال التسليم."
                    continue
                }
                val latest = sessionState ?: current
                if (latest.attemptId != active.attemptId || latest.submissionConfirmed) break
                if (latest.answersByQuestionId.values.flatMap { it.essayPages }
                    .none { it.pageId == confirmedPage.pageId }
                ) continue
                val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(
                    latest,
                    confirmedPage.questionId,
                ) { draft ->
                    draft.copy(essayPages = draft.essayPages.map {
                        if (it.pageId == confirmedPage.pageId) confirmedPage else it
                    })
                }
                if (persistSessionAndAwait(updated).isFailure) {
                    localReceiptPersistFailed = true
                }
            }
            val latestSession = sessionState
            val stillPending = latestSession?.takeIf { it.attemptId == active.attemptId }
                ?.answersByQuestionId?.values?.flatMap { it.essayPages }
                ?.any { page ->
                    !page.uploadConfirmed || !page.isUploaded ||
                        page.uploadedStoragePath.isNullOrBlank() ||
                        page.syncState != EssayAnswerPage.SYNC_STATE_CONFIRMED
                } == true
            pageQueueWarningMessage = when {
                localReceiptPersistFailed ->
                    "أكد الخادم رفع صفحة، لكن تعذر حفظ إيصالها المشفر محليًا. الصورة الأصلية محفوظة."
                stillPending ->
                    "توجد صفحات محفوظة مشفرة تنتظر تأكيد الرفع. سيُعاد المحاولة عند عودة الاتصال؛ لم يُعلن اكتمال التسليم."
                else -> null
            }
        } finally {
            pendingEssayPageSyncInProgress = false
        }
    }

    suspend fun finalizeConfirmedSubmissionAndOpenResult(
        confirmedAttemptId: String,
        pages: List<EssayAnswerPage>,
        clearLocalSession: Boolean,
        confirmedSession: PersistedExamSessionV2,
    ) {
        // MCQ-only attempts have no page Manifest to upload/finalize. A server-confirmed
        // submission can open its result even when the device's local network monitor is offline;
        // essay attempts still wait for connectivity before any page upload or Manifest RPC.
        if (manifestFinalizationInProgress || (pages.isNotEmpty() && isOnline != true)) return
        manifestFinalizationInProgress = true
        manifestRecoveryAttempted = true
        val resolvedAttemptId = confirmedAttemptId.ifBlank { confirmedSession.attemptId }
        var retainedSession = confirmedSession.copy(
            pendingServerSync = false,
            submissionConfirmed = true,
            syncStatus = PersistedExamSessionV2.SYNC_CONFIRMED,
        )

        try {
            // Commit the confirmed submit receipt locally before retryable upload/manifest calls.
            val initialPersist = persistSessionAndAwait(retainedSession)
            if (initialPersist.isFailure) {
                manifestFinalizationPending = pages.isNotEmpty()
                manifestFinalizationMessage =
                    "تم تأكيد التسليم، لكن تعذر حفظ حالة التأكيد المشفرة على الجهاز. لم تُحذف أي صورة."
                pendingManifestAttemptId = resolvedAttemptId
                pendingManifestPages = pages
                clearLocalAfterManifestFinalization = clearLocalSession
                return
            }

            val recovery = EssayPageManifestRecoveryCoordinator(
                uploadPage = { page ->
                    onUploadEssayPageV1(targetId, resolvedAttemptId, page)
                },
                persistConfirmedPage = { confirmedPage ->
                    val current = sessionState ?: retainedSession
                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(
                        current,
                        confirmedPage.questionId,
                    ) { draft ->
                        draft.copy(
                            essayPages = draft.essayPages.map { page ->
                                if (page.pageId == confirmedPage.pageId) confirmedPage else page
                            },
                        )
                    }
                    val saved = persistSessionAndAwait(updated)
                    if (saved.isSuccess) retainedSession = updated
                    saved
                },
                finalizeManifest = { confirmedPages ->
                    onFinalizeQuestionPageManifestsV1(resolvedAttemptId, confirmedPages)
                },
            )
            val outcome = recovery.execute(pages)
            retainedSession = (sessionState ?: retainedSession).copy(
                pendingServerSync = false,
                submissionConfirmed = true,
                syncStatus = PersistedExamSessionV2.SYNC_CONFIRMED,
            )

            if (!outcome.isComplete) {
                manifestFinalizationPending = outcome.pages.isNotEmpty()
                manifestFinalizationMessage = when (outcome.failure) {
                    EssayManifestRecoveryFailure.PAGE_UPLOAD_FAILED ->
                        "التسليم مؤكد، لكن تعذر رفع صفحة واحدة أو أكثر. ستظل الصور المشفرة محفوظة؛ أعد المحاولة عند عودة الاتصال."
                    EssayManifestRecoveryFailure.PAGE_CONFIRMATION_INVALID ->
                        "لم يؤكد الخادم استلام كل الصفحات بعد. لم يتم تثبيت الـManifest أو بدء المعالجة."
                    EssayManifestRecoveryFailure.LOCAL_PAGE_PERSIST_FAILED ->
                        "أكد الخادم رفع صفحة، لكن تعذر حفظ إيصالها المشفر محليًا. لم يتم تثبيت الـManifest."
                    EssayManifestRecoveryFailure.MANIFEST_FINALIZATION_FAILED ->
                        "تم رفع الصفحات وتأكيدها، لكن تعذر تأكيد اكتمال الـManifest أو بدء المعالجة. أعد المحاولة."
                    null -> "لم تكتمل دورة صفحات الإجابة. الصور المشفرة محفوظة."
                }
                pendingManifestAttemptId = resolvedAttemptId
                pendingManifestPages = outcome.pages
                clearLocalAfterManifestFinalization = clearLocalSession
                persistSessionAndAwait(retainedSession)
                return
            }

            // Only the fully-confirmed Production manifest result reaches this cleanup gate.
            pages.forEach { page ->
                onRemoveEssayPageUploadV2(studentId, resolvedAttemptId, page.pageId)
            }
            manifestFinalizedAttemptId = resolvedAttemptId
            manifestFinalizationPending = false
            manifestFinalizationMessage = null
            pendingManifestAttemptId = null
            pendingManifestPages = emptyList()

            if (clearLocalSession && studentId.isNotBlank()) {
                val clearLocalSessionCallback = onClearSessionV2
                if (clearLocalSessionCallback != null) {
                    clearLocalSessionCallback(studentId, targetId, retainedSession.attemptId)
                } else {
                    OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
                        context = context,
                        studentId = studentId,
                        targetId = targetId,
                        attemptId = retainedSession.attemptId,
                        serverConfirmedReceipt = true,
                    )
                    OnlineAttemptPersistence.clearExamDraft(context, studentId, targetId)
                }
            } else if (studentId.isNotBlank()) {
                persistSessionAndAwait(retainedSession)
            }

            OnlineExamFocusController.deactivate(context)
            onOpenResult(resolvedAttemptId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            val latest = (sessionState ?: retainedSession).copy(
                pendingServerSync = false,
                submissionConfirmed = true,
                syncStatus = PersistedExamSessionV2.SYNC_CONFIRMED,
            )
            manifestFinalizationPending = pages.isNotEmpty()
            manifestFinalizationMessage =
                "التسليم مؤكد، لكن تعذر إكمال رفع الصفحات أو تثبيت حالتها. الصور المشفرة محفوظة ويمكن إعادة المحاولة."
            pendingManifestAttemptId = resolvedAttemptId
            pendingManifestPages = latest.answersByQuestionId.values
                .flatMap { it.essayPages }
                .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
            clearLocalAfterManifestFinalization = clearLocalSession
            persistSessionAndAwait(latest)
        } finally {
            manifestFinalizationInProgress = false
        }
    }

    val retryManifestFinalization: () -> Unit = {
        val retryAttemptId = pendingManifestAttemptId ?: sessionState?.attemptId
        val retainedSession = sessionState
        if (retryAttemptId != null && retainedSession != null && !manifestFinalizationInProgress) {
            manifestRetryScope.launch {
                manifestRecoveryAttempted = true
                val latestPages = retainedSession.answersByQuestionId.values
                    .flatMap { it.essayPages }
                    .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
                finalizeConfirmedSubmissionAndOpenResult(
                    confirmedAttemptId = retryAttemptId,
                    pages = latestPages,
                    clearLocalSession = clearLocalAfterManifestFinalization,
                    confirmedSession = retainedSession,
                )
            }
        }
    }

    // One recovery owner handles every confirmed path: initial manual submit, AUTO_TIMEOUT,
    // reconnect and process-death restoration. It uploads all pending pages before finalizing.
    LaunchedEffect(isOnline, sessionState?.attemptId, sessionState?.submissionConfirmed) {
        val wasOnline = lastManifestOnlineState
        lastManifestOnlineState = isOnline
        val active = sessionState ?: return@LaunchedEffect
        if (isOnline != true || !active.submissionConfirmed || studentId.isBlank() ||
            active.attemptId.isBlank() || active.attemptId.startsWith("pending_")
        ) return@LaunchedEffect

        val restoredOrReconnected = wasOnline == null || wasOnline == false
        if (restoredOrReconnected) manifestRecoveryAttempted = false

        if (!manifestRecoveryAttempted && !manifestFinalizationInProgress) {
            manifestRecoveryAttempted = true
            val allPages = active.answersByQuestionId.values
                .flatMap { it.essayPages }
                .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
            finalizeConfirmedSubmissionAndOpenResult(
                confirmedAttemptId = active.attemptId,
                pages = allPages,
                clearLocalSession = active.submissionReason != ExamSubmitReason.AUTO_TIMEOUT.wireValue,
                confirmedSession = active,
            )
        }
    }

    // On re-entry after the first confirmed exit, durably record the one allowed return.
    // The same request key is replayed after process death or a lost server response.
    LaunchedEffect(
        isOnline,
        lifecycleState?.attemptId,
        lifecycleState?.canReturn,
        lifecycleState?.returnRecorded,
        sessionState?.attemptId,
        sessionState?.pendingExplicitReturnRequestKey,
    ) {
        val state = lifecycleState ?: return@LaunchedEffect
        val active = sessionState ?: return@LaunchedEffect
        if (isOnline != true || active.attemptId.isBlank() || active.attemptId != state.attemptId ||
            returnRequestInFlight) return@LaunchedEffect

        if (state.returnRecorded) {
            if (active.pendingExplicitReturnRequestKey != null ||
                active.serverExplicitExitCount != state.explicitExitCount ||
                !active.serverReturnRecorded) {
                persistSessionBeforeSubmit(
                    active.copy(
                        pendingExplicitReturnRequestKey = null,
                        serverExplicitExitCount = state.explicitExitCount,
                        serverReturnRecorded = true,
                        serverLifecycleStatus = state.status,
                        serverLifecycleFetched = true,
                    ),
                ) { saved ->
                    if (saved.isFailure) {
                        sessionState = active
                        exitErrorMessage = "تم تأكيد العودة على الخادم، لكن تعذر تحديث الإيصال المحلي. ستتم إعادة المزامنة عند فتح الجلسة."
                    }
                }
            }
            return@LaunchedEffect
        }
        if (!state.canReturn || state.explicitExitCount != 1) return@LaunchedEffect

        returnRequestInFlight = true
        val requestKey = active.pendingExplicitReturnRequestKey ?: UUID.randomUUID().toString()
        val keyedSession = active.copy(
            pendingExplicitReturnRequestKey = requestKey,
            serverExplicitExitCount = state.explicitExitCount,
            serverReturnRecorded = false,
            serverLifecycleStatus = state.status,
            serverLifecycleFetched = true,
        )
        val sendReturn: () -> Unit = {
            onRecordExplicitReturnV1(active.attemptId, requestKey, state.explicitExitCount) { result ->
                returnRequestInFlight = false
                result.fold(
                    onSuccess = { returnedState ->
                        lifecycleState = returnedState
                        val cleared = keyedSession.copy(
                            pendingExplicitReturnRequestKey = null,
                            serverExplicitExitCount = returnedState.explicitExitCount,
                            serverReturnRecorded = returnedState.returnRecorded,
                            serverLifecycleStatus = returnedState.status,
                            serverLifecycleFetched = true,
                        )
                        persistSessionBeforeSubmit(cleared) { saved ->
                            if (saved.isFailure) {
                                sessionState = keyedSession
                                exitErrorMessage = "أكد الخادم العودة، لكن تعذر حفظ الإيصال محليًا. سيُستخدم المفتاح نفسه عند الاستعادة."
                            }
                        }
                    },
                    onFailure = { error ->
                        exitErrorMessage = error.message ?: "تعذر تأكيد العودة من الخادم. تظل الإجابات مقفلة حتى وصول التأكيد."
                    },
                )
            }
        }
        if (active.pendingExplicitReturnRequestKey == requestKey) {
            sendReturn()
        } else {
            persistSessionBeforeSubmit(keyedSession) { saved ->
                if (saved.isFailure) {
                    returnRequestInFlight = false
                    exitErrorMessage = "تعذر حفظ مفتاح العودة المشفر. لم نرسل طلب العودة للخادم."
                } else {
                    sendReturn()
                }
            }
        }
    }

    // Activate & persist distraction-free Notification Focus Mode.
    LaunchedEffect(assessmentV2?.targetId, studentId, sessionState?.attemptId, sessionState?.timedOut, submittedConfirmed) {
        val current = assessmentV2 ?: return@LaunchedEffect
        if (submittedConfirmed) return@LaunchedEffect
        val activeSession = sessionState ?: return@LaunchedEffect
        if (studentId.isNotBlank() && OnlineExamV2AutosaveStore.load(context, studentId, targetId) == null) {
            val persistOnIo = onPersistSessionV2
            if (persistOnIo != null) {
                persistOnIo(activeSession) { result ->
                    localSaveError = result.isFailure
                }
            } else {
                localSaveError = OnlineExamV2AutosaveStore.save(context, activeSession).isFailure
            }
        }
        OnlineExamFocusController.activate(
            context = context,
            studentId = studentId,
            targetId = current.targetId,
            attemptId = activeSession.attemptId,
            title = current.title,
            timeLimitMinutes = current.timeLimitMinutes,
        )
    }

    // Server-authoritative reboot-safe monotonic countdown tick.
    var remainingSeconds by remember(
        sessionState?.attemptId,
        sessionState?.serverRemainingAtAnchorMs,
        sessionState?.bootCount,
        currentBootCount,
    ) {
        mutableStateOf(
            sessionState?.computeRemainingSeconds(
                currentElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                currentBootCount = currentBootCount,
            ),
        )
    }

    // Re-evaluate the server-anchored monotonic deadline on every timer-driven recomposition.
    // A remembered timer state can lag behind the countdown and leave a positive time on screen
    // after the session has already expired.
    val timerState = sessionState?.computeTimerState(
        currentElapsedRealtimeMs = SystemClock.elapsedRealtime(),
        currentBootCount = currentBootCount,
    ) ?: ExamTimerState.NoLimit
    val needsServerTimeResync = timerState is ExamTimerState.NeedsServerResync
    val serverAttemptStatus = lifecycleState?.status?.uppercase()
    val serverAttemptExpired = lifecycleState?.deadlineExpired == true || serverAttemptStatus == "EXPIRED"
    val serverAttemptNoLongerActive = lifecycleState != null && serverAttemptStatus != "IN_PROGRESS"
    val displayedRemainingSeconds = when {
        serverAttemptExpired -> 0
        serverAttemptNoLongerActive -> null
        timerState == ExamTimerState.NoLimit -> null
        timerState is ExamTimerState.NeedsServerResync -> null
        timerState == ExamTimerState.Expired -> 0
        timerState is ExamTimerState.Active -> minOf(
            timerState.remainingSeconds,
            remainingSeconds ?: timerState.remainingSeconds,
        )
        else -> null
    }
    val timerNotice = ExamTimerNoticeResolver.resolve(
        serverStartedAtIso = sessionState?.serverStartedAtIso,
        serverExpiresAtIso = sessionState?.serverExpiresAtIso,
        remainingSeconds = displayedRemainingSeconds,
    )

    val awaitingServerReturn = !sessionState?.attemptId.isNullOrBlank() &&
        sessionState?.serverLifecycleStatus.equals("IN_PROGRESS", ignoreCase = true) &&
        sessionState?.serverExplicitExitCount == 1 &&
        sessionState?.serverReturnRecorded != true

    val isEditableSession = assessmentV2 != null &&
        corruptedSessionError == null &&
        (assessmentV2.canStartNewAttempt() || !sessionState?.attemptId.isNullOrBlank()) &&
        !submittedConfirmed &&
        sessionState?.submissionReason.isNullOrBlank() &&
        sessionState?.timedOut != true &&
        lifecycleState?.isClosedByExit != true &&
        (lifecycleState == null || serverAttemptStatus == "IN_PROGRESS") &&
        (sessionState?.attemptId.isNullOrBlank() ||
            (sessionState?.serverLifecycleFetched == true &&
                sessionState?.serverLifecycleStatus.equals("IN_PROGRESS", ignoreCase = true)) ||
            // Offline-first recovery: allow local work until connectivity is confirmed and the
            // authoritative attempt state is fetched. A cached terminal server state and a
            // CLOSED/EXPIRED state, the second-exit count, and the unreturned first exit stay locked.
            (isOnline != true &&
                sessionState?.serverLifecycleFetched != true &&
                (sessionState?.serverLifecycleStatus.isNullOrBlank() ||
                    sessionState?.serverLifecycleStatus.equals("IN_PROGRESS", ignoreCase = true)))) &&
        (sessionState?.serverExplicitExitCount ?: 0) < 2 &&
        ((sessionState?.serverExplicitExitCount ?: 0) == 0 ||
            sessionState?.serverReturnRecorded == true) &&
        (lifecycleState?.status?.equals("IN_PROGRESS", ignoreCase = true) != false) &&
        (lifecycleState?.let { it.explicitExitCount == 0 || it.returnRecorded } != false) &&
        !serverAttemptExpired &&
        timerState !is ExamTimerState.Expired &&
        displayedRemainingSeconds != 0 &&
        !needsServerTimeResync

    val retryEssayPageUploads: () -> Unit = {
        manifestRetryScope.launch { syncPendingEssayPagesBeforeDeadline() }
    }

    val triggerServerResync: () -> Unit = {
        val exam = assessmentV2
        val active = sessionState
        if (exam != null && active != null && !isResyncingTime && !submittedConfirmed) {
            isResyncingTime = true
            resyncErrorMessage = null
            onResyncAfterReboot(
                exam,
                active.idempotencyKey,
                { snap ->
                    isResyncingTime = false
                    val freshRem = OnlineExamV2AutosaveStore.computeServerRemainingAtAnchorMs(
                        serverExpiresAtIso = snap.expiresAt ?: exam.endsAt,
                        serverNowIso = snap.serverNowAt ?: exam.serverNowAt,
                        serverStartedAtIso = snap.startedAt,
                        timeLimitMinutes = exam.timeLimitMinutes,
                    )
                    val refreshed = active.copy(
                        attemptId = snap.attemptId.ifBlank { active.attemptId },
                        serverStartedAtIso = snap.startedAt ?: active.serverStartedAtIso,
                        serverExpiresAtIso = snap.expiresAt ?: active.serverExpiresAtIso,
                        serverNowIso = snap.serverNowAt ?: active.serverNowIso,
                        serverRemainingAtAnchorMs = freshRem,
                        monotonicAnchorElapsedMs = SystemClock.elapsedRealtime(),
                        bootCount = OnlineExamV2AutosaveStore.readBootCount(context),
                        needsServerTimeSync = false,
                        frozenQuestions = active.frozenQuestions.ifEmpty { snap.questions.ifEmpty { exam.questions } },
                    )
                    persistSession(refreshed)
                },
                { errMsg ->
                    isResyncingTime = false
                    resyncErrorMessage = errMsg
                },
            )
        }
    }

    // Automatically request server time resync when reboot / clock reset is detected or connectivity returns.
    LaunchedEffect(needsServerTimeResync, sessionState?.idempotencyKey, isOnline) {
        if (needsServerTimeResync && sessionState != null && !submittedConfirmed && isOnline != false) {
            triggerServerResync()
        }
    }

    val performSubmit: (ExamSubmitReason) -> Unit = { reason ->
        val exam = assessmentV2
        val active = sessionState
        if (exam != null && active != null && !submittedConfirmed && !submitRequestInFlight &&
            lifecycleState?.isClosedByExit != true) {
            submitRequestInFlight = true
            val allAnswers = questions.map { q ->
                val raw = active.answersByQuestionId[q.questionId] ?: QuestionAnswerDraft(questionId = q.questionId)
                q.prepareAnswerForSubmission(raw, reason)
            }
            val allEssayPages = active.answersByQuestionId.values
                .flatMap { it.essayPages }
                .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })

            // Freeze and persist the exact payload first. Only a successful encrypted local
            // commit is allowed to begin the server submission.
            val frozenSubmission = active.copy(
                timedOut = reason == ExamSubmitReason.AUTO_TIMEOUT || active.timedOut,
                autoSubmitTriggered = reason == ExamSubmitReason.AUTO_TIMEOUT || active.autoSubmitTriggered,
                pendingServerSync = true,
                submissionReason = reason.wireValue,
                syncStatus = if (reason == ExamSubmitReason.AUTO_TIMEOUT) {
                    PersistedExamSessionV2.SYNC_SAVED_LOCAL
                } else {
                    PersistedExamSessionV2.SYNC_QUEUED_OUTBOX
                },
            )
            persistSessionBeforeSubmit(frozenSubmission) { saveResult ->
                if (saveResult.isFailure) {
                    // Do not send an answer payload whose last local snapshot could not be saved.
                    sessionState = active
                    submitRequestInFlight = false
                    pendingServerConfirmationBanner = false
                } else {
                    onSubmitExamV2(
                        exam,
                        active.attemptId,
                        active.idempotencyKey,
                        reason,
                        allAnswers,
                        allEssayPages,
                        { confirmedAttemptId ->
                            submitRequestInFlight = false
                            submittedConfirmed = true
                            pendingServerConfirmationBanner = false
                            manifestRecoveryAttempted = false
                            manifestFinalizationPending = allEssayPages.isNotEmpty()
                            manifestFinalizationMessage = null
                            pendingManifestAttemptId = confirmedAttemptId.ifBlank { active.attemptId }
                            pendingManifestPages = allEssayPages
                            clearLocalAfterManifestFinalization = reason != ExamSubmitReason.AUTO_TIMEOUT
                            val confirmedSession = frozenSubmission.copy(
                                pendingServerSync = false,
                                submissionConfirmed = true,
                                syncStatus = PersistedExamSessionV2.SYNC_CONFIRMED,
                            )
                            // The screen is the sole post-submit Finalize caller. It persists the
                            // receipt then performs upload -> Manifest -> Worker through the VM/repo.
                            manifestRetryScope.launch {
                                finalizeConfirmedSubmissionAndOpenResult(
                                    confirmedAttemptId = confirmedAttemptId,
                                    pages = allEssayPages,
                                    clearLocalSession = reason != ExamSubmitReason.AUTO_TIMEOUT,
                                    confirmedSession = confirmedSession,
                                )
                            }
                        },
                        {
                            submitRequestInFlight = false
                            pendingServerConfirmationBanner = true
                            // NEVER delete encrypted local essay photos or answers here.
                            persistSession(
                                frozenSubmission.copy(
                                    pendingServerSync = true,
                                    syncStatus = if (reason == ExamSubmitReason.AUTO_TIMEOUT) {
                                        PersistedExamSessionV2.SYNC_SAVED_LOCAL
                                    } else {
                                        PersistedExamSessionV2.SYNC_QUEUED_OUTBOX
                                    },
                                ),
                            )
                        },
                    )
                }
            }
        }
    }

    LaunchedEffect(
        sessionState?.serverRemainingAtAnchorMs,
        sessionState?.monotonicAnchorElapsedMs,
        sessionState?.bootCount,
        currentBootCount,
        submittedConfirmed,
    ) {
        if (submittedConfirmed) return@LaunchedEffect
        while (true) {
            val current = sessionState ?: break
            if (lifecycleState?.deadlineExpired == true ||
                lifecycleState?.status.equals("EXPIRED", ignoreCase = true)) {
                remainingSeconds = 0
                if (!current.autoSubmitTriggered && !submittedConfirmed &&
                    lifecycleState?.isClosedByExit != true) {
                    performSubmit(ExamSubmitReason.AUTO_TIMEOUT)
                }
                break
            }
            when (val st = current.computeTimerState(SystemClock.elapsedRealtime(), currentBootCount)) {
                ExamTimerState.NoLimit -> {
                    remainingSeconds = null
                    break
                }
                is ExamTimerState.NeedsServerResync -> {
                    remainingSeconds = null
                    if (!current.needsServerTimeSync) {
                        persistSession(current.copy(needsServerTimeSync = true))
                    }
                    break
                }
                ExamTimerState.Expired -> {
                    remainingSeconds = 0
                    if (!current.autoSubmitTriggered && !submittedConfirmed &&
                        lifecycleState?.isClosedByExit != true) {
                        performSubmit(ExamSubmitReason.AUTO_TIMEOUT)
                    } else if (!current.timedOut) {
                        persistSession(current.copy(timedOut = true))
                    }
                    break
                }
                is ExamTimerState.Active -> {
                    remainingSeconds = st.remainingSeconds
                }
            }
            delay(1_000L)
        }
    }

    // Recover V2 drafts automatically when connectivity returns. Timeout retries reuse the
    // persisted attempt/idempotency identifiers; they never create a new attempt.
    LaunchedEffect(isOnline, sessionState?.attemptId, sessionState?.pendingServerSync,
        sessionState?.timedOut, submittedConfirmed) {
        val current = sessionState ?: return@LaunchedEffect
        if (isOnline != true || submittedConfirmed || current.attemptId.isBlank() || current.pendingServerSync != true) {
            return@LaunchedEffect
        }
        val queuedSubmitReason = current.submissionReason
            ?.let { raw -> ExamSubmitReason.entries.firstOrNull { it.wireValue == raw } }
        if (queuedSubmitReason != null) {
            // This is an idempotent replay of the exact submitted attempt, not a new attempt.
            performSubmit(queuedSubmitReason)
        } else if (current.timedOut && current.autoSubmitTriggered) {
            performSubmit(ExamSubmitReason.AUTO_TIMEOUT)
        } else if (!current.answersByQuestionId.isEmpty()) {
            onSyncDraftV2(
                current.attemptId,
                current.currentQuestionIndex,
                current.answersByQuestionId.values.toList(),
            )
        }
    }

    // Debounced server autosave mirrors the durable local save after every answer/page edit.
    // Offline changes remain in the private local store and are retried when the user changes
    // question or submits; the database remains authoritative for the attempt deadline.
    LaunchedEffect(
        sessionState?.attemptId,
        sessionState?.currentQuestionIndex,
        sessionState?.answersByQuestionId,
        sessionState?.timedOut,
        submittedConfirmed,
    ) {
        val draft = sessionState ?: return@LaunchedEffect
        if (draft.attemptId.isBlank() || draft.answersByQuestionId.isEmpty() ||
            draft.timedOut || submittedConfirmed) return@LaunchedEffect
        delay(700L)
        onSyncDraftV2(
            draft.attemptId,
            draft.currentQuestionIndex,
            draft.answersByQuestionId.values.toList(),
        )
    }

    LaunchedEffect(isOnline, sessionState?.attemptId, sessionState?.timedOut, submittedConfirmed) {
        syncPendingEssayPagesBeforeDeadline()
    }

    DisposableEffect(Unit) {
        onDispose {
            // Keep Focus Mode active across configuration changes / backgrounding.
        }
    }

    val exitAndRestore: () -> Unit = {
        OnlineExamFocusController.deactivate(context)
        onExitSession()
    }

    // Reconcile a previously persisted leave request after process death or a lost network reply.
    // The same key + expected counter makes the replay safe and prevents counting a duplicate exit.
    LaunchedEffect(
        isOnline,
        lifecycleState?.attemptId,
        lifecycleState?.status,
        sessionState?.pendingExplicitExitRequestKey,
        sessionState?.pendingExplicitExitExpectedCount,
    ) {
        val active = sessionState ?: return@LaunchedEffect
        val attemptId = active.attemptId
        val requestKey = active.pendingExplicitExitRequestKey
        val expectedCount = active.pendingExplicitExitExpectedCount
        val serverState = lifecycleState ?: return@LaunchedEffect
        if (isOnline != true || attemptId.isBlank() || requestKey.isNullOrBlank() ||
            expectedCount == null || exitRequestInFlight || serverState.isClosedByExit) return@LaunchedEffect

        exitRequestInFlight = true
        onRecordExplicitExitV1(attemptId, requestKey, expectedCount) { result ->
            exitRequestInFlight = false
            result.fold(
                onSuccess = { state ->
                    lifecycleState = state
                    val cleared = active.copy(
                        pendingExplicitExitRequestKey = null,
                        pendingExplicitExitExpectedCount = null,
                        serverExplicitExitCount = state.explicitExitCount,
                        serverReturnRecorded = state.returnRecorded,
                        serverLifecycleStatus = state.status,
                        serverLifecycleFetched = true,
                    )
                    persistSessionBeforeSubmit(cleared) { saveResult ->
                        if (saveResult.isFailure) {
                            sessionState = active
                            exitErrorMessage = "أكد الخادم المغادرة، لكن تعذر حفظ تأكيدها على الجهاز. سيُعاد استخدام المفتاح نفسه بأمان."
                        } else if (!state.isClosedByExit) {
                            exitAndRestore()
                        }
                    }
                },
                onFailure = { error ->
                    exitErrorMessage = error.message ?: "تعذر استعادة تأكيد المغادرة من الخادم."
                },
            )
        }
    }

    BackHandler {
        if (showCameraForQuestionId != null) {
            showCameraForQuestionId = null
        } else if (returnRequestInFlight || awaitingServerReturn) {
            exitErrorMessage = "لا يمكن تسجيل المغادرة الثانية قبل تأكيد العودة إلى المحاولة من الخادم."
            showExitConfirm = true
        } else if (lifecycleState?.isClosedByExit == true) {
            exitAndRestore()
        } else if (!sessionState?.attemptId.isNullOrBlank() &&
            (lifecycleState == null || lifecycleState?.status.equals("IN_PROGRESS", ignoreCase = true))) {
            showExitConfirm = true
        } else {
            exitAndRestore()
        }
    }

    // Full-screen in-app CameraX overlay bound strictly to ONE questionId
    val activeCameraQuestion = showCameraForQuestionId?.let { qid ->
        questions.firstOrNull { it.questionId == qid }
    }
    // Full-screen in-app CameraX overlay bound strictly to ONE questionId.
    // Every captured photo is encrypted AND recorded immediately inside onImageSaved!
    if (activeCameraQuestion != null && sessionState != null) {
        val existingPages = sessionState?.answersByQuestionId?.get(activeCameraQuestion.questionId)?.essayPages.orEmpty()
        EssayAnswerCameraScreen(
            studentId = studentId.ifBlank { "local" },
            attemptId = sessionState!!.attemptId.ifBlank { "pending_${targetId.take(8)}" },
            questionId = activeCameraQuestion.questionId,
            questionNumber = activeCameraQuestion.questionNumber,
            existingPagesCount = existingPages.size,
            existingAttemptPagesCount = sessionState!!.answersByQuestionId.values.sumOf { it.essayPages.size },
            existingMaxPageOrder = existingPages.maxOfOrNull { it.pageOrder } ?: 0,
            onPageCapturedImmediately = { newPage ->
                val cur = sessionState ?: return@EssayAnswerCameraScreen Result.failure(
                    IllegalStateException("SESSION_UNAVAILABLE"),
                )
                // Commit the encrypted page to the local exam session before network activity.
                val localPage = newPage.copy(
                    uploadRequestKey = newPage.uploadRequestKey.ifBlank { newPage.pageId },
                    syncState = EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED,
                )
                val localSession = OnlineExamV2AutosaveStore.upsertEssayPageImmediately(
                    session = cur,
                    questionId = activeCameraQuestion.questionId,
                    page = localPage,
                )
                val localSave = withContext(Dispatchers.IO) {
                    OnlineExamV2AutosaveStore.save(context, localSession)
                }
                // Keep the captured encrypted file visible even if the snapshot write reports
                // a disk error; never convert a storage failure into page deletion.
                sessionState = localSession
                if (localSave.isFailure) {
                    val retained = localPage.copy(syncState = EssayAnswerPage.SYNC_STATE_FAILED)
                    return@EssayAnswerCameraScreen Result.success(retained)
                }
                val queued = try {
                    onQueueEssayPageUploadV2(studentId, targetId, localSession.attemptId, localPage)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    Result.failure(java.io.IOException("ESSAY_PAGE_BACKGROUND_QUEUE_FAILED"))
                }
                pageQueueWarningMessage = if (queued.isFailure) {
                    "تم حفظ الصفحة مشفرة، لكن تعذرت جدولة رفعها بالخلفية. حاول الرفع مع اتصال قبل انتهاء الوقت."
                } else {
                    null
                }

                val uploaded = if (
                    isOnline == true &&
                    localSession.attemptId.isNotBlank() &&
                    !localSession.attemptId.startsWith("pending_")
                ) {
                    onUploadEssayPageV1(targetId, localSession.attemptId, localPage)
                } else {
                    Result.failure(java.io.IOException("ESSAY_UPLOAD_PENDING_NETWORK"))
                }

                val displayedPage = uploaded.getOrElse {
                    localPage.copy(syncState = EssayAnswerPage.SYNC_STATE_PENDING_RETRY)
                }
                val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(
                    localSession,
                    activeCameraQuestion.questionId,
                ) { draft ->
                    draft.copy(
                        essayPages = draft.essayPages.map {
                            if (it.pageId == localPage.pageId) displayedPage else it
                        },
                    )
                }
                sessionState = updated
                val finalSave = withContext(Dispatchers.IO) {
                    OnlineExamV2AutosaveStore.save(context, updated)
                }
                // Network/disk failure is not a capture failure: keep the page and expose that
                // confirmation is pending. On reconnect the same upload request key is retried.
                if (finalSave.isFailure && displayedPage.uploadConfirmed) {
                    Result.success(localPage.copy(syncState = EssayAnswerPage.SYNC_STATE_PENDING_RETRY))
                } else {
                    Result.success(displayedPage)
                }
            },
            onPageDeletedImmediately = { removedPage ->
                val cur = sessionState ?: return@EssayAnswerCameraScreen
                onRemoveEssayPageUploadV2(studentId, cur.attemptId, removedPage.pageId)
                val currentPages = cur.answersByQuestionId[activeCameraQuestion.questionId]?.essayPages.orEmpty()
                val (remaining, _) = OnlineExamV2AutosaveStore.removeEssayPage(currentPages, removedPage.pageId)
                val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, activeCameraQuestion.questionId) { d ->
                    d.copy(essayPages = remaining)
                }
                persistSession(updated)
            },
            onPagesConfirmed = {
                // Pages are already encrypted and persisted immediately on capture.
                showCameraForQuestionId = null
            },
            onDismiss = { showCameraForQuestionId = null },
        )
        return
    }

    val answeredCount = remember(questions, sessionState?.answersByQuestionId) {
        questions.count { sessionState?.answersByQuestionId?.get(it.questionId)?.hasAnswer() == true }
    }
    val remainingCount = (questions.size - answeredCount).coerceAtLeast(0)
    val progressFraction = if (questions.isNotEmpty()) answeredCount.toFloat() / questions.size.toFloat() else 0f

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .testTag("student_online_exam_session_screen"),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (returnRequestInFlight || awaitingServerReturn) {
                                    exitErrorMessage = "لا يمكن تسجيل المغادرة الثانية قبل تأكيد العودة إلى المحاولة من الخادم."
                                    showExitConfirm = true
                                } else if (isEditableSession) {
                                    showExitConfirm = true
                                } else {
                                    exitAndRestore()
                                }
                            },
                            modifier = Modifier.testTag("exam_session_exit_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "الخروج من جلسة $activityLabel",
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = assessmentV2?.title ?: "جلسة $activityLabel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = listOf(
                                assessmentV2?.subject.orEmpty(),
                                if (questions.isNotEmpty()) "$answeredCount تمت الإجابة • $remainingCount متبقٍ" else "",
                            ).filter { it.isNotBlank() }.joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (displayedRemainingSeconds != null && !submittedConfirmed) {
                            val sec = displayedRemainingSeconds.coerceAtLeast(0)
                            val isUrgent = sec <= 10 * 60
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isUrgent) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier.testTag("exam_session_timer_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "الوقت المتبقي",
                                        tint = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (sec >= 3600) {
                                            "%02d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
                                        } else {
                                            formatDurationMmSs(sec)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    val timerWarningText = when (timerNotice) {
                        ExamTimerNotice.HALF_TIME_ELAPSED -> "تنبيه: استُهلك نصف الوقت المخصص للمحاولة."
                        ExamTimerNotice.FINAL_TEN_MINUTES -> "تنبيه: تبقى 10 دقائق أو أقل. راجع إجاباتك قبل انتهاء الوقت."
                        ExamTimerNotice.NONE,
                        ExamTimerNotice.EXPIRED -> null
                    }
                    if (timerWarningText != null && !submittedConfirmed) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (timerNotice == ExamTimerNotice.FINAL_TEN_MINUTES) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("exam_timer_warning"),
                        ) {
                            Text(
                                text = timerWarningText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (timerNotice == ExamTimerNotice.FINAL_TEN_MINUTES) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                            )
                        }
                    }

                    if (questions.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .testTag("exam_session_progress_bar"),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = ext.hairline,
                        )
                    }

                    // Quiet Focus Mode bar
                    if (!submittedConfirmed) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_focus_mode_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsPaused,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "وضع التركيز مفعّل • تُحفظ الإجابات تلقائياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = if (sessionState?.pendingServerSync == true) {
                                        Icons.Rounded.CloudOff
                                    } else {
                                        Icons.Rounded.CloudDone
                                    },
                                    contentDescription = if (sessionState?.pendingServerSync == true) "محفوظ محلياً" else "تمت المزامنة",
                                    tint = if (sessionState?.pendingServerSync == true) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = ext.hairline)
                }
            }
        },
        bottomBar = {
            if (assessmentV2 != null && !submittedConfirmed) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.isSubmittingOnlineAssessment) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = "جارٍ رفع الإجابات وتأكيد التسليم...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            // Prev / Navigator / Next row
                            if (questions.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MadarOutlinedButton(
                                        text = "السابق",
                                        onClick = {
                                            val prev = (safeIndex - 1).coerceAtLeast(0)
                                            sessionState?.let { persistSession(it.copy(currentQuestionIndex = prev)) }
                                        },
                                        enabled = safeIndex > 0,
                                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("exam_prev_question_btn"),
                                    )
                                    Surface(
                                        onClick = { showNavigatorSheet = true },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("exam_open_navigator_btn"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.GridView,
                                                contentDescription = "قائمة الأسئلة",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "${safeIndex + 1}/${questions.size}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    MadarOutlinedButton(
                                        text = "التالي",
                                        onClick = {
                                            val next = (safeIndex + 1).coerceAtMost(questions.lastIndex)
                                            sessionState?.let {
                                                val updated = it.copy(currentQuestionIndex = next)
                                                persistSession(updated)
                                                if (updated.attemptId.isNotBlank()) {
                                                    onSyncDraftV2(updated.attemptId, next, updated.answersByQuestionId.values.toList())
                                                }
                                            }
                                        },
                                        enabled = safeIndex < questions.lastIndex,
                                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("exam_next_question_btn"),
                                    )
                                }
                            }

                            MadarPrimaryButton(
                                text = if (sessionState?.timedOut == true) {
                                    "إعادة إرسال الإجابات للخادم"
                                } else {
                                    "تسليم $activityLabel"
                                },
                                enabled = (!needsServerTimeResync || sessionState?.timedOut == true) &&
                                    !isResyncingTime &&
                                    (sessionState?.timedOut == true || !hasIncompleteQuestionPrompts),
                                onClick = {
                                    if (sessionState?.timedOut == true) {
                                        performSubmit(ExamSubmitReason.AUTO_TIMEOUT)
                                    } else {
                                        showSubmitConfirm = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_session_submit_btn"),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (corruptedSessionError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .testTag("exam_session_corrupted_banner"),
                contentAlignment = Alignment.Center,
            ) {
                MadarCard(accentStripColor = MaterialTheme.colorScheme.error) {
                    Text(
                        text = "تعذر قراءة المسودة المشفّرة على الجهاز",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "لحماية إجاباتك، لم يحذف التطبيق البيانات المحلية ولم ينشئ محاولة بديلة. تحقق من الاتصال أو تواصل مع المدرس قبل المتابعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    MadarOutlinedButton(
                        text = if (assessmentV2?.activityType == OnlineAssessmentActivityType.RECITATION) "العودة لقائمة التسميع" else "العودة لقائمة الامتحانات",
                        onClick = exitAndRestore,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else if (assessmentV2 == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                MadarEmptyState(
                    title = "$activityLabel غير متاح",
                    description = "تعذر العثور على تفاصيل $activityReference. عد إلى القائمة وحدّث البيانات.",
                    actionLabel = "العودة",
                    onActionClick = exitAndRestore,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (lifecycleState?.isClosedByExit == true) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("exam_closed_after_second_exit"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "أُغلقت المحاولة نهائيًا",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "تم تسجيل المغادرة الصريحة الثانية على الخادم. آخر إجابات أكد الخادم حفظها باقية، ولا توجد درجة أو نتيجة جديدة بسبب هذا الإغلاق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            MadarOutlinedButton(
                                text = "العودة إلى قائمة الأنشطة",
                                onClick = exitAndRestore,
                                modifier = Modifier.fillMaxWidth().testTag("exam_closed_return_to_list"),
                            )
                        }
                    }
                }

                if (localSaveError) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_local_save_error"),
                    ) {
                        Text(
                            text = "تعذر حفظ نسخة الإجابة المشفّرة على الجهاز. لا تغلق $activityLabel قبل إعادة المحاولة.",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                if (pageQueueWarningMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_essay_page_queue_warning"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = pageQueueWarningMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            MadarOutlinedButton(
                                text = if (pendingEssayPageSyncInProgress) "جارٍ إعادة المحاولة..." else "إعادة محاولة رفع الصفحات",
                                onClick = retryEssayPageUploads,
                                enabled = !pendingEssayPageSyncInProgress && isOnline == true,
                                modifier = Modifier.fillMaxWidth().testTag("exam_essay_page_queue_retry_btn"),
                            )
                        }
                    }
                }

                if (manifestFinalizationPending) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_manifest_finalization_error"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "تم تأكيد تسليم الامتحان",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = manifestFinalizationMessage
                                    ?: "تعذر تثبيت ترتيب صفحات الإجابة. الصور المشفرة محفوظة ولن يُلغى التسليم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            MadarOutlinedButton(
                                text = if (manifestFinalizationInProgress) "جارٍ إعادة المحاولة..." else "إعادة محاولة حفظ الصفحات",
                                onClick = retryManifestFinalization,
                                enabled = !manifestFinalizationInProgress && isOnline == true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_manifest_finalization_retry_btn"),
                            )
                            MadarOutlinedButton(
                                text = "عرض النتيجة وحالة الصفحات من الخادم",
                                onClick = {
                                    pendingManifestAttemptId?.takeIf(String::isNotBlank)?.let(onOpenResult)
                                },
                                enabled = !pendingManifestAttemptId.isNullOrBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_manifest_open_result_btn"),
                            )
                        }
                    }
                }

                if (hasIncompleteQuestionPrompts && !submittedConfirmed) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_incomplete_question_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "يوجد سؤال بنص غير مكتمل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "لا تخمّن الإجابة من الاختيارات وحدها. إجاباتك الحالية محفوظة، لكن يلزم أن يصحّح المدرس نص السؤال ويفتح محاولة جديدة؛ نص الأسئلة في المحاولة الحالية ثابت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                // Reboot / clock reset server time resync banner (locks untrusted timer & editing)
                if (needsServerTimeResync && !submittedConfirmed) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_timer_resync_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "بانتظار استعادة الوقت من الخادم",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = resyncErrorMessage
                                    ?: "أُعيد تشغيل الجهاز أو تغيّرت ساعة النظام. إجاباتك المشفّرة محفوظة بأمان، وتم إيقاف التعديل مؤقتاً حتى تأكيد الوقت المتبقي من الخادم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            MadarOutlinedButton(
                                text = if (isResyncingTime) "جارٍ الاتصال بالخادم..." else "إعادة مزامنة الوقت",
                                onClick = triggerServerResync,
                                enabled = !isResyncingTime,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_timer_resync_btn"),
                            )
                        }
                    }
                }

                // Timeout / pending server confirmation banner
                if (sessionState?.timedOut == true || pendingServerConfirmationBanner) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_timeout_pending_banner"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "انتهى الوقت • بانتظار تأكيد الخادم",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "إجاباتك محفوظة على الجهاز وتنتظر تأكيد الخادم",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                // Final approved score banner (strictly gated)
                if (assessmentV2.hasFinalApprovedScore) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_session_approved_score_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الدرجة النهائية المعتمدة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "${formatExamNum(assessmentV2.finalScore!!)} من ${formatExamNum(assessmentV2.maxScore)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }

                if (currentQuestion == null) {
                    MadarCard {
                        Text(
                            text = if (assessmentV2.activityType == OnlineAssessmentActivityType.RECITATION) "لا توجد أسئلة مضافة لهذا التسميع بعد." else "لا توجد أسئلة مضافة لهذا الامتحان بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val draft = sessionState?.answersByQuestionId?.get(currentQuestion.questionId)
                        ?: QuestionAnswerDraft(questionId = currentQuestion.questionId)

                    // Single-question card
                    MadarCard(
                        accentStripColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("exam_question_card_${currentQuestion.questionNumber}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "سؤال ${currentQuestion.questionNumber} من ${questions.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                MadarBadge(
                                    text = currentQuestion.questionType.labelAr,
                                    tone = MadarBadgeTone.NAVY,
                                )
                            }

                            IconButton(
                                onClick = {
                                    val cur = sessionState ?: return@IconButton
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, currentQuestion.questionId) { d ->
                                        d.copy(flaggedForReview = !d.flaggedForReview)
                                    }
                                    persistSession(updated)
                                },
                                enabled = isEditableSession,
                                modifier = Modifier.testTag("exam_flag_review_btn_q${currentQuestion.questionNumber}"),
                            ) {
                                Icon(
                                    imageVector = if (draft.flaggedForReview) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                                    contentDescription = if (draft.flaggedForReview) "إلغاء علامة المراجعة" else "تحديد للمراجعة",
                                    tint = if (draft.flaggedForReview) MaterialTheme.colorScheme.tertiary else ext.hairlineStrong,
                                )
                            }
                        }

                        if (draft.flaggedForReview) {
                            Spacer(Modifier.height(6.dp))
                            MadarBadge(
                                text = "محدد للمراجعة",
                                tone = MadarBadgeTone.WARNING,
                                modifier = Modifier.testTag("exam_flagged_badge_q${currentQuestion.questionNumber}"),
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        if (currentQuestionPromptIncomplete) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_question_prompt_incomplete_q${currentQuestion.questionNumber}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "نص السؤال غير مكتمل",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = "هذا الظاهر تعليمات عامة فقط، وليس نص المسألة. أبلغ المدرس ليصحّح السؤال قبل الإجابة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        } else {
                            QuestionPromptText(
                                prompt = currentQuestion.prompt,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "exam_question_prompt_q${currentQuestion.questionNumber}",
                            )
                        }

                        currentQuestion.diagramData?.let { diagram ->
                            Spacer(Modifier.height(12.dp))
                            QuestionDiagramCanvas(
                                diagram = diagram,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 360.dp)
                                    .testTag("exam_question_diagram_${currentQuestion.questionNumber}"),
                            )
                        }

                        // Question attached media (via Coil)
                        currentQuestion.media.forEach { media ->
                            val url = media.urlOrPath
                            if (!url.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                AsyncImage(
                                    model = url,
                                    contentDescription = media.caption ?: "صورة السؤال ${currentQuestion.questionNumber}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 320.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ext.linenSurface),
                                )
                                media.caption?.takeIf { it.isNotBlank() }?.let { cap ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = cap,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        when (currentQuestion.questionType) {
                            OnlineQuestionType.MCQ -> McqAnswerSection(
                                questionNumber = currentQuestion.questionNumber,
                                options = currentQuestion.options,
                                selectedOptionId = draft.selectedOptionId,
                                enabled = isEditableSession && !currentQuestionPromptIncomplete,
                                onSelectOption = { optionId ->
                                    val cur = sessionState ?: return@McqAnswerSection
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, currentQuestion.questionId) { d ->
                                        d.copy(selectedOptionId = optionId).sanitizedForQuestionType(OnlineQuestionType.MCQ)
                                    }
                                    persistSession(updated)
                                },
                            )
                            OnlineQuestionType.SHORT_ANSWER -> ShortAnswerSection(
                                questionNumber = currentQuestion.questionNumber,
                                text = draft.shortAnswerText,
                                enabled = isEditableSession && !currentQuestionPromptIncomplete,
                                onTextChange = { text ->
                                    val cur = sessionState ?: return@ShortAnswerSection
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, currentQuestion.questionId) { d ->
                                        d.copy(shortAnswerText = text).sanitizedForQuestionType(OnlineQuestionType.SHORT_ANSWER)
                                    }
                                    persistSession(updated)
                                },
                            )
                            OnlineQuestionType.ESSAY -> EssayAnswerSection(
                                questionNumber = currentQuestion.questionNumber,
                                pages = draft.essayPages,
                                enabled = isEditableSession && !currentQuestionPromptIncomplete,
                                onOpenCamera = { showCameraForQuestionId = currentQuestion.questionId },
                                onPreviewPage = { page ->
                                    val idx = draft.essayPages.indexOfFirst { it.pageId == page.pageId } + 1
                                    previewingPage = page to "س ${currentQuestion.questionNumber} • صفحة $idx"
                                },
                                onDeletePage = { page ->
                                    val cur = sessionState ?: return@EssayAnswerSection
                                    val (remaining, removed) = OnlineExamV2AutosaveStore.removeEssayPage(draft.essayPages, page.pageId)
                                    removed?.let { ExamV2PhotoStorageBridge.deleteSingleEncryptedPage(it.localPath) }
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, currentQuestion.questionId) { d ->
                                        d.copy(essayPages = remaining)
                                    }
                                    persistSession(updated)
                                },
                                onMovePage = { fromIdx, toIdx ->
                                    val cur = sessionState ?: return@EssayAnswerSection
                                    val reordered = OnlineExamV2AutosaveStore.reorderEssayPage(draft.essayPages, fromIdx, toIdx)
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(cur, currentQuestion.questionId) { d ->
                                        d.copy(essayPages = reordered)
                                    }
                                    persistSession(updated)
                                },
                            )
                        }
                    }

                    // Show score value note if helpful (never shows answer_key or rubric!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (currentQuestion.isRequired) "سؤال إجباري" else "سؤال اختياري",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "درجة السؤال: ${formatExamNum(currentQuestion.maxScore)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }

    if (showNavigatorSheet && questions.isNotEmpty()) {
        ExamQuestionNavigatorSheet(
            questions = questions,
            answersByQuestionId = sessionState?.answersByQuestionId.orEmpty(),
            currentIndex = safeIndex,
            onSelectQuestion = { nextIdx ->
                sessionState?.let {
                    val updated = it.copy(currentQuestionIndex = nextIdx)
                    persistSession(updated)
                }
            },
            onDismiss = { showNavigatorSheet = false },
        )
    }

    previewingPage?.let { (page, label) ->
        EssayPagePreviewDialog(
            page = page,
            pageIndexLabel = label,
            canRetake = isEditableSession,
            onRetake = {
                previewingPage = null
                showCameraForQuestionId = page.questionId
            },
            onDismiss = { previewingPage = null },
        )
    }

    if (showSubmitConfirm && assessmentV2 != null) {
        val totalUnanswered = remainingCount
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("تأكيد تسليم $activityLabel") },
            text = {
                Text(
                    if (totalUnanswered > 0) {
                        "أجبت عن $answeredCount من ${questions.size} سؤال (يتبقى $totalUnanswered سؤال بدون إجابة). هل تريد تسليم $activityLabel نهائياً الآن؟"
                    } else {
                        "أجبت عن جميع الأسئلة ($answeredCount من ${questions.size}). لن تظهر الدرجة النهائية إلا بعد اعتماد المدرس."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        performSubmit(ExamSubmitReason.MANUAL)
                    },
                    modifier = Modifier.testTag("exam_session_confirm_submit_btn"),
                ) {
                    Text("تأكيد التسليم")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("العودة للمراجعة")
                }
            },
        )
    }

    if (showExitConfirm) {
        val explicitExitCount = lifecycleState?.explicitExitCount ?: 0
        val exitWarning = when {
            lifecycleState?.isClosedByExit == true ->
                "المحاولة مغلقة بالفعل على الخادم. لا يمكن تعديل الإجابات أو العودة إليها."
            lifecycleState == null ->
                if (isLifecycleStateLoading) "جارٍ التحقق من حالة المحاولة وعدد مرات المغادرة من الخادم."
                else "يلزم اتصال بالإنترنت لتحميل حالة المحاولة وتسجيل المغادرة الصريحة. لن نغادر قبل تأكيد الخادم."
            explicitExitCount == 0 ->
                "هذه أول مغادرة صريحة. يسمح لك الخادم بعودة واحدة فقط للمحاولة نفسها، ويستمر المؤقت أثناء غيابك. المكالمات والإشعارات وقفل الشاشة والخروج القسري لا تُحتسب مغادرة."
            else ->
                "تحذير نهائي: هذه المغادرة الثانية وستغلق المحاولة نهائيًا على الخادم. سيُحتفظ بآخر إجابات أكد الخادم حفظها، ولن تُنشأ درجة أو نتيجة جديدة."
        }
        AlertDialog(
            onDismissRequest = { if (!exitRequestInFlight && !returnRequestInFlight) showExitConfirm = false },
            title = { Text(if (explicitExitCount == 1) "المغادرة الثانية ستغلق المحاولة" else "تأكيد مغادرة الجلسة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(exitWarning)
                    exitErrorMessage?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    enabled = !exitRequestInFlight && !returnRequestInFlight &&
                        (sessionState?.attemptId.isNullOrBlank() ||
                            (isOnline == true && lifecycleState?.canExplicitlyExit == true)),
                    onClick = {
                        showExitConfirm = false
                        val activeAttemptId = sessionState?.attemptId.orEmpty()
                        if (activeAttemptId.isBlank()) {
                            exitAndRestore()
                        } else {
                            val active = sessionState
                            val serverCount = lifecycleState?.explicitExitCount
                            if (active == null || serverCount == null) {
                                exitErrorMessage = "تعذر تحميل عدد المغادرات من الخادم. لم يتم تسجيل المغادرة."
                                showExitConfirm = true
                            } else {
                                val requestKey = active.pendingExplicitExitRequestKey ?: UUID.randomUUID().toString()
                                val expectedCount = active.pendingExplicitExitExpectedCount ?: serverCount
                                exitRequestInFlight = true
                                exitErrorMessage = null
                                persistSessionBeforeSubmit(
                                    active.copy(
                                        pendingExplicitExitRequestKey = requestKey,
                                        pendingExplicitExitExpectedCount = expectedCount,
                                    ),
                                ) { saveResult ->
                                    if (saveResult.isFailure) {
                                        exitRequestInFlight = false
                                        exitErrorMessage = "تعذر حفظ مفتاح المغادرة المشفر. لم نرسل طلب المغادرة للخادم."
                                        showExitConfirm = true
                                    } else {
                                        onRecordExplicitExitV1(activeAttemptId, requestKey, expectedCount) { result ->
                                            exitRequestInFlight = false
                                            result.fold(
                                                onSuccess = { state ->
                                                    lifecycleState = state
                                                    val cleared = active.copy(
                                                        pendingExplicitExitRequestKey = null,
                                                        pendingExplicitExitExpectedCount = null,
                                                        serverExplicitExitCount = state.explicitExitCount,
                                                        serverReturnRecorded = state.returnRecorded,
                                                        serverLifecycleStatus = state.status,
                                                        serverLifecycleFetched = true,
                                                    )
                                                    persistSessionBeforeSubmit(cleared) { saveResult ->
                                                        if (saveResult.isFailure) {
                                                            sessionState = active
                                                            exitErrorMessage = "أكد الخادم المغادرة، لكن تعذر حفظ الإيصال محليًا. سيظل الطلب يحمل مفتاحه نفسه حتى لا تُحتسب المغادرة مرتين."
                                                            showExitConfirm = true
                                                        } else if (!state.isClosedByExit) {
                                                            exitAndRestore()
                                                        } else {
                                                            exitErrorMessage = null
                                                        }
                                                    }
                                                },
                                                onFailure = { error ->
                                                    exitErrorMessage = error.message
                                                        ?: "لم يؤكد الخادم تسجيل المغادرة. لم يتم إغلاق المحاولة."
                                                    showExitConfirm = true
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("exam_session_confirm_exit_btn"),
                ) {
                    Text(
                        when {
                            returnRequestInFlight -> "جارٍ تأكيد العودة..."
                            exitRequestInFlight -> "جارٍ تأكيد الخادم..."
                            explicitExitCount == 1 -> "تأكيد الإغلاق النهائي"
                            else -> "تأكيد المغادرة"
                        },
                    )
                }
            },
            dismissButton = {
                Button(
                    enabled = !exitRequestInFlight,
                    onClick = { showExitConfirm = false },
                ) {
                    Text("متابعة الحل")
                }
            },
        )
    }

            uiState.onlineAssessmentNotice?.let { notice ->
                MadarInfoDialog(
                    title = if (submittedConfirmed) "تم تأكيد التسليم" else "حالة $activityLabel",
                    message = notice,
                    onDismiss = {
                        onDismissNotice()
                        if (submittedConfirmed) onExitSession()
                    },
                )
            }
        }
    }
}
