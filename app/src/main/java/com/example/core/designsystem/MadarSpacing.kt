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
    val card: Dp = 12.dp
    val chip: Dp = 999.dp
    val bottomSheet: Dp = 20.dp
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
    val chip: Shape = RoundedCornerShape(MadarRadius.chip),
    val bottomSheet: Shape = RoundedCornerShape(
        topStart = MadarRadius.bottomSheet,
        topEnd = MadarRadius.bottomSheet,
    ),
    // Unified aliases so existing components adhere strictly to 12 / 999 / 20 dp radii
    val hairlineBlock: Shape = RoundedCornerShape(MadarRadius.card),
    val editorialCard: Shape = RoundedCornerShape(MadarRadius.card),
    val asymmetricHero: Shape = RoundedCornerShape(MadarRadius.card),
    val ledgerContainer: Shape = RoundedCornerShape(MadarRadius.card),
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
