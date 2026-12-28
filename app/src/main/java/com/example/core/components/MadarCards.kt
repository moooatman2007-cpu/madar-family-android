package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarElevation
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.domain.model.ChildStudent
import com.example.domain.model.NotificationItem
import com.example.domain.model.NotificationType
import com.example.domain.model.TeacherLink
import com.example.domain.model.TrackingStatus

@Composable
fun MadarCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    accentStripColor: Color? = null,
    shape: Shape = MadarThemeTokens.shapes.editorialCard,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> ext.hairline
    }
    val resolvedContainer = containerColor ?: when {
        isSelected -> lerp(
            start = MaterialTheme.colorScheme.surface,
            stop = MaterialTheme.colorScheme.primaryContainer,
            fraction = if (ext.isDark) 0.35f else 0.42f,
        )
        else -> MaterialTheme.colorScheme.surface
    }
    val resolvedElevation = if (isSelected) MadarElevation.none else MadarElevation.card

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .madarPressScale(interactionSource)
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(),
                            onClick = onClick,
                        )
                } else Modifier,
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = resolvedContainer),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = resolvedElevation,
            pressedElevation = resolvedElevation,
            focusedElevation = resolvedElevation,
            hoveredElevation = resolvedElevation,
        ),
    ) {
        if (accentStripColor != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp)
                        .background(accentStripColor, RoundedCornerShape(999.dp)),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    content = content,
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content,
            )
        }
    }
}

/**
 * Tonal surface band with zero shadow and 1dp hairline border.
 */
@Composable
fun MadarEditorialBand(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    shape: Shape = MadarThemeTokens.shapes.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun MadarStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tone: MadarBadgeTone = MadarBadgeTone.NAVY,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tag: String? = null,
) {
    val ext = MadarThemeTokens.colors

    MadarCard(
        modifier = modifier.let { if (tag != null) it.testTag(tag) else it },
        onClick = onClick,
        shape = MadarThemeTokens.shapes.hairlineBlock,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Madar3DIcon(
                imageVector = icon,
                size = MadarSizes.avatarMd,
                tone = tone,
                contentDescription = title,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MadarEditorialText.kpiMediumNumber,
            color = ext.navyHeading,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MadarStudentCard(
    student: ChildStudent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCompactSelector: Boolean = false,
    isSelected: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val statusTone = when (student.trackingStatus) {
        TrackingStatus.ON_TRACK -> MadarBadgeTone.POSITIVE
        TrackingStatus.NEW_UPDATES -> MadarBadgeTone.INFO
        TrackingStatus.NEEDS_ATTENTION -> MadarBadgeTone.WARNING
    }

    if (isCompactSelector) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            modifier = modifier
                .madarPressScale(interactionSource)
                .clip(MadarThemeTokens.shapes.card)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick,
                )
                .testTag("student_card_${student.id}"),
            shape = MadarThemeTokens.shapes.card,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MadarAvatar(
                        name = student.fullName,
                        accentIndex = student.avatarColorIndex,
                        size = 40.dp,
                        showOnlineIndicator = isSelected,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.navyHeading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = student.gradeLevel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f) else ext.hairline,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${student.teachersCount} مدرسين",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f) else ext.linenSurface,
                        shape = MadarThemeTokens.shapes.chip,
                    ) {
                        Text(
                            text = student.trackingStatus.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        return
    }

    MadarCard(
        modifier = modifier.testTag("student_card_${student.id}"),
        onClick = onClick,
        isSelected = isSelected,
        shape = MadarThemeTokens.shapes.asymmetricHero,
        accentStripColor = ext.teacherAccentAt(student.avatarColorIndex),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MadarAvatar(
                name = student.fullName,
                accentIndex = student.avatarColorIndex,
                size = 52.dp,
                showOnlineIndicator = isSelected,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.navyHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    MadarBadge(text = student.trackingStatus.labelAr, tone = statusTone, showDot = true)
                }
                Text(
                    text = "${student.gradeLevel} • ${student.schoolName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "فتح ملف ${student.fullName}",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MadarBadge(
                text = "${student.teachersCount} مدرسين",
                tone = MadarBadgeTone.NAVY,
                leadingIcon = Icons.Rounded.School,
            )
            MadarBadge(
                text = "${student.pendingHomeworkCount} واجبات معلقة",
                tone = if (student.pendingHomeworkCount > 0) MadarBadgeTone.WARNING else MadarBadgeTone.POSITIVE,
                leadingIcon = Icons.Rounded.Assignment,
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "آخر نشاط: ${student.lastActivityText}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MadarTeacherCard(
    teacher: TeacherLink,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors

    MadarCard(
        modifier = modifier.testTag("teacher_card_${teacher.id}"),
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${teacher.subjectName} · ${teacher.groupName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = teacher.teacherName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.navyHeading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (teacher.newHomeworkCount > 0) {
                MadarBadge(
                    text = "${teacher.newHomeworkCount} واجب",
                    tone = MadarBadgeTone.WARNING,
                    showDot = true,
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "عرض تفاصيل ${teacher.teacherName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "الحصة القادمة: ${com.example.core.util.MadarDateTimeFormatter.formatScheduleLabel(teacher.nextSessionLabel)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "آخر تحديث: ${teacher.lastUpdateLabel}",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MadarNotificationItem(
    notification: NotificationItem,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val titleLower = notification.title.trim()
    val bodyLower = notification.body.trim()

    val (icon, tone, iconBg, iconFg, iconBorder) = when {
        notification.type == NotificationType.ABSENCE -> NotificationVisualStyle(
            icon = Icons.Outlined.EventBusy,
            tone = MadarBadgeTone.DANGER,
            bg = ext.coralContainer,
            fg = ext.error,
            border = ext.coralBorder,
        )
        notification.type == NotificationType.ATTENDANCE -> NotificationVisualStyle(
            icon = Icons.Outlined.EventAvailable,
            tone = MadarBadgeTone.POSITIVE,
            bg = ext.mintContainer,
            fg = ext.success,
            border = ext.mintBorder,
        )
        notification.type == NotificationType.NEW_HOMEWORK -> NotificationVisualStyle(
            icon = Icons.AutoMirrored.Outlined.Assignment,
            tone = MadarBadgeTone.WARNING,
            bg = ext.goldBadgeBg,
            fg = ext.onGoldBadgeBg,
            border = ext.amberBorder.copy(alpha = 0.7f),
        )
        titleLower.contains("تقرير") || bodyLower.contains("التقرير الشهري") -> NotificationVisualStyle(
            icon = Icons.Outlined.Description,
            tone = MadarBadgeTone.POSITIVE,
            bg = ext.mintContainer,
            fg = ext.success,
            border = ext.mintBorder,
        )
        titleLower.contains("تسميع") || bodyLower.contains("التسميع") -> NotificationVisualStyle(
            icon = Icons.Outlined.Mic,
            tone = MadarBadgeTone.NAVY,
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.primary,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        )
        notification.type == NotificationType.RESULT -> NotificationVisualStyle(
            icon = Icons.Outlined.Assessment,
            tone = MadarBadgeTone.INFO,
            bg = ext.infoContainer,
            fg = ext.onInfoContainer,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        )
        notification.type == NotificationType.EXAM -> NotificationVisualStyle(
            icon = Icons.Outlined.Quiz,
            tone = MadarBadgeTone.NAVY,
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.primary,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        )
        notification.type == NotificationType.ANNOUNCEMENT -> NotificationVisualStyle(
            icon = Icons.Outlined.Campaign,
            tone = MadarBadgeTone.NAVY,
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.onPrimaryContainer,
            border = ext.hairlineStrong,
        )
        notification.type == NotificationType.PAYMENT -> NotificationVisualStyle(
            icon = Icons.Outlined.Payments,
            tone = MadarBadgeTone.WARNING,
            bg = ext.goldBadgeBg,
            fg = ext.onGoldBadgeBg,
            border = ext.amberBorder,
        )
        else -> NotificationVisualStyle(
            icon = Icons.Outlined.NotificationsActive,
            tone = MadarBadgeTone.INFO,
            bg = ext.infoContainer,
            fg = ext.onInfoContainer,
            border = ext.hairlineStrong,
        )
    }

    val isUnread = !notification.isRead
    val cardShape = RoundedCornerShape(18.dp)
    val cardBg = if (isUnread) {
        lerp(
            start = MaterialTheme.colorScheme.surface,
            stop = MaterialTheme.colorScheme.primaryContainer,
            fraction = if (ext.isDark) 0.28f else 0.24f,
        )
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorder = if (isUnread) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.35f else 0.18f)
    } else {
        ext.hairline
    }

    val cleanTeacher = notification.teacherName.trim()
    val cleanTimestamp = com.example.core.util.MadarDateTimeFormatter.formatNotificationTimestamp(
        notification.timestampLabel,
    ).let { formatted ->
        if (formatted.isNotEmpty()) "\u2066$formatted\u2069" else ""
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .madarPressScale(interactionSource)
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .testTag("notification_item_${notification.id}"),
        shape = cardShape,
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            if (isUnread) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(ext.goldAccent),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (isUnread) 12.dp else 14.dp,
                        end = 4.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = iconBg,
                    border = BorderStroke(1.dp, iconBorder),
                    shadowElevation = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = notification.type.labelAr,
                            tint = iconFg,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            MadarBadge(text = notification.type.labelAr, tone = tone)
                            if (notification.studentName.isNotBlank()) {
                                MadarBadge(
                                    text = notification.studentName.trim(),
                                    tone = MadarBadgeTone.NEUTRAL,
                                )
                            }
                            if (isUnread) {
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

                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = ext.navyHeading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (notification.body.isNotBlank()) {
                        Text(
                            text = notification.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (cleanTimestamp.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = cleanTimestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (cleanTeacher.isNotEmpty() && cleanTimestamp.isNotEmpty()) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        if (cleanTeacher.isNotEmpty()) {
                            Text(
                                text = cleanTeacher,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onArchive,
                    modifier = Modifier.testTag("archive_notification_${notification.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "أرشفة الإشعار",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private data class NotificationVisualStyle(
    val icon: ImageVector,
    val tone: MadarBadgeTone,
    val bg: Color,
    val fg: Color,
    val border: Color,
)
