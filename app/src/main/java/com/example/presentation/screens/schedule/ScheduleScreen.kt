package com.example.presentation.screens.schedule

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ScheduleSession
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

private val weekDays = listOf(
    0 to "الأحد",
    1 to "الإثنين",
    2 to "الثلاثاء",
    3 to "الأربعاء",
    4 to "الخميس",
)

@Composable
fun ScheduleScreen(
    uiState: ParentDashboardUiState,
    onSetWeeklyMode: (Boolean) -> Unit,
    onSelectDay: (Int) -> Unit,
    onSelectFilters: (studentId: String?, teacherId: String?) -> Unit,
    onOpenTeacherDetails: (String, String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val availableTeachers = uiState.allTeachers.filter {
        uiState.scheduleStudentFilterId == null || it.studentId == uiState.scheduleStudentFilterId
    }

    Scaffold(
        modifier = modifier.testTag("schedule_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الجدول الدراسي",
                subtitle = "جميع الحصص مع تمييز بصري لكل مدرس",
            )
        },
    ) { padding ->
        MadarScreenStateView(
            state = uiState.weeklySchedule,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { sessions ->
            val filtered = sessions.filter { s ->
                val studentOk = uiState.scheduleStudentFilterId == null || s.studentId == uiState.scheduleStudentFilterId
                val teacherOk = uiState.scheduleTeacherFilterId == null || s.teacherId == uiState.scheduleTeacherFilterId
                val dayOk = uiState.scheduleWeeklyMode || s.dayOfWeekIndex == uiState.scheduleDayIndex
                studentOk && teacherOk && dayOk
            }

            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                children.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }
            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                availableTeachers.forEach { t ->
                    add(MadarChipOption(t.id, "${t.subjectName} • ${t.teacherName}", accentColor = ext.teacherAccentAt(t.accentIndex)))
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "sch_mode_toggle") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = uiState.scheduleWeeklyMode,
                            onClick = { onSetWeeklyMode(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("schedule_mode_weekly"),
                        ) {
                            Text("عرض أسبوعي", style = MaterialTheme.typography.labelLarge)
                        }
                        SegmentedButton(
                            selected = !uiState.scheduleWeeklyMode,
                            onClick = { onSetWeeklyMode(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("schedule_mode_daily"),
                        ) {
                            Text("عرض يومي", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                if (!uiState.scheduleWeeklyMode) {
                    item(key = "sch_day_picker") {
                        MadarFilterChips(
                            options = weekDays.map { MadarChipOption(it.first, it.second) },
                            selected = uiState.scheduleDayIndex,
                            onSelect = onSelectDay,
                            tagPrefix = "sch_day",
                        )
                    }
                }

                item(key = "sch_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MadarFilterChips(
                            options = studentOptions,
                            selected = uiState.scheduleStudentFilterId,
                            onSelect = { onSelectFilters(it, null) },
                            tagPrefix = "sch_student",
                        )
                        MadarFilterChips(
                            options = teacherOptions,
                            selected = uiState.scheduleTeacherFilterId,
                            onSelect = { onSelectFilters(uiState.scheduleStudentFilterId, it) },
                            tagPrefix = "sch_teacher",
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "sch_empty") {
                        MadarEmptyState(
                            title = "لا توجد حصص مجدولة",
                            description = "لا توجد حصص مطابقة لخيارات اليوم أو الفلتر المحدد.",
                        )
                    }
                } else {
                    val grouped = filtered.groupBy { it.dayOfWeekIndex to it.dayLabel }
                    grouped.toSortedMap(compareBy { it.first }).forEach { (dayPair, daySessions) ->
                        item(key = "day_hdr_${dayPair.first}") {
                            MadarSectionHeader(
                                title = dayPair.second,
                                subtitle = "${daySessions.size} حصص مجدولة",
                                showRule = true,
                            )
                        }
                        items(daySessions, key = { it.id }) { session ->
                            ScheduleSessionTimelineRow(
                                session = session,
                                onClick = { onOpenTeacherDetails(session.studentId, session.teacherId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleSessionTimelineRow(
    session: ScheduleSession,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(session.accentIndex)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Editorial Time Column
        Surface(
            color = ext.linenSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ext.hairline),
            modifier = Modifier
                .width(78.dp)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = session.startTime,
                    style = MadarEditorialText.editorialIndex,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(1.dp)
                        .height(14.dp)
                        .background(accent.copy(alpha = 0.45f)),
                )
                Text(
                    text = session.endTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        // Session Detail Card
        MadarCard(
            onClick = onClick,
            accentStripColor = accent,
            modifier = Modifier.weight(1f),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MadarBadge(text = session.studentName, tone = MadarBadgeTone.NAVY)
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${session.subjectName} • ${session.teacherName}",
                style = MaterialTheme.typography.titleMedium,
                color = ext.navyHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = session.locationOrLink,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
