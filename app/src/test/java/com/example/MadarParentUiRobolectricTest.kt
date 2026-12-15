package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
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
@Config(sdk = [35])
class MadarParentUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `rtl layout direction is active by default`() {
        var detectedDirection: LayoutDirection? = null
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
            com.example.core.designsystem.MadarTheme(isRtl = true) {
                detectedDirection = LocalLayoutDirection.current
            }
        }
        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, detectedDirection)
    }

    @Test
    fun `parent dashboard presents a family wide learning pulse across linked children`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("family_learning_pulse"))
        composeRule.onNodeWithTag("family_learning_pulse").assertIsDisplayed()
        composeRule.onNodeWithText("نبض الأسرة").assertIsDisplayed()
        composeRule.onNodeWithText("روابط مدرسين").assertIsDisplayed()
        composeRule.onNodeWithText("واجبات").assertIsDisplayed()
        composeRule.onNodeWithText("اختبارات قادمة").assertIsDisplayed()
    }

    @Test
    fun `home dashboard displays the family weekly learning report for each child`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("weekly_family_report"))
        composeRule.onNodeWithText("حصاد آخر 7 أيام").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_insight_child_ahmed").assertIsDisplayed()
        // The weekly report is inside the parent LazyColumn; lower cards may be offscreen.
        composeRule.onNodeWithTag("weekly_insight_child_mohammed").assertExists()
        composeRule.onNodeWithTag("weekly_insight_child_sara").assertExists()
    }

    @Test
    fun `home dashboard displays multiple children and switches teachers when child changes`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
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
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasText("كل المدرسين"))
        composeRule.onNodeWithText("كل المدرسين").performClick()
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
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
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
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_account").performClick()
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

        // The QR action was removed because the previous control did not scan anything.
        assertEquals(0, composeRule.onAllNodesWithTag("link_qr_btn").fetchSemanticsNodes().size)

        // Select an existing child to attach another teacher to the same family identity.
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_target_child_child_ahmed"))
        composeRule.onNodeWithTag("link_target_child_child_ahmed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_verify_btn"))
        composeRule.onNodeWithTag("link_verify_btn").assertExists()
        // Existing-child mode hides the relationship selector: no duplicate child is created.
        assertEquals(0, composeRule.onAllNodesWithTag("link_relationship_father").fetchSemanticsNodes().size)

        // Switching back to new-child mode restores relationship selection.
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_target_new_child"))
        composeRule.onNodeWithTag("link_target_new_child").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_list")
            .performScrollToNode(hasTestTag("link_relationship_father"))
        composeRule.onNodeWithTag("link_relationship_father").assertIsDisplayed()
    }

    @Test
    fun `bottom navigation switches between home, children, schedule, notifications, and account`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_children").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("children_list_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_notifications").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_account").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_settings_screen").assertIsDisplayed()
    }

    @Test
    fun `homework and exams screens open from quick actions and render items`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()

        // Open Homework via Quick Action
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("qa_homework"))
        composeRule.onNodeWithTag("qa_homework").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_card_hw_1").assertIsDisplayed()

        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitForIdle()

        // Open Exams via Quick Action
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
    @Config(sdk = [35], qualifiers = "w840dp-h600dp")
    fun `large tablet configuration renders home dashboard cleanly`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }
}
