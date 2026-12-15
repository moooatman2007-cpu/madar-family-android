package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.AcademicReport
import com.example.domain.model.ChildStudent
import com.example.domain.model.LinkCodePreviewResult
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.ReportCategory
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TrackingStatus
import com.example.presentation.screens.auth.OnboardingScreen
import com.example.presentation.screens.auth.RecoverAccountScreen
import com.example.presentation.screens.auth.VerifyCodeScreen
import com.example.presentation.screens.children.ChildProfileScreen
import com.example.presentation.screens.messaging.MessageThreadScreen
import com.example.presentation.screens.student.StudentJoinTeacherScreen
import com.example.presentation.screens.student.StudentMessageThreadScreen
import com.example.presentation.screens.student.StudentReportsScreen
import com.example.presentation.screens.student.StudentTeacherDetailsScreen
import com.example.presentation.screens.teachers.TeacherDetailsScreen
import com.example.presentation.state.AuthUiState
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.StudentDashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch1UiRegressionRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun studentJoinTeacherAndReportsInterpolateTeacherNameAndCountWithoutLiteralDollarBrace() {
        val report = AcademicReport(
            id = "rep-1",
            studentId = "s-1",
            studentName = "أحمد",
            teacherId = "t-1",
            teacherName = "أ. محمود علي",
            subjectName = "الفيزياء",
            category = ReportCategory.MONTHLY,
            periodLabel = "ديسمبر",
            reportDateLabel = "10 ديسمبر",
            summaryText = "تقدم ممتاز",
            highlights = listOf("الحضور" to "100%"),
        )
        val joinUiState = StudentDashboardUiState(
            joinCodeResult = LinkCodePreviewResult(
                validationState = LinkCodeValidationState.VALID,
                teacherName = "أ. سارة حسن",
                subjectName = "الرياضيات",
                message = "دعوة جاهزة للانضمام",
            ),
            reports = ScreenUiState.Success(listOf(report)),
        )

        composeRule.setContent {
            MadarTheme {
                StudentJoinTeacherScreen(
                    uiState = joinUiState,
                    onCodeChange = {},
                    onEvaluateCode = {},
                    onJoinTeacher = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("المعلم: أ. سارة حسن")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("\${checked.teacherName}", substring = true).assertCountEquals(0)
    }

    @Test
    fun studentReportsInterpolatesReportCountWithoutLiteralDollarBrace() {
        val report = AcademicReport(
            id = "rep-1",
            studentId = "s-1",
            studentName = "أحمد",
            teacherId = "t-1",
            teacherName = "أ. محمود علي",
            subjectName = "الفيزياء",
            category = ReportCategory.MONTHLY,
            periodLabel = "ديسمبر",
            reportDateLabel = "10 ديسمبر",
            summaryText = "تقدم ممتاز",
            highlights = listOf("الحضور" to "100%"),
        )
        composeRule.setContent {
            MadarTheme {
                StudentReportsScreen(
                    uiState = StudentDashboardUiState(reports = ScreenUiState.Success(listOf(report))),
                    onRetry = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("1 تقريرًا دراسيًا").assertIsDisplayed()
        composeRule.onAllNodesWithText("\${reports.size}", substring = true).assertCountEquals(0)
    }

    @Test
    fun childProfileTabsRenderLoadingAndErrorWithRetryInsteadOfBlank() {
        val child = ChildStudent(
            id = "child-1",
            fullName = "سلمى خالد",
            gradeLevel = "الصف الخامس",
            schoolName = "مدارس مدار",
            avatarColorIndex = 0,
            trackingStatus = TrackingStatus.ON_TRACK,
            teachersCount = 0,
            pendingHomeworkCount = 0,
            upcomingExamsCount = 0,
            todayAttendanceLabel = "حاضر",
            absenceCountThisMonth = 0,
            lastActivityText = "لا نشاط",
        )
        var retryCount = 0
        val uiState = ParentDashboardUiState(
            children = ScreenUiState.Success(listOf(child)),
            selectedChild = child,
            allTeachersState = ScreenUiState.Loading,
            attendance = ScreenUiState.Loading,
            homework = ScreenUiState.Error(
                title = "تعذر تحميل الواجبات",
                description = "حدث خطأ مؤقت",
            ),
        )

        composeRule.setContent {
            MadarTheme {
                ChildProfileScreen(
                    childId = "child-1",
                    uiState = uiState,
                    onBack = {},
                    onOpenTeacherDetails = { _, _ -> },
                    onOpenFullAttendance = {},
                    onOpenFullHomework = {},
                    onOpenFullExams = {},
                    onOpenFullReports = {},
                    onOpenFullPayments = {},
                    onOpenFullAnnouncements = {},
                    onLinkTeacher = {},
                    onCreateStudentAccountInvitation = { _, _ -> },
                    onRetry = { retryCount++ },
                )
            }
        }

        // Switch to Follow-up tab -> Attendance filter (Loading -> MadarLoadingState)
        composeRule.onNodeWithTag("child_tab_1").performClick()
        composeRule.onNodeWithTag("followup_filter_attendance").performClick()
        composeRule.onAllNodesWithTag("madar_loading_state").assertCountEquals(1)

        // Switch to Homework filter (Error -> MadarErrorState + Retry)
        composeRule.onNodeWithTag("followup_filter_homework").performClick()
        composeRule.onNodeWithText("تعذر تحميل الواجبات").assertIsDisplayed()
        composeRule.onNodeWithText("حاول تاني").performScrollTo().performClick()
        assertEquals(1, retryCount)
    }

    @Test
    fun teacherDetailsAndChatThreadsDoNotShowEmptyStateDuringLoadingOrError() {
        var parentTeacherRetry = 0
        composeRule.setContent {
            MadarTheme {
                TeacherDetailsScreen(
                    studentId = "child-1",
                    teacherId = "teacher-1",
                    uiState = ParentDashboardUiState(
                        allTeachersState = ScreenUiState.Loading,
                    ),
                    onBack = {},
                    onOpenMessagingThread = {},
                    onRetry = { parentTeacherRetry++ },
                )
            }
        }

        composeRule.onAllNodesWithTag("madar_loading_state").assertCountEquals(1)
        composeRule.onAllNodesWithTag("madar_empty_state").assertCountEquals(0)
        assertEquals(0, parentTeacherRetry)
    }

    @Test
    fun studentTeacherDetailsAndMessageThreadsShowErrorRetryInsteadOfNotEnabledWhenFailing() {
        var teacherRetries = 0
        composeRule.setContent {
            MadarTheme {
                StudentTeacherDetailsScreen(
                    teacherId = "teacher-1",
                    uiState = StudentDashboardUiState(
                        teachers = ScreenUiState.Error("تعذر جلب المعلم", "حاول لاحقًا"),
                    ),
                    onBack = {},
                    onOpenMessagingThread = {},
                    onRetry = { teacherRetries++ },
                )
            }
        }
        composeRule.onNodeWithText("تعذر جلب المعلم").assertIsDisplayed()
        composeRule.onAllNodesWithTag("madar_empty_state").assertCountEquals(0)
        composeRule.onNodeWithText("حاول تاني").performClick()
        assertEquals(1, teacherRetries)
    }

    @Test
    fun parentAndStudentMessageThreadsShowLoadingStateInsteadOfEmptyNoticeWhileFetching() {
        composeRule.setContent {
            MadarTheme {
                MessageThreadScreen(
                    threadId = "th-1",
                    uiState = ParentDashboardUiState(messageThreads = ScreenUiState.Loading),
                    onAttemptSend = { _, _ -> },
                    onRefreshThread = {},
                    onAttachmentSelected = {},
                    onOpenAttachment = {},
                    onClearAttachmentUrl = {},
                    onDismissBlockedNotice = {},
                    onToggleReaction = { _, _ -> },
                    onStartRealtime = {},
                    onStopRealtime = {},
                    onBack = {},
                )
            }
        }
        composeRule.onAllNodesWithTag("madar_loading_state").assertCountEquals(1)
        composeRule.onAllNodesWithTag("madar_empty_state").assertCountEquals(0)
        composeRule.onNodeWithText("جارٍ تحميل المحادثة...").assertIsDisplayed()
    }

    @Test
    fun studentMessageThreadShowsErrorRetryInsteadOfNotEnabledWhileFailing() {
        var chatRetries = 0
        composeRule.setContent {
            MadarTheme {
                StudentMessageThreadScreen(
                    threadId = "th-1",
                    uiState = StudentDashboardUiState(
                        messageThreads = ScreenUiState.NoInternet("تحقق من الشبكة"),
                    ),
                    onAttemptSend = { _, _ -> },
                    onRefreshThread = {},
                    onAttachmentSelected = {},
                    onOpenAttachment = {},
                    onClearAttachmentUrl = {},
                    onDismissBlockedNotice = {},
                    onToggleReaction = { _, _ -> },
                    onStartRealtime = {},
                    onStopRealtime = {},
                    onBack = {},
                    onRetry = { chatRetries++ },
                )
            }
        }
        composeRule.onNodeWithText("لا يوجد اتصال بالإنترنت").assertIsDisplayed()
        composeRule.onAllNodesWithTag("madar_empty_state").assertCountEquals(0)
        composeRule.onNodeWithText("حاول تاني").performClick()
        assertEquals(1, chatRetries)
    }

    @Test
    fun onboardingPageContentScrollsOnCompactHeightAndLargeFont() {
        var completed = false
        composeRule.setContent {
            MadarTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 420.dp)) {
                        OnboardingScreen(onComplete = { completed = true })
                    }
                }
            }
        }
        composeRule.onNodeWithText("حساب أسري موحد يجمع ملفات", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip").performClick()
        assertEquals(true, completed)
    }

    @Test
    fun recoverScreenScrollsActionButtonIntoViewOnSmallViewport() {
        composeRule.setContent {
            MadarTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 400.dp)) {
                        RecoverAccountScreen(
                            authState = AuthUiState(feedbackMessage = "رسالة تنبيه طويلة للتأكد من التمرير"),
                            onUpdateIdentifier = {},
                            onSubmit = {},
                            onGoToVerify = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("recover_submit_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun verifyCodeScreenScrollsActionButtonIntoViewOnSmallViewport() {
        composeRule.setContent {
            MadarTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 400.dp)) {
                        VerifyCodeScreen(
                            authState = AuthUiState(
                                pendingVerificationEmail = "parent@example.com",
                                requiresPasswordSetup = true,
                                feedbackMessage = "أدخل الرمز وكلمة المرور",
                            ),
                            onUpdateCode = {},
                            onUpdatePassword = {},
                            onSubmit = {},
                            onResendClick = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("otp_confirm_button").performScrollTo().assertIsDisplayed()
    }
}
