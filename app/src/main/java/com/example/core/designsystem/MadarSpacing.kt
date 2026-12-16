package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single Source of Truth for spacing, radii, and elevation across Madar Family.
 * Strict 4dp spacing scale: 4, 8, 12, 16, 24, 32 dp ONLY.
 */
object MadarRadius {
    val small: Dp = 8.dp
    val card: Dp = 12.dp
    val medium: Dp = 14.dp
    val navPill: Dp = 16.dp
    val input: Dp = 18.dp
    val segmentedTrack: Dp = 18.dp
    val segmentedPill: Dp = 14.dp
    val button: Dp = 20.dp
    val cardLarge: Dp = 20.dp
    val cardElevated: Dp = 22.dp
    val heroCard: Dp = 24.dp
    val bottomSheet: Dp = 20.dp
    val reactionBar: Dp = 28.dp
    val heroBottom: Dp = 36.dp
    val badge: Dp = 999.dp
    val chip: Dp = 999.dp
}

/**
 * Single Source of Truth for minimum component dimensions, icons, avatars, and breakpoints.
 * Prefer [heightIn(min = ...)] / [defaultMinSize(minHeight = ...)] over fixed heights so
 * layouts grow smoothly with Arabic typography and accessibility font scaling (1.0x–1.5x+).
 */
object MadarSizes {
    // Touch targets & interactive minimums
    val minTouchTarget: Dp = 48.dp
    val buttonPrimaryMinHeight: Dp = 52.dp
    val buttonSecondaryMinHeight: Dp = 50.dp
    val buttonTextMinHeight: Dp = 48.dp
    val chipMinHeight: Dp = 48.dp
    val compactChipMinHeight: Dp = 54.dp
    val listRowMinHeight: Dp = 56.dp
    val textFieldMinHeight: Dp = 54.dp
    val reactionEmojiSize: Dp = 44.dp

    // Navigation & bars
    val topBarMinHeight: Dp = 64.dp
    val bottomBarMinHeight: Dp = 64.dp
    val bottomBarItemMinHeight: Dp = 56.dp
    val segmentedTabMinHeight: Dp = 48.dp
    val segmentedTabMinWidth: Dp = 72.dp
    val segmentedTabWideMinWidth: Dp = 88.dp
    val segmentedTabMaxWidth: Dp = 128.dp

    // Cards & tiles
    val homeKpiMinHeight: Dp = 84.dp
    val statTileMinHeight: Dp = 96.dp
    val homeTileMinHeight: Dp = 104.dp
    val compactCardMinWidth: Dp = 212.dp
    val compactCardMaxWidth: Dp = 280.dp
    val scheduleTimeColumnMinWidth: Dp = 76.dp
    val scheduleTimeColumnMaxWidth: Dp = 120.dp
    val onboardingImageMinHeight: Dp = 180.dp
    val onboardingImageMaxHeight: Dp = 250.dp
    val bottomBarClearance: Dp = 88.dp

    // OTP / code boxes
    val otpBoxMinWidth: Dp = 40.dp
    val otpBoxMaxWidth: Dp = 56.dp
    val otpBoxMinHeight: Dp = 48.dp
    val otpBoxMaxHeight: Dp = 64.dp

    // Icons, avatars, indicators
    val dotSm: Dp = 6.dp
    val dotMd: Dp = 8.dp
    val iconXs: Dp = 14.dp
    val iconSm: Dp = 16.dp
    val iconMd: Dp = 18.dp
    val iconLg: Dp = 20.dp
    val iconXl: Dp = 22.dp
    val icon2xl: Dp = 24.dp
    val iconHero: Dp = 28.dp
    val avatarXs: Dp = 32.dp
    val avatarSm: Dp = 36.dp
    val avatarMd: Dp = 40.dp
    val avatarLg: Dp = 44.dp
    val avatarXl: Dp = 48.dp
    val avatar2xl: Dp = 52.dp
    val statusRingSm: Dp = 48.dp
    val statusRingLg: Dp = 80.dp

    // Responsive width breakpoints & containers
    val compactWidthBreakpoint: Dp = 360.dp
    val expandedWidthBreakpoint: Dp = 600.dp
    val maxFormWidth: Dp = 520.dp
    val maxContentWidth: Dp = 600.dp
}

object MadarElevation {
    val none: Dp = 0.dp
    val card: Dp = 0.dp
    val bottomBar: Dp = 8.dp
    val fab: Dp = 6.dp
    val bottomSheet: Dp = 8.dp
}

@Immutable
data class MadarSpacingTokens(
    val space4: Dp = 4.dp,
    val space8: Dp = 8.dp,
    val space12: Dp = 12.dp,
    val space16: Dp = 16.dp,
    val space24: Dp = 24.dp,
    val space32: Dp = 32.dp,
    // Semantic spacing slots mapped strictly to the 4dp scale
    val screenHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 24.dp,
    val cardPadding: Dp = 16.dp,
    val itemGap: Dp = 12.dp,
    val compactGap: Dp = 8.dp,
    val minTouchTarget: Dp = 48.dp,
    val hairlineThickness: Dp = 1.dp,
    // Legacy aliases mapped strictly to the 4dp scale
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class MadarEditorialShapes(
    val card: Shape = RoundedCornerShape(MadarRadius.card),
    val cardLarge: Shape = RoundedCornerShape(MadarRadius.cardLarge),
    val heroCard: Shape = RoundedCornerShape(MadarRadius.heroCard),
    val chip: Shape = RoundedCornerShape(MadarRadius.chip),
    val bottomSheet: Shape = RoundedCornerShape(
        topStart = MadarRadius.bottomSheet,
        topEnd = MadarRadius.bottomSheet,
    ),
    val hairlineBlock: Shape = RoundedCornerShape(MadarRadius.cardLarge),
    val editorialCard: Shape = RoundedCornerShape(MadarRadius.cardLarge),
    val asymmetricHero: Shape = RoundedCornerShape(MadarRadius.heroCard),
    val ledgerContainer: Shape = RoundedCornerShape(MadarRadius.cardLarge),
    val modalSheet: Shape = RoundedCornerShape(MadarRadius.bottomSheet),
    val pill: Shape = RoundedCornerShape(MadarRadius.chip),
)

val LocalMadarSpacing = staticCompositionLocalOf { MadarSpacingTokens() }
val LocalMadarShapes = staticCompositionLocalOf { MadarEditorialShapes() }

object MadarSpacing {
    val space4: Dp = 4.dp
    val space8: Dp = 8.dp
    val space12: Dp = 12.dp
    val space16: Dp = 16.dp
    val space24: Dp = 24.dp
    val space32: Dp = 32.dp

    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val screenHorizontal: Dp = 16.dp
    val sectionGap: Dp = 24.dp
    val cardPadding: Dp = 16.dp
    val minTouchTarget: Dp = 48.dp
    val hairlineThickness: Dp = 1.dp
}

val MadarShapes = Shapes(
    extraSmall = RoundedCornerShape(MadarRadius.card),
    small = RoundedCornerShape(MadarRadius.card),
    medium = RoundedCornerShape(MadarRadius.card),
    large = RoundedCornerShape(MadarRadius.bottomSheet),
    extraLarge = RoundedCornerShape(MadarRadius.bottomSheet),
)
