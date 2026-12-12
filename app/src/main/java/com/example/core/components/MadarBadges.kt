package com.example.core.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarThemeTokens

enum class MadarBadgeTone {
    POSITIVE,
    WARNING,
    DANGER,
    INFO,
    NAVY,
    NEUTRAL,
}

@Composable
fun MadarBadge(
    text: String,
    tone: MadarBadgeTone = MadarBadgeTone.NEUTRAL,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    showDot: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val (bg, fg, border) = when (tone) {
        MadarBadgeTone.POSITIVE -> Triple(ext.mintContainer, ext.onMintContainer, ext.mintBorder)
        MadarBadgeTone.WARNING -> Triple(ext.citrusContainer, ext.onCitrusContainer, ext.citrusBorder)
        MadarBadgeTone.DANGER -> Triple(ext.coralContainer, ext.onCoralContainer, ext.coralBorder)
        MadarBadgeTone.INFO -> Triple(ext.infoContainer, ext.onInfoContainer, ext.hairline)
        MadarBadgeTone.NAVY -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primaryContainer,
        )
        MadarBadgeTone.NEUTRAL -> Triple(
            ext.linenSurface,
            MaterialTheme.colorScheme.onSurfaceVariant,
            ext.hairline,
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(11.dp),
        color = bg,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
            } else if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(fg),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MadarAvatar(
    name: String,
    accentIndex: Int = 0,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    showOnlineIndicator: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(accentIndex)
    val isDark = ext.isDark
    val initials = name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString(" ") { it.first().toString() }
        .ifBlank { "م" }
    val avatarShape = RoundedCornerShape(if (size >= 52.dp) 18.dp else 14.dp)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .offset(y = 3.dp)
                .clip(avatarShape)
                .background(accent.copy(alpha = if (isDark) 0.28f else 0.72f)),
        )
        Box(
            modifier = Modifier
                .size(size)
                .shadow(7.dp, avatarShape)
                .clip(avatarShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.34f else 1f),
                            accent.copy(alpha = if (isDark) 0.18f else 0.78f),
                        ),
                    ),
                )
                .border(1.dp, accent.copy(alpha = if (isDark) 0.62f else 0.45f), avatarShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .padding(1.dp)
                    .clip(avatarShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.14f else 0.24f),
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDark) 0.03f else 0.08f),
                            ),
                        ),
                    ),
            )
            Text(
                text = initials,
                style = if (size >= 52.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                color = if (isDark) accent else Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        if (showOnlineIndicator) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

@Composable
fun MadarSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    overline: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showRule: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showRule) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MadarThemeTokens.colors.hairline,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!overline.isNullOrBlank()) {
                    Text(
                        text = overline,
                        style = MadarEditorialText.editorialIndex,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MadarThemeTokens.colors.navyHeading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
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
            if (actionLabel != null && onActionClick != null) {
                MadarTextButton(
                    text = actionLabel,
                    onClick = onActionClick,
                )
            }
        }
    }
}

data class MadarChipOption<out T>(
    val value: T,
    val label: String,
    val badgeCount: Int? = null,
    val accentColor: Color? = null,
)

@Composable
fun <T> MadarFilterChips(
    options: List<MadarChipOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "filter_chip",
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(options, key = { it.label }) { option ->
            val isSelected = option.value == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option.value) },
                modifier = Modifier
                    .defaultMinSize(minHeight = 42.dp)
                    .testTag("${tagPrefix}_${option.label}"),
                label = {
                    val labelText = if (option.badgeCount != null && option.badgeCount > 0) {
                        "${option.label} (${option.badgeCount})"
                    } else {
                        option.label
                    }
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else if (option.accentColor != null) {
                    {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(option.accentColor),
                        )
                    }
                } else null,
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MadarThemeTokens.colors.hairlineStrong,
                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
fun MadarProgressIndicator(
    progress: Float,
    label: String,
    valueLabel: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.ChartDurationMs),
        label = "progress_fill",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
        }
        Spacer(Modifier.height(7.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MadarThemeTokens.colors.linenSurface,
            strokeCap = StrokeCap.Round,
        )
    }
}
