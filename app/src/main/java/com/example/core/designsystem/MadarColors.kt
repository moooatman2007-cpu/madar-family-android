package com.example.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * MADAR FAMILY — Warm Editorial Semantic Color System (Light & Dark)
 *
 * Signature Palette:
 *  - Background: Warm Cream (#F5F1E8)
 *  - Surface: Crisp White (#FFFFFF)
 *  - Tonal / Linen: Warm Sand (#EAE4D7)
 *  - Primary: Deep Evergreen (#113B32) with Soft Mint Container (#DCEBE4)
 *  - Accent / Highlights: Warm Gold (#B5842A / #9E7020 / #E0BC72)
 *  - Error: Terracotta Red (#B9382C)
 *
 * Every foreground/background pair enforces WCAG AA >= 4.5:1 contrast.
 */
enum class MadarSemanticTone {
    PRIMARY,
    SUCCESS,
    WARNING,
    ERROR,
    NEUTRAL,
}

object MadarPalette {
    // Neutral Warm Editorial — Light
    val SlateBgLight = Color(0xFFF5F1E8)         // Warm Cream app background
    val SlateSurfaceLight = Color(0xFFFFFFFF)    // Pure white card / bar surface
    val SlateTonalLight = Color(0xFFEAE4D7)      // Warm Linen tonal container / track
    val SlateBorderLight = Color(0xFFE6E0D4)     // Soft hairline divider
    val SlateBorderStrongLight = Color(0xFFD5CEC0) // Crisp 1dp card / input outline
    val SlateInkLight = Color(0xFF17221E)        // Deep evergreen ink (>14:1 on cream/white)
    val SlateMutedLight = Color(0xFF5E594F)      // Warm stone muted text (>6:1 on white/cream)

    // Neutral Warm Editorial — Dark
    val SlateBgDark = Color(0xFF0E1412)          // Deep forest charcoal background
    val SlateSurfaceDark = Color(0xFF16201D)     // Dark evergreen card / bar surface
    val SlateTonalDark = Color(0xFF1F2C27)       // Elevated dark moss container
    val SlateBorderDark = Color(0xFF25332E)      // Hairline divider
    val SlateBorderStrongDark = Color(0xFF33443E) // Outline variant
    val SlateInkDark = Color(0xFFF3EFE6)         // Warm chalk ink
    val SlateMutedDark = Color(0xFFAAB4AF)       // Muted sage-stone ink

    // Primary (Deep Evergreen & Soft Sage Mint)
    val IndigoPrimaryLight = Color(0xFF113B32)   // Deep Evergreen (12.2:1 with white)
    val IndigoContainerLight = Color(0xFFDCEBE4) // Soft Sage Mint container
    val IndigoOnContainerLight = Color(0xFF113B32) // 9.9:1 on Soft Mint
    val IndigoPrimaryDark = Color(0xFF6ED3B6)    // Luminous mint-emerald on dark
    val IndigoOnPrimaryDark = Color(0xFF0A231D)
    val IndigoContainerDark = Color(0xFF19443A)
    val IndigoOnContainerDark = Color(0xFFD8F3EA)

    // Success (Harmonized Emerald & Mint)
    val SuccessLight = Color(0xFF14533C)
    val SuccessContainerLight = Color(0xFFDCEBE4)
    val SuccessOnContainerLight = Color(0xFF113B32)
    val SuccessBorderLight = Color(0xFFBDD5CA)
    val SuccessDark = Color(0xFF56D4A7)
    val SuccessOnDark = Color(0xFF072419)
    val SuccessContainerDark = Color(0xFF123B2D)
    val SuccessOnContainerDark = Color(0xFFD2F5E8)
    val SuccessBorderDark = Color(0xFF1F5D47)

    // Warning & Warm Gold Highlights
    val WarningLight = Color(0xFF8A5D14)
    val WarningContainerLight = Color(0xFFF6EBD4)
    val WarningOnContainerLight = Color(0xFF6E480B)
    val WarningBorderLight = Color(0xFFDEC692)
    val WarningDark = Color(0xFFE5B85C)
    val WarningOnDark = Color(0xFF261802)
    val WarningContainerDark = Color(0xFF3C2A0B)
    val WarningOnContainerDark = Color(0xFFFCE7BD)
    val WarningBorderDark = Color(0xFF7A5618)

    // Editorial Gold Accents (rings, action links, unread dot, send pill)
    val GoldAccentLight = Color(0xFFB5842A)
    val GoldLinkLight = Color(0xFF9E7020)
    val GoldBadgeBgLight = Color(0xFFEFE2C4)
    val GoldBadgeFgLight = Color(0xFF7A5311)
    val GoldFabLight = Color(0xFFE0BC72)
    val OnGoldFabLight = Color(0xFF17221E)

    val GoldAccentDark = Color(0xFFE5B85C)
    val GoldLinkDark = Color(0xFFE5B85C)
    val GoldBadgeBgDark = Color(0xFF3C2A0B)
    val GoldBadgeFgDark = Color(0xFFFCE7BD)
    val GoldFabDark = Color(0xFFD4A84F)
    val OnGoldFabDark = Color(0xFF17221E)

    // Error (Terracotta Red)
    val ErrorLight = Color(0xFFB9382C)
    val ErrorContainerLight = Color(0xFFFDECEC)
    val ErrorOnContainerLight = Color(0xFF8E2219)
    val ErrorBorderLight = Color(0xFFDFB4AF)
    val ErrorDark = Color(0xFFF28B82)
    val ErrorOnDark = Color(0xFF2E0906)
    val ErrorContainerDark = Color(0xFF471612)
    val ErrorOnContainerDark = Color(0xFFFADBD8)
    val ErrorBorderDark = Color(0xFF8C3129)

    // Legacy / Compatibility aliases preserved for Auth & Student screens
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
    val HeroMidLight = Color(0xFF16473C)
    val HeroEndLight = Color(0xFF1B5346)

    val HeroStartDark = Color(0xFF113B32)
    val HeroMidDark = Color(0xFF144237)
    val HeroEndDark = Color(0xFF194B3F)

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

    // Calibrated Subject/Teacher Accents harmonized with Evergreen + Warm Editorial
    val TeacherAccents = listOf(
        Color(0xFF113B32), // Deep Evergreen
        Color(0xFF9E7020), // Warm Gold
        Color(0xFF285E50), // Sage Moss
        Color(0xFF6B5344), // Warm Umber
        Color(0xFF3E5664), // Slate Teal
        Color(0xFFB9382C), // Terracotta
    )

    val TeacherAccentsDark = listOf(
        Color(0xFF6ED3B6),
        Color(0xFFE5B85C),
        Color(0xFF7CC4AE),
        Color(0xFFD0A98F),
        Color(0xFF8AB4C8),
        Color(0xFFF28B82),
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
    val goldAccent: Color = MadarPalette.GoldAccentLight,
    val goldLink: Color = MadarPalette.GoldLinkLight,
    val goldBadgeBg: Color = MadarPalette.GoldBadgeBgLight,
    val onGoldBadgeBg: Color = MadarPalette.GoldBadgeFgLight,
    val goldFab: Color = MadarPalette.GoldFabLight,
    val onGoldFab: Color = MadarPalette.OnGoldFabLight,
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
    heroGoldAccent = MadarPalette.GoldAccentLight,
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
    goldAccent = MadarPalette.GoldAccentLight,
    goldLink = MadarPalette.GoldLinkLight,
    goldBadgeBg = MadarPalette.GoldBadgeBgLight,
    onGoldBadgeBg = MadarPalette.GoldBadgeFgLight,
    goldFab = MadarPalette.GoldFabLight,
    onGoldFab = MadarPalette.OnGoldFabLight,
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
    heroGoldAccent = MadarPalette.GoldAccentDark,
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
    goldAccent = MadarPalette.GoldAccentDark,
    goldLink = MadarPalette.GoldLinkDark,
    goldBadgeBg = MadarPalette.GoldBadgeBgDark,
    onGoldBadgeBg = MadarPalette.GoldBadgeFgDark,
    goldFab = MadarPalette.GoldFabDark,
    onGoldFab = MadarPalette.OnGoldFabDark,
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
