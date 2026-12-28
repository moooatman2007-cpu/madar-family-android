package com.example.presentation.screens.academics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.HorizontalDivider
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
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarProgressIndicator
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AcademicReport
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.OnlineRecitationResult
import com.example.domain.model.ParentOnlineAssessmentResult
import com.example.domain.model.ReportCategory
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun ExamsAndResultsScreen(
    studentId: String,
    uiState: ParentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val studentName = (uiState.children as? ScreenUiState.Success)?.data
        ?.firstOrNull { it.id == studentId }?.fullName ?: uiState.selectedChild?.fullName ?: "الطالب"
    var selectedExam by remember { mutableStateOf<ExamResult?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الاختبارات والنتائج",
                subtitle = studentName,
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("exams_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.exams,
            onRetry = onRetry,
            emptyVisual = MadarEmptyVisual.REPORTS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { exams ->
            val upcoming = exams.filter { it.status == ExamStatus.UPCOMING }
            val graded = exams.filter { it.status == ExamStatus.GRADED }
            val seriesList = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
            val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty()
                .filter { it.studentId == studentId }
            val approvedRecitations = (uiState.onlineRecitationResults as? ScreenUiState.Success)?.data.orEmpty()
                .filter { it.isApproved }
            val approvedOnlineExams = (uiState.onlineAssessmentResults as? ScreenUiState.Success)?.data.orEmpty()
                .filter { it.isApprovedAndFinal && it.studentId == studentId }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "ex_overview_band") {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "سجل التقييم والاختبارات",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${graded.size} اختبارات مرصودة • ${upcoming.size} قادمة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            MadarBadge(
                                text = "${exams.size} إجمالًا",
                                tone = MadarBadgeTone.NAVY,
                            )
                        }
                    }
                }

                item(key = "ex_upcoming_hdr") {
                    MadarSectionHeader(
                        title = "الاختبارات القادمة (${upcoming.size})",
                        overline = "مواعيد مجدولة",
                        showRule = true,
                    )
                }
                if (upcoming.isEmpty()) {
                    item {
                        MadarEditorialBand {
                            Text(
                                text = "لا توجد اختبارات قادمة مجدولة حاليًا.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(upcoming, key = { it.id }) { ex ->
                        ExamCard(exam = ex, onClick = { selectedExam = ex })
                    }
                }

                item(key = "ex_graded_hdr") {
                    MadarSectionHeader(
                        title = "الاختبارات السابقة والدرجات (${graded.size})",
                        overline = "الدرجات المرصودة",
                        showRule = true,
                    )
                }
                if (graded.isEmpty()) {
                    item {
                        MadarEditorialBand {
                            Text(
                                text = "لم تُرصد نتائج اختبارات سابقة بعد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(graded, key = { it.id }) { ex ->
                        ExamCard(exam = ex, onClick = { selectedExam = ex })
                    }
                }

                if (approvedOnlineExams.isNotEmpty()) {
                    item(key = "ex_online_approved_hdr") {
                        MadarSectionHeader(
                            title = "نتائج الامتحانات الإلكترونية المعتمدة (${approvedOnlineExams.size})",
                            overline = "درجات نهائية معتمدة",
                            showRule = true,
                        )
                    }
                    items(approvedOnlineExams, key = { "online_approved_${it.attemptId}" }) { res ->
                        ParentApprovedOnlineExamCard(result = res)
                    }
                }

                if (approvedRecitations.isNotEmpty()) {
                    item(key = "ex_recitations_hdr") {
                        MadarSectionHeader(
                            title = "نتائج التسميع الأونلاين المعتمدة (${approvedRecitations.size})",
                            overline = "تسميع صوتي معتمد",
                            showRule = true,
                        )
                    }
                    items(approvedRecitations, key = { it.attemptId }) { rec ->
                        ParentApprovedRecitationCard(result = rec)
                    }
                }

                if (seriesList.isNotEmpty()) {
                    item(key = "ex_charts_hdr") {
                        MadarSectionHeader(
                            title = "تطور الأداء عبر الزمن",
                            subtitle = "اضغط على أي نقطة في المنحنى لقراءة درجتها — كل مادة مستقلة",
                            overline = "تحليل الأداء",
                            showRule = true,
                        )
                    }
                    items(seriesList, key = { it.teacherId }) { series ->
                        MadarSubjectProgressChart(series = series)
                    }
                }

                if (evaluations.isNotEmpty()) {
                    item(key = "ex_eval_hdr") {
                        MadarSectionHeader(
                            title = "تقييمات المدرسين",
                            overline = "ملاحظات نوعية",
                            showRule = true,
                        )
                    }
                    items(evaluations, key = { it.id }) { ev ->
                        MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${ev.subjectName} • ${ev.teacherName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.navyHeading,
                                    modifier = Modifier.weight(1f),
                                )
                                MadarBadge(text = ev.ratingLabel, tone = MadarBadgeTone.POSITIVE, showDot = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(ev.strengths, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "التوصية: ${ev.recommendations}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    selectedExam?.let { ex ->
        val details = buildString {
            appendLine("الاختبار: ${ex.title}")
            appendLine("المادة والمدرس: ${ex.subjectName} • ${ex.teacherName}")
            appendLine("التاريخ: ${com.example.core.util.MadarDateTimeFormatter.formatDate(ex.dateLabel)}")
            if (ex.score != null && ex.maxScore != null) {
                appendLine("الدرجة: ${ex.score.toInt()} من ${ex.maxScore.toInt()}")
            } else {
                appendLine("الحالة: ${ex.status.labelAr}")
            }
            if (!ex.teacherEvaluationNote.isNullOrBlank()) appendLine("تقييم المدرس: ${ex.teacherEvaluationNote}")
            if (!ex.detailsNote.isNullOrBlank()) appendLine("تفاصيل: ${ex.detailsNote}")
        }
        MadarInfoDialog(
            title = "تفاصيل الاختبار",
            message = details.trim(),
            onDismiss = { selectedExam = null },
        )
    }
}

@Composable
private fun ExamCard(
    exam: ExamResult,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(exam.accentIndex)
    MadarCard(
        onClick = onClick,
        accentStripColor = accent,
        modifier = Modifier.testTag("exam_card_${exam.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = exam.title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.navyHeading,
                modifier = Modifier.weight(1f),
            )
            val badgeLabel = if (exam.score != null && exam.maxScore != null) {
                "${exam.score.toInt()} / ${exam.maxScore.toInt()}"
            } else exam.status.labelAr
            MadarBadge(
                text = badgeLabel,
                tone = if (exam.status == ExamStatus.GRADED) MadarBadgeTone.POSITIVE else MadarBadgeTone.WARNING,
                showDot = true,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${exam.subjectName} • ${exam.teacherName} • ${com.example.core.util.MadarDateTimeFormatter.formatDate(exam.dateLabel)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!exam.teacherEvaluationNote.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = ext.hairline)
            Spacer(Modifier.height(6.dp))
            Text(
                text = exam.teacherEvaluationNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun ReportsScreen(
    studentId: String,
    uiState: ParentDashboardUiState,
    onSelectCategory: (ReportCategory?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val studentName = (uiState.children as? ScreenUiState.Success)?.data
        ?.firstOrNull { it.id == studentId }?.fullName ?: uiState.selectedChild?.fullName ?: "الطالب"
    var exportNoticeReport by remember { mutableStateOf<AcademicReport?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "التقارير والمستوى",
                subtitle = studentName,
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("reports_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.reports,
            onRetry = onRetry,
            emptyVisual = MadarEmptyVisual.REPORTS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { reports ->
            val options = buildList {
                add(MadarChipOption<ReportCategory?>(null, "جميع التقارير"))
                ReportCategory.entries.forEach { add(MadarChipOption(it, it.labelAr)) }
            }
            val filtered = reports.filter {
                uiState.reportCategoryFilter == null || it.category == uiState.reportCategoryFilter
            }

            val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
                .filter { it.studentId == studentId }
            val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
            val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
                .filter { it.studentId == studentId }
            val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
            val totalHw = homeworkList.size
            val studentWeeklyInsight = (uiState.weeklyInsights as? ScreenUiState.Success)?.data
                ?.firstOrNull { it.studentId == studentId }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "rep_academic_overview") {
                    MadarEditorialBand(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("reports_academic_overview"),
                    ) {
                        Text(
                            text = "النظرة الأكاديمية المتاحة",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.navyHeading,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (totalHw == 0 && gradedCount == 0 && studentWeeklyInsight == null) {
                            Text(
                                text = "لم تُرصد واجبات أو نتائج اختبارات كافية بعد لعرض ملخص التقدم.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            if (totalHw > 0) {
                                MadarProgressIndicator(
                                    progress = completedHw.toFloat() / totalHw.toFloat(),
                                    label = "إنجاز الواجبات المسجلة",
                                    valueLabel = "$completedHw من $totalHw",
                                )
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(10.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "الاختبارات المرصودة",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                MadarBadge(
                                    text = if (gradedCount > 0) "$gradedCount اختبارات مرصودة" else "بانتظار الرصد",
                                    tone = MadarBadgeTone.INFO,
                                    showDot = true,
                                )
                            }
                            studentWeeklyInsight?.let { insight ->
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (insight.hasEnoughData) {
                                        "آخر 7 أيام: ${insight.presentSessions} حضور من ${insight.attendanceSessions} حصص • واجبات منجزة ${insight.homeworkCompleted}/${insight.homeworkAssigned}"
                                    } else {
                                        "لا توجد سجلات كافية خلال آخر 7 أيام بعد."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item(key = "rep_filters") {
                    MadarFilterChips(
                        options = options,
                        selected = uiState.reportCategoryFilter,
                        onSelect = onSelectCategory,
                        tagPrefix = "rep_cat",
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "التقرير الشهري هيظهر هنا أول ما المدرس يصدره",
                            description = "التقارير الدراسية والشهرية هتظهر هنا تلقائيًا أول ما تتنشر.",
                            visual = MadarEmptyVisual.REPORTS,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { report ->
                        MadarCard(shape = MadarThemeTokens.shapes.ledgerContainer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MadarBadge(text = report.category.labelAr, tone = MadarBadgeTone.NAVY)
                                Text(
                                    text = com.example.core.util.MadarDateTimeFormatter.formatDate(report.reportDateLabel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "${report.subjectName} — ${report.teacherName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = "الطالب: ${report.studentName} • الفترة: ${report.periodLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = report.summaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (report.highlights.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    color = ext.linenSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        report.highlights.forEachIndexed { idx, (k, v) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(v, style = MaterialTheme.typography.labelLarge, color = ext.navyHeading)
                                            }
                                            if (idx < report.highlights.lastIndex) {
                                                HorizontalDivider(color = ext.hairline)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            MadarOutlinedButton(
                                text = "تصدير / مشاركة التقرير",
                                onClick = { exportNoticeReport = report },
                                leadingIcon = Icons.Rounded.Download,
                            )
                        }
                    }
                }
            }
        }
    }

    exportNoticeReport?.let { rep ->
        MadarInfoDialog(
            title = "تصدير التقرير",
            message = if (rep.supportsExport) {
                "جاهز لتحميل ملف PDF."
            } else {
                "تصدير ومشاركة ملفات التقارير يتطلب تفعيل خدمة التصدير من الخادم في المرحلة القادمة."
            },
            onDismiss = { exportNoticeReport = null },
        )
    }
}

@Composable
private fun ParentApprovedRecitationCard(result: OnlineRecitationResult) {
    if (!result.isApproved) return
    val ext = MadarThemeTokens.colors
    MadarCard(
        accentStripColor = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.testTag("parent_approved_recitation_card_${result.attemptId}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title.ifBlank { "تسميع أونلاين" },
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.navyHeading,
                )
                val meta = listOf(result.teacherName, result.subjectName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MadarBadge(
                text = "${formatRecitationNum(result.score)} / ${formatRecitationNum(result.maxScore)}",
                tone = MadarBadgeTone.POSITIVE,
            )
        }
        if (result.contentReference.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "المقرر: ${result.contentReference}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val note = result.teacherNote?.takeIf { it.isNotBlank() }
        if (note != null) {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.linenSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "ملاحظة المدرس: $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

private fun formatRecitationNum(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
}

@Composable
private fun ParentApprovedOnlineExamCard(result: ParentOnlineAssessmentResult) {
    val ext = MadarThemeTokens.colors
    MadarCard(
        accentStripColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("parent_approved_online_exam_card_${result.attemptId}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.navyHeading,
                )
                val meta = listOf(result.teacherName, result.subject)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MadarBadge(
                text = "${formatRecitationNum(result.finalScore)} / ${formatRecitationNum(result.maxScore)}",
                tone = MadarBadgeTone.POSITIVE,
                showDot = true,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "نتيجة نهائية معتمدة • ${com.example.core.util.MadarDateTimeFormatter.formatDate(result.approvedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}


