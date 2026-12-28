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
import com.example.core.components.MadarAttendanceDistributionBar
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
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun AttendanceScreen(
    studentId: String,
    uiState: ParentDashboardUiState,
    onSelectTeacherFilter: (String?) -> Unit,
    onSelectMonthFilter: (String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val studentName = (uiState.children as? ScreenUiState.Success)?.data
        ?.firstOrNull { it.id == studentId }?.fullName ?: uiState.selectedChild?.fullName ?: "الطالب"
    val studentTeachers = uiState.allTeachers.filter { it.studentId == studentId }
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الحضور والغياب",
                subtitle = studentName,
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("attendance_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.attendance,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { records ->
            val filtered = records.filter { rec ->
                val teacherMatch = uiState.attendanceTeacherFilterId == null || rec.teacherId == uiState.attendanceTeacherFilterId
                val monthMatch = uiState.attendanceMonthFilter == null || rec.monthKey == uiState.attendanceMonthFilter
                teacherMatch && monthMatch
            }

            val presentCount = filtered.count { it.status == AttendanceStatus.PRESENT }
            val absentCount = filtered.count { it.status == AttendanceStatus.ABSENT }
            val lateCount = filtered.count { it.status == AttendanceStatus.LATE }
            val excusedCount = filtered.count { it.status == AttendanceStatus.EXCUSED }
            val attendancePct = if (filtered.isNotEmpty()) {
                ((presentCount + lateCount) * 100) / filtered.size
            } else 0

            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                studentTeachers.forEach { t ->
                    val accent = ext.teacherAccentAt(t.accentIndex)
                    add(MadarChipOption(t.id, "${t.subjectName} (${t.teacherName})", accentColor = accent))
                }
            }

            val monthOptions = listOf(
                MadarChipOption<String?>(null, "كل الشهور"),
                MadarChipOption("2026-12", "ديسمبر 2026"),
                MadarChipOption("2026-11", "نوفمبر 2026"),
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "att_summary") {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نسبة الالتزام في الحصص",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "ملخص الحضور (${filtered.size} حصص)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            Text(
                                text = if (filtered.isNotEmpty()) "$attendancePct%" else "--",
                                style = MadarEditorialText.kpiHeroNumber,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(14.dp))
                        MadarAttendanceDistributionBar(
                            present = presentCount,
                            late = lateCount,
                            excused = excusedCount,
                            absent = absentCount,
                        )
                    }
                }

                item(key = "att_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "تصفية حسب المدرس",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.navyHeading,
                        )
                        MadarFilterChips(
                            options = teacherOptions,
                            selected = uiState.attendanceTeacherFilterId,
                            onSelect = onSelectTeacherFilter,
                            tagPrefix = "att_teacher_filter",
                        )
                        Text(
                            text = "تصفية حسب الشهر",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.navyHeading,
                        )
                        MadarFilterChips(
                            options = monthOptions,
                            selected = uiState.attendanceMonthFilter,
                            onSelect = onSelectMonthFilter,
                            tagPrefix = "att_month_filter",
                        )
                    }
                }

                item(key = "att_list_hdr") {
                    MadarSectionHeader(
                        title = "السجل الزمني للحصص",
                        subtitle = "اضغط على أي حصة لعرض التفاصيل الكاملة",
                        overline = "سجل موثق لكل معلم",
                        showRule = true,
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "att_empty") {
                        MadarEmptyState(
                            title = "مفيش سجلات حضور مطابقة",
                            description = "تقدر تغير المدرس أو الشهر، أو تسحب لتحت للتحديث.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { rec ->
                        val accent = ext.teacherAccentAt(rec.accentIndex)
                        val tone = when (rec.status) {
                            AttendanceStatus.PRESENT -> MadarBadgeTone.POSITIVE
                            AttendanceStatus.ABSENT -> MadarBadgeTone.DANGER
                            AttendanceStatus.LATE -> MadarBadgeTone.WARNING
                            AttendanceStatus.EXCUSED -> MadarBadgeTone.INFO
                        }
                        MadarCard(
                            onClick = { selectedRecord = rec },
                            accentStripColor = accent,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = rec.sessionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.navyHeading,
                                    modifier = Modifier.weight(1f),
                                )
                                MadarBadge(text = rec.status.labelAr, tone = tone, showDot = true)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${rec.subjectName} • ${rec.teacherName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                )
                                Text(
                                    text = com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!rec.absenceReason.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = ext.coralContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "سبب الغياب: ${rec.absenceReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.onCoralContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRecord?.let { rec ->
        val details = buildString {
            appendLine("الحصة: ${rec.sessionTitle}")
            appendLine("المادة: ${rec.subjectName}")
            appendLine("المدرس: ${rec.teacherName}")
            appendLine("التاريخ: ${com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel)}")
            appendLine("الحالة: ${rec.status.labelAr}")
            if (!rec.absenceReason.isNullOrBlank()) appendLine("سبب الغياب: ${rec.absenceReason}")
            if (!rec.notes.isNullOrBlank()) appendLine("ملاحظات: ${rec.notes}")
        }
        MadarInfoDialog(
            title = "تفاصيل الحصة",
            message = details.trim(),
            onDismiss = { selectedRecord = null },
        )
    }
}
