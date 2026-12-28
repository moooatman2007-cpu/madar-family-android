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
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarTheme
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.screens.auth.SignInScreen
import com.example.presentation.screens.auth.StudentSignInScreen
import com.example.presentation.state.AuthUiState
import com.example.presentation.state.ParentSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SignInScreensUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun parentSignInScreenMatchesDesignAndTriggersAllCallbacksInLightRtl() {
        var submitClicks = 0
        var recoverClicks = 0
        var verifyClicks = 0
        var createAccountClicks = 0
        var backClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                SignInScreen(
                    authState = AuthUiState(
                        feedbackTitle = "تم إنشاء الحساب",
                        feedbackMessage = "تم إنشاء الحساب بنجاح. أرسلنا رمز التحقق إلى بريدك.",
                    ),
                    onUpdateField = { _, _ -> },
                    onSubmit = { submitClicks++ },
                    onRecoverClick = { recoverClicks++ },
                    onVerifyClick = { verifyClicks++ },
                    onEnterPreviewMode = {},
                    onBack = { backClicks++ },
                    onCreateAccountClick = { createAccountClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("أهلًا بعودتك").assertIsDisplayed()
        composeRule.onNodeWithText("سجّل دخولك كولي أمر").assertIsDisplayed()
        composeRule.onNodeWithTag("signin_identifier_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("signin_password_input").performScrollTo().assertIsDisplayed()

        // Stale OTP verification message must NEVER appear on SignInScreen
        assertEquals(
            0,
            composeRule.onAllNodesWithText("رمز التحقق", substring = true).fetchSemanticsNodes().size,
        )

        composeRule.onNodeWithTag("top_bar_back").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("signin_recover_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("signin_verify_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("signin_create_account").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(1, backClicks)
        assertEquals(1, recoverClicks)
        assertEquals(1, submitClicks)
        assertEquals(1, verifyClicks)
        assertEquals(1, createAccountClicks)
    }

    @Test
    fun parentSignInScreenDisplaysLegitimateLoginErrors() {
        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                SignInScreen(
                    authState = AuthUiState(
                        feedbackTitle = "بيانات ناقصة",
                        feedbackMessage = "يرجى إدخال البريد الإلكتروني أو رقم الجوال وكلمة المرور.",
                    ),
                    onUpdateField = { _, _ -> },
                    onSubmit = {},
                    onRecoverClick = {},
                    onVerifyClick = {},
                    onCreateAccountClick = {},
                    onEnterPreviewMode = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("بيانات ناقصة").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("يرجى إدخال البريد الإلكتروني أو رقم الجوال وكلمة المرور.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun studentSignInScreenSuppressesOtpAndScrollsInDarkCompactLargeFontViewport() {
        var submitClicks = 0
        var recoverClicks = 0
        var registerClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = true, isRtl = true) {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.6f)) {
                    Box(modifier = Modifier.size(320.dp, 460.dp)) {
                        StudentSignInScreen(
                            authState = AuthUiState(
                                feedbackTitle = "تم إرسال رمز التحقق",
                                feedbackMessage = "يرجى التأكد من البريد وإدخال رمز التحقق كاملاً.",
                            ),
                            onUpdateField = { _, _ -> },
                            onSubmit = { submitClicks++ },
                            onRecoverClick = { recoverClicks++ },
                            onRegisterClick = { registerClicks++ },
                            onEnterStudentPreviewMode = {},
                            onEnterStudentEmptyProductionMode = {},
                            onBack = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("أهلًا بعودتك").assertIsDisplayed()
        composeRule.onNodeWithText("سجّل دخولك كطالب").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("رمز التحقق", substring = true).fetchSemanticsNodes().size,
        )

        composeRule.onNodeWithTag("student_signin_identifier_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("student_signin_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("student_signin_recover_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("student_signin_submit_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("student_register_open_button").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(1, recoverClicks)
        assertEquals(1, submitClicks)
        assertEquals(1, registerClicks)
    }

    @Test
    fun navigationBackFromVerifyCodeToSignInClearsOtpFeedback() {
        val sessionViewModel = ParentSessionViewModel(
            authContract = createUiTestAuthContract(),
            initialPreviewMode = false,
        )
        sessionViewModel.updateAuthField(identifier = "parent@example.com")
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModel,
                startDestination = MadarRoutes.SIGN_IN,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("signin_verify_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otp_confirm_button").performScrollTo().assertIsDisplayed()

        // Generate OTP feedback message while on VERIFY_CODE
        sessionViewModel.submitVerifyCode()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("يرجى التأكد من البريد وإدخال رمز التحقق كاملاً.").performScrollTo().assertIsDisplayed()

        // Navigate back to SIGN_IN
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("signin_screen").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("signin_screen").assertIsDisplayed()
        assertNull(sessionViewModel.authState.value.feedbackMessage)
        assertEquals(
            0,
            composeRule.onAllNodesWithText("رمز التحقق", substring = true).fetchSemanticsNodes().size,
        )

        // Verify footer "أنشئ حساب" navigates to REGISTER_PARENT
        composeRule.onNodeWithTag("signin_create_account").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("register_submit_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun signInFlowDisplaysLoadingErrorsAndNavigatesToHomeOnSuccess() {
        var deferredResult: kotlinx.coroutines.CompletableDeferred<com.example.domain.model.ScreenUiState<com.example.domain.model.ParentAccount>>? = null
        val fakeAuth = object : com.example.domain.repository.AuthContract {
            override suspend fun signIn(
                identifier: String,
                password: String,
            ): com.example.domain.model.ScreenUiState<com.example.domain.model.ParentAccount> {
                val pending = kotlinx.coroutines.CompletableDeferred<com.example.domain.model.ScreenUiState<com.example.domain.model.ParentAccount>>()
                deferredResult = pending
                return pending.await()
            }

            override suspend fun signInStudent(
                identifier: String,
                password: String,
            ): com.example.domain.model.ScreenUiState<com.example.domain.model.VerifiedAccountSession> =
                com.example.domain.model.ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun registerParent(
                fullName: String,
                email: String,
                phone: String,
                password: String,
            ): com.example.domain.model.ScreenUiState<com.example.domain.model.ParentAccount> =
                com.example.domain.model.ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun requestPasswordReset(identifier: String): com.example.domain.model.ScreenUiState<String> =
                com.example.domain.model.ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun resendOtpCode(email: String): com.example.domain.model.ScreenUiState<String> =
                com.example.domain.model.ScreenUiState.Success("unused")

            override suspend fun verifyOtpCode(email: String, code: String): com.example.domain.model.ScreenUiState<Boolean> =
                com.example.domain.model.ScreenUiState.Success(true)
        }

        val sessionVm = ParentSessionViewModel(authContract = fakeAuth)
        sessionVm.updateAuthField(identifier = "parent@example.com", password = "password123")

        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = MadarRoutes.SIGN_IN,
            )
        }
        composeRule.waitForIdle()

        // Tap Sign In -> enters loading state on button
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(true, sessionVm.authState.value.isSubmitting)

        // Complete with NoInternet -> displays Arabic network error banner (never placeholder text)
        checkNotNull(deferredResult).complete(com.example.domain.model.ScreenUiState.NoInternet())
        composeRule.waitForIdle()
        composeRule.onNodeWithText("لا يوجد اتصال بالإنترنت").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("جاهزة للربط", substring = true).fetchSemanticsNodes().size)

        // Retry and complete with unactivated account -> displays "الحساب غير مفعّل"
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        checkNotNull(deferredResult).complete(
            com.example.data.remote.MadarErrorMapper.mapException(
                RuntimeException("Email not confirmed"),
                "تعذر تسجيل الدخول",
            ),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الحساب غير مفعّل").performScrollTo().assertIsDisplayed()

        // Retry and complete with Success -> navigates directly to Home Dashboard
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        checkNotNull(deferredResult).complete(
            com.example.domain.model.ScreenUiState.Success(
                com.example.domain.model.ParentAccount(
                    id = "parent-1",
                    fullName = "ولي الأمر",
                    email = "parent@example.com",
                    phone = "",
                    roleLabel = "ولي أمر موثق",
                    isPreviewMode = true,
                ),
            ),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }

    @Test
    fun restoredSessionOnSplashSkipsOnboardingAndEntersHomeDirectly() {
        val sessionVm = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = MadarRoutes.SPLASH,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen").assertIsDisplayed()
    }
}
