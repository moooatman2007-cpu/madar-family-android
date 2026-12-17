package com.example.presentation.screens.payments

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.components.PaymentReceiptCard
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.PaymentReceipt
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun PaymentsScreen(
    uiState: ParentDashboardUiState,
    onSelectStudentFilter: (String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    var selectedReceipt by remember { mutableStateOf<PaymentReceipt?>(null) }
    val paymentReceipts = (uiState.paymentReceipts as? ScreenUiState.Success)?.data.orEmpty()
        .filter { uiState.paymentStudentFilterId == null || it.studentId == uiState.paymentStudentFilterId }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "المركز المالي والمدفوعات",
                subtitle = "شاشة ولي الأمر فقط • مفصولة حسب كل مدرس",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("payments_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.payments,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { payments ->
            val filtered = payments.filter {
                uiState.paymentStudentFilterId == null || it.studentId == uiState.paymentStudentFilterId
            }

            val totalRemaining = filtered.sumOf { it.remainingAmountSar }
            val totalConfirmedPaid = filtered.sumOf { it.paidAmountSar }

            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                children.filter { it.canViewPayments }.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }

            // Strictly group by student and teacher so teacher A never mixes with teacher B
            val groupedByTeacher = filtered.groupBy { "${it.studentId}::${it.teacherId}" }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "pay_filters") {
                    MadarFilterChips(
                        options = studentOptions,
                        selected = uiState.paymentStudentFilterId,
                        onSelect = onSelectStudentFilter,
                        tagPrefix = "pay_student",
                    )
                }

                // Fintech-grade Editorial Ledger Band
                item(key = "pay_summary") {
                    Surface(
                        shape = MadarThemeTokens.shapes.ledgerContainer,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "ملخص الدفتر المالي",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "المتبقي للسداد",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${totalRemaining.toInt()} ج.م",
                                        style = MadarEditorialText.kpiHeroNumber,
                                        color = if (totalRemaining > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "بانتظار السداد والتأكيد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(ext.hairline),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "المدفوعات المؤكدة",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${totalConfirmedPaid.toInt()} ج.م",
                                        style = MadarEditorialText.kpiHeroNumber,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "مؤكدة من الخادم فقط",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "pay_isolation_notice") {
                    MadarEditorialBand {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "حماية الفصل المالي بين المدرسين",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.navyHeading,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "لكل مدرس سجل مالي مستقل تمامًا. لا يطلع أي مدرس على بيانات أو مستحقات مدرس آخر، ولا تُعتمد أي عملية كمدفوعة إلا بعد تأكيد الخادم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (groupedByTeacher.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد سجلات مالية",
                            description = "لم يتم تسجيل مستحقات أو دفعات للطالب المحدد.",
                        )
                    }
                } else {
                    groupedByTeacher.forEach { (_, records) ->
                        val head = records.first()
                        val accent = ext.teacherAccentAt(head.accentIndex)
                        item(key = "hdr_${head.studentId}_${head.teacherId}") {
                            MadarSectionHeader(
                                title = "${head.studentName} • ${head.subjectName}",
                                subtitle = "المدرس: ${head.teacherName}",
                                showRule = true,
                            )
                        }
                        items(records, key = { it.id }) { pay ->
                            // Never show unconfirmed payment as PAID
                            val displayStatus = if (!pay.isBackendConfirmed && pay.status == PaymentStatus.PAID) {
                                PaymentStatus.PENDING_CONFIRMATION
                            } else pay.status

                            val tone = when (displayStatus) {
                                PaymentStatus.PAID -> MadarBadgeTone.POSITIVE
                                PaymentStatus.PARTIAL -> MadarBadgeTone.INFO
                                PaymentStatus.DUE -> MadarBadgeTone.WARNING
                                PaymentStatus.OVERDUE -> MadarBadgeTone.DANGER
                                PaymentStatus.PENDING_CONFIRMATION -> MadarBadgeTone.INFO
                            }

                            MadarCard(
                                accentStripColor = accent,
                                shape = MadarThemeTokens.shapes.ledgerContainer,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = pay.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.navyHeading,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MadarBadge(text = displayStatus.labelAr, tone = tone, showDot = true)
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "قيمة الاشتراك: ${pay.amountSar.toInt()} ج.م",
                                        style = MadarEditorialText.kpiMediumNumber,
                                        color = ext.navyHeading,
                                    )
                                    Text(
                                        text = if (pay.paidDateLabel != null) "آخر دفعة: ${pay.paidDateLabel}" else "الاستحقاق: ${pay.dueDateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "المدفوع: ${pay.paidAmountSar.toInt()} ج.م",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "المتبقي: ${pay.remainingAmountSar.toInt()} ج.م",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (pay.remainingAmountSar > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (paymentReceipts.isNotEmpty()) {
                    item(key = "actual_payment_receipts_hdr") {
                        MadarSectionHeader(
                            title = "إيصالات التحصيل الفعلية",
                            subtitle = "كل عملية دفع لها إيصال مستقل، بما فيها الدفعات الجزئية.",
                            showRule = true,
                        )
                    }
                    items(paymentReceipts, key = { "parent_receipt_${it.transactionId}" }) { receipt ->
                        PaymentReceiptCard(
                            receipt = receipt,
                            onClick = { selectedReceipt = receipt },
                        )
                    }
                }
            }
        }
    }

    selectedReceipt?.let { rec ->
        MadarInfoDialog(
            title = "إيصال سداد مؤكد",
            message = "رقم الإيصال: ${rec.receiptNumber}\nالطالب: ${rec.studentName}\nالمدرس: ${rec.teacherName} (${rec.subjectName})\nالبند: شهر ${rec.paymentMonth}/${rec.paymentYear}\nالمبلغ: ${rec.amount.toInt()} ج.م\nطريقة الدفع: ${rec.paymentMethod}\nتاريخ التأكيد: ${rec.paidAt.take(10)}",
            onDismiss = { selectedReceipt = null },
        )
    }
}
