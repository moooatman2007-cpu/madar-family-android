package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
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
class StudentScreensOrganizationUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun studyHubShowsOrganizedSectionsAndOpensTheRealSchedule() {
        val session = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = session,
                startDestination = MadarRoutes.STUDENT_STUDY,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_study_hero").assertIsDisplayed()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_materials"))
        composeRule.onNodeWithTag("student_study_materials").assertIsDisplayed()
        composeRule.onNodeWithTag("student_study_teachers").assertIsDisplayed()

        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_planner"))
        composeRule.onNodeWithTag("student_study_planner").assertIsDisplayed()
        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_weekly_goals"))
        composeRule.onNodeWithTag("student_study_weekly_goals").assertIsDisplayed()

        composeRule.onNodeWithTag("student_study_hub")
            .performScrollToNode(hasTestTag("student_study_schedule"))
        composeRule.onNodeWithTag("student_study_schedule").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_schedule_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_schedule_overview").assertIsDisplayed()
        composeRule.onNodeWithTag("student_schedule_list")
            .performScrollToNode(hasTestTag("student_schedule_open_planner"))
        composeRule.onNodeWithTag("student_schedule_open_planner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_planner_screen").assertIsDisplayed()
    }

    @Test
    fun studentHomeOpensAttendanceBarcodesInlineAndHighlightsPersonalSchedule() {
        val session = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = session,
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_attendance_code_shortcut"))
        composeRule.onNodeWithTag("student_attendance_code_shortcut").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_attendance_codes_dialog").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("student_account_screen").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("student_attendance_codes_close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_home_screen")
            .performScrollToNode(hasTestTag("student_personal_schedule_card"))
        composeRule.onNodeWithTag("student_personal_schedule_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_planner_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_planner_list")
            .performScrollToNode(hasTestTag("student_planner_summary"))
        composeRule.onNodeWithTag("student_planner_summary").assertIsDisplayed()
    }

    @Test
    fun accountGroupsIdentityConnectionsPreferencesAndSecuritySeparately() {
        val session = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = session,
                startDestination = MadarRoutes.STUDENT_ACCOUNT,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_account_identity_panel").assertIsDisplayed()

        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_account_connections_group"))
        composeRule.onNodeWithTag("student_account_connections_group").assertIsDisplayed()
        composeRule.onNodeWithTag("student_settings_join_teacher").assertIsDisplayed()
        composeRule.onNodeWithTag("student_settings_messaging").assertIsDisplayed()

        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_account_preferences_group"))
        composeRule.onNodeWithTag("student_switch_dark_theme").assertIsDisplayed()
        composeRule.onNodeWithTag("student_switch_rtl").assertIsDisplayed()

        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_account_security_group"))
        composeRule.onNodeWithTag("student_settings_change_password").assertIsDisplayed()
        composeRule.onNodeWithTag("student_settings_privacy_policy").assertIsDisplayed()

        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_account_session_group"))
        assertEquals(0, composeRule.onAllNodesWithTag("student_account_developer_group").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("أدوات المعاينة").fetchSemanticsNodes().size)
    }
}
