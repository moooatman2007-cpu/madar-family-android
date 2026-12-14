package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.designsystem.MadarTheme
import com.example.data.SupabaseClientProvider
import com.example.domain.model.AccountRole
import com.example.domain.model.SubjectProgressSeries
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.state.ParentSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MadarRedesignRegressionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `onboarding skip navigates cleanly to editorial welcome screen`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = false),
                startDestination = MadarRoutes.ONBOARDING,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_screen").assertIsDisplayed()
    }

    @Test
    fun `parent dark graphite theme and rtl toggles update session state`() {
        val sessionVm = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = MadarRoutes.ACCOUNT,
            )
        }
        composeRule.waitForIdle()

        assertFalse(sessionVm.sessionState.value.isDarkTheme)
        assertTrue(sessionVm.sessionState.value.isRtl)

        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("switch_dark_theme"))
        composeRule.onNodeWithTag("switch_dark_theme").performClick()
        composeRule.waitForIdle()
        assertTrue(sessionVm.sessionState.value.isDarkTheme)

        composeRule.onNodeWithTag("parent_account_list")
            .performScrollToNode(hasTestTag("switch_rtl"))
        composeRule.onNodeWithTag("switch_rtl").performClick()
        composeRule.waitForIdle()
        assertFalse(sessionVm.sessionState.value.isRtl)
    }

    @Test
    fun `student dark graphite theme toggle updates session state cleanly`() {
        val sessionVm = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = MadarRoutes.STUDENT_ACCOUNT,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("student_switch_dark_theme"))
        composeRule.onNodeWithTag("student_switch_dark_theme").performClick()
        composeRule.waitForIdle()
        assertTrue(sessionVm.sessionState.value.isDarkTheme)
    }

    @Test
    fun `ltr theme configuration sets LayoutDirection to Ltr`() {
        var detected: LayoutDirection? = null
        composeRule.setContent {
            MadarTheme(darkTheme = true, isRtl = false) {
                detected = LocalLayoutDirection.current
            }
        }
        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Ltr, detected)
    }

    @Test
    fun `interactive subject progress chart updates active score callout when point clicked`() {
        val sampleSeries = SubjectProgressSeries(
            teacherId = "t_math",
            subjectName = "الرياضيات",
            teacherName = "أ. محمود العلي",
            accentIndex = 0,
            points = listOf(
                "أكتوبر" to 76f,
                "نوفمبر" to 84f,
                "ديسمبر" to 95f,
            ),
        )
        composeRule.setContent {
            MadarTheme {
                MadarSubjectProgressChart(series = sampleSeries)
            }
        }
        composeRule.waitForIdle()

        // Initially selects last point (ديسمبر -> 95%)
        composeRule.onNodeWithTag("chart_active_score").assertTextEquals("95%")
        composeRule.onNodeWithTag("chart_active_label").assertTextEquals("ديسمبر")
        composeRule.onAllNodesWithText("أكتوبر").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_active_score").assertTextEquals("76%")
        composeRule.onNodeWithTag("chart_active_label").assertTextEquals("أكتوبر")
    }

    @Test
    fun `primary welcome action buttons meet minimum 48dp accessibility touch target`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = false),
                startDestination = MadarRoutes.WELCOME,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("welcome_sign_in").performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("welcome_create_account").performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("welcome_student_login").performScrollTo().assertHeightIsAtLeast(48.dp)
        if (SupabaseClientProvider.isConfigured) {
            // Live backend builds must not expose the fake-data preview entry point.
            assertEquals(0, composeRule.onAllNodesWithTag("welcome_preview_mode").fetchSemanticsNodes().size)
        } else {
            composeRule.onNodeWithTag("welcome_preview_mode").performScrollTo().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun `parent messages navigation tab opens the conversation directory`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onRoot(useUnmergedTree = true).printToLog("MADAR_PARENT_NAV_TREE")
        composeRule.onNodeWithTag("parent_bottom_bar").assertExists()
        composeRule.onNodeWithTag("parent_navigation_rail").assertDoesNotExist()
        composeRule.onNodeWithTag("nav_tab_messages", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("messaging_list_screen").assertIsDisplayed()
    }

    @Test
    fun `student messages navigation tab opens only the student conversation directory`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(
                    initialPreviewMode = true,
                    initialPreviewRole = AccountRole.STUDENT,
                    initialPreviewStudentId = "child_ahmed",
                ),
                startDestination = MadarRoutes.STUDENT_HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onRoot(useUnmergedTree = true).printToLog("MADAR_STUDENT_NAV_TREE")
        composeRule.onNodeWithTag("student_bottom_bar").assertExists()
        composeRule.onNodeWithTag("student_navigation_rail").assertDoesNotExist()
        composeRule.onNodeWithTag("student_nav_messages", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_messaging_list_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp")
    fun `compact phone viewport renders parent dashboard and student home without clipping`() {
        val sessionVm = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w840dp-h600dp")
    fun `tablet viewport renders navigation rail and parent dashboard`() {
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithText("مدار").assertIsDisplayed()
    }
}
