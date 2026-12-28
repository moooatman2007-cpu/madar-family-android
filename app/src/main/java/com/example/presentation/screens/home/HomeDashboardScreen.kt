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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.MenuBook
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.PaymentReceiptDetailSheet
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.util.HomePaymentSummary
import com.example.core.util.PaymentSummaryCalculator
import com.example.domain.model.PaymentReceipt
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
import java.util.Calendar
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
        com.example.core.util.MadarDateTimeFormatter.formatTodayArabicDate()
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

    val allPaymentsList = remember(uiState.payments) {
        (uiState.payments as? ScreenUiState.Success)?.data.orEmpty()
    }
    val allReceiptsList = remember(uiState.paymentReceipts) {
        (uiState.paymentReceipts as? ScreenUiState.Success)?.data.orEmpty()
    }
    val childPayments = remember(allPaymentsList, selectedChild?.id) {
        if (selectedChild == null) emptyList()
        else allPaymentsList.filter { it.studentId == selectedChild.id }
    }
    val homePaymentSummary = remember(selectedChild, allPaymentsList, allReceiptsList) {
        PaymentSummaryCalculator.computeHomePaymentSummary(
            child = selectedChild,
            allPayments = allPaymentsList,
            allReceipts = allReceiptsList,
        )
    }
    val visibleDuePayTotal = homePaymentSummary?.totalRemaining ?: 0.0
    val latestPayment = childPayments.firstOrNull().takeIf { selectedChild?.canViewPayments == true }
    var selectedHomeReceipt by remember(selectedChild?.id) { mutableStateOf<PaymentReceipt?>(null) }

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

    val firstName = selectedChild?.fullName
        ?.trim()
        ?.substringBefore(" ")
        ?.ifBlank { selectedChild.fullName }
        .orEmpty()
    val statusHeadline = when {
        selectedChild == null -> "تابع يوم أبنائك الدراسي من مكان واحد"
        overdueHwCount > 0 -> "$firstName لديه $overdueHwCount واجبات متأخرة"
        selectedChild.todayAttendanceLabel.contains("حاضر") -> "$firstName حضر حصته النهارده"
        attendancePercent == null -> "بانتظار تسجيل الحضور لـ $firstName"
        else -> "كل حاجة تمام — يوم مستقر لـ $firstName"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            ParentBrandHeader(
                parentName = parentName,
                greeting = greetingPrefix,
                date = todayArabicDate,
                isPreviewMode = isPreviewMode,
                unreadNotificationsCount = uiState.unreadNotificationsCount,
                onOpenNotifications = onOpenNotifications,
                onOpenAccount = onOpenAccount,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        when {
            uiState.children is ScreenUiState.Loading -> {
                item(key = "children_loading") {
                    SkeletonLoader(
                        variant = MadarSkeletonVariant.CARD,
                        itemCount = 1,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            uiState.children !is ScreenUiState.Success || familyChildren.isEmpty() -> {
                item(key = "children_state") {
                    Surface(
                        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        shadowElevation = 1.dp,
                    ) {
                        Box(Modifier.padding(8.dp)) {
                            MadarScreenStateView(
                                state = uiState.children,
                                onRetry = onRetry,
                                onEmptyAction = onOpenLinkChild,
                            ) { }
                        }
                    }
                }
            }

            else -> {
                if (familyChildren.size > 1) {
                    item(key = "children_selector") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(
                                title = "أبنائي",
                                actionLabel = "إدارة الأبناء",
                                onActionClick = onOpenChildren,
                                showArrow = false,
                            )
                            LazyRow(
                                modifier = Modifier.testTag("home_children_row"),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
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

            }
        }

        if (selectedChild == null) {
            item(key = "offline_sync_status") {
                OfflineSyncStatusCard(
                    status = uiState.offlineSyncStatus,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        if (selectedChild != null) {
            item(key = "today_block") {
                MadarStaggeredReveal(index = 0) {
                    ParentDailyHeroCard(
                        childName = selectedChild.fullName,
                        childGrade = selectedChild.gradeLevel,
                        statusHeadline = statusHeadline,
                        date = todayArabicDate,
                        nextTitle = nextItem?.title ?: "لا توجد حصة قادمة مسجلة",
                        nextSubtitle = nextItem?.let { "${it.subjectName} · ${it.teacherName}" }
                            ?: "ستظهر مواعيد المدرسين هنا عند توفرها",
                        nextTime = nextItem?.timeLabel.orEmpty(),
                        pendingHomeworkCount = pendingHwCount,
                        upcomingExamCount = upcomingExamCount,
                        onOpenSchedule = onOpenSchedule,
                        onOpenNext = {
                            if (nextItem != null) {
                                if (nextItem.isExam) onOpenExams(selectedChild.id)
                                else onOpenTeacherDetails(selectedChild.id, nextItem.teacherId)
                            } else {
                                onOpenSchedule()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ParentShortcutCard(
                        title = "الواجبات",
                        subtitle = if (pendingHwCount > 0) "$pendingHwCount مهام معلقة" else "متابعة الدراسة",
                        icon = Icons.Rounded.MenuBook,
                        accent = Color(0xFF2463C5),
                        onClick = onOpenHomework,
                        tag = "home_quick_homework",
                        modifier = Modifier.weight(1f),
                    )
                    ParentShortcutCard(
                        title = "الرسائل",
                        subtitle = if (incomingTeacherReplies > 0) "$incomingTeacherReplies ردود جديدة" else "تواصل مع المدرسين",
                        icon = Icons.Rounded.ChatBubbleOutline,
                        accent = Color(0xFF0B8A70),
                        onClick = onOpenMessaging,
                        tag = "home_quick_messages",
                        modifier = Modifier.weight(1f),
                    )
                    ParentShortcutCard(
                        title = "الإعلانات",
                        subtitle = "أخبار المدرسين",
                        icon = Icons.Outlined.Notifications,
                        accent = Color(0xFFB27A1E),
                        onClick = onOpenAnnouncements,
                        tag = "home_quick_announcements",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "family_quick_overview") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = "متابعة الطالب",
                        actionLabel = "الملف الكامل",
                        onActionClick = { onOpenChildProfile(selectedChild.id) },
                        showArrow = false,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        HomeKpiCard(
                            label = "الحضور",
                            value = attendancePercent?.let { "$it%" } ?: "—",
                            dotColor = ext.success,
                            onClick = { onOpenAttendance(selectedChild.id) },
                            tag = "qa_attendance",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        HomeKpiCard(
                            label = "واجبات معلقة",
                            value = pendingHwCount.toString(),
                            dotColor = if (overdueHwCount > 0) ext.error else if (pendingHwCount > 0) ext.warning else ext.success,
                            onClick = onOpenHomework,
                            tag = "qa_homework",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        HomeKpiCard(
                            label = "اختبارات قادمة",
                            value = upcomingExamCount.toString(),
                            dotColor = if (upcomingExamCount > 0) ext.warning else ext.success,
                            onClick = { onOpenExams(selectedChild.id) },
                            tag = "qa_exams",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }

            if (selectedChild.canViewPayments && homePaymentSummary != null) {
                item(key = "payment_summary") {
                    ParentPaymentSummaryCard(
                        summary = homePaymentSummary,
                        onOpenPayments = onOpenPayments,
                        onOpenLatestReceipt = homePaymentSummary.latestReceipt?.let { rec ->
                            { selectedHomeReceipt = rec }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            item(key = "today_timeline") {
                MadarStaggeredReveal(index = 2) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        SectionHeader(
                            title = "آخر المتابعات",
                            actionLabel = "الجدول",
                            onActionClick = onOpenSchedule,
                            showArrow = false,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairline),
                            shadowElevation = 1.dp,
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                HomeTodayTimeline(
                                    child = selectedChild,
                                    latestAttendanceTitle = latestAttendance?.sessionTitle ?: "حضور اليوم",
                                    latestAttendanceSub = latestAttendance?.let {
                                        "${it.teacherName} · ${it.status.labelAr}"
                                    } ?: selectedChild.todayAttendanceLabel,
                                    latestAttendanceTime = latestAttendance?.let {
                                        com.example.core.util.MadarDateTimeFormatter.formatDate(it.dateLabel)
                                    } ?: "اليوم",
                                    nextTitle = nextItem?.title ?: "الحصة القادمة",
                                    nextSub = nextItem?.let {
                                        "${it.subjectName} · ${it.teacherName}"
                                    } ?: "لا توجد حصص مجدولة",
                                    nextTime = nextItem?.let {
                                        com.example.core.util.MadarDateTimeFormatter.formatScheduleLabel(it.timeLabel)
                                    } ?: "",
                                    onNextClick = {
                                        if (nextItem != null) {
                                            if (nextItem.isExam) onOpenExams(selectedChild.id)
                                            else onOpenTeacherDetails(selectedChild.id, nextItem.teacherId)
                                        } else {
                                            onOpenSchedule()
                                        }
                                    },
                                    latestPaymentTitle = if (selectedChild.canViewPayments) {
                                        latestPayment?.title ?: "حالة المصروفات"
                                    } else {
                                        "التحصيلات"
                                    },
                                    latestPaymentSub = if (!selectedChild.canViewPayments) {
                                        "بيانات التحصيل غير متاحة لهذا الحساب"
                                    } else {
                                        latestPayment?.let {
                                            "${it.teacherName} · ${it.status.labelAr}"
                                        } ?: if (visibleDuePayTotal <= 0.0) {
                                            "لا توجد مبالغ مستحقة"
                                        } else {
                                            "مستحق ${visibleDuePayTotal.toInt()} ج.م"
                                        }
                                    },
                                    latestPaymentAmount = latestPayment?.let {
                                        "${it.amountSar.toInt()} ج.م"
                                    } ?: "",
                                    onPaymentClick = onOpenPayments,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "teachers_list") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = "مدرسو الابن",
                        actionLabel = "عرض الكل",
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
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_teachers_row"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(teachers, key = { it.id }) { teacher ->
                                    Box(modifier = Modifier.width(280.dp)) {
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

    selectedHomeReceipt?.let { rec ->
        if (selectedChild?.canViewPayments == true) {
            val balanceContext = remember(rec, allReceiptsList, allPaymentsList) {
                PaymentSummaryCalculator.computeReceiptBalanceContext(
                    receipt = rec,
                    allReceipts = allReceiptsList,
                    records = allPaymentsList,
                )
            }
            PaymentReceiptDetailSheet(
                receipt = rec,
                balanceContext = balanceContext,
                onDismiss = { selectedHomeReceipt = null },
            )
        }
    }
}

@Composable
private fun ParentBrandHeader(
    parentName: String,
    greeting: String,
    date: String,
    isPreviewMode: Boolean,
    unreadNotificationsCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 30.dp, bottomEnd = 30.dp),
        color = Color(0xFF0C2D55),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = Color(0xFFE6BD69),
                        shadowElevation = 2.dp,
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = Color(0xFF0C2D55),
                                modifier = Modifier.size(25.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = "مدار Family",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            lineHeight = 25.sp,
                        )
                        Text(
                            text = "FAMILY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = Color(0xFFE6BD69),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.13f)),
                    ) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.size(48.dp).testTag("home_notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationsCount > 0) {
                                        Badge(containerColor = Color(0xFFE24457)) {
                                            Text(
                                                text = unreadNotificationsCount.toString(),
                                                style = MadarTextScale.CaptionStrong,
                                            )
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "الإشعارات",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                    Avatar(
                        name = parentName,
                        accentIndex = 0,
                        size = 44.dp,
                        onClick = onOpenAccount,
                        contentDescription = "حسابي والإعدادات",
                        tag = "home_account_avatar",
                        containerColor = Color(0xFF244D7A),
                        contentColor = Color.White,
                        borderColor = Color(0xFFE6BD69),
                        borderWidth = 1.5.dp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "$greeting، $parentName",
                    style = MadarTextScale.Title.copy(fontSize = 20.sp, lineHeight = 25.sp),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "كل ما يخص أبنائك في مكان واحد",
                    style = MadarTextScale.Caption,
                    color = Color.White.copy(alpha = 0.82f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = date,
                        style = MadarTextScale.Caption,
                        color = Color(0xFFD8E5F4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isPreviewMode) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = "وضع المعاينة",
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MadarTextScale.CaptionStrong,
                                color = Color(0xFFE6BD69),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentDailyHeroCard(
    childName: String,
    childGrade: String,
    statusHeadline: String,
    date: String,
    nextTitle: String,
    nextSubtitle: String,
    nextTime: String,
    pendingHomeworkCount: Int,
    upcomingExamCount: Int,
    onOpenSchedule: () -> Unit,
    onOpenNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("home_today_card"),
        shape = RoundedCornerShape(27.dp),
        color = Color(0xFF10345F),
        border = BorderStroke(1.dp, Color(0xFFD9B25D).copy(alpha = 0.65f)),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFE6BD69),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = Color(0xFF17385D),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "ملخص اليوم",
                                style = MadarTextScale.CaptionStrong,
                                color = Color(0xFF17385D),
                            )
                        }
                    }
                    Text(
                        text = listOf(childName, childGrade).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MadarTextScale.CaptionStrong,
                        color = Color(0xFFE6BD69),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "يومك الدراسي",
                        style = MadarTextScale.Title.copy(fontSize = 22.sp, lineHeight = 27.sp),
                        color = Color.White,
                    )
                    Text(
                        text = statusHeadline,
                        style = MadarTextScale.BodyStrong,
                        color = Color(0xFFE2ECF7),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF244F7C),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                ) {
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFFE6BD69),
                            modifier = Modifier.size(37.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

            Surface(
                onClick = onOpenNext,
                modifier = Modifier.fillMaxWidth().testTag("home_next_session_card"),
                shape = RoundedCornerShape(17.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "الحصة القادمة",
                            style = MadarTextScale.Caption,
                            color = Color(0xFFE6BD69),
                        )
                        Text(
                            text = nextTitle,
                            style = MadarTextScale.BodyStrong,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = nextSubtitle,
                            style = MadarTextScale.Caption,
                            color = Color(0xFFD2E0EF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (nextTime.isNotBlank()) {
                        Text(
                            text = nextTime,
                            style = MadarTextScale.CaptionStrong,
                            color = Color(0xFFE6BD69),
                            maxLines = 1,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFFE6BD69),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.09f),
                ) {
                    Text(
                        text = "واجبات معلقة: $pendingHomeworkCount",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MadarTextScale.Caption,
                        color = Color.White,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.09f),
                ) {
                    Text(
                        text = "اختبارات قادمة: $upcomingExamCount",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MadarTextScale.Caption,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onOpenSchedule,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFE6BD69),
                    shadowElevation = 1.dp,
                    modifier = Modifier.testTag("home_schedule_cta"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "عرض الجدول",
                            style = MadarTextScale.CaptionStrong,
                            color = Color(0xFF17385D),
                        )
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFF17385D),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 112.dp)
            .madarPressScale(interactionSource)
            .clip(RoundedCornerShape(19.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag(tag),
        shape = RoundedCornerShape(19.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = accent.copy(alpha = 0.12f),
            ) {
                Box(
                    modifier = Modifier.size(37.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MadarTextScale.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ParentPaymentSummaryCard(
    summary: HomePaymentSummary,
    onOpenPayments: () -> Unit,
    onOpenLatestReceipt: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val monthStatus = summary.currentMonthStatus
    val statusBadgeText = monthStatus?.let { PaymentSummaryCalculator.displayStatusLabel(it) } ?: "لا يوجد مستحق للشهر الحالي"
    val statusBadgeTone = when (monthStatus) {
        PaymentStatus.PAID -> MadarBadgeTone.POSITIVE
        PaymentStatus.PARTIAL -> MadarBadgeTone.INFO
        PaymentStatus.DUE -> MadarBadgeTone.WARNING
        PaymentStatus.OVERDUE -> MadarBadgeTone.DANGER
        PaymentStatus.PENDING_CONFIRMATION -> MadarBadgeTone.INFO
        null -> MadarBadgeTone.NEUTRAL
    }

    Surface(
        onClick = onOpenPayments,
        modifier = modifier.fillMaxWidth().testTag("qa_payments"),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFFFFF8E9),
        border = BorderStroke(1.dp, Color(0xFFE8D7AC)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEEDFB8),
                ) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = "المدفوعات",
                            tint = Color(0xFF805711),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "المدفوعات",
                        style = MadarTextScale.BodyStrong,
                        color = Color(0xFF3D3019),
                    )
                    Text(
                        text = summary.latestPaymentLabel?.let { "آخر عملية دفع: $it" }
                            ?: "لا توجد عمليات دفع مسجلة بعد",
                        style = MadarTextScale.Caption,
                        color = Color(0xFF77613A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MadarBadge(
                    text = statusBadgeText,
                    tone = statusBadgeTone,
                    showDot = monthStatus != null,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color(0xFFE8D7AC)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "إجمالي المدفوع",
                            style = MadarTextScale.Caption,
                            color = Color(0xFF77613A),
                            maxLines = 1,
                        )
                        Text(
                            text = PaymentSummaryCalculator.formatEgp(summary.totalPaid),
                            style = MadarTextScale.BodyStrong,
                            color = ext.success,
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color(0xFFE8D7AC)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "إجمالي المتبقي",
                            style = MadarTextScale.Caption,
                            color = Color(0xFF77613A),
                            maxLines = 1,
                        )
                        Text(
                            text = PaymentSummaryCalculator.formatEgp(summary.totalRemaining),
                            style = MadarTextScale.BodyStrong,
                            color = if (summary.totalRemaining > 0.005) MaterialTheme.colorScheme.error else ext.success,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = Color(0xFF805711),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "الإيصالات المتاحة: ${summary.receiptsCount}",
                        style = MadarTextScale.CaptionStrong,
                        color = Color(0xFF5A431B),
                    )
                }

                if (onOpenLatestReceipt != null) {
                    Surface(
                        onClick = onOpenLatestReceipt,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0C2D55),
                        modifier = Modifier
                            .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                            .testTag("home_latest_receipt_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = Color(0xFFE6BD69),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "عرض آخر إيصال",
                                style = MadarTextScale.CaptionStrong,
                                color = Color.White,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "عرض المركز المالي",
                        style = MadarTextScale.CaptionStrong,
                        color = ext.goldLink,
                    )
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
    val mintMuted = Color(0xFFE8D6AD)
    val trackGreen = Color(0xFF3D5674)
    val avatarInnerBg = Color(0xFF193B60)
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
