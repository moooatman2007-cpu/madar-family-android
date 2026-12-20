package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.AccountRole
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.state.ParentSessionViewModel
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
        composeRule.onNodeWithTag("student_study_hub_list")
            .performScrollToNode(hasTestTag("student_study_resources_group"))
        composeRule.onNodeWithTag("student_study_resources_group").assertIsDisplayed()
        composeRule.onNodeWithTag("student_study_teachers").assertIsDisplayed()

        composeRule.onNodeWithTag("student_study_hub_list")
            .performScrollToNode(hasTestTag("student_study_planner"))
        composeRule.onNodeWithTag("student_study_planner").assertIsDisplayed()
        composeRule.onNodeWithTag("student_study_weekly_goals").assertIsDisplayed()

        composeRule.onNodeWithTag("student_study_hub_list")
            .performScrollToNode(hasTestTag("student_study_hero"))
        composeRule.onNodeWithTag("student_study_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_schedule_screen").assertIsDisplayed()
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
    }
}
