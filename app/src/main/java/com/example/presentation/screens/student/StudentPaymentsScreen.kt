package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.components.PaymentReceiptCard
import com.example.core.components.PaymentReceiptDetailSheet
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.PaymentSummaryCalculator
import com.example.domain.model.PaymentReceipt
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentPaymentsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedReceipt by remember { mutableStateOf<PaymentReceipt?>(null) }

    StudentCosmicTheme {
        val ext = MadarThemeTokens.colors
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.testTag("student_payments_screen"),
            topBar = {
                MadarTopBar(
                    title = "المدفوعات",
                    subtitle = "سجل الدفعات والإيصالات حسب الشهر والمدرس",
                    showBack = true,
                    onBackClick = onBack,
                    actions = {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("student_payments_refresh_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "تحديث المدفوعات",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            MadarScreenStateView(
                state = uiState.paymentReceipts,
                onRetry = onRetry,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) { receipts ->
                val monthGroups = remember(receipts) {
                    StudentPaymentHistoryGrouper.group(receipts)
                }
                val totalPaid = remember(receipts) { receipts.sumOf { it.amount } }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("student_payments_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "student_payments_intro") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_payments_summary"),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineStrong),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "سجل السداد المعتمد",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = PaymentSummaryCalculator.formatEgp(totalPaid),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.success,
                                )
                                Text(
                                    text = "إجمالي المبالغ الموجودة في إيصالاتك المؤكدة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "كل إيصال يوضح الشهر والمدرس والمادة وتاريخ الدفع. هذا السجل خاص بحسابك ولا يعرض بيانات أو مستحقات أي طالب آخر.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (monthGroups.isEmpty()) {
                        item(key = "student_payments_no_receipts") {
                            Text(
                                text = "لا توجد إيصالات مسجلة حتى الآن.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                                    .testTag("student_payments_empty"),
                            )
                        }
                    } else {
                        monthGroups.forEach { month ->
                            item(key = "student_payment_month_${month.year}_${month.month}") {
                                MadarSectionHeader(
                                    title = PaymentSummaryCalculator.formatMonthYearArabic(month.month, month.year),
                                    subtitle = "${month.transactionCount} عملية دفع • ${PaymentSummaryCalculator.formatEgp(month.totalPaid)}",
                                    showRule = true,
                                )
                            }

                            month.teacherGroups.forEach { teacher ->
                                item(key = "student_payment_teacher_${month.year}_${month.month}_${teacher.teacherId}_${teacher.subjectName}") {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("student_payment_teacher_${teacher.teacherId}_${month.year}_${month.month}"),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, ext.hairline),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = teacher.teacherName.ifBlank { "مدرس غير محدد" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = teacher.subjectName.ifBlank { "مادة دراسية" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${teacher.receipts.size} إيصال",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = PaymentSummaryCalculator.formatEgp(teacher.totalPaid),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ext.success,
                                                )
                                            }
                                        }
                                    }
                                }

                                items(
                                    items = teacher.receipts,
                                    key = { "student_payment_receipt_${it.transactionId}" },
                                ) { receipt ->
                                    PaymentReceiptCard(
                                        receipt = receipt,
                                        pdfContext = null,
                                        onClick = { selectedReceipt = receipt },
                                    )
                                }
                            }
                        }
                    }
                    item(key = "student_payments_footer") {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        selectedReceipt?.let { receipt ->
            PaymentReceiptDetailSheet(
                receipt = receipt,
                balanceContext = null,
                onDismiss = { selectedReceipt = null },
            )
        }
    }
}
