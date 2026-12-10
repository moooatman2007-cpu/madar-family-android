package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarEditorialText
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
        isSelected -> MaterialTheme.colorScheme.primary
        else -> ext.hairline
    }
    val resolvedContainer = containerColor ?: when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (ext.isDark) 0.28f else 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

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
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
                        .background(accentStripColor, RoundedCornerShape(50)),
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
 * Editorial ruled band — breaks uniform "card-on-everything" layouts using
 * warm linen / graphite raised surfaces with clean hairline rules.
 */
@Composable
fun MadarEditorialBand(
    modifier: Modifier = Modifier,
    containerColor: Color = MadarThemeTokens.colors.linenSurface,
    shape: Shape = MadarThemeTokens.shapes.hairlineBlock,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, MadarThemeTokens.colors.hairline),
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
    val (bgColor, iconColor) = when (tone) {
        MadarBadgeTone.POSITIVE -> ext.mintContainer to ext.onMintContainer
        MadarBadgeTone.WARNING -> ext.citrusContainer to ext.onCitrusContainer
        MadarBadgeTone.DANGER -> ext.coralContainer to ext.onCoralContainer
        MadarBadgeTone.INFO -> ext.infoContainer to ext.onInfoContainer
        MadarBadgeTone.NAVY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        MadarBadgeTone.NEUTRAL -> ext.linenSurface to MaterialTheme.colorScheme.onSurfaceVariant
    }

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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(16.dp),
                )
            }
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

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
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick,
                )
                .testTag("student_card_${student.id}"),
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else ext.hairlineStrong,
            ),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarAvatar(
                        name = student.fullName,
                        accentIndex = student.avatarColorIndex,
                        size = 42.dp,
                        showOnlineIndicator = isSelected,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.navyHeading,
                            maxLines = 1,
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
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f) else ext.hairline,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${student.teachersCount} مدرسين",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f) else ext.linenSurface,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = student.trackingStatus.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1,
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
                        maxLines = 1,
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
                    maxLines = 1,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    val accent = ext.teacherAccentAt(teacher.accentIndex)

    MadarCard(
        modifier = modifier.testTag("teacher_card_${teacher.id}"),
        onClick = onClick,
        accentStripColor = accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MadarAvatar(
                name = teacher.teacherName,
                accentIndex = teacher.accentIndex,
                size = 46.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${teacher.subjectName} • ${teacher.groupName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = teacher.teacherName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.navyHeading,
                    maxLines = 1,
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
        Spacer(Modifier.height(12.dp))
        Surface(
            color = ext.linenSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "الحصة القادمة: ${teacher.nextSessionLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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

@Composable
fun MadarNotificationItem(
    notification: NotificationItem,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val (icon, tone) = when (notification.type) {
        NotificationType.ATTENDANCE -> Icons.Rounded.EventAvailable to MadarBadgeTone.POSITIVE
        NotificationType.ABSENCE -> Icons.Rounded.EventAvailable to MadarBadgeTone.DANGER
        NotificationType.NEW_HOMEWORK -> Icons.Rounded.Assignment to MadarBadgeTone.WARNING
        NotificationType.EXAM, NotificationType.RESULT -> Icons.Rounded.Quiz to MadarBadgeTone.INFO
        NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign to MadarBadgeTone.NAVY
        NotificationType.PAYMENT -> Icons.Rounded.Payments to MadarBadgeTone.WARNING
        NotificationType.TEACHER_UPDATE -> Icons.Rounded.NotificationsActive to MadarBadgeTone.INFO
    }

    MadarCard(
        modifier = modifier.testTag("notification_item_${notification.id}"),
        onClick = onClick,
        isSelected = !notification.isRead,
        accentStripColor = if (!notification.isRead) MaterialTheme.colorScheme.primary else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (!notification.isRead) MaterialTheme.colorScheme.primaryContainer
                        else ext.linenSurface,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = notification.type.labelAr,
                    tint = if (!notification.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MadarBadge(text = notification.type.labelAr, tone = tone)
                    MadarBadge(text = notification.studentName, tone = MadarBadgeTone.NEUTRAL)
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.navyHeading,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${notification.teacherName} • ${notification.timestampLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onArchive,
                modifier = Modifier.testTag("archive_notification_${notification.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "أرشفة الإشعار",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
