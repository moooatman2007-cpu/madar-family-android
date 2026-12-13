package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarProgressIndicator
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTextButton
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.NotificationDestination
import com.example.domain.model.ScreenUiState
import com.example.domain.model.UpcomingScheduleItem
import com.example.presentation.state.StudentDashboardUiState

private data class StudentQuickActionItem(
    val title: String,
    val icon: ImageVector,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun StudentHomeScreen(
    uiState: StudentDashboardUiState,
    isPreviewMode: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenTeacherDetails: (String) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenJoinTeacher: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    val studentName = profile?.fullName ?: "الطالب"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("student_home_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // 1. Editorial Student Workspace Masthead (Distinct Mineral Identity, Single-Student Scope)
        item(key = "student_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        MadarAvatar(
                            name = studentName,
                            accentIndex = profile?.avatarColorIndex ?: 1,
                            size = 50.dp,
                            showOnlineIndicator = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.let { "مساحة الطالب • ${it.studentCode}" } ?: "مساحة الطالب الدراسية",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "أهلًا، $studentName",
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.navyHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = profile?.let { "${it.gradeLevel} • ${it.schoolName}" }
                                        ?: "حساب الطالب المستقل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isPreviewMode) {
                                    MadarBadge(text = "معاينة طالب", tone = MadarBadgeTone.POSITIVE, showDot = true)
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.linenSurface,
                        border = BorderStroke(1.dp, ext.hairline),
                    ) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("student_home_notifications_btn"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.unreadNotificationsCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(uiState.unreadNotificationsCount.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "إشعاراتي",
                                    tint = ext.navyHeading,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = ext.hairline)
            }
        }

        // 2. Asymmetric "Today's Learning Plan" Hero (Strictly Student Metrics — Zero Siblings, Zero Payments)
        item(key = "student_summary") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MadarSectionHeader(
                    title = "خطة اليوم الدراسية",
                    overline = "ملخصك الدراسي الشخصي",
                    subtitle = profile?.let { "الرمز الطلابي: ${it.studentCode}" },
                )
                MadarScreenStateView(
                    state = uiState.profile,
                    onRetry = onRetry,
                ) { studentProfile ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Focal Homework + Today Attendance Asymmetric Hero Card
                        val hwToneColor = if (studentProfile.pendingHomeworkCount > 0) {
                            ext.citrusContainer
                        } else {
                            ext.mintContainer
                        }
                        val hwTextColor = if (studentProfile.pendingHomeworkCount > 0) {
                            ext.onCitrusContainer
                        } else {
                            ext.onMintContainer
                        }
                        MadarEditorialBand(
                            containerColor = hwToneColor,
                            shape = MadarThemeTokens.shapes.asymmetricHero,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenHomework)
                                    .testTag("student_summary_homework"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    MadarBadge(
                                        text = if (studentProfile.pendingHomeworkCount > 0) "أولوية اليوم" else "مهامك منجزة",
                                        tone = if (studentProfile.pendingHomeworkCount > 0) MadarBadgeTone.WARNING else MadarBadgeTone.POSITIVE,
                                        showDot = true,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "الواجبات المطلوبة",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.navyHeading,
                                    )
                                    Text(
                                        text = "اضغط لفتح قائمة الواجبات والتفاصيل",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = studentProfile.pendingHomeworkCount.toString(),
                                        style = MadarEditorialText.kpiHeroNumber,
                                        color = hwTextColor,
                                    )
                                    Text(
                                        text = "واجب مطلوب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = hwTextColor,
                                    )
                                }
                            }
                        }

                        // Compact 3-Metric Strip (Attendance / Exams / Teachers)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StudentMetricTile(
                                title = "حضور اليوم",
                                value = if (studentProfile.todayAttendanceLabel.contains("حاضر")) "حاضر" else "مجدول",
                                subtitle = studentProfile.todayAttendanceLabel,
                                icon = Icons.Rounded.CheckCircle,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                onClick = onOpenAttendance,
                                modifier = Modifier.weight(1f),
                                tag = "student_summary_attendance",
                            )
                            StudentMetricTile(
                                title = "الاختبارات",
                                value = studentProfile.upcomingExamsCount.toString(),
                                subtitle = "مواعيد قادمة",
                                icon = Icons.Rounded.Quiz,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = onOpenExams,
                                modifier = Modifier.weight(1f),
                                tag = "student_summary_exams",
                            )
                            StudentMetricTile(
                                title = "مدرسوني",
                                value = studentProfile.teachersCount.toString(),
                                subtitle = "مواد مرتبطة",
                                icon = Icons.Rounded.School,
                                accentColor = ext.teacherAccentAt(3),
                                onClick = onOpenTeachers,
                                modifier = Modifier.weight(1f),
                                tag = "student_summary_teachers",
                            )
                        }
                    }
                }
            }
        }

        // 3. Quick Actions (Student-Only — No Payments, No Children)
        item(key = "student_quick_actions") {
            val actions = listOf(
                StudentQuickActionItem("مدرسوني", Icons.Rounded.School, "student_qa_teachers", onOpenTeachers),
                StudentQuickActionItem("جدولي", Icons.Rounded.CalendarMonth, "student_qa_schedule", onOpenSchedule),
                StudentQuickActionItem("واجباتي", Icons.Rounded.Assignment, "student_qa_homework", onOpenHomework),
                StudentQuickActionItem("اختباراتي", Icons.Rounded.Grading, "student_qa_exams", onOpenExams),
                StudentQuickActionItem("تقاريري", Icons.Rounded.Assignment, "student_qa_reports", onOpenReports),
                StudentQuickActionItem("حضوري", Icons.Rounded.CheckCircle, "student_qa_attendance", onOpenAttendance),
                StudentQuickActionItem("انضمام لمعلم", Icons.Rounded.AddLink, "student_qa_join_teacher", onOpenJoinTeacher),
            )
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarSectionHeader(
                    title = "أدواتي الدراسية",
                    actionLabel = "الإعلانات",
                    onActionClick = onOpenAnnouncements,
                    showRule = true,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    actions.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { action ->
                                val interactionSource = remember { MutableInteractionSource() }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 86.dp)
                                        .madarPressScale(interactionSource)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = ripple(),
                                            onClick = action.onClick,
                                        )
                                        .testTag(action.tag),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ext.hairline),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ext.mintContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = action.icon,
                                                contentDescription = action.title,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Text(
                                            text = action.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ext.navyHeading,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Student's Linked Teachers (Isolated per Teacher)
        item(key = "student_teachers_section") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarSectionHeader(
                    title = "مدرسوني المرتبطون",
                    subtitle = "اضغط على أي مدرس لمتابعة مواده وواجباته بشكل مستقل",
                    overline = "حساب واحد لكل معلميك",
                    actionLabel = "كل المدرسين",
                    onActionClick = onOpenTeachers,
                    showRule = true,
                )
                MadarScreenStateView(
                    state = uiState.teachers,
                    onRetry = onRetry,
                    onEmptyAction = onOpenJoinTeacher,
                ) { teachers ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        teachers.forEach { teacher ->
                            MadarTeacherCard(
                                teacher = teacher,
                                onClick = { onOpenTeacherDetails(teacher.id) },
                            )
                        }
                    }
                }
            }
        }

        // 5. Academic Progress Summary (Factual Only)
        item(key = "student_progress_overview") {
            val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
            val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
            val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
            val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
            val totalHw = homeworkList.size

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarSectionHeader(
                    title = "إنجازك الدراسي",
                    subtitle = "ملخص من سجلاتك المرصودة فعليًا",
                    showRule = true,
                )
                MadarCard {
                    if (totalHw == 0 && gradedCount == 0) {
                        Text(
                            text = "لم تُرصد واجبات أو نتائج اختبارات كافية بعد لعرض ملخص التقدم.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (totalHw > 0) {
                            MadarProgressIndicator(
                                progress = completedHw.toFloat() / totalHw.toFloat(),
                                label = "الواجبات المكتملة",
                                valueLabel = "$completedHw من $totalHw",
                            )
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = ext.hairline)
                            Spacer(Modifier.height(12.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "الاختبارات المرصودة",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MadarBadge(
                                text = if (gradedCount > 0) "$gradedCount اختبارات مرصودة" else "بانتظار الرصد",
                                tone = MadarBadgeTone.INFO,
                                showDot = true,
                            )
                        }
                    }
                }
            }
        }

        // 6. Upcoming Schedule & Exams
        item(key = "student_upcoming") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarSectionHeader(
                    title = "حصصك واختباراتك القادمة",
                    actionLabel = "الجدول",
                    onActionClick = onOpenSchedule,
                    showRule = true,
                )
                MadarScreenStateView(
                    state = uiState.upcomingItems,
                    onRetry = onRetry,
                ) { upcoming ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        upcoming.forEach { item ->
                            StudentUpcomingCard(
                                item = item,
                                onClick = {
                                    if (item.isExam) onOpenExams() else onOpenTeacherDetails(item.teacherId)
                                },
                            )
                        }
                    }
                }
            }
        }

        // 7. Recent Academic Activity (Excluding Payment Events)
        item(key = "student_recent_activity") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarSectionHeader(
                    title = "آخر التحديثات",
                    actionLabel = "الإعلانات",
                    onActionClick = onOpenAnnouncements,
                    showRule = true,
                )
                MadarScreenStateView(
                    state = uiState.recentActivities,
                    onRetry = onRetry,
                ) { events ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        events.forEach { event ->
                            StudentActivityCard(
                                event = event,
                                onDetailsClick = {
                                    when (event.destination) {
                                        NotificationDestination.ATTENDANCE -> onOpenAttendance()
                                        NotificationDestination.HOMEWORK -> onOpenHomework()
                                        NotificationDestination.EXAMS -> onOpenExams()
                                        NotificationDestination.ANNOUNCEMENTS -> onOpenAnnouncements()
                                        NotificationDestination.TEACHER_DETAILS -> onOpenTeacherDetails(event.teacherId)
                                        NotificationDestination.PAYMENTS -> Unit
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentMetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag(tag),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ext.hairline),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MadarEditorialText.kpiMediumNumber,
                color = ext.navyHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StudentUpcomingCard(
    item: UpcomingScheduleItem,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(item.accentIndex)
    MadarCard(onClick = onClick, accentStripColor = accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MadarBadge(
                text = if (item.isExam) "اختبار قادم" else "حصة دراسية",
                tone = if (item.isExam) MadarBadgeTone.WARNING else MadarBadgeTone.INFO,
                showDot = true,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = item.timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = ext.navyHeading,
        )
        Text(
            text = "${item.subjectName} • ${item.teacherName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StudentActivityCard(
    event: ActivityEvent,
    onDetailsClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    MadarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MadarBadge(text = event.eventTypeLabel, tone = MadarBadgeTone.NAVY)
            Text(
                text = event.timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = event.title,
            style = MaterialTheme.typography.titleSmall,
            color = ext.navyHeading,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = event.teacherName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            MadarTextButton(
                text = "عرض",
                onClick = onDetailsClick,
                tag = "student_activity_${event.id}",
            )
        }
    }
}
