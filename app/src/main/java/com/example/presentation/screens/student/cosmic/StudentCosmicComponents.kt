package com.example.presentation.screens.student.cosmic

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ScreenUiState

private data class StarPoint(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val alpha: Float,
    val twinkleGroup: Int,
)

private fun buildDeterministicStars(count: Int = 46): List<StarPoint> {
    var seed = 0x5A17C3L
    fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L) and 0x7FFFFFFFFFFFFFFFL
        return ((seed ushr 33).toFloat() / 0x3FFFFFFFL.toFloat()).coerceIn(0f, 1f)
    }
    return List(count) { idx ->
        StarPoint(
            xFraction = nextFloat(),
            yFraction = nextFloat(),
            radiusDp = 0.7f + nextFloat() * 1.4f,
            alpha = 0.18f + nextFloat() * 0.48f,
            twinkleGroup = idx % 3,
        )
    }
}

/**
 * Full-bleed radial cosmic sky (#1B2150 -> #070914) with subtle deterministic stars.
 * Stops twinkle animation completely when system reduce-motion is enabled.
 */
@Composable
fun CosmicBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val stars = remember { buildDeterministicStars(48) }
    val reduceMotion = MadarThemeTokens.reduceMotion
    val twinklePhase = if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = "cosmic_stars")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "star_twinkle",
        )
        anim
    } else {
        0.5f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CosmicPalette.BgBottom),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radialCenter = Offset(size.width * 0.5f, size.height * 0.24f)
            val radialRadius = maxOf(size.width, size.height) * 0.85f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CosmicPalette.BgTop,
                        CosmicPalette.BgMid,
                        CosmicPalette.BgBottom,
                    ),
                    center = radialCenter,
                    radius = radialRadius,
                ),
            )
            stars.forEach { star ->
                val pulse = when (star.twinkleGroup) {
                    0 -> 0.72f + 0.28f * twinklePhase
                    1 -> 1.0f - 0.26f * twinklePhase
                    else -> 0.88f
                }
                val color = if (star.radiusDp > 1.55f) CosmicPalette.StarBright else CosmicPalette.StarSoft
                drawCircle(
                    color = color.copy(alpha = (star.alpha * pulse).coerceIn(0.08f, 0.75f)),
                    radius = star.radiusDp.dp.toPx(),
                    center = Offset(size.width * star.xFraction, size.height * star.yFraction),
                )
            }
        }
        content()
    }
}

/**
 * Circular 36dp visual outlined back button with 48dp accessible touch target.
 */
@Composable
fun CosmicBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "top_bar_back",
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(CosmicDimensions.IconButtonTouchTarget)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = CosmicPalette.Surface,
            border = BorderStroke(1.dp, CosmicPalette.Border),
            modifier = Modifier
                .size(CosmicDimensions.IconButtonVisualSize)
                .clip(CircleShape)
                .indication(interactionSource, ripple(bounded = true, color = CosmicPalette.TextPrimary.copy(alpha = 0.2f)))
                .background(CosmicPalette.Surface, CircleShape),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = CosmicPalette.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun CosmicIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CosmicPalette.TextPrimary,
    borderColor: Color = CosmicPalette.Border,
    badgeCount: Int = 0,
    testTag: String? = null,
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = taggedModifier
            .size(CosmicDimensions.IconButtonTouchTarget)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = CosmicPalette.Surface,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .size(CosmicDimensions.IconButtonVisualSize)
                .clip(CircleShape)
                .indication(interactionSource, ripple(bounded = true, color = tint.copy(alpha = 0.2f))),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(CosmicPalette.Pink)
                    .border(1.5.dp, CosmicPalette.BgBottom, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "\u20669+\u2069" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
                    color = CosmicPalette.TextOnBright,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun CosmicTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = CosmicDimensions.ScreenHorizontalPadding,
                vertical = CosmicDimensions.TopBarVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.TopBarGap),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = CosmicPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            actions()
            if (showBack) {
                CosmicBackButton(onClick = onBackClick)
            }
        }
    }
}

/**
 * Glowing sun centerpiece used in Home, Results, and Chat hubs.
 */
@Composable
fun CosmicSunNode(
    size: Dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    glowColor: Color = CosmicPalette.Gold,
    coreBrush: Brush = Brush.radialGradient(
        colors = listOf(Color(0xFFFFE082), CosmicPalette.Gold, CosmicPalette.GoldDeep),
    ),
    content: @Composable BoxScope.() -> Unit,
) {
    val clickableMod = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = CosmicPalette.TextOnBright.copy(alpha = 0.16f)),
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.42f),
                            glowColor.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        radius = this.size.minDimension * 0.78f,
                    ),
                    radius = this.size.minDimension * 0.78f,
                )
            }
            .then(clickableMod)
            .background(brush = coreBrush, shape = CircleShape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Orbiting planet node with high-contrast #F4F6FF text on #11152B fill and glowing colored border.
 */
@Composable
fun CosmicPlanetNode(
    title: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    size: Dp = 74.dp,
    filledAccent: Boolean = false,
    dashedBorder: Boolean = false,
    testTag: String? = null,
) {
    val bgColor = if (filledAccent) accentColor else CosmicPalette.Surface
    val contentColor = if (filledAccent) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary
    val subColor = if (filledAccent) CosmicPalette.TextOnBright.copy(alpha = 0.85f) else accentColor
    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier

    Box(
        modifier = taggedMod
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .size(size)
            .drawBehind {
                // Soft outer orbital glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (filledAccent) 0.50f else 0.28f),
                            Color.Transparent,
                        ),
                        radius = this.size.minDimension * 0.72f,
                    ),
                    radius = this.size.minDimension * 0.72f,
                )
            }
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = accentColor.copy(alpha = 0.24f)),
                onClick = onClick,
            )
            .drawBehind {
                val strokeWidth = if (filledAccent) 0f else 1.8.dp.toPx()
                if (strokeWidth > 0f) {
                    drawCircle(
                        color = accentColor,
                        radius = (this.size.minDimension - strokeWidth) / 2f,
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = if (dashedBorder) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                        ),
                    )
                }
            }
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null && subtitle.isNullOrBlank()) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (filledAccent) CosmicPalette.TextOnBright else accentColor,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.height(2.dp))
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                    color = subColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (size >= 80.dp) 10.5.sp else 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 12.sp,
                ),
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun CosmicCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = CosmicPalette.Border,
    containerColor: Color = CosmicPalette.Surface,
    cornerRadius: Dp = CosmicDimensions.CardCorner,
    contentPadding: PaddingValues = CosmicDimensions.CardPaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun CosmicPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    containerColor: Color = if (isPrimary) CosmicPalette.Lime else CosmicPalette.Surface,
    contentColor: Color = if (isPrimary) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
    borderColor: Color = if (isPrimary) Color.Transparent else CosmicPalette.Border,
    testTag: String? = null,
) {
    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier
    val effectiveContainer = if (enabled) containerColor else CosmicPalette.SurfaceElevated
    val effectiveContent = if (enabled) contentColor else CosmicPalette.TextSecondary.copy(alpha = 0.6f)
    val pillShape = RoundedCornerShape(CosmicDimensions.PillCorner)
    val verticalTouchInset = ((CosmicDimensions.ControlTouchTarget - CosmicDimensions.ControlVisualHeight) / 2).coerceAtLeast(0.dp)
    val interactionSource = remember { MutableInteractionSource() }

    // Outer Box reserves >= 44dp (48dp) touch target; propagateMinConstraints preserves fillMaxWidth()
    // while verticalTouchInset shrinks the visible pill cleanly to 36dp.
    Box(
        modifier = taggedMod
            .defaultMinSize(
                minWidth = CosmicDimensions.ControlTouchTarget,
                minHeight = CosmicDimensions.ControlTouchTarget,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = verticalTouchInset),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        Surface(
            shape = pillShape,
            color = effectiveContainer,
            border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
            modifier = Modifier
                .heightIn(min = CosmicDimensions.ControlVisualHeight)
                .clip(pillShape)
                .indication(interactionSource, ripple(bounded = true, color = effectiveContent.copy(alpha = 0.2f))),
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = CosmicDimensions.ControlHorizontalPadding,
                    vertical = CosmicDimensions.ControlVerticalPadding,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = effectiveContent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = effectiveContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CosmicFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = CosmicPalette.Lime,
    testTag: String? = null,
) {
    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier
    val pillShape = RoundedCornerShape(CosmicDimensions.PillCorner)
    val verticalTouchInset = ((CosmicDimensions.ControlTouchTarget - CosmicDimensions.ControlVisualHeight) / 2).coerceAtLeast(0.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = taggedMod
            .defaultMinSize(
                minWidth = CosmicDimensions.ControlTouchTarget,
                minHeight = CosmicDimensions.ControlTouchTarget,
            )
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = verticalTouchInset),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = pillShape,
            color = if (selected) selectedColor else CosmicPalette.Surface,
            border = if (selected) null else BorderStroke(1.dp, CosmicPalette.Border),
            modifier = Modifier
                .heightIn(min = CosmicDimensions.ControlVisualHeight)
                .clip(pillShape)
                .indication(interactionSource, ripple(bounded = true, color = (if (selected) CosmicPalette.TextOnBright else selectedColor).copy(alpha = 0.2f))),
        ) {
            Box(
                modifier = Modifier.padding(
                    horizontal = CosmicDimensions.ChipHorizontalPadding,
                    vertical = CosmicDimensions.ChipVerticalPadding,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (selected) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CosmicSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier
    Surface(
        shape = RoundedCornerShape(CosmicDimensions.PillCorner),
        color = CosmicPalette.Surface,
        border = BorderStroke(1.dp, CosmicPalette.Border),
        modifier = taggedMod
            .fillMaxWidth()
            .heightIn(min = CosmicDimensions.SearchBarVisualHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = CosmicPalette.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = CosmicPalette.TextPrimary),
                    cursorBrush = SolidColor(CosmicPalette.Lime),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(CosmicDimensions.IconButtonTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "مسح البحث",
                        tint = CosmicPalette.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CosmicBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(CosmicDimensions.PillCorner),
        color = if (filled) accentColor else accentColor.copy(alpha = 0.14f),
        border = if (filled) null else BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (filled) CosmicPalette.TextOnBright else accentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = CosmicDimensions.BadgeHorizontalPadding,
                vertical = CosmicDimensions.BadgeVerticalPadding,
            ),
        )
    }
}

@Composable
fun <T> CosmicScreenStateView(
    state: ScreenUiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyTitle: String = "فضاءك فاضي",
    emptySubtitle: String = "مفيش عناصر هنا دلوقتي.",
    onSuccess: @Composable (T) -> Unit,
) {
    when (state) {
        ScreenUiState.Loading -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    color = CosmicPalette.Lime,
                    trackColor = CosmicPalette.BorderSubtle,
                    strokeWidth = 3.dp,
                )
                Text(
                    text = "جارٍ التحميل...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicPalette.TextSecondary,
                )
            }
        }
        is ScreenUiState.NoInternet -> {
            CosmicEmptyOrErrorCard(
                modifier = modifier,
                icon = Icons.Rounded.CloudOff,
                accentColor = CosmicPalette.Gold,
                title = "لا يوجد اتصال بالإنترنت",
                subtitle = state.description,
                actionLabel = "إعادة المحاولة",
                onAction = onRetry,
            )
        }
        is ScreenUiState.Error -> {
            CosmicEmptyOrErrorCard(
                modifier = modifier,
                icon = Icons.Rounded.ErrorOutline,
                accentColor = CosmicPalette.Pink,
                title = state.title.ifBlank { "تعذّر تحميل البيانات" },
                subtitle = state.description,
                actionLabel = "إعادة المحاولة",
                onAction = onRetry,
            )
        }
        is ScreenUiState.Empty -> {
            CosmicEmptyOrErrorCard(
                modifier = modifier,
                icon = Icons.Rounded.Refresh,
                accentColor = CosmicPalette.Cyan,
                title = state.title.ifBlank { emptyTitle },
                subtitle = state.description.ifBlank { emptySubtitle },
                actionLabel = state.actionLabel,
                onAction = if (state.actionLabel != null) onRetry else null,
            )
        }
        is ScreenUiState.NoPermission -> {
            CosmicEmptyOrErrorCard(
                modifier = modifier,
                icon = Icons.Rounded.ErrorOutline,
                accentColor = CosmicPalette.Pink,
                title = "غير مصرح بالوصول",
                subtitle = state.description,
                actionLabel = "إعادة المحاولة",
                onAction = onRetry,
            )
        }
        is ScreenUiState.DataUnavailable -> {
            CosmicEmptyOrErrorCard(
                modifier = modifier,
                icon = Icons.Rounded.ErrorOutline,
                accentColor = CosmicPalette.Gold,
                title = state.title.ifBlank { "البيانات غير متاحة" },
                subtitle = state.description,
                actionLabel = "إعادة المحاولة",
                onAction = onRetry,
            )
        }
        is ScreenUiState.Success -> onSuccess(state.data)
    }
}

@Composable
fun CosmicEmptyOrErrorCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    CosmicCard(
        modifier = modifier,
        borderColor = accentColor.copy(alpha = 0.4f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = CosmicPalette.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicPalette.TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(2.dp))
                CosmicPillButton(
                    text = actionLabel,
                    onClick = onAction,
                    leadingIcon = Icons.Rounded.Refresh,
                )
            }
        }
    }
}

/**
 * Cosmic dashed-ring dark planet empty state matching News_776d1607 & Groups_f1187646.
 */
@Composable
fun CosmicEmptyPlanet(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    planetSize: Dp = CosmicDimensions.EmptyPlanetSize,
    accentGlow: Color = CosmicPalette.Cyan,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(planetSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.46f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CosmicPalette.BgBottom,
                            CosmicPalette.SurfaceMuted,
                            accentGlow.copy(alpha = 0.20f),
                        ),
                        center = c,
                        radius = r * 1.15f,
                    ),
                    radius = r,
                    center = c,
                )
                drawCircle(
                    color = CosmicPalette.TextSecondary.copy(alpha = 0.55f),
                    radius = r,
                    center = c,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                    ),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = CosmicPalette.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicPalette.TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            CosmicPillButton(
                text = actionLabel,
                onClick = onAction,
            )
        }
    }
}

/**
 * Cosmic OtpVisualColors matching Join_a688ef60 (dark #0C1022 boxes, #39406A borders, lime active).
 */
fun cosmicInviteOtpColors(): com.example.core.components.OtpVisualColors =
    com.example.core.components.OtpVisualColors(
        labelColor = CosmicPalette.TextPrimary,
        emptyBoxBackground = CosmicPalette.SurfaceMuted,
        filledBoxBackground = CosmicPalette.SurfaceElevated,
        activeBoxBackground = CosmicPalette.SurfaceElevated,
        errorBoxBackground = CosmicPalette.PinkContainer,
        successBoxBackground = CosmicPalette.LimeContainer,
        idleBorderColor = CosmicPalette.Border,
        filledBorderColor = CosmicPalette.Lime.copy(alpha = 0.7f),
        activeBorderColor = CosmicPalette.Lime,
        errorBorderColor = CosmicPalette.Pink,
        successBorderColor = CosmicPalette.Lime,
        textColor = CosmicPalette.TextPrimary,
        errorTextColor = CosmicPalette.Pink,
        successTextColor = CosmicPalette.Lime,
        helperTextColor = CosmicPalette.TextSecondary,
        cursorColor = CosmicPalette.Lime,
        separatorColor = CosmicPalette.Border,
        timerColor = CosmicPalette.TextSecondary,
        boxCornerRadius = 12.dp,
        idleBorderWidth = 1.dp,
        activeBorderWidth = 1.75.dp,
    )

