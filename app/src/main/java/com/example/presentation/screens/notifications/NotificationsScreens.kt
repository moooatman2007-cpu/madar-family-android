package com.example.presentation.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTextButton
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.CairoFontFamily
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ActivityEvent
import com.example.domain.model.FamilyWeeklyInsight
import com.example.domain.model.NotificationItem
import com.example.domain.model.NotificationType
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TrackingStatus
import com.example.presentation.screens.notifications.formatNotificationTimestamp
import com.example.presentation.state.ParentDashboardUiState

private val NotifCardRadius = 18.dp
private val NotifTabRadius = 14.dp
private val NotifChipRadius = 999.dp
private val NotifCardShape = RoundedCornerShape(NotifCardRadius)
private val NotifTabTrackShape = RoundedCornerShape(NotifTabRadius)
private val NotifTabPillShape = RoundedCornerShape(10.dp)
private val NotifChipShape = RoundedCornerShape(NotifChipRadius)

private object NotifTypeScale {
    @Suppress("DEPRECATION")
    private val tightPlatformStyle = PlatformTextStyle(includeFontPadding = false)

    val title22Bold = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        platformStyle = tightPlatformStyle,
    )

    val title15SemiBold = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        platformStyle = tightPlatformStyle,
    )

    val title15Medium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        platformStyle = tightPlatformStyle,
    )

    val title15Regular = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        platformStyle = tightPlatformStyle,
    )

    val body13Regular = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        platformStyle = tightPlatformStyle,
    )

    val label13Medium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        platformStyle = tightPlatformStyle,
    )

    val label13SemiBold = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        platformStyle = tightPlatformStyle,
    )

    val meta12Regular = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        platformStyle = tightPlatformStyle,
    )

    val micro11Medium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        platformStyle = tightPlatformStyle,
    )
}

private enum class NotificationDateBucket(val label: String, val order: Int) {
    TODAY("اليوم", 0),
    YESTERDAY("أمس", 1),
    EARLIER("سابقًا", 2),
}

private fun classifyNotificationDateBucket(timestampLabel: String): NotificationDateBucket {
    val trimmed = timestampLabel.trim()
    return when {
        trimmed.contains("أمس") -> NotificationDateBucket.YESTERDAY
        trimmed.contains("اليوم") ||
            trimmed.contains("الآن") ||
            trimmed.contains("دقيقة") ||
            trimmed.contains("دقائق") ||
            trimmed.endsWith(" د") ||
            trimmed.contains("ساعة") ||
            trimmed.contains("ساعات") -> NotificationDateBucket.TODAY
        else -> NotificationDateBucket.EARLIER
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationsCenterScreen(
    uiState: ParentDashboardUiState,
    onSelectFilters: (type: NotificationType?, studentId: String?, teacherId: String?, onlyUnread: Boolean) -> Unit,
    onNotificationClick: (NotificationItem) -> Unit,
    onArchiveNotification: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedInsight by remember { mutableStateOf<FamilyWeeklyInsight?>(null) }
    var selectedActivity by remember { mutableStateOf<ActivityEvent?>(null) }

    Scaffold(
        modifier = modifier.testTag("notifications_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            CompactNotificationsHeader(
                unreadCount = uiState.unreadNotificationsCount,
                onOpenSettings = onOpenSettings,
            )

            CompactSegmentedTabs(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(8.dp))

            if (selectedTab == 0) {
                MadarScreenStateView(
                    state = uiState.notifications,
                    onRetry = onRetry,
                    emptyVisual = MadarEmptyVisual.NOTIFICATIONS,
                    modifier = Modifier.fillMaxSize(),
                ) { itemsList ->
                    val visible = itemsList.filter { n ->
                        !n.isArchived &&
                            (!uiState.notificationOnlyUnread || !n.isRead) &&
                            (uiState.notificationTypeFilter == null || n.type == uiState.notificationTypeFilter) &&
                            (uiState.notificationStudentFilterId == null || n.studentId == uiState.notificationStudentFilterId) &&
                            (uiState.notificationTeacherFilterId == null || n.teacherId == uiState.notificationTeacherFilterId)
                    }

                    val hasActiveFilters = uiState.notificationOnlyUnread ||
                        uiState.notificationTypeFilter != null ||
                        uiState.notificationStudentFilterId != null ||
                        uiState.notificationTeacherFilterId != null

                    val filterChips = buildList {
                        add(
                            CompactFilterChipItem(
                                key = "read_all",
                                label = "الكل",
                                selected = !hasActiveFilters,
                                tag = "notif_read_الكل",
                                onClick = { onSelectFilters(null, null, null, false) },
                            ),
                        )
                        add(
                            CompactFilterChipItem(
                                key = "read_unread",
                                label = if (uiState.unreadNotificationsCount > 0) {
                                    "غير المقروءة (${uiState.unreadNotificationsCount})"
                                } else {
                                    "غير المقروءة"
                                },
                                selected = uiState.notificationOnlyUnread,
                                tag = "notif_read_غير المقروءة",
                                onClick = {
                                    onSelectFilters(
                                        uiState.notificationTypeFilter,
                                        uiState.notificationStudentFilterId,
                                        uiState.notificationTeacherFilterId,
                                        !uiState.notificationOnlyUnread,
                                    )
                                },
                            ),
                        )
                        if (children.size > 1) {
                            children.forEach { child ->
                                val isChildSelected = uiState.notificationStudentFilterId == child.id
                                add(
                                    CompactFilterChipItem(
                                        key = "student_${child.id}",
                                        label = child.fullName,
                                        selected = isChildSelected,
                                        tag = "notif_student_${child.fullName}",
                                        onClick = {
                                            onSelectFilters(
                                                uiState.notificationTypeFilter,
                                                if (isChildSelected) null else child.id,
                                                null,
                                                uiState.notificationOnlyUnread,
                                            )
                                        },
                                    ),
                                )
                            }
                        }
                        NotificationType.entries.forEach { type ->
                            val isTypeSelected = uiState.notificationTypeFilter == type
                            add(
                                CompactFilterChipItem(
                                    key = "type_${type.name}",
                                    label = type.labelAr,
                                    selected = isTypeSelected,
                                    tag = "notif_type_${type.labelAr}",
                                    onClick = {
                                        onSelectFilters(
                                            if (isTypeSelected) null else type,
                                            uiState.notificationStudentFilterId,
                                            uiState.notificationTeacherFilterId,
                                            uiState.notificationOnlyUnread,
                                        )
                                    },
                                ),
                            )
                        }
                    }

                    val groupedByDate = remember(visible) {
                        visible.groupBy { classifyNotificationDateBucket(it.timestampLabel) }
                            .toSortedMap(compareBy { it.order })
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("notifications_alerts_list"),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "notif_inbox_band") {
                            CompactUnifiedInboxStrip(
                                unreadCount = uiState.unreadNotificationsCount,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }

                        item(key = "notif_filters_row") {
                            CompactUnifiedFilterRow(chips = filterChips)
                        }

                        if (visible.isEmpty()) {
                            item(key = "notif_empty") {
                                CompactEmptyNotificationsView(
                                    hasActiveFilters = hasActiveFilters,
                                    onResetFilters = { onSelectFilters(null, null, null, false) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        } else {
                            groupedByDate.forEach { (bucket, groupItems) ->
                                stickyHeader(key = "notif_date_hdr_${bucket.name}") {
                                    Surface(
                                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("notif_date_header_${bucket.label}"),
                                    ) {
                                        Text(
                                            text = bucket.label,
                                            style = NotifTypeScale.label13SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                items(groupItems, key = { it.id }) { notif ->
                                    CompactSwipeNotificationCard(
                                        notification = notif,
                                        onClick = { onNotificationClick(notif) },
                                        onArchive = { onArchiveNotification(notif.id) },
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val familyTeacherCount = children.sumOf { it.teachersCount }
                val familyPendingHomeworkCount = children.sumOf { it.pendingHomeworkCount }
                val familyUpcomingExamCount = children.sumOf { it.upcomingExamsCount }
                val familyAttentionCount = children.count { it.trackingStatus == TrackingStatus.NEEDS_ATTENTION }
                val familyPulseTitle = when {
                    familyAttentionCount > 0 -> "فيه أبناء محتاجين متابعة"
                    familyPendingHomeworkCount > 0 -> "في واجبات تنتظر المتابعة"
                    familyUpcomingExamCount > 0 -> "استعدوا للاختبارات القادمة"
                    else -> "لا توجد تنبيهات متابعة حالية"
                }
                val familyPulseDescription = when {
                    familyAttentionCount > 0 -> "$familyAttentionCount من ${children.size} أبناء لديهم مؤشرات غياب تستحق المراجعة."
                    familyPendingHomeworkCount > 0 -> "هناك $familyPendingHomeworkCount واجبًا مطلوبًا عبر المدرسين المرتبطين."
                    familyUpcomingExamCount > 0 -> "هناك $familyUpcomingExamCount اختبارات قادمة عبر مدرسي الأسرة."
                    else -> "المؤشرات المعروضة مبنية على السجلات التي وصلت من المدرسين."
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notifications_family_activity_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (children.isNotEmpty()) {
                        item(key = "family_learning_pulse") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("family_learning_pulse"),
                                shape = NotifCardShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "نبض الأسرة",
                                        style = NotifLabel13SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = familyPulseTitle,
                                        style = NotifTitle15SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = familyPulseDescription,
                                        style = NotifBody13Regular,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CompactStatItem(value = children.size.toString(), label = "أبناء")
                                        CompactStatItem(value = familyTeacherCount.toString(), label = "روابط مدرسين")
                                        CompactStatItem(value = familyPendingHomeworkCount.toString(), label = "واجبات")
                                        CompactStatItem(value = familyUpcomingExamCount.toString(), label = "اختبارات قادمة")
                                    }
                                }
                            }
                        }

                        item(key = "weekly_family_report_header") {
                            Text(
                                text = "حصاد آخر 7 أيام",
                                style = NotifTitle15SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("weekly_family_report"),
                            )
                        }

                        val weeklyState = uiState.weeklyInsights
                        if (weeklyState is ScreenUiState.Success) {
                            items(weeklyState.data, key = { "weekly_insight_${it.studentId}" }) { insight ->
                                Surface(
                                    onClick = { selectedInsight = insight },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("weekly_insight_${insight.studentId}"),
                                    shape = NotifCardShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shadowElevation = 0.dp,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = insight.studentName,
                                            style = NotifTitle15SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = if (insight.hasEnoughData) {
                                                "${insight.attendanceSessions} حصص • ${insight.presentSessions} حضور • ${insight.absentSessions} غياب • ${insight.lateSessions} تأخير"
                                            } else {
                                                "لا توجد سجلات كافية خلال آخر 7 أيام بعد."
                                            },
                                            style = NotifBody13Regular,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CompactStatItem(
                                                value = "${insight.homeworkCompleted}/${insight.homeworkAssigned}",
                                                label = "واجبات منجزة",
                                            )
                                            CompactStatItem(
                                                value = insight.overdueHomework.toString(),
                                                label = "متأخرة",
                                            )
                                            CompactStatItem(
                                                value = insight.averageScorePercent?.let {
                                                    "${String.format(java.util.Locale.US, "%.1f", it)}%"
                                                } ?: "—",
                                                label = "متوسط الاختبارات",
                                            )
                                            CompactStatItem(
                                                value = insight.subjectInsights.size.toString(),
                                                label = "مواد لدى المدرسين",
                                            )
                                        }
                                        val trendLabel = when {
                                            insight.progressDeltaPercent == null -> "لا توجد درجات كافية للمقارنة بالأسبوع السابق"
                                            insight.progressDeltaPercent >= 0.5 -> "تحسن +${String.format(java.util.Locale.US, "%.1f", insight.progressDeltaPercent)} نقطة مئوية"
                                            insight.progressDeltaPercent <= -0.5 -> "تراجع ${String.format(java.util.Locale.US, "%.1f", insight.progressDeltaPercent)} نقطة مئوية"
                                            else -> "المستوى مستقر مقارنة بالأسبوع السابق"
                                        }
                                        Text(
                                            text = trendLabel,
                                            style = NotifLabel13Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "weekly_family_report_state") {
                                MadarScreenStateView(
                                    state = weeklyState,
                                    onRetry = onRetry,
                                ) { }
                            }
                        }
                    }

                    item(key = "recent_activity_section") {
                        Column(
                            modifier = Modifier.testTag("recent_activity_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "آخر الأحداث والنشاط",
                                style = NotifTitle15SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            MadarScreenStateView(
                                state = uiState.recentActivities,
                                onRetry = onRetry,
                            ) { events ->
                                if (events.isEmpty()) {
                                    CompactEmptyNotificationsView(
                                        hasActiveFilters = false,
                                        onResetFilters = {},
                                        emptyTitle = "لا توجد أحداث حديثة",
                                        emptyDescription = "ستظهر هنا تحديثات الحضور والواجبات والاختبارات فور تسجيلها.",
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        events.forEach { event ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = NotifCardShape,
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                shadowElevation = 0.dp,
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = "${event.eventTypeLabel} • ${event.studentName}",
                                                            style = NotifMicro11Medium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = event.timestampLabel,
                                                            style = NotifMeta12Regular,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    Text(
                                                        text = event.title,
                                                        style = NotifTitle15SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = event.teacherName,
                                                            style = NotifBody13Regular,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.weight(1f),
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        MadarTextButton(
                                                            text = "عرض التفاصيل",
                                                            onClick = { selectedActivity = event },
                                                            tag = "activity_details_${event.id}",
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
            }
        }
    }

    selectedInsight?.let { insight ->
        MadarInfoDialog(
            title = "ملخص ${insight.studentName}",
            message = buildString {
                appendLine("الحصص: ${insight.attendanceSessions} (${insight.presentSessions} حضور • ${insight.absentSessions} غياب • ${insight.lateSessions} تأخير)")
                appendLine("الواجبات: ${insight.homeworkCompleted} من ${insight.homeworkAssigned} (متأخرة: ${insight.overdueHomework})")
                insight.averageScorePercent?.let {
                    appendLine("متوسط الاختبارات: ${String.format(java.util.Locale.US, "%.1f", it)}%")
                }
                if (insight.subjectInsights.isNotEmpty()) {
                    appendLine()
                    appendLine("تفصيل المواد والمدرسين:")
                    insight.subjectInsights.forEach { subject ->
                        appendLine("${subject.subjectName} — ${subject.teacherName}")
                        appendLine(
                            "اختبارات هذا الأسبوع: ${subject.gradedExams} • المتوسط: " +
                                (subject.averageScorePercent?.let { "${String.format(java.util.Locale.US, "%.1f", it)}%" } ?: "لا توجد درجة جديدة")
                        )
                        val subjectTrend = when {
                            subject.progressDeltaPercent == null -> "لا توجد مقارنة سابقة كافية"
                            subject.progressDeltaPercent >= 0.5 -> "تحسن +${String.format(java.util.Locale.US, "%.1f", subject.progressDeltaPercent)} نقطة مئوية"
                            subject.progressDeltaPercent <= -0.5 -> "يحتاج متابعة: تراجع ${String.format(java.util.Locale.US, "%.1f", -subject.progressDeltaPercent)} نقطة مئوية"
                            else -> "المستوى مستقر"
                        }
                        appendLine(subjectTrend)
                    }
                }
                insight.priorityMessage?.let { appendLine("ملاحظة: $it") }
            }.trim(),
            onDismiss = { selectedInsight = null },
        )
    }

    selectedActivity?.let { ev ->
        MadarInfoDialog(
            title = ev.title,
            message = "${ev.eventTypeLabel} • ${ev.studentName}\n${ev.teacherName}\n${ev.timestampLabel}",
            onDismiss = { selectedActivity = null },
        )
    }
}

@Composable
private fun CompactStatItem(
    value: String,
    label: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = value,
            style = NotifTitle15SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = NotifBody13Regular,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompactNotificationsHeader(
    unreadCount: Int,
    onOpenSettings: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "مركز الإشعارات",
                style = NotifTypeScale.title22Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (unreadCount > 0) {
                    "$unreadCount تنبيهات غير مقروءة"
                } else {
                    "كل التنبيهات مقروءة"
                },
                style = NotifTypeScale.body13Regular,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CircleShape,
            border = BorderStroke(1.dp, ext.hairlineStrong),
            shadowElevation = 0.dp,
            modifier = Modifier.size(MadarSizes.minTouchTarget),
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("notifications_settings_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "إعدادات الإشعارات",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CompactSegmentedTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val fontScale = LocalDensity.current.fontScale
    val tabs = listOf(
        0 to ("التنبيهات" to "notif_tab_alerts"),
        1 to ("نبض الأسرة والنشاط" to "notif_tab_family_activity"),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(NotifTabTrackShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        val minTabWidth = (116.dp * fontScale).coerceAtMost(190.dp)
        val shouldScroll = maxWidth / tabs.size < minTabWidth
        val tabWidth = if (shouldScroll) minTabWidth else maxWidth / tabs.size
        val totalTrackWidth = tabWidth * tabs.size
        val scrollState = rememberScrollState()
        val indicatorOffset by animateDpAsState(
            targetValue = if (selectedTab == 0) 0.dp else tabWidth,
            animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.StandardDurationMs),
            label = "notif_tab_pill_offset",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (shouldScroll) Modifier.horizontalScroll(scrollState) else Modifier),
        ) {
            Box(
                modifier = Modifier
                    .width(totalTrackWidth)
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(NotifTabPillShape)
                        .background(MaterialTheme.colorScheme.primary),
                )

                Row(
                    modifier = Modifier
                        .width(totalTrackWidth)
                        .height(IntrinsicSize.Min),
                ) {
                    tabs.forEach { (index, labelAndTag) ->
                        val (label, tag) = labelAndTag
                        val isSelected = selectedTab == index
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.FastDurationMs),
                            label = "notif_tab_text_$index",
                        )
                        Box(
                            modifier = Modifier
                                .width(tabWidth)
                                .defaultMinSize(minHeight = MadarSizes.segmentedTabMinHeight)
                                .fillMaxHeight()
                                .clip(NotifTabPillShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectTab(index) },
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag(tag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = if (isSelected) NotifTypeScale.label13SemiBold else NotifTypeScale.label13Medium,
                                color = textColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactUnifiedInboxStrip(
    unreadCount: Int,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MadarSizes.minTouchTarget),
        shape = NotifCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairline),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "البريد الموحد للأسرة",
                style = NotifTypeScale.label13SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = NotifChipShape,
                color = if (unreadCount > 0) ext.goldBadgeBg else MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 0.dp,
            ) {
                Text(
                    text = if (unreadCount > 0) "$unreadCount غير مقروء" else "الكل مقروء",
                    style = NotifTypeScale.micro11Medium,
                    color = if (unreadCount > 0) ext.onGoldBadgeBg else MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private data class CompactFilterChipItem(
    val key: String,
    val label: String,
    val selected: Boolean,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
private fun CompactUnifiedFilterRow(
    chips: List<CompactFilterChipItem>,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips, key = { it.key }) { chip ->
            val bg = if (chip.selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            }
            val fg = if (chip.selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            val borderModifier = if (chip.selected) {
                Modifier
            } else {
                Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, NotifChipShape)
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = MadarSizes.chipMinHeight)
                    .clip(NotifChipShape)
                    .background(bg)
                    .then(borderModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(),
                        onClick = chip.onClick,
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(chip.tag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chip.label,
                    style = if (chip.selected) NotifTypeScale.label13Medium else NotifTypeScale.body13Regular,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactSwipeNotificationCard(
    notification: NotificationItem,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target != SwipeToDismissBoxValue.Settled) {
                onArchive()
                true
            } else {
                false
            }
        },
    )

    val isSwiping = dismissState.targetValue != SwipeToDismissBoxValue.Settled ||
        dismissState.dismissDirection != SwipeToDismissBoxValue.Settled

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            if (isSwiping) {
                val ext = MadarThemeTokens.colors
                val swipeFraction = dismissState.progress.coerceIn(0f, 1f)
                val bgColor = lerp(
                    start = MaterialTheme.colorScheme.surfaceVariant,
                    stop = ext.errorContainer,
                    fraction = swipeFraction,
                )
                val alignEnd = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(NotifCardShape)
                        .background(bgColor)
                        .padding(horizontal = 16.dp),
                    contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .alpha(0.35f + 0.65f * swipeFraction)
                            .scale(0.88f + 0.12f * swipeFraction),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "أرشفة الإشعار",
                            tint = ext.onErrorContainer,
                            modifier = Modifier
                                .size(20.dp)
                                .testTag("archive_notification_${notification.id}"),
                        )
                        Text(
                            text = "أرشفة",
                            style = NotifTypeScale.label13Medium,
                            color = ext.onErrorContainer,
                        )
                    }
                }
            } else {
                Spacer(Modifier.fillMaxSize())
            }
        },
    ) {
        val ext = MadarThemeTokens.colors
        val icon = notificationIconFor(notification.type)
        val metaLabel = if (notification.studentName.isNotBlank()) {
            "${notification.type.labelAr} • ${notification.studentName}"
        } else {
            notification.type.labelAr
        }
        val isAlert = notification.type == NotificationType.ABSENCE || notification.type == NotificationType.PAYMENT
        val iconContainerBg = if (isAlert && !notification.isRead) ext.errorContainer else MaterialTheme.colorScheme.primaryContainer
        val iconContainerFg = if (isAlert && !notification.isRead) ext.error else MaterialTheme.colorScheme.onPrimaryContainer

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(NotifCardShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(),
                    onClick = onClick,
                )
                .testTag("notification_item_${notification.id}"),
            shape = NotifCardShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.hairline),
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconContainerBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = notification.type.labelAr,
                        tint = iconContainerFg,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = metaLabel,
                        style = NotifTypeScale.micro11Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = notification.title,
                        style = if (!notification.isRead) {
                            NotifTypeScale.title15SemiBold
                        } else {
                            NotifTypeScale.title15Regular
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = notification.body,
                        style = NotifTypeScale.body13Regular,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val timestamp = formatNotificationTimestamp(notification.timestampLabel)
                    if (timestamp != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = timestamp.date,
                                        style = NotifTypeScale.label13Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = timestamp.time,
                                        style = NotifTypeScale.micro11Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = notification.timestampLabel,
                            style = NotifTypeScale.meta12Regular,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ext.goldAccent)
                                .testTag("unread_dot_${notification.id}"),
                        )
                    }
                }
            }
        }
    }
}

private fun notificationIconFor(type: NotificationType): ImageVector {
    return when (type) {
        NotificationType.ATTENDANCE, NotificationType.ABSENCE -> Icons.Outlined.EventAvailable
        NotificationType.NEW_HOMEWORK -> Icons.AutoMirrored.Outlined.Assignment
        NotificationType.EXAM, NotificationType.RESULT -> Icons.Outlined.Quiz
        NotificationType.ANNOUNCEMENT -> Icons.Outlined.Campaign
        NotificationType.PAYMENT -> Icons.Outlined.Payments
        NotificationType.TEACHER_UPDATE -> Icons.Outlined.Notifications
    }
}

@Composable
private fun CompactEmptyNotificationsView(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
    emptyTitle: String? = null,
    emptyDescription: String? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("madar_empty_state"),
        shape = NotifCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = emptyTitle ?: if (hasActiveFilters) {
                    "لا توجد إشعارات ضمن هذا الفلتر"
                } else {
                    "كل شيء هادئ حاليًا"
                },
                style = NotifTypeScale.title15SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = emptyDescription ?: if (hasActiveFilters) {
                    "جرّب تغيير الفلاتر لعرض باقي التنبيهات."
                } else {
                    "ستصل هنا جميع إشعارات الحضور والواجبات والنتائج فور تسجيلها."
                },
                style = NotifTypeScale.body13Regular,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (hasActiveFilters) {
                MadarTextButton(
                    text = "عرض كل الإشعارات",
                    onClick = onResetFilters,
                    tag = "notif_reset_filters_btn",
                )
            }
        }
    }
}

private val NotifLabel13SemiBold get() = NotifTypeScale.label13SemiBold
private val NotifLabel13Medium get() = NotifTypeScale.label13Medium
private val NotifTitle15SemiBold get() = NotifTypeScale.title15SemiBold
private val NotifBody13Regular get() = NotifTypeScale.body13Regular
private val NotifMeta12Regular get() = NotifTypeScale.meta12Regular
private val NotifMicro11Medium get() = NotifTypeScale.micro11Medium

@Composable
fun NotificationSettingsScreen(
    uiState: ParentDashboardUiState,
    onToggleAll: (Boolean) -> Unit,
    onToggleChild: (String, Boolean) -> Unit,
    onToggleTeacher: (String, Boolean) -> Unit,
    onToggleType: (NotificationType) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val settings = uiState.notificationSettings

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "إعدادات الإشعارات",
                subtitle = "تخصيص التنبيهات للأبناء والمدرسين",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("notification_settings_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "notif_settings_notice") {
                MadarEditorialBand {
                    MadarBadge(text = "تفضيلات واجهة", tone = MadarBadgeTone.INFO, showDot = true)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "تُحفظ الإعدادات العامة وأنواع التنبيهات في حسابك وتُزامَن عند عودة الإنترنت. تخصيص كل ابن أو مدرس يظل محليًا في الواجهة حاليًا.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "notif_all_children") {
                MadarCard(accentStripColor = MaterialTheme.colorScheme.primary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إشعارات جميع الأبناء",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = "تفعيل أو إيقاف التنبيهات لكافة الطلاب المرتبطين",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.allChildrenEnabled,
                            onCheckedChange = onToggleAll,
                            modifier = Modifier.testTag("switch_all_notifications"),
                        )
                    }
                }
            }

            if (children.isNotEmpty()) {
                item(key = "notif_per_child_hdr") {
                    MadarSectionHeader(title = "إعدادات كل ابن", overline = "تحكم مستقل", showRule = true)
                }
                items(children, key = { "set_child_${it.id}" }) { child ->
                    val enabled = settings.perChildEnabled[child.id] ?: true
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(child.fullName, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text(child.gradeLevel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = enabled && settings.allChildrenEnabled,
                                onCheckedChange = { onToggleChild(child.id, it) },
                            )
                        }
                    }
                }
            }

            if (uiState.allTeachers.isNotEmpty()) {
                item(key = "notif_per_teacher_hdr") {
                    MadarSectionHeader(title = "إعدادات كل مدرس", overline = "قنوات المعلمين", showRule = true)
                }
                items(uiState.allTeachers, key = { "set_teacher_${it.id}" }) { teacher ->
                    val enabled = settings.perTeacherEnabled[teacher.id] ?: true
                    MadarCard(accentStripColor = ext.teacherAccentAt(teacher.accentIndex)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.teacherName, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text(
                                    text = "${teacher.subjectName} • ${teacher.groupName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = enabled && settings.allChildrenEnabled,
                                onCheckedChange = { onToggleTeacher(teacher.id, it) },
                            )
                        }
                    }
                }
            }

            item(key = "notif_types_hdr") {
                MadarSectionHeader(title = "أنواع التنبيهات", showRule = true)
            }
            item(key = "notif_types_group") {
                MadarCard {
                    NotificationType.entries.forEachIndexed { idx, type ->
                        val checked = type in settings.enabledTypes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = MadarSizes.minTouchTarget),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = type.labelAr,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.navyHeading,
                                modifier = Modifier.weight(1f),
                            )
                            Checkbox(checked = checked, onCheckedChange = { onToggleType(type) })
                        }
                        if (idx < NotificationType.entries.lastIndex) {
                            HorizontalDivider(color = ext.hairline)
                        }
                    }
                }
            }
        }
    }
}
