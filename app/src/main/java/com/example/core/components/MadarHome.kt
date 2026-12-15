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
    val ext = MadarThemeTokens.colors
    val paper = MadarPalette.EditorialPaper
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(
                Brush.linearGradient(
                    listOf(ext.heroGradientStart, ext.heroGradientMid, ext.heroGradientEnd),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note != null) {
                    Text(text = note, style = MaterialTheme.typography.labelSmall, color = paper)
                }
            }
            Surface(
                onClick = onContactTeacher,
                shape = RoundedCornerShape(16.dp),
                color = paper,
                modifier = Modifier.padding(end = 8.dp).testTag(contactTag),
            ) {
                Row(
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "تواصل مع المدرس",
                        tint = ext.heroGradientMid,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(text = "تواصل", style = MaterialTheme.typography.titleSmall, color = ext.heroGradientMid)
                }
            }
            Surface(shape = RoundedCornerShape(16.dp), color = paper.copy(alpha = 0.14f)) {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.size(48.dp).testTag(notificationsTag),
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
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 104.dp),
        shape = RoundedCornerShape(22.dp),
        color = container,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box { Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(28.dp)) }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
