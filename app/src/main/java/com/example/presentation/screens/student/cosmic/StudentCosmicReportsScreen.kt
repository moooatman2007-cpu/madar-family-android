package com.example.presentation.screens.student.cosmic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.StudentProgressPdfExporter
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.home.StudentAchievementCard
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentCosmicReportsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val studentName = (uiState.profile as? ScreenUiState.Success)?.data?.fullName ?: "الطالب"

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.testTag("student_reports_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "تقاريري",
                    subtitle = "التقارير الشهرية المنشورة من معلميك",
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
                    state = if (uiState.reports is ScreenUiState.Empty) ScreenUiState.Success(emptyList()) else uiState.reports,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { reports ->
                    val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
                    val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
                    val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
                    val submissionList = (uiState.homeworkSubmissions as? ScreenUiState.Success)?.data.orEmpty()
                    val attendanceList = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
                    val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
                    val totalHw = homeworkList.size
                    val presentAtt = attendanceList.count {
                        it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
                    }
                    val totalAtt = attendanceList.size

                    val hwRatio = if (totalHw > 0) completedHw.toFloat() / totalHw.toFloat() else 0f
                    val attRatio = if (totalAtt > 0) presentAtt.toFloat() / totalAtt.toFloat() else 0f
                    val progressRatio = ((hwRatio + attRatio) / 2f).coerceIn(0f, 1f)
                    val scorePoints = (completedHw * 5) + (presentAtt * 5) + (gradedCount * 2)

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // 3 Concentric Orbital Rings matching Reports_e9f2be6f
                        item(key = "st_reports_rings") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_reports_academic_overview"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(230.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokeW = 14.dp.toPx()
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val rings = listOf(
                                            Triple(size.minDimension * 0.44f, hwRatio, CosmicPalette.Lime),
                                            Triple(size.minDimension * 0.34f, attRatio, CosmicPalette.Cyan),
                                            Triple(size.minDimension * 0.24f, progressRatio, CosmicPalette.Gold),
                                        )
                                        rings.forEach { (radius, ratio, color) ->
                                            val topLeft = Offset(center.x - radius, center.y - radius)
                                            val arcSize = Size(radius * 2f, radius * 2f)
                                            drawArc(
                                                color = CosmicPalette.BorderSubtle,
                                                startAngle = -90f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                                            )
                                            if (ratio > 0f) {
                                                drawArc(
                                                    color = color,
                                                    startAngle = -90f,
                                                    sweepAngle = (360f * ratio).coerceAtLeast(10f),
                                                    useCenter = false,
                                                    topLeft = topLeft,
                                                    size = arcSize,
                                                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                                                )
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = scorePoints.toString(),
                                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            text = "نقطة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }

                                // Matching accent-colored legend lines
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "الواجبات $completedHw من $totalHw",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Lime,
                                    )
                                    Text(
                                        text = "الحضور $presentAtt من $totalAtt",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Cyan,
                                    )
                                    Text(
                                        text = "${reports.size} تقريرًا دراسيًا",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.TextPrimary,
                                        modifier = Modifier.testTag("student_reports_report_count"),
                                    )
                                    Text(
                                        text = "الاختبارات المرصودة: $gradedCount • التقارير: ${reports.size}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Gold,
                                    )
                                    Text(
                                        text = "5 للواجب • 5 للحضور • 2 للاختبار المرصود",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CosmicPalette.TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }

                                CosmicPillButton(
                                    text = "تصدير تقرير PDF",
                                    leadingIcon = Icons.Rounded.PictureAsPdf,
                                    onClick = {
                                        StudentProgressPdfExporter.share(
                                            context = context,
                                            studentName = studentName,
                                            homework = homeworkList,
                                            submissions = submissionList,
                                            exams = examsList,
                                            attendance = attendanceList,
                                            reports = reports,
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_reports_export_pdf"),
                                )
                            }
                        }

                        // Preserved Achievements Card
                        item(key = "st_reports_personal_achievements") {
                            StudentAchievementCard(
                                homework = homeworkList,
                                attendance = attendanceList,
                                exams = examsList,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (reports.isEmpty()) {
                            item(key = "st_reports_empty") {
                                CosmicCard(borderColor = CosmicPalette.Border, contentPadding = PaddingValues(18.dp)) {
                                    Text(
                                        text = "لم تُنشر تقارير شهرية من المعلمين بعد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else {
                            items(reports, key = { it.id }) { report ->
                                CosmicCard(
                                    borderColor = CosmicPalette.Cyan.copy(alpha = 0.45f),
                                    contentPadding = PaddingValues(16.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CosmicBadge(text = report.periodLabel, accentColor = CosmicPalette.Lime)
                                        Text(
                                            text = com.example.core.util.MadarDateTimeFormatter.formatDate(report.reportDateLabel),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(report.teacherName, style = MaterialTheme.typography.titleMedium, color = CosmicPalette.TextPrimary)
                                    Text(report.subjectName, style = MaterialTheme.typography.labelMedium, color = CosmicPalette.Cyan)
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = CosmicPalette.BorderSubtle)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = report.summaryText.ifBlank { "لم يضف المعلم ملاحظة مكتوبة" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CosmicPalette.TextSecondary,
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
