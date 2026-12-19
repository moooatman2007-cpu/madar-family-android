package com.example.core.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens

/**
 * Luminous Orbit brand icon: layered color, a soft extruded base and glass-like highlight.
 * The entrance motion is deliberately finite so persistent icons do not keep the UI busy.
 * Motion is disabled when the system requests reduced animation or animated=false.
 */
@Composable
fun Madar3DIcon(
    imageVector: ImageVector,
    size: Dp = 44.dp,
    tone: MadarBadgeTone = MadarBadgeTone.NAVY,
    contentDescription: String? = null,
    animated: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val (topColor, midColor, baseColor) = when (tone) {
        MadarBadgeTone.POSITIVE -> Triple(Color(0xFF58D8CE), Color(0xFF0F9F9A), Color(0xFF08716D))
        MadarBadgeTone.WARNING -> Triple(Color(0xFFF4D38E), Color(0xFFC99535), Color(0xFF94651E))
        MadarBadgeTone.DANGER -> Triple(Color(0xFFFFA59E), Color(0xFFD96C66), Color(0xFF9C4845))
        MadarBadgeTone.INFO -> Triple(Color(0xFF9FA7FF), Color(0xFF625BFF), Color(0xFF3830B5))
        MadarBadgeTone.NEUTRAL -> Triple(Color(0xFFD7E0F0), Color(0xFF93A4C0), Color(0xFF596B88))
        MadarBadgeTone.NAVY -> Triple(Color(0xFF9DA8FF), Color(0xFF4F46E5), Color(0xFF29247F))
    }
    val reduceMotion = MadarThemeTokens.reduceMotion || !animated

    // Do not use an infinite transition for a persistent icon. Repeating it keeps Compose's
    // test frame clock active indefinitely and continuously grows Robolectric's trace queue.
    var hasEntered by remember { mutableStateOf(false) }
    LaunchedEffect(reduceMotion) {
        hasEntered = !reduceMotion
    }
    val progress by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 420,
            easing = FastOutSlowInEasing,
        ),
        label = "madar_icon_entrance",
    )

    val iconTint = when (tone) {
        MadarBadgeTone.WARNING -> Color(0xFF3B2B10)
        MadarBadgeTone.NEUTRAL -> Color(0xFF25334C)
        else -> Color.White
    }
    val shape = RoundedCornerShape(size * 0.30f)
    val sheen = Brush.linearGradient(colors = listOf(topColor, midColor, baseColor))

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = -4.dp.toPx() * progress
                rotationZ = (progress - 0.5f) * 2.4f
                rotationX = (progress - 0.5f) * 7f
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(baseColor),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(9.dp, shape)
                .clip(shape)
                .background(sheen),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent, Color.Black.copy(alpha = 0.10f)),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(size * 0.16f)
                .size(size * 0.22f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.02f)),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(size * 0.16f)
                .size(size * 0.13f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f)),
        )
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}
