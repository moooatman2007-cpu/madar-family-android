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
internal class EssayManifestWorkerDispatchGate {
    private val acceptedAttempts = ConcurrentHashMap.newKeySet<String>()
    private val dispatchMutex = Mutex()

    suspend fun dispatchOnce(attemptId: String, dispatch: suspend () -> Boolean): Boolean {
        if (attemptId.isBlank()) return false
        return dispatchMutex.withLock {
            if (attemptId in acceptedAttempts) {
                true
            } else {
                val accepted = dispatch()
                if (accepted) acceptedAttempts.add(attemptId)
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
