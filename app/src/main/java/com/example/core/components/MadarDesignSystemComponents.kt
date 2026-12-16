package com.example.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale
import com.example.core.designsystem.rememberCountUpInt

/**
 * 1. StatusChip — pill radius (999dp), semantic color meaning ONLY.
 */
@Composable
fun StatusChip(
    label: String,
    tone: MadarSemanticTone = MadarSemanticTone.NEUTRAL,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    showDot: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val (bg, fg, border) = ext.semanticColors(tone)
    Surface(
        modifier = modifier,
        shape = MadarThemeTokens.shapes.chip,
        color = bg,
        border = BorderStroke(1.dp, border),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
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
                text = label,
                style = MadarTextScale.CaptionStrong,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 2. SectionHeader — clean section title + optional "عرض الكل" link (>= 48dp touch target).
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String = "عرض الكل",
    onActionClick: (() -> Unit)? = null,
    actionTag: String? = null,
    showArrow: Boolean = false,
) {
    val spacing = MadarThemeTokens.spacing
    val actionColor = MadarThemeTokens.colors.goldLink
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MadarTextScale.Title,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onActionClick != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(
                        minHeight = MadarSizes.minTouchTarget,
                        minWidth = MadarSizes.minTouchTarget,
                    )
                    .clip(MadarThemeTokens.shapes.chip)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = spacing.space8)
                    .let { if (actionTag != null) it.testTag(actionTag) else it },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space4),
                ) {
                    Text(
                        text = actionLabel,
                        style = MadarTextScale.BodyStrong,
                        color = actionColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showArrow) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = actionColor,
                            modifier = Modifier.size(MadarSizes.iconSm),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3. StatTile — uniform 96dp height tile, 12dp radius, 0dp shadow, colored strictly by semantic status.
 */
@Composable
fun StatTile(
    title: String,
    value: String,
    icon: ImageVector,
    statusTone: MadarSemanticTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tag: String? = null,
    countUpTarget: Int? = null,
    countUpSuffix: String = "",
) {
    val ext = MadarThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val (bg, fg, border) = when (statusTone) {
        MadarSemanticTone.NEUTRAL -> Triple(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.outlineVariant,
        )
        else -> ext.semanticColors(statusTone)
    }
    val iconColor = when (statusTone) {
        MadarSemanticTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        MadarSemanticTone.PRIMARY -> MaterialTheme.colorScheme.primary
        MadarSemanticTone.SUCCESS -> ext.success
        MadarSemanticTone.WARNING -> ext.warning
        MadarSemanticTone.ERROR -> ext.error
    }

    val displayedValue = if (countUpTarget != null) {
        val animatedInt = rememberCountUpInt(target = countUpTarget, key = "$title:$countUpTarget")
        "$animatedInt$countUpSuffix"
    } else {
        value
    }

    val spacing = MadarThemeTokens.spacing
    Surface(
        modifier = modifier
            .heightIn(min = MadarSizes.statTileMinHeight)
            .madarPressScale(interactionSource)
            .clip(MadarThemeTokens.shapes.card)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .let { if (tag != null) it.testTag(tag) else it },
        shape = MadarThemeTokens.shapes.card,
        color = bg,
        border = BorderStroke(spacing.hairlineThickness, border),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(spacing.space12),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MadarTextScale.CaptionStrong,
                    color = if (statusTone == MadarSemanticTone.NEUTRAL) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        fg
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(spacing.space4))
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconColor,
                    modifier = Modifier.size(MadarSizes.iconMd),
                )
            }
            Column {
                Text(
                    text = displayedValue,
                    style = MadarTextScale.Title,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MadarTextScale.Caption,
                        color = if (statusTone == MadarSemanticTone.NEUTRAL) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            fg.copy(alpha = 0.85f)
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 4. AppSegmentedTabs — non-scrolling fixed segmented tabs with spring sliding indicator.
 */
@Immutable
data class AppSegmentedTabItem(
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null,
)

@Composable
fun AppSegmentedTabs(
    tabs: List<AppSegmentedTabItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "segmented_tab",
) {
    if (tabs.isEmpty()) return
    val spacing = MadarThemeTokens.spacing
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val reduceMotion = MadarThemeTokens.reduceMotion
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val trackShape = RoundedCornerShape(MadarRadius.segmentedTrack)
    val pillShape = RoundedCornerShape(MadarRadius.segmentedPill)
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = trackShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 0.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.space4),
        ) {
            val maxLabelLen = remember(tabs) { tabs.maxOf { it.label.length } }
            val baseMinWidth = if (maxLabelLen >= 12) {
                MadarSizes.segmentedTabWideMinWidth
            } else {
                64.dp
            }
            val minTabWidth = (baseMinWidth * fontScale).coerceAtMost(MadarSizes.segmentedTabMaxWidth)
            val equalTabWidth = maxWidth / tabs.size
            val isScrollable = equalTabWidth < minTabWidth
            val tabWidth = if (isScrollable) minTabWidth else equalTabWidth
            val totalTrackWidth = tabWidth * tabs.size

            LaunchedEffect(safeIndex, isScrollable, tabWidth, maxWidth) {
                if (isScrollable) {
                    val tabStartPx = with(density) { (tabWidth * safeIndex).toPx() }
                    val tabCenterPx = tabStartPx + with(density) { (tabWidth / 2).toPx() }
                    val viewportPx = with(density) { maxWidth.toPx() }
                    val targetScroll = (tabCenterPx - viewportPx / 2f).toInt().coerceAtLeast(0)
                    if (reduceMotion) {
                        scrollState.scrollTo(targetScroll)
                    } else {
                        scrollState.animateScrollTo(targetScroll)
                    }
                }
            }

            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * safeIndex,
                animationSpec = if (reduceMotion) tween(0) else MadarMotionDefaults.interactionSpring(),
                label = "segmented_tab_indicator",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isScrollable) Modifier.horizontalScroll(scrollState) else Modifier),
            ) {
                Box(
                    modifier = Modifier
                        .width(totalTrackWidth)
                        .height(IntrinsicSize.Min),
                ) {
                    // Sliding active Evergreen pill stretches to tallest tab height
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )

                    Row(modifier = Modifier.width(totalTrackWidth)) {
                        tabs.forEachIndexed { index, item ->
                            val isSelected = index == safeIndex
                            val fg = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier
                                    .width(tabWidth)
                                    .defaultMinSize(minHeight = MadarSizes.segmentedTabMinHeight)
                                    .clip(pillShape)
                                    .semantics { selected = isSelected }
                                    .clickable(role = Role.Tab) { onTabSelected(index) }
                                    .testTag(item.testTag ?: "${tagPrefix}_$index")
                                    .padding(horizontal = spacing.space4, vertical = spacing.space4),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                if (item.icon != null) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(MadarSizes.iconMd),
                                    )
                                    Spacer(Modifier.height(spacing.space4 / 2))
                                }
                                Text(
                                    text = item.label,
                                    style = if (isSelected) MadarTextScale.CaptionStrong else MadarTextScale.Caption,
                                    color = fg,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 5. EmptyState — domain-specific vector illustrations + positive Arabic copy (no "تحديث" button).
 */
enum class MadarEmptyVisual {
    GENERAL,
    HOMEWORK,
    REPORTS,
    ANNOUNCEMENTS,
    NOTIFICATIONS,
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    visual: MadarEmptyVisual = MadarEmptyVisual.GENERAL,
    modifier: Modifier = Modifier,
    tag: String = "madar_empty_state",
) {
    val ext = MadarThemeTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = ext.success
    val warningColor = ext.warning
    val tonalColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(96.dp)) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)

            drawCircle(color = tonalColor, radius = w * 0.44f, center = center)
            drawCircle(
                color = borderColor,
                radius = w * 0.44f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            when (visual) {
                MadarEmptyVisual.HOMEWORK -> {
                    // Notebook + crisp checkmark
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.12f),
                        topLeft = Offset(w * 0.30f, h * 0.24f),
                        size = Size(w * 0.40f, h * 0.52f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.30f, h * 0.24f),
                        size = Size(w * 0.40f, h * 0.52f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    val checkPath = Path().apply {
                        moveTo(w * 0.39f, h * 0.52f)
                        lineTo(w * 0.47f, h * 0.60f)
                        lineTo(w * 0.62f, h * 0.42f)
                    }
                    drawPath(
                        path = checkPath,
                        color = successColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                MadarEmptyVisual.REPORTS -> {
                    // Sheet + rising mini bar chart
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.10f),
                        topLeft = Offset(w * 0.28f, h * 0.24f),
                        size = Size(w * 0.44f, h * 0.52f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.28f, h * 0.24f),
                        size = Size(w * 0.44f, h * 0.52f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawRoundRect(
                        color = successColor,
                        topLeft = Offset(w * 0.36f, h * 0.52f),
                        size = Size(w * 0.07f, h * 0.16f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.47f, h * 0.44f),
                        size = Size(w * 0.07f, h * 0.24f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                    drawRoundRect(
                        color = warningColor,
                        topLeft = Offset(w * 0.58f, h * 0.36f),
                        size = Size(w * 0.07f, h * 0.32f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                }

                MadarEmptyVisual.ANNOUNCEMENTS -> {
                    // Broadcast card + concentric signal arcs
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.12f),
                        topLeft = Offset(w * 0.26f, h * 0.36f),
                        size = Size(w * 0.34f, h * 0.28f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.26f, h * 0.36f),
                        size = Size(w * 0.34f, h * 0.28f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(color = warningColor, radius = 4.dp.toPx(), center = Offset(w * 0.72f, h * 0.38f))
                    drawCircle(color = successColor, radius = 3.dp.toPx(), center = Offset(w * 0.74f, h * 0.54f))
                }

                MadarEmptyVisual.NOTIFICATIONS -> {
                    // Calm bell silhouette + check dot
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.14f),
                        radius = w * 0.20f,
                        center = Offset(w * 0.5f, h * 0.48f),
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = w * 0.20f,
                        center = Offset(w * 0.5f, h * 0.48f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = successColor,
                        radius = 5.dp.toPx(),
                        center = Offset(w * 0.66f, h * 0.32f),
                    )
                }

                MadarEmptyVisual.GENERAL -> {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.12f),
                        topLeft = Offset(w * 0.32f, h * 0.28f),
                        size = Size(w * 0.36f, h * 0.44f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.32f, h * 0.28f),
                        size = Size(w * 0.36f, h * 0.44f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(w * 0.39f, h * 0.44f),
                        end = Offset(w * 0.61f, h * 0.44f),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawLine(
                        color = successColor,
                        start = Offset(w * 0.39f, h * 0.54f),
                        end = Offset(w * 0.55f, h * 0.54f),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MadarTextScale.Title,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MadarTextScale.Body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 6. SkeletonLoader — shimmer skeleton shapes matching cards, tiles, and list rows.
 */
enum class MadarSkeletonVariant {
    CARD,
    STAT_GRID,
    LIST_ROW,
}

@Composable
fun SkeletonLoader(
    modifier: Modifier = Modifier,
    variant: MadarSkeletonVariant = MadarSkeletonVariant.CARD,
    itemCount: Int = 3,
    tag: String = "madar_loading_state",
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)

    val shimmerBrush = if (reduceMotion) {
        Brush.linearGradient(colors = listOf(baseColor, baseColor))
    } else {
        val transition = rememberInfiniteTransition(label = "madar_skeleton_shimmer")
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "skeleton_shift",
        )
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(shift - 300f, 0f),
            end = Offset(shift, 180f),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (variant) {
            MadarSkeletonVariant.STAT_GRID -> {
                repeat(2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(2) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .clip(MadarThemeTokens.shapes.card)
                                    .background(shimmerBrush)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MadarThemeTokens.shapes.card),
                            )
                        }
                    }
                }
            }

            MadarSkeletonVariant.LIST_ROW -> {
                repeat(itemCount) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MadarThemeTokens.shapes.card,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(shimmerBrush),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.80f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(shimmerBrush),
                                )
                            }
                        }
                    }
                }
            }

            MadarSkeletonVariant.CARD -> {
                repeat(itemCount) { index ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MadarThemeTokens.shapes.card,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(shimmerBrush),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.55f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(shimmerBrush),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.35f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(shimmerBrush),
                                    )
                                }
                            }
                            if (index == 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(shimmerBrush),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 7. ListRow — consistent grouped row (>= 56dp height, 24dp icon, title/subtitle, chevron/trailing).
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTone: MadarSemanticTone = MadarSemanticTone.PRIMARY,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    isDestructive: Boolean = false,
    tag: String? = null,
) {
    val ext = MadarThemeTokens.colors
    val iconColor = when {
        isDestructive -> ext.error
        leadingTone == MadarSemanticTone.PRIMARY -> MaterialTheme.colorScheme.primary
        leadingTone == MadarSemanticTone.SUCCESS -> ext.success
        leadingTone == MadarSemanticTone.WARNING -> ext.warning
        leadingTone == MadarSemanticTone.ERROR -> ext.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rowModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 56.dp)
        .then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .let { if (tag != null) it.testTag(tag) else it }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingContent != null) {
            leadingContent()
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MadarTextScale.BodyStrong,
                color = if (isDestructive) ext.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MadarTextScale.CaptionStrong,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 128.dp),
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * 8. Avatar — flat clean identity badge (zero drop shadows, crisp hairline border, >= 48dp when clickable).
 */
@Composable
fun Avatar(
    name: String,
    accentIndex: Int = 0,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    showOnlineIndicator: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    tag: String? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(accentIndex)
    val initials = remember(name) {
        name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString(" ") { it.first().toString() }
            .ifBlank { "م" }
    }

    val containerBg = containerColor ?: accent.copy(alpha = if (ext.isDark) 0.22f else 0.14f)
    val resolvedBorderColor = borderColor ?: accent.copy(alpha = if (ext.isDark) 0.48f else 0.30f)
    val resolvedFg = contentColor ?: accent

    val boxContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(containerBg)
                .border(borderWidth, resolvedBorderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = if (size >= 48.dp) MadarTextScale.BodyStrong else MadarTextScale.CaptionStrong,
                color = resolvedFg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
            if (showOnlineIndicator) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(ext.success)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(
                    onClick = onClick,
                    onClickLabel = contentDescription,
                )
                .let { if (tag != null) it.testTag(tag) else it },
            contentAlignment = Alignment.Center,
        ) {
            boxContent()
        }
    } else {
        Box(
            modifier = modifier.let { if (tag != null) it.testTag(tag) else it },
            contentAlignment = Alignment.Center,
        ) {
            boxContent()
        }
    }
}

/**
 * 9. MadarAnimatedCheckmark — one-shot self-drawing checkmark via PathMeasure, honoring reduceMotion.
 */
@Composable
fun MadarAnimatedCheckmark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = MadarThemeTokens.colors.success,
    containerColor: Color = MadarThemeTokens.colors.successContainer,
    animKey: Any? = Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val progress = remember(animKey) { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(animKey, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MadarMotionDefaults.SlowDurationMs,
                    easing = MadarMotionDefaults.EnterEasing,
                ),
            )
        }
    }

    Canvas(modifier = modifier.size(size)) {
        drawCircle(
            color = containerColor,
            radius = this.size.minDimension / 2f,
        )
        val fullPath = Path().apply {
            moveTo(this@Canvas.size.width * 0.27f, this@Canvas.size.height * 0.52f)
            lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.68f)
            lineTo(this@Canvas.size.width * 0.74f, this@Canvas.size.height * 0.34f)
        }
        val measure = PathMeasure().apply { setPath(fullPath, false) }
        val drawnPath = Path()
        measure.getSegment(
            startDistance = 0f,
            stopDistance = measure.length * progress.value,
            destination = drawnPath,
            startWithMoveTo = true,
        )
        drawPath(
            path = drawnPath,
            color = tint,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

