package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarTheme
import com.example.presentation.screens.auth.WelcomeScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WelcomeScreenUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun welcomeScreenRendersRoleCardsAndTriggersCallbacksInLightRtlMode() {
        var parentClicks = 0
        var studentClicks = 0
        var registerClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                WelcomeScreen(
                    onSignInClick = { parentClicks++ },
                    onCreateParentAccountClick = { registerClicks++ },
                    onStudentLoginClick = { studentClicks++ },
                    onEnterPreviewMode = {},
                    onEnterEmptyProductionMode = {},
                )
            }
        }

        composeRule.onNodeWithText("مدار للأسرة").assertIsDisplayed()
        composeRule.onNodeWithText("ادخل بصفتك").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ولي الأمر").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("طالب").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("جديد هنا؟").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("أنشئ حساب").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("welcome_sign_in").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("welcome_student_login").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("welcome_create_account").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(1, parentClicks)
        assertEquals(1, studentClicks)
        assertEquals(1, registerClicks)
    }

    @Test
    fun welcomeScreenRemainsScrollableInDarkCompactLargeFontViewport() {
        composeRule.setContent {
            MadarTheme(darkTheme = true, isRtl = true) {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 460.dp)) {
                        WelcomeScreen(
                            onSignInClick = {},
                            onCreateParentAccountClick = {},
                            onStudentLoginClick = {},
                            onEnterPreviewMode = {},
                            onEnterEmptyProductionMode = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("welcome_sign_in").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_student_login").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_create_account").performScrollTo().assertIsDisplayed()
    }
}
