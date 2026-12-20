package com.example.presentation.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.Madar3DIcon
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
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
    onOpenSchedule: () -> Unit = {},
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "دراستي",
                subtitle = "مركزك الشخصي للتعلّم والمتابعة",
            )
        },
        modifier = Modifier.testTag("student_study_hub"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("student_study_hub_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "study_hub_hero") {
                StudyHubHero(onOpenSchedule = onOpenSchedule)
            }

            item(key = "study_hub_academics_title") {
                StudyHubSectionTitle(
                    index = "01",
                    title = "متابعتك الدراسية",
                    subtitle = "الوصول السريع لواجباتك ونتائجك وسجل حضورك",
                )
            }
            item(key = "study_hub_academics_grid_1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "الواجبات",
                        description = "المطلوب منك والتسليمات",
                        icon = Icons.Rounded.Assignment,
                        tone = MadarBadgeTone.NAVY,
                        onClick = onOpenHomework,
                        tag = "student_study_homework",
                    )
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "الاختبارات",
                        description = "المواعيد والنتائج",
                        icon = Icons.Rounded.Quiz,
                        tone = MadarBadgeTone.WARNING,
                        onClick = onOpenExams,
                        tag = "student_study_exams",
                    )
                }
            }
            item(key = "study_hub_academics_grid_2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "الحضور",
                        description = "سجل حضورك وغيابك",
                        icon = Icons.Rounded.CheckCircle,
                        tone = MadarBadgeTone.POSITIVE,
                        onClick = onOpenAttendance,
                        tag = "student_study_attendance",
                    )
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "التقارير",
                        description = "ملخص تقدمك الدراسي",
                        icon = Icons.Rounded.School,
                        tone = MadarBadgeTone.INFO,
                        onClick = onOpenReports,
                        tag = "student_study_reports",
                    )
                }
            }

            item(key = "study_hub_resources_title") {
                StudyHubSectionTitle(
                    index = "02",
                    title = "مدرسوك ومصادرك",
                    subtitle = "كل ما تحتاجه من معلميك والمواد التعليمية",
                )
            }
            item(key = "study_hub_resources_group") {
                MadarCard(
                    modifier = Modifier.testTag("student_study_resources_group"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    StudyHubLinkRow(
                        title = "مدرسوني",
                        description = "المواد والمجموعات والمدرسون المرتبطون بك",
                        icon = Icons.Rounded.School,
                        tone = MadarBadgeTone.NAVY,
                        onClick = onOpenTeachers,
                        tag = "student_study_teachers",
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 58.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    )
                    StudyHubLinkRow(
                        title = "مكتبة المواد",
                        description = "الملفات ومحتوى التعلم الذي شاركه مدرسوك",
                        icon = Icons.Rounded.Assignment,
                        tone = MadarBadgeTone.INFO,
                        onClick = onOpenMaterials,
                        tag = "student_study_materials",
                    )
                }
            }
            item(key = "study_hub_join_teacher") {
                MadarCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_study_join_teacher"),
                    onClick = onOpenJoinTeacher,
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Madar3DIcon(
                            imageVector = Icons.Rounded.AddLink,
                            size = 42.dp,
                            tone = MadarBadgeTone.POSITIVE,
                            contentDescription = "إضافة مدرس",
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "إضافة مدرس جديد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                "اربط مدرسًا جديدًا بنفس حسابك الدراسي",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.AddLink,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            item(key = "study_hub_growth_title") {
                StudyHubSectionTitle(
                    index = "03",
                    title = "تنظيم وتطوير مستواك",
                    subtitle = "خطط لمذاكرتك وراجع دروسك بطريقة تناسبك",
                )
            }
            item(key = "study_hub_planner") {
                MadarCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_study_planner"),
                    onClick = onOpenPlanner,
                    shape = RoundedCornerShape(24.dp),
                    accentStripColor = MaterialTheme.colorScheme.secondary,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Madar3DIcon(
                            imageVector = Icons.Rounded.EventNote,
                            size = 52.dp,
                            tone = MadarBadgeTone.WARNING,
                            contentDescription = "الجدول الشخصي",
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "جدولي الشخصي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "اجمع مهامك وملاحظاتك وتذكيراتك في مساحة واحدة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item(key = "study_hub_growth_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "أهداف الأسبوع",
                        description = "تابع ما أنجزته",
                        icon = Icons.Rounded.CheckCircle,
                        tone = MadarBadgeTone.POSITIVE,
                        onClick = onOpenWeeklyGoals,
                        tag = "student_study_weekly_goals",
                    )
                    StudyHubFeatureCard(
                        modifier = Modifier.weight(1f),
                        title = "اختبر نفسك",
                        description = "بطاقات للمراجعة",
                        icon = Icons.Rounded.Quiz,
                        tone = MadarBadgeTone.INFO,
                        onClick = onOpenFlashcards,
                        tag = "student_study_flashcards",
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyHubHero(onOpenSchedule: () -> Unit) {
    val heroShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF142B4D), Color(0xFF1C456B), Color(0xFF315D78)),
                ),
            )
            .testTag("student_study_hero"),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-46).dp, y = (-58).dp)
                .size(174.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.055f)),
        ) {}
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 40.dp, y = 44.dp)
                .size(138.dp)
                .clip(CircleShape)
                .background(Color(0xFFDEB96E).copy(alpha = 0.12f)),
        ) {}
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.13f),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    "مساحة الطالب • MADAR",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
            Text(
                "كل دراستك في مكان واحد",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                "تابع المطلوب منك، راجع نتائجك، ونظّم وقتك بخطوات واضحة.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.84f),
            )
            Spacer(Modifier.height(2.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onOpenSchedule)
                    .testTag("student_study_schedule"),
                color = Color.White.copy(alpha = 0.13f),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = Color(0xFFF1D18D),
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        "افتح جدولك الدراسي",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        "عرض الجدول",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyHubSectionTitle(index: String, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                index,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
}

@Composable
private fun StudyHubFeatureCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    icon: ImageVector,
    tone: MadarBadgeTone,
    onClick: () -> Unit,
    tag: String,
) {
    MadarCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp)
            .testTag(tag),
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Madar3DIcon(
                imageVector = icon,
                size = 42.dp,
                tone = tone,
                contentDescription = title,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    "فتح",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(13.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StudyHubLinkRow(
    title: String,
    description: String,
    icon: ImageVector,
    tone: MadarBadgeTone,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 82.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Madar3DIcon(
            imageVector = icon,
            size = 40.dp,
            tone = tone,
            contentDescription = title,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.School,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            modifier = Modifier.size(19.dp),
        )
    }
}
