package com.example.presentation.screens.home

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.Avatar
import com.example.core.components.MadarAnimatedCheckmark
import com.example.core.components.MadarCard
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.components.StatTile
import com.example.core.components.StatusChip
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarStaggeredReveal
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.domain.model.AnnouncementItem
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ChildStudent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.domain.model.TrackingStatus
import com.example.domain.model.UpcomingScheduleItem
import com.example.presentation.state.ParentDashboardUiState
import java.util.Calendar

private enum class DailySummaryUrgency {
    ALL_CLEAR,
    ATTENTION,
    WARNING,
    URGENT,
}

private data class DailySummaryModel(
    val title: String,
    val message: String,
    val urgency: DailySummaryUrgency,
    val badgeLabel: String?,
    val targetAction: () -> Unit,
)

@Composable
fun HomeDashboardScreen(
    uiState: ParentDashboardUiState,
    isPreviewMode: Boolean,
    onSelectChild: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChildren: () -> Unit,
    onOpenChildProfile: (String) -> Unit,
    onOpenTeacherDetails: (String, String) -> Unit,
    onOpenAllTeachers: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenExams: (String) -> Unit,
    onOpenAttendance: (String) -> Unit,
    onOpenPayments: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenLinkChild: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMessaging: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val parentName = (uiState.parentAccount as? ScreenUiState.Success)?.data?.fullName ?: "ولي الأمر"
    val selectedChild = uiState.selectedChild
    val familyChildren = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val childrenCount = familyChildren.size
    val greetingPrefix = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour in 4..11) "صباح الخير" else "مساء الخير"
    }

    val childHomework = remember(uiState.homework, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
    }
    val overdueHwCount = remember(childHomework) {
        childHomework.count { it.status == HomeworkStatus.OVERDUE }
    }
    val todayHwCount = remember(childHomework) {
        childHomework.count { it.status == HomeworkStatus.TODAY }
    }
    val pendingHwCount = remember(childHomework, selectedChild?.pendingHomeworkCount) {
        when {
            selectedChild == null -> 0
            childHomework.isNotEmpty() -> childHomework.count {
                it.status == HomeworkStatus.TODAY ||
                    it.status == HomeworkStatus.OVERDUE ||
                    it.status == HomeworkStatus.UPCOMING
            }
            else -> selectedChild.pendingHomeworkCount
        }
    }

    val childExams = remember(uiState.exams, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
    }
    val upcomingExamCount = remember(childExams, selectedChild?.upcomingExamsCount) {
        when {
            selectedChild == null -> 0
            childExams.isNotEmpty() -> childExams.count { it.status == ExamStatus.UPCOMING }
            else -> selectedChild.upcomingExamsCount
        }
    }
    val gradedExams = remember(childExams) {
        childExams.filter { it.status == ExamStatus.GRADED }
    }
    val latestGradedExam = remember(gradedExams) {
        gradedExams.lastOrNull { it.score != null && it.maxScore != null && it.maxScore > 0.0 }
    }

    val childAttendance = remember(uiState.attendance, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
    }
    val attendancePercent = remember(childAttendance) {
        if (childAttendance.isEmpty()) null
        else {
            val presentCount = childAttendance.count {
                it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
            }
            (presentCount * 100) / childAttendance.size
        }
    }

    val childPayments = remember(uiState.payments, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.payments as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
    }
    val overduePayCount = remember(childPayments) {
        childPayments.count { it.status == PaymentStatus.OVERDUE }
    }
    val duePayTotal = remember(childPayments) {
        childPayments
            .filter {
                it.status == PaymentStatus.DUE ||
                    it.status == PaymentStatus.OVERDUE ||
                    it.status == PaymentStatus.PARTIAL
            }
            .sumOf { it.remainingAmountSar }
    }

    val nextItem = remember(uiState.upcomingItems, selectedChild?.id) {
        val all = (uiState.upcomingItems as? ScreenUiState.Success)?.data.orEmpty()
        if (selectedChild == null) all.firstOrNull()
        else all.firstOrNull { it.studentId == selectedChild.id } ?: all.firstOrNull()
    }

    val announcementsState = uiState.announcements
    val childAnnouncements = remember(announcementsState, selectedChild?.id) {
        val all = (announcementsState as? ScreenUiState.Success)?.data.orEmpty()
        if (selectedChild == null) all.take(3)
        else all.filter { it.studentId == selectedChild.id }.ifEmpty { all }.take(3)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Time-aware subtle Header (Avatar -> Account + Greeting + Notifications)
        item(key = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(
                        name = parentName,
                        accentIndex = 0,
                        size = 44.dp,
                        onClick = onOpenAccount,
                        contentDescription = "حسابي والإعدادات",
                        tag = "home_account_avatar",
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greetingPrefix، $parentName",
                            style = MadarTextScale.Title,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitleText = when {
                            isPreviewMode -> "وضع المعاينة"
                            childrenCount > 1 -> "متابعة $childrenCount أبناء"
                            selectedChild != null -> "${selectedChild.fullName} • ${selectedChild.gradeLevel}"
                            else -> "متابعة الأبناء"
                        }
                        Text(
                            text = subtitleText,
                            style = MadarTextScale.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (uiState.unreadNotificationsCount > 0) {
                                    Badge(containerColor = ext.error) {
                                        Text(
                                            text = uiState.unreadNotificationsCount.toString(),
                                            style = MadarTextScale.CaptionStrong,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "الإشعارات",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 2. Children State / Compact Switcher (hidden if only 1 child)
        if (uiState.children is ScreenUiState.Loading) {
            item(key = "children_loading") {
                SkeletonLoader(variant = MadarSkeletonVariant.CARD, itemCount = 2)
            }
        } else if (uiState.children !is ScreenUiState.Success || familyChildren.isEmpty()) {
            item(key = "children_state") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MadarScreenStateView(
                        state = uiState.children,
                        onRetry = onRetry,
                        onEmptyAction = onOpenLinkChild,
                    ) { }
                }
            }
        } else if (familyChildren.size > 1) {
            item(key = "children_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "الأبناء",
                        actionLabel = "ربط ابن",
                        onActionClick = onOpenLinkChild,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        modifier = Modifier.testTag("home_children_row"),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(familyChildren, key = { it.id }) { child ->
                            CompactChildSwitcherChip(
                                child = child,
                                isSelected = child.id == selectedChild?.id,
                                onClick = { onSelectChild(child.id) },
                            )
                        }
                        item(key = "add_child_tile") {
                            CompactAddChildChip(onClick = onOpenLinkChild)
                        }
                    }
                }
            }
        }

        if (selectedChild != null) {
            val dailySummary = buildDailySummaryModel(
                child = selectedChild,
                overdueHwCount = overdueHwCount,
                todayHwCount = todayHwCount,
                pendingHwCount = pendingHwCount,
                upcomingExamCount = upcomingExamCount,
                overduePayCount = overduePayCount,
                duePayTotal = duePayTotal,
                onOpenHomework = onOpenHomework,
                onOpenAttendance = { onOpenAttendance(selectedChild.id) },
                onOpenPayments = onOpenPayments,
                onOpenExams = { onOpenExams(selectedChild.id) },
                onOpenChildProfile = { onOpenChildProfile(selectedChild.id) },
            )

            // 3. Block 1: "ملخص النهارده" — Single calm summary card prioritizing warnings
            item(key = "today_block") {
                MadarStaggeredReveal(index = 0) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionHeader(
                            title = "ملخص النهارده",
                            actionLabel = "ملف ${selectedChild.fullName.substringBefore(" ")}",
                            onActionClick = { onOpenChildProfile(selectedChild.id) },
                        )
                        DailySummaryCard(
                            summary = dailySummary,
                            childId = selectedChild.id,
                        )
                    }
                }
            }

            // 4. Block 2: "المتابعة" — Uniform 2x2 StatTile Grid (96dp height, semantic colors ONLY)
            item(key = "bento_grid") {
                MadarStaggeredReveal(index = 1) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionHeader(
                            title = "المتابعة",
                            actionLabel = "الإعلانات",
                            onActionClick = onOpenAnnouncements,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val attTone = when {
                                attendancePercent == null ->
                                    if (selectedChild.todayAttendanceLabel.contains("حاضر")) {
                                        MadarSemanticTone.SUCCESS
                                    } else {
                                        MadarSemanticTone.NEUTRAL
                                    }
                                attendancePercent >= 90 -> MadarSemanticTone.SUCCESS
                                attendancePercent >= 75 -> MadarSemanticTone.WARNING
                                else -> MadarSemanticTone.ERROR
                            }
                            StatTile(
                                title = "الحضور",
                                value = if (attendancePercent != null) "$attendancePercent%"
                                else if (selectedChild.todayAttendanceLabel.contains("حاضر")) "حاضر"
                                else "مجدول",
                                subtitle = if (selectedChild.absenceCountThisMonth > 0) {
                                    "${selectedChild.absenceCountThisMonth} غياب هذا الشهر"
                                } else {
                                    "منتظم"
                                },
                                icon = Icons.Rounded.CheckCircle,
                                statusTone = attTone,
                                countUpTarget = attendancePercent,
                                countUpSuffix = "%",
                                onClick = { onOpenAttendance(selectedChild.id) },
                                tag = "qa_attendance",
                                modifier = Modifier.weight(1f),
                            )

                            val hwTone = when {
                                overdueHwCount > 0 -> MadarSemanticTone.ERROR
                                pendingHwCount > 0 -> MadarSemanticTone.WARNING
                                else -> MadarSemanticTone.SUCCESS
                            }
                            StatTile(
                                title = "الواجبات",
                                value = if (pendingHwCount <= 0) "كل حاجة تمام" else "$pendingHwCount",
                                subtitle = when {
                                    overdueHwCount > 0 -> "$overdueHwCount متأخر"
                                    todayHwCount > 0 -> "$todayHwCount النهارده"
                                    pendingHwCount > 0 -> "بانتظار التسليم"
                                    else -> "مكتملة"
                                },
                                icon = Icons.AutoMirrored.Rounded.Assignment,
                                statusTone = hwTone,
                                countUpTarget = if (pendingHwCount > 0) pendingHwCount else null,
                                countUpSuffix = if (pendingHwCount == 1) " واجب" else " واجبات",
                                onClick = onOpenHomework,
                                tag = "qa_homework",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val examsTone = when {
                                upcomingExamCount > 0 -> MadarSemanticTone.WARNING
                                latestGradedExam != null -> {
                                    val ratio = latestGradedExam.score!! / latestGradedExam.maxScore!!
                                    if (ratio >= 0.75) MadarSemanticTone.SUCCESS else MadarSemanticTone.WARNING
                                }
                                gradedExams.isNotEmpty() -> MadarSemanticTone.SUCCESS
                                else -> MadarSemanticTone.NEUTRAL
                            }
                            val examValue = when {
                                upcomingExamCount > 0 -> "$upcomingExamCount"
                                latestGradedExam != null ->
                                    "${latestGradedExam.score!!.toInt()}/${latestGradedExam.maxScore!!.toInt()}"
                                gradedExams.isNotEmpty() -> "${gradedExams.size} نتائج"
                                else -> "كل حاجة تمام"
                            }
                            val examSubtitle = when {
                                upcomingExamCount > 0 && latestGradedExam != null ->
                                    "آخر نتيجة ${latestGradedExam.score!!.toInt()}/${latestGradedExam.maxScore!!.toInt()}"
                                upcomingExamCount > 0 -> "مجدول قريبًا"
                                latestGradedExam != null -> latestGradedExam.subjectName
                                else -> "لا اختبارات قريبة"
                            }
                            StatTile(
                                title = "الاختبارات",
                                value = examValue,
                                subtitle = examSubtitle,
                                icon = Icons.Rounded.Quiz,
                                statusTone = examsTone,
                                countUpTarget = if (upcomingExamCount > 0) upcomingExamCount else null,
                                countUpSuffix = if (upcomingExamCount == 1) " قريب" else " قريبة",
                                onClick = { onOpenExams(selectedChild.id) },
                                tag = "qa_exams",
                                modifier = Modifier.weight(1f),
                            )

                            val payTone = when {
                                overduePayCount > 0 -> MadarSemanticTone.ERROR
                                duePayTotal > 0.0 -> MadarSemanticTone.WARNING
                                else -> MadarSemanticTone.SUCCESS
                            }
                            StatTile(
                                title = "المدفوعات",
                                value = if (duePayTotal > 0.0) "${duePayTotal.toInt()} ج.م" else "كل حاجة تمام",
                                subtitle = when {
                                    overduePayCount > 0 -> "$overduePayCount متأخر"
                                    duePayTotal > 0.0 -> "مستحق الدفع"
                                    else -> "مدفوع بالكامل"
                                },
                                icon = Icons.Rounded.Payments,
                                statusTone = payTone,
                                countUpTarget = if (duePayTotal > 0.0) duePayTotal.toInt() else null,
                                countUpSuffix = " ج.م",
                                onClick = onOpenPayments,
                                tag = "qa_payments",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 5. Block 3: "الحصة القادمة" — 1 Horizontal Focus Card
            if (nextItem != null) {
                item(key = "next_session") {
                    MadarStaggeredReveal(index = 2) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionHeader(
                                title = "الحصة القادمة",
                                actionLabel = "الجدول",
                                onActionClick = onOpenSchedule,
                            )
                            NextSessionHorizontalCard(
                                item = nextItem,
                                onClick = {
                                    if (nextItem.isExam) onOpenExams(selectedChild.id)
                                    else onOpenTeacherDetails(selectedChild.id, nextItem.teacherId)
                                },
                            )
                        }
                    }
                }
            }

            // 6. Block 4: "المدرسون" — Horizontal 160dp cards with Avatar + Name + Subject
            item(key = "teachers_row") {
                MadarStaggeredReveal(index = 3) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "المدرسون",
                            actionLabel = "عرض الكل",
                            onActionClick = onOpenAllTeachers,
                            actionTag = "home_all_teachers_btn",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        if (uiState.selectedChildTeachers is ScreenUiState.Loading) {
                            SkeletonLoader(variant = MadarSkeletonVariant.LIST_ROW, itemCount = 2)
                        } else {
                            MadarScreenStateView(
                                state = uiState.selectedChildTeachers,
                                onRetry = onRetry,
                            ) { teachers ->
                                LazyRow(
                                    modifier = Modifier.testTag("home_teachers_row"),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(teachers, key = { it.id }) { teacher ->
                                        CompactTeacherTile(
                                            teacher = teacher,
                                            onClick = { onOpenTeacherDetails(selectedChild.id, teacher.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Block 5: "أحدث الإعلانات" — Compact vertical timeline (max 3 items + "عرض الكل")
            if (announcementsState is ScreenUiState.Loading || childAnnouncements.isNotEmpty()) {
                item(key = "latest_announcements") {
                    MadarStaggeredReveal(index = 4) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionHeader(
                                title = "أحدث الإعلانات",
                                actionLabel = "عرض الكل",
                                onActionClick = onOpenAnnouncements,
                                actionTag = "home_announcements_all_btn",
                            )
                            if (announcementsState is ScreenUiState.Loading) {
                                SkeletonLoader(variant = MadarSkeletonVariant.LIST_ROW, itemCount = 2)
                            } else {
                                CompactAnnouncementsTimeline(
                                    items = childAnnouncements,
                                    onItemClick = { onOpenAnnouncements() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildDailySummaryModel(
    child: ChildStudent,
    overdueHwCount: Int,
    todayHwCount: Int,
    pendingHwCount: Int,
    upcomingExamCount: Int,
    overduePayCount: Int,
    duePayTotal: Double,
    onOpenHomework: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenChildProfile: () -> Unit,
): DailySummaryModel {
    val firstName = child.fullName.trim().substringBefore(" ").ifBlank { child.fullName }
    return when {
        overdueHwCount == 1 -> DailySummaryModel(
            title = "تنبيه متابعة",
            message = "عند $firstName واجب متأخر محتاج مراجعة النهارده.",
            urgency = DailySummaryUrgency.URGENT,
            badgeLabel = "متأخر",
            targetAction = onOpenHomework,
        )
        overdueHwCount > 1 -> DailySummaryModel(
            title = "تنبيه متابعة",
            message = "عند $firstName $overdueHwCount واجبات متأخرة محتاجة متابعة.",
            urgency = DailySummaryUrgency.URGENT,
            badgeLabel = "$overdueHwCount متأخر",
            targetAction = onOpenHomework,
        )
        overduePayCount > 0 -> DailySummaryModel(
            title = "مستحق دفع متأخر",
            message = "فيه اشتراك متأخر بقيمة ${duePayTotal.toInt()} ج.م لـ $firstName.",
            urgency = DailySummaryUrgency.URGENT,
            badgeLabel = "متأخر",
            targetAction = onOpenPayments,
        )
        child.absenceCountThisMonth == 1 -> DailySummaryModel(
            title = "ملاحظة حضور",
            message = "اتسجّل يوم غياب واحد لـ $firstName الشهر ده.",
            urgency = DailySummaryUrgency.WARNING,
            badgeLabel = "حضور",
            targetAction = onOpenAttendance,
        )
        child.absenceCountThisMonth > 1 -> DailySummaryModel(
            title = "ملاحظة حضور",
            message = "اتسجّل ${child.absenceCountThisMonth} أيام غياب لـ $firstName الشهر ده.",
            urgency = DailySummaryUrgency.WARNING,
            badgeLabel = "تنبيه",
            targetAction = onOpenAttendance,
        )
        todayHwCount == 1 -> DailySummaryModel(
            title = "مهام النهارده",
            message = "عند $firstName واجب واحد مطلوب تسليمه النهارده.",
            urgency = DailySummaryUrgency.WARNING,
            badgeLabel = "النهارده",
            targetAction = onOpenHomework,
        )
        todayHwCount > 1 -> DailySummaryModel(
            title = "مهام النهارده",
            message = "عند $firstName $todayHwCount واجبات مطلوبة النهارده.",
            urgency = DailySummaryUrgency.WARNING,
            badgeLabel = "$todayHwCount النهارده",
            targetAction = onOpenHomework,
        )
        pendingHwCount > 0 -> DailySummaryModel(
            title = "متابعة الواجبات",
            message = if (pendingHwCount == 1) {
                "عند $firstName واجب واحد قيد الإنجاز."
            } else {
                "عند $firstName $pendingHwCount واجبات قيد الإنجاز."
            },
            urgency = DailySummaryUrgency.ATTENTION,
            badgeLabel = "واجبات",
            targetAction = onOpenHomework,
        )
        duePayTotal > 0.0 -> DailySummaryModel(
            title = "تذكير مالي",
            message = "فيه مصروفات مستحقة بقيمة ${duePayTotal.toInt()} ج.م.",
            urgency = DailySummaryUrgency.WARNING,
            badgeLabel = "مستحق",
            targetAction = onOpenPayments,
        )
        upcomingExamCount > 0 -> DailySummaryModel(
            title = "استعداد للاختبار",
            message = if (upcomingExamCount == 1) {
                "عند $firstName اختبار قريب محتاج مراجعة هادية."
            } else {
                "عند $firstName $upcomingExamCount اختبارات قريبة."
            },
            urgency = DailySummaryUrgency.ATTENTION,
            badgeLabel = "اختبار قريب",
            targetAction = onOpenExams,
        )
        else -> DailySummaryModel(
            title = "كل حاجة تمام",
            message = "يوم دراسي مستقر لـ $firstName، مفيش مهام عاجلة النهارده.",
            urgency = DailySummaryUrgency.ALL_CLEAR,
            badgeLabel = null,
            targetAction = onOpenChildProfile,
        )
    }
}

@Composable
private fun CompactChildSwitcherChip(
    child: ChildStudent,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val subColor = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = Modifier
            .height(56.dp)
            .madarPressScale(interactionSource)
            .clip(MadarThemeTokens.shapes.card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("student_card_${child.id}"),
        shape = MadarThemeTokens.shapes.card,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Avatar(
                name = child.fullName,
                accentIndex = child.avatarColorIndex,
                size = 32.dp,
                showOnlineIndicator = isSelected,
            )
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = child.fullName,
                    style = MadarTextScale.BodyStrong,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (child.trackingStatus == TrackingStatus.NEEDS_ATTENTION && !isSelected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ext.warning),
                        )
                    }
                    Text(
                        text = child.gradeLevel,
                        style = MadarTextScale.Caption,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactAddChildChip(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .height(56.dp)
            .madarPressScale(interactionSource)
            .clip(MadarThemeTokens.shapes.card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("home_add_child_card"),
        shape = MadarThemeTokens.shapes.card,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "ربط ابن",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "ربط ابن",
                style = MadarTextScale.BodyStrong,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DailySummaryCard(
    summary: DailySummaryModel,
    childId: String,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val semanticTone = when (summary.urgency) {
        DailySummaryUrgency.ALL_CLEAR -> MadarSemanticTone.SUCCESS
        DailySummaryUrgency.ATTENTION -> MadarSemanticTone.PRIMARY
        DailySummaryUrgency.WARNING -> MadarSemanticTone.WARNING
        DailySummaryUrgency.URGENT -> MadarSemanticTone.ERROR
    }
    val (bgColor, fgColor, borderColor) = ext.semanticColors(semanticTone)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .madarPressScale(interactionSource)
            .clip(MadarThemeTokens.shapes.card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = summary.targetAction,
            )
            .testTag("home_today_card"),
        shape = MadarThemeTokens.shapes.card,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (summary.urgency) {
                DailySummaryUrgency.ALL_CLEAR -> {
                    MadarAnimatedCheckmark(
                        size = 32.dp,
                        tint = ext.success,
                        containerColor = MaterialTheme.colorScheme.surface,
                        animKey = childId,
                    )
                }
                DailySummaryUrgency.URGENT, DailySummaryUrgency.WARNING -> {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (summary.urgency == DailySummaryUrgency.URGENT) ext.error else ext.warning,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                DailySummaryUrgency.ATTENTION -> {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = summary.title,
                        style = MadarTextScale.BodyStrong,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (summary.badgeLabel != null) {
                        StatusChip(
                            label = summary.badgeLabel,
                            tone = semanticTone,
                        )
                    }
                }
                Text(
                    text = summary.message,
                    style = MadarTextScale.Body,
                    color = fgColor.copy(alpha = 0.90f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NextSessionHorizontalCard(
    item: UpcomingScheduleItem,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val tone = if (item.isExam) MadarSemanticTone.WARNING else MadarSemanticTone.PRIMARY
    val (chipBg, chipFg, _) = ext.semanticColors(tone)
    val badgeLabel = remember(item.isExam, item.timeLabel) {
        when {
            item.isExam -> "اختبار"
            item.timeLabel.contains("اليوم") || item.timeLabel.contains("الآن") -> "اليوم"
            else -> "قريبًا"
        }
    }

    MadarCard(
        modifier = Modifier.testTag("home_next_session_card"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(chipBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.isExam) Icons.Rounded.Quiz else Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = chipFg,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MadarTextScale.BodyStrong,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.subjectName} • ${item.teacherName} • ${item.timeLabel}",
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusChip(
                label = badgeLabel,
                tone = tone,
            )
        }
    }
}

@Composable
private fun CompactTeacherTile(
    teacher: TeacherLink,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .width(160.dp)
            .defaultMinSize(minHeight = 112.dp)
            .madarPressScale(interactionSource)
            .clip(MadarThemeTokens.shapes.card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("teacher_card_${teacher.id}"),
        shape = MadarThemeTokens.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Avatar(
                name = teacher.teacherName,
                accentIndex = teacher.accentIndex,
                size = 36.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = teacher.teacherName,
                    style = MadarTextScale.BodyStrong,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = teacher.subjectName,
                    style = MadarTextScale.CaptionStrong,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = teacher.nextSessionLabel,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactAnnouncementsTimeline(
    items: List<AnnouncementItem>,
    onItemClick: (AnnouncementItem) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_announcements_timeline"),
        shape = MadarThemeTokens.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, announcement ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clickable { onItemClick(announcement) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("home_announcement_${announcement.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = announcement.title,
                            style = MadarTextScale.BodyStrong,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${announcement.subjectName} • ${announcement.teacherName}",
                            style = MadarTextScale.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = announcement.publishedAtLabel,
                        style = MadarTextScale.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}
