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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.components.PaymentReceiptCard
import com.example.core.components.PaymentReceiptDetailSheet
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.MadarDateTimeFormatter
import com.example.core.util.PaymentSummaryCalculator
import com.example.domain.model.PaymentReceipt
import com.example.domain.model.PaymentRecord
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
    val authorizedChildren = remember(children) { children.filter { it.canViewPayments } }
    val authorizedStudentIds = remember(authorizedChildren, children) {
        if (children.isNotEmpty()) authorizedChildren.map { it.id }.toSet() else null
    }
    var selectedReceipt by remember { mutableStateOf<PaymentReceipt?>(null) }

    val allAuthorizedReceipts = remember(uiState.paymentReceipts, authorizedStudentIds) {
        (uiState.paymentReceipts as? ScreenUiState.Success)?.data.orEmpty().filter { receipt ->
            authorizedStudentIds == null || receipt.studentId in authorizedStudentIds
        }
    }
    val effectiveStudentFilterId = remember(uiState.paymentStudentFilterId, authorizedStudentIds) {
        val current = uiState.paymentStudentFilterId
        if (current != null && authorizedStudentIds != null && current !in authorizedStudentIds) {
            null
        } else {
            current
        }
    }
    val filteredReceipts = remember(allAuthorizedReceipts, effectiveStudentFilterId) {
        allAuthorizedReceipts.filter {
            effectiveStudentFilterId == null || it.studentId == effectiveStudentFilterId
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "المركز المالي والمدفوعات",
                subtitle = "شاشة ولي الأمر فقط • مفصولة حسب كل طالب ومدرس",
                showBack = true,
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("payments_refresh_btn"),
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
        modifier = Modifier.testTag("payments_screen"),
    ) { padding ->
        if (children.isNotEmpty() && authorizedChildren.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                MadarEmptyState(
                    title = "لا توجد صلاحية لعرض المدفوعات",
                    description = "لا يملك حسابك صلاحية الاطلاع على المدفوعات لأي ابن مرتبط حاليًا.",
                )
            }
            return@Scaffold
        }

        MadarScreenStateView(
            state = uiState.payments,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { payments ->
            val authorizedPayments = payments.filter {
                authorizedStudentIds == null || it.studentId in authorizedStudentIds
            }
            val filtered = authorizedPayments.filter {
                effectiveStudentFilterId == null || it.studentId == effectiveStudentFilterId
            }

            val totals = PaymentSummaryCalculator.computeTotals(filtered)
            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                authorizedChildren.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }

            // Strictly group by student and teacher so teacher A never mixes with teacher B
            val groupedByTeacher = filtered.groupBy { "${it.studentId}::${it.teacherId}" }

            LazyColumn(
                modifier = Modifier.testTag("payments_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "pay_filters") {
                    MadarFilterChips(
                        options = studentOptions,
                        selected = effectiveStudentFilterId,
                        onSelect = onSelectStudentFilter,
                        tagPrefix = "pay_student",
                    )
                }

                // Three Clear Statistical KPI Cards: Paid, Remaining, Due
                item(key = "pay_summary") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "ملخص المركز المالي (بالجنيه المصري)",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PaymentKpiCard(
                                label = "إجمالي المدفوع",
                                value = PaymentSummaryCalculator.formatEgp(totals.totalPaid),
                                subtitle = "مؤكد من الخادم",
                                valueColor = ext.success,
                                containerColor = ext.mintContainer.copy(alpha = if (ext.isDark) 0.45f else 0.55f),
                                borderColor = ext.mintBorder,
                                testTag = "pay_kpi_paid",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            PaymentKpiCard(
                                label = "إجمالي المتبقي",
                                value = PaymentSummaryCalculator.formatEgp(totals.totalRemaining),
                                subtitle = if (totals.totalRemaining > 0.005) "مستحق السداد" else "لا يوجد متبقٍ",
                                valueColor = if (totals.totalRemaining > 0.005) MaterialTheme.colorScheme.error else ext.success,
                                containerColor = if (totals.totalRemaining > 0.005) {
                                    ext.coralContainer.copy(alpha = if (ext.isDark) 0.45f else 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                borderColor = if (totals.totalRemaining > 0.005) ext.coralBorder else ext.hairlineStrong,
                                testTag = "pay_kpi_remaining",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            PaymentKpiCard(
                                label = "إجمالي المستحقات",
                                value = PaymentSummaryCalculator.formatEgp(totals.totalDue),
                                subtitle = "قيمة الاشتراكات",
                                valueColor = ext.navyHeading,
                                containerColor = MaterialTheme.colorScheme.surface,
                                borderColor = ext.hairlineStrong,
                                testTag = "pay_kpi_due",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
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
                            text = "لكل طالب وكل مدرس سجل مالي مستقل تمامًا. لا يطلع أي مدرس على بيانات أو مستحقات مدرس آخر، ولا تُعتمد أي عملية كمدفوعة بالكامل إلا بعد تأكيد الخادم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (groupedByTeacher.isEmpty()) {
                    item(key = "pay_empty") {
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
                            MonthlyPaymentCard(
                                record = pay,
                                accentColor = accent,
                                isLegacyWithoutReceipt = PaymentSummaryCalculator.isLegacyPaidWithoutDigitalReceipt(
                                    record = pay,
                                    receipts = allAuthorizedReceipts,
                                ),
                            )
                        }
                    }
                }

                // Dedicated Payment Receipts Section
                item(key = "actual_payment_receipts_hdr") {
                    Spacer(Modifier.height(4.dp))
                    MadarSectionHeader(
                        title = "إيصالات الدفع",
                        subtitle = "كل عملية دفع لها إيصال مستقل، بما فيها الدفعات الجزئية.",
                        showRule = true,
                    )
                }

                when (val receiptsState = uiState.paymentReceipts) {
                    is ScreenUiState.Error -> {
                        item(key = "receipts_error") {
                            MadarEditorialBand {
                                Text(
                                    text = receiptsState.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = receiptsState.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is ScreenUiState.NoInternet -> {
                        item(key = "receipts_no_internet") {
                            MadarEditorialBand {
                                Text(
                                    text = "لا يوجد اتصال بالإنترنت",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = receiptsState.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is ScreenUiState.NoPermission -> {
                        item(key = "receipts_no_permission") {
                            MadarEditorialBand {
                                Text(
                                    text = "لا توجد صلاحية لعرض الإيصالات",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = receiptsState.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is ScreenUiState.DataUnavailable -> {
                        item(key = "receipts_unavailable") {
                            MadarEditorialBand {
                                Text(
                                    text = receiptsState.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.navyHeading,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = receiptsState.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is ScreenUiState.Loading -> {
                        item(key = "receipts_loading") {
                            MadarEditorialBand {
                                Text(
                                    text = "جارٍ تحميل إيصالات الدفع من الخادم...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is ScreenUiState.Empty, is ScreenUiState.Success -> {
                        if (filteredReceipts.isEmpty()) {
                            item(key = "receipts_empty") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ext.hairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("payments_receipts_empty"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "لا توجد إيصالات رقمية بعد",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ext.navyHeading,
                                            )
                                            Text(
                                                text = "ستظهر هنا الإيصالات الرسمية لكل معاملة دفع مسجلة في سجل المدرس.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(filteredReceipts, key = { "parent_receipt_${it.transactionId}" }) { receipt ->
                                val pdfContext = remember(receipt, allAuthorizedReceipts, authorizedPayments) {
                                    PaymentSummaryCalculator.computeReceiptBalanceContext(
                                        receipt = receipt,
                                        allReceipts = allAuthorizedReceipts,
                                        records = authorizedPayments,
                                    )
                                }
                                PaymentReceiptCard(
                                    receipt = receipt,
                                    pdfContext = pdfContext,
                                    onClick = { selectedReceipt = receipt },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedReceipt?.let { rec ->
        val authorizedPayments = (uiState.payments as? ScreenUiState.Success)?.data.orEmpty().filter {
            authorizedStudentIds == null || it.studentId in authorizedStudentIds
        }
        val balanceContext = remember(rec, allAuthorizedReceipts, authorizedPayments) {
            PaymentSummaryCalculator.computeReceiptBalanceContext(
                receipt = rec,
                allReceipts = allAuthorizedReceipts,
                records = authorizedPayments,
            )
        }
        PaymentReceiptDetailSheet(
            receipt = rec,
            balanceContext = balanceContext,
            onDismiss = { selectedReceipt = null },
        )
    }
}

@Composable
private fun PaymentKpiCard(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    containerColor: Color,
    borderColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MonthlyPaymentCard(
    record: PaymentRecord,
    accentColor: Color,
    isLegacyWithoutReceipt: Boolean,
) {
    val ext = MadarThemeTokens.colors
    val displayStatus = PaymentSummaryCalculator.resolveDisplayStatus(record)
    val statusLabel = PaymentSummaryCalculator.displayStatusLabel(displayStatus)
    val tone = when (displayStatus) {
        PaymentStatus.PAID -> MadarBadgeTone.POSITIVE
        PaymentStatus.PARTIAL -> MadarBadgeTone.INFO
        PaymentStatus.DUE -> MadarBadgeTone.WARNING
        PaymentStatus.OVERDUE -> MadarBadgeTone.DANGER
        PaymentStatus.PENDING_CONFIRMATION -> MadarBadgeTone.INFO
    }
    val periodLabel = PaymentSummaryCalculator.formatRecordPeriodLabel(record)
    val due = record.amountSar.coerceAtLeast(0.0)
    val paid = record.paidAmountSar.coerceIn(0.0, due)
    val remaining = record.remainingAmountSar.coerceAtLeast(0.0)
    val progress = if (due > 0.0) (paid / due).toFloat().coerceIn(0f, 1f) else 0f

    MadarCard(
        accentStripColor = accentColor,
        shape = MadarThemeTokens.shapes.ledgerContainer,
        modifier = Modifier.testTag("payment_record_card_${record.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                )
                Text(
                    text = "${record.subjectName} • ${record.teacherName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MadarBadge(text = statusLabel, tone = tone, showDot = true)
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "قيمة الاشتراك: ${PaymentSummaryCalculator.formatEgp(due)}",
                style = MadarEditorialText.kpiMediumNumber,
                color = ext.navyHeading,
            )
            Text(
                text = if (!record.paidDateLabel.isNullOrBlank()) {
                    "آخر دفعة: ${MadarDateTimeFormatter.formatDate(record.paidDateLabel)}"
                } else {
                    "الاستحقاق: ${MadarDateTimeFormatter.formatDate(record.dueDateLabel)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "المدفوع: ${PaymentSummaryCalculator.formatEgp(paid)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = ext.success,
            )
            Text(
                text = "المتبقي: ${PaymentSummaryCalculator.formatEgp(remaining)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (remaining > 0.005) MaterialTheme.colorScheme.error else ext.success,
            )
        }

        if (displayStatus == PaymentStatus.PARTIAL && due > 0.0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = ext.hairline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }

        if (isLegacyWithoutReceipt) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("legacy_paid_no_receipt_${record.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "تم السداد مسبقًا — الإيصال الرقمي غير متاح لهذه العملية القديمة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
