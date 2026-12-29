package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.PaymentReceipt
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.student.StudentPaymentHistoryGrouper
import com.example.presentation.screens.student.StudentPaymentsScreen
import com.example.presentation.state.StudentDashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudentPaymentsScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val decemberReceiptOne = PaymentReceipt(
        transactionId = "11111111-1111-4111-8111-111111111111",
        receiptNumber = "MD-111111111111",
        studentId = "student-bound",
        studentName = "أحمد محمود",
        teacherId = "teacher-math",
        teacherName = "أ. محمد عبد السلام",
        subjectName = "الرياضيات",
        paymentYear = 2026,
        paymentMonth = 12,
        amount = 150.0,
        paymentMethod = "cash",
        note = null,
        paidAt = "2026-12-10T10:00:00+00:00",
    )

    private val decemberReceiptTwo = decemberReceiptOne.copy(
        transactionId = "22222222-2222-4222-8222-222222222222",
        receiptNumber = "MD-222222222222",
        amount = 250.0,
        paidAt = "2026-12-26T15:04:00+00:00",
    )

    private val novemberReceipt = decemberReceiptOne.copy(
        transactionId = "33333333-3333-4333-8333-333333333333",
        receiptNumber = "MD-333333333333",
        teacherId = "teacher-english",
        teacherName = "أ. سلمى الخطيب",
        subjectName = "اللغة الإنجليزية",
        paymentYear = 2026,
        paymentMonth = 11,
        amount = 200.0,
        paidAt = "2026-11-18T12:30:00+00:00",
    )

    @Test
    fun `history groups transactions by month and teacher without losing partial receipts`() {
        val groups = StudentPaymentHistoryGrouper.group(
            listOf(novemberReceipt, decemberReceiptOne, decemberReceiptTwo),
        )

        assertEquals(listOf(12, 11), groups.map { it.month })
        assertEquals(2, groups.first().transactionCount)
        assertEquals(400.0, groups.first().totalPaid, 0.001)
        assertEquals(1, groups.first().teacherGroups.size)
        assertEquals(2, groups.first().teacherGroups.single().receipts.size)
        assertEquals(1, groups.last().teacherGroups.size)
        assertEquals("أ. سلمى الخطيب", groups.last().teacherGroups.single().teacherName)
    }

    @Test
    fun `student sees month teacher and receipt with detail and PDF actions`() {
        val uiState = StudentDashboardUiState(
            paymentReceipts = ScreenUiState.Success(
                listOf(decemberReceiptTwo, decemberReceiptOne),
            ),
        )

        composeRule.setContent {
            MadarTheme {
                StudentPaymentsScreen(
                    uiState = uiState,
                    onRetry = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("ديسمبر 2026").assertIsDisplayed()
        composeRule.onNodeWithText("أ. محمد عبد السلام").assertIsDisplayed()
        composeRule.onNodeWithText("الرياضيات").assertIsDisplayed()
        val receiptCardTag = "payment_receipt_card_${decemberReceiptOne.transactionId}"
        composeRule.onNodeWithTag("student_payments_list")
            .performScrollToNode(hasTestTag(receiptCardTag))
        composeRule.onNodeWithTag(receiptCardTag).assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payment_receipt_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_download_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_open_pdf_btn").performScrollTo().assertIsDisplayed()
    }
}
