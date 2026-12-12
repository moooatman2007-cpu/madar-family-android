package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class MadarSpacingTokens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 22.dp,
    val cardPadding: Dp = 16.dp,
    val minTouchTarget: Dp = 48.dp,
    val hairlineThickness: Dp = 1.dp,
)

@Immutable
data class MadarEditorialShapes(
    val hairlineBlock: Shape = RoundedCornerShape(18.dp),
    val editorialCard: Shape = RoundedCornerShape(22.dp),
    val asymmetricHero: Shape = RoundedCornerShape(
        topStart = 30.dp,
        topEnd = 14.dp,
        bottomStart = 14.dp,
        bottomEnd = 30.dp,
    ),
    val ledgerContainer: Shape = RoundedCornerShape(16.dp),
    val modalSheet: Shape = RoundedCornerShape(30.dp),
    val pill: Shape = RoundedCornerShape(50),
)

val LocalMadarSpacing = staticCompositionLocalOf { MadarSpacingTokens() }
val LocalMadarShapes = staticCompositionLocalOf { MadarEditorialShapes() }

object MadarSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val screenHorizontal = 16.dp
    val sectionGap = 22.dp
    val cardPadding = 16.dp
    val minTouchTarget = 48.dp
    val hairlineThickness = 1.dp
}

val MadarShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
