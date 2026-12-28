package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.AccountRole
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.state.ParentSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MadarStudentUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `student sign in preview opens student home with only own teachers and no siblings or payments`() {
        val sessionViewModel = ParentSessionViewModel(
            authContract = createUiTestAuthContract(),
            initialPreviewMode = false,
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModel,
                startDestination = MadarRoutes.WELCOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("welcome_screen")
            .performScrollToNode(hasTestTag("welcome_student_login"))
        composeRule.onNodeWithTag("welcome_student_login").performScrollTo().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("student_sign_in_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("student_sign_in_screen").assertIsDisplayed()

        if (com.example.data.SupabaseClientProvider.isConfigured) {
            // Real-backend builds hide fake-data entry points; inject preview mode directly for this isolated UI test.
            composeRule.onAllNodesWithTag("student_enter_preview_button").fetchSemanticsNodes().let {
                assertEquals(0, it.size)
            }
        } else {
            composeRule.onNodeWithTag("student_enter_preview_button").performScrollTo().performClick()
        }
        if (com.example.data.SupabaseClientProvider.isConfigured) sessionViewModel.enterStudentPreviewMode()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen").assertIsDisplayed()
        composeRule.onNodeWithText("أهلًا، أحمد المنصور").assertIsDisplayed()

        // Parent-only tabs & actions must NOT exist
        assertEquals(0, composeRule.onAllNodesWithTag("nav_tab_children").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("qa_payments").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("student_card_child_mohammed").fetchSemanticsNodes().size)

        // Home stays focused on the student's next action; teacher directory is grouped under Study.
        assertEquals(0, composeRule.onAllNodesWithTag("student_teachers_row").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("student_nav_study").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_teachers"))
        composeRule.onNodeWithTag("student_study_teachers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_teachers_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_teacher_card_teacher_math_a").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("student_teacher_card_teacher_sci_d").fetchSemanticsNodes().size)
    }

    @Test
    fun `student bottom navigation switches across home, teachers, schedule, notifications, and account`() {
        val sessionViewModel = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModel,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_nav_home").assertIsDisplayed()

        composeRule.onNodeWithTag("student_nav_study").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_hub").assertIsDisplayed()

        composeRule.onNodeWithTag("student_nav_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_schedule_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("student_nav_messages").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_messaging_list_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("student_nav_account").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_account_screen").assertIsDisplayed()
        // Parent-only settings must NOT exist
        assertEquals(0, composeRule.onAllNodesWithTag("settings_payments").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_family_relations").fetchSemanticsNodes().size)
    }

    @Test
    fun `student teacher details shows academic sections and strictly excludes financial payments`() {
        val sessionViewModelForTest1 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest1,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_nav_study").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_teachers"))
        composeRule.onNodeWithTag("student_study_teachers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_teacher_card_teacher_math_a").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_teacher_details_screen").assertIsDisplayed()
        composeRule.onNodeWithText("الرياضيات • مجموعة التفوق (أ)").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("المستحقات والمدفوعات", substring = true).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_teachers_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_home_screen").assertIsDisplayed()
    }

    @Test
    fun `student quick actions open homework, exams, attendance, and join teacher cleanly`() {
        val sessionViewModelForTest2 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest2,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_qa_homework"))
        composeRule.onNodeWithTag("student_qa_homework").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_homework_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_homework_list")
            .performScrollToNode(hasTestTag("student_homework_card_hw_1"))
        composeRule.onNodeWithTag("student_homework_card_hw_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("student_homework_card_hw_4").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_qa_exams"))
        composeRule.onNodeWithTag("student_qa_exams").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_exams_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_exam_results_list")
            .performScrollToNode(hasTestTag("student_exam_card_ex_1"))
        composeRule.onNodeWithTag("student_exam_card_ex_1").assertIsDisplayed()

        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_nav_study").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_join_teacher"))
        composeRule.onNodeWithTag("student_study_join_teacher").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_join_teacher_screen").assertIsDisplayed()
    }

    @Test
    fun `student opens private planner and can start adding a note or reminder`() {
        val sessionViewModelForTest3 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest3,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_nav_study").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_planner"))
        composeRule.onNodeWithTag("student_study_planner").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_planner_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_planner_list")
            .performScrollToNode(hasTestTag("student_planner_add"))
        composeRule.onNodeWithTag("student_planner_add").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("نجم جديد").assertIsDisplayed()
        composeRule.onNodeWithText("التفاصيل أو المعلومة").assertIsDisplayed()
        composeRule.onNodeWithText("منبّه قبل الموعد").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `student cannot access parent-only routes and redirects back to student home`() {
        val sessionViewModelForTest4 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest4,
                startDestination = MadarRoutes.PAYMENTS,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("payments_screen").fetchSemanticsNodes().size)
    }

    @Test
    fun `signing out from student and entering parent preview restores full multi-child parent mode cleanly`() {
        val sessionViewModel = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModel,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_nav_account").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_settings_sign_out"))
        composeRule.onNodeWithTag("student_settings_sign_out").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_screen").assertIsDisplayed()

        if (com.example.data.SupabaseClientProvider.isConfigured) {
            composeRule.onAllNodesWithTag("welcome_preview_mode").fetchSemanticsNodes().let {
                assertEquals(0, it.size)
            }
            // Preview-only test state is entered programmatically; production UI keeps this entry hidden.
            sessionViewModel.enterPreviewMode()
        } else {
            composeRule.onNodeWithTag("welcome_preview_mode").performScrollTo().performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_card_child_mohammed").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h600dp")
    fun `tablet configuration renders student home and navigation rail cleanly`() {
        val sessionViewModelForTest5 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest5,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_home_screen").assertIsDisplayed()
    }

    @Test
    fun `student notifications activity tab displays relocated academic overview and recent activity`() {
        val sessionViewModelForTest6 = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest6,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_today_card"))
        composeRule.onNodeWithTag("student_today_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_qa_attendance"))
        composeRule.onNodeWithTag("student_qa_attendance").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("student_academic_overview").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_home_notifications_btn"))
        composeRule.onNodeWithTag("student_home_notifications_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_notifications_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("st_notif_tab_activity").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_academic_overview").assertIsDisplayed()
        composeRule.onNodeWithTag("student_notifications_activity_list")
            .performScrollToNode(hasTestTag("student_recent_activity_section"))
        composeRule.onNodeWithTag("student_recent_activity_section").assertIsDisplayed()
    }
}
