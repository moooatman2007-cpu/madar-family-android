package com.example.core.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

val LocalMadarReduceMotion = staticCompositionLocalOf { false }

fun isSystemReduceMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    } catch (_: Throwable) {
        false
    }
}

object MadarMotionDefaults {
    const val FastDurationMs = 180
    const val StandardDurationMs = 260
    const val ChartDurationMs = 480

    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun enterReveal(reduceMotion: Boolean): EnterTransition {
        return if (reduceMotion) EnterTransition.None
        else fadeIn(tween(StandardDurationMs)) + slideInVertically(tween(StandardDurationMs)) { it / 14 }
    }

    fun exitReveal(reduceMotion: Boolean): ExitTransition {
        return if (reduceMotion) ExitTransition.None
        else fadeOut(tween(FastDurationMs))
    }
}

fun Modifier.madarPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier = composed {
    val reduceMotion = LocalMadarReduceMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.982f else 1f,
        animationSpec = MadarMotionDefaults.crispSpring(),
        label = "press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun MadarEditorialReveal(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    val reduceMotion = LocalMadarReduceMotion.current
    if (reduceMotion) {
        content()
        return
    }
    var visible by remember { mutableStateOf(delayMillis == 0) }
    LaunchedEffect(delayMillis) {
        if (!visible) {
            if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(MadarMotionDefaults.StandardDurationMs)) +
            slideInVertically(tween(MadarMotionDefaults.StandardDurationMs)) { it / 16 },
    ) {
        content()
    }
}
