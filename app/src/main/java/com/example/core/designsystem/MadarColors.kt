package com.example.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * MADAR FAMILY — "Luminous Orbit" Signature Palette
 *
 * Light Mode: Soft Lavender Chalk (#F7F7FC), Midnight Ink (#10172A), Electric Indigo (#4F46E5),
 * Lagoon Teal (#0D766E), Warm Gold (#92600A / #F5C344), Soft Coral (#B5423E).
 *
 * Dark Mode: Layered Midnight (#0B1120 / #131B2E / #1C2740) with pearl ink (#F4F7FF)
 * and calibrated semantic accents (all text/icon pairs >= 4.5:1 WCAG AA contrast).
 */
object MadarPalette {
    // Editorial Light Surfaces & Ink
    val WarmChalk = Color(0xFFF7F7FC)
    val EditorialPaper = Color(0xFFFFFFFF)
    val WarmLinen = Color(0xFFEEEFF7)
    val HairlineLight = Color(0xFFE5E7F2)
    val HairlineStrongLight = Color(0xFFC9D0E5)
    val DeepInk = Color(0xFF10172A)
    val MutedInk = Color(0xFF525D73)

    // Editorial Graphite Dark Surfaces & Ink
    val GraphiteBase = Color(0xFF0B1120)
    val GraphiteSurface = Color(0xFF131B2E)
    val GraphiteRaised = Color(0xFF1C2740)
    val GraphiteHairline = Color(0xFF293754)
    val GraphiteHairlineStrong = Color(0xFF3A4C72)
    val ChalkInk = Color(0xFFF4F7FF)
    val SlateMist = Color(0xFFB2BDD4)

    // Brand Core — Signature Violet-Indigo & Lagoon Teal
    val Cobalt = Color(0xFF4F46E5)
    val CobaltDeep = Color(0xFF3730A3)
    val CobaltInteractive = Color(0xFF5B52EE)
    val CobaltSoftBg = Color(0xFFEEECFF)
    val CobaltSoftText = Color(0xFF312E81)
    val CobaltDarkGlow = Color(0xFFA5B4FC)
    val CobaltDarkBg = Color(0xFF25245E)

    val Mineral = Color(0xFF0D766E)
    val MineralDark = Color(0xFF095852)
    val MineralSoftBg = Color(0xFFE6F7F5)
    val MineralBorder = Color(0xFF99E2DA)
    val MineralSoftText = Color(0xFF0F544E)
    val MineralGlow = Color(0xFF5EEAD4)

    // Hero Gradient Stops (Light & Dark)
    val HeroStartLight = Color(0xFF5446E6)
    val HeroMidLight = Color(0xFF3B31B8)
    val HeroEndLight = Color(0xFF0D766E)

    val HeroStartDark = Color(0xFF2E278E)
    val HeroMidDark = Color(0xFF201C63)
    val HeroEndDark = Color(0xFF084B46)

    // Soft Gold Highlight (Focus / Urgent Priority / Accent Wash)
    val Citrus = Color(0xFF92600A)
    val CitrusWash = Color(0xFFFDF4DC)
    val CitrusBorder = Color(0xFFF1D28A)
    val CitrusText = Color(0xFF6D4707)
    val CitrusGlow = Color(0xFFF5C344)

    // Muted Terracotta (Alerts / Overdue / Absences)
    val Terracotta = Color(0xFFB5423E)
    val TerracottaSoftBg = Color(0xFFFFEFEE)
    val TerracottaBorder = Color(0xFFF6B0AB)
    val TerracottaText = Color(0xFF8C2E2B)
    val TerracottaGlow = Color(0xFFFB9A92)

    // Legacy Aliases preserved for seamless internal & test compatibility
    val DeepNavy = Cobalt
    val DeepNavyLight = CobaltInteractive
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
        Color(0xFF4F46E5), // Indigo / Mathematics
        Color(0xFF0D766E), // Lagoon / Science
        Color(0xFFB5423E), // Coral / Arabic
        Color(0xFF5E54D6), // Iris / Languages
        Color(0xFF095852), // Deep Teal / Quran
        Color(0xFF9E4176), // Rose / Arts
    )

    val TeacherAccentsDark = listOf(
        Color(0xFFA5B4FC), // Indigo Glow
        Color(0xFF5EEAD4), // Lagoon Glow
        Color(0xFFFB9A92), // Coral Glow
        Color(0xFFC4BFFF), // Iris Glow
        Color(0xFF73E4DA), // Deep Teal Glow
        Color(0xFFF0A2C7), // Rose Glow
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
}

val LightExtendedColors = MadarExtendedColors(
    isDark = false,
    editorialPaper = MadarPalette.EditorialPaper,
    linenSurface = MadarPalette.WarmLinen,
    hairline = MadarPalette.HairlineLight,
    hairlineStrong = MadarPalette.HairlineStrongLight,
    cobaltAccent = MadarPalette.Cobalt,
    heroGradientStart = MadarPalette.HeroStartLight,
    heroGradientMid = MadarPalette.HeroMidLight,
    heroGradientEnd = MadarPalette.HeroEndLight,
    heroGoldAccent = MadarPalette.CitrusGlow,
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
    heroGradientStart = MadarPalette.HeroStartDark,
    heroGradientMid = MadarPalette.HeroMidDark,
    heroGradientEnd = MadarPalette.HeroEndDark,
    heroGoldAccent = MadarPalette.CitrusGlow,
    citrusContainer = Color(0xFF332607),
    onCitrusContainer = Color(0xFFFEF08A),
    citrusBorder = Color(0xFF85580E),
    mintContainer = Color(0xFF0A2E2B),
    onMintContainer = Color(0xFF7CEEE0),
    mintBorder = Color(0xFF0D766E),
    amberContainer = Color(0xFF332607),
    onAmberContainer = Color(0xFFFEF08A),
    amberBorder = Color(0xFF85580E),
    coralContainer = Color(0xFF381615),
    onCoralContainer = Color(0xFFFBB4AF),
    coralBorder = Color(0xFF9E3733),
    infoContainer = Color(0xFF1D2552),
    onInfoContainer = Color(0xFFD0D8FF),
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
    onPrimary = Color(0xFF0E1530),
    primaryContainer = MadarPalette.CobaltDarkBg,
    onPrimaryContainer = MadarPalette.ChalkInk,
    secondary = MadarPalette.MineralGlow,
    onSecondary = Color(0xFF062623),
    secondaryContainer = Color(0xFF0E4742),
    onSecondaryContainer = Color(0xFFC7FAF3),
    tertiary = MadarPalette.CitrusGlow,
    onTertiary = Color(0xFF281B02),
    tertiaryContainer = Color(0xFF422C06),
    onTertiaryContainer = Color(0xFFFEF08A),
    error = MadarPalette.TerracottaGlow,
    onError = Color(0xFF2D0D0C),
    errorContainer = Color(0xFF471816),
    onErrorContainer = Color(0xFFFFD6D3),
    background = MadarPalette.GraphiteBase,
    onBackground = MadarPalette.ChalkInk,
    surface = MadarPalette.GraphiteSurface,
    onSurface = MadarPalette.ChalkInk,
    surfaceVariant = MadarPalette.GraphiteRaised,
    onSurfaceVariant = MadarPalette.SlateMist,
    outline = MadarPalette.GraphiteHairline,
    outlineVariant = MadarPalette.GraphiteHairlineStrong,
)
