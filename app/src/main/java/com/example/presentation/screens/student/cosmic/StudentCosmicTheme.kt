package com.example.presentation.screens.student.cosmic

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import com.example.R
import com.example.core.designsystem.DarkExtendedColors
import com.example.core.designsystem.LocalMadarColors

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Exact Cosmic / Orbital palette for the Student Portal only.
 * Parent Portal remains completely untouched.
 */
object CosmicPalette {
    val BgTop = Color(0xFF1B2150)
    val BgMid = Color(0xFF0E122B)
    val BgBottom = Color(0xFF070914)

    val Surface = Color(0xFF11152B)
    val SurfaceElevated = Color(0xFF171D38)
    val SurfaceMuted = Color(0xFF0C1022)
    val Border = Color(0xFF39406A)
    val BorderSubtle = Color(0xFF262C4E)

    val TextPrimary = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFA9B1D6)
    val TextOnBright = Color(0xFF070914)

    val Lime = Color(0xFFD2FF4D)
    val LimeContainer = Color(0xFF263310)
    val Cyan = Color(0xFF5CE1FF)
    val CyanContainer = Color(0xFF0F2C3D)
    val Gold = Color(0xFFFFC457)
    val GoldDeep = Color(0xFFFF9A2E)
    val GoldContainer = Color(0xFF382910)
    val Pink = Color(0xFFFF8FA8)
    val PinkContainer = Color(0xFF3B1B28)

    val StarBright = Color(0xFFE6ECFF)
    val StarSoft = Color(0xFF8C98C8)
}

val AlexandriaFontFamily = FontFamily(
    Font(R.font.alexandria, FontWeight.Normal),
    Font(R.font.alexandria, FontWeight.Medium),
    Font(R.font.alexandria, FontWeight.SemiBold),
    Font(R.font.alexandria, FontWeight.Bold),
    Font(R.font.alexandria, FontWeight.ExtraBold),
)

private val BaseTabular = TextStyle(
    fontFamily = AlexandriaFontFamily,
    fontFeatureSettings = "tnum",
)

/**
 * Single source of truth for all compact Student Portal dimensions.
 * Parent Portal remains completely untouched.
 */
object CosmicDimensions {
    // Typography
    val BigScoreSp = 48.sp
    val DisplayMediumSp = 28.sp
    val DisplaySmallSp = 22.sp
    val ScreenTitleSp = 19.sp
    val HeadlineMediumSp = 17.sp
    val HeadlineSmallSp = 16.sp
    val TitleLargeSp = 16.sp
    val CardTitleSp = 15.sp
    val TitleSmallSp = 13.sp
    val BodyLargeSp = 13.sp
    val BodySp = 12.5.sp
    val BodySmallSp = 12.sp
    val LabelLargeSp = 12.5.sp
    val LabelMediumSp = 12.sp
    val LabelSmallSp = 10.5.sp

    // Screen & Card Spacing / Radii
    val ScreenHorizontalPadding = 12.dp
    val TopBarVerticalPadding = 6.dp
    val TopBarGap = 8.dp
    val CardPadding = 12.dp
    val CardPaddingValues = PaddingValues(12.dp)
    val CardGap = 9.dp
    val CardGapTight = 8.dp
    val SectionGap = 10.dp
    val FilterGap = 6.dp
    val CardCorner = 18.dp
    val SmallCorner = 12.dp
    val LargeCorner = 22.dp
    val ExtraLargeCorner = 26.dp
    val PillCorner = 999.dp

    // Controls: 36dp visual height with >= 44dp (48dp) accessible touch target
    val ControlVisualHeight = 36.dp
    val ControlTouchTarget = 48.dp
    val ControlHorizontalPadding = 14.dp
    val ControlVerticalPadding = 6.dp
    val ChipHorizontalPadding = 12.dp
    val ChipVerticalPadding = 6.dp
    val IconButtonVisualSize = 36.dp
    val IconButtonTouchTarget = 48.dp
    val SearchBarVisualHeight = 38.dp
    val BadgeHorizontalPadding = 8.dp
    val BadgeVerticalPadding = 2.dp

    // Bottom Navigation Bar (compact height, badge stacked cleanly above label)
    val BottomBarVisualHeight = 46.dp
    val BottomBarHorizontalPadding = 10.dp
    val BottomBarVerticalPadding = 6.dp
    val BottomBarInnerHorizontalPadding = 5.dp
    val BottomBarInnerVerticalPadding = 3.dp
    val BottomBarItemVerticalPadding = 2.dp
    val BottomBarClearance = 82.dp
    val BottomBarBadgeHeight = 15.dp

    // Hero / Orbit visual bounds (tuned for 360dp width)
    val HeroStageMax = 304.dp
    val HeroRingSize = 166.dp
    val HeroRingLargeSize = 184.dp
    val HeroSunSize = 142.dp
    val EmptyPlanetSize = 112.dp
    val CompactWidthBreakpoint = 340.dp
    val LargeFontScaleBreakpoint = 1.25f
}

val CosmicTypography = Typography(
    displayLarge = BaseTabular.copy(
        fontSize = CosmicDimensions.BigScoreSp,
        lineHeight = 52.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.0).sp,
    ),
    displayMedium = BaseTabular.copy(
        fontSize = CosmicDimensions.DisplayMediumSp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.ExtraBold,
    ),
    displaySmall = BaseTabular.copy(
        fontSize = CosmicDimensions.DisplaySmallSp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineLarge = BaseTabular.copy(
        fontSize = CosmicDimensions.ScreenTitleSp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.ExtraBold,
    ),
    headlineMedium = BaseTabular.copy(
        fontSize = CosmicDimensions.HeadlineMediumSp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = BaseTabular.copy(
        fontSize = CosmicDimensions.HeadlineSmallSp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = BaseTabular.copy(
        fontSize = CosmicDimensions.TitleLargeSp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = BaseTabular.copy(
        fontSize = CosmicDimensions.CardTitleSp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = BaseTabular.copy(
        fontSize = CosmicDimensions.TitleSmallSp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = BaseTabular.copy(
        fontSize = CosmicDimensions.BodyLargeSp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = BaseTabular.copy(
        fontSize = CosmicDimensions.BodySp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = BaseTabular.copy(
        fontSize = CosmicDimensions.BodySmallSp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = BaseTabular.copy(
        fontSize = CosmicDimensions.LabelLargeSp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelMedium = BaseTabular.copy(
        fontSize = CosmicDimensions.LabelMediumSp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = BaseTabular.copy(
        fontSize = CosmicDimensions.LabelSmallSp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

val StudentCosmicColorScheme: ColorScheme = darkColorScheme(
    primary = CosmicPalette.Lime,
    onPrimary = CosmicPalette.TextOnBright,
    primaryContainer = CosmicPalette.LimeContainer,
    onPrimaryContainer = CosmicPalette.Lime,
    secondary = CosmicPalette.Cyan,
    onSecondary = CosmicPalette.TextOnBright,
    secondaryContainer = CosmicPalette.CyanContainer,
    onSecondaryContainer = CosmicPalette.Cyan,
    tertiary = CosmicPalette.Gold,
    onTertiary = CosmicPalette.TextOnBright,
    tertiaryContainer = CosmicPalette.GoldContainer,
    onTertiaryContainer = CosmicPalette.Gold,
    background = CosmicPalette.BgBottom,
    onBackground = CosmicPalette.TextPrimary,
    surface = CosmicPalette.Surface,
    onSurface = CosmicPalette.TextPrimary,
    surfaceVariant = CosmicPalette.SurfaceElevated,
    onSurfaceVariant = CosmicPalette.TextSecondary,
    outline = CosmicPalette.Border,
    outlineVariant = CosmicPalette.BorderSubtle,
    error = CosmicPalette.Pink,
    onError = CosmicPalette.TextOnBright,
    errorContainer = CosmicPalette.PinkContainer,
    onErrorContainer = CosmicPalette.Pink,
)

private val CosmicShapes = Shapes(
    small = RoundedCornerShape(CosmicDimensions.SmallCorner),
    medium = RoundedCornerShape(CosmicDimensions.CardCorner),
    large = RoundedCornerShape(CosmicDimensions.LargeCorner),
    extraLarge = RoundedCornerShape(CosmicDimensions.ExtraLargeCorner),
)

private val CosmicExtendedColors = DarkExtendedColors.copy(
    primary = CosmicPalette.Lime,
    primaryContainer = CosmicPalette.LimeContainer,
    onPrimaryContainer = CosmicPalette.Lime,
    navyHeading = CosmicPalette.TextPrimary,
    hairline = CosmicPalette.BorderSubtle,
    hairlineStrong = CosmicPalette.Border,
    linenSurface = CosmicPalette.SurfaceElevated,
    success = CosmicPalette.Lime,
    onSuccess = CosmicPalette.TextOnBright,
    successContainer = CosmicPalette.LimeContainer,
    onSuccessContainer = CosmicPalette.Lime,
    warning = CosmicPalette.Gold,
    onWarning = CosmicPalette.TextOnBright,
    warningContainer = CosmicPalette.GoldContainer,
    onWarningContainer = CosmicPalette.Gold,
    error = CosmicPalette.Pink,
    onError = CosmicPalette.TextOnBright,
    errorContainer = CosmicPalette.PinkContainer,
    onErrorContainer = CosmicPalette.Pink,
    infoContainer = CosmicPalette.CyanContainer,
    onInfoContainer = CosmicPalette.Cyan,
)

@Composable
fun StudentCosmicTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(
        LocalMadarColors provides CosmicExtendedColors,
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        MaterialTheme(
            colorScheme = StudentCosmicColorScheme,
            typography = CosmicTypography,
            shapes = CosmicShapes,
            content = content,
        )
    }
}
