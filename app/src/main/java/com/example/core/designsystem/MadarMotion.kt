package com.example.core.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt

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

/**
 * Unified Motion Tokens:
 *  - Fast = 150ms
 *  - Normal = 250ms
 *  - Slow = 400ms
 *  - CountUp = 600ms
 *  - Enter easing = FastOutSlowInEasing
 *  - Interaction spring = spring(dampingRatio = 0.8f, stiffness = 300f)
 */
object MadarMotionDefaults {
    const val FastDurationMs = 150
    const val NormalDurationMs = 250
    const val SlowDurationMs = 400
    const val CountUpDurationMs = 600
    const val StaggerStepMs = 40
    const val MaxStaggerItems = 8

    // Legacy aliases mapped cleanly to canonical durations
    const val StandardDurationMs = NormalDurationMs
    const val ChartDurationMs = SlowDurationMs

    val EnterEasing: Easing = FastOutSlowInEasing

    fun <T> interactionSpring() = spring<T>(
        dampingRatio = 0.8f,
        stiffness = 300f,
    )

    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.8f,
        stiffness = 300f,
    )

    fun <T> fastTween() = tween<T>(
        durationMillis = FastDurationMs,
        easing = EnterEasing,
    )

    fun <T> normalTween() = tween<T>(
        durationMillis = NormalDurationMs,
        easing = EnterEasing,
    )

    fun <T> slowTween() = tween<T>(
        durationMillis = SlowDurationMs,
        easing = EnterEasing,
    )

    fun enterReveal(reduceMotion: Boolean): EnterTransition {
        return if (reduceMotion) EnterTransition.None
        else fadeIn(normalTween()) + slideInVertically(normalTween()) { 24 }
    }

    fun exitReveal(reduceMotion: Boolean): ExitTransition {
        return if (reduceMotion) ExitTransition.None
        else fadeOut(fastTween())
    }
}

fun Modifier.madarPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    withHaptic: Boolean = true,
): Modifier = composed {
    val reduceMotion = LocalMadarReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val pressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(pressed) {
        if (pressed && enabled && withHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = if (reduceMotion) tween(0) else MadarMotionDefaults.interactionSpring(),
        label = "madar_press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun MadarStaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduceMotion = LocalMadarReduceMotion.current
    if (reduceMotion || index >= MadarMotionDefaults.MaxStaggerItems) {
        content()
        return
    }
    val delayMillis = index * MadarMotionDefaults.StaggerStepMs
    var visible by remember(index) { mutableStateOf(delayMillis == 0) }
    LaunchedEffect(delayMillis) {
        if (!visible) {
            kotlinx.coroutines.delay(delayMillis.toLong())
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(MadarMotionDefaults.normalTween()) +
            slideInVertically(MadarMotionDefaults.normalTween()) { 24 },
        exit = ExitTransition.None,
    ) {
        content()
    }
}

@Composable
fun rememberCountUpInt(target: Int, key: Any? = target): Int {
    val reduceMotion = LocalMadarReduceMotion.current
    val safeTarget = target.coerceAtLeast(0)
    if (reduceMotion) return safeTarget

    val anim = remember(key) { Animatable(0f) }
    LaunchedEffect(key, safeTarget) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = safeTarget.toFloat(),
            animationSpec = tween(
                durationMillis = MadarMotionDefaults.CountUpDurationMs,
                easing = MadarMotionDefaults.EnterEasing,
            ),
        )
    }
    return anim.value.roundToInt()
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
        enter = fadeIn(MadarMotionDefaults.normalTween()) +
            slideInVertically(MadarMotionDefaults.normalTween()) { 24 },
    ) {
        content()
    }
}
