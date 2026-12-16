package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarPalette
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.UpcomingScheduleItem

/** Gradient home header: greeting, notifications, next session and a direct teacher-chat entry. */
@Composable
fun MadarHomeHero(
    overline: String,
    title: String,
    unreadCount: Int,
    notificationsTag: String,
    onOpenNotifications: () -> Unit,
    nextItem: UpcomingScheduleItem?,
    onOpenNext: (UpcomingScheduleItem) -> Unit,
    contactTag: String,
    onContactTeacher: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val spacing = MadarThemeTokens.spacing
    val ext = MadarThemeTokens.colors
    val paper = MadarPalette.EditorialPaper
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = MadarRadius.heroBottom, bottomEnd = MadarRadius.heroBottom))
            .background(
                Brush.linearGradient(
                    listOf(ext.heroGradientStart, ext.heroGradientMid, ext.heroGradientEnd),
                ),
            )
            .padding(horizontal = spacing.space16, vertical = spacing.space16),
        verticalArrangement = Arrangement.spacedBy(spacing.space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.space8),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = overline,
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.heroGoldAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = paper,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note != null) {
                    Text(text = note, style = MaterialTheme.typography.labelSmall, color = paper)
                }
            }
            Surface(
                onClick = onContactTeacher,
                shape = RoundedCornerShape(MadarRadius.navPill),
                color = paper,
                modifier = Modifier.testTag(contactTag),
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = MadarSizes.minTouchTarget)
                        .padding(horizontal = spacing.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space4),
                ) {
                    Icon(
                        Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "تواصل مع المدرس",
                        tint = ext.heroGradientMid,
                        modifier = Modifier.size(MadarSizes.iconMd),
                    )
                    Text(
                        text = "تواصل",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.heroGradientMid,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(shape = RoundedCornerShape(MadarRadius.navPill), color = paper.copy(alpha = 0.14f)) {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.size(MadarSizes.minTouchTarget).testTag(notificationsTag),
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.error) {
                                    Text(unreadCount.toString())
                                }
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "الإشعارات", tint = paper)
                    }
                }
            }
        }

        if (nextItem != null) {
            MadarNextSessionCard(item = nextItem, onClick = { onOpenNext(nextItem) })
        }
    }
}

/** "Next session" card; sits inside the hero or on its own gradient surface. */
@Composable
fun MadarNextSessionCard(
    item: UpcomingScheduleItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    standalone: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val paper = MadarPalette.EditorialPaper
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (standalone) ext.heroGradientMid else paper.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, paper.copy(alpha = 0.18f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = if (item.isExam) "الاختبار القادم" else "الحصة القادمة",
                style = MaterialTheme.typography.labelMedium,
                color = ext.heroGoldAccent,
            )
            Text(text = item.title, style = MaterialTheme.typography.titleMedium, color = paper)
            Text(
                text = "${item.teacherName} • ${item.timeLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = paper.copy(alpha = 0.85f),
            )
        }
    }
}

/** Large colour-coded shortcut tile used by the parent and student home grids. */
@Composable
fun MadarHomeTile(
    title: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MadarThemeTokens.spacing
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = MadarSizes.homeTileMinHeight),
        shape = RoundedCornerShape(MadarRadius.cardElevated),
        color = container,
    ) {
        Column(
            modifier = Modifier.padding(spacing.space16),
            verticalArrangement = Arrangement.spacedBy(spacing.space8),
        ) {
            Box { Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(MadarSizes.iconHero)) }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
