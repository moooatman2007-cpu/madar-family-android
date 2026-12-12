package com.example.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * MADAR FAMILY — "Luminous Orbit" Signature Palette
 *
 * Light Mode: Pearl Mist (#F5F7FC), Midnight Ink (#10172A), Electric Indigo (#4F46E5),
 * Lagoon Teal (#0F9F9A), Champagne (#C99535), Soft Coral (#D96C66).
 *
 * Dark Mode: Layered Midnight (#0A1020 / #121D32 / #1B2942) with pearl ink (#F4F7FF)
 * and calibrated semantic accents (never pure #000000).
 */
object MadarPalette {
    // Editorial Light Surfaces & Ink
    val WarmChalk = Color(0xFFF5F7FC)
    val EditorialPaper = Color(0xFFFFFFFF)
    val WarmLinen = Color(0xFFEEF2FA)
    val HairlineLight = Color(0xFFE2E8F4)
    val HairlineStrongLight = Color(0xFFC9D5E8)
    val DeepInk = Color(0xFF10172A)
    val MutedInk = Color(0xFF5D6982)

    // Editorial Graphite Dark Surfaces & Ink
    val GraphiteBase = Color(0xFF0A1020)
    val GraphiteSurface = Color(0xFF121D32)
    val GraphiteRaised = Color(0xFF1B2942)
    val GraphiteHairline = Color(0xFF2A3A58)
    val GraphiteHairlineStrong = Color(0xFF3A4D70)
    val ChalkInk = Color(0xFFF4F7FF)
    val SlateMist = Color(0xFFACB8CE)

    // Brand Core — Signature Cobalt & Mineral Green
    val Cobalt = Color(0xFF4F46E5)
    val CobaltInteractive = Color(0xFF625BFF)
    val CobaltSoftBg = Color(0xFFEEF0FF)
    val CobaltSoftText = Color(0xFF312E81)
    val CobaltDarkGlow = Color(0xFFA5B4FC)
    val CobaltDarkBg = Color(0xFF25245E)

    val Mineral = Color(0xFF0F9F9A)
    val MineralDark = Color(0xFF087F79)
    val MineralSoftBg = Color(0xFFE6F8F6)
    val MineralBorder = Color(0xFF99E5DE)
    val MineralSoftText = Color(0xFF115E59)
    val MineralGlow = Color(0xFF5EEAD4)

    // Soft Citrus Highlight (Focus / Urgent Priority / Accent Wash)
    val Citrus = Color(0xFFC99535)
    val CitrusWash = Color(0xFFFFF7E7)
    val CitrusBorder = Color(0xFFF3D18A)
    val CitrusText = Color(0xFF725018)
    val CitrusGlow = Color(0xFFF5CA71)

    // Muted Terracotta (Alerts / Overdue / Absences)
    val Terracotta = Color(0xFFD96C66)
    val TerracottaSoftBg = Color(0xFFFFF0EF)
    val TerracottaBorder = Color(0xFFF7B2AD)
    val TerracottaText = Color(0xFF8E3532)
    val TerracottaGlow = Color(0xFFFB9A92)

    // Legacy Aliases preserved for seamless internal & test compatibility
    val DeepNavy = Cobalt
    val DeepNavyLight = Color(0xFF625BFF)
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
        Color(0xFF625BFF), // Indigo / Mathematics
        Color(0xFF0F9F9A), // Lagoon / Science
        Color(0xFFD96C66), // Coral / Arabic
        Color(0xFF756CF6), // Iris / Languages
        Color(0xFF087F79), // Deep Teal / Quran
        Color(0xFFB45D91), // Rose / Arts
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
    mintBorder = Color(0xFF087F79),
    amberContainer = Color(0xFF332707),
    onAmberContainer = Color(0xFFFEF08A),
    amberBorder = Color(0xFF854D0E),
    coralContainer = Color(0xFF36160B),
    onCoralContainer = Color(0xFFF7B2AD),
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
    secondaryContainer = Color(0xFF115E59),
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
