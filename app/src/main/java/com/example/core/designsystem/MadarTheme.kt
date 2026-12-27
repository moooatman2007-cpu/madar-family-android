package com.example.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object MadarThemeTokens {
    val colors: MadarExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMadarColors.current

    val spacing: MadarSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalMadarSpacing.current

    val shapes: MadarEditorialShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalMadarShapes.current

    val motion: MadarMotionDefaults
        get() = MadarMotionDefaults

    val sizes: MadarSizes
        get() = MadarSizes

    val reduceMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalMadarReduceMotion.current
}

@Composable
fun MadarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isRtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val reduceMotion = remember(context) { isSystemReduceMotionEnabled(context) }
    val colorScheme = if (darkTheme) MadarDarkColorScheme else MadarLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalMadarColors provides extendedColors,
        LocalMadarSpacing provides MadarSpacingTokens(),
        LocalMadarShapes provides MadarEditorialShapes(),
        LocalMadarReduceMotion provides reduceMotion,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MadarTypography,
            shapes = MadarShapes,
            content = content,
        )
    }
}
