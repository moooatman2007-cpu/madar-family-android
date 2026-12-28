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
import androidx.compose.material.icons.rounded.Quiz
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.components.MadarSubjectProgressChart
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentCosmicExamsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onOpenOnlineExams: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    var selectedExam by remember { mutableStateOf<ExamResult?>(null) }

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.testTag("student_exams_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "اختباراتي ونتائجي",
                    subtitle = profile?.fullName ?: "الاختبارات والتقييمات",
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
                    state = uiState.exams,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { exams ->
                    val upcoming = exams.filter { it.status == ExamStatus.UPCOMING }
                    val graded = exams.filter { it.status == ExamStatus.GRADED }
                    val latestGraded = graded.firstOrNull { it.score != null && it.maxScore != null }
                    val seriesList = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
                    val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty()
                    val availableOnlineCount = uiState.availableOnlineExamsCount

                    LazyColumn(
                        modifier = Modifier.testTag("student_exam_results_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Glowing Sun Result Hero matching Results_84e6ae53
                        item(key = "st_ex_sun_hero") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(220.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val c = Offset(size.width / 2f, size.height / 2f)
                                        val orbitR = size.minDimension * 0.44f
                                        drawCircle(
                                            color = CosmicPalette.Border.copy(alpha = 0.5f),
                                            radius = orbitR,
                                            center = c,
                                            style = Stroke(width = 1.dp.toPx()),
                                        )
                                        drawCircle(
                                            color = CosmicPalette.Cyan,
                                            radius = 7.dp.toPx(),
                                            center = Offset(c.x + orbitR * 0.65f, c.y - orbitR * 0.76f),
                                        )
                                    }
                                    CosmicSunNode(
                                        size = 152.dp,
                                        onClick = { latestGraded?.let { selectedExam = it } },
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(10.dp),
                                        ) {
                                            if (latestGraded != null && latestGraded.score != null && latestGraded.maxScore != null) {
                                                Text(
                                                    text = "${latestGraded.score.toInt()}/${latestGraded.maxScore.toInt()}",
                                                    style = MaterialTheme.typography.displayMedium.copy(
                                                        fontSize = 30.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    ),
                                                    color = CosmicPalette.TextOnBright,
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = latestGraded.subjectName,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = CosmicPalette.TextOnBright.copy(alpha = 0.85f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            } else {
                                                Text(
                                                    text = graded.size.toString(),
                                                    style = MaterialTheme.typography.displayMedium,
                                                    color = CosmicPalette.TextOnBright,
                                                )
                                                Text(
                                                    text = "نتائج مرصودة",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = CosmicPalette.TextOnBright.copy(alpha = 0.85f),
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }

                                if (latestGraded != null) {
                                    Text(
                                        text = "${latestGraded.title} • ${com.example.core.util.MadarDateTimeFormatter.formatDate(latestGraded.dateLabel)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Text(
                                    text = "${graded.size} نتائج مرصودة • ${upcoming.size} اختبارات قادمة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicPalette.TextPrimary,
                                    textAlign = TextAlign.Center,
                                )

                                CosmicPillButton(
                                    text = if (availableOnlineCount > 0) "امتحانات أونلاين ($availableOnlineCount متاح)" else "امتحانات أونلاين",
                                    onClick = onOpenOnlineExams,
                                    leadingIcon = Icons.Rounded.Quiz,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_exams_open_online_card"),
                                )
                            }
                        }

                        // Upcoming Exams
                        item(key = "st_ex_upcoming_hdr") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("الاختبارات القادمة", style = MaterialTheme.typography.titleMedium, color = CosmicPalette.TextPrimary)
                                CosmicBadge(text = "${upcoming.size}", accentColor = CosmicPalette.Gold)
                            }
                        }
                        if (upcoming.isEmpty()) {
                            item(key = "st_ex_upcoming_empty") {
                                CosmicCard(borderColor = CosmicPalette.Border, contentPadding = PaddingValues(14.dp)) {
                                    Text(
                                        "لا توجد اختبارات قادمة مجدولة حاليًا.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                            }
                        } else {
                            items(upcoming, key = { it.id }) { exam ->
                                CosmicExamCard(exam = exam, onClick = { selectedExam = exam })
                            }
                        }

                        // Graded Exams
                        item(key = "st_ex_graded_hdr") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("نتائجي المرصودة", style = MaterialTheme.typography.titleMedium, color = CosmicPalette.TextPrimary)
                                CosmicBadge(text = "${graded.size}", accentColor = CosmicPalette.Lime)
                            }
                        }
                        if (graded.isEmpty()) {
                            item(key = "st_ex_graded_empty") {
                                CosmicCard(borderColor = CosmicPalette.Border, contentPadding = PaddingValues(14.dp)) {
                                    Text(
                                        "لم تُرصد درجات سابقة بعد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                            }
                        } else {
                            items(graded, key = { it.id }) { exam ->
                                CosmicExamCard(exam = exam, onClick = { selectedExam = exam })
                            }
                        }

                        // Preserved Subject Progress Charts
                        if (seriesList.isNotEmpty()) {
                            item(key = "st_ex_charts_hdr") {
                                Text(
                                    "تطور أدائك في كل مادة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CosmicPalette.TextPrimary,
                                )
                            }
                            items(seriesList, key = { it.teacherId }) { series ->
                                MadarSubjectProgressChart(series = series)
                            }
                        }

                        // Preserved Teacher Evaluations
                        if (evaluations.isNotEmpty()) {
                            item(key = "st_ex_eval_hdr") {
                                Text(
                                    "ملاحظات وتقييمات معلميك",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CosmicPalette.TextPrimary,
                                )
                            }
                            items(evaluations, key = { it.id }) { evaluation ->
                                CosmicCard(
                                    borderColor = CosmicPalette.Cyan.copy(alpha = 0.45f),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "${evaluation.subjectName} • ${evaluation.teacherName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CosmicPalette.TextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        CosmicBadge(text = evaluation.ratingLabel, accentColor = CosmicPalette.Lime)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(evaluation.strengths, style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextPrimary)
                                    Text(
                                        "التوصية: ${evaluation.recommendations}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            selectedExam?.let { exam ->
                AlertDialog(
                    onDismissRequest = { selectedExam = null },
                    containerColor = CosmicPalette.Surface,
                    titleContentColor = CosmicPalette.TextPrimary,
                    textContentColor = CosmicPalette.TextSecondary,
                    title = { Text("تفاصيل الاختبار") },
                    text = {
                        Text(
                            buildString {
                                appendLine("الاختبار: ${exam.title}")
                                appendLine("المادة والمعلم: ${exam.subjectName} • ${exam.teacherName}")
                                appendLine("التاريخ: ${com.example.core.util.MadarDateTimeFormatter.formatDate(exam.dateLabel)}")
                                if (exam.score != null && exam.maxScore != null) {
                                    appendLine("الدرجة: ${exam.score.toInt()} من ${exam.maxScore.toInt()}")
                                } else {
                                    appendLine("الحالة: ${exam.status.labelAr}")
                                }
                                if (!exam.teacherEvaluationNote.isNullOrBlank()) appendLine("ملاحظة المعلم: ${exam.teacherEvaluationNote}")
                                if (!exam.detailsNote.isNullOrBlank()) appendLine("تفاصيل: ${exam.detailsNote}")
                            }.trim(),
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedExam = null }) {
                            Text("إغلاق", color = CosmicPalette.Lime)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CosmicExamCard(
    exam: ExamResult,
    onClick: () -> Unit,
) {
    val accent = if (exam.status == ExamStatus.GRADED) CosmicPalette.Lime else CosmicPalette.Gold
    val badgeLabel = if (exam.score != null && exam.maxScore != null) {
        "${exam.score.toInt()} / ${exam.maxScore.toInt()}"
    } else {
        exam.status.labelAr
    }
    CosmicCard(
        onClick = onClick,
        borderColor = accent.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("student_exam_card_${exam.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = exam.title,
                style = MaterialTheme.typography.titleSmall,
                color = CosmicPalette.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(8.dp))
            CosmicBadge(text = badgeLabel, accentColor = accent)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${exam.subjectName} • ${exam.teacherName} • ${com.example.core.util.MadarDateTimeFormatter.formatDate(exam.dateLabel)}",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicPalette.TextSecondary,
        )
    }
}
