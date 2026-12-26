package com.example.presentation.screens.student

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.madarPressScale

/**
 * Prominent dual entry cards on StudentHomeScreen for:
 * 1. امتحانات أونلاين (Online Exams)
 * 2. تسميع أونلاين (Online Recitations)
 *
 * Uses responsive layout: side-by-side on standard/wide widths, stacked on narrow screens.
 * Uses subtle layered elevation and finite entrance motion respecting [MadarThemeTokens.reduceMotion]
 * so Robolectric frame clocks settle cleanly.
 */
@Composable
fun StudentOnlineFeatureCards(
    availableExamsCount: Int,
    pendingRecitationsCount: Int,
    onOpenOnlineExams: () -> Unit,
    onOpenOnlineRecitations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("student_online_feature_cards"),
    ) {
        val useVerticalStack = maxWidth < 330.dp
        if (useVerticalStack) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OnlineExamsEntryCard(
                    availableCount = availableExamsCount,
                    onClick = onOpenOnlineExams,
                    modifier = Modifier.fillMaxWidth(),
                )
                OnlineRecitationsEntryCard(
                    pendingCount = pendingRecitationsCount,
                    onClick = onOpenOnlineRecitations,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OnlineExamsEntryCard(
                    availableCount = availableExamsCount,
                    onClick = onOpenOnlineExams,
                    modifier = Modifier.weight(1f),
                )
                OnlineRecitationsEntryCard(
                    pendingCount = pendingRecitationsCount,
                    onClick = onOpenOnlineRecitations,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OnlineExamsEntryCard(
    availableCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val countLabel = if (availableCount > 0) "$availableCount متاح" else "لا يوجد حالياً"

    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineStrong),
        shadowElevation = 3.dp,
        modifier = modifier
            .madarPressScale(interactionSource)
            .testTag("student_home_online_exams_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ExamPaper3DIcon(
                    primary = primary,
                    container = primaryContainer,
                    accent = MaterialTheme.colorScheme.tertiary,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (availableCount > 0) primaryContainer else ext.linenSurface,
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (availableCount > 0) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("student_home_online_exams_count"),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "امتحانات أونلاين",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "اختباراتك الرقمية مع وضع التركيز",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "افتح الامتحانات",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "فتح امتحانات أونلاين",
                    tint = primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun OnlineRecitationsEntryCard(
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val secondary = MaterialTheme.colorScheme.secondary
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val countLabel = if (pendingCount > 0) "$pendingCount بانتظارك" else "لا يوجد حالياً"

    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineStrong),
        shadowElevation = 3.dp,
        modifier = modifier
            .madarPressScale(interactionSource)
            .testTag("student_home_online_recitations_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                RecitationMicWaveIcon(
                    secondary = secondary,
                    container = secondaryContainer,
                    reduceMotion = MadarThemeTokens.reduceMotion,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (pendingCount > 0) secondaryContainer else ext.linenSurface,
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (pendingCount > 0) secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("student_home_online_recitations_count"),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "تسميع أونلاين",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "استوديو تسجيل صوتي للمراجعة والتسميع",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ابدأ التسميع",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "فتح تسميع أونلاين",
                    tint = secondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Layered subtle 3D digital exam paper icon using Madar editorial palette.
 */
@Composable
private fun ExamPaper3DIcon(
    primary: Color,
    container: Color,
    accent: Color,
) {
    Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Back stacked sheet (depth layer)
        Box(
            modifier = Modifier
                .size(40.dp)
                .offset(x = (-4).dp, y = (-3).dp)
                .clip(RoundedCornerShape(13.dp))
                .background(container),
        )
        // Front elevated sheet
        Box(
            modifier = Modifier
                .size(42.dp)
                .offset(x = 2.dp, y = 2.dp)
                .shadow(elevation = 4.dp, shape = RoundedCornerShape(14.dp), clip = false)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(primary, primary.copy(alpha = 0.88f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Assignment,
                contentDescription = "أيقونة امتحانات أونلاين",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
            // Small gold accent check indicator dot
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(size.width * 0.67f, size.height * 0.14f),
                    size = Size(size.width * 0.18f, size.height * 0.18f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }
        }
    }
}

/**
 * Microphone icon framed by crisp sound wave arcs with gentle finite entrance animation.
 * Respects [reduceMotion] and completes deterministically so Compose test clocks stay idle.
 */
@Composable
private fun RecitationMicWaveIcon(
    secondary: Color,
    container: Color,
    reduceMotion: Boolean,
) {
    val waveProgress = remember { Animatable(if (reduceMotion) 1f else 0.35f) }
    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            )
        } else {
            waveProgress.snapTo(1f)
        }
    }

    Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)
            val progress = waveProgress.value

            drawCircle(
                color = container,
                radius = w * 0.48f,
                center = center,
            )

            // Side sound wave bars (2 per side)
            val barWidth = w * 0.055f
            val leftOuterX = w * 0.14f
            val leftInnerX = w * 0.23f
            val rightInnerX = w * 0.77f
            val rightOuterX = w * 0.86f
            val innerH = h * (0.28f + 0.16f * progress)
            val outerH = h * (0.16f + 0.12f * progress)

            listOf(
                leftOuterX to outerH,
                leftInnerX to innerH,
                rightInnerX to innerH,
                rightOuterX to outerH,
            ).forEach { (x, barH) ->
                drawLine(
                    color = secondary.copy(alpha = 0.65f),
                    start = Offset(x, center.y - barH / 2f),
                    end = Offset(x, center.y + barH / 2f),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }

            // Crisp ring accent
            drawCircle(
                color = secondary.copy(alpha = 0.22f),
                radius = w * (0.40f + 0.06f * progress),
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .shadow(elevation = 3.dp, shape = RoundedCornerShape(11.dp), clip = false)
                .clip(RoundedCornerShape(11.dp))
                .background(secondary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "أيقونة تسميع أونلاين",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
