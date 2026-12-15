package com.example.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Cairo typography system:
 * - Single font family: Cairo
 * - Two weights ONLY: Regular (Normal) & SemiBold
 * - Four-step scale: Display 28sp / Title 20sp / Body 15sp / Caption 12sp
 * - Tabular figures ("tnum") enabled on numeric & display styles
 */
val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.SemiBold),
)

// Compatibility alias pointing to Cairo so no legacy caller mixes font families
val TajawalFontFamily = CairoFontFamily

object MadarTextScale {
    val Display = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum",
    )

    val Title = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    )

    val Body = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    )

    val BodyStrong = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    )

    val Caption = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )

    val CaptionStrong = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
}

object MadarEditorialText {
    val kpiHeroNumber = MadarTextScale.Display
    val kpiMediumNumber = MadarTextScale.Title
    val editorialIndex = MadarTextScale.CaptionStrong
}

val MadarTypography = Typography(
    displayLarge = MadarTextScale.Display,
    displayMedium = MadarTextScale.Display,
    displaySmall = MadarTextScale.Display,
    headlineLarge = MadarTextScale.Title,
    headlineMedium = MadarTextScale.Title,
    headlineSmall = MadarTextScale.Title,
    titleLarge = MadarTextScale.Title,
    titleMedium = MadarTextScale.BodyStrong,
    titleSmall = MadarTextScale.BodyStrong,
    bodyLarge = MadarTextScale.Body,
    bodyMedium = MadarTextScale.Body,
    bodySmall = MadarTextScale.Caption,
    labelLarge = MadarTextScale.BodyStrong,
    labelMedium = MadarTextScale.CaptionStrong,
    labelSmall = MadarTextScale.Caption,
)
