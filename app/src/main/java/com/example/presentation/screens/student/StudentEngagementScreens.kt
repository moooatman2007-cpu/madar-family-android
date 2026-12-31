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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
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
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarSizes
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
import com.example.presentation.screens.notifications.formatNotificationTimestampPresentation
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicEmptyPlanet
import com.example.presentation.screens.student.cosmic.CosmicFilterChip
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentAnnouncementsScreen(
    uiState: StudentDashboardUiState,
    onSelectFilters: (AnnouncementCategory?, String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.testTag("student_announcements_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "الإعلانات والتنبيهات",
                    subtitle = "معلميك ومجموعاتك فقط",
                    showBack = true,
                    onBackClick = onBack,
                )

                CosmicScreenStateView(
                    state = uiState.announcements,
                    onRetry = onRetry,
                    emptyTitle = "لا توجد إعلانات",
                    emptySubtitle = "ستظهر إعلانات معلميك هنا",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) { itemsList ->
                    val filtered = itemsList.filter { ann ->
                        val catOk = uiState.announcementCategoryFilter == null || ann.category == uiState.announcementCategoryFilter
                        val teacherOk = uiState.announcementTeacherFilterId == null || ann.teacherId == uiState.announcementTeacherFilterId
                        catOk && teacherOk
                    }

                    if (itemsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = MadarSizes.bottomBarClearance),
                            contentAlignment = Alignment.Center,
                        ) {
                            CosmicEmptyPlanet(
                                title = "لا توجد إعلانات",
                                subtitle = "ستظهر إعلانات معلميك هنا",
                                accentGlow = CosmicPalette.Cyan,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = MadarSizes.bottomBarClearance + 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "st_ann_cats") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item(key = "st_ann_cat_all") {
                                        CosmicFilterChip(
                                            label = "كل الإعلانات",
                                            selected = uiState.announcementCategoryFilter == null,
                                            onClick = { onSelectFilters(null, uiState.announcementTeacherFilterId) },
                                            testTag = "st_ann_cat_كل الإعلانات",
                                        )
                                    }
                                    items(AnnouncementCategory.entries, key = { "ann_cat_${it.name}" }) { cat ->
                                        CosmicFilterChip(
                                            label = cat.labelAr,
                                            selected = uiState.announcementCategoryFilter == cat,
                                            onClick = { onSelectFilters(cat, uiState.announcementTeacherFilterId) },
                                            testTag = "st_ann_cat_${cat.labelAr}",
                                        )
                                    }
                                }
                            }
                            if (teachers.size > 1) {
                                item(key = "st_ann_teachers") {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        item(key = "st_ann_teacher_all") {
                                            CosmicFilterChip(
                                                label = "كل المدرسين",
                                                selected = uiState.announcementTeacherFilterId == null,
                                                onClick = { onSelectFilters(uiState.announcementCategoryFilter, null) },
                                                testTag = "st_ann_teacher_كل المدرسين",
                                            )
                                        }
                                        items(teachers, key = { "ann_t_${it.id}" }) { teacher ->
                                            val label = "${teacher.subjectName} • ${teacher.teacherName}"
                                            CosmicFilterChip(
                                                label = label,
                                                selected = uiState.announcementTeacherFilterId == teacher.id,
                                                onClick = { onSelectFilters(uiState.announcementCategoryFilter, teacher.id) },
                                                testTag = "st_ann_teacher_$label",
                                            )
                                        }
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "st_ann_filtered_empty") {
                                    CosmicEmptyPlanet(
                                        title = "لا توجد إعلانات",
                                        subtitle = "ستظهر إعلانات معلميك هنا",
                                        accentGlow = CosmicPalette.Cyan,
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { ann ->
                                    val accent = when (ann.category) {
                                        AnnouncementCategory.IMPORTANT -> CosmicPalette.Pink
                                        AnnouncementCategory.EXAMS -> CosmicPalette.Gold
                                        AnnouncementCategory.SCHEDULE -> CosmicPalette.Cyan
                                        AnnouncementCategory.HOMEWORK -> CosmicPalette.Lime
                                        AnnouncementCategory.GENERAL -> CosmicPalette.TextSecondary
                                    }
                                    CosmicCard(
                                        borderColor = accent.copy(alpha = 0.45f),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CosmicBadge(
                                                text = ann.category.labelAr,
                                                accentColor = accent,
                                            )
                                            Text(
                                                text = com.example.core.util.MadarDateTimeFormatter.formatDate(ann.publishedAtLabel),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CosmicPalette.TextSecondary,
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = ann.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${ann.teacherName} • ${ann.subjectName} • ${ann.targetGroup}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CosmicPalette.Cyan,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = CosmicPalette.BorderSubtle)
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = ann.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                        if (ann.attachments.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            Surface(
                                                color = CosmicPalette.SurfaceMuted,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, CosmicPalette.BorderSubtle),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.AttachFile,
                                                        contentDescription = null,
                                                        tint = CosmicPalette.Lime,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        ann.attachments.joinToString("، "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CosmicPalette.TextPrimary,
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
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedActivity by remember { mutableStateOf<ActivityEvent?>(null) }
    val hasActiveFilter = uiState.notificationOnlyUnread ||
        uiState.notificationTypeFilter != null ||
        uiState.notificationTeacherFilterId != null

    StudentCosmicTheme {
        CosmicBackground(
            modifier = modifier.testTag("student_notifications_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = if (selectedTab == 0) "إشعاراتي" else "المستوى والنشاط",
                    subtitle = if (selectedTab == 0) {
                        formatUnreadNotificationsArabic(uiState.unreadNotificationsCount)
                    } else {
                        "ملخص سجلاتك المرصودة"
                    },
                    showBack = false,
                )

                if (selectedTab == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(999.dp),
                            color = CosmicPalette.Surface,
                            border = BorderStroke(1.dp, CosmicPalette.Border),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("student_notifications_settings_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "إعدادات إشعاراتي",
                                    tint = CosmicPalette.TextPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "إعدادات الإشعارات",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = CosmicPalette.TextPrimary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                StudentNotificationSegmentedTabs(
                    selectedTab = selectedTab,
                    unreadCount = uiState.unreadNotificationsCount,
                    onSelectTab = { selectedTab = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )

                if (selectedTab == 0) {
                    CosmicScreenStateView(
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

                        Column(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 8.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item(key = "st_notif_read_all") {
                                    val isAllSelected = !uiState.notificationOnlyUnread && uiState.notificationTypeFilter == null
                                    StudentNotifPillChip(
                                        label = "الكل",
                                        selected = isAllSelected,
                                        tag = "st_notif_read_الكل",
                                        onClick = { onSelectFilters(null, uiState.notificationTeacherFilterId, false) },
                                    )
                                }
                                item(key = "st_notif_read_unread") {
                                    val unreadLabel = if (uiState.unreadNotificationsCount > 0) {
                                        "غير المقروءة (${uiState.unreadNotificationsCount})"
                                    } else {
                                        "غير المقروءة"
                                    }
                                    StudentNotifPillChip(
                                        label = unreadLabel,
                                        selected = uiState.notificationOnlyUnread,
                                        tag = "st_notif_read_غير المقروءة",
                                        onClick = {
                                            onSelectFilters(
                                                uiState.notificationTypeFilter,
                                                uiState.notificationTeacherFilterId,
                                                !uiState.notificationOnlyUnread,
                                            )
                                        },
                                    )
                                }
                                items(
                                    items = NotificationType.entries.filter { it != NotificationType.PAYMENT },
                                    key = { "type_${it.name}" },
                                ) { type ->
                                    val isSelected = uiState.notificationTypeFilter == type
                                    StudentNotifPillChip(
                                        label = type.labelAr,
                                        selected = isSelected,
                                        tag = "st_notif_type_${type.labelAr}",
                                        onClick = {
                                            val nextType = if (isSelected) null else type
                                            onSelectFilters(nextType, uiState.notificationTeacherFilterId, uiState.notificationOnlyUnread)
                                        },
                                    )
                                }
                            }

                            if (teachers.size > 1) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item(key = "st_notif_teacher_all") {
                                        StudentNotifPillChip(
                                            label = "كل المدرسين",
                                            selected = uiState.notificationTeacherFilterId == null,
                                            tag = "st_notif_teacher_كل المدرسين",
                                            onClick = { onSelectFilters(uiState.notificationTypeFilter, null, uiState.notificationOnlyUnread) },
                                        )
                                    }
                                    items(teachers, key = { "teacher_${it.id}" }) { teacher ->
                                        val label = "${teacher.subjectName} · ${teacher.teacherName}"
                                        StudentNotifPillChip(
                                            label = label,
                                            selected = uiState.notificationTeacherFilterId == teacher.id,
                                            tag = "st_notif_teacher_$label",
                                            onClick = {
                                                onSelectFilters(uiState.notificationTypeFilter, teacher.id, uiState.notificationOnlyUnread)
                                            },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = CosmicPalette.BorderSubtle)
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = MadarSizes.bottomBarClearance + 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (visible.isEmpty()) {
                                item(key = "st_notif_empty") {
                                    CosmicEmptyPlanet(
                                        title = "لا توجد إشعارات مطابقة",
                                        subtitle = "ستظهر هنا تنبيهات الحصص والواجبات والاختبارات الخاصة بك.",
                                        accentGlow = CosmicPalette.Gold,
                                        actionLabel = if (hasActiveFilter) "عرض كل الإشعارات" else null,
                                        onAction = if (hasActiveFilter) {
                                            { onSelectFilters(null, null, false) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            } else {
                                items(visible, key = { it.id }) { notif ->
                                    CosmicNotificationCard(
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
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = MadarSizes.bottomBarClearance + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "student_progress_overview") {
                            CosmicCard(
                                modifier = Modifier.testTag("student_academic_overview"),
                                borderColor = CosmicPalette.Border,
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                if (totalHw == 0 && gradedCount == 0) {
                                    Text(
                                        text = "لم تُرصد واجبات أو نتائج اختبارات كافية بعد لعرض ملخص التقدم.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                } else {
                                    if (totalHw > 0) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "الواجبات المكتملة",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = CosmicPalette.TextPrimary,
                                            )
                                            Text(
                                                text = "$completedHw من $totalHw",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = CosmicPalette.Lime,
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        LinearProgressIndicator(
                                            progress = { (completedHw.toFloat() / totalHw.toFloat()).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                            color = CosmicPalette.Lime,
                                            trackColor = CosmicPalette.SurfaceElevated,
                                            strokeCap = StrokeCap.Round,
                                        )
                                        Spacer(Modifier.height(14.dp))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (gradedCount > 0) "$gradedCount اختبارات مرصودة" else "بانتظار رصد الاختبارات",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                        if (gradedCount > 0) {
                                            CosmicBadge(
                                                text = "محدّث",
                                                accentColor = CosmicPalette.Cyan,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "student_recent_activity") {
                            Column(
                                modifier = Modifier.testTag("student_recent_activity_section"),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "آخر التحديثات",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = CosmicPalette.Lime,
                                )
                                CosmicScreenStateView(
                                    state = uiState.recentActivities,
                                    onRetry = onRetry,
                                ) { events ->
                                    if (events.isEmpty()) {
                                        CosmicEmptyPlanet(
                                            title = "لا توجد تحديثات جديدة",
                                            subtitle = "ستظهر هنا تحديثات الواجبات والحصص والاختبارات الخاصة بك.",
                                            accentGlow = CosmicPalette.Lime,
                                        )
                                    } else {
                                        CosmicCard(
                                            borderColor = CosmicPalette.Border,
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        ) {
                                            events.forEachIndexed { idx, event ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Text(
                                                            text = event.title,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = CosmicPalette.TextPrimary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "${event.eventTypeLabel} · ${event.teacherName} · ${com.example.core.util.MadarDateTimeFormatter.formatActivityTimestamp(event.timestampLabel)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = CosmicPalette.TextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    Spacer(Modifier.width(8.dp))
                                                    TextButton(
                                                        onClick = { selectedActivity = event },
                                                        modifier = Modifier
                                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                            .testTag("student_activity_${event.id}"),
                                                    ) {
                                                        Text(
                                                            text = "عرض",
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = CosmicPalette.TextPrimary,
                                                        )
                                                    }
                                                }
                                                if (idx < events.lastIndex) {
                                                    HorizontalDivider(color = CosmicPalette.BorderSubtle)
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
            message = "${ev.eventTypeLabel}\n${ev.teacherName}\n${com.example.core.util.MadarDateTimeFormatter.formatActivityTimestamp(ev.timestampLabel)}",
            onDismiss = { selectedActivity = null },
        )
    }
}

@Composable
private fun CosmicNotificationCard(
    notification: NotificationItem,
    onClick: () -> Unit,
    onArchive: () -> Unit,
) {
    val accent = when (notification.type) {
        NotificationType.ABSENCE -> CosmicPalette.Pink
        NotificationType.RESULT,
        NotificationType.NEW_HOMEWORK,
        NotificationType.EXAM,
        -> CosmicPalette.Gold
        NotificationType.ATTENDANCE,
        NotificationType.ANNOUNCEMENT,
        -> CosmicPalette.Cyan
        else -> CosmicPalette.Lime
    }
    val borderColor = if (!notification.isRead) {
        accent.copy(alpha = 0.55f)
    } else {
        CosmicPalette.Border
    }

    CosmicCard(
        onClick = onClick,
        borderColor = borderColor,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = notification.type.labelAr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            IconButton(
                onClick = onArchive,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "أرشفة الإشعار",
                    tint = CosmicPalette.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = notification.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (!notification.isRead) FontWeight.ExtraBold else FontWeight.Bold,
                ),
                color = CosmicPalette.TextPrimary,
            )
            if (notification.body.isNotBlank()) {
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    ),
                    color = CosmicPalette.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val timestamp = formatNotificationTimestampPresentation(notification.timestampLabel)
            if (timestamp != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CosmicPalette.SurfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = timestamp.date,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 15.sp,
                        ),
                        color = CosmicPalette.TextPrimary,
                        textAlign = TextAlign.End,
                    )
                    Text(
                        text = timestamp.time,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                        ),
                        color = CosmicPalette.TextSecondary,
                        textAlign = TextAlign.End,
                    )
                }
            } else {
                Text(
                    text = com.example.core.util.MadarDateTimeFormatter.formatNotificationTimestamp(notification.timestampLabel),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    ),
                    color = CosmicPalette.TextSecondary.copy(alpha = 0.85f),
                )
            }
        }
    }
}

private fun formatUnreadNotificationsArabic(count: Int): String = when {
    count <= 0 -> "كل الإشعارات مقروءة"
    count == 1 -> "إشعار واحد غير مقروء"
    count == 2 -> "إشعاران غير مقروءان"
    count in 3..10 -> "$count إشعارات غير مقروءة"
    count in 11..99 -> "$count إشعاراً غير مقروء"
    else -> "$count إشعار غير مقروء"
}

@Composable
private fun StudentNotificationSegmentedTabs(
    selectedTab: Int,
    unreadCount: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        0 to ("التنبيهات" to "st_notif_tab_alerts"),
        1 to ("المستوى والنشاط" to "st_notif_tab_activity"),
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        tabs.forEach { (index, labelAndTag) ->
            val (label, tag) = labelAndTag
            val isSelected = selectedTab == index
            val text = if (index == 0 && unreadCount > 0) {
                val badge = if (unreadCount > 99) "99+" else "$unreadCount"
                "$label · $badge"
            } else {
                label
            }
            Surface(
                onClick = { onSelectTab(index) },
                shape = RoundedCornerShape(999.dp),
                color = if (isSelected) CosmicPalette.Lime else CosmicPalette.Surface,
                border = if (isSelected) null else BorderStroke(1.dp, CosmicPalette.Border),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(tag),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (isSelected) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentNotifPillChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    CosmicFilterChip(
        label = label,
        selected = selected,
        onClick = onClick,
        testTag = tag,
    )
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

    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    val settings = uiState.notificationSettings

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.testTag("student_notification_settings_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "إعدادات إشعاراتي",
                    subtitle = "تخصيص تنبيهات مدرسيك فقط",
                    showBack = true,
                    onBackClick = onBack,
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 40.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "st_notif_all") {
                        CosmicCard(
                            borderColor = CosmicPalette.Lime.copy(alpha = 0.5f),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "تفعيل تنبيهات الطالب",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        "استقبال تنبيهات الواجبات والحصص والاختبارات",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                                Switch(
                                    checked = settings.allEnabled,
                                    onCheckedChange = onToggleAll,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = CosmicPalette.TextOnBright,
                                        checkedTrackColor = CosmicPalette.Lime,
                                        uncheckedThumbColor = CosmicPalette.TextSecondary,
                                        uncheckedTrackColor = CosmicPalette.SurfaceElevated,
                                        uncheckedBorderColor = CosmicPalette.Border,
                                    ),
                                    modifier = Modifier.testTag("student_switch_all_notifications"),
                                )
                            }
                        }
                    }

                    if (teachers.isNotEmpty()) {
                        item(key = "st_notif_teachers_hdr") {
                            Text(
                                text = "تنبيهات كل مدرس",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = CosmicPalette.Lime,
                            )
                        }
                        items(teachers, key = { "st_set_t_${it.id}" }) { teacher ->
                            val enabled = settings.perTeacherEnabled[teacher.id] ?: true
                            CosmicCard(
                                borderColor = CosmicPalette.Border,
                                contentPadding = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            teacher.teacherName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            "${teacher.subjectName} • ${teacher.groupName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                    Switch(
                                        checked = enabled && settings.allEnabled,
                                        onCheckedChange = { onToggleTeacher(teacher.id, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = CosmicPalette.TextOnBright,
                                            checkedTrackColor = CosmicPalette.Lime,
                                            uncheckedThumbColor = CosmicPalette.TextSecondary,
                                            uncheckedTrackColor = CosmicPalette.SurfaceElevated,
                                            uncheckedBorderColor = CosmicPalette.Border,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "st_notif_types_hdr") {
                        Text(
                            text = "أنواع التنبيهات المتاحة للطالب",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = CosmicPalette.Lime,
                        )
                    }
                    item(key = "st_notif_types_group") {
                        val allowedTypes = NotificationType.entries.filter { it != NotificationType.PAYMENT }
                        CosmicCard(
                            borderColor = CosmicPalette.Border,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            allowedTypes.forEachIndexed { idx, type ->
                                val checked = type in settings.enabledTypes
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { onToggleType(type) }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        type.labelAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleType(type) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = CosmicPalette.Lime,
                                            checkmarkColor = CosmicPalette.TextOnBright,
                                            uncheckedColor = CosmicPalette.Border,
                                        ),
                                    )
                                }
                                if (idx < allowedTypes.lastIndex) {
                                    HorizontalDivider(color = CosmicPalette.BorderSubtle)
                                }
                            }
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
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRetry()
        while (true) {
            delay(30_000)
            onRetry()
        }
    }

    com.example.presentation.screens.student.cosmic.StudentCosmicTheme {
        com.example.presentation.screens.student.cosmic.CosmicBackground(
            modifier = Modifier.testTag("student_messaging_list_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.systemBars)
                    .imePadding(),
            ) {
                com.example.presentation.screens.student.cosmic.CosmicTopBar(
                    title = "التواصل",
                    showBack = true,
                    onBackClick = onBack,
                    actions = {
                        com.example.presentation.screens.student.cosmic.CosmicIconActionButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "تحديث",
                            onClick = onRetry,
                        )
                    },
                )

                com.example.presentation.screens.student.cosmic.CosmicScreenStateView(
                    state = uiState.messageThreads,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { threads ->
                    val visibleThreads = threads.filter { thread ->
                        search.isBlank() ||
                            thread.teacherName.contains(search, ignoreCase = true) ||
                            thread.subjectName.contains(search, ignoreCase = true) ||
                            thread.lastMessagePreview.contains(search, ignoreCase = true)
                    }
                    val topThread = threads.firstOrNull()

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "student_chat_search") {
                            com.example.presentation.screens.student.cosmic.CosmicSearchBar(
                                query = search,
                                onQueryChange = { search = it },
                                placeholder = "ابحث باسم المعلم أو المادة...",
                                testTag = "student_chat_search",
                            )
                        }

                        // Orbital Chat Hub matching Chat_02384b87 with FIXED high-contrast #F4F6FF text
                        item(key = "student_chat_orbit_hub") {
                            androidx.compose.foundation.layout.BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_communication_shortcuts"),
                                contentAlignment = Alignment.Center,
                            ) {
                                val density = androidx.compose.ui.platform.LocalDensity.current
                                val stageSize = minOf(maxWidth, 336.dp)
                                val sunSize = stageSize * 0.40f
                                val planetSize = (stageSize * 0.27f).coerceIn(82.dp, 96.dp)
                                val orbitRadius = (stageSize - planetSize) / 2f - 4.dp
                                val orbitRadiusPx = with(density) { orbitRadius.toPx() }

                                Box(
                                    modifier = Modifier.size(stageSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawCircle(
                                            color = com.example.presentation.screens.student.cosmic.CosmicPalette.Border.copy(alpha = 0.55f),
                                            radius = orbitRadiusPx,
                                            center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                width = 1.dp.toPx(),
                                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                                            ),
                                        )
                                    }

                                    // Center glowing Sun for top/active teacher (or neutral hub if empty)
                                    com.example.presentation.screens.student.cosmic.CosmicSunNode(
                                        size = sunSize,
                                        onClick = topThread?.let { t -> { onOpenThread(t.id) } },
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(10.dp),
                                        ) {
                                            if (topThread != null) {
                                                val initials = topThread.teacherName
                                                    .split(" ")
                                                    .filter { it.isNotBlank() }
                                                    .take(2)
                                                    .joinToString(" ") { it.first().toString() }
                                                Text(
                                                    text = initials,
                                                    style = MaterialTheme.typography.headlineLarge.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                    ),
                                                    color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextOnBright,
                                                    maxLines = 1,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = topThread.teacherName,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextOnBright,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Groups,
                                                    contentDescription = null,
                                                    tint = com.example.presentation.screens.student.cosmic.CosmicPalette.TextOnBright,
                                                    modifier = Modifier.size(34.dp),
                                                )
                                                Text(
                                                    text = "التواصل",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextOnBright,
                                                )
                                            }
                                        }
                                    }

                                    // 3 Orbiting Shortcuts with crisp #F4F6FF text on #11152B fill!
                                    val shortcuts = listOf(
                                        Triple(-90.0, "مجموعات\nمدار", com.example.presentation.screens.student.cosmic.CosmicPalette.Lime) to Pair("student_chat_groups_shortcut", onOpenChatGroups),
                                        Triple(150.0, "مدرسوني\nوالمواد", com.example.presentation.screens.student.cosmic.CosmicPalette.Pink) to Pair("student_chat_teachers_shortcut", onOpenTeachers),
                                        Triple(30.0, "إعلانات\nالمدرسين", com.example.presentation.screens.student.cosmic.CosmicPalette.Cyan) to Pair("student_chat_announcements_shortcut", onOpenAnnouncements),
                                    )
                                    shortcuts.forEach { (meta, action) ->
                                        val (angleDeg, label, color) = meta
                                        val (tag, click) = action
                                        val rad = angleDeg * kotlin.math.PI / 180.0
                                        val x = (orbitRadiusPx * kotlin.math.cos(rad)).toInt()
                                        val y = (orbitRadiusPx * kotlin.math.sin(rad)).toInt()
                                        com.example.presentation.screens.student.cosmic.CosmicPlanetNode(
                                            title = label,
                                            accentColor = color,
                                            size = planetSize,
                                            onClick = click,
                                            testTag = tag,
                                            modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(x, y) },
                                        )
                                    }
                                }
                            }
                        }

                        if (topThread != null) {
                            item(key = "student_chat_top_cta") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${topThread.subjectName} • " +
                                            if (!topThread.isMessagingBackendEnabled) "قيد التفعيل"
                                            else if (topThread.isThreadOpen) "المحادثة مفتوحة"
                                            else "المحادثة مغلقة",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = com.example.presentation.screens.student.cosmic.CosmicPalette.Lime,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                    if (topThread.lastTimestampLabel.isNotBlank()) {
                                        Text(
                                            text = "آخر رسالة ${topThread.lastTimestampLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextSecondary,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    com.example.presentation.screens.student.cosmic.CosmicPillButton(
                                        text = "افتح المحادثة",
                                        onClick = { onOpenThread(topThread.id) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        if (threads.isEmpty()) {
                            item {
                                com.example.presentation.screens.student.cosmic.CosmicCard(
                                    borderColor = com.example.presentation.screens.student.cosmic.CosmicPalette.Border,
                                    contentPadding = PaddingValues(18.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "قنوات التواصل جاهزة تلقائيًا",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            text = "ستظهر هنا قنوات مدرسيك فور ربطهم بحسابك، حتى قبل إرسال أول رسالة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextSecondary,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else if (visibleThreads.isEmpty()) {
                            item {
                                com.example.presentation.screens.student.cosmic.CosmicCard(
                                    borderColor = com.example.presentation.screens.student.cosmic.CosmicPalette.Border,
                                    contentPadding = PaddingValues(18.dp),
                                ) {
                                    Text(
                                        text = "لا توجد نتائج مطابقة للبحث.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextSecondary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else {
                            items(visibleThreads, key = { it.id }) { thread ->
                                val statusAccent = if (thread.isMessagingBackendEnabled && thread.isThreadOpen) {
                                    com.example.presentation.screens.student.cosmic.CosmicPalette.Lime
                                } else {
                                    com.example.presentation.screens.student.cosmic.CosmicPalette.Gold
                                }
                                com.example.presentation.screens.student.cosmic.CosmicCard(
                                    onClick = { onOpenThread(thread.id) },
                                    borderColor = statusAccent.copy(alpha = 0.45f),
                                    contentPadding = PaddingValues(14.dp),
                                    modifier = Modifier.testTag("student_thread_card_${thread.id}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        MadarAvatar(name = thread.teacherName, accentIndex = thread.accentIndex, size = 46.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = thread.teacherName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = thread.lastTimestampLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextSecondary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                com.example.presentation.screens.student.cosmic.CosmicBadge(
                                                    text = thread.subjectName,
                                                    accentColor = com.example.presentation.screens.student.cosmic.CosmicPalette.Cyan,
                                                )
                                                com.example.presentation.screens.student.cosmic.CosmicBadge(
                                                    text = if (!thread.isMessagingBackendEnabled) "قيد التفعيل" else if (thread.isThreadOpen) "مفتوحة" else "مغلقة",
                                                    accentColor = statusAccent,
                                                )
                                                if (!thread.allowStudentParticipation) {
                                                    com.example.presentation.screens.student.cosmic.CosmicBadge(
                                                        text = "بانتظار موافقة ولي الأمر",
                                                        accentColor = com.example.presentation.screens.student.cosmic.CosmicPalette.Pink,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = if (!thread.allowStudentParticipation) {
                                                    "قناة التواصل جاهزة • بانتظار موافقة ولي الأمر"
                                                } else {
                                                    thread.lastMessagePreview.ifBlank { "ابدأ المحادثة مع المعلم" }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = com.example.presentation.screens.student.cosmic.CosmicPalette.TextSecondary,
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

    var showReportConfirmation by remember(threadId) { mutableStateOf(false) }
    var showBlockConfirmation by remember(threadId) { mutableStateOf(false) }
    val statusText = when {
        thread == null -> "تواصل دراسي مباشر"
        !thread.isMessagingBackendEnabled -> "${thread.subjectName} · قيد التفعيل"
        thread.isThreadOpen -> "${thread.subjectName} · مفتوحة"
        else -> "${thread.subjectName} · مغلقة"
    }

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        CosmicTopBar(
                            title = thread?.teacherName ?: "قناة المعلم",
                            subtitle = statusText,
                            showBack = true,
                            onBackClick = onBack,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars),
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
                                thread.isMessagingBackendEnabled -> "اكتب رسالتك..."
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
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding),
                                contentAlignment = Alignment.Center,
                            ) {
                                CosmicEmptyPlanet(
                                    title = "المحادثة غير مفعلة بعد",
                                    subtitle = "ستظهر رسائل هذا المعلم فور تفعيل خدمة التواصل من الخادم.",
                                    accentGlow = CosmicPalette.Cyan,
                                    actionLabel = "إعادة المحاولة",
                                    onAction = onRetry,
                                )
                            }
                        } else {
                            CosmicScreenStateView(
                                state = uiState.messageThreads,
                                onRetry = onRetry,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                                    .padding(horizontal = 16.dp),
                            ) {}
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .testTag("chat_messages_list"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Top,
                        ) {
                            if (thread.allowStudentParticipation) {
                                item(key = "student_thread_safety_actions") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CosmicPillButton(
                                            text = "الإبلاغ عن المحادثة",
                                            onClick = { showReportConfirmation = true },
                                            isPrimary = false,
                                            modifier = Modifier.weight(1f),
                                        )
                                        CosmicPillButton(
                                            text = "حظر المحادثة",
                                            onClick = { showBlockConfirmation = true },
                                            isPrimary = false,
                                            contentColor = CosmicPalette.Pink,
                                            borderColor = CosmicPalette.Pink.copy(alpha = 0.45f),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            if (!thread.allowStudentParticipation) {
                                item(key = "student_pending_guardian_consent") {
                                    CosmicCard(
                                        borderColor = CosmicPalette.Gold.copy(alpha = 0.5f),
                                        contentPadding = PaddingValues(14.dp),
                                        modifier = Modifier.padding(bottom = 10.dp),
                                    ) {
                                        CosmicBadge(text = "بانتظار موافقة ولي الأمر", accentColor = CosmicPalette.Gold)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "تم إنشاء قناة التواصل تلقائيًا مع هذا المعلم، ولم يتم إرسال أي رسالة. بعد موافقة ولي الأمر من حسابه ستتمكن من قراءة الرسائل وإرسالها.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }
                            }
                            if (!thread.isMessagingBackendEnabled) {
                                item(key = "student_chat_service_notice") {
                                    CosmicCard(
                                        borderColor = CosmicPalette.Cyan.copy(alpha = 0.5f),
                                        contentPadding = PaddingValues(14.dp),
                                        modifier = Modifier.padding(bottom = 10.dp),
                                    ) {
                                        CosmicBadge(text = "الخدمة قيد التفعيل", accentColor = CosmicPalette.Cyan)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "سيظهر الإرسال هنا بعد تفعيل خدمة المراسلة من الخادم. لا يتم حفظ رسائل تجريبية.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }
                            }

                            if (!thread.isThreadOpen) {
                                item(key = "student_closed_thread_notice") {
                                    CosmicCard(
                                        borderColor = CosmicPalette.Gold.copy(alpha = 0.5f),
                                        contentPadding = PaddingValues(14.dp),
                                        modifier = Modifier.padding(bottom = 10.dp),
                                    ) {
                                        CosmicBadge(text = "المحادثة مغلقة", accentColor = CosmicPalette.Gold)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "يمكنك قراءة الرسائل السابقة، لكن لا يمكن إرسال رسالة جديدة في هذه المحادثة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }
                            }

                            if (messageCount == 0) {
                                item(key = "student_empty_message_thread") {
                                    CosmicCard(
                                        borderColor = CosmicPalette.Cyan.copy(alpha = 0.4f),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                if (thread.allowStudentParticipation) "ابدأ تواصلك مع المعلم" else "تم تجهيز قناة التواصل",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = CosmicPalette.TextPrimary,
                                            )
                                            Text(
                                                if (thread.allowStudentParticipation) {
                                                    "أرسل سؤالك أو استفسارك من حقل الكتابة بالأسفل."
                                                } else {
                                                    "لم يتم إرسال أي رسالة. بعد موافقة ولي الأمر ستتمكن من قراءة الرسائل وإرسالها."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CosmicPalette.TextSecondary,
                                            )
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
                                                ownBubbleColor = CosmicPalette.Lime,
                                                ownContentColor = CosmicPalette.TextOnBright,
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

            if (showReportConfirmation) {
                AlertDialog(
                    onDismissRequest = { showReportConfirmation = false },
                    title = { Text("إرسال بلاغ سلامة", color = CosmicPalette.TextPrimary) },
                    text = {
                        Text(
                            "سيصل البلاغ إلى فريق المراجعة مع ربطه بالمحادثة. لن يظهر البلاغ للطرف الآخر.",
                            color = CosmicPalette.TextSecondary,
                        )
                    },
                    containerColor = CosmicPalette.Surface,
                    confirmButton = {
                        TextButton(onClick = {
                            showReportConfirmation = false
                            onReportThread()
                        }) { Text("إرسال البلاغ", color = CosmicPalette.Lime) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showReportConfirmation = false }) {
                            Text("إلغاء", color = CosmicPalette.TextSecondary)
                        }
                    },
                )
            }

            if (showBlockConfirmation) {
                AlertDialog(
                    onDismissRequest = { showBlockConfirmation = false },
                    title = { Text("حظر وإغلاق المحادثة", color = CosmicPalette.TextPrimary) },
                    text = {
                        Text(
                            "سيتم إغلاق المحادثة ومنع إرسال الرسائل ورفع مرفقات جديدة من أطراف الأسرة حتى مراجعة البلاغ من المسؤول المختص.",
                            color = CosmicPalette.TextSecondary,
                        )
                    },
                    containerColor = CosmicPalette.Surface,
                    confirmButton = {
                        TextButton(onClick = {
                            showBlockConfirmation = false
                            onBlockThread()
                        }) { Text("حظر المحادثة", color = CosmicPalette.Pink) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showBlockConfirmation = false }) {
                            Text("رجوع", color = CosmicPalette.TextSecondary)
                        }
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
