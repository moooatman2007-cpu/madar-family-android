package com.example

import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ParentAccount
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.model.ScreenUiState
import com.example.domain.repository.AuthContract
import com.example.domain.repository.UnconfiguredProductionRepository
import com.example.preview.MadarPreviewData
import com.example.preview.PreviewMadarRepository
import com.example.presentation.state.ParentDataViewModel
import com.example.presentation.state.ParentSessionViewModel
import com.example.presentation.state.UiStateSimulation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MadarViewModelUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `production repository never exposes mock student records`() = runTest {
        val repo = UnconfiguredProductionRepository()
        assertFalse(repo.isPreviewSource)
        val children = repo.getChildren()
        assertTrue(children is ScreenUiState.Empty)
        val account = repo.getParentAccount()
        assertTrue(account is ScreenUiState.DataUnavailable)
    }

    @Test
    fun `preview repository isolates teachers per student cleanly`() = runTest {
        val repo = PreviewMadarRepository()
        val ahmedTeachers = (repo.getTeachersForStudent("child_ahmed") as ScreenUiState.Success).data
        val mohammedTeachers = (repo.getTeachersForStudent("child_mohammed") as ScreenUiState.Success).data
        val saraTeachers = (repo.getTeachersForStudent("child_sara") as ScreenUiState.Success).data

        assertEquals(3, ahmedTeachers.size)
        assertEquals(2, mohammedTeachers.size)
        assertEquals(1, saraTeachers.size)
        assertTrue(ahmedTeachers.none { it.studentId != "child_ahmed" })
        assertTrue(mohammedTeachers.none { it.studentId != "child_mohammed" })
        assertTrue(saraTeachers.none { it.studentId != "child_sara" })
    }

    @Test
    fun `switching selected child updates teachers and activities in ViewModel`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.NONE)
        advanceUntilIdle()

        assertEquals("child_ahmed", vm.uiState.value.selectedChild?.id)
        val ahmedTeachers = (vm.uiState.value.selectedChildTeachers as ScreenUiState.Success).data
        assertEquals(3, ahmedTeachers.size)

        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_mohammed", simulation = UiStateSimulation.NONE)
        advanceUntilIdle()

        assertEquals("child_mohammed", vm.uiState.value.selectedChild?.id)
        val mohammedTeachers = (vm.uiState.value.selectedChildTeachers as ScreenUiState.Success).data
        assertEquals(2, mohammedTeachers.size)
        assertTrue(mohammedTeachers.all { it.studentId == "child_mohammed" })
    }

    @Test
    fun `clearing parent session removes cached family dashboard data`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            preferredChildId = "child_ahmed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.children is ScreenUiState.Success)
        assertNotNull(vm.uiState.value.selectedChild)

        vm.clearSessionData()

        assertTrue(vm.uiState.value.parentAccount is ScreenUiState.Loading)
        assertTrue(vm.uiState.value.children is ScreenUiState.Loading)
        assertEquals(null, vm.uiState.value.selectedChild)
        assertTrue(vm.uiState.value.allTeachers.isEmpty())

        // A late manual refresh after logout must use the unconfigured repository,
        // never the previous parent's cached preview or authenticated repository.
        vm.refresh()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.parentAccount is ScreenUiState.DataUnavailable)
        assertTrue(vm.uiState.value.children is ScreenUiState.Empty)
    }

    @Test
    fun `weekly family insights load independently for every linked child`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            preferredChildId = "child_ahmed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        val weekly = vm.uiState.value.weeklyInsights as ScreenUiState.Success
        assertEquals(3, weekly.data.size)
        assertEquals(
            setOf("child_ahmed", "child_mohammed", "child_sara"),
            weekly.data.map { it.studentId }.toSet(),
        )
        assertTrue(weekly.data.all { it.studentName.isNotBlank() })
    }

    @Test
    fun `link code evaluation covers all 6 validation states`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.NONE)
        advanceUntilIdle()

        val cases = mapOf(
            "MADAR-VALID" to LinkCodeValidationState.VALID,
            "MADAR-INVALID" to LinkCodeValidationState.INVALID,
            "MADAR-EXPIRED" to LinkCodeValidationState.EXPIRED,
            "MADAR-LINKED" to LinkCodeValidationState.ALREADY_LINKED,
            "MADAR-APPROVAL" to LinkCodeValidationState.NEEDS_APPROVAL,
            "MADAR-SUCCESS" to LinkCodeValidationState.LINK_SUCCESS,
        )

        cases.forEach { (code, expected) ->
            vm.evaluateLinkCode(code)
            advanceUntilIdle()
            assertEquals(expected, vm.uiState.value.linkCodeResult?.validationState)
        }
    }

    @Test
    fun `preparing an additional teacher link keeps the selected family child`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            preferredChildId = "child_ahmed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        vm.updateLinkCodeInput("OLD-CODE-123")
        vm.prepareTeacherLink("child_mohammed")

        assertEquals("child_mohammed", vm.uiState.value.linkTargetChildId)
        assertEquals("", vm.uiState.value.linkCodeInput)
        assertEquals("guardian", vm.uiState.value.linkRelationship)
        assertEquals(null, vm.uiState.value.linkCodeResult)

        vm.prepareNewChildLink()
        assertEquals(null, vm.uiState.value.linkTargetChildId)
        assertEquals("", vm.uiState.value.linkCodeInput)
    }

    @Test
    fun `successful family link keeps returned family identity selected for the next teacher`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            preferredChildId = "child_mohammed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        vm.prepareNewChildLink()
        vm.setLinkRelationship("mother")
        vm.updateLinkCodeInput("MADAR-SUCCESS")
        vm.evaluateLinkCode()
        advanceUntilIdle()

        val result = vm.uiState.value.linkCodeResult
        assertEquals(LinkCodeValidationState.LINK_SUCCESS, result?.validationState)
        assertEquals("child_ahmed", result?.familyStudentId)
        assertEquals("preview_link_new_teacher", result?.studentTeacherLinkId)
        assertEquals("child_ahmed", vm.uiState.value.linkTargetChildId)
        assertEquals("child_ahmed", vm.uiState.value.selectedChild?.id)
        assertEquals("", vm.uiState.value.linkCodeInput)
    }

    @Test
    fun `invitation code input keeps only uppercase ascii letters digits and separators`() {
        val vm = ParentDataViewModel()
        vm.updateLinkCodeInput(" ab12- cd34-ef56 العربية! ")
        assertEquals("AB12-CD34-EF56", vm.uiState.value.linkCodeInput)
    }

    @Test
    fun `unconfirmed payments are never marked as backend confirmed`() {
        val unconfirmed = MadarPreviewData.payments.filter { !it.isBackendConfirmed }
        assertTrue(unconfirmed.isNotEmpty())
        assertTrue(unconfirmed.none { it.status == PaymentStatus.PAID })
    }

    @Test
    fun `messaging attempt sets honest backend-not-enabled notice instead of faking send`() = runTest {
        val vm = ParentDataViewModel()
        vm.attemptSendMessage("مرحبًا أستاذ طارق")
        assertNotNull(vm.uiState.value.messagingBlockedNotice)
    }

    @Test
    fun `ui state simulation maps to empty, error, no internet, and partial data`() = runTest {
        val vm = ParentDataViewModel()
        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.EMPTY)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.children is ScreenUiState.Empty)

        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.ERROR)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.children is ScreenUiState.Error)

        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.NO_INTERNET)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.children is ScreenUiState.NoInternet)

        vm.syncWithSession(isPreviewMode = true, preferredChildId = "child_ahmed", simulation = UiStateSimulation.PARTIAL_DATA)
        advanceUntilIdle()
        val partial = vm.uiState.value.children as ScreenUiState.Success
        assertTrue(partial.isPartial)
    }

    @Test
    fun `login OTP requests a code for the existing email without forcing a password reset`() = runTest {
        var requestedEmail: String? = null
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("OTP requested")
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> =
                ScreenUiState.Success(true)
            override suspend fun requestLoginOtp(email: String): ScreenUiState<String> {
                requestedEmail = email
                return ScreenUiState.Success("OTP requested")
            }
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.updateAuthField(identifier = "  PARENT@EXAMPLE.COM  ")
        vm.requestLoginOtp()
        advanceUntilIdle()

        assertEquals("parent@example.com", requestedEmail)
        assertEquals("parent@example.com", vm.authState.value.pendingVerificationEmail)
        assertFalse(vm.authState.value.requiresPasswordSetup)
        assertEquals("", vm.authState.value.password)
    }

    @Test
    fun `password recovery sends an OTP and opens the new password form`() = runTest {
        var requestedEmail: String? = null
        var legacyLinkResetCalled = false
        var navigateToVerificationCount = 0
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> {
                legacyLinkResetCalled = true
                return ScreenUiState.DataUnavailable("legacy link", "legacy link")
            }
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> {
                requestedEmail = email
                return ScreenUiState.Success("OTP requested")
            }
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> =
                ScreenUiState.Success(true)
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.updateAuthField(identifier = "  PARENT@EXAMPLE.COM  ")
        vm.submitRecoverAccount { navigateToVerificationCount += 1 }
        advanceUntilIdle()

        assertEquals("parent@example.com", requestedEmail)
        assertFalse(legacyLinkResetCalled)
        assertEquals(1, navigateToVerificationCount)
        assertEquals("parent@example.com", vm.authState.value.pendingVerificationEmail)
        assertTrue(vm.authState.value.requiresPasswordSetup)
        assertEquals("", vm.authState.value.password)
        assertFalse(vm.authState.value.isSubmitting)
    }

    @Test
    fun `successful parent registration opens verification and stores the pending email`() = runTest {
        var navigateToVerificationCount = 0
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("تم إنشاء الحساب — فعّل بريدك", "تم إرسال رمز التحقق.")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("OTP requested")
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> =
                ScreenUiState.Success(true)
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.updateAuthField(
            fullName = "ولي أمر تجريبي",
            email = "  PARENT@EXAMPLE.COM ",
            password = "password123",
        )
        vm.submitRegister { navigateToVerificationCount += 1 }
        advanceUntilIdle()

        assertEquals(1, navigateToVerificationCount)
        assertEquals("parent@example.com", vm.authState.value.pendingVerificationEmail)
        assertEquals("تم إنشاء الحساب — فعّل بريدك", vm.authState.value.feedbackTitle)
        assertFalse(vm.authState.value.isSubmitting)
    }

    @Test
    fun `student registration verifies email before redeeming invitation`() = runTest {
        var requested: Triple<String, String, String>? = null
        var verified: Pair<String, String>? = null
        var completedInvite: Pair<String, String>? = null
        var registrationReady = 0
        var registrationCompleted = 0
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("unused")
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> {
                verified = email to code
                return ScreenUiState.Success(true)
            }
            override suspend fun registerStudentWithInvite(
                email: String,
                password: String,
                inviteCode: String,
            ): ScreenUiState<String> {
                requested = Triple(email, password, inviteCode)
                // A successful response here means OTP was requested, not that the invitation was redeemed.
                return ScreenUiState.Success("OTP requested")
            }
            override suspend fun completeStudentRegistrationWithInvite(
                email: String,
                inviteCode: String,
            ): ScreenUiState<VerifiedAccountSession> {
                completedInvite = email to inviteCode
                return ScreenUiState.Success(
                    VerifiedAccountSession(
                        userId = "qa-student-user",
                        role = com.example.domain.model.AccountRole.STUDENT,
                        fullName = "طالب اختبار",
                        identifier = email,
                        boundStudentId = "qa-family-student",
                    ),
                )
            }
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.submitStudentRegistration(
            "  STUDENT@EXAMPLE.COM ",
            "student-fixture-value-not-a-credential",
            "abcd-efgh",
        ) { registrationReady++ }
        advanceUntilIdle()

        assertEquals(
            Triple("student@example.com", "student-fixture-value-not-a-credential", "ABCD-EFGH"),
            requested,
        )
        assertEquals(1, registrationReady)
        assertEquals(null, verified)
        assertEquals(null, completedInvite)
        assertEquals("student@example.com", vm.authState.value.pendingVerificationEmail)
        assertEquals("ABCD-EFGH", vm.authState.value.pendingStudentInviteCode)
        assertTrue(vm.authState.value.pendingStudentRegistration)
        assertEquals("الحساب بانتظار تأكيد البريد", vm.authState.value.feedbackTitle)
        assertEquals("", vm.authState.value.password)
        assertFalse(vm.authState.value.isSubmitting)
        assertFalse(vm.sessionState.value.isAuthenticatedOrPreview)

        vm.updateAuthField(otpCode = "123456")
        vm.submitVerifyCode { registrationCompleted++ }
        advanceUntilIdle()

        assertEquals("student@example.com" to "123456", verified)
        assertEquals("student@example.com" to "ABCD-EFGH", completedInvite)
        assertEquals(1, registrationCompleted)
        assertFalse(vm.authState.value.pendingStudentRegistration)
        assertEquals("", vm.authState.value.pendingStudentInviteCode)
        assertEquals("", vm.authState.value.pendingVerificationEmail)
        assertEquals("تم التحقق وربط حساب الطالب", vm.authState.value.feedbackTitle)
        assertEquals("qa-student-user", vm.sessionState.value.verifiedSession?.userId)
        assertEquals("qa-family-student", vm.sessionState.value.verifiedSession?.boundStudentId)
        assertEquals(com.example.domain.model.AccountRole.STUDENT, vm.sessionState.value.activeRole)
        assertTrue(vm.sessionState.value.isAuthenticatedOrPreview)
        assertFalse(vm.authState.value.isSubmitting)
    }

    @Test
    fun `student registration rejects incomplete details without calling backend`() = runTest {
        var backendCalled = false
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> = ScreenUiState.Success("unused")
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> = ScreenUiState.Success(true)
            override suspend fun registerStudentWithInvite(email: String, password: String, inviteCode: String): ScreenUiState<String> {
                backendCalled = true
                return ScreenUiState.Success("unexpected")
            }
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.submitStudentRegistration("not-an-email", "short", "123")
        advanceUntilIdle()

        assertFalse(backendCalled)
        assertEquals("تحقق من بيانات الطالب", vm.authState.value.feedbackTitle)
        assertFalse(vm.authState.value.isSubmitting)
    }

    @Test
    fun `session viewmodel preserves child selection across mode toggles`() {
        val sessionVm = ParentSessionViewModel(initialPreviewMode = true)
        sessionVm.selectChild("child_sara")
        assertEquals("child_sara", sessionVm.sessionState.value.selectedChildId)
        sessionVm.toggleDarkTheme(true)
        assertEquals("child_sara", sessionVm.sessionState.value.selectedChildId)
    }

    @Test
    fun `parent signIn handles NoInternet, NoPermission, unactivated account, wrong credentials, and Success`() = runTest {
        var nextResult: ScreenUiState<ParentAccount> = ScreenUiState.NoInternet()
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> = nextResult
            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("unused", "unused")
            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("unused")
            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> =
                ScreenUiState.Success(true)
        }

        val vm = ParentSessionViewModel(authContract = fakeAuth)
        vm.updateAuthField(identifier = "parent@example.com", password = "secret123")

        vm.submitSignIn()
        advanceUntilIdle()
        assertEquals("لا يوجد اتصال بالإنترنت", vm.authState.value.feedbackTitle)
        assertFalse(vm.sessionState.value.isAuthenticatedOrPreview)
        assertFalse(vm.authState.value.isSubmitting)

        nextResult = ScreenUiState.NoPermission(
            permissionName = "حساب ولي أمر",
            description = "هذا الحساب غير مسجل كولي أمر.",
        )
        vm.submitSignIn()
        advanceUntilIdle()
        assertEquals("حساب ولي أمر", vm.authState.value.feedbackTitle)
        assertEquals("هذا الحساب غير مسجل كولي أمر.", vm.authState.value.feedbackMessage)
        assertFalse(vm.sessionState.value.isAuthenticatedOrPreview)

        nextResult = com.example.data.remote.MadarErrorMapper.mapException(
            RuntimeException("Email not confirmed (email_not_confirmed)"),
            "تعذر تسجيل الدخول",
        )
        vm.submitSignIn()
        advanceUntilIdle()
        assertEquals("الحساب غير مفعّل", vm.authState.value.feedbackTitle)
        assertFalse(vm.sessionState.value.isAuthenticatedOrPreview)

        nextResult = com.example.data.remote.MadarErrorMapper.mapException(
            RuntimeException("Invalid login credentials"),
            "تعذر تسجيل الدخول",
        )
        vm.submitSignIn()
        advanceUntilIdle()
        assertEquals("بيانات الدخول غير صحيحة", vm.authState.value.feedbackTitle)
        assertFalse(vm.sessionState.value.isAuthenticatedOrPreview)

        nextResult = ScreenUiState.Success(
            ParentAccount(
                id = "parent-uuid-1",
                fullName = "أحمد محمد",
                email = "parent@example.com",
                phone = "0500000000",
                roleLabel = "ولي أمر موثق",
                isPreviewMode = false,
            ),
        )
        vm.submitSignIn()
        advanceUntilIdle()
        assertTrue(vm.sessionState.value.isAuthenticatedOrPreview)
        assertEquals("parent-uuid-1", vm.sessionState.value.verifiedSession?.userId)
        assertEquals(com.example.domain.model.AccountRole.PARENT, vm.sessionState.value.activeRole)
        assertEquals("", vm.authState.value.password)
        assertEquals(null, vm.authState.value.feedbackMessage)
    }
}
