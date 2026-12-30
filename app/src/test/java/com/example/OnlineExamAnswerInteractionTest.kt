package com.example

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.MadarTheme
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.core.util.PersistedExamDraft
import com.example.data.AtRestCipher
import com.example.data.ExamV2CryptoProvider
import com.example.data.MadarNetworkMonitor
import com.example.domain.model.ExamSubmitReason
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionOptionV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.QuestionAnswerDraft
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.student.EssayAnswerSection
import com.example.presentation.screens.student.StudentOnlineExamSessionScreen
import com.example.presentation.state.StudentDashboardUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class OnlineExamAnswerInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var persistenceExecutor: ExecutorService
    private lateinit var mainHandler: Handler
    private lateinit var cipher: ThreadRecordingCipher
    private lateinit var studentId: String
    private lateinit var targetId: String
    private lateinit var attemptId: String
    private lateinit var idempotencyKey: String

    private val syncSnapshots = CopyOnWriteArrayList<List<QuestionAnswerDraft>>()
    private var recreateExamScreen: (() -> Unit)? = null
    private var completeDeferredSubmitSave: ((Result<Unit>) -> Unit)? = null
    private var deferredSubmitSnapshot: PersistedExamSessionV2? = null

    private class ThreadRecordingCipher : AtRestCipher {
        val encryptThreads = CopyOnWriteArrayList<Thread>()

        override fun encrypt(plainText: ByteArray): ByteArray {
            encryptThreads += Thread.currentThread()
            return plainText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }

        override fun decrypt(cipherText: ByteArray): ByteArray =
            cipherText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        studentId = "student-ui-${UUID.randomUUID()}"
        targetId = "exam-ui-${UUID.randomUUID()}"
        attemptId = UUID.randomUUID().toString()
        idempotencyKey = UUID.randomUUID().toString()
        syncSnapshots.clear()
        context.getSharedPreferences("madar_exam_v2_autosave", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("madar_online_attempts_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
        cipher = ThreadRecordingCipher()
        ExamV2CryptoProvider.setTestCiphers(cipher, cipher)
        MadarNetworkMonitor.setOnlineForTest(false)
        mainHandler = Handler(Looper.getMainLooper())
        persistenceExecutor = Executors.newSingleThreadExecutor()
        OnlineAttemptPersistence.saveExamDraft(
            context = context,
            studentId = studentId,
            targetId = targetId,
            draft = PersistedExamDraft(
                idempotencyKey = idempotencyKey,
                attemptId = attemptId,
                startedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    @After
    fun tearDown() {
        persistenceExecutor.shutdown()
        persistenceExecutor.awaitTermination(5, TimeUnit.SECONDS)
        OnlineExamFocusController.deactivate(context)
        MadarNetworkMonitor.setOnlineForTest(null)
        ExamV2CryptoProvider.resetTestCiphers()
        context.getSharedPreferences("madar_exam_v2_autosave", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("madar_online_attempts_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun questions(): List<OnlineQuestionV2> = listOf(
        OnlineQuestionV2(
            questionId = "q-1",
            questionNumber = 1,
            questionType = OnlineQuestionType.MCQ,
            prompt = "ما ناتج 2 + 2؟",
            maxScore = 2.0,
            options = listOf(
                OnlineQuestionOptionV2("opt-a", "أربعة"),
                OnlineQuestionOptionV2("opt-b", "خمسة"),
            ),
        ),
        OnlineQuestionV2(
            questionId = "q-2",
            questionNumber = 2,
            questionType = OnlineQuestionType.MCQ,
            prompt = "ما ناتج 3 + 3؟",
            maxScore = 2.0,
            options = listOf(
                OnlineQuestionOptionV2("opt-c", "ستة"),
                OnlineQuestionOptionV2("opt-d", "سبعة"),
            ),
        ),
    )

    private fun assessment(
        questionList: List<OnlineQuestionV2> = questions(),
        lastAttemptStatus: String? = "IN_PROGRESS",
    ) = OnlineAssessmentV2(
        targetId = targetId,
        assessmentId = "assessment-ui",
        teacherId = "teacher-ui",
        title = "اختبار تفاعلي تجريبي",
        startsAt = "2026-01-01T00:00:00Z",
        maxScore = questionList.sumOf { it.maxScore },
        attemptsCount = 1,
        maxAttempts = 1,
        lastAttemptId = attemptId,
        lastAttemptStatus = lastAttemptStatus,
        questions = questionList,
    )

    private fun renderExam(
        questionList: List<OnlineQuestionV2> = questions(),
        lastAttemptStatus: String? = "IN_PROGRESS",
        onSubmit: (ExamSubmitReason, List<QuestionAnswerDraft>) -> Unit = { _, _ -> },
        confirmOnSubmit: Boolean = false,
        onResultOpened: (String) -> Unit = {},
        deferSubmitSnapshotPersistence: Boolean = false,
    ) {
        composeRule.setContent {
            var screenGeneration by remember { mutableIntStateOf(0) }
            SideEffect { recreateExamScreen = { screenGeneration++ } }
            key(screenGeneration) {
                MadarTheme(isRtl = true) {
                    StudentOnlineExamSessionScreen(
                    targetId = targetId,
                    uiState = StudentDashboardUiState(
                        boundStudentId = studentId,
                        onlineAssessmentsV2 = ScreenUiState.Success(
                            listOf(assessment(questionList, lastAttemptStatus)),
                        ),
                    ),
                    onSubmitAnswer = { _, _ -> },
                    onDismissNotice = {},
                    onExitSession = {},
                    onOpenResult = onResultOpened,
                    onPersistSessionV2 = { snapshot, onComplete ->
                        if (deferSubmitSnapshotPersistence &&
                            !snapshot.submissionConfirmed &&
                            !snapshot.submissionReason.isNullOrBlank()
                        ) {
                            // Hold only the frozen pre-submit snapshot so the test can prove the
                            // server submit waits for its durable acknowledgement.
                            deferredSubmitSnapshot = snapshot
                            completeDeferredSubmitSave = onComplete
                        } else if (deferSubmitSnapshotPersistence && snapshot.submissionConfirmed) {
                            // The post-submit receipt is acknowledged immediately by this test
                            // double. Persistence/encryption itself is covered by dedicated tests;
                            // do not queue a second handler round-trip that can outlive Compose
                            // disposal and obscure the result-navigation assertion.
                            onComplete(Result.success(Unit))
                        } else {
                            // A single IO writer mirrors the production serialized persistence
                            // boundary without coupling Compose UI tests to ViewModel Main scheduling.
                            persistenceExecutor.execute {
                                val result = OnlineExamV2AutosaveStore.save(context.applicationContext, snapshot)
                                mainHandler.post { onComplete(result) }
                            }
                        }
                    },
                    onClearSessionV2 = { sid, target, attempt ->
                        val clear = {
                            OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
                                context = context.applicationContext,
                                studentId = sid,
                                targetId = target,
                                attemptId = attempt,
                                serverConfirmedReceipt = true,
                            )
                            OnlineAttemptPersistence.clearExamDraft(context.applicationContext, sid, target)
                        }
                        if (deferSubmitSnapshotPersistence) {
                            // This test exercises the submit/result boundary, not executor ordering.
                            // Keep its confirmed cleanup synchronous so no callback can target a
                            // terminated test executor after Compose disposes the screen.
                            clear()
                        } else {
                            // Other UI tests retain the serialized IO cleanup behavior.
                            persistenceExecutor.execute { clear() }
                        }
                    },
                    onSyncDraftV2 = { _, _, answers ->
                        syncSnapshots += answers
                    },
                    onSubmitExamV2 = { _, _, _, reason, answers, _, onConfirmed, onPending ->
                        onSubmit(reason, answers)
                        if (confirmOnSubmit) onConfirmed(attemptId) else onPending()
                    },
                    )
                }
            }
        }
    }

    @Test
    fun tenMcqAnswersAreSubmittedOnceAndOpenTheResultAfterServerConfirmation() {
        val tenQuestions = (1..10).map { number ->
            OnlineQuestionV2(
                questionId = "ten-q-$number",
                questionNumber = number,
                questionType = OnlineQuestionType.MCQ,
                prompt = "السؤال رقم $number",
                maxScore = 1.0,
                options = listOf(
                    OnlineQuestionOptionV2("ten-a-$number", "اختيار أ"),
                    OnlineQuestionOptionV2("ten-b-$number", "اختيار ب"),
                ),
            )
        }
        var submitCalls = 0
        var submittedAnswers: List<QuestionAnswerDraft> = emptyList()
        var openedAttemptId: String? = null
        renderExam(
            questionList = tenQuestions,
            confirmOnSubmit = true,
            onResultOpened = { openedAttemptId = it },
            deferSubmitSnapshotPersistence = true,
            onSubmit = { reason, answers ->
                assertEquals(ExamSubmitReason.MANUAL, reason)
                submitCalls++
                submittedAnswers = answers
            },
        )
        composeRule.waitUntil(10_000) {
            OnlineExamV2AutosaveStore.load(context, studentId, targetId) != null
        }

        for (number in 1..10) {
            composeRule.onNodeWithTag("exam_mcq_option_ten-b-$number", useUnmergedTree = true)
                .performClick()
            if (number < 10) {
                composeRule.onNodeWithTag("exam_next_question_btn").performClick()
            }
        }

        composeRule.onNodeWithTag("exam_session_submit_btn").performClick()
        composeRule.onNodeWithTag("exam_session_confirm_submit_btn").performClick()

        // The server RPC must wait for the encrypted snapshot's successful completion.
        assertEquals(0, submitCalls)
        val frozen = requireNotNull(deferredSubmitSnapshot)
        assertEquals("MANUAL", frozen.submissionReason)
        assertEquals(10, frozen.answersByQuestionId.size)
        assertEquals((1..10).map { "ten-q-$it" }.toSet(), frozen.answersByQuestionId.keys.toSet())
        composeRule.runOnIdle { completeDeferredSubmitSave?.invoke(Result.success(Unit)) }

        composeRule.waitUntil(10_000) { submitCalls == 1 && openedAttemptId == attemptId }
        assertEquals(10, submittedAnswers.size)
        assertEquals(10, submittedAnswers.map { it.questionId }.distinct().size)
        assertEquals((1..10).map { "ten-q-$it" }, submittedAnswers.map { it.questionId })
        assertTrue(submittedAnswers.all { it.selectedOptionId?.startsWith("ten-b-") == true })
        assertEquals(attemptId, openedAttemptId)
    }

    @Test
    fun submissionIsNotSentWhenEncryptedLocalSnapshotCannotBeSaved() {
        var submitCalls = 0
        renderExam(
            deferSubmitSnapshotPersistence = true,
            confirmOnSubmit = true,
            onSubmit = { _, _ -> submitCalls++ },
        )
        composeRule.waitUntil(10_000) {
            OnlineExamV2AutosaveStore.load(context, studentId, targetId) != null
        }
        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("exam_session_submit_btn").performClick()
        composeRule.onNodeWithTag("exam_session_confirm_submit_btn").performClick()

        assertEquals(0, submitCalls)
        assertTrue(deferredSubmitSnapshot != null)
        composeRule.runOnIdle {
            completeDeferredSubmitSave?.invoke(Result.failure(IOException("encrypted storage unavailable")))
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_local_save_error").fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(0, submitCalls)
        composeRule.onNodeWithTag("exam_local_save_error").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true).assertIsSelected()
    }

    @Test
    fun tappingFullMcqCardsSwitchesSingleChoiceAndSurvivesNavigationAndRecreation() {
        renderExam()
        composeRule.waitUntil(10_000) {
            OnlineExamV2AutosaveStore.load(context, studentId, targetId) != null
        }

        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true).assertIsSelected()

        composeRule.onNodeWithTag("exam_mcq_option_opt-b", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("exam_mcq_option_opt-b", useUnmergedTree = true).assertIsSelected()
        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true).assertIsNotSelected()

        composeRule.onNodeWithTag("exam_next_question_btn").performClick()
        composeRule.onNodeWithTag("exam_question_card_2").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_mcq_option_opt-d", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("exam_mcq_option_opt-d", useUnmergedTree = true).assertIsSelected()

        composeRule.onNodeWithTag("exam_prev_question_btn").performClick()
        composeRule.onNodeWithTag("exam_question_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_mcq_option_opt-b", useUnmergedTree = true).assertIsSelected()

        composeRule.waitUntil(10_000) {
            val saved = OnlineExamV2AutosaveStore.load(context, studentId, targetId)
            saved?.answersByQuestionId?.get("q-1")?.selectedOptionId == "opt-b" &&
                saved.answersByQuestionId["q-2"]?.selectedOptionId == "opt-d"
        }

        // The encrypted commit must not run on Compose's UI thread.
        assertTrue(cipher.encryptThreads.isNotEmpty())
        assertTrue(cipher.encryptThreads.none { it === Looper.getMainLooper().thread })

        // While offline, the latest draft is still stored locally and the UI's sync callback
        // receives the immutable snapshot for the outbox/queue path.
        composeRule.waitUntil(10_000) {
            syncSnapshots.lastOrNull()?.any {
                it.questionId == "q-2" && it.selectedOptionId == "opt-d"
            } == true
        }
        val syncCountBeforeReconnect = syncSnapshots.size
        MadarNetworkMonitor.setOnlineForTest(true)
        composeRule.waitUntil(10_000) {
            syncSnapshots.size > syncCountBeforeReconnect &&
                syncSnapshots.lastOrNull()?.any { it.questionId == "q-1" && it.selectedOptionId == "opt-b" } == true &&
                syncSnapshots.lastOrNull()?.any { it.questionId == "q-2" && it.selectedOptionId == "opt-d" } == true
        }

        // Change the key to dispose and recreate the complete exam session Composable.
        composeRule.runOnIdle { recreateExamScreen?.invoke() }
        composeRule.waitUntil(10_000) {
            val saved = OnlineExamV2AutosaveStore.load(context, studentId, targetId)
            saved?.answersByQuestionId?.get("q-1")?.selectedOptionId == "opt-b"
        }
        composeRule.onNodeWithTag("exam_mcq_option_opt-b", useUnmergedTree = true).assertIsSelected()
        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true).assertIsNotSelected()
        composeRule.onNodeWithTag("exam_next_question_btn").performClick()
        composeRule.onNodeWithTag("exam_mcq_option_opt-d", useUnmergedTree = true).assertIsSelected()
    }

    @Test
    fun manualSubmitSendsCurrentAnswersAndDoesNotRevealUnapprovedScore() {
        var submittedReason: ExamSubmitReason? = null
        var submittedAnswers: List<QuestionAnswerDraft> = emptyList()
        // This scenario submits an active attempt; PENDING_REVIEW is a terminal server state
        // and must not be used as the starting fixture for an editable exam session.
        renderExam(
            lastAttemptStatus = "IN_PROGRESS",
            deferSubmitSnapshotPersistence = true,
            onSubmit = { reason, answers ->
                submittedReason = reason
                submittedAnswers = answers
            },
        )
        composeRule.waitUntil(10_000) {
            OnlineExamV2AutosaveStore.load(context, studentId, targetId) != null
        }

        composeRule.onNodeWithTag("exam_mcq_option_opt-a", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        // Do not race the submission snapshot against the preceding answer autosave.
        composeRule.waitUntil(10_000) {
            OnlineExamV2AutosaveStore.load(context, studentId, targetId)
                ?.answersByQuestionId?.get("q-1")?.selectedOptionId == "opt-a"
        }
        composeRule.onNodeWithTag("exam_session_submit_btn").performClick()
        composeRule.onNodeWithTag("exam_session_confirm_submit_btn").performClick()

        // The submission must remain blocked until the encrypted frozen snapshot is acknowledged.
        assertEquals(null, submittedReason)
        val frozen = requireNotNull(deferredSubmitSnapshot)
        assertEquals("MANUAL", frozen.submissionReason)
        assertEquals("opt-a", frozen.answersByQuestionId["q-1"]?.selectedOptionId)
        composeRule.runOnIdle {
            completeDeferredSubmitSave?.invoke(Result.success(Unit))
        }
        assertEquals(ExamSubmitReason.MANUAL, submittedReason)
        assertEquals("opt-a", submittedAnswers.first { it.questionId == "q-1" }.selectedOptionId)
        composeRule.waitUntil(10_000) {
            val saved = OnlineExamV2AutosaveStore.load(context, studentId, targetId)
            saved?.pendingServerSync == true &&
                saved.answersByQuestionId["q-1"]?.selectedOptionId == "opt-a"
        }
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("exam_session_approved_score_banner").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun essayCaptureControlRemainsEnabledAndRespondsToTap() {
        var openedCamera = 0
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                EssayAnswerSection(
                    questionNumber = 3,
                    pages = emptyList(),
                    enabled = true,
                    onOpenCamera = { openedCamera++ },
                    onPreviewPage = {},
                    onDeletePage = {},
                    onMovePage = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("exam_capture_essay_btn_q3").assertIsEnabled().performClick()
        assertEquals(1, openedCamera)
    }
}
