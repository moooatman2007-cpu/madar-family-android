package com.example.presentation.screens.auth

import com.example.BuildConfig
import com.example.data.SupabaseClientProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.formatGroupedCode
import com.example.core.config.MadarCodeConfig
import com.example.core.designsystem.MadarThemeTokens
import com.example.presentation.screens.student.cosmic.AlexandriaFontFamily
import com.example.presentation.state.AuthUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
) {
    val scale = remember { Animatable(0.92f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        launch { alpha.animateTo(1f, tween(420)) }
        delay(1100)
        onFinished()
    }

    CosmicAuthTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1F1254), CosmicAuthPalette.BgTop, CosmicAuthPalette.BgBottom),
                    ),
                )
                .safeDrawingPadding()
                .testTag("splash_screen"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.44f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF5D2BFF).copy(alpha = 0.25f), Color.Transparent),
                        center = c,
                        radius = size.minDimension * 0.56f,
                    ),
                    center = c,
                    radius = size.minDimension * 0.56f,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.09f),
                    radius = size.minDimension * 0.34f,
                    center = c,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.48f,
                    center = c,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = CosmicAuthPalette.CtaCyan,
                    radius = 5.dp.toPx(),
                    center = Offset(c.x + size.minDimension * 0.24f, c.y - size.minDimension * 0.24f),
                )
                drawCircle(
                    color = CosmicAuthPalette.CtaLime,
                    radius = 3.5.dp.toPx(),
                    center = Offset(c.x - size.minDimension * 0.30f, c.y + size.minDimension * 0.16f),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value)
                    .padding(32.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF141036),
                    border = BorderStroke(1.5.dp, CosmicAuthPalette.CtaCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.size(100.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_madar_logo),
                        contentDescription = "شعار مدار للأسرة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "MADAR FAMILY",
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CosmicAuthPalette.CtaCyan.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "مدار للأسرة",
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = CosmicAuthPalette.TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "حساب واحد يجمع أبناءك وجميع مدرسيهم في مساحة واضحة",
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 14.sp,
                    color = CosmicAuthPalette.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(34.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .width(156.dp)
                        .height(4.dp)
                        .clip(CircleShape),
                    color = CosmicAuthPalette.CtaLime,
                    trackColor = Color.White.copy(alpha = 0.16f),
                )
            }
        }
    }
}

@Composable
fun WelcomeScreen(
    onSignInClick: () -> Unit,
    onCreateParentAccountClick: () -> Unit,
    onStudentLoginClick: () -> Unit,
    onEnterPreviewMode: () -> Unit,
    onEnterEmptyProductionMode: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding()),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState())
                        .testTag("welcome_screen"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.WELCOME,
                            height = 292.dp,
                            planetRadiusDp = 72.dp,
                            planetCenterYFraction = 0.56f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "مدار للأسرة",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "متابعة تعليمية تجمع ولي الأمر والطالب والمدرس في مكان واحد",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )

                        Spacer(Modifier.height(32.dp))

                        Text(
                            text = "ادخل بصفتك",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicWelcomeRoleCard(
                            title = "ولي الأمر",
                            subtitle = "تابع أبناءك ومدرسيهم",
                            isParent = true,
                            onClick = onSignInClick,
                            tag = "welcome_sign_in",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicWelcomeRoleCard(
                            title = "طالب",
                            subtitle = "دروسك وواجباتك ومدرسك",
                            isParent = false,
                            onClick = onStudentLoginClick,
                            tag = "welcome_student_login",
                        )

                        Spacer(Modifier.height(22.dp))

                        CosmicInlineFooterLink(
                            prefix = "جديد هنا؟",
                            action = "أنشئ حساب",
                            onClick = onCreateParentAccountClick,
                            tag = "welcome_create_account",
                        )

                        if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                            Spacer(Modifier.height(16.dp))
                            CosmicDebugPreviewCard(
                                title = "بيئة المعاينة التطويرية",
                                description = "الخلفية غير مهيأة حاليًا؛ يمكنك فتح المعاينة أو الحالة الإنتاجية الفارغة.",
                                primaryLabel = "دخول وضع المعاينة",
                                onPrimaryClick = onEnterPreviewMode,
                                primaryTag = "welcome_preview_mode",
                                secondaryLabel = "فتح الحالة الإنتاجية الفارغة",
                                onSecondaryClick = onEnterEmptyProductionMode,
                                secondaryTag = "welcome_production_empty",
                            )
                        }

                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmicWelcomeRoleCard(
    title: String,
    subtitle: String,
    isParent: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = CosmicAuthPalette.RoleCardBg,
        border = BorderStroke(1.25.dp, CosmicAuthPalette.RoleCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 82.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CosmicRoleSphere(isParent = isParent, sizeDp = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CosmicAuthPalette.TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = AlexandriaFontFamily,
                    fontSize = 12.5.sp,
                    color = CosmicAuthPalette.TextSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = CosmicAuthPalette.TextPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
fun SignInScreen(
    authState: AuthUiState,
    onUpdateField: (identifier: String?, password: String?) -> Unit,
    onSubmit: () -> Unit,
    onRecoverClick: () -> Unit,
    onVerifyClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onEnterPreviewMode: () -> Unit,
    onBack: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val visibleFeedback = filterCredentialEntryFeedback(authState)

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .testTag("signin_screen")
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.LOGIN,
                            height = 256.dp,
                            planetRadiusDp = 66.dp,
                            planetCenterYFraction = 0.54f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "أهلًا بعودتك",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "سجّل دخولك كولي أمر",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 14.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(22.dp))

                        CosmicAuthTextField(
                            value = authState.identifier,
                            onValueChange = { onUpdateField(it, null) },
                            label = "البريد الإلكتروني",
                            placeholder = "name@example.com",
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            tag = "signin_identifier_input",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = authState.password,
                            onValueChange = { onUpdateField(null, it) },
                            label = "كلمة المرور",
                            placeholder = "اكتب كلمة المرور",
                            isPassword = true,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            onImeAction = onSubmit,
                            tag = "signin_password_input",
                        )

                        Spacer(Modifier.height(4.dp))

                        Surface(
                            onClick = onRecoverClick,
                            shape = RoundedCornerShape(12.dp),
                            color = CosmicAuthPalette.BgBottom.copy(alpha = 0f),
                            modifier = Modifier
                                .align(Alignment.End)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("signin_recover_button"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "نسيت كلمة المرور؟",
                                    fontFamily = AlexandriaFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline,
                                    color = CosmicAuthPalette.TextPrimary,
                                )
                            }
                        }

                        if (visibleFeedback != null) {
                            Spacer(Modifier.height(6.dp))
                            CosmicFeedbackBanner(
                                title = visibleFeedback.first,
                                message = visibleFeedback.second,
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        CosmicGradientButton(
                            text = "تسجيل الدخول",
                            onClick = onSubmit,
                            isLoading = authState.isSubmitting,
                            tag = "signin_submit_button",
                        )

                        Spacer(Modifier.height(12.dp))

                        CosmicOutlinedAuthButton(
                            text = "الدخول برمز على البريد",
                            onClick = onVerifyClick,
                            tag = "signin_verify_button",
                        )

                        Spacer(Modifier.height(18.dp))

                        CosmicInlineFooterLink(
                            prefix = "ليس لديك حساب؟",
                            action = "أنشئ حساب",
                            onClick = onCreateAccountClick,
                            tag = "signin_create_account",
                        )

                        if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                            Spacer(Modifier.height(16.dp))
                            CosmicDebugPreviewCard(
                                title = "معاينة حساب ولي الأمر",
                                description = "يمكنك دخول لوحة ولي الأمر ببيانات تجريبية عند عدم ربط الخلفية.",
                                primaryLabel = "دخول المعاينة",
                                onPrimaryClick = onEnterPreviewMode,
                                primaryTag = "signin_preview_button",
                            )
                        }

                        Spacer(Modifier.height(22.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

@Composable
private fun StableHeroFade(
    visible: Boolean,
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible || reduceMotion) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 280, easing = FastOutSlowInEasing),
        label = "cosmic_hero_alpha",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Keep hero controls hit-testable during the entrance fade.
            // A fully transparent graphics layer can be excluded from pointer hit-testing.
            .graphicsLayer { this.alpha = alpha.coerceAtLeast(0.1f) },
    ) {
        content()
    }
}

private fun filterSignInFeedback(authState: AuthUiState): Pair<String, String>? {
    val msg = authState.feedbackMessage?.takeIf { it.isNotBlank() } ?: return null
    val title = authState.feedbackTitle?.takeIf { it.isNotBlank() } ?: "تنبيه"
    return title to msg
}

private fun filterCredentialEntryFeedback(authState: AuthUiState): Pair<String, String>? {
    val feedback = filterSignInFeedback(authState) ?: return null
    val message = "${feedback.first} ${feedback.second}"
    return feedback.takeUnless {
        message.contains("رمز التحقق") || message.contains("رمز الدخول")
    }
}

@Composable
fun RegisterParentScreen(
    authState: AuthUiState,
    onUpdateField: (fullName: String?, email: String?, phone: String?, password: String?) -> Unit,
    onSubmit: () -> Unit,
    onVerifyClick: () -> Unit,
    onBack: () -> Unit,
    onSwitchToStudentRegister: () -> Unit = {},
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val serverFeedback = filterSignInFeedback(authState)
    val serverMessage = serverFeedback?.second
    val serverNameError = serverMessage?.takeIf {
        nameError == null && (it.contains("الاسم") || it.contains("name", ignoreCase = true))
    }
    val serverEmailError = serverMessage?.takeIf {
        emailError == null && serverNameError == null && (it.contains("البريد") || it.contains("email", ignoreCase = true))
    }
    val serverPasswordError = serverMessage?.takeIf {
        passwordError == null && serverNameError == null && serverEmailError == null &&
            (it.contains("كلمة المرور") || it.contains("password", ignoreCase = true))
    }
    val unmappedServerFeedback = serverFeedback?.takeIf {
        serverNameError == null && serverEmailError == null && serverPasswordError == null
    }

    val effectiveNameError = nameError ?: serverNameError
    val effectiveEmailError = emailError ?: serverEmailError
    val effectivePasswordError = passwordError ?: serverPasswordError

    val validateAndSubmit: () -> Unit = {
        val cleanName = authState.fullName.trim()
        val cleanEmail = authState.email.trim().lowercase()
        val nextNameErr = if (cleanName.isBlank()) "أدخل الاسم الكامل." else null
        val nextEmailErr = if (!cleanEmail.contains("@")) "أدخل بريدًا إلكترونيًا صحيحًا." else null
        val nextPasswordErr = if (authState.password.length < 8) "كلمة المرور يجب ألا تقل عن 8 أحرف." else null

        nameError = nextNameErr
        emailError = nextEmailErr
        passwordError = nextPasswordErr

        if (nextNameErr == null && nextEmailErr == null && nextPasswordErr == null) {
            onSubmit()
        }
    }

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
            modifier = Modifier.testTag("register_parent_screen"),
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.PARENT_SIGNUP,
                            height = 210.dp,
                            planetRadiusDp = 56.dp,
                            planetCenterYFraction = 0.56f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "حساب جديد",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "خطوة واحدة وتبدأ المتابعة",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 13.5.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(18.dp))

                        CosmicRoleTogglePill(
                            isStudentSelected = false,
                            onSelectParent = {},
                            onSelectStudent = onSwitchToStudentRegister,
                        )

                        Spacer(Modifier.height(18.dp))

                        CosmicAuthTextField(
                            value = authState.fullName,
                            onValueChange = {
                                nameError = null
                                onUpdateField(it, null, null, null)
                            },
                            label = "الاسم الكامل",
                            placeholder = "مثال: محمد علي",
                            isError = effectiveNameError != null,
                            errorText = effectiveNameError,
                            imeAction = ImeAction.Next,
                            tag = "register_name_input",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = authState.email,
                            onValueChange = {
                                emailError = null
                                onUpdateField(null, it, null, null)
                            },
                            label = "البريد الإلكتروني",
                            placeholder = "name@example.com",
                            isError = effectiveEmailError != null,
                            errorText = effectiveEmailError,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            tag = "register_email_input",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = authState.password,
                            onValueChange = {
                                passwordError = null
                                onUpdateField(null, null, null, it)
                            },
                            label = "كلمة المرور",
                            placeholder = "8 أحرف على الأقل",
                            isPassword = true,
                            isError = effectivePasswordError != null,
                            errorText = effectivePasswordError,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            onImeAction = validateAndSubmit,
                            tag = "register_password_input",
                        )

                        if (unmappedServerFeedback != null) {
                            Spacer(Modifier.height(12.dp))
                            CosmicFeedbackBanner(
                                title = unmappedServerFeedback.first,
                                message = unmappedServerFeedback.second,
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        CosmicGradientButton(
                            text = "إنشاء الحساب",
                            onClick = validateAndSubmit,
                            isLoading = authState.isSubmitting,
                            tag = "register_submit_button",
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "الطالب يدخل كود التسجيل بدل الاسم",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 12.5.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (authState.pendingVerificationEmail.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button, onClick = onVerifyClick)
                                    .padding(horizontal = 10.dp)
                                    .testTag("register_open_verify_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "إدخال الرمز المرسل إلى ${authState.pendingVerificationEmail}",
                                    fontFamily = AlexandriaFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline,
                                    color = CosmicAuthPalette.CtaCyan,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

@Composable
fun RecoverAccountScreen(
    authState: AuthUiState,
    onUpdateIdentifier: (String) -> Unit,
    onSubmit: () -> Unit,
    onGoToVerify: () -> Unit,
    onBack: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.RECOVER,
                            height = 258.dp,
                            planetRadiusDp = 66.dp,
                            planetCenterYFraction = 0.56f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "استعادة الحساب",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "إعادة تعيين الوصول لحساب ولي الأمر",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 14.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "سنرسل رمز تحقق إلى بريدك المسجل. بعد تأكيده يمكنك إنشاء كلمة مرور جديدة.",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 21.sp,
                            color = CosmicAuthPalette.TextPrimary.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )

                        Spacer(Modifier.height(22.dp))

                        CosmicAuthTextField(
                            value = authState.identifier,
                            onValueChange = onUpdateIdentifier,
                            label = "البريد الإلكتروني أو رقم الجوال",
                            placeholder = "البريد الإلكتروني أو رقم الجوال",
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                            onImeAction = onSubmit,
                            tag = "recover_identifier_input",
                        )

                        if (authState.feedbackMessage != null) {
                            Spacer(Modifier.height(12.dp))
                            CosmicFeedbackBanner(
                                title = authState.feedbackTitle ?: "تنبيه",
                                message = authState.feedbackMessage,
                                isSuccess = authState.feedbackTitle.orEmpty().startsWith("تم "),
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        CosmicGradientButton(
                            text = "إرسال رمز استعادة كلمة المرور",
                            onClick = onSubmit,
                            isLoading = authState.isSubmitting,
                            tag = "recover_submit_button",
                        )

                        Spacer(Modifier.height(12.dp))

                        CosmicOutlinedAuthButton(
                            text = "الانتقال لإدخال رمز التحقق",
                            onClick = onGoToVerify,
                        )

                        Spacer(Modifier.height(24.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

@Composable
fun VerifyCodeScreen(
    authState: AuthUiState,
    onUpdateCode: (String) -> Unit,
    onUpdatePassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onResendClick: () -> Unit,
    onBack: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val emailToDisplay = authState.pendingVerificationEmail
        .ifBlank { authState.email }
        .ifBlank { authState.identifier }
        .ifBlank { "a***@gmail.com" }

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
            modifier = Modifier.testTag("verify_code_screen"),
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.OTP,
                            height = 248.dp,
                            planetRadiusDp = 64.dp,
                            planetCenterYFraction = 0.54f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp)
                            .testTag("madar_otp_container"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "رمز التحقق",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "أرسلنا رمز التحقق إلى ${emailOrPhoneMasked(emailToDisplay)}",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 13.5.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClick = onBack)
                                .padding(horizontal = 12.dp)
                                .testTag("change_email_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "تغيير البريد",
                                fontFamily = AlexandriaFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                                color = CosmicAuthPalette.TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        val feedbackTitle = authState.feedbackTitle.orEmpty()
                        val isPositiveFeedback = authState.otpVerified ||
                            feedbackTitle.startsWith("تم ") ||
                            feedbackTitle.startsWith("تمت ") ||
                            feedbackTitle.startsWith("الحساب بانتظار")
                        val otpErrorMessage = authState.feedbackMessage?.takeIf { !isPositiveFeedback }
                        val otpSuccessMessage = authState.feedbackMessage?.takeIf { isPositiveFeedback }

                        OtpInput(
                            length = authState.otpLength,
                            value = authState.otpCode,
                            onValueChange = onUpdateCode,
                            onComplete = { onSubmit() },
                            mode = OtpInputMode.DIGITS_ONLY,
                            isLoading = authState.isSubmitting,
                            errorMessage = otpErrorMessage,
                            successMessage = otpSuccessMessage,
                            autoSubmit = authState.otpLength != null && (!authState.requiresPasswordSetup || authState.password.length >= 8),
                            autoFocus = true,
                            showConfirmButton = true,
                            confirmEnabledOverride = if (authState.otpVerified) true else null,
                            showResend = true,
                            onResendClick = onResendClick,
                            visualColors = cosmicOtpColors(usePinkIdleBorder = true),
                            confirmButtonContent = { text, onClick, isLoading, enabled, tag ->
                                CosmicGradientButton(
                                    text = text,
                                    onClick = onClick,
                                    isLoading = isLoading,
                                    enabled = enabled,
                                    tag = tag,
                                )
                            },
                            resendButtonContent = { text, enabled, onClick, tag ->
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                                        .padding(horizontal = 12.dp)
                                        .testTag(tag),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = text,
                                        fontFamily = AlexandriaFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = TextDecoration.Underline,
                                        color = if (enabled) CosmicAuthPalette.CtaCyan else CosmicAuthPalette.CtaDisabledText,
                                    )
                                }
                            },
                        )

                        if (authState.requiresPasswordSetup) {
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = CosmicAuthPalette.RoleCardBg,
                                border = BorderStroke(1.dp, CosmicAuthPalette.FieldBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    CosmicAuthTextField(
                                        value = authState.password,
                                        onValueChange = onUpdatePassword,
                                        label = if (authState.otpVerified) "كلمة المرور الجديدة" else "أنشئ كلمة مرور جديدة",
                                        placeholder = "8 أحرف على الأقل",
                                        isPassword = true,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                        onImeAction = onSubmit,
                                        tag = "verify_new_password_input",
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "سنربط كلمة المرور الجديدة بهذا الحساب بعد نجاح التحقق من الرمز.",
                                        fontFamily = AlexandriaFontFamily,
                                        fontSize = 12.sp,
                                        color = CosmicAuthPalette.TextSecondary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

private fun emailOrPhoneMasked(email: String): String {
    if (!email.contains("@")) return email
    val parts = email.split("@")
    val name = parts[0]
    val maskedName = if (name.length <= 1) "a***" else "${name.first()}***"
    return "$maskedName@${parts[1]}"
}

@Composable
fun StudentSignInScreen(
    authState: AuthUiState,
    onUpdateField: (identifier: String?, password: String?) -> Unit,
    onSubmit: () -> Unit,
    onRecoverClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onEnterStudentPreviewMode: () -> Unit,
    onEnterStudentEmptyProductionMode: () -> Unit,
    onBack: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val visibleFeedback = filterCredentialEntryFeedback(authState)

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .testTag("student_sign_in_screen")
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.LOGIN,
                            height = 250.dp,
                            planetRadiusDp = 64.dp,
                            planetCenterYFraction = 0.54f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "أهلًا بعودتك",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "سجّل دخولك كطالب",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 14.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(22.dp))

                        CosmicAuthTextField(
                            value = authState.identifier,
                            onValueChange = { onUpdateField(it, null) },
                            label = "البريد الإلكتروني للطالب",
                            placeholder = "student@example.com",
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            tag = "student_signin_identifier_input",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = authState.password,
                            onValueChange = { onUpdateField(null, it) },
                            label = "كلمة المرور",
                            placeholder = "اكتب كلمة المرور",
                            isPassword = true,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            onImeAction = onSubmit,
                            tag = "student_signin_password_input",
                        )

                        Spacer(Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClick = onRecoverClick)
                                .padding(horizontal = 6.dp)
                                .testTag("student_signin_recover_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "نسيت كلمة المرور؟",
                                fontFamily = AlexandriaFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                                color = CosmicAuthPalette.TextPrimary,
                            )
                        }

                        if (visibleFeedback != null) {
                            Spacer(Modifier.height(6.dp))
                            CosmicFeedbackBanner(
                                title = visibleFeedback.first,
                                message = visibleFeedback.second,
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        CosmicGradientButton(
                            text = "دخول الطالب",
                            onClick = onSubmit,
                            isLoading = authState.isSubmitting,
                            tag = "student_signin_submit_button",
                        )

                        Spacer(Modifier.height(12.dp))

                        CosmicOutlinedAuthButton(
                            text = "إنشاء حساب طالب بكود الدعوة",
                            onClick = onRegisterClick,
                            tag = "student_register_open_button",
                        )

                        if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                            Spacer(Modifier.height(18.dp))
                            CosmicDebugPreviewCard(
                                title = "معاينة تجربة الطالب (أحمد المنصور)",
                                description = "تُفتح هذه المعاينة بهوية طالب موثقة مرتبطة بالطالب أحمد فقط.",
                                primaryLabel = "دخول معاينة تجربة الطالب",
                                onPrimaryClick = onEnterStudentPreviewMode,
                                primaryTag = "student_enter_preview_button",
                                secondaryLabel = "فتح حالة الطالب الإنتاجية (قبل ربط الخلفية)",
                                onSecondaryClick = onEnterStudentEmptyProductionMode,
                                secondaryTag = "student_enter_production_empty_button",
                            )
                        }

                        Spacer(Modifier.height(22.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

@Composable
fun StudentRegisterScreen(
    authState: AuthUiState,
    onSubmit: (email: String, password: String, inviteCode: String) -> Unit,
    onBack: () -> Unit,
    onSwitchToParentRegister: () -> Unit = {},
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    var email by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    // Never persist credentials in the Activity saved-state Bundle.
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var inviteCodeError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }

    val serverFeedback = filterSignInFeedback(authState)
    val serverMessage = serverFeedback?.second
    val serverInviteError = serverMessage?.takeIf {
        inviteCodeError == null && (it.contains("كود") || it.contains("الدعوة"))
    }
    val serverEmailError = serverMessage?.takeIf {
        emailError == null && serverInviteError == null && (it.contains("البريد") || it.contains("email", ignoreCase = true))
    }
    val serverPasswordError = serverMessage?.takeIf {
        passwordError == null && serverInviteError == null && serverEmailError == null &&
            (it.contains("كلمة المرور") || it.contains("password", ignoreCase = true))
    }
    val unmappedServerFeedback = serverFeedback?.takeIf {
        serverInviteError == null && serverEmailError == null && serverPasswordError == null
    }

    val effectiveInviteError = inviteCodeError ?: serverInviteError
    val effectiveEmailError = emailError ?: serverEmailError
    val effectivePasswordError = passwordError ?: serverPasswordError

    val validateAndSubmit: () -> Unit = {
        val cleanEmail = email.trim().lowercase()
        val nextInviteErr = if (inviteCode.count { it in 'A'..'Z' || it in '0'..'9' } < MadarCodeConfig.INVITE_CODE_MIN_LENGTH) {
            "كود الدعوة غير مكتمل."
        } else null
        val nextEmailErr = if (!cleanEmail.contains("@")) {
            "أدخل بريدًا إلكترونيًا صحيحًا."
        } else null
        val nextPasswordErr = if (password.length < 8) {
            "كلمة المرور يجب ألا تقل عن 8 أحرف."
        } else null
        val nextConfirmErr = if (password != confirmPassword) {
            "كلمتا المرور غير متطابقتين."
        } else null

        inviteCodeError = nextInviteErr
        emailError = nextEmailErr
        passwordError = nextPasswordErr
        confirmPasswordError = nextConfirmErr

        if (nextInviteErr == null && nextEmailErr == null && nextPasswordErr == null && nextConfirmErr == null) {
            onSubmit(cleanEmail, password, inviteCode)
        }
    }

    CosmicAuthTheme {
        Scaffold(
            containerColor = CosmicAuthPalette.BgBottom,
            modifier = Modifier.testTag("student_register_screen"),
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicAuthPalette.BgBottom)
                    .padding(bottom = padding.calculateBottomPadding())
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                val minScreenHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minScreenHeight)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StableHeroFade(visible = visible, reduceMotion = reduceMotion) {
                        CosmicPlanetHero(
                            theme = CosmicPlanetTheme.STUDENT_SIGNUP,
                            height = 190.dp,
                            planetRadiusDp = 50.dp,
                            planetCenterYFraction = 0.56f,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "حساب جديد",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = CosmicAuthPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "خطوة واحدة وتبدأ المتابعة",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 13.5.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(16.dp))

                        CosmicRoleTogglePill(
                            isStudentSelected = true,
                            onSelectParent = onSwitchToParentRegister,
                            onSelectStudent = {},
                        )

                        Spacer(Modifier.height(16.dp))

                        OtpInput(
                            length = authState.studentActivationCodeLength,
                            value = inviteCode,
                            onValueChange = { clean ->
                                inviteCodeError = null
                                inviteCode = formatGroupedCode(clean)
                            },
                            onComplete = {},
                            mode = OtpInputMode.ALPHANUMERIC,
                            groupSize = MadarCodeConfig.INVITE_CODE_GROUP_SIZE,
                            autoSubmit = false,
                            showConfirmButton = false,
                            showResend = false,
                            label = "كود تسجيل الطالب",
                            helperText = "أدخل الكود من المدرس أو ولي الأمر (مثال: AB12-CD34-EF56)",
                            isError = effectiveInviteError != null,
                            errorMessage = effectiveInviteError,
                            inputTag = "student_register_invite_code",
                            boxTagPrefix = "student_register_code_box",
                            containerTag = "student_register_code_container",
                            visualColors = cosmicOtpColors(usePinkIdleBorder = false),
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = email,
                            onValueChange = {
                                emailError = null
                                email = it
                            },
                            label = "البريد الإلكتروني للطالب",
                            placeholder = "student@example.com",
                            isError = effectiveEmailError != null,
                            errorText = effectiveEmailError,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            tag = "student_register_email",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = password,
                            onValueChange = {
                                passwordError = null
                                if (confirmPasswordError != null && confirmPassword == it) {
                                    confirmPasswordError = null
                                }
                                password = it
                            },
                            label = "كلمة المرور",
                            placeholder = "8 أحرف على الأقل",
                            isPassword = true,
                            isError = effectivePasswordError != null,
                            errorText = effectivePasswordError,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next,
                            tag = "student_register_password",
                        )

                        Spacer(Modifier.height(14.dp))

                        CosmicAuthTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPasswordError = null
                                confirmPassword = it
                            },
                            label = "تأكيد كلمة المرور",
                            placeholder = "أعد كتابة كلمة المرور",
                            isPassword = true,
                            isError = confirmPasswordError != null,
                            errorText = confirmPasswordError,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            onImeAction = validateAndSubmit,
                            tag = "student_register_confirm_password",
                        )

                        if (unmappedServerFeedback != null) {
                            Spacer(Modifier.height(12.dp))
                            CosmicFeedbackBanner(
                                title = unmappedServerFeedback.first,
                                message = unmappedServerFeedback.second,
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        CosmicGradientButton(
                            text = "إنشاء الحساب وربطه بسجل الطالب",
                            onClick = validateAndSubmit,
                            isLoading = authState.isSubmitting,
                            tag = "student_register_submit",
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "الكود صالح للاستخدام مرة واحدة فقط من المدرس أو ولي الأمر.",
                            fontFamily = AlexandriaFontFamily,
                            fontSize = 12.5.sp,
                            color = CosmicAuthPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(22.dp))
                    }
                }
                CosmicAuthBackButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

@Composable
private fun CosmicInlineFooterLink(
    prefix: String,
    action: String,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = prefix,
            fontFamily = AlexandriaFontFamily,
            fontSize = 13.5.sp,
            color = CosmicAuthPalette.TextSecondary,
        )
        Text(
            text = action,
            fontFamily = AlexandriaFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
            color = CosmicAuthPalette.TextPrimary,
        )
    }
}

@Composable
private fun CosmicDebugPreviewCard(
    title: String,
    description: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    primaryTag: String,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    secondaryTag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CosmicAuthPalette.RoleCardBg.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, CosmicAuthPalette.FieldBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                fontFamily = AlexandriaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = CosmicAuthPalette.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                fontFamily = AlexandriaFontFamily,
                fontSize = 12.sp,
                color = CosmicAuthPalette.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            CosmicOutlinedAuthButton(
                text = primaryLabel,
                onClick = onPrimaryClick,
                tag = primaryTag,
            )
            if (secondaryLabel != null && onSecondaryClick != null && secondaryTag != null) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onSecondaryClick)
                        .testTag(secondaryTag),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryLabel,
                        fontFamily = AlexandriaFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CosmicAuthPalette.CtaCyan,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
