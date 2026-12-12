package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarNotificationItem
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AnnouncementCategory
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
        MadarScreenStateView(
            state = uiState.notifications,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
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

@Composable
fun StudentMessagingListScreen(
    uiState: StudentDashboardUiState,
    onOpenThread: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors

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
                .padding(padding),
        ) { threads ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (threads.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد محادثات",
                            description = "ستظهر هنا قنوات التواصل الخاصة بمعلميك.",
                        )
                    }
                } else {
                    items(threads, key = { it.id }) { thread ->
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
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(thread.teacherName, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                        Text(thread.lastTimestampLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    MadarBadge(text = thread.subjectName, tone = MadarBadgeTone.NAVY)
                                    Spacer(Modifier.height(4.dp))
                                    Text(thread.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    onClearAttachmentUrl: () -> Unit,
    onDismissBlockedNotice: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val threads = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
    val thread = threads.firstOrNull { it.id == threadId }
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(threadId) {
        onRefreshThread(threadId)
        while (true) {
            delay(5_000)
            onRefreshThread(threadId)
        }
    }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "attachment"
        val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        onAttachmentSelected(bytes?.let { MessageAttachment(name, mime, it.size, it) })
    }

    LaunchedEffect(uiState.attachmentUrlToOpen) {
        uiState.attachmentUrlToOpen?.let { url ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            onClearAttachmentUrl()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = thread?.teacherName ?: "قناة المعلم",
                subtitle = thread?.subjectName,
                showBack = true,
                onBackClick = onBack,
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairline),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    uiState.selectedMessageAttachment?.let { attachment ->
                        Text(
                            text = "مرفق: ${attachment.fileName} (${attachment.byteSize / 1024} ك.ب)",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    IconButton(
                        onClick = { picker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf")) },
                        enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true && thread.isThreadOpen,
                        modifier = Modifier.testTag("student_message_attachment_btn"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "إرفاق ملف")
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_message_draft_input"),
                        placeholder = {
                            Text(
                                if (thread?.isThreadOpen == false) "المحادثة مغلقة" else if (thread?.isMessagingBackendEnabled == true) "اكتب رسالتك للمعلم..."
                                else "الإرسال يتطلب تفعيل الخلفية...",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = ext.hairlineStrong,
                        ),
                        singleLine = true,
                        enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val text = draft
                                if (thread?.isMessagingBackendEnabled == true && thread.isThreadOpen && text.isNotBlank() && !uiState.isSendingMessage) {
                                    draft = ""
                                }
                                onAttemptSend(text, uiState.selectedMessageAttachment)
                            },
                            enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true,
                            modifier = Modifier.testTag("student_message_send_btn"),
                        ) {
                            if (uiState.isSendingMessage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.onSecondary)
                            }
                        }
                    }
                }
            }
            }
        },
        modifier = Modifier.testTag("student_message_thread_screen"),
    ) { padding ->
        if (thread == null) {
            MadarEmptyState(
                title = "المحادثة غير مفعلة بعد",
                description = "ستظهر رسائل هذا المعلم فور تفعيل خدمة التواصل من الخادم.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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

                items(thread.messages, key = { it.id }) { msg ->
                    val bubbleShape = if (msg.senderIsParent) {
                        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                    } else {
                        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.senderIsParent) Alignment.Start else Alignment.End,
                    ) {
                        Surface(
                            color = if (msg.senderIsParent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                            shape = bubbleShape,
                            border = if (msg.senderIsParent) null else BorderStroke(1.dp, ext.hairline),
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (msg.senderIsParent) "أنت" else when (msg.senderRole) {
                                        "PARENT" -> "ولي الأمر"
                                        "STUDENT" -> "الطالب"
                                        else -> "المدرس"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(6.dp))
                                if (msg.attachmentName != null) {
                                    Text(
                                        text = msg.attachmentName,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = if (msg.attachmentPath != null) Modifier.clickable { onOpenAttachment(msg.attachmentPath) } else Modifier,
                                    )
                                }
                                Text(
                                    text = msg.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.messagingBlockedNotice?.let { notice ->
        MadarInfoDialog(
            title = "المراسلة غير مفعلة بعد",
            message = notice,
            onDismiss = onDismissBlockedNotice,
        )
    }
}
