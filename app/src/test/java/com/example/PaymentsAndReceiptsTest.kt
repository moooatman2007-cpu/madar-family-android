package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.MadarTheme
import com.example.core.util.PaymentReceiptPdfExporter
import com.example.core.util.PaymentSummaryCalculator
import com.example.core.util.PdfOpenResult
import com.example.data.remote.ParentPaymentBalanceDto
import com.example.data.remote.PaymentReceiptDto
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.ChildStudent
import com.example.domain.model.ParentAccount
import com.example.domain.model.PaymentReceipt
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TrackingStatus
import com.example.presentation.screens.home.HomeDashboardScreen
import com.example.presentation.screens.payments.PaymentsScreen
import com.example.presentation.screens.student.StudentAccountSettingsScreen
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.StudentDashboardUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaymentsAndReceiptsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // Robolectric assigns a unique temp cacheDir per test method while AndroidX FileProvider
        // caches its parsed roots statically per authority for the lifetime of the JVM.
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
        // Robolectric 4.16.1 does not back native Skia PdfDocument on SDK 36; supply minimal
        // valid PDF-1.4 bytes solely to exercise FileProvider, MediaStore, View & Share flows.
        PaymentReceiptPdfExporter.testPdfBytesOverride = { receipt, _ ->
            "%PDF-1.4\n%MADAR-${receipt.receiptNumber}\n%%EOF\n".toByteArray(Charsets.UTF_8)
        }
    }

    @After
    fun tearDown() {
        PaymentReceiptPdfExporter.testPdfBytesOverride = null
    }

    private val parentAccount = ParentAccount(
        id = "parent-1",
        fullName = "أ. ولي الأمر",
        email = "parent@madar.test",
        phone = "01000000000",
        roleLabel = "ولي أمر",
        isPreviewMode = false,
    )

    private val authorizedChild = ChildStudent(
        id = "student-1",
        fullName = "أحمد محمود",
        gradeLevel = "الصف الثاني الثانوي",
        schoolName = "مدرسة النور",
        avatarColorIndex = 0,
        trackingStatus = TrackingStatus.ON_TRACK,
        todayAttendanceLabel = "حاضر",
        teachersCount = 1,
        pendingHomeworkCount = 0,
        upcomingExamsCount = 0,
        absenceCountThisMonth = 0,
        lastActivityText = "اليوم",
        canViewPayments = true,
    )

    private val restrictedChild = ChildStudent(
        id = "student-2",
        fullName = "سارة محمود",
        gradeLevel = "الصف الثالث الإعدادي",
        schoolName = "مدرسة النور",
        avatarColorIndex = 1,
        trackingStatus = TrackingStatus.ON_TRACK,
        todayAttendanceLabel = "حاضر",
        teachersCount = 1,
        pendingHomeworkCount = 0,
        upcomingExamsCount = 0,
        absenceCountThisMonth = 0,
        lastActivityText = "اليوم",
        canViewPayments = false,
    )

    private val fullyPaidRecord = PaymentRecord(
        id = "pay-full-1",
        studentId = "student-1",
        studentName = "أحمد محمود",
        teacherId = "teacher-1",
        teacherName = "أ. محمد عبد السلام",
        subjectName = "الرياضيات",
        accentIndex = 0,
        title = "مصروفات شهر 12/2026",
        amountSar = 400.0,
        dueDateLabel = "2026-12",
        paidDateLabel = "2026-12-26T15:04:00+00:00",
        status = PaymentStatus.PAID,
        isBackendConfirmed = true,
        paidAmountSar = 400.0,
        remainingAmountSar = 0.0,
    )

    private val partialRecord = PaymentRecord(
        id = "pay-partial-1",
        studentId = "student-1",
        studentName = "أحمد محمود",
        teacherId = "teacher-2",
        teacherName = "أ. سلمى الخطيب",
        subjectName = "اللغة الإنجليزية",
        accentIndex = 1,
        title = "مصروفات شهر 12/2026",
        amountSar = 500.0,
        dueDateLabel = "2026-12",
        paidDateLabel = "2026-12-27T12:00:00+00:00",
        status = PaymentStatus.PARTIAL,
        isBackendConfirmed = true,
        paidAmountSar = 200.0,
        remainingAmountSar = 300.0,
    )

    private val twoPaymentReceipt1 = PaymentReceipt(
        transactionId = "11111111-1111-4111-8111-111111111111",
        receiptNumber = "MD-111111111111",
        studentId = "student-1",
        studentName = "أحمد محمود",
        teacherId = "teacher-1",
        teacherName = "أ. محمد عبد السلام",
        subjectName = "الرياضيات",
        paymentYear = 2026,
        paymentMonth = 12,
        amount = 150.0,
        paymentMethod = "cash",
        note = "الدفعة الأولى",
        paidAt = "2026-12-10T10:00:00+00:00",
    )

    private val twoPaymentReceipt2 = PaymentReceipt(
        transactionId = "22222222-2222-4222-8222-222222222222",
        receiptNumber = "MD-222222222222",
        studentId = "student-1",
        studentName = "أحمد محمود",
        teacherId = "teacher-1",
        teacherName = "أ. محمد عبد السلام",
        subjectName = "الرياضيات",
        paymentYear = 2026,
        paymentMonth = 12,
        amount = 250.0,
        paymentMethod = "mobile_wallet",
        note = "الدفعة الثانية والأخيرة",
        paidAt = "2026-12-26T15:04:00+00:00",
    )

    private fun baseParentUiState(
        children: List<ChildStudent> = listOf(authorizedChild),
        selectedChild: ChildStudent? = authorizedChild,
        paymentsState: ScreenUiState<List<PaymentRecord>>,
        receiptsState: ScreenUiState<List<PaymentReceipt>>,
    ) = ParentDashboardUiState(
        parentAccount = ScreenUiState.Success(parentAccount),
        children = ScreenUiState.Success(children),
        selectedChild = selectedChild,
        payments = paymentsState,
        paymentReceipts = receiptsState,
        selectedChildTeachers = ScreenUiState.Success(emptyList()),
        attendance = ScreenUiState.Success(emptyList()),
        homework = ScreenUiState.Success(emptyList()),
        exams = ScreenUiState.Success(emptyList()),
        upcomingItems = ScreenUiState.Success(emptyList()),
        messageThreads = ScreenUiState.Success(emptyList()),
    )

    // 1. Full monthly subscription paid -> PAID status ("مدفوع بالكامل")
    @Test
    fun `full payment shows paid status when backend confirmed`() {
        val dto = ParentPaymentBalanceDto(
            sourceId = "srv-1",
            familyStudentId = "student-1",
            teacherStudentId = "ts-1",
            teacherId = "teacher-1",
            studentName = "أحمد محمود",
            teacherName = "أ. محمد عبد السلام",
            subjectName = "الرياضيات",
            paymentYear = 2026,
            paymentMonth = 12,
            dueAmount = 400.0,
            paidAmount = 400.0,
            remainingAmount = 0.0,
            paymentStatus = "PAID",
            lastPaidAt = "2026-12-26T15:04:00+00:00",
            createdAt = "2026-12-01T00:00:00+00:00",
        )
        val mapped = MadarDtoMappers.mapParentPaymentBalance(dto)
        assertEquals(PaymentStatus.PAID, PaymentSummaryCalculator.resolveDisplayStatus(mapped))
        assertEquals("مدفوع بالكامل", PaymentSummaryCalculator.displayStatusLabel(mapped.status))
        assertEquals(0.0, mapped.remainingAmountSar, 0.001)
    }

    // 2. Partial payment shows paid and remaining clearly
    @Test
    fun `partial payment renders paid and remaining amounts clearly`() {
        val state = baseParentUiState(
            paymentsState = ScreenUiState.Success(listOf(partialRecord)),
            receiptsState = ScreenUiState.Success(emptyList()),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(
                    uiState = state,
                    onSelectStudentFilter = {},
                    onRetry = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payments_list")
            .performScrollToNode(hasTestTag("payment_record_card_${partialRecord.id}"))
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("مدفوع جزئيًا", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("200 ج.م", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("300 ج.م", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    // 3. Two transactions for one month -> two independent receipts with exact cumulative balances
    @Test
    fun `two transactions produce two independent receipts and exact cumulative context`() {
        val allReceipts = listOf(twoPaymentReceipt2, twoPaymentReceipt1)
        val ctx1 = PaymentSummaryCalculator.computeReceiptBalanceContext(
            receipt = twoPaymentReceipt1,
            allReceipts = allReceipts,
            records = listOf(fullyPaidRecord),
        )
        val ctx2 = PaymentSummaryCalculator.computeReceiptBalanceContext(
            receipt = twoPaymentReceipt2,
            allReceipts = allReceipts,
            records = listOf(fullyPaidRecord),
        )
        assertNotNull(ctx1)
        assertEquals(150.0, ctx1!!.totalPaidAtRecord!!, 0.001)
        assertEquals(250.0, ctx1.remainingAfterRecord!!, 0.001)
        assertTrue(ctx1.isCumulativeUpToTransaction)

        assertNotNull(ctx2)
        assertEquals(400.0, ctx2!!.totalPaidAtRecord!!, 0.001)
        assertEquals(0.0, ctx2.remainingAfterRecord!!, 0.001)
        assertTrue(ctx2.isCumulativeUpToTransaction)

        val state = baseParentUiState(
            paymentsState = ScreenUiState.Success(listOf(fullyPaidRecord)),
            receiptsState = ScreenUiState.Success(allReceipts),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(uiState = state, onSelectStudentFilter = {}, onRetry = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payments_list")
            .performScrollToNode(hasTestTag("payment_receipt_card_${twoPaymentReceipt1.transactionId}"))
        composeRule.onNodeWithTag("payment_receipt_card_${twoPaymentReceipt1.transactionId}").assertExists()
        composeRule.onNodeWithTag("payments_list")
            .performScrollToNode(hasTestTag("payment_receipt_card_${twoPaymentReceipt2.transactionId}"))
        composeRule.onNodeWithTag("payment_receipt_card_${twoPaymentReceipt2.transactionId}").assertExists()
    }

    // 4. Totals match server records exactly
    @Test
    fun `totals match server records sum`() {
        val totals = PaymentSummaryCalculator.computeTotals(listOf(fullyPaidRecord, partialRecord))
        assertEquals(600.0, totals.totalPaid, 0.001)
        assertEquals(300.0, totals.totalRemaining, 0.001)
        assertEquals(900.0, totals.totalDue, 0.001)
    }

    // 5. Export PDF writes valid PDF bytes to cache file
    @Test
    fun `writeReceiptToCache writes valid pdf bytes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = PaymentReceiptPdfExporter.writeReceiptToCache(context, twoPaymentReceipt1)
        assertTrue(file.exists())
        val content = file.readText(Charsets.UTF_8)
        assertTrue(content.startsWith("%PDF-1.4"))
        assertTrue(content.contains(twoPaymentReceipt1.receiptNumber))
        assertEquals(PaymentReceiptPdfExporter.fileName(twoPaymentReceipt1), file.name)
        assertFalse(file.name.contains("/"))
    }

    // 6. Open PDF uses FileProvider content URI + ACTION_VIEW + READ grant and handles missing viewer safely
    @Test
    fun `open pdf returns NoViewer when no pdf app exists and uses safe content uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = PaymentReceiptPdfExporter.open(context, twoPaymentReceipt1)
        assertTrue("Expected NoViewer but got: $result", result is PdfOpenResult.NoViewer)
        val noViewer = result as PdfOpenResult.NoViewer
        assertEquals("content", noViewer.uri.scheme)
        assertTrue(noViewer.uri.toString().contains(context.packageName + ".fileprovider"))
    }

    // 7. Share PDF uses ACTION_SEND with safe content URI and read URI permission
    @Test
    fun `share pdf launches chooser with content uri and read permission`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exportResult = PaymentReceiptPdfExporter.share(context, twoPaymentReceipt1).getOrThrow()
        assertNotNull(exportResult.uri)
        assertEquals("content", exportResult.uri!!.scheme)
        val nextIntent = shadowOf(context as Application).nextStartedActivity
        assertNotNull(nextIntent)
        assertEquals(Intent.ACTION_CHOOSER, nextIntent.action)
        val sendIntent = nextIntent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(sendIntent)
        assertEquals(Intent.ACTION_SEND, sendIntent!!.action)
        assertEquals("application/pdf", sendIntent.type)
        assertTrue((sendIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    // 8. Legacy paid row without transaction receipt shows clear notice and does NOT fabricate a receipt
    @Test
    fun `legacy paid record without transaction shows unavailable receipt notice`() {
        assertTrue(PaymentSummaryCalculator.isLegacyPaidWithoutDigitalReceipt(fullyPaidRecord, emptyList()))
        val state = baseParentUiState(
            paymentsState = ScreenUiState.Success(listOf(fullyPaidRecord)),
            receiptsState = ScreenUiState.Success(emptyList()),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(uiState = state, onSelectStudentFilter = {}, onRetry = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payments_list")
            .performScrollToNode(hasTestTag("legacy_paid_no_receipt_${fullyPaidRecord.id}"))
        composeRule.onNodeWithTag("legacy_paid_no_receipt_${fullyPaidRecord.id}").assertExists()
        assertTrue(composeRule.onAllNodesWithText("الإيصال الرقمي غير متاح", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertEquals(0, composeRule.onAllNodesWithTag("payment_receipt_card_${twoPaymentReceipt1.transactionId}").fetchSemanticsNodes().size)
    }

    // 9. Restricted child (can_view_payments = false) is completely hidden from Home and PaymentsScreen
    @Test
    fun `restricted child payment data is hidden from home and payments screen`() {
        val restrictedPayment = fullyPaidRecord.copy(
            id = "pay-secret",
            studentId = restrictedChild.id,
            studentName = restrictedChild.fullName,
        )
        val restrictedReceipt = twoPaymentReceipt1.copy(
            transactionId = "secret-tx",
            studentId = restrictedChild.id,
            studentName = restrictedChild.fullName,
        )
        assertNull(
            PaymentSummaryCalculator.computeHomePaymentSummary(
                child = restrictedChild,
                allPayments = listOf(restrictedPayment),
                allReceipts = listOf(restrictedReceipt),
            ),
        )

        val state = baseParentUiState(
            children = listOf(restrictedChild),
            selectedChild = restrictedChild,
            paymentsState = ScreenUiState.Success(listOf(restrictedPayment)),
            receiptsState = ScreenUiState.Success(listOf(restrictedReceipt)),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(uiState = state, onSelectStudentFilter = {}, onRetry = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("payment_record_card_pay-secret").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("payment_receipt_card_secret-tx").fetchSemanticsNodes().size)
        assertTrue(composeRule.onAllNodesWithText("لا توجد صلاحية لعرض المدفوعات", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    // 10. Unconfirmed PAID or offline error never fabricates PAID status
    @Test
    fun `unconfirmed paid record resolves to pending confirmation`() {
        val unconfirmed = fullyPaidRecord.copy(isBackendConfirmed = false, status = PaymentStatus.PAID)
        assertEquals(PaymentStatus.PENDING_CONFIRMATION, PaymentSummaryCalculator.resolveDisplayStatus(unconfirmed))
        assertEquals("بانتظار تأكيد الخادم", PaymentSummaryCalculator.displayStatusLabel(PaymentStatus.PENDING_CONFIRMATION))

        val errorState = baseParentUiState(
            paymentsState = ScreenUiState.Error("تعذر الاتصال", "انقطع الاتصال بالإنترنت"),
            receiptsState = ScreenUiState.Error("تعذر الاتصال", "انقطع الاتصال بالإنترنت"),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(uiState = errorState, onSelectStudentFilter = {}, onRetry = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("انقطع الاتصال بالإنترنت", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("مدفوع بالكامل", substring = true).fetchSemanticsNodes().isEmpty())
    }

    // 11. Refresh button triggers reload for newly recorded teacher payments
    @Test
    fun `refresh button invokes retry callback`() {
        var refreshClicks = 0
        val state = baseParentUiState(
            paymentsState = ScreenUiState.Success(listOf(partialRecord)),
            receiptsState = ScreenUiState.Success(listOf(twoPaymentReceipt1)),
        )
        composeRule.setContent {
            MadarTheme {
                PaymentsScreen(
                    uiState = state,
                    onSelectStudentFilter = {},
                    onRetry = { refreshClicks++ },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payments_refresh_btn").performClick()
        assertEquals(1, refreshClicks)
    }

    // 12. Receipt detail sheet opens from Home Dashboard with Open/Download/Share buttons
    @Test
    fun `latest receipt opens detail sheet from home dashboard`() {
        val state = baseParentUiState(
            paymentsState = ScreenUiState.Success(listOf(fullyPaidRecord)),
            receiptsState = ScreenUiState.Success(listOf(twoPaymentReceipt2, twoPaymentReceipt1)),
        )
        composeRule.setContent {
            MadarTheme {
                HomeDashboardScreen(
                    uiState = state,
                    isPreviewMode = false,
                    onSelectChild = {},
                    onOpenNotifications = {},
                    onOpenChildren = {},
                    onOpenChildProfile = {},
                    onOpenTeacherDetails = { _, _ -> },
                    onOpenAllTeachers = {},
                    onOpenSchedule = {},
                    onOpenHomework = {},
                    onOpenExams = {},
                    onOpenAttendance = {},
                    onOpenPayments = {},
                    onOpenAnnouncements = {},
                    onOpenLinkChild = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("home_latest_receipt_button"))
        composeRule.onNodeWithTag("home_latest_receipt_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payment_receipt_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_open_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_download_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_share_pdf_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `student receipt sheet hides family balance and remaining amounts`() {
        val dto = PaymentReceiptDto(
            transactionId = twoPaymentReceipt1.transactionId,
            receiptNumber = twoPaymentReceipt1.receiptNumber,
            familyStudentId = twoPaymentReceipt1.studentId,
            teacherStudentId = "ts-1",
            teacherId = twoPaymentReceipt1.teacherId,
            studentName = twoPaymentReceipt1.studentName,
            teacherName = twoPaymentReceipt1.teacherName,
            subjectName = twoPaymentReceipt1.subjectName,
            paymentYear = 2026,
            paymentMonth = 12,
            amount = 150.0,
            paymentMethod = "cash",
            paidAt = twoPaymentReceipt1.paidAt,
        )
        val studentReceipt = MadarDtoMappers.mapPaymentReceipt(dto)
        composeRule.setContent {
            MadarTheme {
                StudentAccountSettingsScreen(
                    uiState = StudentDashboardUiState(
                        paymentReceipts = ScreenUiState.Success(listOf(studentReceipt)),
                    ),
                    sessionState = ParentSessionUiState(),
                    onToggleDarkTheme = {},
                    onToggleRtl = {},
                    onOpenJoinTeacher = {},
                    onOpenNotificationsSettings = {},
                    onOpenMessaging = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onChangePassword = { _, _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_account_list")
            .performScrollToNode(hasTestTag("payment_receipt_card_${studentReceipt.transactionId}"))
        composeRule.onNodeWithTag("payment_receipt_card_${studentReceipt.transactionId}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payment_receipt_detail_sheet").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("المتبقي بعد العملية", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("إجمالي المدفوع للشهر", substring = true).fetchSemanticsNodes().isEmpty())
    }
}
