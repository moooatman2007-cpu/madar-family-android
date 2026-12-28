package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.data.AtRestCipher
import com.example.data.ExamV2CryptoProvider
import com.example.data.remote.StudentOnlineAssessmentAttemptResultV2Dto
import com.example.data.remote.StudentOnlineAssessmentV2Dto
import com.example.data.remote.toDomain
import com.example.data.remote.toDomainOrNull
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.OnlineAssessmentDisplayStatus
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.ExamSubmitReason
import com.example.domain.model.prepareAnswerForSubmission
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.hasCompleteStudentPrompt
import com.example.domain.model.QuestionAnswerDraft
import com.example.domain.model.StudentQuestionNavStatus
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnlineAssessmentV2UnitTest {

    @Test
    fun `instruction-only placeholders are not accepted as student question text`() {
        fun question(prompt: String) = OnlineQuestionV2(
            questionId = "q-1",
            questionNumber = 1,
            questionType = OnlineQuestionType.MCQ,
            prompt = prompt,
            maxScore = 1.0,
        )

        assertFalse(question("اختر الإجابة الصحيحة (").hasCompleteStudentPrompt())
        assertFalse(question("سؤال مقالي (").hasCompleteStudentPrompt())
        assertFalse(question("   ").hasCompleteStudentPrompt())
        assertFalse(question("أجب عن السؤال").hasCompleteStudentPrompt())
        assertFalse(question("168.1.25 ب)").hasCompleteStudentPrompt())
        assertFalse(question("168.1.300 ج)").hasCompleteStudentPrompt())
        assertFalse(question("20.30 د)").hasCompleteStudentPrompt())
        assertFalse(question("1.1.1 السؤال").hasCompleteStudentPrompt())
        assertTrue(question("أي جهاز يربط أجهزة الحاسب داخل الشبكة المحلية؟").hasCompleteStudentPrompt())
        assertTrue(question("اختر الإجابة الصحيحة (ما وظيفة المبدّل داخل الشبكة؟)").hasCompleteStudentPrompt())
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `essay upload intent metadata survives encrypted session JSON restoration`() {
        val page = EssayAnswerPage(
            pageId = "page-1",
            questionId = "question-1",
            localPath = "/private/exam/page.enc",
            pageOrder = 1,
        )
        assertEquals("page-1", page.uploadRequestKey)
        assertNull(page.uploadIntentId)
        assertEquals(EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED, page.syncState)

        val uploaded = page.copy(
            uploadRequestKey = "request-1",
            uploadIntentId = "intent-1",
            uploadTransferExpiresAt = "2026-12-28T20:00:00Z",
            uploadedStoragePath = "actor/target/attempt/q_question/page_1_hash.jpg",
            isUploaded = true,
            uploadConfirmed = true,
            syncState = EssayAnswerPage.SYNC_STATE_CONFIRMED,
        )
        val restored = json.decodeFromString<EssayAnswerPage>(json.encodeToString(uploaded))
        assertEquals(uploaded.uploadRequestKey, restored.uploadRequestKey)
        assertEquals(uploaded.uploadIntentId, restored.uploadIntentId)
        assertEquals(uploaded.uploadTransferExpiresAt, restored.uploadTransferExpiresAt)
        assertEquals(uploaded.uploadedStoragePath, restored.uploadedStoragePath)
        assertTrue(restored.uploadConfirmed)
        assertEquals(EssayAnswerPage.SYNC_STATE_CONFIRMED, restored.syncState)
    }

    private class TestXorCipher(private val mask: Int) : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor mask).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    @Before
    fun setUpCipher() {
        ExamV2CryptoProvider.setTestCiphers(TestXorCipher(0x5A), TestXorCipher(0xA5))
    }

    @After
    fun tearDownCipher() {
        ExamV2CryptoProvider.resetTestCiphers()
    }

    @Test
    fun `V2 DTO drops answer_key rubric and is_correct and excludes DRAFT assessments`() {
        val rawPublished = """
            {
              "target_id": "t-1",
              "assessment_id": "a-1",
              "teacher_id": "teach-1",
              "teacher_name": "أ. محمد",
              "title": "امتحان الجبر V2",
              "subject": "الرياضيات",
              "publication_status": "PUBLISHED",
              "starts_at": "2026-01-01T08:00:00Z",
              "max_score": 20,
              "max_attempts": 5,
              "questions": [
                {
                  "question_id": "q-1",
                  "question_number": 1,
                  "question_type": "MCQ",
                  "prompt": "2 + 2 = ؟",
                  "max_score": 5,
                  "answer_key": "opt-b",
                  "rubric": "secret teacher rubric",
                  "options": [
                    { "option_id": "opt-a", "option_text": "3", "is_correct": false },
                    { "option_id": "opt-b", "option_text": "4", "is_correct": true }
                  ]
                }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<StudentOnlineAssessmentV2Dto>(rawPublished)
        val domain = dto.toDomainOrNull()
        assertNotNull(domain)
        // max_attempts MUST be capped to 2
        assertEquals(2, domain!!.effectiveMaxAttempts)
        assertEquals(OnlineAssessmentActivityType.EXAM, domain.activityType)
        assertEquals(OnlineQuestionType.MCQ, domain.questions.first().questionType)
        assertEquals(listOf("opt-a", "opt-b"), domain.questions.first().options.map { it.optionId })

        val recitationJson = rawPublished.replace(
            "\"publication_status\": \"PUBLISHED\",",
            "\"publication_status\": \"PUBLISHED\", \"activity_type\": \"RECITATION\",",
        )
        val questionRecitation = json.decodeFromString<StudentOnlineAssessmentV2Dto>(recitationJson).toDomainOrNull()
        assertEquals(OnlineAssessmentActivityType.RECITATION, questionRecitation?.activityType)

        val unsupportedJson = rawPublished.replace(
            "\"publication_status\": \"PUBLISHED\",",
            "\"publication_status\": \"PUBLISHED\", \"activity_type\": \"FUTURE_ACTIVITY\",",
        )
        val unsupported = json.decodeFromString<StudentOnlineAssessmentV2Dto>(unsupportedJson).toDomainOrNull()
        assertEquals(OnlineAssessmentActivityType.UNKNOWN, unsupported?.activityType)
        // Domain class string must never contain answer_key, rubric, or is_correct values
        val serializedDomain = domain.toString()
        assertFalse(serializedDomain.contains("secret teacher rubric"))
        assertFalse(serializedDomain.contains("is_correct"))
        assertFalse(serializedDomain.contains("answer_key"))

        // DRAFT MUST be dropped
        val rawDraft = rawPublished.replace("\"PUBLISHED\"", "\"DRAFT\"")
        val draftDto = json.decodeFromString<StudentOnlineAssessmentV2Dto>(rawDraft)
        assertNull(draftDto.toDomainOrNull())
    }

    @Test
    fun `timeout submission does not auto-grade stale answers for malformed MCQs`() {
        val incompleteMcq = OnlineQuestionV2(
            questionId = "q-invalid",
            questionNumber = 1,
            questionType = OnlineQuestionType.MCQ,
            prompt = "اختر الإجابة الصحيحة (",
            maxScore = 1.0,
        )
        val selectedBeforeGuard = QuestionAnswerDraft(
            questionId = "q-invalid",
            selectedOptionId = "opt-a",
        )

        val timeoutPayload = incompleteMcq.prepareAnswerForSubmission(
            selectedBeforeGuard,
            ExamSubmitReason.AUTO_TIMEOUT,
        )
        assertNull(timeoutPayload.selectedOptionId)
        assertTrue(timeoutPayload.flaggedForReview)
        // Preparing an outbound payload must never mutate the encrypted local draft.
        assertEquals("opt-a", selectedBeforeGuard.selectedOptionId)

        val validMcq = incompleteMcq.copy(prompt = "ما وظيفة المبدّل داخل الشبكة؟")
        val validTimeoutPayload = validMcq.prepareAnswerForSubmission(
            selectedBeforeGuard,
            ExamSubmitReason.AUTO_TIMEOUT,
        )
        assertEquals("opt-a", validTimeoutPayload.selectedOptionId)

        val manualPayload = incompleteMcq.prepareAnswerForSubmission(
            selectedBeforeGuard,
            ExamSubmitReason.MANUAL,
        )
        assertEquals("opt-a", manualPayload.selectedOptionId)
    }

    @Test
    fun `all 10 Arabic statuses resolve accurately`() {
        val nowMs = Instant.parse("2026-06-01T12:00:00Z").toEpochMilli()
        val base = OnlineAssessmentV2(
            targetId = "t-1",
            assessmentId = "a-1",
            teacherId = "teach-1",
            title = "اختبار",
            startsAt = "2026-06-01T10:00:00Z",
            endsAt = "2026-06-01T18:00:00Z",
            maxScore = 20.0,
            maxAttempts = 2,
        )

        assertEquals(
            OnlineAssessmentDisplayStatus.NOT_STARTED,
            base.copy(startsAt = "2026-06-01T15:00:00Z").resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.AVAILABLE_NOW,
            base.resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.STARTED,
            base.copy(lastAttemptStatus = "IN_PROGRESS").resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.DRAFT_SAVED,
            base.resolveDisplayStatus(hasLocalDraftAnswers = true, hasActiveLocalAttempt = true, nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.SUBMITTED,
            base.copy(lastAttemptStatus = "SUBMITTED", attemptsCount = 1).resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.PENDING_REVIEW,
            base.copy(lastAttemptStatus = "PENDING_REVIEW", attemptsCount = 1).resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT,
            base.copy(lastAttemptStatus = "PROVISIONAL_RESULT", provisionalScore = 8.0, attemptsCount = 1)
                .resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.APPROVED_RESULT,
            base.copy(lastAttemptStatus = "APPROVED", finalScore = 18.0, attemptsCount = 1)
                .resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.TIME_EXPIRED,
            base.copy(endsAt = "2026-06-01T11:00:00Z").resolveDisplayStatus(nowMillis = nowMs),
        )
        assertEquals(
            OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED,
            base.copy(attemptsCount = 2, maxAttempts = 2).resolveDisplayStatus(nowMillis = nowMs),
        )
    }

    @Test
    fun `max 2 attempts rule blocks attempt 2 while attempt 1 is pending and allows only when approved`() {
        val nowMs = Instant.parse("2026-06-01T12:00:00Z").toEpochMilli()
        val base = OnlineAssessmentV2(
            targetId = "t-2",
            assessmentId = "a-2",
            teacherId = "teach-1",
            title = "اختبار بمحاولتين",
            startsAt = "2026-06-01T08:00:00Z",
            endsAt = "2026-06-01T20:00:00Z",
            maxScore = 20.0,
            maxAttempts = 4, // must clamp to 2
            retakesAllowed = true,
        )

        assertTrue(base.copy(attemptsCount = 0).canStartNewAttempt(nowMs))
        assertFalse(base.copy(attemptsCount = 1, lastAttemptStatus = "SUBMITTED").canStartNewAttempt(nowMs))
        assertFalse(base.copy(attemptsCount = 1, lastAttemptStatus = "PENDING_REVIEW").canStartNewAttempt(nowMs))
        assertTrue(base.copy(attemptsCount = 1, lastAttemptStatus = "APPROVED").canStartNewAttempt(nowMs))
        assertTrue(base.copy(attemptsCount = 1, lastAttemptStatus = "VOIDED").canStartNewAttempt(nowMs))
        assertFalse(base.copy(attemptsCount = 2, lastAttemptStatus = "APPROVED").canStartNewAttempt(nowMs))
        assertFalse(base.copy(publicationStatus = "DRAFT").canStartNewAttempt(nowMs))
    }

    @Test
    fun `monotonic server timer resists device wall-clock jump`() {
        val serverRemaining = OnlineExamV2AutosaveStore.computeServerRemainingAtAnchorMs(
            serverExpiresAtIso = "2026-06-01T12:30:00Z",
            serverNowIso = "2026-06-01T12:00:00Z",
            serverStartedAtIso = "2026-06-01T11:30:00Z",
            timeLimitMinutes = 60,
        )
        assertEquals(30 * 60 * 1000L, serverRemaining)

        val session = PersistedExamSessionV2(
            studentId = "stu-1",
            targetId = "t-1",
            assessmentId = "a-1",
            attemptId = "att-1",
            idempotencyKey = "idem-1",
            serverExpiresAtIso = "2026-06-01T12:30:00Z",
            serverRemainingAtAnchorMs = serverRemaining,
            monotonicAnchorElapsedMs = 10_000L,
        )

        // Device wall clock is rolled back 2 hours — remaining time MUST STILL decrease monotonically!
        val fakeBackwardsWallClock = Instant.parse("2026-06-01T10:00:00Z").toEpochMilli()
        val afterFiveMinutes = session.computeRemainingSeconds(
            currentElapsedRealtimeMs = 10_000L + 5 * 60_000L,
            currentWallClockMs = fakeBackwardsWallClock,
        )
        assertEquals(25 * 60, afterFiveMinutes)
    }

    @Test
    fun `autosave keeps answers and essay pages isolated per question and survives reload`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val q1File = File(OnlineExamV2AutosaveStore.essayPagesDir(context, "stu-1", "att-99", "q-1"), "p1.jpg")
        q1File.writeBytes(byteArrayOf(1, 2, 3))
        val q2File = File(OnlineExamV2AutosaveStore.essayPagesDir(context, "stu-1", "att-99", "q-2"), "p1.jpg")
        q2File.writeBytes(byteArrayOf(4, 5, 6))

        var session = PersistedExamSessionV2(
            studentId = "stu-1",
            targetId = "t-99",
            assessmentId = "a-99",
            attemptId = "att-99",
            idempotencyKey = "idem-99",
            currentQuestionIndex = 1,
        )
        session = OnlineExamV2AutosaveStore.updateQuestionDraft(session, "q-mcq") {
            it.copy(selectedOptionId = "opt-b", flaggedForReview = true)
        }
        session = OnlineExamV2AutosaveStore.updateQuestionDraft(session, "q-1") {
            it.copy(
                essayPages = listOf(
                    EssayAnswerPage("p1", "q-1", q1File.absolutePath, 1),
                    EssayAnswerPage("p2", "q-1", q1File.absolutePath, 2),
                ),
            )
        }
        session = OnlineExamV2AutosaveStore.updateQuestionDraft(session, "q-2") {
            it.copy(essayPages = listOf(EssayAnswerPage("p3", "q-2", q2File.absolutePath, 1)))
        }
        OnlineExamV2AutosaveStore.save(context, session)

        val restored = OnlineExamV2AutosaveStore.load(context, "stu-1", "t-99")
        assertNotNull(restored)
        assertEquals(1, restored!!.currentQuestionIndex)
        assertEquals("opt-b", restored.answersByQuestionId["q-mcq"]?.selectedOptionId)
        assertEquals(StudentQuestionNavStatus.NEEDS_REVIEW, restored.answersByQuestionId["q-mcq"]?.navStatus())
        assertEquals(2, restored.answersByQuestionId["q-1"]?.essayPages?.size)
        assertEquals(1, restored.answersByQuestionId["q-2"]?.essayPages?.size)

        // Reorder within q-1 only
        val reordered = OnlineExamV2AutosaveStore.reorderEssayPage(
            restored.answersByQuestionId["q-1"]!!.essayPages,
            fromIndex = 0,
            toIndex = 1,
        )
        assertEquals(listOf("p2", "p1"), reordered.map { it.pageId })
        assertEquals(listOf(1, 2), reordered.map { it.pageOrder })

        // Do NOT delete local photos without explicit server confirmation!
        OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
            context, "stu-1", "t-99", "att-99", serverConfirmedReceipt = false,
        )
        assertTrue(q1File.exists())
        assertNotNull(OnlineExamV2AutosaveStore.load(context, "stu-1", "t-99"))

        // After server confirms receipt, clear cleanly
        OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
            context, "stu-1", "t-99", "att-99", serverConfirmedReceipt = true,
        )
        assertFalse(q1File.exists())
        assertNull(OnlineExamV2AutosaveStore.load(context, "stu-1", "t-99"))
    }

    @Test
    fun `attempt result strictly gates finalApprovedScore on APPROVED status`() {
        val pending = StudentOnlineAssessmentAttemptResultV2Dto(
            attemptId = "att-1",
            status = "PENDING_REVIEW",
            provisionalScore = 7.0,
            finalScore = 19.0,
            maxScore = 20.0,
        ).toDomain()
        assertFalse(pending.isApproved)
        assertEquals(7.0, pending.provisionalMcqScore)
        assertNull(pending.finalApprovedScore)

        val approved = StudentOnlineAssessmentAttemptResultV2Dto(
            attemptId = "att-1",
            status = "APPROVED",
            provisionalScore = 7.0,
            finalScore = 19.0,
            maxScore = 20.0,
        ).toDomain()
        assertTrue(approved.isApproved)
        assertEquals(19.0, approved.finalApprovedScore)
    }

    @Test
    fun `incomplete answer key suppresses all provisional MCQ score metrics but keeps pending manual count`() {
        val result = StudentOnlineAssessmentAttemptResultV2Dto(
            attemptId = "att-key-incomplete",
            status = "PENDING_REVIEW",
            provisionalScore = 12.0,
            mcqAutoScore = 12.0,
            finalScore = 20.0,
            maxScore = 30.0,
            gradingStatus = "ANSWER_KEY_INCOMPLETE",
            mcqKeyValid = false,
            mcqCorrectCount = 4,
            mcqIncorrectCount = 1,
            mcqUnansweredCount = 2,
            unansweredCount = 3,
            pendingManualCount = 2,
            gradedMaxScore = 15.0,
        ).toDomain()

        assertTrue(result.isAnswerKeyIncomplete)
        assertNull(result.provisionalMcqScore)
        assertNull(result.displayedScore)
        assertNull(result.gradedMaxScore)
        assertNull(result.mcqCorrectCount)
        assertNull(result.mcqIncorrectCount)
        assertNull(result.mcqUnansweredCount)
        assertEquals(2, result.pendingManualCount)
        assertEquals(3, result.unansweredCount)
        assertFalse(result.isApproved)
        assertNull(result.finalApprovedScore)
    }

    @Test
    fun `question nav status distinguishes unanswered, answered, images, and flagged`() {
        assertEquals(StudentQuestionNavStatus.UNANSWERED, QuestionAnswerDraft("q1").navStatus())
        assertEquals(StudentQuestionNavStatus.ANSWERED, QuestionAnswerDraft("q1", selectedOptionId = "o1").navStatus())
        assertEquals(StudentQuestionNavStatus.ANSWERED, QuestionAnswerDraft("q1", shortAnswerText = "إجابة").navStatus())
        assertEquals(
            StudentQuestionNavStatus.HAS_IMAGES,
            QuestionAnswerDraft("q1", essayPages = listOf(EssayAnswerPage("p1", "q1", "/tmp/a.jpg", 1))).navStatus(),
        )
        assertEquals(
            StudentQuestionNavStatus.NEEDS_REVIEW,
            QuestionAnswerDraft("q1", selectedOptionId = "o1", flaggedForReview = true).navStatus(),
        )
    }
}
