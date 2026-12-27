package com.example.presentation.screens.student.cosmic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ScheduleSession
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Matches MadarModels.kt: 0=الأحد .. 6=السبت
private val cosmicWeekDays = listOf(
    6 to "سبت",
    0 to "أحد",
    1 to "اثنين",
    2 to "ثلاثاء",
    3 to "أربعاء",
    4 to "خميس",
    5 to "جمعة",
)

@Composable
fun StudentCosmicScheduleScreen(
    uiState: StudentDashboardUiState,
    onSetWeeklyMode: (Boolean) -> Unit,
    onSelectDay: (Int) -> Unit,
    onSelectTeacherFilter: (String?) -> Unit,
    onOpenTeacherDetails: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlanner: () -> Unit = {},
) {
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()

    StudentCosmicTheme {
        CosmicBackground(modifier = modifier.testTag("student_schedule_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "مدار الأسبوع",
                    subtitle = "أسبوعك دايرة، والحصص بتنور فيها",
                    actions = {
                        CosmicIconActionButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "تحديث",
                            onClick = onRetry,
                        )
                    },
                )

                CosmicScreenStateView(
                    state = uiState.weeklySchedule,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = CosmicDimensions.ScreenHorizontalPadding),
                ) { sessions ->
                    val filtered = sessions.filter { s ->
                        val teacherOk = uiState.scheduleTeacherFilterId == null || s.teacherId == uiState.scheduleTeacherFilterId
                        val dayOk = uiState.scheduleWeeklyMode || s.dayOfWeekIndex == uiState.scheduleDayIndex
                        teacherOk && dayOk
                    }
                    val activeDayIndices = sessions
                        .filter { uiState.scheduleTeacherFilterId == null || it.teacherId == uiState.scheduleTeacherFilterId }
                        .map { it.dayOfWeekIndex }
                        .toSet()

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = CosmicDimensions.ScreenHorizontalPadding,
                            end = CosmicDimensions.ScreenHorizontalPadding,
                            top = 4.dp,
                            bottom = CosmicDimensions.BottomBarClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
                    ) {
                        // 7-day circular orbit matching OrbitWeek_fd720dbc
                        item(key = "st_sch_orbit") {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_schedule_overview"),
                                contentAlignment = Alignment.Center,
                            ) {
                                val density = LocalDensity.current
                                val stageSize = minOf(maxWidth, CosmicDimensions.HeroStageMax)
                                val centerSize = stageSize * 0.44f
                                val daySize = (stageSize * 0.175f).coerceIn(48.dp, 54.dp)
                                val orbitRadius = (stageSize - daySize) / 2f - 4.dp
                                val orbitRadiusPx = with(density) { orbitRadius.toPx() }
                                val centerSizePx = with(density) { centerSize.toPx() }

                                Box(
                                    modifier = Modifier.size(stageSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val c = Offset(size.width / 2f, size.height / 2f)
                                        drawCircle(
                                            color = CosmicPalette.Border.copy(alpha = 0.5f),
                                            radius = orbitRadiusPx,
                                            center = c,
                                            style = Stroke(width = 1.dp.toPx()),
                                        )
                                        drawCircle(
                                            color = CosmicPalette.Border.copy(alpha = 0.35f),
                                            radius = (orbitRadiusPx + centerSizePx / 2f) / 2f,
                                            center = c,
                                            style = Stroke(width = 1.dp.toPx()),
                                        )
                                    }

                                    // Central cyan-ringed count circle
                                    Box(
                                        modifier = Modifier
                                            .size(centerSize)
                                            .clip(CircleShape)
                                            .background(CosmicPalette.Surface, CircleShape)
                                            .border(2.dp, CosmicPalette.Cyan, CircleShape)
                                            .clickable { onSetWeeklyMode(true) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 6.dp),
                                        ) {
                                            Text(
                                                text = filtered.size.toString(),
                                                style = MaterialTheme.typography.displayLarge,
                                                color = CosmicPalette.TextPrimary,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = if (uiState.scheduleWeeklyMode) "حصة في مدارك" else "حصص اليوم",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CosmicPalette.TextSecondary,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    // 7 Day Planets around the orbit
                                    cosmicWeekDays.forEachIndexed { idx, (dayIndex, label) ->
                                        val rad = (-90.0 + idx * (360.0 / 7.0)) * PI / 180.0
                                        val x = (orbitRadiusPx * cos(rad)).roundToInt()
                                        val y = (orbitRadiusPx * sin(rad)).roundToInt()
                                        val hasSession = activeDayIndices.contains(dayIndex)
                                        val isSelectedDay = !uiState.scheduleWeeklyMode && uiState.scheduleDayIndex == dayIndex
                                        val isLit = isSelectedDay || (uiState.scheduleWeeklyMode && hasSession)

                                        Box(
                                            modifier = Modifier
                                                .size(daySize)
                                                .offset { IntOffset(x, y) }
                                                .drawBehind {
                                                    if (isLit) {
                                                        drawCircle(
                                                            brush = Brush.radialGradient(
                                                                colors = listOf(
                                                                    CosmicPalette.Lime.copy(alpha = 0.45f),
                                                                    Color.Transparent,
                                                                ),
                                                                radius = size.minDimension * 0.78f,
                                                            ),
                                                            radius = size.minDimension * 0.78f,
                                                        )
                                                    }
                                                }
                                                .clip(CircleShape)
                                                .background(
                                                    if (isLit) CosmicPalette.Lime else CosmicPalette.Surface,
                                                    CircleShape,
                                                )
                                                .border(
                                                    width = if (isLit) 0.dp else 1.dp,
                                                    color = if (hasSession) CosmicPalette.Cyan else CosmicPalette.Border,
                                                    shape = CircleShape,
                                                )
                                                .clickable {
                                                    onSetWeeklyMode(false)
                                                    onSelectDay(dayIndex)
                                                }
                                                .testTag("st_sch_day_$dayIndex"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isLit) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 10.sp,
                                                ),
                                                color = if (isLit) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlight summary line under orbit
                        filtered.firstOrNull()?.let { highlight ->
                            item(key = "st_sch_highlight") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "${highlight.dayLabel} • ${highlight.startTime} - ${highlight.endTime}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Lime,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = listOf(
                                            highlight.teacherName,
                                            highlight.subjectName,
                                            highlight.locationOrLink,
                                        ).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Weekly / Daily toggle
                        item(key = "st_sch_mode") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CosmicFilterChip(
                                    label = "عرض أسبوعي",
                                    selected = uiState.scheduleWeeklyMode,
                                    onClick = { onSetWeeklyMode(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("student_schedule_weekly"),
                                )
                                CosmicFilterChip(
                                    label = "عرض يومي",
                                    selected = !uiState.scheduleWeeklyMode,
                                    onClick = { onSetWeeklyMode(false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("student_schedule_daily"),
                                )
                            }
                        }

                        // Teacher filter chips
                        if (teachers.isNotEmpty()) {
                            item(key = "st_sch_teacher_filter") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap)) {
                                    item {
                                        CosmicFilterChip(
                                            label = "كل المدرسين",
                                            selected = uiState.scheduleTeacherFilterId == null,
                                            onClick = { onSelectTeacherFilter(null) },
                                            testTag = "st_sch_teacher_all",
                                        )
                                    }
                                    items(teachers, key = { it.id }) { t ->
                                        CosmicFilterChip(
                                            label = "${t.subjectName} • ${t.teacherName}",
                                            selected = uiState.scheduleTeacherFilterId == t.id,
                                            onClick = { onSelectTeacherFilter(t.id) },
                                            testTag = "st_sch_teacher_${t.id}",
                                        )
                                    }
                                }
                            }
                        }

                        // Personal planner shortcut preserved
                        item(key = "st_sch_personal_planner") {
                            CosmicCard(
                                modifier = Modifier.testTag("student_schedule_open_planner"),
                                onClick = onOpenPlanner,
                                borderColor = CosmicPalette.Cyan.copy(alpha = 0.45f),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.EventNote,
                                        contentDescription = null,
                                        tint = CosmicPalette.Cyan,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "جدولي الشخصي",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            "مهامي وملاحظاتي وتذكيراتي ومؤقت التركيز",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                    Text(
                                        "فتح",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CosmicPalette.Lime,
                                    )
                                }
                            }
                        }

                        // Sessions List
                        if (filtered.isEmpty()) {
                            item(key = "st_sch_empty") {
                                CosmicCard(
                                    borderColor = CosmicPalette.Border,
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            "لا توجد حصص مجدولة",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            "لا توجد حصص في اليوم أو المادة المحددة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            val grouped = filtered.groupBy { it.dayOfWeekIndex to it.dayLabel }
                            grouped.toSortedMap(compareBy { it.first }).forEach { (dayPair, daySessions) ->
                                item(key = "st_day_hdr_${dayPair.first}") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = dayPair.second,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        CosmicBadge(
                                            text = "${daySessions.size} حصص",
                                            accentColor = CosmicPalette.Lime,
                                        )
                                    }
                                }
                                items(daySessions, key = { it.id }) { session ->
                                    CosmicScheduleSessionCard(
                                        session = session,
                                        onClick = { onOpenTeacherDetails(session.teacherId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmicScheduleSessionCard(
    session: ScheduleSession,
    onClick: () -> Unit,
) {
    CosmicCard(
        onClick = onClick,
        borderColor = CosmicPalette.Border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CosmicPalette.LimeContainer,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = session.startTime,
                        style = MaterialTheme.typography.labelLarge,
                        color = CosmicPalette.Lime,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = session.endTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = CosmicPalette.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = session.subjectName,
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = session.teacherName,
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                session.locationOrLink.takeIf { it.isNotBlank() }?.let { loc ->
                    Text(
                        text = loc,
                        style = MaterialTheme.typography.labelSmall,
                        color = CosmicPalette.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
