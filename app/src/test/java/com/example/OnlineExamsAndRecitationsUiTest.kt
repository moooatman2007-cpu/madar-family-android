package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.MadarTheme
import com.example.core.util.OnlineExamFocusController
import com.example.domain.model.ChildStudent
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentQuestion
import com.example.domain.model.OnlineRecitation
import com.example.domain.model.OnlineRecitationResult
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentProfileSummary
import com.example.domain.model.TrackingStatus
import com.example.presentation.screens.academics.ExamsAndResultsScreen
import com.example.presentation.screens.student.StudentHomeScreen
import com.example.presentation.screens.student.StudentOnlineExamSessionScreen
import com.example.presentation.screens.student.StudentOnlineExamsScreen
import com.example.presentation.screens.student.StudentOnlineRecitationsScreen
import com.example.presentation.screens.student.StudentRecitationStudioScreen
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.StudentDashboardUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class OnlineExamsAndRecitationsUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() {
        OnlineExamFocusController.deactivate(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun `student home shows both online exams and recitations cards with counts and routes independently`() {
        var openedExams = 0
        var openedRecitations = 0
        var openedQuestionRecitations = 0

        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-1",
            profile = ScreenUiState.Success(
                StudentProfileSummary(
                    id = "stu-1",
                    fullName = "أحمد علي",
                    email = "ahmed@example.com",
                    studentCode = "ST-101",
                    gradeLevel = "الصف الأول الثانوي",
                    schoolName = "مدرسة النور",
                    avatarColorIndex = 0,
                    trackingStatus = TrackingStatus.ON_TRACK,
                    teachersCount = 2,
                    pendingHomeworkCount = 1,
                    upcomingExamsCount = 1,
                    todayAttendanceLabel = "حاضر",
                    isPreviewMode = false,
                ),
            ),
            onlineAssessments = ScreenUiState.Success(
                listOf(
                    OnlineAssessment(
                        targetId = "exam-1",
                        assessmentId = "a-1",
                        teacherId = "t-1",
                        teacherName = "أ. محمد حسن",
                        title = "اختبار الجبر الشهري",
                        subject = "الرياضيات",
                        startsAt = "2026-01-01T09:00:00Z",
                        maxScore = 20.0,
                        targetStatus = "PUBLISHED",
                        attemptsCount = 0,
                        maxAttempts = 1,
                    ),
                ),
            ),
            onlineRecitations = ScreenUiState.Success(
                listOf(
                    OnlineRecitation(
                        targetId = "rec-1",
                        recitationId = "r-1",
                        teacherId = "t-2",
                        teacherName = "أ. خالد إبراهيم",
                        subjectName = "القرآن الكريم",
                        title = "تسميع سورة تبارك",
                        contentReference = "الآيات 1-10",
                        maxScore = 10.0,
                        targetStatus = "NOT_RECORDED",
                    ),
                    OnlineRecitation(
                        targetId = "rec-2",
                        recitationId = "r-2",
                        teacherId = "t-2",
                        subjectName = "القرآن الكريم",
                        title = "تسميع سورة القلم",
                        contentReference = "الآيات 1-12",
                        maxScore = 10.0,
                        targetStatus = "RECORDED",
                        lastAttemptStatus = "RECORDED",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentHomeScreen(
                    uiState = uiState,
                    isPreviewMode = false,
                    onOpenNotifications = {},
                    onOpenTeacherDetails = {},
                    onOpenSchedule = {},
                    onOpenHomework = {},
                    onOpenExams = {},
                    onOpenReports = {},
                    onOpenAttendance = {},
                    onOpenAnnouncements = {},
                    onRetry = {},
                    onOpenOnlineExams = { openedExams++ },
                    onOpenOnlineRecitations = { openedRecitations++ },
                    onOpenQuestionRecitations = { openedQuestionRecitations++ },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen").performScrollToNode(hasTestTag("student_home_online_exams_card"))
        composeRule.onNodeWithTag("student_home_online_exams_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_audio_recitations_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_question_recitations_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_online_exams_card").assertTextContains("1")
        composeRule.onNodeWithTag("student_home_audio_recitations_card").assertTextContains("2")

        composeRule.onNodeWithTag("student_home_online_exams_card").performClick()
        composeRule.onNodeWithTag("student_home_audio_recitations_card").performClick()
        composeRule.onNodeWithTag("student_home_question_recitations_card").performClick()

        assertEquals(1, openedExams)
        assertEquals(1, openedRecitations)
        assertEquals(1, openedQuestionRecitations)
    }

    @Test
    fun `online recitations screen strictly hides unapproved scores and shows approved scores only`() {
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-1",
            onlineRecitations = ScreenUiState.Success(
                listOf(
                    OnlineRecitation(
                        targetId = "rec-pending",
                        recitationId = "r-1",
                        teacherId = "t-1",
                        teacherName = "أ. سارة",
                        subjectName = "القرآن",
                        title = "تسميع قيد المراجعة",
                        contentReference = "سورة الفجر",
                        maxScore = 20.0,
                        targetStatus = "RECORDED",
                        lastAttemptStatus = "RECORDED",
                        approvedScore = 17.0,
                        teacherNote = "ملاحظة لا يجب أن تظهر",
                    ),
                    OnlineRecitation(
                        targetId = "rec-approved",
                        recitationId = "r-2",
                        teacherId = "t-1",
                        teacherName = "أ. سارة",
                        subjectName = "القرآن",
                        title = "تسميع معتمد",
                        contentReference = "سورة الغاشية",
                        maxScore = 20.0,
                        targetStatus = "APPROVED",
                        lastAttemptStatus = "APPROVED",
                        approvedScore = 19.5,
                        teacherNote = "ممتاز جداً",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineRecitationsScreen(
                    uiState = uiState,
                    onOpenStudio = {},
                    onRefresh = {},
                    onDismissNotice = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("recitation_approved_score_rec-pending").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("student_online_recitations_list").performScrollToNode(hasTestTag("recitation_hidden_score_notice_rec-pending"))
        composeRule.onNodeWithTag("recitation_hidden_score_notice_rec-pending").assertIsDisplayed()
        composeRule.onNodeWithTag("student_online_recitations_list").performScrollToNode(hasTestTag("recitation_approved_score_rec-approved"))
        composeRule.onNodeWithTag("recitation_approved_score_rec-approved").assertIsDisplayed()
        composeRule.onNodeWithTag("recitation_approved_note_rec-approved", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `online exam session activates focus mode banner and displays questions cleanly`() {
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-1",
            onlineAssessments = ScreenUiState.Success(
                listOf(
                    OnlineAssessment(
                        targetId = "exam-focus-1",
                        assessmentId = "a-1",
                        teacherId = "t-1",
                        teacherName = "أ. طارق",
                        title = "امتحان الفيزياء",
                        subject = "الفيزياء",
                        startsAt = "2026-01-01T09:00:00Z",
                        maxScore = 10.0,
                        timeLimitMinutes = 30,
                        targetStatus = "PUBLISHED",
                        attemptsCount = 0,
                        maxAttempts = 1,
                        questions = listOf(
                            OnlineAssessmentQuestion(
                                id = "q1",
                                questionNumber = 1,
                                questionType = "ESSAY",
                                prompt = "اذكر قانون نيوتن الثاني.",
                                maxScore = 10.0,
                            ),
                        ),
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineExamSessionScreen(
                    targetId = "exam-focus-1",
                    uiState = uiState,
                    onSubmitAnswer = { _, _ -> },
                    onDismissNotice = {},
                    onExitSession = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("exam_focus_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_session_timer_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_question_card_1").assertIsDisplayed()
        assertTrue(OnlineExamFocusController.isExamFocusActive(ApplicationProvider.getApplicationContext()))
    }

    @Test
    fun `online exams screen shows approved score only after approval`() {
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-1",
            onlineAssessments = ScreenUiState.Success(
                listOf(
                    OnlineAssessment(
                        targetId = "ex-pending",
                        assessmentId = "a-1",
                        teacherId = "t-1",
                        teacherName = "أ. نادر",
                        title = "اختبار غير معتمد",
                        subject = "العلوم",
                        startsAt = "2026-01-01T09:00:00Z",
                        maxScore = 15.0,
                        targetStatus = "PUBLISHED",
                        attemptsCount = 1,
                        maxAttempts = 1,
                        lastAttemptStatus = "SUBMITTED",
                        lastScore = 12.0,
                    ),
                    OnlineAssessment(
                        targetId = "ex-approved",
                        assessmentId = "a-2",
                        teacherId = "t-1",
                        teacherName = "أ. نادر",
                        title = "اختبار معتمد",
                        subject = "العلوم",
                        startsAt = "2026-01-01T09:00:00Z",
                        maxScore = 15.0,
                        targetStatus = "PUBLISHED",
                        attemptsCount = 1,
                        maxAttempts = 1,
                        lastAttemptStatus = "APPROVED",
                        lastScore = 14.0,
                    ),
                ),
            ),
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

        assertEquals(0, composeRule.onAllNodesWithTag("online_exam_approved_score_ex-pending").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("student_online_exams_list").performScrollToNode(hasTestTag("online_exam_approved_score_ex-approved"))
        composeRule.onNodeWithTag("online_exam_approved_score_ex-approved").assertIsDisplayed()
    }

    @Test
    fun `recitation studio displays record button timer and audio file picker`() {
        val uiState = StudentDashboardUiState(
            boundStudentId = "stu-1",
            onlineRecitations = ScreenUiState.Success(
                listOf(
                    OnlineRecitation(
                        targetId = "rec-studio-1",
                        recitationId = "r-1",
                        teacherId = "t-1",
                        teacherName = "أ. يوسف",
                        subjectName = "القرآن",
                        title = "تسميع سورة الإنسان",
                        contentReference = "الآيات 1-15",
                        maxScore = 20.0,
                        targetStatus = "NOT_RECORDED",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentRecitationStudioScreen(
                    targetId = "rec-studio-1",
                    uiState = uiState,
                    onStartRecitationAttempt = { _, _, _ -> },
                    onSubmitRecitation = { _, _, _, _, _, _, _, _ -> },
                    onDismissNotice = {},
                    onClearSessionState = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recitation_studio_timer").assertIsDisplayed()
        composeRule.onNodeWithTag("recitation_record_btn").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("recitation_pick_audio_btn"))
        composeRule.onNodeWithTag("recitation_pick_audio_btn").assertIsDisplayed()
    }

    @Test
    fun `parent exams screen displays only approved online recitation results`() {
        val parentState = ParentDashboardUiState(
            children = ScreenUiState.Success(
                listOf(
                    ChildStudent(
                        id = "child-1",
                        fullName = "أحمد علي",
                        gradeLevel = "الأول الثانوي",
                        schoolName = "مدرسة النور",
                        avatarColorIndex = 0,
                        trackingStatus = TrackingStatus.ON_TRACK,
                        teachersCount = 1,
                        pendingHomeworkCount = 0,
                        upcomingExamsCount = 0,
                        todayAttendanceLabel = "حاضر",
                        absenceCountThisMonth = 0,
                        lastActivityText = "لا توجد غيابات",
                    ),
                ),
            ),
            exams = ScreenUiState.Success(
                listOf(
                    ExamResult(
                        id = "ex-1",
                        studentId = "child-1",
                        teacherId = "t-1",
                        teacherName = "أ. أحمد",
                        subjectName = "الرياضيات",
                        accentIndex = 0,
                        title = "اختبار الفصل",
                        dateLabel = "2026-01-01",
                        status = ExamStatus.GRADED,
                        score = 18.0,
                        maxScore = 20.0,
                    ),
                ),
            ),
            onlineRecitationResults = ScreenUiState.Success(
                listOf(
                    OnlineRecitationResult(
                        attemptId = "att-pending",
                        targetId = "t-1",
                        recitationId = "r-1",
                        subjectName = "القرآن",
                        title = "غير معتمد",
                        score = 12.0,
                        maxScore = 20.0,
                        status = "RECORDED",
                    ),
                    OnlineRecitationResult(
                        attemptId = "att-approved",
                        targetId = "t-2",
                        recitationId = "r-2",
                        subjectName = "القرآن",
                        title = "تسميع معتمد لولي الأمر",
                        score = 19.0,
                        maxScore = 20.0,
                        teacherNote = "حفظ ممتاز",
                        status = "APPROVED",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                ExamsAndResultsScreen(
                    studentId = "child-1",
                    uiState = parentState,
                    onRetry = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("parent_approved_recitation_card_att-pending").fetchSemanticsNodes().size)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("parent_approved_recitation_card_att-approved"))
        composeRule.onNodeWithTag("parent_approved_recitation_card_att-approved").assertIsDisplayed()
        composeRule.onNodeWithText("تسميع معتمد لولي الأمر").assertIsDisplayed()
    }
}
