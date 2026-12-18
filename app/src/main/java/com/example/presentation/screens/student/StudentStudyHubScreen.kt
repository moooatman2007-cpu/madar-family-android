package com.example.presentation.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarTopBar

@Composable
fun StudentStudyHubScreen(
    onOpenHomework: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenMaterials: () -> Unit,
    onOpenWeeklyGoals: () -> Unit,
    onOpenFlashcards: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "دراستي",
                subtitle = "كل ما تحتاجه لمتابعة تعلمك في مكان واحد",
            )
        },
        modifier = Modifier.testTag("student_study_hub"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "مساحتك الدراسية",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "تابع واجباتك ونتائجك وحضورك مع كل مدرس مرتبط بحسابك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            item {
                StudyHubAction(
                    title = "الواجبات والتسليم",
                    description = "راجع المطلوب وارفع إجابتك وتابع حالة التسليم.",
                    icon = { Icon(Icons.Rounded.Assignment, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenHomework,
                    tag = "student_study_homework",
                )
            }
            item {
                StudyHubAction(
                    title = "الاختبارات والنتائج",
                    description = "اعرف مواعيد الاختبارات والدرجات والتقييمات.",
                    icon = { Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenExams,
                    tag = "student_study_exams",
                )
            }
            item {
                StudyHubAction(
                    title = "الحضور والغياب",
                    description = "راجع سجل حضورك مع المدرسين المرتبطين بك.",
                    icon = { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenAttendance,
                    tag = "student_study_attendance",
                )
            }
            item {
                StudyHubAction(
                    title = "تقارير وتقدمك",
                    description = "تابع ملخص إنجازك والبيانات التي سجلها المدرسون.",
                    icon = { Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenReports,
                    tag = "student_study_reports",
                )
            }
            item {
                StudyHubAction(
                    title = "مدرسوني وموادي",
                    description = "اعرض المدرسين والمواد المرتبطة بحساب الطالب.",
                    icon = { Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenTeachers,
                    tag = "student_study_teachers",
                )
            }
            item {
                StudyHubAction(
                    title = "مكتبة المواد",
                    description = "اجمع محتويات الواجبات والتسميع التي نشرها معلموك.",
                    icon = { Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenMaterials,
                    tag = "student_study_materials",
                )
            }
            item {
                StudyHubAction(
                    title = "أهداف الأسبوع",
                    description = "تابع إنجاز الواجبات والحضور ومهامك من بياناتك الفعلية.",
                    icon = { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenWeeklyGoals,
                    tag = "student_study_weekly_goals",
                )
            }
            item {
                StudyHubAction(
                    title = "اختبر نفسك",
                    description = "تدرّب على بطاقات السؤال والإجابة التي أنشأتها.",
                    icon = { Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenFlashcards,
                    tag = "student_study_flashcards",
                )
            }
            item {
                StudyHubAction(
                    title = "ملاحظاتي ومهامي الشخصية",
                    description = "نظّم المذاكرة والتذكيرات وبطاقات المراجعة.",
                    icon = { Icon(Icons.Rounded.EventNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) },
                    onClick = onOpenPlanner,
                    tag = "student_study_planner",
                )
            }
        }
    }
}

@Composable
private fun StudyHubAction(
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    tag: String,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
