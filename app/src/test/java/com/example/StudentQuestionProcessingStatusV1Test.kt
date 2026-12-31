package com.example

import com.example.domain.model.StudentQuestionProcessingStatusV1
import com.example.data.remote.StudentOnlineAssessmentQuestionPageManifestV1Dto
import com.example.data.remote.StudentOnlineAssessmentQuestionProcessingStatusV1Dto
import com.example.presentation.screens.student.shouldPollQuestionProcessingStatuses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentQuestionProcessingStatusV1Test {
    @Test
    fun studentStatusMapsHandwritingAndHtrIndependentlyWithoutAnswerContent() {
        val response = StudentOnlineAssessmentQuestionProcessingStatusV1Dto(
            questionId = "question-1",
            status = "NEEDS_TEACHER_REVIEW",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 2),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 2),
            needsTeacherReview = true,
            handwritingStatus = "MIXED",
            ocrStatus = "OCR_COMPLETED",
            htrStatus = "NEEDS_TEACHER_REVIEW",
        ).toDomain()

        assertEquals("خط مختلط", response.handwritingStatusLabelAr)
        assertEquals("اكتمل OCR الأولي • بانتظار المراجعة", response.ocrStatusLabelAr)
        assertEquals("النص يحتاج مراجعة المدرس", response.htrStatusLabelAr)
    }

    @Test
    fun providerAndPendingHtrStatesRemainDistinctForStudentDisplay() {
        val providerWait = StudentOnlineAssessmentQuestionProcessingStatusV1Dto(
            questionId = "question-1",
            status = "PROVIDER_NOT_CONFIGURED",
            handwritingStatus = "WAITING",
            ocrStatus = "PENDING_OCR",
            htrStatus = "PROVIDER_NOT_CONFIGURED",
        ).toDomain()
        val processing = providerWait.copy(htrStatus = "PROCESSING")
        val complete = providerWait.copy(htrStatus = "COMPLETED")

        assertEquals("بانتظار بدء قراءة الصور", providerWait.ocrStatusLabelAr)
        assertEquals("مزود HTR غير مهيأ", providerWait.htrStatusLabelAr)
        assertEquals("استخراج النص قيد المعالجة", processing.htrStatusLabelAr)
        assertEquals("اكتمل استخراج النص الأولي • بانتظار مراجعة المدرس", complete.htrStatusLabelAr)
        assertEquals("تعذر OCR • الصفحات محفوظة", providerWait.copy(ocrStatus = "FAILED").ocrStatusLabelAr)
    }

    @Test
    fun activeCompleteManifestStatusesArePolledButIncompleteOrTerminalStatusesStopPolling() {
        fun status(state: String, complete: Boolean) = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            status = state,
            expectedPageCount = if (complete) 1 else 2,
            expectedPageOrders = if (complete) listOf(1) else listOf(1, 2),
            uploadedPageCount = 1,
            pageOrders = listOf(1),
            needsTeacherReview = false,
        )
        assertTrue(shouldPollQuestionProcessingStatuses(listOf(status("PENDING", true))))
        assertTrue(shouldPollQuestionProcessingStatuses(listOf(status("PROCESSING", true))))
        assertTrue(shouldPollQuestionProcessingStatuses(listOf(status("RETRY_WAIT", true))))
        assertFalse(shouldPollQuestionProcessingStatuses(listOf(status("PENDING", false))))
        assertFalse(shouldPollQuestionProcessingStatuses(listOf(status("NEEDS_TEACHER_REVIEW", true))))
        assertFalse(shouldPollQuestionProcessingStatuses(listOf(status("PROVIDER_DISABLED", true))))
        assertFalse(shouldPollQuestionProcessingStatuses(emptyList()))
    }

    @Test
    fun nonContiguousManifestIsCompleteWhenEveryDeclaredPageIsUploaded() {
        val status = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            questionNumber = 4,
            status = "COMPLETED",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 3),
            uploadedPageCount = 2,
            pageOrders = listOf(3, 1),
            needsTeacherReview = true,
        )

        assertTrue(status.isPageManifestComplete)
        assertEquals("اكتملت القراءة الأولية • بانتظار مراجعة المدرس", status.statusLabelAr)
    }

    @Test
    fun missingDeclaredPageIsNotComplete() {
        val status = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            questionNumber = 2,
            status = "MANIFEST_INCOMPLETE",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 3),
            uploadedPageCount = 1,
            pageOrders = listOf(1),
            needsTeacherReview = true,
        )

        assertFalse(status.isPageManifestComplete)
        assertEquals("بانتظار رفع جميع الصفحات", status.statusLabelAr)
    }

    @Test
    fun completedStatusCannotImplyProcessingWhenExpectedPagesAreMissing() {
        val status = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            questionNumber = 5,
            status = "COMPLETED",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 3),
            uploadedPageCount = 1,
            pageOrders = listOf(1),
            needsTeacherReview = true,
        )

        assertFalse(status.isPageManifestComplete)
        assertEquals("بانتظار رفع جميع الصفحات", status.statusLabelAr)
    }

    @Test
    fun pendingStatusCannotImplyProcessingWhenUploadedCountDoesNotMatch() {
        val status = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            questionNumber = 6,
            status = "PENDING",
            expectedPageCount = 3,
            expectedPageOrders = listOf(1, 2, 3),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 3),
            needsTeacherReview = true,
        )

        assertFalse(status.isPageManifestComplete)
        assertEquals("بانتظار رفع جميع الصفحات", status.statusLabelAr)
    }

    @Test
    fun duplicateExpectedOrUploadedPageOrdersNeverCountAsComplete() {
        val response = StudentOnlineAssessmentQuestionProcessingStatusV1Dto(
            questionId = "question-1",
            status = "PENDING",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 1),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 2),
            needsTeacherReview = true,
        ).toDomain()
        val duplicateUploads = StudentQuestionProcessingStatusV1(
            questionId = "question-2",
            status = "PENDING",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 2),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 1),
            needsTeacherReview = true,
        )

        assertFalse(response.isPageManifestComplete)
        assertFalse(duplicateUploads.isPageManifestComplete)
    }

    @Test
    fun manifestOrderListMustMatchExpectedCountExactly() {
        val mismatchedExpectedCount = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            status = "PENDING",
            expectedPageCount = 1,
            expectedPageOrders = listOf(1, 3),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 3),
            needsTeacherReview = true,
        )
        val mismatchedUploadedCount = StudentQuestionProcessingStatusV1(
            questionId = "question-2",
            status = "PENDING",
            expectedPageCount = 2,
            expectedPageOrders = listOf(1, 3),
            uploadedPageCount = 2,
            pageOrders = listOf(1),
            needsTeacherReview = true,
        )

        assertFalse(mismatchedExpectedCount.isPageManifestComplete)
        assertFalse(mismatchedUploadedCount.isPageManifestComplete)
        assertEquals("بانتظار رفع جميع الصفحات", mismatchedExpectedCount.statusLabelAr)
        assertEquals("بانتظار رفع جميع الصفحات", mismatchedUploadedCount.statusLabelAr)
    }

    @Test
    fun manifestWithUnknownExpectedOrdersNeverClaimsComplete() {
        val status = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            status = "WAITING_FOR_PAGES",
            expectedPageCount = 2,
            expectedPageOrders = emptyList(),
            uploadedPageCount = 2,
            pageOrders = listOf(1, 2),
            needsTeacherReview = true,
        )
        assertFalse(status.isPageManifestComplete)
    }

    @Test
    fun manifestRpcSuccessWithMissingPagesIsNotTreatedAsComplete() {
        val response = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "MANIFEST_INCOMPLETE",
            manifestComplete = false,
            expectedPageCount = 2,
            uploadedPageCount = 1,
            missingPageOrders = listOf(3),
        )

        assertFalse(response.isCompleteFor(2))
    }

    @Test
    fun manifestRpcMustConfirmExactExpectedAndUploadedCounts() {
        val mismatch = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "PENDING",
            manifestComplete = true,
            expectedPageCount = 2,
            uploadedPageCount = 1,
            missingPageOrders = emptyList(),
        )

        assertFalse(mismatch.isCompleteFor(2))
        assertFalse(mismatch.isCompleteFor(1))
    }

    @Test
    fun completeManifestRpcResponseAllowsPageCleanupGate() {
        val response = StudentOnlineAssessmentQuestionPageManifestV1Dto(
            status = "PENDING",
            manifestComplete = true,
            expectedPageCount = 2,
            uploadedPageCount = 2,
            missingPageOrders = emptyList(),
            replayed = true,
        )

        assertTrue(response.isCompleteFor(2))
    }

    @Test
    fun retakeAndProviderWaitRemainDistinctStudentStates() {
        val retake = StudentQuestionProcessingStatusV1(
            questionId = "question-1",
            status = "RETAKE_REQUIRED",
            expectedPageCount = 1,
            expectedPageOrders = listOf(1),
            uploadedPageCount = 1,
            pageOrders = listOf(1),
            needsTeacherReview = true,
        )
        val providerWait = retake.copy(status = "PROVIDER_NOT_CONFIGURED")
        assertTrue(retake.shouldShowRetakeRequest)
        assertFalse(providerWait.shouldShowRetakeRequest)
        assertEquals("الصفحات محفوظة • المعالجة بانتظار إعداد الخدمة", providerWait.statusLabelAr)
    }
}
