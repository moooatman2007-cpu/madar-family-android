package com.example

import android.content.Context
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.MadarTheme
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.data.AtRestCipher
import com.example.data.ExamV2CryptoProvider
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionOptionV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.student.StudentOnlineExamSessionScreen
import com.example.presentation.screens.student.StudentOnlineExamsScreen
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class OnlineAssessmentV2UiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class TestXorCipher(private val mask: Int) : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor mask).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    @Before
    fun setUp() {
        ExamV2CryptoProvider.setTestCiphers(TestXorCipher(0x5A), TestXorCipher(0xA5))
    }

    @After
    fun tearDown() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        OnlineExamFocusController.deactivate(ctx)
        OnlineExamV2AutosaveStore.clearAfterServerConfirmation(ctx, "stu-v2", "t-v2", "att-v2", true)
        ExamV2CryptoProvider.resetTestCiphers()
    }

    private fun sampleV2Exam(): OnlineAssessmentV2 = OnlineAssessmentV2(
        targetId = "t-v2",
        assessmentId = "a-v2",
        teacherId = "teach-1",
        teacherName = "أ. كريم",
        subject = "الرياضيات",
        title = "امتحان التفاضل الموحد",
        instructions = "أجب عن جميع الأسئلة.",
        startsAt = "2026-01-01T08:00:00Z",
        endsAt = "2099-01-01T08:00:00Z",
        timeLimitMinutes = 45,
        maxScore = 30.0,
        maxAttempts = 2,
        publicationStatus = "PUBLISHED",
        questions = listOf(
            OnlineQuestionV2(
                questionId = "q-mcq",
                questionNumber = 1,
                questionType = OnlineQuestionType.MCQ,
                prompt = "ما مشتقة x²؟",
                maxScore = 10.0,
                options = listOf(
                    OnlineQuestionOptionV2("opt-1", "2x"),
                    OnlineQuestionOptionV2("opt-2", "x"),
                ),
            ),
            OnlineQuestionV2(
                questionId = "q-short",
                questionNumber = 2,
                questionType = OnlineQuestionType.SHORT_ANSWER,
                prompt = "اكتب قاعدة السلسلة باختصار.",
                maxScore = 10.0,
            ),
            OnlineQuestionV2(
                questionId = "q-essay",
                questionNumber = 3,
                questionType = OnlineQuestionType.ESSAY,
                prompt = "أثبت النهاية الشهيرة بالتفصيل في ورقة خارجية.",
                maxScore = 10.0,
            ),
        ),
    )

    @Test
    fun `exams list hides drafts and separates provisional from final approved score`() {
        val draft = sampleV2Exam().copy(targetId = "t-draft", title = "مسودة مخفية", publicationStatus = "DRAFT")
        val provisional = sampleV2Exam().copy(
            targetId = "t-prov",
            title = "امتحان نتيجة مبدئية",
            lastAttemptStatus = "PROVISIONAL_RESULT",
            provisionalScore = 8.0,
            finalScore = 25.0,
            attemptsCount = 1,
        )
        val approved = sampleV2Exam().copy(
            targetId = "t-app",
            title = "امتحان نتيجة معتمدة",
            lastAttemptStatus = "APPROVED",
            finalScore = 28.0,
            attemptsCount = 1,
        )

        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-v2",
            onlineAssessmentsV2 = ScreenUiState.Success(listOf(draft, provisional, approved)),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamsScreen(
                    uiState = uiState,
                    onStartExam = { _, _, _ -> },
                    onOpenExamSession = {},
                    onRefresh = {},
                    onDismissNotice = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("online_exam_card_t-draft").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("online_exam_approved_score_t-prov").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("student_online_exams_list").performScrollToNode(hasTestTag("online_exam_provisional_score_t-prov"))
        composeRule.onNodeWithTag("online_exam_provisional_score_t-prov").assertIsDisplayed()

        composeRule.onNodeWithTag("student_online_exams_list").performScrollToNode(hasTestTag("online_exam_approved_score_t-app"))
        composeRule.onNodeWithTag("online_exam_approved_score_t-app").assertIsDisplayed()
    }

    @Test
    fun `question recitations use the shared assessment list without mixing exam or audio recitations`() {
        val exam = sampleV2Exam().copy(targetId = "t-exam", title = "امتحان الرياضيات")
        val questionRecitation = sampleV2Exam().copy(
            targetId = "t-question-recitation",
            title = "تسميع سورة البقرة",
            activityType = OnlineAssessmentActivityType.RECITATION,
        )
        val unknown = sampleV2Exam().copy(
            targetId = "t-unknown",
            title = "نشاط غير معروف",
            activityType = OnlineAssessmentActivityType.UNKNOWN,
        )
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-v2",
            onlineAssessmentsV2 = ScreenUiState.Success(listOf(exam, questionRecitation, unknown)),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamsScreen(
                    uiState = uiState,
                    onStartExam = { _, _, _ -> },
                    onOpenExamSession = {},
                    onRefresh = {},
                    onDismissNotice = {},
                    onBack = {},
                    activityTypeFilter = OnlineAssessmentActivityType.RECITATION,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_online_exams_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("online_exam_card_t-question-recitation").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("online_exam_card_t-exam").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("online_exam_card_t-unknown").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("التسميع الإلكتروني").assertIsDisplayed()
    }

    @Test
    fun `single question session supports MCQ select, change, flag, prev next, short answer, and navigator jump`() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-v2",
            onlineAssessmentsV2 = ScreenUiState.Success(listOf(sampleV2Exam())),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamSessionScreen(
                    targetId = "t-v2",
                    uiState = uiState,
                    onSubmitAnswer = { _, _ -> },
                    onDismissNotice = {},
                    onExitSession = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Shows ONE question at a time (Q1 visible, Q2 and Q3 NOT in tree)
        composeRule.onNodeWithTag("exam_question_card_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("exam_question_card_2").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("exam_question_card_3").fetchSemanticsNodes().size)

        // Select option 1 then change to option 2 and flag for review
        composeRule.onNodeWithTag("exam_mcq_option_opt-1").performClick()
        composeRule.onNodeWithTag("exam_mcq_option_opt-2").performClick()
        composeRule.onNodeWithTag("exam_flag_review_btn_q1").performClick()
        composeRule.onNodeWithTag("exam_flagged_badge_q1").assertIsDisplayed()

        // Move to Q2 (short answer)
        composeRule.onNodeWithTag("exam_next_question_btn").performClick()
        composeRule.onNodeWithTag("exam_question_card_2").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("exam_question_card_1").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("exam_short_answer_input_q2").performTextInput("د(هـ(س)) × هـ'(س)")

        // Open navigator sheet and jump straight to Q3 (essay)
        composeRule.onNodeWithTag("exam_open_navigator_btn").performClick()
        composeRule.onNodeWithTag("exam_question_navigator_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_nav_item_3").performClick()

        composeRule.onNodeWithTag("exam_question_card_3").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_capture_essay_btn_q3").assertIsDisplayed()

        // Verify persisted autosave kept Q1 choice + flag AND Q2 short answer!
        val saved = OnlineExamV2AutosaveStore.load(ctx, "stu-v2", "t-v2")
        assertEquals("opt-2", saved?.answersByQuestionId?.get("q-mcq")?.selectedOptionId)
        assertTrue(saved?.answersByQuestionId?.get("q-mcq")?.flaggedForReview == true)
        assertEquals("د(هـ(س)) × هـ'(س)", saved?.answersByQuestionId?.get("q-short")?.shortAnswerText)
    }

    @Test
    fun `essay question renders its own pages only and supports reorder and delete`() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val p1 = File(OnlineExamV2AutosaveStore.essayPagesDir(ctx, "stu-v2", "att-v2", "q-essay"), "p1.jpg").apply { writeBytes(byteArrayOf(1, 2)) }
        val p2 = File(OnlineExamV2AutosaveStore.essayPagesDir(ctx, "stu-v2", "att-v2", "q-essay"), "p2.jpg").apply { writeBytes(byteArrayOf(3, 4)) }

        var session = PersistedExamSessionV2(
            studentId = "stu-v2",
            targetId = "t-v2",
            assessmentId = "a-v2",
            attemptId = "att-v2",
            idempotencyKey = "idem-v2",
            currentQuestionIndex = 2,
            serverRemainingAtAnchorMs = 15 * 60_000L,
            monotonicAnchorElapsedMs = SystemClock.elapsedRealtime(),
        )
        session = OnlineExamV2AutosaveStore.updateQuestionDraft(session, "q-essay") {
            it.copy(
                essayPages = listOf(
                    EssayAnswerPage("pg-1", "q-essay", p1.absolutePath, 1, byteSize = 2048),
                    EssayAnswerPage("pg-2", "q-essay", p2.absolutePath, 2, byteSize = 4096),
                ),
            )
        }
        OnlineExamV2AutosaveStore.save(ctx, session)

        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-v2",
            onlineAssessmentsV2 = ScreenUiState.Success(listOf(sampleV2Exam())),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamSessionScreen(
                    targetId = "t-v2",
                    uiState = uiState,
                    onSubmitAnswer = { _, _ -> },
                    onDismissNotice = {},
                    onExitSession = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("exam_essay_page_row_q3_1").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_essay_page_row_q3_2").assertIsDisplayed()

        // Reorder page 1 down
        composeRule.onNodeWithTag("exam_essay_move_down_q3_1").performClick()
        composeRule.waitForIdle()
        val afterReorder = OnlineExamV2AutosaveStore.load(ctx, "stu-v2", "t-v2")
        assertEquals(listOf("pg-2", "pg-1"), afterReorder?.answersByQuestionId?.get("q-essay")?.essayPages?.map { it.pageId })

        // Delete page 1
        composeRule.onNodeWithTag("exam_essay_delete_q3_1").performClick()
        composeRule.waitForIdle()
        val afterDelete = OnlineExamV2AutosaveStore.load(ctx, "stu-v2", "t-v2")
        assertEquals(listOf("pg-1"), afterDelete?.answersByQuestionId?.get("q-essay")?.essayPages?.map { it.pageId })
    }

    @Test
    fun `timeout freezes exam and auto-submits once showing pending server confirmation banner`() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        var submitCount = 0
        val session = PersistedExamSessionV2(
            studentId = "stu-v2",
            targetId = "t-v2",
            assessmentId = "a-v2",
            attemptId = "att-v2",
            idempotencyKey = "idem-timeout",
            currentQuestionIndex = 0,
            serverRemainingAtAnchorMs = 0L,
            monotonicAnchorElapsedMs = SystemClock.elapsedRealtime() - 5_000L,
        )
        OnlineExamV2AutosaveStore.save(ctx, session)

        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-v2",
            onlineAssessmentsV2 = ScreenUiState.Success(listOf(sampleV2Exam())),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamSessionScreen(
                    targetId = "t-v2",
                    uiState = uiState,
                    onSubmitAnswer = { _, _ -> },
                    onDismissNotice = {},
                    onExitSession = {},
                    onSubmitExamV2 = { _, attemptId, _, reason, _, _, _, onPending ->
                        assertEquals("att-v2", attemptId)
                        assertEquals("AUTO_TIMEOUT", reason.wireValue)
                        submitCount++
                        onPending()
                    },
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(1, submitCount)
        composeRule.onNodeWithTag("exam_timeout_pending_banner").assertIsDisplayed()
        composeRule.onNodeWithText("انتهى الوقت • بانتظار تأكيد الخادم").assertIsDisplayed()
    }
}
