package com.example.core.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.SubjectProgressSeries

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MadarAttendanceDistributionBar(
    present: Int,
    late: Int,
    excused: Int,
    absent: Int,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    val totalRaw = present + late + excused + absent
    val total = totalRaw.coerceAtLeast(1)

    val presentColor = MaterialTheme.colorScheme.secondary
    val lateColor = MaterialTheme.colorScheme.tertiary
    val excusedColor = MaterialTheme.colorScheme.primary
    val absentColor = MaterialTheme.colorScheme.error

    var played by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(present, late, excused, absent) { played = true }
    val fillFactor by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.ChartDurationMs),
        label = "att_bar_fill",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (totalRaw == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ext.linenSurface),
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
            ) {
                val w = size.width * fillFactor
                val h = size.height
                val gap = if (totalRaw > 0) 3.dp.toPx() else 0f
                val segments = listOf(
                    present to presentColor,
                    late to lateColor,
                    excused to excusedColor,
                    absent to absentColor,
                ).filter { it.first > 0 }

                val totalGaps = gap * (segments.size - 1).coerceAtLeast(0)
                val usableW = (w - totalGaps).coerceAtLeast(0f)

                var startX = 0f
                segments.forEach { (count, color) ->
                    val segWidth = (count.toFloat() / total.toFloat()) * usableW
                    if (segWidth > 0f) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(startX, 0f),
                            size = Size(segWidth, h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                        startX += segWidth + gap
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AttendanceLegendItem("حاضر", present, presentColor)
            AttendanceLegendItem("تأخر", late, lateColor)
            AttendanceLegendItem("بعذر", excused, excusedColor)
            AttendanceLegendItem("غياب", absent, absentColor)
        }
    }
}

@Composable
private fun AttendanceLegendItem(
    label: String,
    count: Int,
    color: Color,
) {
    Surface(
        color = MadarThemeTokens.colors.linenSurface,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = "$label: $count",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Editorial single-subject trajectory chart with animated curve, soft area gradient wash,
 * baseline guides, and interactive point selection (no cross-subject misleading lines).
 */
@Composable
fun MadarSubjectProgressChart(
    series: SubjectProgressSeries,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(series.accentIndex)
    val gridColor = ext.hairlineStrong
    val surfaceBg = MaterialTheme.colorScheme.surface
    val reduceMotion = MadarThemeTokens.reduceMotion

    var selectedPointIndex by remember(series.teacherId, series.points.size) {
        mutableIntStateOf((series.points.lastIndex).coerceAtLeast(0))
    }
    var reveal by remember(series.teacherId) { mutableStateOf(reduceMotion) }
    LaunchedEffect(series.teacherId) { reveal = true }

    val animRatio by animateFloatAsState(
        targetValue = if (reveal) 1f else 0.15f,
        animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.ChartDurationMs),
        label = "subject_chart_reveal",
    )

    MadarCard(modifier = modifier, accentStripColor = accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = series.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.navyHeading,
                )
                Text(
                    text = series.teacherName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (series.points.isNotEmpty()) {
                val safeIdx = selectedPointIndex.coerceIn(0, series.points.lastIndex)
                val (selectedLabel, selectedPct) = series.points[safeIdx]
                Surface(
                    color = accent.copy(alpha = if (ext.isDark) 0.18f else 0.10f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = "${selectedPct.toInt()}%",
                            style = MadarEditorialText.kpiMediumNumber,
                            color = accent,
                            modifier = Modifier.testTag("chart_active_score"),
                        )
                        Text(
                            text = selectedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("chart_active_label"),
                        )
                    }
                }
            }
        }

        if (series.points.size < 2) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = ext.hairline)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "لا توجد نتائج مرصودة كافية بعد لرسم مسار التطور لهذه المادة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(16.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .padding(horizontal = 10.dp),
            ) {
                val w = size.width
                val h = size.height
                val topPad = 10.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
                val stepX = w / (series.points.size - 1).coerceAtLeast(1)

                // Dashed editorial percentage guide rules (100%, 75%, 50%)
                listOf(0f, 0.25f, 0.5f, 1f).forEach { ratio ->
                    val y = topPad + plotH * ratio
                    drawLine(
                        color = gridColor.copy(alpha = if (ratio == 1f) 0.9f else 0.5f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (ratio < 1f) PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) else null,
                    )
                }

                val coords = series.points.mapIndexed { idx, (_, pct) ->
                    val x = idx * stepX
                    val animatedPct = (pct.coerceIn(0f, 100f) * animRatio)
                    val y = topPad + plotH - ((animatedPct / 100f) * plotH)
                    Offset(x, y)
                }

                val linePath = Path()
                val fillPath = Path()
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        linePath.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, topPad + plotH)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = coords[idx - 1]
                        val midX = (prev.x + pt.x) / 2f
                        linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                    }
                }
                fillPath.lineTo(coords.last().x, topPad + plotH)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + plotH,
                    ),
                )

                drawPath(
                    path = linePath,
                    color = accent,
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                coords.forEachIndexed { idx, pt ->
                    val isActive = idx == selectedPointIndex
                    if (isActive) {
                        drawCircle(
                            color = accent.copy(alpha = 0.2f),
                            radius = 11.dp.toPx(),
                            center = pt,
                        )
                    }
                    drawCircle(
                        color = surfaceBg,
                        radius = if (isActive) 6.5.dp.toPx() else 5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = accent,
                        radius = if (isActive) 4.5.dp.toPx() else 3.2.dp.toPx(),
                        center = pt,
                    )
                }
            }
            val spacing = MadarThemeTokens.spacing
            Spacer(Modifier.height(spacing.space12))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.space8, Alignment.CenterHorizontally),
            ) {
                series.points.forEachIndexed { idx, (label, pct) ->
                    val isActive = idx == selectedPointIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .defaultMinSize(
                                minWidth = MadarSizes.minTouchTarget,
                                minHeight = MadarSizes.minTouchTarget,
                            )
                            .clip(RoundedCornerShape(MadarRadius.small))
                            .clickable { selectedPointIndex = idx }
                            .then(
                                if (isActive) Modifier.background(accent.copy(alpha = 0.12f)) else Modifier,
                            )
                            .padding(horizontal = spacing.space8, vertical = spacing.space4),
                    ) {
                        Text(
                            text = "${pct.toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isActive) accent else ext.navyHeading,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
