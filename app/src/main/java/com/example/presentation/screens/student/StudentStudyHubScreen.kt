package com.example.presentation.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarTopBar

@Composable
fun StudentStudyHubScreen(
    onOpenHomework: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenJoinTeacher: () -> Unit,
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
                subtitle = "مساحة واحدة لكل أدوات تعلمك",
            )
        },
        modifier = Modifier.testTag("student_study_hub"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "study_hub_intro") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "مساحتك الدراسية",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "واجباتك ونتائجك وحضورك ومدرسوك — كل قسم في مكانه.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            item(key = "study_hub_academics_title") {
                StudyHubSectionTitle("المتابعة الدراسية", "كل ما يخص يومك ونتائجك")
            }
            item(key = "study_hub_academics_row_1") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "الواجبات",
                        description = "المطلوب والتسليم",
                        icon = { Icon(Icons.Rounded.Assignment, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenHomework,
                        tag = "student_study_homework",
                    )
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "الاختبارات",
                        description = "المواعيد والنتائج",
                        icon = { Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenExams,
                        tag = "student_study_exams",
                    )
                }
            }
            item(key = "study_hub_academics_row_2") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "الحضور",
                        description = "الحضور والغياب",
                        icon = { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenAttendance,
                        tag = "student_study_attendance",
                    )
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "التقارير",
                        description = "ملخص تقدمك",
                        icon = { Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenReports,
                        tag = "student_study_reports",
                    )
                }
            }

            item(key = "study_hub_resources_title") {
                StudyHubSectionTitle("مدرسوك ومصادرك", "الدروس والمواد التي شاركها مدرسوك")
            }
            item(key = "study_hub_resources_row") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "مدرسوني",
                        description = "المواد والمدرسون",
                        icon = { Icon(Icons.Rounded.School, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenTeachers,
                        tag = "student_study_teachers",
                    )
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "مكتبة المواد",
                        description = "ملفات ومحتوى التعلم",
                        icon = { Icon(Icons.Rounded.Assignment, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenMaterials,
                        tag = "student_study_materials",
                    )
                }
            }

            item(key = "study_hub_join_teacher") {
                Card(
                    onClick = onOpenJoinTeacher,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("student_study_join_teacher"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            "الانضمام إلى مدرس جديد",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            item(key = "study_hub_growth_title") {
                StudyHubSectionTitle("طوّر مستواك", "أهداف قصيرة وتدريب ذاتي")
            }
            item(key = "study_hub_growth_row") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "أهداف الأسبوع",
                        description = "تابع إنجازك",
                        icon = { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenWeeklyGoals,
                        tag = "student_study_weekly_goals",
                    )
                    StudyHubAction(
                        modifier = Modifier.weight(1f),
                        title = "اختبر نفسك",
                        description = "بطاقات للمراجعة",
                        icon = { Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenFlashcards,
                        tag = "student_study_flashcards",
                    )
                }
            }

            item(key = "study_hub_planner_title") {
                StudyHubSectionTitle("تنظيم وقتك", "ملاحظاتك ومهامك وتذكيراتك")
            }
            item(key = "study_hub_planner") {
                StudyHubAction(
                    modifier = Modifier.fillMaxWidth(),
                    title = "جدولي الشخصي",
                    description = "أضف مهمة أو ملاحظة واضبط منبّهًا للموعد.",
                    icon = { Icon(Icons.Rounded.EventNote, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = onOpenPlanner,
                    tag = "student_study_planner",
                    compact = false,
                )
            }
        }
    }
}

@Composable
private fun StudyHubSectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StudyHubAction(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    tag: String,
    compact: Boolean = true,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 116.dp else 82.dp)
            .testTag(tag),
    ) {
        if (compact) {
            Column(
                Modifier.fillMaxWidth().padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
