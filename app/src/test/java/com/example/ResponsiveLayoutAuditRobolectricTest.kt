package com.example

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveLayoutAuditRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `audit inventory covers all 43 screens`() {
        assertEquals(43, ResponsiveScreenId.entries.size)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `all 43 screens render without horizontal overflow at 320dp across fontScales and themes`() {
        runFullScreenMatrix(expectedWidthDp = 320)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `all 43 screens render without horizontal overflow at 360dp across fontScales and themes`() {
        runFullScreenMatrix(expectedWidthDp = 360)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `all 43 screens render without horizontal overflow at 411dp across fontScales and themes`() {
        runFullScreenMatrix(expectedWidthDp = 411)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `child profile 5 tabs notifications 2 tabs and schedule daily mode fit at 320dp 1_5x`() {
        val authState = ResponsiveAuditFixtures.buildAuthUiState()
        var parentState by mutableStateOf(ResponsiveAuditFixtures.buildParentUiState())
        val studentState = ResponsiveAuditFixtures.buildStudentUiState()
        var activeScreen by mutableStateOf(ResponsiveScreenId.CHILD_PROFILE)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.5f, darkTheme = false, isRtl = true) {
                RenderAuditScreen(
                    screen = activeScreen,
                    darkTheme = false,
                    authState = authState,
                    parentState = parentState,
                    studentState = studentState,
                )
            }
        }
        composeRule.settleFrames()

        val failures = mutableListOf<String>()

        // ChildProfileScreen 5 tabs
        for (tabIndex in 0..4) {
            val tag = "child_tab_$tabIndex"
            if (composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
                composeRule.settleFrames(400L)
            }
            failures += composeRule.collectHorizontalOverflowIssues(
                expectedWidthDp = 320,
                contextLabel = "CHILD_PROFILE/tab=$tabIndex@320dp/1.5x",
            )
        }

        // NotificationsCenterScreen both tabs
        activeScreen = ResponsiveScreenId.NOTIFICATIONS_CENTER
        composeRule.settleFrames()
        for (tag in listOf("notif_tab_alerts", "notif_tab_family_activity")) {
            if (composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
                composeRule.settleFrames(400L)
            }
            failures += composeRule.collectHorizontalOverflowIssues(
                expectedWidthDp = 320,
                contextLabel = "NOTIFICATIONS_CENTER/$tag@320dp/1.5x",
            )
        }

        // ScheduleScreen daily mode (weekly mode already checked in matrix)
        parentState = parentState.copy(scheduleWeeklyMode = false)
        activeScreen = ResponsiveScreenId.SCHEDULE
        composeRule.settleFrames()
        failures += composeRule.collectHorizontalOverflowIssues(
            expectedWidthDp = 320,
            contextLabel = "SCHEDULE/daily@320dp/1.5x",
        )

        assertTrue(
            "Found ${failures.size} sub-tab/mode layout issue(s):\n${failures.take(40).joinToString("\n")}",
            failures.isEmpty(),
        )
    }

    private fun runFullScreenMatrix(expectedWidthDp: Int) {
        val authState = ResponsiveAuditFixtures.buildAuthUiState()
        val parentState = ResponsiveAuditFixtures.buildParentUiState()
        val studentState = ResponsiveAuditFixtures.buildStudentUiState()

        var activeScreen by mutableStateOf(ResponsiveScreenId.SPLASH)
        var fontScale by mutableStateOf(1.0f)
        var darkTheme by mutableStateOf(false)
        var observedScreen: ResponsiveScreenId? = null
        var observedFontScale = 0f
        var observedDark: Boolean? = null

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = fontScale, darkTheme = darkTheme, isRtl = true) {
                observedScreen = activeScreen
                observedFontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                observedDark = darkTheme
                RenderAuditScreen(
                    screen = activeScreen,
                    darkTheme = darkTheme,
                    authState = authState,
                    parentState = parentState,
                    studentState = studentState,
                )
            }
        }
        composeRule.settleFrames(1400L)

        val fontScales = listOf(1.0f, 1.3f, 1.5f)
        val themes = listOf(false, true)
        val failures = mutableListOf<String>()
        var verifiedCount = 0

        for (screen in ResponsiveScreenId.entries) {
            for (scale in fontScales) {
                for (dark in themes) {
                    val label = "${screen.name}@${expectedWidthDp}dp/${scale}x/${if (dark) "dark" else "light"}"
                    try {
                        composeRule.runOnUiThread {
                            activeScreen = screen
                            fontScale = scale
                            darkTheme = dark
                        }
                        val advance = if (screen == ResponsiveScreenId.SPLASH) 1300L else 500L
                        composeRule.settleFrames(advance)
                        if (observedScreen != screen || observedFontScale != scale || observedDark != dark) {
                            failures += "$label: STALE RENDER observed=($observedScreen, ${observedFontScale}x, dark=$observedDark)"
                            continue
                        }
                        verifiedCount++
                        failures += composeRule.collectHorizontalOverflowIssues(
                            expectedWidthDp = expectedWidthDp,
                            contextLabel = label,
                        )
                    } catch (t: Throwable) {
                        failures += "$label: EXCEPTION ${t::class.simpleName}: ${t.message}"
                    }
                }
            }
        }

        assertEquals(43 * 3 * 2, verifiedCount)

        assertTrue(
            "Found ${failures.size} responsive layout issue(s) at ${expectedWidthDp}dp:\n" +
                failures.take(60).joinToString("\n") +
                if (failures.size > 60) "\n... and ${failures.size - 60} more" else "",
            failures.isEmpty(),
        )
    }
}
