package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.calculateOtpCellMetrics
import com.example.core.components.normalizeOtpInput
import com.example.core.config.MadarCodeConfig
import com.example.core.designsystem.MadarTheme
import com.example.data.remote.MadarErrorMapper
import com.example.domain.model.ParentAccount
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.repository.AuthContract
import com.example.presentation.screens.auth.VerifyCodeScreen
import com.example.presentation.state.AuthUiState
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.ParentSessionViewModel
import com.example.presentation.state.StudentDashboardUiState
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OtpInputUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun sixDigitOtpRendersLtrInRtlThemeWithMinWidthAndAutoSubmitsOnce() {
        var code by mutableStateOf("")
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                Box(modifier = Modifier.width(360.dp)) {
                    OtpInput(
                        length = 6,
                        value = code,
                        onValueChange = { code = it },
                        onComplete = { submitted += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Exactly 6 boxes rendered
        for (i in 0 until 6) {
            composeRule.onNodeWithTag("otp_box_$i", useUnmergedTree = true).assertExists()
        }
        composeRule.onNodeWithTag("otp_box_6", useUnmergedTree = true).assertDoesNotExist()

        // LTR ordering and single row with >= 40dp width even in RTL theme
        val firstBounds = composeRule.onNodeWithTag("otp_box_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val lastBounds = composeRule.onNodeWithTag("otp_box_5", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Expected LTR ordering (box 0 left < box 5 left)", firstBounds.left < lastBounds.left)
        assertTrue("Expected single horizontal row", abs(firstBounds.top.value - lastBounds.top.value) < 1f)
        for (i in 0 until 6) {
            val bounds = composeRule.onNodeWithTag("otp_box_$i", useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("Box $i width ${bounds.width} must be >= 40.dp", bounds.width.value >= 39.9f)
        }

        // Entering 6 digits fills boxes LTR and fires onComplete once
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("12345")
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), submitted)

        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("6")
        composeRule.waitForIdle()
        assertEquals("123456", code)
        assertEquals(listOf("123456"), submitted)
        composeRule.onNodeWithTag("otp_box_0", useUnmergedTree = true)
            .assertContentDescriptionContains("1", substring = true)
        composeRule.onNodeWithTag("otp_box_5", useUnmergedTree = true)
            .assertContentDescriptionContains("6", substring = true)
    }

    @Test
    fun eightDigitOtpRendersEightBoxesSingleRowAndAutoSubmitsOnEighthDigit() {
        var code by mutableStateOf("")
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                Box(modifier = Modifier.width(360.dp)) {
                    OtpInput(
                        length = 8,
                        value = code,
                        onValueChange = { code = it },
                        onComplete = { submitted += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        for (i in 0 until 8) {
            composeRule.onNodeWithTag("otp_box_$i", useUnmergedTree = true).assertExists()
        }
        composeRule.onNodeWithTag("otp_box_8", useUnmergedTree = true).assertDoesNotExist()

        val firstBounds = composeRule.onNodeWithTag("otp_box_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        for (i in 0 until 8) {
            val bounds = composeRule.onNodeWithTag("otp_box_$i", useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("Box $i width ${bounds.width} must be >= 40.dp", bounds.width.value >= 39.9f)
            assertTrue("Box $i wrapped onto a second row", abs(bounds.top.value - firstBounds.top.value) < 1f)
        }

        // 7 digits must not submit yet; 8th digit submits once
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("1234567")
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), submitted)

        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("8")
        composeRule.waitForIdle()
        assertEquals("12345678", code)
        assertEquals(listOf("12345678"), submitted)
    }

    @Test
    fun dynamicLengthStartsAtEightAdaptsOnPasteSixEightTenAndNeverAutoSubmits() {
        var code by mutableStateOf("")
        var isLoading by mutableStateOf(false)
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                Box(modifier = Modifier.width(360.dp)) {
                    OtpInput(
                        length = null,
                        value = code,
                        onValueChange = { code = it },
                        isLoading = isLoading,
                        autoSubmit = true, // must be ignored in dynamic mode
                        onComplete = {
                            submitted += it
                            isLoading = true
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Starts with 8 boxes and disabled confirm button
        for (i in 0 until 8) {
            composeRule.onNodeWithTag("otp_box_$i", useUnmergedTree = true).assertExists()
        }
        composeRule.onNodeWithTag("otp_box_8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsDisplayed().assertIsNotEnabled()

        // 5 digits: still 8 boxes and confirm disabled
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("12345")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsNotEnabled()

        // Paste 6 digits (with spaces/dashes): redraws to 6 boxes, enables confirm, NO auto-submit
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("12 34-56")
        composeRule.waitForIdle()
        assertEquals("123456", code)
        composeRule.onNodeWithTag("otp_box_5", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_6", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsEnabled()
        assertEquals(emptyList<String>(), submitted)

        // Paste 8 digits while 6 are filled: replaces with 8 digits, redraws to 8 boxes, NO auto-submit
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("8765 4321")
        composeRule.waitForIdle()
        assertEquals("87654321", code)
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsEnabled()
        assertEquals(emptyList<String>(), submitted)

        // Paste 12 digits: capped to 10 digits and 10 boxes, NO auto-submit
        composeRule.onNodeWithTag("otp_hidden_input").performTextReplacement("123456789012")
        composeRule.waitForIdle()
        assertEquals("1234567890", code)
        composeRule.onNodeWithTag("otp_box_9", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_10", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(emptyList<String>(), submitted)

        // Clicking confirm submits once and locks confirm button while loading
        composeRule.onNodeWithTag("otp_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("1234567890"), submitted)
        composeRule.onNodeWithTag("otp_confirm_button").assertIsNotEnabled()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun dynamicLengthSupportsManualTypingEightDigitsAndDeletingDigit() {
        var code by mutableStateOf("")
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                Box(modifier = Modifier.width(360.dp)) {
                    OtpInput(
                        length = null,
                        value = code,
                        onValueChange = { code = it },
                        onComplete = { submitted += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("otp_hidden_input")
        input.performClick()

        // Type first 5 digits one by one -> still 8 initial boxes, confirm disabled
        for (digit in listOf("1", "2", "3", "4", "5")) {
            input.performTextInput(digit)
        }
        composeRule.waitForIdle()
        assertEquals("12345", code)
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsNotEnabled()

        // 6th digit -> adapts to 6 boxes, confirm enabled, NO auto-submit (does not break 8-digit code)
        input.performTextInput("6")
        composeRule.waitForIdle()
        assertEquals("123456", code)
        composeRule.onNodeWithTag("otp_box_5", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_6", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsEnabled()
        assertEquals(emptyList<String>(), submitted)

        // Continue typing 7th and 8th digits -> expands to 8 boxes, still NO auto-submit
        input.performTextInput("7")
        input.performTextInput("8")
        composeRule.waitForIdle()
        assertEquals("12345678", code)
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_8", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(emptyList<String>(), submitted)

        // Delete 1 digit with backspace -> 7 digits, 7 boxes, confirm still enabled
        input.performKeyInput { pressKey(Key.Backspace) }
        composeRule.waitForIdle()
        assertEquals("1234567", code)
        composeRule.onNodeWithTag("otp_box_6", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsEnabled()

        // Delete 2 more -> 5 digits, returns to 8 initial boxes, confirm disabled
        input.performKeyInput { pressKey(Key.Backspace) }
        input.performKeyInput { pressKey(Key.Backspace) }
        composeRule.waitForIdle()
        assertEquals("12345", code)
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsNotEnabled()

        // Finish typing 8 digits and confirm manually
        for (digit in listOf("6", "7", "8")) {
            input.performTextInput(digit)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("otp_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("12345678"), submitted)
    }

    @Test
    fun pastingCodeIgnoresSpacesAndLettersNormalizesArabicDigitsAndReplacesWhenFull() {
        var code by mutableStateOf("")
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                OtpInput(
                    length = 6,
                    value = code,
                    onValueChange = { code = it },
                    onComplete = { submitted += it },
                )
            }
        }
        composeRule.waitForIdle()

        // Mixed text, spaces, dashes, letters, punctuation
        composeRule.onNodeWithTag("otp_hidden_input").performTextReplacement("Code: 12 34-56 ab!")
        composeRule.waitForIdle()
        assertEquals("123456", code)
        assertEquals(listOf("123456"), submitted)

        // Pasting Arabic-Indic digits with spaces replaces full code
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("١٢٣ ٤٥٦")
        composeRule.waitForIdle()
        assertEquals("123456", code)

        // Pasting a brand new full code while full replaces old digits and submits the new code
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("65 43-21")
        composeRule.waitForIdle()
        assertEquals("654321", code)
        assertEquals(listOf("123456", "654321"), submitted)
        composeRule.onNodeWithTag("otp_box_0", useUnmergedTree = true)
            .assertContentDescriptionContains("6", substring = true)
        composeRule.onNodeWithTag("otp_box_5", useUnmergedTree = true)
            .assertContentDescriptionContains("1", substring = true)

        // Verify Persian and Arabic-Indic normalization directly
        assertEquals("098765", normalizeOtpInput("۰۹٨ ٧٦٥ xyz", OtpInputMode.DIGITS_ONLY, 6))
        assertEquals("AB12CD34", normalizeOtpInput("ab12- cd34!", OtpInputMode.ALPHANUMERIC, 12))
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun backspaceRemovesLastDigitAndAllowsReEntry() {
        var code by mutableStateOf("")
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                OtpInput(
                    length = 6,
                    value = code,
                    onValueChange = { code = it },
                    onComplete = { submitted += it },
                )
            }
        }
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("otp_hidden_input")
        input.performClick()
        input.performTextInput("12345")
        composeRule.waitForIdle()
        assertEquals("12345", code)
        composeRule.onNodeWithTag("otp_box_4", useUnmergedTree = true)
            .assertContentDescriptionContains("5", substring = true)

        // Press backspace -> removes '5', box 4 becomes empty
        input.performKeyInput { pressKey(Key.Backspace) }
        composeRule.waitForIdle()
        assertEquals("1234", code)
        composeRule.onNodeWithTag("otp_box_4", useUnmergedTree = true)
            .assertContentDescriptionContains("فارغة", substring = true)

        // Type remaining two digits -> completes and submits
        input.performTextInput("90")
        composeRule.waitForIdle()
        assertEquals("123490", code)
        assertEquals(listOf("123490"), submitted)
    }

    @Test
    fun preventsDuplicateAutoSubmitDuringLoadingAndRecomposition() {
        var code by mutableStateOf("")
        var isLoading by mutableStateOf(false)
        var isError by mutableStateOf(false)
        val submitted = mutableListOf<String>()

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                OtpInput(
                    length = 6,
                    value = code,
                    onValueChange = { code = it },
                    isLoading = isLoading,
                    isError = isError,
                    onComplete = {
                        submitted += it
                        isLoading = true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // Complete once -> submits once and enters loading
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("123456")
        composeRule.waitForIdle()
        assertEquals(listOf("123456"), submitted)
        assertTrue(isLoading)

        // While loading, input is locked read-only and cannot accept or resubmit
        composeRule.onNodeWithTag("otp_hidden_input")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false))
        assertEquals("123456", code)
        assertEquals(listOf("123456"), submitted)

        // Loading ends with error -> must NOT auto-resubmit the failed code on recomposition
        isLoading = false
        isError = true
        composeRule.waitForIdle()
        assertEquals(listOf("123456"), submitted)
        composeRule.onNodeWithText(MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE).assertIsDisplayed()

        // Re-submitting identical string via replacement also does not duplicate
        composeRule.onNodeWithTag("otp_hidden_input").performTextReplacement("123456")
        composeRule.waitForIdle()
        assertEquals(listOf("123456"), submitted)
    }

    @Test
    fun viewModelSubmitVerifyCodeIgnoresConcurrentCallsWhileSubmitting() {
        var verifyCalls = 0
        val pending = CompletableDeferred<ScreenUiState<Boolean>>()
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun registerParent(
                fullName: String,
                email: String,
                phone: String,
                password: String,
            ): ScreenUiState<ParentAccount> = ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")

            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("unused")

            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> {
                verifyCalls++
                return pending.await()
            }
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        // 5-digit OTP is rejected in dynamic 6..10 mode
        vm.updateAuthField(email = "parent@example.com", otpCode = "12345")
        vm.submitVerifyCode()
        composeRule.waitForIdle()
        assertEquals(0, verifyCalls)
        assertFalse(vm.authState.value.isSubmitting)

        // 8-digit OTP is accepted and concurrent calls while submitting are ignored
        vm.updateAuthField(email = "parent@example.com", otpCode = "12345678")
        vm.submitVerifyCode()
        composeRule.waitForIdle()
        assertTrue(vm.authState.value.isSubmitting)

        vm.submitVerifyCode()
        composeRule.waitForIdle()
        assertEquals(1, verifyCalls)

        pending.complete(ScreenUiState.Error(MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE, MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE))
        composeRule.waitForIdle()
        assertFalse(vm.authState.value.isSubmitting)
        assertEquals(MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE, vm.authState.value.feedbackMessage)
    }

    @Test
    fun resendCountdownShowsTimerThenRevealsResendButton() {
        var resendClicks = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                OtpInput(
                    length = 6,
                    onComplete = {},
                    showResend = true,
                    resendCooldownSeconds = 2,
                    onResendClick = { resendClicks++ },
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("madar_otp_input_timer").assertIsDisplayed()
        composeRule.onNodeWithTag("otp_resend_button").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(2_500L)
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("otp_resend_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(1, resendClicks)
        composeRule.onNodeWithTag("madar_otp_input_timer").assertIsDisplayed()
    }

    @Test
    fun verifyCodeScreenUsesDynamicOtpModeAndKeepsInviteCodesAtTwelve() {
        assertNull(MadarCodeConfig.OTP_LENGTH)
        assertEquals(8, MadarCodeConfig.OTP_DYNAMIC_INITIAL_LENGTH)
        assertEquals(6, MadarCodeConfig.OTP_MIN_LENGTH)
        assertEquals(10, MadarCodeConfig.OTP_MAX_LENGTH)
        assertEquals(12, MadarCodeConfig.INVITE_CODE_LENGTH)
        assertEquals(12, MadarCodeConfig.STUDENT_ACTIVATION_CODE_LENGTH)
        assertNull(AuthUiState().otpLength)
        assertEquals(12, AuthUiState().studentActivationCodeLength)
        assertEquals(12, ParentDashboardUiState().inviteCodeLength)
        assertEquals(12, StudentDashboardUiState().joinCodeLength)

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                VerifyCodeScreen(
                    authState = AuthUiState(
                        email = "parent@example.com",
                        feedbackTitle = "تمت محاولة إعادة الإرسال",
                        feedbackMessage = "تم إرسال رمز جديد",
                    ),
                    onUpdateCode = {},
                    onUpdatePassword = {},
                    onSubmit = {},
                    onResendClick = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Dynamic email OTP starts with 8 boxes (not hardcoded 4 or 6)
        composeRule.onNodeWithTag("otp_box_7", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("otp_box_8", useUnmergedTree = true).assertDoesNotExist()
        // Positive feedback renders in success slot, not error slot
        composeRule.onNodeWithTag("madar_otp_input_success").assertExists()
        composeRule.onNodeWithTag("madar_otp_input_error").assertDoesNotExist()

        // Error mapper translates expired OTP errors to requested Arabic string
        val mapped = MadarErrorMapper.mapException<Boolean>(RuntimeException("otp_expired"), "fallback")
        assertTrue(mapped is ScreenUiState.Error)
        assertEquals(MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE, (mapped as ScreenUiState.Error).description)

        // Responsive cell metric math preserves >= 40.dp across 4..12 slots
        val narrowTen = calculateOtpCellMetrics(availableWidth = 320.dp, slotCount = 10, separatorCount = 0)
        assertTrue(narrowTen.boxWidth >= 40.dp)
        assertTrue(narrowTen.needsHorizontalScroll)

        val wideEight = calculateOtpCellMetrics(availableWidth = 372.dp, slotCount = 8, separatorCount = 0)
        assertTrue(wideEight.boxWidth >= 40.dp)
        assertFalse(wideEight.needsHorizontalScroll)
    }
}
