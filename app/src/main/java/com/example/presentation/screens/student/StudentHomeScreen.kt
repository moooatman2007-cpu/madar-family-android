package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarHomeHero
import com.example.core.components.MadarScreenStateView
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.presentation.state.StudentDashboardUiState
import com.example.presentation.screens.home.OfflineSyncStatusCard
import com.example.presentation.screens.home.StudentAchievementCard

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenMessaging: () -> Unit = {},
    onOpenAttendanceCodes: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    val attendanceCodeCount = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
        .count { !it.studentCode.isNullOrBlank() }
    val studentName = profile?.fullName ?: "الطالب"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("student_home_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 1. Gradient Student Hero (Greeting + Notifications + Contact)
        item(key = "student_header") {
            MadarHomeHero(
                overline = profile?.gradeLevel ?: "مساحة الطالب",
                title = "أهلًا، $studentName",
                note = if (isPreviewMode) "معاينة طالب" else null,
                unreadCount = uiState.unreadNotificationsCount,
                notificationsTag = "student_home_notifications_btn",
                onOpenNotifications = onOpenNotifications,
                nextItem = null,
                onOpenNext = {},
                contactTag = "student_home_contact_teacher",
                onContactTeacher = onOpenMessaging,
            )
        }


        item(key = "student_offline_sync_status") {
            OfflineSyncStatusCard(status = uiState.offlineSyncStatus, modifier = Modifier.padding(horizontal = 16.dp))
        }

        if (attendanceCodeCount > 0) {
            item(key = "student_attendance_code_shortcut") {
                Surface(
                    onClick = onOpenAttendanceCodes,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.hairlineStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("student_attendance_code_shortcut"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "باركود الحضور",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = "اعرض كودك الصحيح للمدرس عند تسجيل الحضور • $attendanceCodeCount مدرس",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (uiState.profile !is ScreenUiState.Success) {
            item(key = "student_profile_state") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MadarScreenStateView(
                        state = uiState.profile,
                        onRetry = onRetry,
                    ) { }
                }
            }
        } else {
            val studentHomework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
            val overdueHwCount = studentHomework.count { it.status == HomeworkStatus.OVERDUE }
            val todayHwCount = studentHomework.count { it.status == HomeworkStatus.TODAY }
            val pendingHwCount = if (studentHomework.isNotEmpty()) {
                studentHomework.count {
                    it.status == HomeworkStatus.TODAY ||
                        it.status == HomeworkStatus.OVERDUE ||
                        it.status == HomeworkStatus.UPCOMING
                }
            } else {
                profile?.pendingHomeworkCount ?: 0
            }

            val studentExams = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
            val upcomingExamCount = if (studentExams.isNotEmpty()) {
                studentExams.count { it.status == ExamStatus.UPCOMING }
            } else {
                profile?.upcomingExamsCount ?: 0
            }
            val gradedExamCount = studentExams.count { it.status == ExamStatus.GRADED }

            val studentAttendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
            val attendanceValue = if (studentAttendance.isNotEmpty()) {
                val presentCount = studentAttendance.count {
                    it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
                }
                "${(presentCount * 100) / studentAttendance.size}%"
            } else if (profile?.todayAttendanceLabel?.contains("حاضر") == true) {
                "حاضر"
            } else {
                "مجدول"
            }

            val nextItem = (uiState.upcomingItems as? ScreenUiState.Success)?.data?.firstOrNull()
            val followUpSentence = buildStudentFollowUpSentence(
                overdueHwCount = overdueHwCount,
                todayHwCount = todayHwCount,
                pendingHwCount = pendingHwCount,
                upcomingExamCount = upcomingExamCount,
            )

            // 2. Today Block ("النهارده") — Single concise card
            item(key = "student_today_block") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudentBlockHeader(
                        title = "النهارده",
                        primaryActionLabel = "الجدول",
                        onPrimaryAction = onOpenSchedule,
                        secondaryActionLabel = "الإعلانات",
                        onSecondaryAction = onOpenAnnouncements,
                    )
                    Surface(
                        onClick = {
                            if (nextItem != null) {
                                if (nextItem.isExam) onOpenExams()
                                else onOpenTeacherDetails(nextItem.teacherId)
                            } else {
                                onOpenReports()
                            }
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .testTag("student_today_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (nextItem != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (nextItem.isExam) Icons.Rounded.Quiz else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "${if (nextItem.isExam) "الاختبار الجاي" else "الحصة الجاية"}: ${nextItem.title} • ${nextItem.timeLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.navyHeading,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (nextItem == null && followUpSentence == "كل حاجة تمام") {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = followUpSentence,
                                    style = if (nextItem == null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    color = if (nextItem == null) ext.navyHeading else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Asymmetric 3-Tile Bento Grid (Homework, Attendance, Exams — NO Payments)
            item(key = "student_personal_planner_shortcut") {
                val personalItems = (uiState.personalItems as? ScreenUiState.Success)?.data.orEmpty()
                val pendingPersonalItems = personalItems.count { !it.isCompleted }
                Surface(
                    onClick = onOpenPlanner,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("student_personal_planner_shortcut"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "جدولي الشخصي",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = if (pendingPersonalItems == 0) "أضف ملاحظاتك ومهامك واضبط منبّهًا لمواعيدك"
                                else "عندك $pendingPersonalItems عناصر لم تنتهِ منها بعد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "فتح الجدول", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item(key = "student_bento_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StudentBlockHeader(
                        title = "متابعتك",
                        primaryActionLabel = "التقارير",
                        onPrimaryAction = onOpenReports,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StudentBentoTile(
                            title = "الواجبات",
                            value = when {
                                pendingHwCount <= 0 -> "كل حاجة تمام"
                                pendingHwCount == 1 -> "واجب واحد"
                                else -> "$pendingHwCount واجبات"
                            },
                            icon = Icons.Rounded.Assignment,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            iconTint = MaterialTheme.colorScheme.primary,
                            borderColor = Color.Transparent,
                            onClick = onOpenHomework,
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight()
                                .defaultMinSize(minHeight = 116.dp)
                                .testTag("student_qa_homework"),
                        )
                        StudentBentoTile(
                            title = "الحضور",
                            value = attendanceValue,
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            borderColor = Color.Transparent,
                            onClick = onOpenAttendance,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minHeight = 116.dp)
                                .testTag("student_qa_attendance"),
                        )
                    }
                    StudentBentoTile(
                        title = "الاختبارات",
                        value = when {
                            upcomingExamCount == 1 -> "اختبار واحد"
                            upcomingExamCount > 1 -> "$upcomingExamCount اختبارات"
                            gradedExamCount == 1 -> "نتيجة واحدة"
                            gradedExamCount > 1 -> "$gradedExamCount نتائج"
                            else -> "كل حاجة تمام"
                        },
                        icon = Icons.Rounded.Quiz,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = ext.navyHeading,
                        iconTint = MaterialTheme.colorScheme.primary,
                        borderColor = ext.hairlineStrong,
                        onClick = onOpenExams,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 96.dp)
                            .testTag("student_qa_exams"),
                    )
                }
            }

            item(key = "student_achievements") {
                StudentAchievementCard(
                    homework = studentHomework,
                    attendance = studentAttendance,
                    exams = studentExams,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onOpenDetails = onOpenReports,
                )
            }

            // 4. Compact Horizontal Teachers Strip + Join Teacher Action
            item(key = "student_teachers_row") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "مدرسوك",
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.navyHeading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .padding(end = 8.dp),
                        )
                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = onOpenJoinTeacher,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                                    .testTag("student_qa_join_teacher"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "انضمام لمعلم",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "انضمام لمعلم",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenTeachers)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "الكل",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    MadarScreenStateView(
                        state = uiState.teachers,
                        onRetry = onRetry,
                        onEmptyAction = onOpenJoinTeacher,
                    ) { teachers ->
                        LazyRow(
                            modifier = Modifier.testTag("student_teachers_row"),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(teachers, key = { it.id }) { teacher ->
                                CompactStudentTeacherTile(
                                    teacher = teacher,
                                    onClick = { onOpenTeacherDetails(teacher.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildStudentFollowUpSentence(
    overdueHwCount: Int,
    todayHwCount: Int,
    pendingHwCount: Int,
    upcomingExamCount: Int,
): String {
    return when {
        overdueHwCount == 1 -> "عندك واجب متأخر محتاج تسليم."
        overdueHwCount > 1 -> "عندك $overdueHwCount واجبات متأخرة محتاجة تسليم."
        todayHwCount == 1 -> "عندك واجب واحد النهارده."
        todayHwCount > 1 -> "عندك $todayHwCount واجبات النهارده."
        pendingHwCount == 1 -> "عندك واجب واحد منتظر التسليم."
        pendingHwCount > 1 -> "عندك $pendingHwCount واجبات منتظرة التسليم."
        upcomingExamCount == 1 -> "عندك اختبار قريب محتاج مراجعة."
        upcomingExamCount > 1 -> "عندك $upcomingExamCount اختبارات قريبة."
        else -> "كل حاجة تمام"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentBlockHeader(
    title: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val ext = MadarThemeTokens.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = ext.navyHeading,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 8.dp),
        )
        Row(
            modifier = Modifier.align(Alignment.CenterVertically),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSecondaryAction)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPrimaryAction)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StudentBentoTile(
    title: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isAllClear = value == "كل حاجة تمام"
    Surface(
        modifier = modifier
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = value,
                style = if (isAllClear) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MadarEditorialText.kpiMediumNumber
                },
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactStudentTeacherTile(
    teacher: TeacherLink,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .widthIn(min = MadarSizes.compactCardMinWidth, max = MadarSizes.compactCardMaxWidth)
            .defaultMinSize(minHeight = MadarSizes.statTileMinHeight)
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("teacher_card_${teacher.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineStrong),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MadarAvatar(
                    name = teacher.teacherName,
                    accentIndex = teacher.accentIndex,
                    size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = teacher.subjectName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = teacher.teacherName,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.navyHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = teacher.nextSessionLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
