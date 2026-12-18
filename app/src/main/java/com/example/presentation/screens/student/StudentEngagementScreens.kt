package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.geometry.Rect
import com.example.core.components.KeepChatScrolledToBottom
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChatComposer
import com.example.core.components.MadarChatDateHeader
import com.example.core.components.MadarChatMessageBubble
import com.example.core.components.MadarChatReactionOverlay
import com.example.presentation.screens.messaging.MadarChatSafetyActions
import com.example.core.components.MadarChatTopBar
import com.example.core.components.MadarVoiceRecorder
import com.example.core.components.Madar3DIcon
import com.example.core.components.MadarSearchBar
import com.example.core.components.loadMessageAttachment
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarNotificationItem
import com.example.core.components.MadarProgressIndicator
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTextButton
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.MadarChatTimeFormatter
import com.example.domain.model.ActivityEvent
import com.example.domain.model.AnnouncementCategory
import com.example.domain.model.ChatMessage
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.MessageAttachment
import com.example.domain.model.NotificationItem
import com.example.domain.model.NotificationType
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentAnnouncementsScreen(
    uiState: StudentDashboardUiState,
    onSelectFilters: (AnnouncementCategory?, String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الإعلانات والتنبيهات",
                subtitle = "إعلانات معلميك ومجموعاتك فقط",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_announcements_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.announcements,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { itemsList ->
            val filtered = itemsList.filter { ann ->
                val catOk = uiState.announcementCategoryFilter == null || ann.category == uiState.announcementCategoryFilter
                val teacherOk = uiState.announcementTeacherFilterId == null || ann.teacherId == uiState.announcementTeacherFilterId
                catOk && teacherOk
            }
            val catOptions = buildList {
                add(MadarChipOption<AnnouncementCategory?>(null, "كل الإعلانات"))
                AnnouncementCategory.entries.forEach { add(MadarChipOption(it, it.labelAr)) }
            }
            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                teachers.forEach { add(MadarChipOption(it.id, "${it.subjectName} • ${it.teacherName}")) }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "st_ann_cats") {
                    MadarFilterChips(
                        options = catOptions,
                        selected = uiState.announcementCategoryFilter,
                        onSelect = { onSelectFilters(it, uiState.announcementTeacherFilterId) },
                        tagPrefix = "st_ann_cat",
                    )
                }
                item(key = "st_ann_teachers") {
                    MadarFilterChips(
                        options = teacherOptions,
                        selected = uiState.announcementTeacherFilterId,
                        onSelect = { onSelectFilters(uiState.announcementCategoryFilter, it) },
                        tagPrefix = "st_ann_teacher",
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد إعلانات مطابقة",
                            description = "ستظهر هنا الإعلانات الموجهة لك من مدرسيك.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { ann ->
                        val tone = when (ann.category) {
                            AnnouncementCategory.IMPORTANT -> MadarBadgeTone.DANGER
                            AnnouncementCategory.EXAMS -> MadarBadgeTone.WARNING
                            AnnouncementCategory.SCHEDULE -> MadarBadgeTone.INFO
                            AnnouncementCategory.HOMEWORK -> MadarBadgeTone.NAVY
                            AnnouncementCategory.GENERAL -> MadarBadgeTone.NEUTRAL
                        }
                        val strip = when (ann.category) {
                            AnnouncementCategory.IMPORTANT -> MaterialTheme.colorScheme.error
                            AnnouncementCategory.EXAMS -> MaterialTheme.colorScheme.tertiary
                            AnnouncementCategory.SCHEDULE -> MaterialTheme.colorScheme.primary
                            AnnouncementCategory.HOMEWORK -> MaterialTheme.colorScheme.secondary
                            AnnouncementCategory.GENERAL -> null
                        }
                        MadarCard(accentStripColor = strip) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MadarBadge(text = ann.category.labelAr, tone = tone, showDot = ann.category == AnnouncementCategory.IMPORTANT)
                                Text(ann.publishedAtLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(ann.title, style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
                            Spacer(Modifier.height(4.dp))
                            Text("${ann.teacherName} • ${ann.subjectName} • ${ann.targetGroup}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = ext.hairline)
                            Spacer(Modifier.height(8.dp))
                            Text(ann.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (ann.attachments.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = ext.linenSurface,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                                        Text(ann.attachments.joinToString("، "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
fun StudentNotificationsScreen(
    uiState: StudentDashboardUiState,
    onSelectFilters: (type: NotificationType?, teacherId: String?, onlyUnread: Boolean) -> Unit,
    onNotificationClick: (NotificationItem) -> Unit,
    onArchiveNotification: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedActivity by remember { mutableStateOf<ActivityEvent?>(null) }

    Scaffold(
        modifier = modifier.testTag("student_notifications_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "إشعاراتي",
                subtitle = if (uiState.unreadNotificationsCount > 0) {
                    "${uiState.unreadNotificationsCount} إشعارات غير مقروءة"
                } else "كل الإشعارات مقروءة",
                actions = {
                    Surface(
                        color = ext.linenSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.hairline),
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("student_notifications_settings_btn"),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "إعدادات إشعاراتي", tint = ext.navyHeading)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondary,
                        activeContentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier.testTag("st_notif_tab_alerts"),
                ) {
                    Text(
                        text = "التنبيهات",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondary,
                        activeContentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier.testTag("st_notif_tab_activity"),
                ) {
                    Text(
                        text = "المستوى والنشاط",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (selectedTab == 0) {
                MadarScreenStateView(
                    state = uiState.notifications,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                ) { itemsList ->
                    val visible = itemsList.filter { n ->
                        !n.isArchived &&
                            n.type != NotificationType.PAYMENT &&
                            (!uiState.notificationOnlyUnread || !n.isRead) &&
                            (uiState.notificationTypeFilter == null || n.type == uiState.notificationTypeFilter) &&
                            (uiState.notificationTeacherFilterId == null || n.teacherId == uiState.notificationTeacherFilterId)
                    }
                    val readOptions = listOf(
                        MadarChipOption(false, "الكل"),
                        MadarChipOption(true, "غير المقروءة", badgeCount = uiState.unreadNotificationsCount),
                    )
                    val teacherOptions = buildList {
                        add(MadarChipOption<String?>(null, "كل المدرسين"))
                        teachers.forEach { add(MadarChipOption(it.id, "${it.subjectName} • ${it.teacherName}")) }
                    }
                    val typeOptions = buildList {
                        add(MadarChipOption<NotificationType?>(null, "كل الأنواع"))
                        NotificationType.entries
                            .filter { it != NotificationType.PAYMENT }
                            .forEach { add(MadarChipOption(it, it.labelAr)) }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "st_notif_banner") {
                            MadarEditorialBand(
                                containerColor = if (uiState.unreadNotificationsCount > 0) ext.mintContainer else ext.linenSurface,
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "تنبيهات حساب الطالب",
                                            style = MadarEditorialText.editorialIndex,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (uiState.unreadNotificationsCount > 0) {
                                                "لديك ${uiState.unreadNotificationsCount} تنبيهات جديدة"
                                            } else {
                                                "جميع تنبيهاتك مقروءة"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ext.navyHeading,
                                        )
                                    }
                                    Text(
                                        text = "${uiState.unreadNotificationsCount}",
                                        style = MadarEditorialText.kpiHeroNumber,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                        item(key = "st_notif_read") {
                            MadarFilterChips(
                                options = readOptions,
                                selected = uiState.notificationOnlyUnread,
                                onSelect = {
                                    onSelectFilters(uiState.notificationTypeFilter, uiState.notificationTeacherFilterId, it)
                                },
                                tagPrefix = "st_notif_read",
                            )
                        }
                        item(key = "st_notif_teacher") {
                            MadarFilterChips(
                                options = teacherOptions,
                                selected = uiState.notificationTeacherFilterId,
                                onSelect = {
                                    onSelectFilters(uiState.notificationTypeFilter, it, uiState.notificationOnlyUnread)
                                },
                                tagPrefix = "st_notif_teacher",
                            )
                        }
                        item(key = "st_notif_type") {
                            MadarFilterChips(
                                options = typeOptions,
                                selected = uiState.notificationTypeFilter,
                                onSelect = {
                                    onSelectFilters(it, uiState.notificationTeacherFilterId, uiState.notificationOnlyUnread)
                                },
                                tagPrefix = "st_notif_type",
                            )
                        }

                        if (visible.isEmpty()) {
                            item {
                                MadarEmptyState(
                                    title = "لا توجد إشعارات مطابقة",
                                    description = "ستظهر هنا تنبيهات الحصص والواجبات والاختبارات الخاصة بك فقط.",
                                )
                            }
                        } else {
                            items(visible, key = { it.id }) { notif ->
                                MadarNotificationItem(
                                    notification = notif,
                                    onClick = { onNotificationClick(notif) },
                                    onArchive = { onArchiveNotification(notif.id) },
                                )
                            }
                        }
                    }
                }
            } else {
                val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
                val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
                val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
                val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
                val totalHw = homeworkList.size

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("student_notifications_activity_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "student_progress_overview") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MadarSectionHeader(
                                title = "إنجازك الدراسي",
                                subtitle = "ملخص من سجلاتك المرصودة فعليًا",
                            )
                            MadarCard(modifier = Modifier.testTag("student_academic_overview")) {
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

                    item(key = "student_recent_activity") {
                        Column(
                            modifier = Modifier.testTag("student_recent_activity_section"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MadarSectionHeader(
                                title = "آخر التحديثات",
                                showRule = true,
                            )
                            MadarScreenStateView(
                                state = uiState.recentActivities,
                                onRetry = onRetry,
                            ) { events ->
                                if (events.isEmpty()) {
                                    MadarEmptyState(
                                        title = "لا توجد تحديثات جديدة",
                                        description = "ستظهر هنا تحديثات الواجبات والحصص والاختبارات الخاصة بك.",
                                        showIllustration = false,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        events.forEach { event ->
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
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    MadarTextButton(
                                                        text = "عرض",
                                                        onClick = { selectedActivity = event },
                                                        tag = "student_activity_${event.id}",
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

    selectedActivity?.let { ev ->
        MadarInfoDialog(
            title = ev.title,
            message = "${ev.eventTypeLabel}\n${ev.teacherName}\n${ev.timestampLabel}",
            onDismiss = { selectedActivity = null },
        )
    }
}

@Composable
fun StudentNotificationSettingsScreen(
    uiState: StudentDashboardUiState,
    onToggleAll: (Boolean) -> Unit,
    onToggleTeacher: (String, Boolean) -> Unit,
    onToggleType: (NotificationType) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    val settings = uiState.notificationSettings

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "إعدادات إشعاراتي",
                subtitle = "تخصيص تنبيهات مدرسيك فقط",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_notification_settings_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "st_notif_all") {
                MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تفعيل تنبيهات الطالب", style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
                            Text("استقبال تنبيهات الواجبات والحصص والاختبارات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.allEnabled,
                            onCheckedChange = onToggleAll,
                            modifier = Modifier.testTag("student_switch_all_notifications"),
                        )
                    }
                }
            }

            if (teachers.isNotEmpty()) {
                item(key = "st_notif_teachers_hdr") {
                    MadarSectionHeader(title = "تنبيهات كل مدرس", showRule = true)
                }
                items(teachers, key = { "st_set_t_${it.id}" }) { teacher ->
                    val enabled = settings.perTeacherEnabled[teacher.id] ?: true
                    MadarCard(accentStripColor = ext.teacherAccentAt(teacher.accentIndex)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.teacherName, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text("${teacher.subjectName} • ${teacher.groupName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = enabled && settings.allEnabled,
                                onCheckedChange = { onToggleTeacher(teacher.id, it) },
                            )
                        }
                    }
                }
            }

            item(key = "st_notif_types_hdr") {
                MadarSectionHeader(title = "أنواع التنبيهات المتاحة للطالب", showRule = true)
            }
            item(key = "st_notif_types_group") {
                val allowedTypes = NotificationType.entries.filter { it != NotificationType.PAYMENT }
                MadarCard {
                    allowedTypes.forEachIndexed { idx, type ->
                        val checked = type in settings.enabledTypes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(type.labelAr, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                            Checkbox(checked = checked, onCheckedChange = { onToggleType(type) })
                        }
                        if (idx < allowedTypes.lastIndex) {
                            HorizontalDivider(color = ext.hairline)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentMessagingListScreen(
    uiState: StudentDashboardUiState,
    onOpenThread: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onOpenTeachers: () -> Unit = {},
    onOpenAnnouncements: () -> Unit = {},
    onOpenChatGroups: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRetry()
        while (true) {
            delay(30_000)
            onRetry()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "التواصل مع معلميك",
                subtitle = "قنوات مستقلة لكل معلم مرتبط بك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_messaging_list_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.messageThreads,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) { threads ->
            val visibleThreads = threads.filter { thread ->
                search.isBlank() ||
                    thread.teacherName.contains(search, ignoreCase = true) ||
                    thread.subjectName.contains(search, ignoreCase = true) ||
                    thread.lastMessagePreview.contains(search, ignoreCase = true)
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "student_communication_shortcuts") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = onOpenTeachers,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "مدرسوني والمواد",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            )
                        }
                        Surface(
                            onClick = onOpenAnnouncements,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "إعلانات المدرسين",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
                item(key = "student_chat_groups_shortcut") {
                    Surface(
                        onClick = onOpenChatGroups,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("student_chat_groups_shortcut"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Column(Modifier.weight(1f)) {
                                Text("مجموعات مدار", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text("المحادثات والرسائل المشتركة مع زملائك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Text("فتح", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
                item(key = "student_chat_search") {
                    MadarSearchBar(
                        query = search,
                        onQueryChange = { search = it },
                        placeholder = "ابحث باسم المعلم أو المادة أو الرسالة...",
                        tag = "student_chat_search",
                    )
                }
                if (threads.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "قنوات التواصل جاهزة تلقائيًا",
                            description = "ستظهر هنا قنوات مدرسيك فور ربطهم بحسابك، حتى قبل إرسال أول رسالة.",
                        )
                    }
                } else if (visibleThreads.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد نتائج مطابقة",
                            description = "جرّب تغيير كلمات البحث.",
                            showIllustration = false,
                        )
                    }
                } else {
                    items(visibleThreads, key = { it.id }) { thread ->
                        MadarCard(
                            onClick = { onOpenThread(thread.id) },
                            accentStripColor = ext.teacherAccentAt(thread.accentIndex),
                            modifier = Modifier.testTag("student_thread_card_${thread.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MadarAvatar(name = thread.teacherName, accentIndex = thread.accentIndex, size = 48.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = thread.teacherName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.navyHeading,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = thread.lastTimestampLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        MadarBadge(text = thread.subjectName, tone = MadarBadgeTone.NAVY)
                                        MadarBadge(
                                            text = if (!thread.isMessagingBackendEnabled) "قيد التفعيل" else if (thread.isThreadOpen) "مفتوحة" else "مغلقة",
                                            tone = if (thread.isMessagingBackendEnabled && thread.isThreadOpen) MadarBadgeTone.POSITIVE else MadarBadgeTone.WARNING,
                                        )
                                        if (!thread.allowStudentParticipation) {
                                            MadarBadge(
                                                text = "بانتظار موافقة ولي الأمر",
                                                tone = MadarBadgeTone.WARNING,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        if (!thread.allowStudentParticipation) {
                                            "قناة التواصل جاهزة • بانتظار موافقة ولي الأمر"
                                        } else {
                                            thread.lastMessagePreview.ifBlank { "ابدأ المحادثة مع المعلم" }
                                        },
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
            }
        }
    }
}

@Composable
fun StudentMessageThreadScreen(
    threadId: String,
    uiState: StudentDashboardUiState,
    onAttemptSend: (String, MessageAttachment?) -> Unit,
    onRefreshThread: (String) -> Unit,
    onAttachmentSelected: (MessageAttachment?) -> Unit,
    onOpenAttachment: (String) -> Unit,
    onResolveAttachmentUrl: suspend (String) -> String? = { null },
    onClearAttachmentUrl: () -> Unit,
    onDismissBlockedNotice: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onReportThread: () -> Unit = {},
    onBlockThread: () -> Unit = {},
    onStartRealtime: (String) -> Unit,
    onStopRealtime: (String) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = { onRefreshThread(threadId) },
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val threads = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
    val thread = threads.firstOrNull { it.id == threadId }
    var draft by remember(threadId) { mutableStateOf("") }
    var pendingDraft by remember { mutableStateOf<String?>(null) }
    var messageCountAtSubmit by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val messages = thread?.messages.orEmpty()
    val messageCount = messages.size
    var reactionTargetId by remember(threadId) { mutableStateOf<String?>(null) }
    var reactionTargetBounds by remember(threadId) { mutableStateOf<Rect?>(null) }
    val reactionTargetMessage = remember(messages, reactionTargetId) {
        reactionTargetId?.let { id -> messages.firstOrNull { it.id == id } }
    }

    val groupedItems = remember(messages) {
        buildStudentThreadItems(messages)
    }

    LaunchedEffect(messageCount, thread?.messages?.lastOrNull()?.id, pendingDraft) {
        val pending = pendingDraft ?: return@LaunchedEffect
        val delivered = thread?.messages
            ?.drop(messageCountAtSubmit)
            ?.any { it.senderIsParent && it.text == pending && !it.id.startsWith("local-") } == true
        if (delivered) {
            if (draft.trim() == pending) draft = ""
            pendingDraft = null
        }
    }

    LaunchedEffect(uiState.isSendingMessage, uiState.messagingBlockedNotice) {
        if (!uiState.isSendingMessage &&
            uiState.messagingBlockedNotice?.startsWith("تم حفظ الرسالة") == true
        ) {
            if (draft.trim() == pendingDraft) draft = ""
            pendingDraft = null
        }
    }

    // Count only the notices that are rendered for this student's consent state.
    val noticeCount =
        (if (thread?.allowStudentParticipation == true) 1 else 0) +
        (if (thread?.allowStudentParticipation == false) 1 else 0) +
        (if (thread?.isMessagingBackendEnabled == false) 1 else 0) +
        (if (thread?.isThreadOpen == false) 1 else 0)
    val lastItemIndex = if (groupedItems.isNotEmpty()) groupedItems.size + noticeCount - 1 else -1
    KeepChatScrolledToBottom(
        listState = listState,
        threadId = threadId,
        lastItemIndex = lastItemIndex,
    )

    LaunchedEffect(threadId) {
        onRefreshThread(threadId)
        while (true) {
            delay(30_000)
            onRefreshThread(threadId)
        }
    }
    LaunchedEffect(threadId, thread?.allowStudentParticipation) {
        if (thread?.allowStudentParticipation == true) {
            onStartRealtime(threadId)
        } else {
            onStopRealtime(threadId)
        }
    }
    DisposableEffect(threadId) {
        onDispose { onStopRealtime(threadId) }
    }
    val context = LocalContext.current
    val recorder = remember(context) { MadarVoiceRecorder(context) }
    var isRecording by remember(threadId) { mutableStateOf(false) }
    val recordPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching { recorder.start(); isRecording = true }
                .onFailure { Toast.makeText(context, "تعذر بدء التسجيل الصوتي.", Toast.LENGTH_SHORT).show() }
        } else {
            Toast.makeText(context, "اسمح باستخدام الميكروفون لتسجيل رسالة صوتية.", Toast.LENGTH_SHORT).show()
        }
    }
    val toggleVoiceRecording: () -> Unit = {
        if (isRecording) {
            val voice = recorder.stop()
            isRecording = false
            if (voice != null) onAttachmentSelected(voice)
            else Toast.makeText(context, "التسجيل قصير جدًا أو تعذر حفظه.", Toast.LENGTH_SHORT).show()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            runCatching { recorder.start(); isRecording = true }
                .onFailure { Toast.makeText(context, "تعذر بدء التسجيل الصوتي.", Toast.LENGTH_SHORT).show() }
        } else {
            recordPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(recorder) {
        onDispose { recorder.cancel() }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val attachment = runCatching { loadMessageAttachment(context, uri) }.getOrNull()
        if (attachment != null) onAttachmentSelected(attachment)
    }

    LaunchedEffect(uiState.attachmentUrlToOpen) {
        uiState.attachmentUrlToOpen?.let { url ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            onClearAttachmentUrl()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                MadarChatTopBar(
                    title = thread?.teacherName ?: "قناة المعلم",
                    subtitle = thread?.subjectName ?: "تواصل دراسي مباشر",
                    accentIndex = thread?.accentIndex ?: 0,
                    isBackendEnabled = thread?.isMessagingBackendEnabled == true,
                    isThreadOpen = thread?.isThreadOpen == true,
                    onBack = onBack,
                )
            },
            bottomBar = {
                MadarChatComposer(
                    draft = draft,
                    onDraftChange = { draft = it },
                    attachmentName = uiState.selectedMessageAttachment?.fileName,
                    attachmentSizeLabel = uiState.selectedMessageAttachment?.let { "${(it.byteSize + 1023) / 1024} ك.ب" },
                    onPickAttachment = {
                        picker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf", "audio/*", "video/mp4", "video/webm"))
                    },
                    onClearAttachment = { onAttachmentSelected(null) },
                    onSend = {
                        val messageText = draft.trim().ifBlank {
                            if (uiState.selectedMessageAttachment?.isAudio == true) "رسالة صوتية" else "مرفق"
                        }
                        if (draft.isNotBlank() || uiState.selectedMessageAttachment != null) {
                            pendingDraft = messageText
                            messageCountAtSubmit = messageCount
                            onAttemptSend(messageText, uiState.selectedMessageAttachment)
                        }
                    },
                    isThreadWritable = thread?.let {
                        it.allowStudentParticipation && it.isMessagingBackendEnabled && it.isThreadOpen
                    } == true,
                    isSending = uiState.isSendingMessage,
                    placeholder = when {
                        thread == null && uiState.messageThreads is ScreenUiState.Loading -> "جارٍ تحميل المحادثة..."
                        thread == null -> "المحادثة غير متاحة حاليًا"
                        !thread.allowStudentParticipation -> "موافقة ولي الأمر مطلوبة لمشاركة الطالب"
                        !thread.isThreadOpen -> "المحادثة مغلقة"
                        thread.isMessagingBackendEnabled -> "اكتب رسالتك للمعلم..."
                        else -> "الإرسال يتطلب تفعيل الخدمة..."
                    },
                    inputTag = "student_message_draft_input",
                    attachmentTag = "student_message_attachment_btn",
                    sendTag = "student_message_send_btn",
                    onRecordVoice = toggleVoiceRecording,
                    isRecording = isRecording,
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("student_message_thread_screen"),
        ) { padding ->
            if (thread == null) {
                if (uiState.messageThreads is ScreenUiState.Success) {
                    MadarEmptyState(
                        title = "المحادثة غير مفعلة بعد",
                        description = "ستظهر رسائل هذا المعلم فور تفعيل خدمة التواصل من الخادم.",
                        actionLabel = "إعادة المحاولة",
                        onActionClick = onRetry,
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    MadarScreenStateView(
                        state = uiState.messageThreads,
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {}
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .testTag("chat_messages_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (thread.allowStudentParticipation) {
                        item(key = "student_thread_safety_actions") {
                            MadarChatSafetyActions(
                                onReportThread = onReportThread,
                                onBlockThread = onBlockThread,
                            )
                        }
                    }
                    if (!thread.allowStudentParticipation) {
                        item(key = "student_pending_guardian_consent") {
                            MadarEditorialBand(
                                containerColor = ext.amberContainer,
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                            ) {
                                MadarBadge(text = "بانتظار موافقة ولي الأمر", tone = MadarBadgeTone.WARNING)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "تم إنشاء قناة التواصل تلقائيًا مع هذا المعلم، ولم يتم إرسال أي رسالة. بعد موافقة ولي الأمر من حسابه ستتمكن من قراءة الرسائل وإرسالها.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.onAmberContainer,
                                )
                            }
                        }
                    }
                    if (!thread.isMessagingBackendEnabled) {
                        item(key = "student_chat_service_notice") {
                            MadarEditorialBand(
                                containerColor = ext.infoContainer,
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                            ) {
                                MadarBadge(text = "الخدمة قيد التفعيل", tone = MadarBadgeTone.WARNING)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "سيظهر الإرسال هنا بعد تفعيل خدمة المراسلة من الخادم. لا يتم حفظ رسائل تجريبية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (!thread.isThreadOpen) {
                        item(key = "student_closed_thread_notice") {
                            MadarEditorialBand(
                                containerColor = ext.amberContainer,
                                shape = MadarThemeTokens.shapes.hairlineBlock,
                            ) {
                                MadarBadge(text = "المحادثة مغلقة", tone = MadarBadgeTone.WARNING)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "يمكنك قراءة الرسائل السابقة، لكن لا يمكن إرسال رسالة جديدة في هذه المحادثة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.onAmberContainer,
                                )
                            }
                        }
                    }

                    if (messageCount == 0) {
                        item(key = "student_empty_message_thread") {
                            MadarEditorialBand(
                                containerColor = ext.infoContainer,
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Madar3DIcon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        size = 42.dp,
                                        tone = MadarBadgeTone.INFO,
                                        contentDescription = "بداية المحادثة",
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (thread.allowStudentParticipation) "ابدأ تواصلك مع المعلم" else "تم تجهيز قناة التواصل",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.navyHeading,
                                        )
                                        Text(
                                            if (thread.allowStudentParticipation) {
                                                "أرسل سؤالك أو استفسارك من حقل الكتابة بالأسفل."
                                            } else {
                                                "لم يتم إرسال أي رسالة. بعد موافقة ولي الأمر ستتمكن من قراءة الرسائل وإرسالها."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(groupedItems, key = { it.key }) { item ->
                            when (item) {
                                is StudentThreadListItem.DateHeader -> {
                                    MadarChatDateHeader(label = item.label)
                                }
                                is StudentThreadListItem.Message -> {
                                    MadarChatMessageBubble(
                                        message = item.message,
                                        ownBubbleColor = MaterialTheme.colorScheme.secondary,
                                        ownContentColor = MaterialTheme.colorScheme.onSecondary,
                                        isFirstInGroup = item.isFirstInGroup,
                                        onOpenAttachment = onOpenAttachment,
                                        onResolveAttachmentUrl = onResolveAttachmentUrl,
                                        onLongPressMessage = { msg, bounds ->
                                            reactionTargetId = msg.id
                                            reactionTargetBounds = bounds
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MadarChatReactionOverlay(
            targetMessage = reactionTargetMessage,
            targetBoundsInRoot = reactionTargetBounds,
            onSelectReaction = onToggleReaction,
            onDismiss = {
                reactionTargetId = null
                reactionTargetBounds = null
            },
        )
    }

    uiState.messagingBlockedNotice?.let { notice ->
        MadarInfoDialog(
            title = "المراسلة غير مفعلة بعد",
            message = notice,
            onDismiss = onDismissBlockedNotice,
        )
    }
}

private sealed interface StudentThreadListItem {
    val key: String

    data class DateHeader(
        override val key: String,
        val label: String,
    ) : StudentThreadListItem

    data class Message(
        val message: ChatMessage,
        val isFirstInGroup: Boolean,
    ) : StudentThreadListItem {
        override val key: String = "msg_${message.id}"
    }
}

private fun buildStudentThreadItems(messages: List<ChatMessage>): List<StudentThreadListItem> {
    if (messages.isEmpty()) return emptyList()
    val result = ArrayList<StudentThreadListItem>(messages.size + 4)
    var previous: ChatMessage? = null
    for (msg in messages) {
        val currentDay = MadarChatTimeFormatter.localDayKey(msg.createdAtMillis)
        val previousDay = previous?.let { MadarChatTimeFormatter.localDayKey(it.createdAtMillis) } ?: -1
        val showHeader = msg.createdAtMillis > 0L && (previous == null || previousDay != currentDay)
        if (showHeader) {
            val label = MadarChatTimeFormatter.formatDateSeparatorLabel(msg.createdAtMillis)
            if (label.isNotBlank()) {
                result += StudentThreadListItem.DateHeader(
                    key = "date_${currentDay}_${msg.id}",
                    label = label,
                )
            }
        }
        val isFirstInGroup = showHeader || !MadarChatTimeFormatter.isGroupedWithPrevious(previous, msg)
        result += StudentThreadListItem.Message(message = msg, isFirstInGroup = isFirstInGroup)
        previous = msg
    }
    return result
}
