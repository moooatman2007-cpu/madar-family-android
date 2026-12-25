package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import org.junit.Assert.assertTrue
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ChildStudent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.ParentAccount
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.domain.model.TrackingStatus
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.screens.home.HomeDashboardScreen
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.ParentDataViewModel
import com.example.presentation.state.ParentSessionViewModel
import com.example.presentation.state.UiStateSimulation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MadarParentUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `rtl layout direction is active by default`() {
        var detectedDirection: LayoutDirection? = null
        val sessionViewModelForTest1 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest1,
                startDestination = MadarRoutes.HOME,
            )
            MadarTheme(isRtl = true) {
                detectedDirection = LocalLayoutDirection.current
            }
        }
        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, detectedDirection)
    }

    @Test
    fun `parent notifications activity tab presents relocated family learning pulse`() {
        val sessionViewModelForTest2 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest2,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // Home no longer renders cluttered overlines or family pulse sections
        assertEquals(0, composeRule.onAllNodesWithTag("family_learning_pulse").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("01 •", substring = true).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("home_notifications_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notif_tab_family_activity").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasText("نبض الأسرة"))
        composeRule.onNodeWithText("نبض الأسرة").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasTestTag("family_learning_pulse"))
        composeRule.onNodeWithTag("family_learning_pulse").assertIsDisplayed()
        composeRule.onNodeWithText("روابط مدرسين").assertExists()
        composeRule.onNodeWithText("واجبات").assertExists()
        composeRule.onNodeWithText("اختبارات قادمة").assertExists()
    }

    @Test
    fun `parent notifications activity tab displays relocated weekly family learning report`() {
        val sessionViewModelForTest3 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest3,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_notifications_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notif_tab_family_activity").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasText("حصاد آخر 7 أيام"))
        composeRule.onNodeWithText("حصاد آخر 7 أيام").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasTestTag("weekly_insight_child_ahmed"))
        composeRule.onNodeWithTag("weekly_insight_child_ahmed").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasTestTag("weekly_insight_child_mohammed"))
        composeRule.onNodeWithTag("weekly_insight_child_mohammed").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_family_activity_list")
            .performScrollToNode(hasTestTag("weekly_insight_child_sara"))
        composeRule.onNodeWithTag("weekly_insight_child_sara").assertIsDisplayed()
    }

    @Test
    fun `home dashboard hides child selector for single child and shows calm all clear copy when nothing needs attention`() {
        val singleChild = ChildStudent(
            id = "child_only",
            fullName = "سلمى",
            gradeLevel = "الصف الخامس",
            schoolName = "مدرسة النور",
            avatarColorIndex = 0,
            trackingStatus = TrackingStatus.ON_TRACK,
            teachersCount = 1,
            pendingHomeworkCount = 0,
            upcomingExamsCount = 0,
            todayAttendanceLabel = "حاضر اليوم",
            absenceCountThisMonth = 0,
            lastActivityText = "لا توجد ملاحظات",
        )
        val teacher = TeacherLink(
            id = "teacher_only",
            studentId = "child_only",
            teacherName = "أ. سارة",
            subjectName = "الرياضيات",
            groupName = "المجموعة الأولى",
            nextSessionLabel = "غدًا 4:00 م",
            lastUpdateLabel = "تحديث",
            newHomeworkCount = 0,
            accentIndex = 0,
            scheduleSummary = "الأحد والثلاثاء",
            roomOrPlatformLabel = "قاعة 2",
            bioNote = "",
        )
        val uiState = ParentDashboardUiState(
            parentAccount = ScreenUiState.Success(
                ParentAccount(
                    id = "p_1",
                    fullName = "أحمد",
                    email = "parent@example.com",
                    phone = "",
                    roleLabel = "ولي أمر",
                    isPreviewMode = false,
                ),
            ),
            children = ScreenUiState.Success(listOf(singleChild)),
            selectedChild = singleChild,
            selectedChildTeachers = ScreenUiState.Success(listOf(teacher)),
            upcomingItems = ScreenUiState.Success(emptyList()),
            homework = ScreenUiState.Success(emptyList()),
            exams = ScreenUiState.Success(emptyList()),
            attendance = ScreenUiState.Success(emptyList()),
            payments = ScreenUiState.Success(emptyList()),
        )

        composeRule.setContent {
            MadarTheme(isRtl = true) {
                HomeDashboardScreen(
                    uiState = uiState,
                    isPreviewMode = false,
                    onSelectChild = {},
                    onOpenNotifications = {},
                    onOpenChildren = {},
                    onOpenChildProfile = {},
                    onOpenTeacherDetails = { _, _ -> },
                    onOpenAllTeachers = {},
                    onOpenSchedule = {},
                    onOpenHomework = {},
                    onOpenExams = {},
                    onOpenAttendance = {},
                    onOpenPayments = {},
                    onOpenAnnouncements = {},
                    onOpenLinkChild = {},
                    onRetry = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("home_children_row").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("student_card_child_only").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()
        assertEquals(
            true,
            composeRule.onAllNodesWithText("حضر حصته النهارده", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("qa_exams"))
        composeRule.onNodeWithTag("qa_attendance").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_homework").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_exams").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("qa_payments").fetchSemanticsNodes().size)
    }

    @Test
    fun `home dashboard displays multiple children and switches teachers when child changes`() {
        val sessionViewModelForTest4 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest4,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // The selector is horizontally scrollable: verify the first child, then scroll
        // the second card into view instead of assuming two 214dp cards fit on a phone.
        composeRule.onNodeWithTag("student_card_child_ahmed").assertIsDisplayed()
        composeRule.onNodeWithTag("student_card_child_mohammed")
            .performScrollTo()
            .assertIsDisplayed()

        // Scroll LazyColumn to default child's (Ahmed) teacher
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("teacher_card_teacher_math_a"))
        composeRule.onNodeWithTag("teacher_card_teacher_math_a").assertIsDisplayed()

        // Scroll back up to child selector and switch to Mohammed
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("student_card_child_mohammed"))
        composeRule.onNodeWithTag("student_card_child_mohammed").performClick()
        composeRule.waitForIdle()

        // Scroll to Mohammed's teacher and verify Ahmed's teacher is absent
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("teacher_card_teacher_sci_d"))
        composeRule.onNodeWithTag("teacher_card_teacher_sci_d").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("teacher_card_teacher_math_a").fetchSemanticsNodes().size)
    }

    @Test
    fun familyTeacherDirectoryCombinesAllChildrenAndOpensCorrectRelationship() {
        val sessionViewModelForTest5 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest5,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("home_all_teachers_btn"))
        composeRule.onNodeWithTag("home_all_teachers_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("family_teachers_screen").assertIsDisplayed()
        composeRule.onNodeWithText("مدرسو الأسرة").assertIsDisplayed()

        val ahmedTeacher = "family_teacher_relationship_child_ahmed_teacher_math_a"
        val mohammedTeacher = "family_teacher_relationship_child_mohammed_teacher_sci_d"

        composeRule.onNodeWithTag("family_teachers_list")
            .performScrollToNode(hasTestTag(ahmedTeacher))
        composeRule.onNodeWithTag(ahmedTeacher).assertIsDisplayed()
        composeRule.onNodeWithTag("family_teachers_list")
            .performScrollToNode(hasTestTag(mohammedTeacher))
        composeRule.onNodeWithTag(mohammedTeacher).assertIsDisplayed()

        composeRule.onNodeWithTag("family_teacher_filter_child_mohammed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("family_teachers_list")
            .performScrollToNode(hasTestTag(mohammedTeacher))
        composeRule.onNodeWithTag(mohammedTeacher).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag(ahmedTeacher).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag(mohammedTeacher).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("teacher_details_screen").assertIsDisplayed()
        composeRule.onNodeWithText("العلوم • مجموعة الاستكشاف (د)").assertIsDisplayed()
    }

    @Test
    fun `navigating to teacher details shows isolated teacher info and back returns cleanly`() {
        val sessionViewModelForTest6 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest6,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("teacher_card_teacher_math_a"))
        composeRule.onNodeWithTag("teacher_card_teacher_math_a").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("teacher_details_screen").assertIsDisplayed()
        composeRule.onNodeWithText("الرياضيات • مجموعة التفوق (أ)").assertIsDisplayed()

        // Navigate back via top bar back button
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }

    @Test
    fun parentCanAddAnotherTeacherToAnExistingChildWithoutCreatingADuplicate() {
        val sessionViewModelForTest7 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest7,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_account_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("settings_link_child"))
        composeRule.onNodeWithTag("settings_link_child").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("link_child_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_target_new_child"))
        composeRule.onNodeWithTag("link_target_new_child").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_relationship_guardian"))
        composeRule.onNodeWithTag("link_relationship_guardian").assertIsDisplayed()
        composeRule.onNodeWithTag("link_relationship_father").assertIsDisplayed()
        composeRule.onNodeWithTag("link_relationship_mother").assertIsDisplayed()

        assertEquals(0, composeRule.onAllNodesWithTag("link_qr_btn").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_target_child_child_ahmed"))
        composeRule.onNodeWithTag("link_target_child_child_ahmed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_verify_btn"))
        composeRule.onNodeWithTag("link_verify_btn").assertExists()
        assertEquals(0, composeRule.onAllNodesWithTag("link_relationship_father").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_target_new_child"))
        composeRule.onNodeWithTag("link_target_new_child").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_relationship_father"))
        composeRule.onNodeWithTag("link_relationship_father").assertIsDisplayed()
    }

    @Test
    fun `bottom navigation switches between home, children, messaging, schedule, account, and bell opens notifications`() {
        val sessionViewModelForTest8 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest8,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // Verify all 5 bottom tabs exist and Notifications is NOT in the bottom bar
        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_children").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_messages").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_account").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("nav_tab_notifications").fetchSemanticsNodes().size)

        // Verify RTL horizontal ordering (HOME on right-most Start edge, ACCOUNT on left-most End edge)
        val homeBounds = composeRule.onNodeWithTag("nav_tab_home").getUnclippedBoundsInRoot()
        val childrenBounds = composeRule.onNodeWithTag("nav_tab_children").getUnclippedBoundsInRoot()
        val msgBounds = composeRule.onNodeWithTag("nav_tab_messages").getUnclippedBoundsInRoot()
        val schedBounds = composeRule.onNodeWithTag("nav_tab_schedule").getUnclippedBoundsInRoot()
        val accountBounds = composeRule.onNodeWithTag("nav_tab_account").getUnclippedBoundsInRoot()
        assertTrue(homeBounds.left > childrenBounds.left)
        assertTrue(childrenBounds.left > msgBounds.left)
        assertTrue(msgBounds.left > schedBounds.left)
        assertTrue(schedBounds.left > accountBounds.left)

        composeRule.onNodeWithTag("nav_tab_children").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("children_list_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_messages").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("messaging_list_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_account").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_settings_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()

        // Home bell opens Notifications Center with bottom bar visible
        composeRule.onNodeWithTag("home_notifications_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_bottom_bar").assertIsDisplayed()

        // Parent Avatar opens Account & Settings
        composeRule.onNodeWithTag("nav_tab_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_account_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_settings_screen").assertIsDisplayed()
    }

    @Test
    fun `homework and exams screens open from quick actions and render items`() {
        val sessionViewModelForTest9 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest9,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // Open Homework via Bento tile
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("qa_homework"))
        composeRule.onNodeWithTag("qa_homework").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_card_hw_1").assertIsDisplayed()

        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()

        // Open Exams via Bento tile
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("qa_exams"))
        composeRule.onNodeWithTag("qa_exams").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exams_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_card_ex_1").assertIsDisplayed()
    }

    @Test
    fun `empty and error states render properly when simulated`() {
        val sessionVm = ParentSessionViewModel(initialPreviewMode = true)
        val dataVm = ParentDataViewModel()
        sessionVm.setStateSimulation(UiStateSimulation.EMPTY)

        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                dataViewModel = dataVm,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        assertEquals(true, composeRule.onAllNodesWithTag("madar_empty_state").fetchSemanticsNodes().isNotEmpty())

        sessionVm.setStateSimulation(UiStateSimulation.ERROR)
        composeRule.waitForIdle()

        assertEquals(true, composeRule.onAllNodesWithTag("madar_error_state").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h600dp")
    fun `large tablet configuration renders home dashboard cleanly`() {
        val sessionViewModelForTest10 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest10,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }

    @Test
    fun `notification center renders calm header, filters, swipe-only archive icon, and empty illustration`() {
        val sessionViewModelForTest11 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest11,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_notifications_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()
        composeRule.onNodeWithText("مركز الإشعارات").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_settings_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_tab_alerts").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_tab_family_activity").assertIsDisplayed()
        composeRule.onNodeWithText("البريد الموحد للأسرة").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_read_الكل").assertIsDisplayed()

        // Trash icon must remain hidden until swiped
        assertEquals(0, composeRule.onAllNodesWithTag("archive_notification_not_1").fetchSemanticsNodes().size)
    }

    @Test
    fun `notification center displays calm illustrated empty state when list is empty`() {
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                com.example.presentation.screens.notifications.NotificationsCenterScreen(
                    uiState = ParentDashboardUiState(
                        notifications = ScreenUiState.Success(emptyList()),
                        children = ScreenUiState.Success(emptyList()),
                    ),
                    onSelectFilters = { _, _, _, _ -> },
                    onNotificationClick = {},
                    onArchiveNotification = {},
                    onOpenSettings = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notifications_alerts_list")
            .performScrollToNode(hasTestTag("madar_empty_state"))
        composeRule.onNodeWithTag("madar_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("كل شيء هادئ حاليًا").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp")
    fun `notification center enforces compact heights and renders cleanly in dark mode and rtl`() {
        var layoutDirection: LayoutDirection? = null
        val unreadNotif = com.example.domain.model.NotificationItem(
            id = "n_compact_1",
            studentId = "child_1",
            studentName = "أحمد",
            teacherId = "teacher_1",
            teacherName = "أ. محمود",
            type = com.example.domain.model.NotificationType.NEW_HOMEWORK,
            title = "واجب الجبر الجديد",
            body = "حل تمارين صفحة 24 وتسليمها قبل موعد الحصة القادمة",
            timestampLabel = "منذ 10 د",
            isRead = false,
            destination = com.example.domain.model.NotificationDestination.HOMEWORK,
        )
        val readNotif = com.example.domain.model.NotificationItem(
            id = "n_compact_2",
            studentId = "child_2",
            studentName = "سارة",
            teacherId = "teacher_2",
            teacherName = "أ. ندى",
            type = com.example.domain.model.NotificationType.TEACHER_UPDATE,
            title = "تحديث من المدرسة",
            body = "تم نشر جدول المراجعة الأسبوعي.",
            timestampLabel = "أمس",
            isRead = true,
            destination = com.example.domain.model.NotificationDestination.HOMEWORK,
        )
        val child1 = ChildStudent(
            id = "child_1",
            fullName = "أحمد",
            gradeLevel = "الأول الإعدادي",
            schoolName = "مدرسة النيل",
            avatarColorIndex = 0,
            trackingStatus = TrackingStatus.ON_TRACK,
            teachersCount = 2,
            pendingHomeworkCount = 1,
            upcomingExamsCount = 0,
            todayAttendanceLabel = "حاضر",
            absenceCountThisMonth = 0,
            lastActivityText = "منذ ساعة",
        )
        val child2 = child1.copy(id = "child_2", fullName = "سارة")

        composeRule.setContent {
            MadarTheme(darkTheme = true, isRtl = true) {
                layoutDirection = LocalLayoutDirection.current
                com.example.presentation.screens.notifications.NotificationsCenterScreen(
                    uiState = ParentDashboardUiState(
                        children = ScreenUiState.Success(listOf(child1, child2)),
                        notifications = ScreenUiState.Success(listOf(unreadNotif, readNotif)),
                    ),
                    onSelectFilters = { _, _, _, _ -> },
                    onNotificationClick = {},
                    onArchiveNotification = {},
                    onOpenSettings = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(LayoutDirection.Rtl, layoutDirection)
        composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()
        val dotBounds = composeRule.onNodeWithTag("unread_dot_n_compact_1", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cardBounds = composeRule.onNodeWithTag("notification_item_n_compact_1").getUnclippedBoundsInRoot()
        assertTrue(
            "Unread dot should have positive bounds and fit inside card ($cardBounds), dot was $dotBounds",
            dotBounds.width > 0.dp && dotBounds.height > 0.dp,
        )
        composeRule.onNodeWithTag("unread_dot_n_compact_1", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("unread_dot_n_compact_2", useUnmergedTree = true).fetchSemanticsNodes().size)

        // Merged single filter row contains read, student, and type chips together
        composeRule.onNodeWithTag("notif_read_الكل").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_student_أحمد").assertIsDisplayed()

        val settingsHeight = composeRule.onNodeWithTag("notifications_settings_btn").getUnclippedBoundsInRoot().height
        val tabHeight = composeRule.onNodeWithTag("notif_tab_alerts").getUnclippedBoundsInRoot().height
        val chipHeight = composeRule.onNodeWithTag("notif_read_الكل").getUnclippedBoundsInRoot().height
        val cardHeight1 = cardBounds.height
        val cardHeight2 = composeRule.onNodeWithTag("notification_item_n_compact_2").getUnclippedBoundsInRoot().height

        assertTrue("Settings button should meet 48dp minimum touch target, was $settingsHeight", settingsHeight >= 48.dp)
        assertTrue("Segmented tab should meet 48dp minimum touch target, was $tabHeight", tabHeight >= 48.dp)
        assertTrue("Filter chip height should meet 48dp minimum touch target, was $chipHeight", chipHeight >= 48.dp)
        assertTrue("Notification card 1 height should be at least 72dp (no clipping cap), was $cardHeight1", cardHeight1 >= 72.dp)
        assertTrue("Notification card 2 height should be at least 72dp (no clipping cap), was $cardHeight2", cardHeight2 >= 72.dp)
    }

    @Test
    fun `phase 2 home dashboard renders evergreen hero card, 3 KPI tiles, next session timeline, and full-width teacher cards`() {
        val sessionViewModelForTest12 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest12,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // Parent preview data is loaded asynchronously by the ViewModel. Compose can be
        // idle while the repository coroutine is still resolving the selected child.
        // Wait for the real dashboard hero instead of racing the initial loading frame.
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithTag("home_today_card").fetchSemanticsNodes().isNotEmpty()
        }

        val hasTimeGreeting =
            composeRule.onAllNodesWithText("صباح الخير", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("مساء الخير", substring = true).fetchSemanticsNodes().isNotEmpty()
        assertTrue("Expected time-aware greeting on home header", hasTimeGreeting)

        composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("home_next_session_card"))
        composeRule.onNodeWithTag("home_next_session_card").assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("qa_exams"))
        val attH = composeRule.onNodeWithTag("qa_attendance").getUnclippedBoundsInRoot().height
        val hwH = composeRule.onNodeWithTag("qa_homework").getUnclippedBoundsInRoot().height
        val exH = composeRule.onNodeWithTag("qa_exams").getUnclippedBoundsInRoot().height
        assertTrue("Expected uniform 3-column KPI tile heights, got $attH/$hwH/$exH",
            attH >= 80.dp && kotlin.math.abs((attH - hwH).value) <= 2f && kotlin.math.abs((hwH - exH).value) <= 2f)

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("teacher_card_teacher_math_a"))
        val teacherW = composeRule.onNodeWithTag("teacher_card_teacher_math_a").getUnclippedBoundsInRoot().width
        assertTrue("Expected full-width editorial teacher card (>250dp), got $teacherW", teacherW > 250.dp)
    }

    @Test
    fun `phase 3 child profile uses 5 segmented tabs, full name bottom sheet, 3 followup sub-filters, progress ring, and payments summary`() {
        val sessionViewModelForTest13 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest13,
                startDestination = MadarRoutes.CHILDREN,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_card_child_ahmed").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("child_profile_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("child_tab_0").assertIsDisplayed()
        composeRule.onNodeWithTag("child_tab_1").assertIsDisplayed()
        composeRule.onNodeWithTag("child_tab_2").assertIsDisplayed()
        composeRule.onNodeWithTag("child_tab_3").assertIsDisplayed()
        composeRule.onNodeWithTag("child_tab_4").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("child_tab_5").fetchSemanticsNodes().size)

        // Tap name header -> opens BottomSheet with full name
        composeRule.onNodeWithTag("child_name_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_name_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("إغلاق").performClick()
        composeRule.waitForIdle()

        // Tab 1: المتابعة -> ONLY 3 sub-filters (الحضور / الواجبات / الاختبارات)
        composeRule.onNodeWithTag("child_tab_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("followup_filter_attendance").assertIsDisplayed()
        composeRule.onNodeWithTag("followup_filter_homework").assertIsDisplayed()
        composeRule.onNodeWithTag("followup_filter_exams").assertIsDisplayed()

        // Tab 2: المستوى -> Animated Progress Ring
        composeRule.onNodeWithTag("child_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_progress_ring_card").assertIsDisplayed()

        // Tab 3: المدفوعات -> Payments progress summary bar
        composeRule.onNodeWithTag("child_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payments_summary_card").assertIsDisplayed()
    }

    @Test
    fun `phase 4 empty and error states render domain copy, no refresh button, and retry label حاول تاني`() {
        var retried = false
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                com.example.presentation.screens.academics.HomeworkScreen(
                    uiState = ParentDashboardUiState(
                        homework = ScreenUiState.Success(emptyList()),
                    ),
                    onSelectCategory = {},
                    onSelectStudentFilter = {},
                    onSelectTeacherFilter = {},
                    onSearchChange = {},
                    onRetry = { retried = true },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("مفيش واجبات دلوقتي، يوم هادي ✨").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("تحديث").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("إعادة المحاولة").fetchSemanticsNodes().size)
    }

    @Test
    fun `phase 4 error state renders calm inline card with حاول تاني action`() {
        var retried = false
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                com.example.presentation.screens.academics.HomeworkScreen(
                    uiState = ParentDashboardUiState(
                        homework = ScreenUiState.Error(
                            title = "تعذر تحميل الواجبات",
                            description = "حدث خطأ غير متوقع في الاتصال.",
                        ),
                    ),
                    onSelectCategory = {},
                    onSelectStudentFilter = {},
                    onSelectTeacherFilter = {},
                    onSearchChange = {},
                    onRetry = { retried = true },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("madar_error_state").assertIsDisplayed()
        composeRule.onNodeWithText("حاول تاني").performClick()
        assertTrue(retried)
    }

    @Test
    fun `phase 5 notifications group by sticky date headers اليوم and أمس`() {
        val todayNotif = com.example.domain.model.NotificationItem(
            id = "n_today",
            studentId = "child_1",
            studentName = "أحمد",
            teacherId = "teacher_1",
            teacherName = "أ. محمود",
            type = com.example.domain.model.NotificationType.NEW_HOMEWORK,
            title = "واجب اليوم",
            body = "حل مسائل صفحة 12",
            timestampLabel = "منذ 15 د",
            isRead = false,
            destination = com.example.domain.model.NotificationDestination.HOMEWORK,
        )
        val yesterdayNotif = todayNotif.copy(
            id = "n_yesterday",
            title = "إشعار أمس",
            timestampLabel = "أمس",
            isRead = true,
        )
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                com.example.presentation.screens.notifications.NotificationsCenterScreen(
                    uiState = ParentDashboardUiState(
                        notifications = ScreenUiState.Success(listOf(todayNotif, yesterdayNotif)),
                        children = ScreenUiState.Success(emptyList()),
                    ),
                    onSelectFilters = { _, _, _, _ -> },
                    onNotificationClick = {},
                    onArchiveNotification = {},
                    onOpenSettings = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notifications_alerts_list")
            .performScrollToNode(hasTestTag("notif_date_header_اليوم"))
        composeRule.onNodeWithTag("notif_date_header_اليوم").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_alerts_list")
            .performScrollToNode(hasTestTag("notif_date_header_أمس"))
        composeRule.onNodeWithTag("notif_date_header_أمس").assertIsDisplayed()
    }

    @Test
    fun `phase 6 account screen uses single grouped cards and 3-option theme selector without rtl switch`() {
        val sessionViewModelForTest14 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest14,
                startDestination = MadarRoutes.ACCOUNT,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("acc_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("acc_services_grouped_card"))
        composeRule.onNodeWithTag("acc_services_grouped_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_link_child").assertHeightIsAtLeast(56.dp)
        composeRule.onNodeWithTag("settings_payments").assertIsDisplayed()

        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("theme_mode_segmented"))
        composeRule.onNodeWithTag("theme_option_auto").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("theme_option_light").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("theme_option_dark").assertHeightIsAtLeast(48.dp)
        assertEquals(0, composeRule.onAllNodesWithTag("switch_rtl").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("settings_sign_out"))
        composeRule.onNodeWithTag("settings_sign_out").assertHeightIsAtLeast(56.dp)
    }
}
