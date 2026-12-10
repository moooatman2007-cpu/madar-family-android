package com.example.presentation.screens.notifications

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarNotificationItem
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.NotificationItem
import com.example.domain.model.NotificationType
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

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
    val ext = MadarThemeTokens.colors
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        modifier = modifier.testTag("notifications_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "مركز الإشعارات",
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
                            modifier = Modifier.testTag("notifications_settings_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = "إعدادات الإشعارات",
                                tint = ext.navyHeading,
                            )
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
                    (!uiState.notificationOnlyUnread || !n.isRead) &&
                    (uiState.notificationTypeFilter == null || n.type == uiState.notificationTypeFilter) &&
                    (uiState.notificationStudentFilterId == null || n.studentId == uiState.notificationStudentFilterId) &&
                    (uiState.notificationTeacherFilterId == null || n.teacherId == uiState.notificationTeacherFilterId)
            }

            val readStateOptions = listOf(
                MadarChipOption(false, "الكل"),
                MadarChipOption(true, "غير المقروءة", badgeCount = uiState.unreadNotificationsCount),
            )
            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                children.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }
            val typeOptions = buildList {
                add(MadarChipOption<NotificationType?>(null, "كل الأنواع"))
                NotificationType.entries.forEach { add(MadarChipOption(it, it.labelAr)) }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "notif_inbox_band") {
                    MadarEditorialBand(
                        containerColor = if (uiState.unreadNotificationsCount > 0) ext.infoContainer else ext.linenSurface,
                        shape = MadarThemeTokens.shapes.asymmetricHero,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "البريد الموحد للأسرة",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (uiState.unreadNotificationsCount > 0) {
                                        "لديك ${uiState.unreadNotificationsCount} تنبيهات جديدة من المدرسين"
                                    } else {
                                        "لا توجد تنبيهات غير مقروءة حاليًا"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            Text(
                                text = "${uiState.unreadNotificationsCount}",
                                style = MadarEditorialText.kpiHeroNumber,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                item(key = "notif_read_filter") {
                    MadarFilterChips(
                        options = readStateOptions,
                        selected = uiState.notificationOnlyUnread,
                        onSelect = {
                            onSelectFilters(
                                uiState.notificationTypeFilter,
                                uiState.notificationStudentFilterId,
                                uiState.notificationTeacherFilterId,
                                it,
                            )
                        },
                        tagPrefix = "notif_read",
                    )
                }
                item(key = "notif_student_filter") {
                    MadarFilterChips(
                        options = studentOptions,
                        selected = uiState.notificationStudentFilterId,
                        onSelect = {
                            onSelectFilters(
                                uiState.notificationTypeFilter,
                                it,
                                null,
                                uiState.notificationOnlyUnread,
                            )
                        },
                        tagPrefix = "notif_student",
                    )
                }
                item(key = "notif_type_filter") {
                    MadarFilterChips(
                        options = typeOptions,
                        selected = uiState.notificationTypeFilter,
                        onSelect = {
                            onSelectFilters(
                                it,
                                uiState.notificationStudentFilterId,
                                uiState.notificationTeacherFilterId,
                                uiState.notificationOnlyUnread,
                            )
                        },
                        tagPrefix = "notif_type",
                    )
                }

                item(key = "notif_list_hdr") {
                    MadarSectionHeader(
                        title = "التنبيهات (${visible.size})",
                        showRule = true,
                    )
                }

                if (visible.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد إشعارات مطابقة",
                            description = "تمت أرشفة الإشعارات أو لا توجد تنبيهات ضمن هذا الفلتر.",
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
                        text = "هذه الإعدادات تحفظ تفضيلات التنبيه في الواجهة حتى ربطها بخدمة الإشعارات السحابية لاحقًا.",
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(type.labelAr, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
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
