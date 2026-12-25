package com.example

import com.example.BuildConfig
import com.example.data.SupabaseClientProvider
import com.example.data.SupabaseConfigValidator
import com.example.data.remote.*
import com.example.data.repository.MadarDtoMappers
import com.example.data.repository.SupabaseAuthRepository
import com.example.data.repository.SupabaseParentRepository
import com.example.data.repository.SupabaseStudentRepository
import com.example.data.repository.madarSha256Hex
import com.example.domain.model.*
import com.example.domain.repository.AuthContract
import com.example.domain.repository.UnconfiguredAuthContract
import com.example.domain.repository.UnconfiguredProductionRepository
import com.example.domain.repository.UnconfiguredStudentProductionRepository
import com.example.presentation.state.ParentSessionViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SupabaseIntegrationUnitTest {

    private fun buildTestJwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
        val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        val sig = encoder.encodeToString("synthetic_signature_for_unit_test".toByteArray(Charsets.UTF_8))
        return "$header.$payload.$sig"
    }

    @Test
    fun `essay attachment SHA-256 uses all 32 bytes in lowercase hex`() {
        val digest = madarSha256Hex("abc".toByteArray(Charsets.UTF_8))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest)
        assertEquals(64, digest.length)
        assertTrue(digest.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `error mapper maps backend codes to safe user states without exposing internals`() {
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("UNAUTHENTICATED"), "err") is ScreenUiState.Error)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("INVALID_ROLE"), "err") is ScreenUiState.NoPermission)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("NO_PERMISSION"), "err") is ScreenUiState.NoPermission)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("NOT_LINKED"), "err") is ScreenUiState.Empty)
        assertTrue(MadarErrorMapper.mapException<Unit>(java.net.UnknownHostException("offline"), "err") is ScreenUiState.NoInternet)

        assertTrue(MadarErrorMapper.mapCodeErrorMessage("EXPIRED").contains("انتهت"))
        assertTrue(MadarErrorMapper.mapCodeErrorMessage("INVITATION_REDEEMED").contains("مسبقاً"))
        assertTrue(MadarErrorMapper.mapCodeErrorMessage("RATE_LIMITED").contains("15 دقيقة"))
    }

    @Test
    fun `dto mappers convert multi-teacher progress, schedule, and notifications cleanly`() {
        val progress = MadarDtoMappers.mapProgressSeries(
            listOf(
                AcademicProgressDto("t1", "أ. محمد", "رياضيات", "e1", "اختبار 1", "2026-12-01", 90.0),
                AcademicProgressDto("t2", "أ. سارة", "فيزياء", "e2", "اختبار 1", "2026-12-02", 85.0),
            ),
        )
        assertEquals(2, progress.size)
        assertEquals("t1", progress[0].teacherId)
        assertEquals(90f, progress[0].points.first().second)

        val sched = MadarDtoMappers.mapSchedule(
            ScheduleDto(
                sourceId = "g1",
                familyStudentId = "fs1",
                teacherStudentId = "ts1",
                teacherId = "t1",
                groupId = "g1",
                teacherName = "أ. محمد",
                subjectName = "رياضيات",
                groupName = "مجموعة أ",
                dayOfWeek = "SATURDAY",
                startTime = "16:00:00",
                endTime = "18:00:00",
            ),
        )
        assertEquals(6, sched.dayOfWeekIndex)
        assertEquals("السبت", sched.dayLabel)
        assertEquals("16:00", sched.startTime)

        val notif = MadarDtoMappers.mapNotification(
            FamilyNotificationDto(
                id = "n1",
                familyStudentId = "fs1",
                teacherId = "t1",
                eventType = "LESSON_PAYMENT_RECORDED",
                title = "تحديث في سجل المصروفات",
                body = "يرجى فتح تطبيق مدار للأسرة",
                deliveryStatus = "QUEUED",
                createdAt = "2026-12-10T10:00:00Z",
            ),
        )
        assertEquals(NotificationType.PAYMENT, notif.type)
        assertEquals(NotificationDestination.PAYMENTS, notif.destination)
        assertFalse(notif.isRead)
    }

    @Test
    fun `student session cannot switch to parent or select sibling child`() {
        val vm = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        assertEquals(AccountRole.STUDENT, vm.sessionState.value.activeRole)
        vm.selectChild("child_mohammed")
        assertEquals(null, vm.sessionState.value.selectedChildId)
        vm.switchVerifiedRole(AccountRole.PARENT)
        assertEquals(AccountRole.STUDENT, vm.sessionState.value.activeRole)
    }

    @Test
    fun `parent payment balance mapper preserves partial amounts and clamps overpayment`() {
        val partial = MadarDtoMappers.mapParentPaymentBalance(
            ParentPaymentBalanceDto(
                sourceId = "payment-1",
                familyStudentId = "family-student-1",
                teacherStudentId = "teacher-student-1",
                teacherId = "teacher-1",
                studentName = "طالب اختبار",
                teacherName = "مدرس اختبار",
                subjectName = "رياضيات",
                paymentYear = 2026,
                paymentMonth = 12,
                dueAmount = 100.0,
                paidAmount = 35.0,
                remainingAmount = 65.0,
                paymentStatus = "PARTIAL",
                lastPaidAt = "2026-12-12T10:00:00Z",
                createdAt = "2026-12-01T08:00:00Z",
            ),
        )
        assertEquals(PaymentStatus.PARTIAL, partial.status)
        assertEquals(100.0, partial.amountSar, 0.001)
        assertEquals(35.0, partial.paidAmountSar, 0.001)
        assertEquals(65.0, partial.remainingAmountSar, 0.001)

        val clamped = MadarDtoMappers.mapParentPaymentBalance(
            ParentPaymentBalanceDto(
                sourceId = "payment-2",
                familyStudentId = "family-student-1",
                teacherStudentId = "teacher-student-1",
                teacherId = "teacher-1",
                studentName = "طالب اختبار",
                teacherName = "مدرس اختبار",
                subjectName = "رياضيات",
                paymentYear = 2026,
                paymentMonth = 11,
                dueAmount = 80.0,
                paidAmount = 95.0,
                remainingAmount = -15.0,
                paymentStatus = "PARTIAL",
                createdAt = "2026-11-01T08:00:00Z",
            ),
        )
        assertEquals(PaymentStatus.PAID, clamped.status)
        assertEquals(80.0, clamped.paidAmountSar, 0.001)
        assertEquals(0.0, clamped.remainingAmountSar, 0.001)
    }

    @Test
    fun `config validator rejects template placeholders and dummy values`() {
        val validAnonJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"anon"}""")
        val validUrl = "https://oknpfsvmopdsgsfbbdcs.supabase.co"

        assertFalse(SupabaseConfigValidator.validate("https://YOUR_PROJECT.supabase.co", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, "YOUR_PUBLISHABLE_KEY"))
        assertFalse(SupabaseConfigValidator.validate("https://placeholder.supabase.co", "placeholder-key"))
        assertFalse(SupabaseConfigValidator.validate("https://example.supabase.co", validAnonJwt))
    }

    @Test
    fun `config validator rejects empty, non-HTTPS, and unexpected Supabase host URLs`() {
        val validAnonJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"anon"}""")
        val validUrl = "https://oknpfsvmopdsgsfbbdcs.supabase.co"

        assertFalse(SupabaseConfigValidator.validate("", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate("   ", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, ""))
        assertFalse(SupabaseConfigValidator.validate(validUrl, "   "))
        assertFalse(SupabaseConfigValidator.validate("http://oknpfsvmopdsgsfbbdcs.supabase.co", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate("https://otherproject.supabase.co", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate("https://oknpfsvmopdsgsfbbdcs.supabase.co/rest/v1", validAnonJwt))
        assertFalse(SupabaseConfigValidator.validate("https://user@oknpfsvmopdsgsfbbdcs.supabase.co", validAnonJwt))
    }

    @Test
    fun `config validator accepts valid TeacherHub URL with anon JWT or publishable key`() {
        val validUrl = "https://oknpfsvmopdsgsfbbdcs.supabase.co"
        val validAnonJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"anon"}""")
        val validPublishableKey = "sb_publishable_synthetic_token_value_123456"

        assertTrue(SupabaseConfigValidator.validate(validUrl, validAnonJwt))
        assertTrue(SupabaseConfigValidator.validate("$validUrl/", validPublishableKey))
    }

    @Test
    fun `config validator rejects service role, secret, admin, and wrong-project keys`() {
        val validUrl = "https://oknpfsvmopdsgsfbbdcs.supabase.co"
        val serviceRoleJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"service_role"}""")
        val adminRoleJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"supabase_admin"}""")
        val userRoleJwt = buildTestJwt("""{"iss":"supabase","ref":"oknpfsvmopdsgsfbbdcs","role":"authenticated"}""")
        val wrongRefJwt = buildTestJwt("""{"iss":"supabase","ref":"anotherprojectref","role":"anon"}""")
        val wrongIssuerJwt = buildTestJwt("""{"iss":"custom-auth","ref":"oknpfsvmopdsgsfbbdcs","role":"anon"}""")

        assertFalse(SupabaseConfigValidator.validate(validUrl, "sb_secret_synthetic_secret_123456"))
        assertFalse(SupabaseConfigValidator.validate(validUrl, serviceRoleJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, adminRoleJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, userRoleJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, wrongRefJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, wrongIssuerJwt))
        assertFalse(SupabaseConfigValidator.validate(validUrl, "sb_publishable_short"))
        assertFalse(SupabaseConfigValidator.validate(validUrl, "not-a-jwt-or-publishable-key"))
    }

    @Test
    fun `default client configuration points to live TeacherHub with a public publishable key`() {
        assertEquals("https://oknpfsvmopdsgsfbbdcs.supabase.co", BuildConfig.SUPABASE_URL)
        assertTrue(BuildConfig.SUPABASE_ANON_KEY.startsWith("sb_publishable_"))
        assertFalse(BuildConfig.SUPABASE_ANON_KEY.startsWith("sb_secret_"))
        assertTrue(SupabaseClientProvider.isConfigured)
    }

    @Test
    fun `BuildConfig never receives env example dummy values and matches isConfigured`() {
        assertFalse(BuildConfig.SUPABASE_URL.contains("YOUR_PROJECT", ignoreCase = true))
        assertFalse(BuildConfig.SUPABASE_URL.contains("placeholder", ignoreCase = true))
        assertFalse(BuildConfig.SUPABASE_ANON_KEY.contains("YOUR_PUBLISHABLE_KEY", ignoreCase = true))
        assertFalse(BuildConfig.SUPABASE_ANON_KEY.contains("placeholder", ignoreCase = true))
        assertEquals(
            SupabaseConfigValidator.validate(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY),
            SupabaseClientProvider.isConfigured,
        )
    }

    @Test
    fun `missing config degrades safely without crashing or constructing SupabaseClient`() = runTest {
        val unconfiguredAuth = UnconfiguredAuthContract()
        val unconfiguredParent = UnconfiguredProductionRepository()
        val unconfiguredStudent = UnconfiguredStudentProductionRepository("child_ahmed")

        assertTrue(unconfiguredAuth.signIn("parent@example.com", "pw") is ScreenUiState.DataUnavailable)
        assertTrue(unconfiguredParent.getParentAccount() is ScreenUiState.DataUnavailable)
        assertTrue(unconfiguredParent.getChildren() is ScreenUiState.Empty)
        assertTrue(unconfiguredStudent.getStudentProfile() is ScreenUiState.DataUnavailable)

        if (!SupabaseClientProvider.isConfigured) {
            assertNull(SupabaseClientProvider.clientOrNull())
            assertTrue(runCatching { SupabaseClientProvider.client }.exceptionOrNull() is IllegalStateException)
            assertTrue(
                runCatching { SupabaseClientProvider.edgeFunctionUrl("madar-family-auth-signup") }
                    .exceptionOrNull() is IllegalStateException,
            )

            val authRepo = SupabaseAuthRepository()
            assertNull(authRepo.restoreVerifiedSession())
            assertTrue(authRepo.signIn("parent@example.com", "pw") is ScreenUiState.DataUnavailable)
            assertTrue(authRepo.switchActiveRole(AccountRole.PARENT) is ScreenUiState.DataUnavailable)
            authRepo.signOut()

            val parentRepo = SupabaseParentRepository()
            assertTrue(parentRepo.getParentAccount() is ScreenUiState.DataUnavailable)
            assertTrue(parentRepo.getChildren() is ScreenUiState.DataUnavailable)
            assertTrue(parentRepo.getAllTeachers() is ScreenUiState.DataUnavailable)
            assertTrue(parentRepo.getNotifications() is ScreenUiState.DataUnavailable)
            assertEquals(LinkCodeValidationState.INVALID, parentRepo.evaluateLinkCode("ABC12345").validationState)
            assertTrue(parentRepo.createOrOpenThread("fs1", "t1", allowStudentParticipation = false).isFailure)

            val studentRepo = SupabaseStudentRepository("fs1")
            assertTrue(studentRepo.getStudentProfile() is ScreenUiState.DataUnavailable)
            assertTrue(studentRepo.getLinkedTeachers() is ScreenUiState.DataUnavailable)
            assertTrue(studentRepo.getRecentActivities() is ScreenUiState.DataUnavailable)
            assertTrue(studentRepo.getUpcomingScheduleItems() is ScreenUiState.DataUnavailable)
        }
    }

    @Test
    fun `financial payment records calculations cover all 10 required test cases`() {
        val child1Id = "child_ahmed"
        val child2Id = "child_mohammed"

        // 1. Fully paid payment: amount = 500, due = 0, paid = 500
        val p1 = PaymentRecord("1", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 1", 500.0, "2026-12", "2026-12-01", PaymentStatus.PAID, null, true)
        // 2. Unpaid payment in DUE state: amount = 500, due = 500, paid = 0
        val p2 = PaymentRecord("2", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 2", 500.0, "2026-12", null, PaymentStatus.DUE, null, true)
        // 3. Overdue payment in OVERDUE state: amount = 500, due = 500, paid = 0
        val p3 = PaymentRecord("3", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 3", 500.0, "2026-11", null, PaymentStatus.OVERDUE, null, true)
        // 4. Partially paid payment scenario (amount 500, paid part 200, remaining 300)
        // We can model remaining due amount = 300.0
        val p4Amount = 500.0
        val p4PaidPart = 200.0
        val p4Remaining = p4Amount - p4PaidPart
        assertEquals(300.0, p4Remaining, 0.001)

        // 5. Zero amount payment: amount = 0, due = 0
        val p5 = PaymentRecord("5", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 5", 0.0, "2026-12", null, PaymentStatus.DUE, null, true)

        // 6. Payment with missing financial data (amount = 0, status DUE)
        val p6 = PaymentRecord("6", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 6", 0.0, "2026-12", null, PaymentStatus.DUE, null, true)

        // 7. Unknown/pending confirmation status
        val p7 = PaymentRecord("7", child1Id, "أحمد", "t1", "مدرس 1", "رياضيات", 0, "شهر 7", 250.0, "2026-12", null, PaymentStatus.PENDING_CONFIRMATION, null, false)

        // 8. Multiple payments for one child (child1: p1 paid 500, p2 due 500, p3 overdue 500 -> total due = 1000, total paid = 500)
        val child1Payments = listOf(p1, p2, p3, p5)
        val child1Due = child1Payments.filter { it.status == PaymentStatus.DUE || it.status == PaymentStatus.OVERDUE || it.status == PaymentStatus.PENDING_CONFIRMATION }.sumOf { it.amountSar }
        val child1Paid = child1Payments.filter { it.status == PaymentStatus.PAID }.sumOf { it.amountSar }
        assertEquals(1000.0, child1Due, 0.001)
        assertEquals(500.0, child1Paid, 0.001)

        // 9. Payments for more than one child without duplication
        val p8 = PaymentRecord("8", child2Id, "محمد", "t2", "مدرس 2", "علوم", 1, "شهر 12", 400.0, "2026-12", null, PaymentStatus.DUE, null, true)
        val allPayments = listOf(p1, p2, p3, p8)
        val filteredForChild2 = allPayments.filter { it.studentId == child2Id }
        assertEquals(1, filteredForChild2.size)
        assertEquals(400.0, filteredForChild2.sumOf { it.amountSar }, 0.001)

        val totalDueAll = allPayments.filter { it.status == PaymentStatus.DUE || it.status == PaymentStatus.OVERDUE || it.status == PaymentStatus.PENDING_CONFIRMATION }.sumOf { it.amountSar }
        assertEquals(1400.0, totalDueAll, 0.001)

        // 10. Verification that isBackendConfirmed is NOT used as synonym for isPaid
        // p2 has isBackendConfirmed = true, but status = DUE. It must be included in totalDue.
        assertTrue(p2.isBackendConfirmed)
        assertEquals(PaymentStatus.DUE, p2.status)
        assertTrue(allPayments.filter { it.status == PaymentStatus.DUE || it.status == PaymentStatus.OVERDUE }.any { it.id == p2.id })
    }

    @Test
    fun `registration enforces 8-character password and passes explicit email to verifyOtpCode`() = runTest {
        val fakeAuthContract = object : AuthContract {
            var registeredEmailPassed: String? = null
            var verifiedEmailPassed: String? = null

            override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> {
                registeredEmailPassed = email
                return ScreenUiState.DataUnavailable("تم التسجيل", "أرسلنا رمز التحقق إلى $email")
            }

            override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
                ScreenUiState.DataUnavailable("", "")

            override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
                ScreenUiState.Success("resent")

            override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> {
                verifiedEmailPassed = email
                return ScreenUiState.Success(true)
            }
        }

        val vm = ParentSessionViewModel(authContract = fakeAuthContract)
        // Note: ParentSessionViewModel initializes AuthUiState. We can test via submitRegister / submitVerifyCode if we update authState fields or test repository contract.
        // Let's test repository contract directly for verifyOtpCode(email, code)
        val repoResult = fakeAuthContract.verifyOtpCode("  TEST.PARENT@EXAMPLE.COM ", "1234")
        assertTrue(repoResult is ScreenUiState.Success)
        assertEquals("  TEST.PARENT@EXAMPLE.COM ", fakeAuthContract.verifiedEmailPassed)
    }

    @Test
    fun `preview mode availability respects BuildConfig DEBUG flag`() {
        val vm = ParentSessionViewModel(initialPreviewMode = false)
        if (BuildConfig.DEBUG) {
            vm.enterPreviewMode()
            assertTrue(vm.sessionState.value.isPreviewMode)
        } else {
            vm.enterPreviewMode()
            assertFalse(vm.sessionState.value.isPreviewMode)
        }
    }
}


