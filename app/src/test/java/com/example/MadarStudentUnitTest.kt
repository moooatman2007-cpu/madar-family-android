package com.example

import com.example.core.components.createStudentQrBitMatrix
import com.example.data.remote.ChildTeacherDto
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.AccountRole
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.MessageAttachment
import com.example.domain.model.NotificationDestination
import com.example.domain.model.NotificationType
import com.example.domain.model.ParentAccount
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.repository.AuthContract
import com.example.domain.repository.UnconfiguredStudentProductionRepository
import com.example.preview.MadarPreviewData
import com.example.preview.PreviewStudentRepository
import com.example.presentation.state.ParentSessionViewModel
import com.example.presentation.state.StudentDataViewModel
import com.example.presentation.state.UiStateSimulation
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MadarStudentUnitTest {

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
    fun `family student QR exactly matches teacher app QR encoder contract`() {
        val studentCode = "ST-00045"
        val familyMatrix = createStudentQrBitMatrix(" $studentCode ")
            ?: throw AssertionError("Family QR matrix should be generated")
        val teacherMatrix = MultiFormatWriter().encode(
            studentCode,
            BarcodeFormat.QR_CODE,
            600,
            600,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 1,
            ),
        )

        assertEquals(600, familyMatrix.width)
        assertEquals(600, familyMatrix.height)
        assertTrue(
            "Family QR modules must be identical to Madar Android's StudentQrDialog output.",
            (0 until 600).all { y ->
                (0 until 600).all { x ->
                    familyMatrix.get(x, y) == teacherMatrix.get(x, y)
                }
            },
        )
        assertNull(createStudentQrBitMatrix(""))
        assertNull(createStudentQrBitMatrix("   "))
    }

    @Test
    fun `family teacher card keeps the exact teacher scoped student code`() {
        val teacherCode = "ST-00045"
        val link = MadarDtoMappers.mapTeacherLink(
            ChildTeacherDto(
                studentTeacherLinkId = "link_1",
                familyStudentId = "family_student_1",
                teacherStudentId = "teacher_student_1",
                teacherId = "teacher_1",
                teacherName = "مدرس الرياضيات",
                studentCode = " $teacherCode ",
            ),
        )

        assertEquals(teacherCode, link.studentCode)
    }

    @Test
    fun `production student repository never exposes mock records`() = runTest {
        val repo = UnconfiguredStudentProductionRepository("child_ahmed")
        assertFalse(repo.isPreviewSource)
        assertTrue(repo.getStudentProfile() is ScreenUiState.DataUnavailable)
        assertTrue(repo.getLinkedTeachers() is ScreenUiState.Empty)
        assertTrue(repo.getHomeworkTasks() is ScreenUiState.DataUnavailable)
    }

    @Test
    fun `preview student repository strictly isolates data per verified student and excludes payments`() = runTest {
        val ahmedRepo = PreviewStudentRepository("child_ahmed")
        val ahmedTeachers = (ahmedRepo.getLinkedTeachers() as ScreenUiState.Success).data
        assertEquals(3, ahmedTeachers.size)
        assertTrue(ahmedTeachers.all { it.studentId == "child_ahmed" })

        val ahmedNotifications = (ahmedRepo.getNotifications() as ScreenUiState.Success).data
        assertTrue(ahmedNotifications.all { it.studentId == "child_ahmed" })
        assertTrue(ahmedNotifications.none { it.type == NotificationType.PAYMENT })
        assertTrue(ahmedNotifications.none { it.destination == NotificationDestination.PAYMENTS })

        val ahmedActivities = (ahmedRepo.getRecentActivities() as ScreenUiState.Success).data
        assertTrue(ahmedActivities.all { it.studentId == "child_ahmed" })
        assertTrue(ahmedActivities.none { it.destination == NotificationDestination.PAYMENTS })

        val mohammedRepo = PreviewStudentRepository("child_mohammed")
        val mohammedTeachers = (mohammedRepo.getLinkedTeachers() as ScreenUiState.Success).data
        assertEquals(2, mohammedTeachers.size)
        assertTrue(mohammedTeachers.all { it.studentId == "child_mohammed" })
        assertTrue(mohammedTeachers.none { it.id == "teacher_math_a" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `verified student session requires bound studentId`() {
        VerifiedAccountSession(
            userId = "u_bad",
            role = AccountRole.STUDENT,
            fullName = "طالب بدون معرف",
            identifier = "bad@example.com",
            boundStudentId = null,
        )
    }

    @Test
    fun `authenticated role comes from AuthContract and student cannot select other child`() = runTest {
        val fakeAuth = object : AuthContract {
            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("غير مطلوب", "")

            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.Success(
                    VerifiedAccountSession(
                        userId = "auth_mohammed",
                        role = AccountRole.STUDENT,
                        fullName = "محمد المنصور",
                        identifier = identifier,
                        boundStudentId = "child_mohammed",
                        isPreviewMode = true,
                    ),
                )

            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String) =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun requestPasswordReset(identifier: String) =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun resendOtpCode(email: String) =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun verifyOtpCode(email: String, code: String) =
                ScreenUiState.DataUnavailable("", "")
        }

        val sessionVm = ParentSessionViewModel(authContract = fakeAuth)
        sessionVm.updateAuthField(identifier = "STD-2026-208", password = "secret")
        sessionVm.submitStudentSignIn()
        advanceUntilIdle()

        assertEquals(AccountRole.STUDENT, sessionVm.sessionState.value.activeRole)
        assertEquals("child_mohammed", sessionVm.sessionState.value.verifiedStudentId)

        // Student cannot select another sibling
        sessionVm.selectChild("child_sara")
        assertNull(sessionVm.sessionState.value.selectedChildId)

        // Toggling preview stays locked to same STUDENT role and studentId
        sessionVm.togglePreviewModeWithinVerifiedRole(false)
        assertEquals(AccountRole.STUDENT, sessionVm.sessionState.value.activeRole)
        assertEquals("child_mohammed", sessionVm.sessionState.value.verifiedStudentId)
        assertFalse(sessionVm.sessionState.value.isPreviewMode)

        // Sign out clears session completely
        sessionVm.signOutToWelcome()
        assertNull(sessionVm.sessionState.value.activeRole)
        assertNull(sessionVm.sessionState.value.verifiedStudentId)
        assertFalse(sessionVm.sessionState.value.isAuthenticatedOrPreview)
    }

    @Test
    fun `clearing student session removes cached academic data and identity`() = runTest {
        val vm = StudentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            boundStudentId = "child_ahmed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.teachers is ScreenUiState.Success)
        assertEquals("child_ahmed", vm.uiState.value.boundStudentId)

        vm.clearSessionData()

        assertTrue(vm.uiState.value.profile is ScreenUiState.Loading)
        assertTrue(vm.uiState.value.teachers is ScreenUiState.Loading)
        assertEquals("", vm.uiState.value.boundStudentId)

        // Refresh after logout cannot reuse the previous student's repository or identity.
        vm.refresh()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.profile is ScreenUiState.DataUnavailable)
        assertTrue(vm.uiState.value.teachers is ScreenUiState.Empty)
        assertEquals("", vm.uiState.value.boundStudentId)
    }

    @Test
    fun `student viewmodel handles simulations, join codes, and honest blocked notices`() = runTest {
        val vm = StudentDataViewModel()
        vm.syncWithSession(
            isPreviewMode = true,
            boundStudentId = "child_ahmed",
            simulation = UiStateSimulation.NONE,
        )
        advanceUntilIdle()

        val teachers = (vm.uiState.value.teachers as ScreenUiState.Success).data
        assertEquals(3, teachers.size)

        vm.evaluateJoinCode("MADAR-VALID")
        advanceUntilIdle()
        assertEquals(LinkCodeValidationState.VALID, vm.uiState.value.joinCodeResult?.validationState)

        vm.attemptSubmitHomework(
            MadarPreviewData.homeworkTasks.first(),
            MessageAttachment("homework.pdf", "application/pdf", 8, ByteArray(8)),
        )
        assertNotNull(vm.uiState.value.submissionBlockedNotice)

        vm.attemptSendMessage("مرحبًا أستاذي")
        assertNotNull(vm.uiState.value.messagingBlockedNotice)

        vm.syncWithSession(
            isPreviewMode = true,
            boundStudentId = "child_ahmed",
            simulation = UiStateSimulation.EMPTY,
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value.teachers is ScreenUiState.Empty)

        vm.syncWithSession(
            isPreviewMode = true,
            boundStudentId = "child_ahmed",
            simulation = UiStateSimulation.PARTIAL_DATA,
        )
        advanceUntilIdle()
        assertTrue((vm.uiState.value.teachers as ScreenUiState.Success).isPartial)
    }
}
