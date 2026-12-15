package com.example.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * MADAR FAMILY — Semantic Color System (Light & Dark)
 *
 * Meaningful colors ONLY (WCAG AA >= 4.5:1 on every foreground/background pair):
 *  - Primary (Indigo): brand & active selection only
 *  - Success (Teal/Green): present / paid / all clear
 *  - Warning (Amber): upcoming deadline / needs attention
 *  - Error (Red): absent / overdue / problem
 *  - Neutral (Slate): surfaces, borders, text, non-alert metadata
 */
enum class MadarSemanticTone {
    PRIMARY,
    SUCCESS,
    WARNING,
    ERROR,
    NEUTRAL,
}

object MadarPalette {
    // Neutral Slate — Light
    val SlateBgLight = Color(0xFFF8FAFC)         // App background
    val SlateSurfaceLight = Color(0xFFFFFFFF)    // Card / bar surface
    val SlateTonalLight = Color(0xFFF1F5F9)      // Tonal container / subtle fill
    val SlateBorderLight = Color(0xFFE2E8F0)     // Hairline divider
    val SlateBorderStrongLight = Color(0xFFCBD5E1) // Outline variant (1dp card border)
    val SlateInkLight = Color(0xFF0F172A)        // 17.8:1 on white
    val SlateMutedLight = Color(0xFF475569)      // 7.4:1 on white, 7.0:1 on #F8FAFC

    // Neutral Slate — Dark
    val SlateBgDark = Color(0xFF0B1120)          // App background
    val SlateSurfaceDark = Color(0xFF111827)     // Card / bar surface
    val SlateTonalDark = Color(0xFF1E293B)       // Tonal container / subtle fill
    val SlateBorderDark = Color(0xFF1F2937)      // Hairline divider
    val SlateBorderStrongDark = Color(0xFF334155) // Outline variant (1dp card border)
    val SlateInkDark = Color(0xFFF8FAFC)         // 16.4:1 on #111827
    val SlateMutedDark = Color(0xFF94A3B8)       // 6.3:1 on #111827

    // Primary (Indigo) — brand & active state ONLY
    val IndigoPrimaryLight = Color(0xFF4338CA)   // 8.1:1 with white
    val IndigoContainerLight = Color(0xFFEEF2FF)
    val IndigoOnContainerLight = Color(0xFF312E81) // 10.6:1 on IndigoContainerLight
    val IndigoPrimaryDark = Color(0xFF818CF8)    // 6.3:1 on dark surface
    val IndigoOnPrimaryDark = Color(0xFF0F172A)  // 6.3:1 on IndigoPrimaryDark
    val IndigoContainerDark = Color(0xFF1E1B4B)
    val IndigoOnContainerDark = Color(0xFFE0E7FF) // 12.1:1 on IndigoContainerDark

    // Success (Teal/Green) — present / paid / all clear
    val SuccessLight = Color(0xFF0F766E)         // 5.4:1 with white
    val SuccessContainerLight = Color(0xFFECFDF5)
    val SuccessOnContainerLight = Color(0xFF065F46) // 7.4:1 on SuccessContainerLight
    val SuccessBorderLight = Color(0xFFA7F3D0)
    val SuccessDark = Color(0xFF2DD4BF)          // 10.1:1 on dark surface
    val SuccessOnDark = Color(0xFF042F2E)
    val SuccessContainerDark = Color(0xFF042F2E)
    val SuccessOnContainerDark = Color(0xFFCCFBF1) // 12.4:1 on SuccessContainerDark
    val SuccessBorderDark = Color(0xFF0F766E)

    // Warning (Amber) — upcoming deadline / needs attention
    val WarningLight = Color(0xFFB45309)         // 5.02:1 with white
    val WarningContainerLight = Color(0xFFFFFBEB)
    val WarningOnContainerLight = Color(0xFF92400E) // 6.7:1 on WarningContainerLight
    val WarningBorderLight = Color(0xFFFDE68A)
    val WarningDark = Color(0xFFFBBF24)          // 11.4:1 on dark surface
    val WarningOnDark = Color(0xFF281502)
    val WarningContainerDark = Color(0xFF3B1D04)
    val WarningOnContainerDark = Color(0xFFFEF3C7) // 12.7:1 on WarningContainerDark
    val WarningBorderDark = Color(0xFFB45309)

    // Error (Red) — absent / overdue / problem
    val ErrorLight = Color(0xFFDC2626)           // 4.83:1 with white
    val ErrorContainerLight = Color(0xFFFEF2F2)
    val ErrorOnContainerLight = Color(0xFF991B1B) // 7.8:1 on ErrorContainerLight
    val ErrorBorderLight = Color(0xFFFECACA)
    val ErrorDark = Color(0xFFF87171)            // 7.0:1 on dark surface
    val ErrorOnDark = Color(0xFF2D0A0A)
    val ErrorContainerDark = Color(0xFF450A0A)
    val ErrorOnContainerDark = Color(0xFFFEE2E2) // 11.9:1 on ErrorContainerDark
    val ErrorBorderDark = Color(0xFFB91C1C)

    // Legacy / Compatibility aliases preserved for Auth & existing screens
    val WarmChalk = SlateBgLight
    val EditorialPaper = SlateSurfaceLight
    val WarmLinen = SlateTonalLight
    val HairlineLight = SlateBorderLight
    val HairlineStrongLight = SlateBorderStrongLight
    val DeepInk = SlateInkLight
    val MutedInk = SlateMutedLight

    val GraphiteBase = SlateBgDark
    val GraphiteSurface = SlateSurfaceDark
    val GraphiteRaised = SlateTonalDark
    val GraphiteHairline = SlateBorderDark
    val GraphiteHairlineStrong = SlateBorderStrongDark
    val ChalkInk = SlateInkDark
    val SlateMist = SlateMutedDark

    val Cobalt = IndigoPrimaryLight
    val CobaltDeep = IndigoOnContainerLight
    val CobaltInteractive = IndigoPrimaryLight
    val CobaltSoftBg = IndigoContainerLight
    val CobaltSoftText = IndigoOnContainerLight
    val CobaltDarkGlow = IndigoPrimaryDark
    val CobaltDarkBg = IndigoContainerDark

    val Mineral = SuccessLight
    val MineralDark = SuccessOnContainerLight
    val MineralSoftBg = SuccessContainerLight
    val MineralBorder = SuccessBorderLight
    val MineralSoftText = SuccessOnContainerLight
    val MineralGlow = SuccessDark

    val HeroStartLight = IndigoPrimaryLight
    val HeroMidLight = Color(0xFF3730A3)
    val HeroEndLight = SuccessLight

    val HeroStartDark = Color(0xFF28246E)
    val HeroMidDark = Color(0xFF1E1B4B)
    val HeroEndDark = Color(0xFF064E48)

    val Citrus = WarningLight
    val CitrusWash = WarningContainerLight
    val CitrusBorder = WarningBorderLight
    val CitrusText = WarningOnContainerLight
    val CitrusGlow = WarningDark

    val Terracotta = ErrorLight
    val TerracottaSoftBg = ErrorContainerLight
    val TerracottaBorder = ErrorBorderLight
    val TerracottaText = ErrorOnContainerLight
    val TerracottaGlow = ErrorDark

    val DeepNavy = Cobalt
    val DeepNavyLight = CobaltInteractive
    val DeepNavyContainer = CobaltSoftBg
    val Teal = Mineral
    val TealDark = MineralDark
    val TealContainer = MineralSoftBg
    val TealBright = MineralGlow
    val NavyBright = CobaltDarkGlow

    val SoftMintBg = SuccessContainerLight
    val SoftMintBorder = SuccessBorderLight
    val SoftMintText = SuccessOnContainerLight

    val WarmAmber = WarningLight
    val WarmAmberBg = WarningContainerLight
    val WarmAmberBorder = WarningBorderLight
    val WarmAmberText = WarningOnContainerLight

    val SoftCoral = ErrorLight
    val SoftCoralBg = ErrorContainerLight
    val SoftCoralBorder = ErrorBorderLight
    val SoftCoralText = ErrorOnContainerLight

    val InfoBlue = IndigoPrimaryLight
    val InfoBlueBg = IndigoContainerLight
    val InfoBlueText = IndigoOnContainerLight

    val OffWhite = SlateBgLight
    val PureWhite = SlateSurfaceLight
    val SurfaceVariantLight = SlateTonalLight
    val NeutralGray = SlateMutedLight
    val TextPrimary = SlateInkLight
    val TextSecondary = SlateMutedLight
    val OutlineSoft = SlateBorderLight

    val DarkBackground = SlateBgDark
    val DarkSurface = SlateSurfaceDark
    val DarkSurfaceVariant = SlateTonalDark
    val DarkOutline = SlateBorderDark
    val DarkTextPrimary = SlateInkDark
    val DarkTextSecondary = SlateMutedDark

    // Calibrated Subject/Teacher Accents anchored on semantic + slate tones
    val TeacherAccents = listOf(
        IndigoPrimaryLight,
        SuccessLight,
        SlateMutedLight,
        WarningLight,
        Color(0xFF3730A3),
        ErrorLight,
    )

    val TeacherAccentsDark = listOf(
        IndigoPrimaryDark,
        SuccessDark,
        SlateMutedDark,
        WarningDark,
        Color(0xFFA5B4FC),
        ErrorDark,
    )
}

@Immutable
data class MadarExtendedColors(
    val isDark: Boolean,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successBorder: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val warningBorder: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val errorBorder: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val neutralBorder: Color,
    val editorialPaper: Color,
    val linenSurface: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val cobaltAccent: Color,
    val heroGradientStart: Color,
    val heroGradientMid: Color,
    val heroGradientEnd: Color,
    val heroGoldAccent: Color,
    val citrusContainer: Color,
    val onCitrusContainer: Color,
    val citrusBorder: Color,
    val mintContainer: Color,
    val onMintContainer: Color,
    val mintBorder: Color,
    val amberContainer: Color,
    val onAmberContainer: Color,
    val amberBorder: Color,
    val coralContainer: Color,
    val onCoralContainer: Color,
    val coralBorder: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val navyHeading: Color,
    val subtleBorder: Color,
    val cardElevated: Color,
    val teacherAccents: List<Color>,
) {
    fun teacherAccentAt(index: Int): Color {
        val list = teacherAccents
        return list[((index % list.size) + list.size) % list.size]
    }

    fun semanticColors(tone: MadarSemanticTone): Triple<Color, Color, Color> = when (tone) {
        MadarSemanticTone.PRIMARY -> Triple(primaryContainer, onPrimaryContainer, primary.copy(alpha = 0.25f))
        MadarSemanticTone.SUCCESS -> Triple(successContainer, onSuccessContainer, successBorder)
        MadarSemanticTone.WARNING -> Triple(warningContainer, onWarningContainer, warningBorder)
        MadarSemanticTone.ERROR -> Triple(errorContainer, onErrorContainer, errorBorder)
        MadarSemanticTone.NEUTRAL -> Triple(neutralContainer, onNeutralContainer, neutralBorder)
    }
}

val LightExtendedColors = MadarExtendedColors(
    isDark = false,
    primary = MadarPalette.IndigoPrimaryLight,
    primaryContainer = MadarPalette.IndigoContainerLight,
    onPrimaryContainer = MadarPalette.IndigoOnContainerLight,
    success = MadarPalette.SuccessLight,
    onSuccess = MadarPalette.SlateSurfaceLight,
    successContainer = MadarPalette.SuccessContainerLight,
    onSuccessContainer = MadarPalette.SuccessOnContainerLight,
    successBorder = MadarPalette.SuccessBorderLight,
    warning = MadarPalette.WarningLight,
    onWarning = MadarPalette.SlateSurfaceLight,
    warningContainer = MadarPalette.WarningContainerLight,
    onWarningContainer = MadarPalette.WarningOnContainerLight,
    warningBorder = MadarPalette.WarningBorderLight,
    error = MadarPalette.ErrorLight,
    onError = MadarPalette.SlateSurfaceLight,
    errorContainer = MadarPalette.ErrorContainerLight,
    onErrorContainer = MadarPalette.ErrorOnContainerLight,
    errorBorder = MadarPalette.ErrorBorderLight,
    neutralContainer = MadarPalette.SlateTonalLight,
    onNeutralContainer = MadarPalette.SlateMutedLight,
    neutralBorder = MadarPalette.SlateBorderStrongLight,
    editorialPaper = MadarPalette.SlateSurfaceLight,
    linenSurface = MadarPalette.SlateTonalLight,
    hairline = MadarPalette.SlateBorderLight,
    hairlineStrong = MadarPalette.SlateBorderStrongLight,
    cobaltAccent = MadarPalette.IndigoPrimaryLight,
    heroGradientStart = MadarPalette.HeroStartLight,
    heroGradientMid = MadarPalette.HeroMidLight,
    heroGradientEnd = MadarPalette.HeroEndLight,
    heroGoldAccent = MadarPalette.WarningContainerLight,
    citrusContainer = MadarPalette.WarningContainerLight,
    onCitrusContainer = MadarPalette.WarningOnContainerLight,
    citrusBorder = MadarPalette.WarningBorderLight,
    mintContainer = MadarPalette.SuccessContainerLight,
    onMintContainer = MadarPalette.SuccessOnContainerLight,
    mintBorder = MadarPalette.SuccessBorderLight,
    amberContainer = MadarPalette.WarningContainerLight,
    onAmberContainer = MadarPalette.WarningOnContainerLight,
    amberBorder = MadarPalette.WarningBorderLight,
    coralContainer = MadarPalette.ErrorContainerLight,
    onCoralContainer = MadarPalette.ErrorOnContainerLight,
    coralBorder = MadarPalette.ErrorBorderLight,
    infoContainer = MadarPalette.IndigoContainerLight,
    onInfoContainer = MadarPalette.IndigoOnContainerLight,
    navyHeading = MadarPalette.SlateInkLight,
    subtleBorder = MadarPalette.SlateBorderLight,
    cardElevated = MadarPalette.SlateSurfaceLight,
    teacherAccents = MadarPalette.TeacherAccents,
)

val DarkExtendedColors = MadarExtendedColors(
    isDark = true,
    primary = MadarPalette.IndigoPrimaryDark,
    primaryContainer = MadarPalette.IndigoContainerDark,
    onPrimaryContainer = MadarPalette.IndigoOnContainerDark,
    success = MadarPalette.SuccessDark,
    onSuccess = MadarPalette.SuccessOnDark,
    successContainer = MadarPalette.SuccessContainerDark,
    onSuccessContainer = MadarPalette.SuccessOnContainerDark,
    successBorder = MadarPalette.SuccessBorderDark,
    warning = MadarPalette.WarningDark,
    onWarning = MadarPalette.WarningOnDark,
    warningContainer = MadarPalette.WarningContainerDark,
    onWarningContainer = MadarPalette.WarningOnContainerDark,
    warningBorder = MadarPalette.WarningBorderDark,
    error = MadarPalette.ErrorDark,
    onError = MadarPalette.ErrorOnDark,
    errorContainer = MadarPalette.ErrorContainerDark,
    onErrorContainer = MadarPalette.ErrorOnContainerDark,
    errorBorder = MadarPalette.ErrorBorderDark,
    neutralContainer = MadarPalette.SlateTonalDark,
    onNeutralContainer = MadarPalette.SlateMutedDark,
    neutralBorder = MadarPalette.SlateBorderStrongDark,
    editorialPaper = MadarPalette.SlateSurfaceDark,
    linenSurface = MadarPalette.SlateTonalDark,
    hairline = MadarPalette.SlateBorderDark,
    hairlineStrong = MadarPalette.SlateBorderStrongDark,
    cobaltAccent = MadarPalette.IndigoPrimaryDark,
    heroGradientStart = MadarPalette.HeroStartDark,
    heroGradientMid = MadarPalette.HeroMidDark,
    heroGradientEnd = MadarPalette.HeroEndDark,
    heroGoldAccent = MadarPalette.WarningDark,
    citrusContainer = MadarPalette.WarningContainerDark,
    onCitrusContainer = MadarPalette.WarningOnContainerDark,
    citrusBorder = MadarPalette.WarningBorderDark,
    mintContainer = MadarPalette.SuccessContainerDark,
    onMintContainer = MadarPalette.SuccessOnContainerDark,
    mintBorder = MadarPalette.SuccessBorderDark,
    amberContainer = MadarPalette.WarningContainerDark,
    onAmberContainer = MadarPalette.WarningOnContainerDark,
    amberBorder = MadarPalette.WarningBorderDark,
    coralContainer = MadarPalette.ErrorContainerDark,
    onCoralContainer = MadarPalette.ErrorOnContainerDark,
    coralBorder = MadarPalette.ErrorBorderDark,
    infoContainer = MadarPalette.IndigoContainerDark,
    onInfoContainer = MadarPalette.IndigoOnContainerDark,
    navyHeading = MadarPalette.SlateInkDark,
    subtleBorder = MadarPalette.SlateBorderDark,
    cardElevated = MadarPalette.SlateSurfaceDark,
    teacherAccents = MadarPalette.TeacherAccentsDark,
)

val LocalMadarColors = staticCompositionLocalOf { LightExtendedColors }

val MadarLightColorScheme = lightColorScheme(
    primary = MadarPalette.IndigoPrimaryLight,
    onPrimary = MadarPalette.SlateSurfaceLight,
    primaryContainer = MadarPalette.IndigoContainerLight,
    onPrimaryContainer = MadarPalette.IndigoOnContainerLight,
    secondary = MadarPalette.SuccessLight,
    onSecondary = MadarPalette.SlateSurfaceLight,
    secondaryContainer = MadarPalette.SuccessContainerLight,
    onSecondaryContainer = MadarPalette.SuccessOnContainerLight,
    tertiary = MadarPalette.WarningLight,
    onTertiary = MadarPalette.SlateSurfaceLight,
    tertiaryContainer = MadarPalette.WarningContainerLight,
    onTertiaryContainer = MadarPalette.WarningOnContainerLight,
    error = MadarPalette.ErrorLight,
    onError = MadarPalette.SlateSurfaceLight,
    errorContainer = MadarPalette.ErrorContainerLight,
    onErrorContainer = MadarPalette.ErrorOnContainerLight,
    background = MadarPalette.SlateBgLight,
    onBackground = MadarPalette.SlateInkLight,
    surface = MadarPalette.SlateSurfaceLight,
    onSurface = MadarPalette.SlateInkLight,
    surfaceVariant = MadarPalette.SlateTonalLight,
    onSurfaceVariant = MadarPalette.SlateMutedLight,
    outline = MadarPalette.SlateBorderLight,
    outlineVariant = MadarPalette.SlateBorderStrongLight,
)

val MadarDarkColorScheme = darkColorScheme(
    primary = MadarPalette.IndigoPrimaryDark,
    onPrimary = MadarPalette.IndigoOnPrimaryDark,
    primaryContainer = MadarPalette.IndigoContainerDark,
    onPrimaryContainer = MadarPalette.IndigoOnContainerDark,
    secondary = MadarPalette.SuccessDark,
    onSecondary = MadarPalette.SuccessOnDark,
    secondaryContainer = MadarPalette.SuccessContainerDark,
    onSecondaryContainer = MadarPalette.SuccessOnContainerDark,
    tertiary = MadarPalette.WarningDark,
    onTertiary = MadarPalette.WarningOnDark,
    tertiaryContainer = MadarPalette.WarningContainerDark,
    onTertiaryContainer = MadarPalette.WarningOnContainerDark,
    error = MadarPalette.ErrorDark,
    onError = MadarPalette.ErrorOnDark,
    errorContainer = MadarPalette.ErrorContainerDark,
    onErrorContainer = MadarPalette.ErrorOnContainerDark,
    background = MadarPalette.SlateBgDark,
    onBackground = MadarPalette.SlateInkDark,
    surface = MadarPalette.SlateSurfaceDark,
    onSurface = MadarPalette.SlateInkDark,
    surfaceVariant = MadarPalette.SlateTonalDark,
    onSurfaceVariant = MadarPalette.SlateMutedDark,
    outline = MadarPalette.SlateBorderDark,
    outlineVariant = MadarPalette.SlateBorderStrongDark,
)
