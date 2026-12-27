package com.example.presentation.screens.student.cosmic

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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

val CosmicTypography = Typography(
    displayLarge = BaseTabular.copy(
        fontSize = 36.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = BaseTabular.copy(
        fontSize = 30.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.ExtraBold,
    ),
    displaySmall = BaseTabular.copy(
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineLarge = BaseTabular.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.ExtraBold,
    ),
    headlineMedium = BaseTabular.copy(
        fontSize = 21.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = BaseTabular.copy(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = BaseTabular.copy(
        fontSize = 17.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = BaseTabular.copy(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = BaseTabular.copy(
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = BaseTabular.copy(
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = BaseTabular.copy(
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = BaseTabular.copy(
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = BaseTabular.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelMedium = BaseTabular.copy(
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = BaseTabular.copy(
        fontSize = 10.5.sp,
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
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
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
