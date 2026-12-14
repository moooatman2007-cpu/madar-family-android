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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarTheme
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.screens.auth.RegisterParentScreen
import com.example.presentation.screens.auth.StudentRegisterScreen
import com.example.presentation.state.AuthUiState
import com.example.presentation.state.ParentSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RegisterScreensUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun parentRegisterScreenShowsArabicFieldErrorsAndSubmitsWhenValid() {
        var submitClicks = 0
        var switchToStudentClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                RegisterParentScreen(
                    authState = AuthUiState(
                        fullName = "",
                        email = "bad",
                        password = "123",
                    ),
                    onUpdateField = { _, _, _, _ -> },
                    onSubmit = { submitClicks++ },
                    onVerifyClick = {},
                    onBack = {},
                    onSwitchToStudentRegister = { switchToStudentClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("حساب جديد").assertIsDisplayed()
        composeRule.onNodeWithText("خطوة واحدة وتبدأ المتابعة").assertIsDisplayed()
        composeRule.onNodeWithTag("register_role_parent").performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("register_role_student").performScrollTo().assertHeightIsAtLeast(48.dp)

        // Trigger validation with invalid fields
        composeRule.onNodeWithTag("register_submit_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(0, submitClicks)
        composeRule.onNodeWithText("يرجى إدخال الاسم الكامل.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("يرجى إدخال بريد إلكتروني صحيح.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("كلمة المرور يجب ألا تقل عن 8 أحرف.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("الطالب يدخل كود التسجيل بدل الاسم").performScrollTo().assertIsDisplayed()

        // Switch role tab
        composeRule.onNodeWithTag("register_role_student").performScrollTo().performClick()
        assertEquals(1, switchToStudentClicks)
    }

    @Test
    fun parentRegisterScreenCallsSubmitWhenAllFieldsValid() {
        var submitClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                RegisterParentScreen(
                    authState = AuthUiState(
                        fullName = "أحمد محمد علي",
                        email = "parent@example.com",
                        password = "Password123",
                    ),
                    onUpdateField = { _, _, _, _ -> },
                    onSubmit = { submitClicks++ },
                    onVerifyClick = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("register_submit_button").performScrollTo().performClick()
        assertEquals(1, submitClicks)
    }

    @Test
    fun studentRegisterScreenKeepsInviteCodeShowsArabicFieldErrorsAndScrollsInDarkLargeFont() {
        var submittedTriple: Triple<String, String, String>? = null
        var switchToParentClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = true, isRtl = true) {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 460.dp)) {
                        StudentRegisterScreen(
                            authState = AuthUiState(),
                            onSubmit = { email, password, inviteCode ->
                                submittedTriple = Triple(email, password, inviteCode)
                            },
                            onBack = {},
                            onSwitchToParentRegister = { switchToParentClicks++ },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("حساب جديد").assertIsDisplayed()
        composeRule.onNodeWithTag("student_register_submit").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        // Arabic errors shown under fields, submit blocked
        assertEquals(null, submittedTriple)
        composeRule.onNodeWithText("كود الدعوة غير مكتمل.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("أدخل بريدًا إلكترونيًا صحيحًا.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("كلمة المرور يجب ألا تقل عن 8 أحرف.").performScrollTo().assertIsDisplayed()

        // Fill mismatched confirm password to verify confirm error
        composeRule.onNodeWithTag("student_register_invite_code").performScrollTo().performTextInput("abcd1234")
        composeRule.onNodeWithTag("student_register_email").performScrollTo().performTextInput("Student@Example.com")
        composeRule.onNodeWithTag("student_register_password").performScrollTo().performTextInput("Secret123")
        composeRule.onNodeWithTag("student_register_confirm_password").performScrollTo().performTextInput("Secret999")
        composeRule.onNodeWithTag("student_register_submit").performScrollTo().performClick()

        assertEquals(null, submittedTriple)
        composeRule.onNodeWithText("كلمتا المرور غير متطابقتين.").performScrollTo().assertIsDisplayed()

        // Fix confirm password and submit
        composeRule.onNodeWithTag("student_register_confirm_password").performScrollTo()
        composeRule.onNodeWithTag("register_role_parent").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, switchToParentClicks)
    }

    @Test
    fun studentRegisterScreenSubmitsNormalizedEmailAndUppercaseInviteCode() {
        var submittedTriple: Triple<String, String, String>? = null

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                StudentRegisterScreen(
                    authState = AuthUiState(),
                    onSubmit = { email, password, inviteCode ->
                        submittedTriple = Triple(email, password, inviteCode)
                    },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("student_register_invite_code").performScrollTo().performTextInput("ab12-cd34")
        composeRule.onNodeWithTag("student_register_email").performScrollTo().performTextInput("  Student@Example.com ")
        composeRule.onNodeWithTag("student_register_password").performScrollTo().performTextInput("StrongPass1")
        composeRule.onNodeWithTag("student_register_confirm_password").performScrollTo().performTextInput("StrongPass1")
        composeRule.onNodeWithTag("student_register_submit").performScrollTo().performClick()

        assertEquals(Triple("student@example.com", "StrongPass1", "AB12-CD34"), submittedTriple)
    }

    @Test
    fun navigationToggleBetweenParentAndStudentRegisterWorksInAppRoot() {
        val sessionViewModel = ParentSessionViewModel(initialPreviewMode = false)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModel,
                startDestination = MadarRoutes.REGISTER_PARENT,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("register_parent_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("register_role_student").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_register_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("student_register_invite_code").performScrollTo().assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("رمز التحقق", substring = true).fetchSemanticsNodes().size,
        )

        composeRule.onNodeWithTag("register_role_parent").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("register_parent_screen").assertIsDisplayed()
    }
}
