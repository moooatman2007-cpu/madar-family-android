package com.example.data.assessment

import com.example.data.remote.StudentOnlineAssessmentQuestionPageManifestV1Dto
import com.example.domain.model.EssayAnswerPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

internal enum class EssayManifestRecoveryFailure {
    PAGE_UPLOAD_FAILED,
    PAGE_CONFIRMATION_INVALID,
    LOCAL_PAGE_PERSIST_FAILED,
    MANIFEST_FINALIZATION_FAILED,
}

internal data class EssayManifestRecoveryOutcome(
    val pages: List<EssayAnswerPage>,
    val failure: EssayManifestRecoveryFailure? = null,
) {
    val isComplete: Boolean get() = failure == null
}

/**
 * Orders the post-submit recovery protocol:
 * 1. Upload and server-confirm every unconfirmed page, one at a time.
 * 2. Persist each confirmed receipt before advancing.
 * 3. Call the question-manifest RPC exactly once, and only when every page is confirmed.
 *
 * The coordinator never deletes local files. The caller may clear a normal manual-submit
 * session only after [isComplete] is true (the repository validates the Production RPC reply).
 */
internal class EssayPageManifestRecoveryCoordinator(
    private val uploadPage: suspend (EssayAnswerPage) -> Result<EssayAnswerPage>,
    private val persistConfirmedPage: suspend (EssayAnswerPage) -> Result<Unit>,
    private val finalizeManifest: suspend (List<EssayAnswerPage>) -> Result<Unit>,
) {
    suspend fun execute(inputPages: List<EssayAnswerPage>): EssayManifestRecoveryOutcome {
        var pages = inputPages
            .sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })

        if (pages.isEmpty()) return EssayManifestRecoveryOutcome(pages)

        for (originalPage in pages.toList()) {
            val currentPage = pages.firstOrNull { it.pageId == originalPage.pageId }
                ?: continue
            if (isServerConfirmed(currentPage)) continue

            val uploadedResult = try {
                uploadPage(currentPage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Result.failure(IllegalStateException("ESSAY_PAGE_UPLOAD_FAILED"))
            }
            val uploaded = uploadedResult.getOrElse {
                return EssayManifestRecoveryOutcome(pages, EssayManifestRecoveryFailure.PAGE_UPLOAD_FAILED)
            }

            if (uploaded.pageId != currentPage.pageId ||
                uploaded.questionId != currentPage.questionId ||
                uploaded.pageOrder != currentPage.pageOrder ||
                !isServerConfirmed(uploaded)
            ) {
                return EssayManifestRecoveryOutcome(pages, EssayManifestRecoveryFailure.PAGE_CONFIRMATION_INVALID)
            }

            val persisted = try {
                persistConfirmedPage(uploaded)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Result.failure(IllegalStateException("ESSAY_PAGE_LOCAL_PERSIST_FAILED"))
            }
            if (persisted.isFailure) {
                return EssayManifestRecoveryOutcome(pages, EssayManifestRecoveryFailure.LOCAL_PAGE_PERSIST_FAILED)
            }

            pages = pages.map { page ->
                if (page.pageId == uploaded.pageId) uploaded else page
            }
        }

        // A final guard makes it impossible for this coordinator to finalize a partial manifest.
        if (pages.any { !isServerConfirmed(it) }) {
            return EssayManifestRecoveryOutcome(pages, EssayManifestRecoveryFailure.PAGE_CONFIRMATION_INVALID)
        }

        val finalized = try {
            finalizeManifest(pages)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            Result.failure(IllegalStateException("QUESTION_MANIFEST_FINALIZATION_FAILED"))
        }
        if (finalized.isFailure) {
            return EssayManifestRecoveryOutcome(pages, EssayManifestRecoveryFailure.MANIFEST_FINALIZATION_FAILED)
        }

        return EssayManifestRecoveryOutcome(pages)
    }

    private fun isServerConfirmed(page: EssayAnswerPage): Boolean =
        page.uploadConfirmed &&
            page.isUploaded &&
            !page.uploadedStoragePath.isNullOrBlank() &&
            page.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED
}

/**
 * A successful Worker invoke is remembered for the lifetime of this repository instance.
 * Across process restarts the question-group claim/status RPC is the durable idempotency gate:
 * PROCESSING/COMPLETED/NEEDS_TEACHER_REVIEW groups are not dispatched again.
 * A failed invoke is deliberately not memoized so a later manifest retry can dispatch it.
 */
internal object EssayQuestionManifestFinalizationGate {
    private val completedAttempts = ConcurrentHashMap<String, Boolean>()
    private val attemptLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun finalizeOnce(
        attemptId: String,
        finalize: suspend () -> Result<Boolean>,
    ): Result<Boolean> {
        if (attemptId.isBlank()) return Result.failure(IllegalArgumentException("QUESTION_MANIFEST_ATTEMPT_INVALID"))
        val lock = attemptLocks.computeIfAbsent(attemptId) { Mutex() }
        return lock.withLock {
            completedAttempts[attemptId]?.let { return@withLock Result.success(it) }
            val result = finalize()
            if (result.isSuccess) completedAttempts[attemptId] = result.getOrThrow()
            result
        }
    }
}

internal object EssayManifestWorkerDispatchGate {
    private val acceptedAttempts = ConcurrentHashMap<String, Long>()
    private val attemptLocks = ConcurrentHashMap<String, Mutex>()

    // A short process-local suppression window prevents screen + WorkManager races from
    // dispatching the same attempt twice. Server question-group claiming remains the durable
    // cross-process idempotency boundary if Android is killed between HTTP acceptance and claim.
    private const val ACCEPTED_DISPATCH_WINDOW_MS = 10 * 60 * 1000L

    suspend fun dispatchOnce(attemptId: String, dispatch: suspend () -> Boolean): Boolean {
        if (attemptId.isBlank()) return false
        val lock = attemptLocks.computeIfAbsent(attemptId) { Mutex() }
        return lock.withLock {
            val acceptedAt = acceptedAttempts[attemptId]
            if (acceptedAt != null &&
                System.currentTimeMillis() - acceptedAt < ACCEPTED_DISPATCH_WINDOW_MS
            ) {
                true
            } else {
                val accepted = dispatch()
                if (accepted) acceptedAttempts[attemptId] = System.currentTimeMillis()
                accepted
            }
        }
    }
}

internal object AssessmentQuestionManifestWorkerPolicy {
    /**
     * The Worker only needs a kick while at least one complete question group is still PENDING.
     * A replay that reports PROCESSING or a terminal/review state has already been claimed.
     */
    fun shouldTrigger(responses: List<StudentOnlineAssessmentQuestionPageManifestV1Dto>): Boolean =
        responses.any { response ->
            response.isCompleteFor(response.expectedPageCount) &&
                response.status.equals("PENDING", ignoreCase = true)
        }
}
