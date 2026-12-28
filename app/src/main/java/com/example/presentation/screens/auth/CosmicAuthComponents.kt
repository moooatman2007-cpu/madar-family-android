package com.example.presentation.screens.auth

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.core.components.OtpVisualColors
import com.example.core.components.madarBringIntoViewOnFocus
import com.example.core.designsystem.MadarThemeTokens
import com.example.presentation.screens.student.cosmic.AlexandriaFontFamily
import com.example.presentation.screens.student.cosmic.CosmicTypography
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object CosmicAuthPalette {
    val BgTop = Color(0xFF0A0624)
    val BgBottom = Color(0xFF07051A)
    val FieldBg = Color(0xFF16103C)
    val FieldBorder = Color(0xFF453791)
    val FieldFocusBorder = Color(0xFF5CE1FF)
    val RoleCardBg = Color(0xFF16103C)
    val RoleCardBorder = Color(0xFF453791)
    val RolePillContainer = Color(0xFF0E0B28)
    val RolePillActive = Color(0xFF9AAAE8)
    val RolePillActiveText = Color(0xFF070914)
    val CtaLime = Color(0xFFB9FF4D)
    val CtaCyan = Color(0xFF37F0FF)
    val CtaInk = Color(0xFF070914)
    val CtaDisabledBg = Color(0xFF202544)
    val CtaDisabledText = Color(0xFF6E769B)
    val OutlinedBtnBg = Color(0xFF141036)
    val OutlinedBtnBorder = Color(0xFF453791)
    val TextPrimary = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFA9B1D6)
    val TextPlaceholder = Color(0xFF7B83AB)
    val ErrorPink = Color(0xFFFF8FA8)
    val ErrorBg = Color(0xFF2D1230)
    val SuccessMint = Color(0xFF8CFF9B)
    val SuccessBg = Color(0xFF0E2C29)
    val BackBtnBg = Color(0x4D07051A)
    val BackBtnBorder = Color(0xB8F4F6FF)
}

internal enum class CosmicPlanetTheme(
    val nebulaTopLeft: Color,
    val nebulaTopRight: Color,
    val nebulaBottom: Color,
    val planetHighlight: Color,
    val planetMid: Color,
    val planetShadow: Color,
    val ringOuter: Color,
    val ringInner: Color,
    val ringAccent: Color,
    val moonColor: Color,
    val moonGlow: Color,
    val ringTiltDeg: Float,
    val starSeed: Int,
) {
    WELCOME(
        nebulaTopLeft = Color(0xFF29125A),
        nebulaTopRight = Color(0xFF4B1454),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFFFFB27E),
        planetMid = Color(0xFFC84DFF),
        planetShadow = Color(0xFF2A0C5C),
        ringOuter = Color(0xFF5CE1FF),
        ringInner = Color(0xFFFFC19A),
        ringAccent = Color(0xFF9F7AFF),
        moonColor = Color(0xFF6FF3FF),
        moonGlow = Color(0x6637F0FF),
        ringTiltDeg = -22f,
        starSeed = 11,
    ),
    LOGIN(
        nebulaTopLeft = Color(0xFF0F2170),
        nebulaTopRight = Color(0xFF5B125E),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFF96FAFF),
        planetMid = Color(0xFF3A73FF),
        planetShadow = Color(0xFF131B6B),
        ringOuter = Color(0xFFFF55B8),
        ringInner = Color(0xFF5CF6FF),
        ringAccent = Color(0xFFD6DCFF),
        moonColor = Color(0xFFFF4DA6),
        moonGlow = Color(0x66FF4DA6),
        ringTiltDeg = 20f,
        starSeed = 23,
    ),
    PARENT_SIGNUP(
        nebulaTopLeft = Color(0xFF591454),
        nebulaTopRight = Color(0xFF1C236B),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFFFFD07A),
        planetMid = Color(0xFFFF4D94),
        planetShadow = Color(0xFF4D0D52),
        ringOuter = Color(0xFF4CF0FF),
        ringInner = Color(0xFFFFAA55),
        ringAccent = Color(0xFFFFD2E5),
        moonColor = Color(0xFF4CF0FF),
        moonGlow = Color(0x6637F0FF),
        ringTiltDeg = -18f,
        starSeed = 37,
    ),
    STUDENT_SIGNUP(
        nebulaTopLeft = Color(0xFF28197A),
        nebulaTopRight = Color(0xFF54145C),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFFA8FAFF),
        planetMid = Color(0xFF5B6BFF),
        planetShadow = Color(0xFF1B155B),
        ringOuter = Color(0xFFFF5EAA),
        ringInner = Color(0xFF6EF5FF),
        ringAccent = Color(0xFFC5CEFF),
        moonColor = Color(0xFFFF55A8),
        moonGlow = Color(0x66FF4DA6),
        ringTiltDeg = -17f,
        starSeed = 53,
    ),
    RECOVER(
        nebulaTopLeft = Color(0xFF084B52),
        nebulaTopRight = Color(0xFF34106B),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFFEDFF78),
        planetMid = Color(0xFF19BA98),
        planetShadow = Color(0xFF073B47),
        ringOuter = Color(0xFF9C4DFF),
        ringInner = Color(0xFFDAFF5E),
        ringAccent = Color(0xFFC2FFE2),
        moonColor = Color(0xFF8B4DFF),
        moonGlow = Color(0x668B4DFF),
        ringTiltDeg = 27f,
        starSeed = 67,
    ),
    OTP(
        nebulaTopLeft = Color(0xFF5A164B),
        nebulaTopRight = Color(0xFF3D146B),
        nebulaBottom = Color(0xFF07051A),
        planetHighlight = Color(0xFFFFEE96),
        planetMid = Color(0xFFFF6E9C),
        planetShadow = Color(0xFF451052),
        ringOuter = Color(0xFF9E6BFF),
        ringInner = Color(0xFFFFD666),
        ringAccent = Color(0xFFFFD9EC),
        moonColor = Color(0xFFB388FF),
        moonGlow = Color(0x669E6BFF),
        ringTiltDeg = -16f,
        starSeed = 79,
    ),
}

@Composable
internal fun CosmicAuthTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = CosmicAuthPalette.CtaCyan,
            onPrimary = CosmicAuthPalette.CtaInk,
            background = CosmicAuthPalette.BgBottom,
            onBackground = CosmicAuthPalette.TextPrimary,
            surface = CosmicAuthPalette.FieldBg,
            onSurface = CosmicAuthPalette.TextPrimary,
            onSurfaceVariant = CosmicAuthPalette.TextSecondary,
            error = CosmicAuthPalette.ErrorPink,
            outline = CosmicAuthPalette.FieldBorder,
        ),
        typography = CosmicTypography,
        content = content,
    )
}

@Composable
internal fun CosmicAuthBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CosmicAuthPalette.BgTop,
                        CosmicAuthPalette.BgBottom,
                        CosmicAuthPalette.BgBottom,
                    ),
                ),
            ),
    )
}

@Composable
internal fun CosmicPlanetHero(
    theme: CosmicPlanetTheme,
    modifier: Modifier = Modifier,
    height: Dp = 250.dp,
    planetRadiusDp: Dp = 66.dp,
    planetCenterYFraction: Float = 0.54f,
    onBack: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Nebula base wash
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to theme.nebulaTopLeft,
                        0.72f to theme.nebulaBottom.copy(alpha = 0.85f),
                        1f to CosmicAuthPalette.BgBottom,
                    ),
                ),
            )
            // Soft corner nebula glows
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.nebulaTopLeft.copy(alpha = 0.92f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.14f),
                    radius = size.width * 0.65f,
                ),
                center = Offset(size.width * 0.22f, size.height * 0.14f),
                radius = size.width * 0.65f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.nebulaTopRight.copy(alpha = 0.86f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.62f),
                    radius = size.width * 0.58f,
                ),
                center = Offset(size.width * 0.86f, size.height * 0.62f),
                radius = size.width * 0.58f,
            )

            // Deterministic twinkling starfield
            drawCosmicStars(seed = theme.starSeed)

            val center = Offset(size.width * 0.5f, size.height * planetCenterYFraction)
            val radius = planetRadiusDp.toPx()

            // Outer ambient planet halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.planetHighlight.copy(alpha = 0.26f),
                        theme.planetMid.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.95f,
                ),
                center = center,
                radius = radius * 1.95f,
            )

            // Orbiting moon
            val moonOffset = Offset(
                x = (center.x + radius * 1.78f).coerceAtMost(size.width - 28.dp.toPx()),
                y = (center.y - radius * 0.98f).coerceAtLeast(32.dp.toPx()),
            )
            val moonRadius = (radius * 0.17f).coerceIn(9.dp.toPx(), 15.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.moonGlow, Color.Transparent),
                    center = moonOffset,
                    radius = moonRadius * 2.8f,
                ),
                center = moonOffset,
                radius = moonRadius * 2.8f,
            )
            drawCircle(
                color = theme.moonColor,
                radius = moonRadius,
                center = moonOffset,
            )

            // Back half of tilted orbital rings (behind planet)
            drawOrbitalRingHalf(
                center = center,
                radius = radius,
                tiltDeg = theme.ringTiltDeg,
                outerColor = theme.ringOuter,
                innerColor = theme.ringInner,
                accentColor = theme.ringAccent,
                frontHalf = false,
            )

            // 3D shaded planet sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = 0.96f),
                        0.18f to theme.planetHighlight,
                        0.58f to theme.planetMid,
                        1.0f to theme.planetShadow,
                    ),
                    center = Offset(center.x - radius * 0.30f, center.y - radius * 0.32f),
                    radius = radius * 1.38f,
                ),
                center = center,
                radius = radius,
            )

            // Subtle rim light inside lower edge of planet
            drawCircle(
                color = theme.ringInner.copy(alpha = 0.22f),
                radius = radius * 0.98f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Front half of tilted orbital rings (wrapping in front of planet)
            drawOrbitalRingHalf(
                center = center,
                radius = radius,
                tiltDeg = theme.ringTiltDeg,
                outerColor = theme.ringOuter,
                innerColor = theme.ringInner,
                accentColor = theme.ringAccent,
                frontHalf = true,
            )

            // Seamless bottom fade into deep space background
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1f to CosmicAuthPalette.BgBottom,
                    ),
                ),
            )
        }

        if (onBack != null) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .align(Alignment.TopStart),
            ) {
                Surface(
                    shape = CircleShape,
                    color = CosmicAuthPalette.BackBtnBg,
                    border = BorderStroke(1.25.dp, CosmicAuthPalette.BackBtnBorder),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(),
                                role = Role.Button,
                                onClick = onBack,
                            )
                            .testTag("top_bar_back"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = CosmicAuthPalette.TextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawOrbitalRingHalf(
    center: Offset,
    radius: Float,
    tiltDeg: Float,
    outerColor: Color,
    innerColor: Color,
    accentColor: Color,
    frontHalf: Boolean,
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val startAngle = if (frontHalf) 0f else 180f
        val rings = listOf(
            Triple(radius * 1.92f, radius * 0.56f, 2.2.dp.toPx() to outerColor.copy(alpha = 0.92f)),
            Triple(radius * 1.66f, radius * 0.45f, 8.dp.toPx() to innerColor.copy(alpha = 0.95f)),
            Triple(radius * 1.44f, radius * 0.36f, 2.dp.toPx() to accentColor.copy(alpha = 0.78f)),
        )
        rings.forEach { (rx, ry, strokeAndColor) ->
            drawArc(
                color = strokeAndColor.second,
                startAngle = startAngle,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = strokeAndColor.first),
            )
        }
    }
}

private fun DrawScope.drawCosmicStars(seed: Int) {
    var state = (seed * 1103515245 + 12345).toLong() and 0x7fffffffL
    fun nextFloat(): Float {
        state = (state * 1103515245L + 12345L) and 0x7fffffffL
        return state / 2147483647f
    }
    repeat(34) { idx ->
        val x = nextFloat() * size.width
        val y = nextFloat() * size.height * 0.88f
        val r = (if (idx % 9 == 0) 2.5f else if (idx % 4 == 0) 1.7f else 1.0f).dp.toPx()
        val alpha = 0.35f + nextFloat() * 0.62f
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r,
            center = Offset(x, y),
        )
    }
}

@Composable
internal fun CosmicRoleSphere(
    isParent: Boolean,
    sizeDp: Dp = 44.dp,
) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val r = size.minDimension / 2f
        val c = Offset(r, r)
        val highlight = if (isParent) Color(0xFFFFFFFF) else Color(0xFFF6FFD0)
        val mid = if (isParent) Color(0xFFB5C7EA) else Color(0xFFBAC475)
        val shadow = if (isParent) Color(0xFF28375A) else Color(0xFF2E3818)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to highlight,
                    0.35f to mid,
                    1f to shadow,
                ),
                center = Offset(r * 0.72f, r * 0.66f),
                radius = r * 1.4f,
            ),
            center = c,
            radius = r,
        )
    }
}

@Composable
internal fun CosmicGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    tag: String = "",
) {
    val shape = RoundedCornerShape(16.dp)
    val interactive = enabled && !isLoading
    val gradient = Brush.horizontalGradient(
        colors = listOf(CosmicAuthPalette.CtaLime, CosmicAuthPalette.CtaCyan),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(
                if (interactive) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    CosmicAuthPalette.CtaLime.copy(alpha = 0.28f),
                                    CosmicAuthPalette.CtaCyan.copy(alpha = 0.28f),
                                ),
                            ),
                            topLeft = Offset(-2.dp.toPx(), 4.dp.toPx()),
                            size = Size(size.width + 4.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(18.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .then(
                if (interactive) {
                    Modifier.background(gradient)
                } else {
                    Modifier.background(CosmicAuthPalette.CtaDisabledBg)
                },
            )
            .clickable(
                enabled = interactive,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = if (enabled) CosmicAuthPalette.CtaInk else CosmicAuthPalette.TextPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = text,
                fontFamily = AlexandriaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (interactive) CosmicAuthPalette.CtaInk else CosmicAuthPalette.CtaDisabledText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun CosmicOutlinedAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String = "",
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = CosmicAuthPalette.OutlinedBtnBg,
        border = BorderStroke(1.25.dp, CosmicAuthPalette.OutlinedBtnBorder),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Text(
                text = text,
                fontFamily = AlexandriaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (enabled) CosmicAuthPalette.TextPrimary else CosmicAuthPalette.CtaDisabledText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun CosmicAuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    isError: Boolean = false,
    errorText: String? = null,
    leadingIcon: ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    tag: String = "",
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(16.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontFamily = AlexandriaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            color = CosmicAuthPalette.TextPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            placeholder = {
                Text(
                    text = placeholder,
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 14.sp,
                    color = CosmicAuthPalette.TextPlaceholder,
                )
            },
            leadingIcon = leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isError) CosmicAuthPalette.ErrorPink else CosmicAuthPalette.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            trailingIcon = if (isPassword) {
                {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("${tag}_toggle_visibility"),
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                            tint = CosmicAuthPalette.TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                null
            },
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = AlexandriaFontFamily,
                color = CosmicAuthPalette.TextPrimary,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                onDone = {
                    focusManager.clearFocus()
                    onImeAction?.invoke()
                },
            ),
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CosmicAuthPalette.FieldBg,
                unfocusedContainerColor = CosmicAuthPalette.FieldBg,
                errorContainerColor = CosmicAuthPalette.ErrorBg,
                focusedBorderColor = CosmicAuthPalette.FieldFocusBorder,
                unfocusedBorderColor = CosmicAuthPalette.FieldBorder,
                errorBorderColor = CosmicAuthPalette.ErrorPink,
                focusedTextColor = CosmicAuthPalette.TextPrimary,
                unfocusedTextColor = CosmicAuthPalette.TextPrimary,
                errorTextColor = CosmicAuthPalette.TextPrimary,
                cursorColor = CosmicAuthPalette.CtaCyan,
                errorCursorColor = CosmicAuthPalette.ErrorPink,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .madarBringIntoViewOnFocus()
                .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier),
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                fontFamily = AlexandriaFontFamily,
                fontSize = 12.sp,
                color = CosmicAuthPalette.ErrorPink,
                modifier = Modifier
                    .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                    .then(if (tag.isNotBlank()) Modifier.testTag("${tag}_error") else Modifier),
            )
        }
    }
}

@Composable
internal fun CosmicRoleTogglePill(
    isStudentSelected: Boolean,
    onSelectParent: () -> Unit,
    onSelectStudent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = CosmicAuthPalette.RolePillContainer,
        border = BorderStroke(1.25.dp, CosmicAuthPalette.FieldBorder),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CosmicRolePillItem(
                label = "ولي أمر",
                selected = !isStudentSelected,
                onClick = onSelectParent,
                tag = "register_role_parent",
                modifier = Modifier.weight(1f),
            )
            CosmicRolePillItem(
                label = "طالب",
                selected = isStudentSelected,
                onClick = onSelectStudent,
                tag = "register_role_student",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CosmicRolePillItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val bg by animateColorAsState(
        targetValue = if (selected) CosmicAuthPalette.RolePillActive else Color.Transparent,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "cosmic_role_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) CosmicAuthPalette.RolePillActiveText else CosmicAuthPalette.TextPrimary,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "cosmic_role_fg",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = AlexandriaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.5.sp,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
internal fun CosmicFeedbackBanner(
    title: String,
    message: String,
    isSuccess: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (isSuccess) CosmicAuthPalette.SuccessMint.copy(alpha = 0.65f) else CosmicAuthPalette.ErrorPink.copy(alpha = 0.7f)
    val bgColor = if (isSuccess) CosmicAuthPalette.SuccessBg else CosmicAuthPalette.ErrorBg
    val accentColor = if (isSuccess) CosmicAuthPalette.SuccessMint else CosmicAuthPalette.ErrorPink

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                fontFamily = AlexandriaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = accentColor,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                fontFamily = AlexandriaFontFamily,
                fontSize = 12.5.sp,
                color = CosmicAuthPalette.TextPrimary.copy(alpha = 0.92f),
            )
        }
    }
}

internal fun cosmicOtpColors(usePinkIdleBorder: Boolean): OtpVisualColors {
    return OtpVisualColors(
        labelColor = CosmicAuthPalette.TextPrimary,
        emptyBoxBackground = CosmicAuthPalette.FieldBg,
        filledBoxBackground = CosmicAuthPalette.FieldBg,
        activeBoxBackground = Color(0xFF1F1750),
        errorBoxBackground = CosmicAuthPalette.ErrorBg,
        successBoxBackground = CosmicAuthPalette.SuccessBg,
        idleBorderColor = if (usePinkIdleBorder) CosmicAuthPalette.ErrorPink.copy(alpha = 0.8f) else CosmicAuthPalette.FieldBorder,
        filledBorderColor = if (usePinkIdleBorder) CosmicAuthPalette.ErrorPink else CosmicAuthPalette.FieldFocusBorder,
        activeBorderColor = if (usePinkIdleBorder) CosmicAuthPalette.CtaCyan else CosmicAuthPalette.CtaCyan,
        errorBorderColor = CosmicAuthPalette.ErrorPink,
        successBorderColor = CosmicAuthPalette.SuccessMint,
        textColor = CosmicAuthPalette.TextPrimary,
        errorTextColor = CosmicAuthPalette.ErrorPink,
        successTextColor = CosmicAuthPalette.SuccessMint,
        helperTextColor = CosmicAuthPalette.TextSecondary,
        cursorColor = CosmicAuthPalette.CtaCyan,
        separatorColor = CosmicAuthPalette.TextSecondary.copy(alpha = 0.7f),
        timerColor = CosmicAuthPalette.TextSecondary,
        boxCornerRadius = 14.dp,
        idleBorderWidth = 1.25.dp,
        activeBorderWidth = 1.8.dp,
    )
}
