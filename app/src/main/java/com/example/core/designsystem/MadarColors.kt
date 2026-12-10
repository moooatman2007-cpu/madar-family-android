package com.example.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * MADAR FAMILY — "Contemporary Editorial Education" Palette
 *
 * Light Mode: Warm Chalk (#FAF8F4), Deep Ink (#111827), Signature Cobalt (#1E40AF),
 * Mineral Green (#15803D), Soft Citrus (#EAB308 / #FEF9C3), Muted Terracotta (#C2410C).
 *
 * Dark Mode: Layered Graphite (#121419 / #1A1D24 / #232732) with warm chalk ink (#F4F1EA)
 * and calibrated semantic accents (never pure #000000).
 */
object MadarPalette {
    // Editorial Light Surfaces & Ink
    val WarmChalk = Color(0xFFFAF8F4)
    val EditorialPaper = Color(0xFFFFFFFF)
    val WarmLinen = Color(0xFFF2EDE3)
    val HairlineLight = Color(0xFFE3DDD1)
    val HairlineStrongLight = Color(0xFFCFC7B8)
    val DeepInk = Color(0xFF111827)
    val MutedInk = Color(0xFF4B5563)

    // Editorial Graphite Dark Surfaces & Ink
    val GraphiteBase = Color(0xFF121419)
    val GraphiteSurface = Color(0xFF1A1D24)
    val GraphiteRaised = Color(0xFF232732)
    val GraphiteHairline = Color(0xFF2E3342)
    val GraphiteHairlineStrong = Color(0xFF3E4558)
    val ChalkInk = Color(0xFFF4F1EA)
    val SlateMist = Color(0xFFA7AFBF)

    // Brand Core — Signature Cobalt & Mineral Green
    val Cobalt = Color(0xFF1E40AF)
    val CobaltInteractive = Color(0xFF2563EB)
    val CobaltSoftBg = Color(0xFFE9EFFF)
    val CobaltSoftText = Color(0xFF172554)
    val CobaltDarkGlow = Color(0xFF60A5FA)
    val CobaltDarkBg = Color(0xFF172554)

    val Mineral = Color(0xFF15803D)
    val MineralDark = Color(0xFF166534)
    val MineralSoftBg = Color(0xFFECFDF3)
    val MineralBorder = Color(0xFFA7F3D0)
    val MineralSoftText = Color(0xFF14532D)
    val MineralGlow = Color(0xFF4ADE80)

    // Soft Citrus Highlight (Focus / Urgent Priority / Accent Wash)
    val Citrus = Color(0xFFCA8A04)
    val CitrusWash = Color(0xFFFEF9C3)
    val CitrusBorder = Color(0xFFFDE047)
    val CitrusText = Color(0xFF713F12)
    val CitrusGlow = Color(0xFFFACC15)

    // Muted Terracotta (Alerts / Overdue / Absences)
    val Terracotta = Color(0xFFC2410C)
    val TerracottaSoftBg = Color(0xFFFFF1EC)
    val TerracottaBorder = Color(0xFFFDBA74)
    val TerracottaText = Color(0xFF7C2D12)
    val TerracottaGlow = Color(0xFFFB923C)

    // Legacy Aliases preserved for seamless internal & test compatibility
    val DeepNavy = Cobalt
    val DeepNavyLight = Color(0xFF1D4ED8)
    val DeepNavyContainer = CobaltSoftBg
    val Teal = Mineral
    val TealDark = MineralDark
    val TealContainer = MineralSoftBg
    val TealBright = MineralGlow
    val NavyBright = CobaltDarkGlow

    val SoftMintBg = MineralSoftBg
    val SoftMintBorder = MineralBorder
    val SoftMintText = MineralSoftText

    val WarmAmber = Citrus
    val WarmAmberBg = CitrusWash
    val WarmAmberBorder = CitrusBorder
    val WarmAmberText = CitrusText

    val SoftCoral = Terracotta
    val SoftCoralBg = TerracottaSoftBg
    val SoftCoralBorder = TerracottaBorder
    val SoftCoralText = TerracottaText

    val InfoBlue = CobaltInteractive
    val InfoBlueBg = CobaltSoftBg
    val InfoBlueText = CobaltSoftText

    val OffWhite = WarmChalk
    val PureWhite = EditorialPaper
    val SurfaceVariantLight = WarmLinen
    val NeutralGray = MutedInk
    val TextPrimary = DeepInk
    val TextSecondary = MutedInk
    val OutlineSoft = HairlineLight

    val DarkBackground = GraphiteBase
    val DarkSurface = GraphiteSurface
    val DarkSurfaceVariant = GraphiteRaised
    val DarkOutline = GraphiteHairline
    val DarkTextPrimary = ChalkInk
    val DarkTextSecondary = SlateMist

    // Teacher & Subject Accents (Calibrated Editorial Ink Palette)
    val TeacherAccents = listOf(
        Color(0xFF1D4ED8), // Math / Analytical Cobalt
        Color(0xFF15803D), // Science / Mineral Green
        Color(0xFFC2410C), // Arabic / Terracotta
        Color(0xFF4338CA), // English / Deep Indigo
        Color(0xFF0F766E), // Quran / Deep Pine
        Color(0xFF9D174D), // Arts / Editorial Plum
    )

    val TeacherAccentsDark = listOf(
        Color(0xFF60A5FA), // Cobalt Glow
        Color(0xFF4ADE80), // Mineral Glow
        Color(0xFFFB923C), // Terracotta Glow
        Color(0xFF818CF8), // Indigo Glow
        Color(0xFF2DD4BF), // Pine Glow
        Color(0xFFF472B6), // Plum Glow
    )
}

@Immutable
data class MadarExtendedColors(
    val isDark: Boolean,
    val editorialPaper: Color,
    val linenSurface: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val cobaltAccent: Color,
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
}

val LightExtendedColors = MadarExtendedColors(
    isDark = false,
    editorialPaper = MadarPalette.EditorialPaper,
    linenSurface = MadarPalette.WarmLinen,
    hairline = MadarPalette.HairlineLight,
    hairlineStrong = MadarPalette.HairlineStrongLight,
    cobaltAccent = MadarPalette.Cobalt,
    citrusContainer = MadarPalette.CitrusWash,
    onCitrusContainer = MadarPalette.CitrusText,
    citrusBorder = MadarPalette.CitrusBorder,
    mintContainer = MadarPalette.MineralSoftBg,
    onMintContainer = MadarPalette.MineralSoftText,
    mintBorder = MadarPalette.MineralBorder,
    amberContainer = MadarPalette.CitrusWash,
    onAmberContainer = MadarPalette.CitrusText,
    amberBorder = MadarPalette.CitrusBorder,
    coralContainer = MadarPalette.TerracottaSoftBg,
    onCoralContainer = MadarPalette.TerracottaText,
    coralBorder = MadarPalette.TerracottaBorder,
    infoContainer = MadarPalette.CobaltSoftBg,
    onInfoContainer = MadarPalette.CobaltSoftText,
    navyHeading = MadarPalette.DeepInk,
    subtleBorder = MadarPalette.HairlineLight,
    cardElevated = MadarPalette.EditorialPaper,
    teacherAccents = MadarPalette.TeacherAccents,
)

val DarkExtendedColors = MadarExtendedColors(
    isDark = true,
    editorialPaper = MadarPalette.GraphiteSurface,
    linenSurface = MadarPalette.GraphiteRaised,
    hairline = MadarPalette.GraphiteHairline,
    hairlineStrong = MadarPalette.GraphiteHairlineStrong,
    cobaltAccent = MadarPalette.CobaltDarkGlow,
    citrusContainer = Color(0xFF332707),
    onCitrusContainer = Color(0xFFFEF08A),
    citrusBorder = Color(0xFF854D0E),
    mintContainer = Color(0xFF0C2B1A),
    onMintContainer = Color(0xFF86EFAC),
    mintBorder = Color(0xFF166534),
    amberContainer = Color(0xFF332707),
    onAmberContainer = Color(0xFFFEF08A),
    amberBorder = Color(0xFF854D0E),
    coralContainer = Color(0xFF36160B),
    onCoralContainer = Color(0xFFFDBA74),
    coralBorder = Color(0xFF9A3412),
    infoContainer = Color(0xFF162544),
    onInfoContainer = Color(0xFFBFDBFE),
    navyHeading = MadarPalette.ChalkInk,
    subtleBorder = MadarPalette.GraphiteHairline,
    cardElevated = MadarPalette.GraphiteSurface,
    teacherAccents = MadarPalette.TeacherAccentsDark,
)

val LocalMadarColors = staticCompositionLocalOf { LightExtendedColors }

val MadarLightColorScheme = lightColorScheme(
    primary = MadarPalette.Cobalt,
    onPrimary = MadarPalette.EditorialPaper,
    primaryContainer = MadarPalette.CobaltSoftBg,
    onPrimaryContainer = MadarPalette.CobaltSoftText,
    secondary = MadarPalette.Mineral,
    onSecondary = MadarPalette.EditorialPaper,
    secondaryContainer = MadarPalette.MineralSoftBg,
    onSecondaryContainer = MadarPalette.MineralSoftText,
    tertiary = MadarPalette.Citrus,
    onTertiary = MadarPalette.EditorialPaper,
    tertiaryContainer = MadarPalette.CitrusWash,
    onTertiaryContainer = MadarPalette.CitrusText,
    error = MadarPalette.Terracotta,
    onError = MadarPalette.EditorialPaper,
    errorContainer = MadarPalette.TerracottaSoftBg,
    onErrorContainer = MadarPalette.TerracottaText,
    background = MadarPalette.WarmChalk,
    onBackground = MadarPalette.DeepInk,
    surface = MadarPalette.EditorialPaper,
    onSurface = MadarPalette.DeepInk,
    surfaceVariant = MadarPalette.WarmLinen,
    onSurfaceVariant = MadarPalette.MutedInk,
    outline = MadarPalette.HairlineLight,
    outlineVariant = MadarPalette.HairlineStrongLight,
)

val MadarDarkColorScheme = darkColorScheme(
    primary = MadarPalette.CobaltDarkGlow,
    onPrimary = Color(0xFF0B1528),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = MadarPalette.ChalkInk,
    secondary = MadarPalette.MineralGlow,
    onSecondary = Color(0xFF072211),
    secondaryContainer = Color(0xFF14532D),
    onSecondaryContainer = Color(0xFFBBF7D0),
    tertiary = MadarPalette.CitrusGlow,
    onTertiary = Color(0xFF281A03),
    tertiaryContainer = Color(0xFF422006),
    onTertiaryContainer = Color(0xFFFEF08A),
    error = MadarPalette.TerracottaGlow,
    onError = Color(0xFF2D0E04),
    errorContainer = Color(0xFF431407),
    onErrorContainer = Color(0xFFFED7AA),
    background = MadarPalette.GraphiteBase,
    onBackground = MadarPalette.ChalkInk,
    surface = MadarPalette.GraphiteSurface,
    onSurface = MadarPalette.ChalkInk,
    surfaceVariant = MadarPalette.GraphiteRaised,
    onSurfaceVariant = MadarPalette.SlateMist,
    outline = MadarPalette.GraphiteHairline,
    outlineVariant = MadarPalette.GraphiteHairlineStrong,
)
