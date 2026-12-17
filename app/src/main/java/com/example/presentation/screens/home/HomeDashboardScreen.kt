package com.example.presentation.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.components.Avatar
import com.example.core.components.MadarCard
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarStaggeredReveal
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ChildStudent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.domain.model.TrackingStatus
import com.example.presentation.state.ParentDashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    val greetingPrefix = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour in 4..11) "صباح الخير" else "مساء الخير"
    }
    val todayArabicDate = remember {
        SimpleDateFormat("EEEE d MMMM yyyy", Locale("ar")).format(Date())
    }

    val childHomework = remember(uiState.homework, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
    }
    val overdueHwCount = remember(childHomework) {
        childHomework.count { it.status == HomeworkStatus.OVERDUE }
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
    val latestGradedExam = remember(childExams) {
        childExams.lastOrNull {
            it.status == ExamStatus.GRADED && it.score != null && it.maxScore != null && it.maxScore > 0.0
        }
    }
    val latestExamPercent = remember(latestGradedExam) {
        latestGradedExam?.let { ((it.score!! / it.maxScore!!) * 100.0).toInt().coerceIn(0, 100) }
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
    val latestAttendance = childAttendance.firstOrNull()

    val childPayments = remember(uiState.payments, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else (uiState.payments as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == selectedChild.id }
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
    val visibleDuePayTotal = if (selectedChild?.canViewPayments == true) duePayTotal else 0.0
    val latestPayment = childPayments.firstOrNull().takeIf { selectedChild?.canViewPayments == true }

    val weeklyInsight = remember(uiState.weeklyInsights, selectedChild?.id) {
        (uiState.weeklyInsights as? ScreenUiState.Success)?.data?.firstOrNull { it.studentId == selectedChild?.id }
    }
    val selectedProgressSeries = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
    val upcomingExamCount = childExams.count { it.status == ExamStatus.UPCOMING }
    val incomingTeacherReplies = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
        .count { thread ->
            thread.studentId == selectedChild?.id && thread.isMessagingBackendEnabled &&
                thread.messages.lastOrNull()?.senderRole == "TEACHER"
        }

    val nextItem = remember(uiState.upcomingItems, selectedChild?.id) {
        val all = (uiState.upcomingItems as? ScreenUiState.Success)?.data.orEmpty()
        if (selectedChild == null) all.firstOrNull()
        else all.firstOrNull { it.studentId == selectedChild.id } ?: all.firstOrNull()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Editorial Warm Cream Header (NO divider, circular white bell button, Evergreen avatar)
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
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
                    containerColor = ext.heroGradientStart,
                    contentColor = Color.White,
                    borderColor = ext.goldAccent,
                    borderWidth = 1.5.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPreviewMode) "$todayArabicDate · وضع المعاينة" else todayArabicDate,
                        style = MadarTextScale.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$greetingPrefix، $parentName",
                        style = MadarTextScale.Title,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.hairlineStrong),
                    shadowElevation = 0.dp,
                ) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(MadarSizes.minTouchTarget)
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
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "الإشعارات",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        item(key = "offline_sync_status") {
            OfflineSyncStatusCard(status = uiState.offlineSyncStatus, modifier = Modifier.padding(horizontal = 16.dp))
        }

        // 2. Children Loading / Empty / Multi-child Switcher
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

        if (selectedChild != null) {
            val firstName = selectedChild.fullName.trim().substringBefore(" ").ifBlank { selectedChild.fullName }
            val displayedAttendancePct = attendancePercent

            // 3. Dark Evergreen Hero Card
            item(key = "today_block") {
                MadarStaggeredReveal(index = 0) {
                    HomeEvergreenHeroCard(
                        child = selectedChild,
                        firstName = firstName,
                        attendancePercent = displayedAttendancePct,
                        canViewPayments = selectedChild.canViewPayments,
                        overdueHwCount = overdueHwCount,
                        pendingHwCount = pendingHwCount,
                        duePayTotal = duePayTotal,
                        onClick = { onOpenChildProfile(selectedChild.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // 4. "حصص النهارده" Timeline + gold "الجدول"
            item(key = "today_timeline") {
                MadarStaggeredReveal(index = 1) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionHeader(
                            title = "حصص النهارده",
                            actionLabel = "الجدول",
                            onActionClick = onOpenSchedule,
                            showArrow = false,
                        )
                        HomeTodayTimeline(
                            child = selectedChild,
                            latestAttendanceTitle = latestAttendance?.sessionTitle ?: "حضور اليوم",
                            latestAttendanceSub = latestAttendance?.let {
                                "${it.teacherName} · ${it.status.labelAr}"
                            } ?: selectedChild.todayAttendanceLabel,
                            latestAttendanceTime = latestAttendance?.dateLabel ?: "اليوم",
                            nextTitle = nextItem?.title ?: "الحصة القادمة",
                            nextSub = nextItem?.let { "${it.subjectName} · ${it.teacherName}" } ?: "لا توجد حصص مجدولة",
                            nextTime = nextItem?.timeLabel ?: "",
                            onNextClick = {
                                if (nextItem != null) {
                                    if (nextItem.isExam) onOpenExams(selectedChild.id)
                                    else onOpenTeacherDetails(selectedChild.id, nextItem.teacherId)
                                } else {
                                    onOpenSchedule()
                                }
                            },
                            latestPaymentTitle = if (selectedChild.canViewPayments) latestPayment?.title ?: "حالة المصروفات" else "التحصيلات",
                            latestPaymentSub = if (!selectedChild.canViewPayments) "بيانات التحصيل غير متاحة لهذا الحساب" else latestPayment?.let {
                                "${it.teacherName} · ${it.status.labelAr}"
                            } ?: if (visibleDuePayTotal <= 0.0) "لا توجد مبالغ مستحقة" else "مستحق ${visibleDuePayTotal.toInt()} ج.م",
                            latestPaymentAmount = latestPayment?.let { "${it.amountSar.toInt()} ج.م" } ?: "",
                            onPaymentClick = onOpenPayments,
                        )
                    }
                }
            }

            item(key = "parent_follow_up_center") {
                ParentFollowUpCenter(
                    absenceCount = weeklyInsight?.absentSessions ?: childAttendance.count { it.status == AttendanceStatus.ABSENT },
                    overdueHomeworkCount = overdueHwCount,
                    upcomingExamCount = upcomingExamCount,
                    incomingTeacherReplies = incomingTeacherReplies,
                    dueAmount = visibleDuePayTotal,
                    canViewPayments = selectedChild.canViewPayments,
                    onAttendance = { onOpenAttendance(selectedChild.id) },
                    onHomework = onOpenHomework,
                    onExams = { onOpenExams(selectedChild.id) },
                    onMessages = onOpenMessaging,
                    onPayments = onOpenPayments,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "family_weekly_progress") {
                FamilyProgressOverview(
                    insight = weeklyInsight,
                    progressSeries = selectedProgressSeries,
                    isPartial = (uiState.weeklyInsights as? ScreenUiState.Success)?.isPartial == true,
                    onOpenDetails = { onOpenChildProfile(selectedChild.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // 5. 3-Column Compact KPI Row (الحضور / واجبات معلقة / المستوى)
            item(key = "kpi_row") {
                MadarStaggeredReveal(index = 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HomeKpiCard(
                            label = "الحضور",
                            value = displayedAttendancePct?.let { "${it}%" } ?: "—",
                            dotColor = ext.success,
                            onClick = { onOpenAttendance(selectedChild.id) },
                            tag = "qa_attendance",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        HomeKpiCard(
                            label = "واجبات معلقة",
                            value = "$pendingHwCount",
                            dotColor = if (overdueHwCount > 0) ext.error else if (pendingHwCount > 0) ext.warning else ext.success,
                            onClick = onOpenHomework,
                            tag = "qa_homework",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        HomeKpiCard(
                            label = "المستوى",
                            value = latestExamPercent?.let { "$it%" } ?: "—",
                            dotColor = ext.goldAccent,
                            onClick = { onOpenExams(selectedChild.id) },
                            tag = "qa_exams",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }

            // 6. "المدرسون" + gold "الكل" — Full-width editorial teacher cards with "رسالة" pill
            item(key = "teachers_list") {
                MadarStaggeredReveal(index = 3) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionHeader(
                            title = "المدرسون",
                            actionLabel = "الكل",
                            onActionClick = onOpenAllTeachers,
                            actionTag = "home_all_teachers_btn",
                            showArrow = false,
                        )
                        if (uiState.selectedChildTeachers is ScreenUiState.Loading) {
                            SkeletonLoader(variant = MadarSkeletonVariant.LIST_ROW, itemCount = 2)
                        } else {
                            MadarScreenStateView(
                                state = uiState.selectedChildTeachers,
                                onRetry = onRetry,
                                enablePullToRefresh = false,
                            ) { teachers ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_teachers_row"),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    teachers.forEach { teacher ->
                                        HomeTeacherRowCard(
                                            teacher = teacher,
                                            onCardClick = { onOpenTeacherDetails(selectedChild.id, teacher.id) },
                                            onMessageClick = onOpenMessaging,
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
}

@Composable
private fun HomeEvergreenHeroCard(
    child: ChildStudent,
    firstName: String,
    attendancePercent: Int?,
    overdueHwCount: Int,
    pendingHwCount: Int,
    duePayTotal: Double,
    canViewPayments: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val mintMuted = Color(0xFFB9D5CC)
    val trackGreen = Color(0xFF2A584D)
    val avatarInnerBg = Color(0xFF1B4D42)
    val interactionSource = remember { MutableInteractionSource() }

    val statusHeadline = when {
        overdueHwCount > 0 -> "$firstName عنده $overdueHwCount واجبات متأخرة"
        child.todayAttendanceLabel.contains("حاضر") -> "$firstName حضر حصته النهارده"
        attendancePercent == null -> "بانتظار تسجيل الحضور لـ $firstName"
        else -> "كل حاجة تمام — يوم مستقر لـ $firstName"
    }
    val homeworkSummary = when {
        overdueHwCount > 0 -> "$overdueHwCount واجبات متأخرة"
        pendingHwCount > 0 -> "$pendingHwCount واجبات معلقة"
        else -> "لا واجبات متأخرة"
    }
    val paymentSummary = if (!canViewPayments) null else if (duePayTotal <= 0.0) "لا توجد مبالغ مستحقة" else "مستحق ${duePayTotal.toInt()} ج.م"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("home_today_card"),
        shape = RoundedCornerShape(24.dp),
        color = ext.heroGradientStart,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(
                    name = child.fullName,
                    accentIndex = child.avatarColorIndex,
                    size = 46.dp,
                    containerColor = avatarInnerBg,
                    contentColor = Color.White,
                    borderColor = ext.goldAccent,
                    borderWidth = 1.5.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ابنك",
                        style = MadarTextScale.Caption,
                        color = mintMuted,
                    )
                    Text(
                        text = child.fullName,
                        style = MadarTextScale.Title.copy(fontSize = 18.sp),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val ringSize = MadarSizes.statusRingSm * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
                Box(
                    modifier = Modifier.size(ringSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(ringSize)) {
                        val stroke = 3.5.dp.toPx()
                        drawArc(
                            color = trackGreen,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = ext.goldAccent,
                            startAngle = -90f,
                            sweepAngle = ((attendancePercent ?: 0).coerceIn(0, 100) / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = attendancePercent?.let { "${it}%" } ?: "—",
                        style = MadarTextScale.CaptionStrong,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = statusHeadline,
                style = MadarTextScale.Title.copy(fontSize = 21.sp, lineHeight = 28.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "آخر تحديث: ${child.lastActivityText}",
                style = MadarTextScale.Caption,
                color = mintMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = mintMuted,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = listOfNotNull(homeworkSummary, paymentSummary).joinToString(" · "),
                    style = MadarTextScale.Caption,
                    color = mintMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeTodayTimeline(
    child: ChildStudent,
    latestAttendanceTitle: String,
    latestAttendanceSub: String,
    latestAttendanceTime: String,
    nextTitle: String,
    nextSub: String,
    nextTime: String,
    onNextClick: () -> Unit,
    latestPaymentTitle: String,
    latestPaymentSub: String,
    latestPaymentAmount: String,
    onPaymentClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        // Node 1: Attendance (filled Evergreen circle + white check)
        TimelineItemRow(
            title = latestAttendanceTitle,
            subtitle = latestAttendanceSub,
            trailing = latestAttendanceTime,
            showLineBelow = true,
            node = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            },
        )
        // Node 2: Next session (hollow gold ring)
        TimelineItemRow(
            title = nextTitle,
            subtitle = nextSub,
            trailing = nextTime,
            showLineBelow = true,
            onClick = onNextClick,
            tag = "home_next_session_card",
            node = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(2.5.dp, ext.goldAccent, CircleShape),
                )
            },
        )
        // Node 3: Latest payment (hollow subtle ring)
        TimelineItemRow(
            title = latestPaymentTitle,
            subtitle = latestPaymentSub,
            trailing = latestPaymentAmount,
            showLineBelow = false,
            onClick = onPaymentClick,
            node = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.5.dp, ext.hairlineStrong, CircleShape),
                )
            },
        )
    }
}

@Composable
private fun TimelineItemRow(
    title: String,
    subtitle: String,
    trailing: String,
    showLineBelow: Boolean,
    node: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
    tag: String? = null,
) {
    val ext = MadarThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .let {
                if (onClick != null) {
                    it.defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClick)
                } else {
                    it
                }
            }
            .let { if (tag != null) it.testTag(tag) else it },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxHeight(),
        ) {
            Box(modifier = Modifier.padding(top = 2.dp)) { node() }
            if (showLineBelow) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .defaultMinSize(minHeight = 24.dp)
                        .background(ext.hairlineStrong),
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showLineBelow) 16.dp else 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MadarTextScale.BodyStrong,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailing.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trailing,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeKpiCard(
    label: String,
    value: String,
    dotColor: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = MadarSizes.homeKpiMinHeight)
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairline),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MadarTextScale.Title.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeTeacherRowCard(
    teacher: TeacherLink,
    onCardClick: () -> Unit,
    onMessageClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    MadarCard(
        modifier = Modifier.testTag("teacher_card_${teacher.id}"),
        onClick = onCardClick,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(
                name = teacher.teacherName,
                accentIndex = teacher.accentIndex,
                size = 48.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                borderColor = Color.Transparent,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = teacher.teacherName,
                    style = MadarTextScale.BodyStrong,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = teacher.subjectName,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = if (teacher.isMessagingEnabled) onMessageClick else onCardClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairlineStrong),
                shadowElevation = 0.dp,
                modifier = Modifier.defaultMinSize(minHeight = MadarSizes.minTouchTarget),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "رسالة",
                        style = MadarTextScale.CaptionStrong,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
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
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else ext.hairlineStrong
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val subColor = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = Modifier
            .heightIn(min = MadarSizes.compactChipMinHeight)
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("student_card_${child.id}"),
        shape = RoundedCornerShape(16.dp),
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
                containerColor = if (isSelected) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                borderColor = Color.Transparent,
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
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .heightIn(min = MadarSizes.compactChipMinHeight)
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("home_add_child_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.goldAccent.copy(alpha = 0.55f)),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "ربط ابن",
                tint = ext.goldLink,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "ربط ابن",
                style = MadarTextScale.BodyStrong,
                color = ext.goldLink,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
