package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarSizes
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentPersonalItemType
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun StudentWeeklyGoalsScreen(
    uiState: StudentDashboardUiState,
    onBack: () -> Unit,
    onOpenPlanner: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
    val weekEnd = weekStart.plusDays(6)
    val homework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
        .filter { parseGoalDate(it.dueDateLabel)?.let { d -> d in weekStart..weekEnd } == true }
    val completedHomework = homework.count { it.status == HomeworkStatus.COMPLETED }
    val attendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
        .filter { parseGoalDate(it.dateLabel)?.let { d -> d in weekStart..weekEnd } == true }
    val attended = attendance.count { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }
    val personalTasks = (uiState.personalItems as? ScreenUiState.Success)?.data.orEmpty()
        .filter {
            it.type == StudentPersonalItemType.TASK &&
                parseGoalDate(it.dueAt)?.let { d -> d in weekStart..weekEnd } == true
        }
    val completedTasks = personalTasks.count { it.isCompleted }

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.testTag("student_weekly_goals_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "أهداف الأسبوع",
                    subtitle = com.example.core.util.MadarDateTimeFormatter.formatDateRange(weekStart, weekEnd),
                    showBack = true,
                    onBackClick = onBack,
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = MadarSizes.bottomBarClearance + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GoalProgressCard(
                            title = "إنجاز واجبات الأسبوع",
                            details = if (homework.isEmpty()) "لا توجد واجبات مستحقة هذا الأسبوع." else "$completedHomework من ${homework.size} واجب مكتمل",
                            done = completedHomework,
                            total = homework.size,
                            accentColor = CosmicPalette.Lime,
                            tag = "weekly_goal_homework",
                        )
                    }
                    item {
                        GoalProgressCard(
                            title = "الالتزام بالحضور",
                            details = if (attendance.isEmpty()) "لا توجد سجلات حضور لهذا الأسبوع حتى الآن." else "$attended من ${attendance.size} حصة بحالة حضور أو تأخير",
                            done = attended,
                            total = attendance.size,
                            accentColor = CosmicPalette.Cyan,
                            tag = "weekly_goal_attendance",
                        )
                    }
                    item {
                        GoalProgressCard(
                            title = "إنجاز خطتك الشخصية",
                            details = if (personalTasks.isEmpty()) "أضف مهام مذاكرتك وحدد مواعيدها لمتابعتها هنا." else "$completedTasks من ${personalTasks.size} مهمة شخصية مكتملة",
                            done = completedTasks,
                            total = personalTasks.size,
                            accentColor = CosmicPalette.Gold,
                            tag = "weekly_goal_personal",
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        CosmicPillButton(
                            text = "أضف مهمة أو هدفًا شخصيًا",
                            onClick = onOpenPlanner,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "weekly_goals_open_planner",
                        )
                    }
                    item {
                        Text(
                            "يتم احتساب التقدم من سجلات الواجبات والحضور والمهام المحفوظة في حسابك، ولا تتم مقارنة نتائجك بطلاب آخرين.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalProgressCard(
    title: String,
    details: String,
    done: Int,
    total: Int,
    accentColor: Color,
    tag: String,
) {
    CosmicCard(
        modifier = Modifier.testTag(tag),
        borderColor = accentColor.copy(alpha = 0.42f),
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextPrimary,
            )
            Text(
                if (total > 0) "${(done * 100 / total).coerceIn(0, 100)}%" else "—",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = accentColor,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            details,
            style = MaterialTheme.typography.bodySmall,
            color = CosmicPalette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = accentColor,
            trackColor = CosmicPalette.SurfaceElevated,
            strokeCap = StrokeCap.Round,
        )
    }
}

private fun parseGoalDate(raw: String?): LocalDate? {
    val value = raw?.take(10)?.takeIf { it.length == 10 } ?: return null
    return runCatching { LocalDate.parse(value) }.getOrNull()
}
