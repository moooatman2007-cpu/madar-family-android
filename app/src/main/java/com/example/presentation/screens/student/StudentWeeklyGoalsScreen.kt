package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarTopBar
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import com.example.domain.model.StudentPersonalItemType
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "أهداف الأسبوع",
                subtitle = weekStart.toString() + " — " + weekEnd.toString(),
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_weekly_goals_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GoalProgressCard(
                    title = "إنجاز واجبات الأسبوع",
                    details = if (homework.isEmpty()) "لا توجد واجبات مستحقة هذا الأسبوع." else completedHomework.toString() + " من " + homework.size + " واجب مكتمل",
                    done = completedHomework,
                    total = homework.size,
                    tag = "weekly_goal_homework",
                )
            }
            item {
                GoalProgressCard(
                    title = "الالتزام بالحضور",
                    details = if (attendance.isEmpty()) "لا توجد سجلات حضور لهذا الأسبوع حتى الآن." else attended.toString() + " من " + attendance.size + " حصة بحالة حضور أو تأخير",
                    done = attended,
                    total = attendance.size,
                    tag = "weekly_goal_attendance",
                )
            }
            item {
                GoalProgressCard(
                    title = "إنجاز خطتك الشخصية",
                    details = if (personalTasks.isEmpty()) "أضف مهام مذاكرتك وحدد مواعيدها لمتابعتها هنا." else completedTasks.toString() + " من " + personalTasks.size + " مهمة شخصية مكتملة",
                    done = completedTasks,
                    total = personalTasks.size,
                    tag = "weekly_goal_personal",
                )
            }
            item {
                TextButton(onClick = onOpenPlanner, modifier = Modifier.fillMaxWidth().testTag("weekly_goals_open_planner")) {
                    Text("أضف مهمة أو هدفًا شخصيًا")
                }
            }
            item {
                Text(
                    "يتم احتساب التقدم من سجلات الواجبات والحضور والمهام المحفوظة في حسابك، ولا تتم مقارنة نتائجك بطلاب آخرين.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalProgressCard(title: String, details: String, done: Int, total: Int, tag: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(
                progress = { if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                if (total > 0) ((done * 100 / total).coerceIn(0, 100)).toString() + "%" else "بانتظار البيانات",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun parseGoalDate(raw: String?): LocalDate? {
    val value = raw?.take(10)?.takeIf { it.length == 10 } ?: return null
    return runCatching { LocalDate.parse(value) }.getOrNull()
}
