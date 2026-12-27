package com.example.presentation.screens.student.cosmic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentCosmicAttendanceScreen(
    uiState: StudentDashboardUiState,
    onSelectTeacherFilter: (String?) -> Unit,
    onSelectMonthFilter: (String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val monthOptions = listOf(
        null to "كل الشهور",
        "2026-12" to "ديسمبر 2026",
        "2026-11" to "نوفمبر 2026",
    )

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.testTag("student_attendance_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "كوكبة حضورك",
                    subtitle = profile?.fullName ?: "كل يوم حضور نجمة تنور",
                    showBack = true,
                    onBackClick = onBack,
                    actions = {
                        CosmicIconActionButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "تحديث",
                            onClick = onRetry,
                        )
                    },
                )

                CosmicScreenStateView(
                    state = uiState.attendance,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = CosmicDimensions.ScreenHorizontalPadding),
                ) { records ->
                    val filtered = records.filter { rec ->
                        val teacherOk = uiState.attendanceTeacherFilterId == null || rec.teacherId == uiState.attendanceTeacherFilterId
                        val monthOk = uiState.attendanceMonthFilter == null || rec.monthKey == uiState.attendanceMonthFilter
                        teacherOk && monthOk
                    }

                    val presentCount = filtered.count { it.status == AttendanceStatus.PRESENT }
                    val lateCount = filtered.count { it.status == AttendanceStatus.LATE }
                    val excusedCount = filtered.count { it.status == AttendanceStatus.EXCUSED }
                    val absentCount = filtered.count { it.status == AttendanceStatus.ABSENT }
                    val pct = if (filtered.isNotEmpty()) ((presentCount + lateCount) * 100) / filtered.size else 0

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = CosmicDimensions.ScreenHorizontalPadding,
                            end = CosmicDimensions.ScreenHorizontalPadding,
                            top = 4.dp,
                            bottom = CosmicDimensions.BottomBarClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
                    ) {
                        // Constellation Canvas hero matching OrbitAttendance_caf5ada6
                        item(key = "st_att_constellation") {
                            AttendanceConstellationHero(
                                records = filtered.take(8),
                                percentage = pct,
                                hasRecords = filtered.isNotEmpty(),
                                presentCount = presentCount,
                                absentCount = absentCount,
                                lateCount = lateCount,
                                excusedCount = excusedCount,
                                onStarClick = { selectedRecord = it },
                            )
                        }

                        // Teacher & Month filter chips preserved
                        item(key = "st_att_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (teachers.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap)) {
                                        item {
                                            CosmicFilterChip(
                                                label = "كل المدرسين",
                                                selected = uiState.attendanceTeacherFilterId == null,
                                                onClick = { onSelectTeacherFilter(null) },
                                                testTag = "st_att_teacher_all",
                                            )
                                        }
                                        items(teachers, key = { it.id }) { t ->
                                            CosmicFilterChip(
                                                label = "${t.subjectName} (${t.teacherName})",
                                                selected = uiState.attendanceTeacherFilterId == t.id,
                                                onClick = { onSelectTeacherFilter(t.id) },
                                                testTag = "st_att_teacher_${t.id}",
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap),
                                    verticalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    monthOptions.forEach { (value, label) ->
                                        CosmicFilterChip(
                                            label = label,
                                            selected = uiState.attendanceMonthFilter == value,
                                            onClick = { onSelectMonthFilter(value) },
                                            selectedColor = CosmicPalette.Cyan,
                                            testTag = "st_att_month_${value ?: "all"}",
                                        )
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "st_att_empty") {
                                CosmicCard(borderColor = CosmicPalette.Border) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            "لا توجد سجلات حضور مطابقة",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            "جرّب تغيير المدرس أو الشهر لعرض السجل.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { rec ->
                                val statusColor = rec.status.cosmicColor()
                                CosmicCard(
                                    onClick = { selectedRecord = rec },
                                    borderColor = statusColor.copy(alpha = 0.45f),
                                    modifier = Modifier.testTag("student_att_card_${rec.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = rec.sessionTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CosmicPalette.TextPrimary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.size(8.dp))
                                        CosmicBadge(text = rec.status.labelAr, accentColor = statusColor)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${rec.subjectName} • ${rec.teacherName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CosmicPalette.Cyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = rec.dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicPalette.TextSecondary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedRecord?.let { rec ->
                AlertDialog(
                    onDismissRequest = { selectedRecord = null },
                    containerColor = CosmicPalette.Surface,
                    titleContentColor = CosmicPalette.TextPrimary,
                    textContentColor = CosmicPalette.TextSecondary,
                    title = { Text("تفاصيل الحصة") },
                    text = {
                        Text(
                            buildString {
                                appendLine("الحصة: ${rec.sessionTitle}")
                                appendLine("المادة: ${rec.subjectName}")
                                appendLine("المعلم: ${rec.teacherName}")
                                appendLine("التاريخ: ${rec.dateLabel}")
                                appendLine("الحالة: ${rec.status.labelAr}")
                                if (!rec.absenceReason.isNullOrBlank()) appendLine("السبب: ${rec.absenceReason}")
                                if (!rec.notes.isNullOrBlank()) appendLine("ملاحظات: ${rec.notes}")
                            }.trim(),
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedRecord = null }) {
                            Text("إغلاق", color = CosmicPalette.Lime)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AttendanceConstellationHero(
    records: List<AttendanceRecord>,
    percentage: Int,
    hasRecords: Boolean,
    presentCount: Int,
    absentCount: Int,
    lateCount: Int,
    excusedCount: Int,
    onStarClick: (AttendanceRecord) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGapTight),
    ) {
        if (records.isNotEmpty()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
            ) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val heightPx = with(density) { 180.dp.toPx() }
                val starSize = 48.dp
                val starSizePx = with(density) { starSize.toPx() }

                // Gentle zigzag constellation coordinates across the width
                val positions = remember(records.size, widthPx, heightPx) {
                    val count = records.size
                    val padX = starSizePx * 0.65f
                    val usableW = (widthPx - padX * 2f).coerceAtLeast(1f)
                    val yFractions = listOf(0.55f, 0.28f, 0.65f, 0.25f, 0.58f, 0.30f, 0.68f, 0.32f)
                    List(count) { i ->
                        val x = if (count == 1) widthPx / 2f else padX + usableW * (i.toFloat() / (count - 1).toFloat())
                        val y = heightPx * yFractions[i % yFractions.size]
                        Offset(x, y)
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 0 until positions.size - 1) {
                        drawLine(
                            color = CosmicPalette.Border.copy(alpha = 0.75f),
                            start = positions[i],
                            end = positions[i + 1],
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }
                }

                records.forEachIndexed { i, rec ->
                    val pos = positions[i]
                    val color = rec.status.cosmicColor()
                    val isAbsent = rec.status == AttendanceStatus.ABSENT
                    val xOffset = (pos.x - starSizePx / 2f).roundToInt()
                    val yOffset = (pos.y - starSizePx / 2f).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xOffset, yOffset) }
                            .size(starSize)
                            .drawBehind {
                                if (!isAbsent) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(color.copy(alpha = 0.52f), Color.Transparent),
                                            radius = size.minDimension * 0.72f,
                                        ),
                                        radius = size.minDimension * 0.72f,
                                    )
                                }
                            }
                            .clip(CircleShape)
                            .background(if (isAbsent) CosmicPalette.Surface else color, CircleShape)
                            .clickable { onStarClick(rec) }
                            .drawBehind {
                                if (isAbsent) {
                                    drawCircle(
                                        color = color,
                                        radius = (size.minDimension - 2.dp.toPx()) / 2f,
                                        style = Stroke(
                                            width = 1.8.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                                        ),
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isAbsent) "غ" else "✓",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isAbsent) color else CosmicPalette.TextOnBright,
                        )
                    }
                }
            }
        }

        Text(
            text = if (hasRecords) "$percentage%" else "--",
            style = MaterialTheme.typography.displayLarge,
            color = CosmicPalette.Lime,
            maxLines = 1,
        )
        Text(
            text = "منوّرين $presentCount • مطفيين $absentCount" +
                (if (lateCount > 0) " • تأخر $lateCount" else "") +
                (if (excusedCount > 0) " • بعذر $excusedCount" else ""),
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicPalette.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

private fun AttendanceStatus.cosmicColor(): Color = when (this) {
    AttendanceStatus.PRESENT -> CosmicPalette.Lime
    AttendanceStatus.ABSENT -> CosmicPalette.Pink
    AttendanceStatus.LATE -> CosmicPalette.Gold
    AttendanceStatus.EXCUSED -> CosmicPalette.Cyan
}
