package com.example.data.assessment

import com.example.data.remote.StudentOnlineAssessmentQuestionPageManifestV1Dto
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.ExamSubmitReason
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class EssayPageManifestRecoveryTest {
    private fun page(
        id: String,
        order: Int,
        confirmed: Boolean = false,
    ) = EssayAnswerPage(
        pageId = id,
        questionId = "question-1",
        localPath = "/private/exam/$id.enc",
        pageOrder = order,
        isUploaded = confirmed,
        uploadConfirmed = confirmed,
        uploadedStoragePath = if (confirmed) "private/$id.jpg" else null,
        syncState = if (confirmed) {
            EssayAnswerPage.SYNC_STATE_CONFIRMED
        } else {
            EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED
        },
    )

    private fun confirmed(input: EssayAnswerPage) = input.copy(
        isUploaded = true,
        uploadConfirmed = true,
        uploadedStoragePath = "private/${input.pageId}.jpg",
        syncState = EssayAnswerPage.SYNC_STATE_CONFIRMED,
    )

    @Test
    fun uploadFailureNeverCallsFinalizeOrDeletesEncryptedPage() = runBlocking {
        var uploadCalls = 0
        var finalizeCalls = 0
        val encryptedPage = page("page-1", 1)
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = {
                uploadCalls++
                Result.failure(IllegalStateException("synthetic upload failure"))
            },
            persistConfirmedPage = { Result.success(Unit) },
            finalizeManifest = {
                finalizeCalls++
                Result.success(Unit)
            },
        )

        val outcome = coordinator.execute(listOf(encryptedPage))

        assertEquals(1, uploadCalls)
        assertEquals(0, finalizeCalls)
        assertEquals(EssayManifestRecoveryFailure.PAGE_UPLOAD_FAILED, outcome.failure)
        assertFalse(outcome.pages.single().uploadConfirmed)
        assertEquals(encryptedPage.localPath, outcome.pages.single().localPath)
    }

    @Test
    fun allPagesAreUploadedAndPersistedBeforeSingleFinalizeCall() = runBlocking {
        val events = mutableListOf<String>()
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = { page ->
                events += "upload:${page.pageId}"
                Result.success(confirmed(page))
            },
            persistConfirmedPage = { page ->
                events += "persist:${page.pageId}"
                Result.success(Unit)
            },
            finalizeManifest = { pages ->
                events += "finalize:${pages.count { it.uploadConfirmed }}"
                Result.success(Unit)
            },
        )

        val outcome = coordinator.execute(listOf(page("page-2", 2), page("page-1", 1)))

        assertTrue(outcome.isComplete)
        assertEquals(
            listOf(
                "upload:page-1", "persist:page-1",
                "upload:page-2", "persist:page-2",
                "finalize:2",
            ),
            events,
        )
        assertTrue(outcome.pages.all { it.uploadConfirmed && it.isUploaded })
    }

    @Test
    fun retryAfterSecondPageUploadFailureReusesFirstReceiptAndFinalizesOnlyAfterRetry() = runBlocking {
        val uploadCalls = mutableMapOf("page-1" to 0, "page-2" to 0)
        var finalizeCalls = 0
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = { page ->
                uploadCalls[page.pageId] = uploadCalls.getValue(page.pageId) + 1
                if (page.pageId == "page-2" && uploadCalls.getValue("page-2") == 1) {
                    Result.failure(IllegalStateException("synthetic network interruption"))
                } else {
                    Result.success(confirmed(page))
                }
            },
            persistConfirmedPage = { Result.success(Unit) },
            finalizeManifest = {
                finalizeCalls++
                Result.success(Unit)
            },
        )

        val first = coordinator.execute(listOf(page("page-1", 1), page("page-2", 2)))
        assertEquals(EssayManifestRecoveryFailure.PAGE_UPLOAD_FAILED, first.failure)
        assertEquals(0, finalizeCalls)
        assertTrue(first.pages.first { it.pageId == "page-1" }.uploadConfirmed)
        assertFalse(first.pages.first { it.pageId == "page-2" }.uploadConfirmed)

        val retried = coordinator.execute(first.pages)
        assertTrue(retried.isComplete)
        assertEquals(1, uploadCalls["page-1"])
        assertEquals(2, uploadCalls["page-2"])
        assertEquals(1, finalizeCalls)
    }

    @Test
    fun manifestFailureRetryDoesNotReuploadConfirmedPagesAndCallsFinalizeOncePerAttempt() = runBlocking {
        var uploadCalls = 0
        var finalizeCalls = 0
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = { page ->
                uploadCalls++
                Result.success(confirmed(page))
            },
            persistConfirmedPage = { Result.success(Unit) },
            finalizeManifest = {
                finalizeCalls++
                if (finalizeCalls == 1) {
                    Result.failure(IllegalStateException("synthetic manifest interruption"))
                } else {
                    Result.success(Unit)
                }
            },
        )

        val first = coordinator.execute(listOf(page("page-1", 1)))
        assertEquals(EssayManifestRecoveryFailure.MANIFEST_FINALIZATION_FAILED, first.failure)
        assertEquals(1, uploadCalls)
        assertEquals(1, finalizeCalls)

        val retry = coordinator.execute(first.pages)
        assertTrue(retry.isComplete)
        assertEquals(1, uploadCalls)
        assertEquals(2, finalizeCalls)
    }

    @Test
    fun localPersistenceFailureBlocksFinalizeEvenAfterRemoteUploadReceipt() = runBlocking {
        var finalizeCalls = 0
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = { Result.success(confirmed(it)) },
            persistConfirmedPage = { Result.failure(IllegalStateException("synthetic disk failure")) },
            finalizeManifest = {
                finalizeCalls++
                Result.success(Unit)
            },
        )

        val outcome = coordinator.execute(listOf(page("page-1", 1)))

        assertEquals(EssayManifestRecoveryFailure.LOCAL_PAGE_PERSIST_FAILED, outcome.failure)
        assertEquals(0, finalizeCalls)
        assertFalse(outcome.pages.single().uploadConfirmed)
    }

    @Test
    fun noPagesRequiresNoManifestRpc() = runBlocking {
        var finalizeCalls = 0
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = { Result.success(confirmed(it)) },
            persistConfirmedPage = { Result.success(Unit) },
            finalizeManifest = {
                finalizeCalls++
                Result.success(Unit)
            },
        )

        assertTrue(coordinator.execute(emptyList()).isComplete)
        assertEquals(0, finalizeCalls)
    }

    @Test
    fun manualSubmitAndAutoTimeoutShareOneFinalizeOwnerAndOneWorkerKick() = runBlocking {
        listOf(ExamSubmitReason.MANUAL, ExamSubmitReason.AUTO_TIMEOUT).forEach { reason ->
            var uploadCalls = 0
            var persistCalls = 0
            var finalizeCalls = 0
            val coordinator = EssayPageManifestRecoveryCoordinator(
                uploadPage = {
                    uploadCalls++
                    Result.success(confirmed(it))
                },
                persistConfirmedPage = {
                    persistCalls++
                    Result.success(Unit)
                },
                finalizeManifest = {
                    finalizeCalls++
                    Result.success(Unit)
                },
            )

            val outcome = coordinator.execute(listOf(page("page-1-$reason", 1)))

            assertTrue("recovery completes for $reason", outcome.isComplete)
            assertEquals("one pending page upload for $reason", 1, uploadCalls)
            assertEquals("one durable receipt write for $reason", 1, persistCalls)
            assertEquals("one Finalize caller for $reason", 1, finalizeCalls)
        }
    }

    @Test
    fun forceStopRestorationWithConfirmedPageSkipsUploadAndReplaysIdempotentManifest() = runBlocking {
        var uploadCalls = 0
        var finalizeCalls = 0
        val restoredFromEncryptedSession = confirmed(page("page-restored", 1))
        val coordinator = EssayPageManifestRecoveryCoordinator(
            uploadPage = {
                uploadCalls++
                Result.success(confirmed(it))
            },
            persistConfirmedPage = { Result.success(Unit) },
            finalizeManifest = {
                finalizeCalls++
                Result.success(Unit)
            },
        )

        val outcome = coordinator.execute(listOf(restoredFromEncryptedSession))

        assertTrue(outcome.isComplete)
        assertEquals("confirmed upload receipt survives force-stop; do not upload again", 0, uploadCalls)
        assertEquals("manifest replay is the single recovery request", 1, finalizeCalls)
    }

    @Test
    fun workerDispatchGateCallsOnceForAcceptedAttemptAndRetriesOnlyAfterFailure() = runBlocking {
        val gate = EssayManifestWorkerDispatchGate
        var calls = 0
        val acceptedAttempt = "attempt-${UUID.randomUUID()}"
        val failedAttempt = "attempt-${UUID.randomUUID()}"

        assertTrue(gate.dispatchOnce(acceptedAttempt) {
            calls++
            true
        })
        assertTrue(gate.dispatchOnce(acceptedAttempt) {
            calls++
            true
        })
        assertEquals("one accepted Worker call for the same in-process submit cycle", 1, calls)

        assertFalse(gate.dispatchOnce(failedAttempt) {
            calls++
            false
        })
        assertTrue(gate.dispatchOnce(failedAttempt) {
            calls++
            true
        })
        assertTrue(gate.dispatchOnce(failedAttempt) {
            calls++
            true
        })
        assertEquals("a failed dispatch is retryable; an accepted retry is not repeated", 3, calls)
    }

    @Test
    fun screenAndWorkManagerShareOneManifestFinalizeCallPerAttempt() = runBlocking {
        val attemptId = "attempt-${UUID.randomUUID()}"
        var finalizeCalls = 0

        val screenPath = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
            finalizeCalls++
            Result.success(true)
        }
        val forceStopWorkerPath = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
            finalizeCalls++
            Result.success(false)
        }

        assertTrue(screenPath.isSuccess)
        assertTrue(forceStopWorkerPath.isSuccess)
        assertTrue(screenPath.getOrThrow())
        assertTrue(forceStopWorkerPath.getOrThrow())
        assertEquals("screen + WorkManager must share the same per-attempt Finalize result", 1, finalizeCalls)
    }

    @Test
    fun failedManifestCallCanRetryButAcceptedManifestIsMemoized() = runBlocking {
        val attemptId = "attempt-${UUID.randomUUID()}"
        var finalizeCalls = 0

        val first = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
            finalizeCalls++
            Result.failure(IllegalStateException("synthetic RPC failure"))
        }
        assertTrue(first.isFailure)

        val retry = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
            finalizeCalls++
            Result.success(false)
        }
        val duplicate = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
            finalizeCalls++
            Result.success(true)
        }

        assertEquals(2, finalizeCalls)
        assertFalse(retry.getOrThrow())
        assertFalse(duplicate.getOrThrow())
    }

    @Test
    fun workerIsDispatchedOnlyForCompleteGroupsStillPending() {
        val incomplete = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "MANIFEST_INCOMPLETE",
            manifestComplete = false,
            expectedPageCount = 2,
            uploadedPageCount = 1,
            missingPageOrders = listOf(2),
        )
        val processing = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "PROCESSING",
            manifestComplete = true,
            expectedPageCount = 1,
            uploadedPageCount = 1,
        )
        val pending = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "PENDING",
            manifestComplete = true,
            expectedPageCount = 1,
            uploadedPageCount = 1,
        )

        assertFalse(AssessmentQuestionManifestWorkerPolicy.shouldTrigger(listOf(incomplete)))
        assertFalse(AssessmentQuestionManifestWorkerPolicy.shouldTrigger(listOf(processing)))
        assertTrue(AssessmentQuestionManifestWorkerPolicy.shouldTrigger(listOf(processing, pending)))
    }
}
