package com.example.presentation.screens.auth

import com.example.BuildConfig
import com.example.data.SupabaseClientProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.components.MadarSecondaryButton
import com.example.core.components.MadarTextButton
import com.example.core.components.MadarTextField
import com.example.core.components.Madar3DIcon
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarPalette
import com.example.core.designsystem.MadarThemeTokens
import com.example.presentation.state.AuthUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
) {
    val scale = remember { Animatable(0.9f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        launch { alpha.animateTo(1f, tween(420)) }
        delay(1200)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MadarPalette.Cobalt)
            .safeDrawingPadding()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle editorial orbital arcs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.42f)
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension * 0.36f,
                center = c,
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.minDimension * 0.52f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = MadarPalette.CitrusGlow.copy(alpha = 0.7f),
                radius = 5.dp.toPx(),
                center = Offset(c.x + size.minDimension * 0.26f, c.y - size.minDimension * 0.25f),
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
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 28.dp),
                color = MadarPalette.EditorialPaper,
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier.size(104.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_madar_logo),
                    contentDescription = "شعار مدار للأسرة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "MADAR FAMILY",
                style = MadarEditorialText.editorialIndex,
                color = Color.White.copy(alpha = 0.74f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "مدار للأسرة",
                style = MaterialTheme.typography.displaySmall,
                color = MadarPalette.EditorialPaper,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "حساب واحد يجمع أبناءك وجميع مدرسيهم في مساحة واضحة",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(150.dp)
                    .height(4.dp)
                    .clip(CircleShape),
                color = MadarPalette.CitrusGlow,
                trackColor = Color.White.copy(alpha = 0.18f),
            )
        }
    }
}

private data class OnboardingPage(
    val indexCode: String,
    val title: String,
    val description: String,
    val imageRes: Int,
    val badge: String,
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val pages = remember {
        listOf(
            OnboardingPage(
                indexCode = "01 / 03",
                title = "تابع أبناءك من مكان واحد",
                description = "حساب أسري موحد يجمع ملفات جميع أبنائك مهما اختلفت مراحلهم الدراسية دون تعدد الحسابات.",
                imageRes = R.drawable.img_onboarding_family,
                badge = "متابعة موحدة",
            ),
            OnboardingPage(
                indexCode = "02 / 03",
                title = "استقلالية كاملة لكل مدرس",
                description = "اطلع على كل مدرس مرتبط بكل طالب بشكل منفصل ومنظم؛ دون أي تداخل في الدرجات أو المدفوعات.",
                imageRes = R.drawable.img_onboarding_teachers,
                badge = "فصل ذكي",
            ),
            OnboardingPage(
                indexCode = "03 / 03",
                title = "الحضور والواجبات والنتائج أولًا بأول",
                description = "تقارير دقيقة، حضور فوري، اختبارات قادمة، وجدول أسبوعي منسق بتنبيهات واضحة.",
                imageRes = R.drawable.img_onboarding_tracking,
                badge = "رؤية شاملة",
            ),
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("onboarding_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = pages[pagerState.currentPage].indexCode,
                        style = MadarEditorialText.editorialIndex,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    MadarBadge(text = pages[pagerState.currentPage].badge, tone = MadarBadgeTone.NAVY)
                }
                MadarTextButton(
                    text = "تخطي",
                    onClick = onComplete,
                    tag = "onboarding_skip",
                )
            }

            HorizontalDivider(color = ext.hairline, modifier = Modifier.padding(top = 6.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { index ->
                val page = pages[index]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = MadarThemeTokens.shapes.asymmetricHero,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp),
                    ) {
                        Image(
                            painter = painterResource(id = page.imageRes),
                            contentDescription = page.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = page.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Editorial ruler progress bar + step indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(pages.size) { idx ->
                        val active = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 32.dp else 10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else ext.hairlineStrong,
                                ),
                        )
                    }
                }
                Text(
                    text = "مدار للأسرة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val isLast = pagerState.currentPage == pages.lastIndex
            MadarPrimaryButton(
                text = if (isLast) "ابدأ الآن" else "التالي",
                onClick = {
                    if (isLast) {
                        onComplete()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                leadingIcon = if (!isLast) Icons.AutoMirrored.Rounded.ArrowForward else null,
                tag = if (isLast) "onboarding_start" else "onboarding_next",
            )
            Spacer(Modifier.height(8.dp))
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
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("welcome_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Editorial Asymmetric Header
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + slideInVertically { it / 8 },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MadarThemeTokens.shapes.asymmetricHero)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF111B3A),
                                        Color(0xFF4F46E5),
                                        Color(0xFF087F79),
                                    ),
                                ),
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.20f), MadarThemeTokens.shapes.asymmetricHero),
                    ) {
                        Column(modifier = Modifier.padding(22.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_madar_logo),
                                    contentDescription = "شعار مدار",
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "منصة التعليم الأسري",
                                        style = MadarEditorialText.editorialIndex,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                    Text(
                                        text = "مدار للأسرة",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = Color.White,
                                    )
                                }
                                Madar3DIcon(
                                    imageVector = Icons.Rounded.FamilyRestroom,
                                    size = 64.dp,
                                    tone = MadarBadgeTone.POSITIVE,
                                    contentDescription = "الأسرة",
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "مساحة واحدة تجمع أبناءك ومدرسيهم، وتمنح كل طالب بوابته الخاصة لمتابعة رحلته التعليمية.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                }

                // Authenticated Portals
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الدخول الموثق",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.navyHeading,
                    )
                    MadarPrimaryButton(
                        text = "تسجيل الدخول (ولي الأمر)",
                        onClick = onSignInClick,
                        leadingIcon = Icons.Rounded.Lock,
                        tag = "welcome_sign_in",
                    )
                    MadarSecondaryButton(
                        text = "إنشاء حساب ولي أمر",
                        onClick = onCreateParentAccountClick,
                        leadingIcon = Icons.Rounded.Person,
                        tag = "welcome_create_account",
                    )
                    MadarOutlinedButton(
                        text = "تسجيل الدخول كطالب",
                        onClick = onStudentLoginClick,
                        leadingIcon = Icons.Rounded.School,
                        tag = "welcome_student_login",
                    )
                }

                if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                    // Interactive Preview Sandbox Band
                    MadarEditorialBand {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "معاينة تجربة ولي الأمر",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.navyHeading,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "يمكنك استعراض جميع شاشات ولي الأمر ببيانات معاينة منفصلة تمامًا عن الإنتاج، أو اختبار الواجهة الفارغة قبل ربط الخلفية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    MadarPrimaryButton(
                        text = "دخول وضع المعاينة التفاعلية",
                        onClick = onEnterPreviewMode,
                        leadingIcon = Icons.Rounded.PlayCircleOutline,
                        tag = "welcome_preview_mode",
                    )
                    Spacer(Modifier.height(6.dp))
                    MadarTextButton(
                        text = "فتح الحالة الإنتاجية (قبل ربط الخلفية)",
                        onClick = onEnterEmptyProductionMode,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        tag = "welcome_production_empty",
                    )
                    }
                }
            }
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
    onEnterPreviewMode: () -> Unit,
    onBack: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "تسجيل الدخول", showBack = true, onBackClick = onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "بوابة ولي الأمر",
                        style = MadarEditorialText.editorialIndex,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "دخول ولي الأمر الموحد",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ext.navyHeading,
                    )
                    Text(
                        text = "استخدم حسابك الواحد للوصول إلى جميع أبنائك ومدرسيهم.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Madar3DIcon(
                    imageVector = Icons.Rounded.Lock,
                    size = 62.dp,
                    tone = MadarBadgeTone.INFO,
                    contentDescription = "تسجيل دخول آمن",
                )
            }

            MadarCard {
                MadarTextField(
                    value = authState.identifier,
                    onValueChange = { onUpdateField(it, null) },
                    label = "البريد الإلكتروني",
                    placeholder = "example@domain.com",
                    leadingIcon = Icons.Rounded.Email,
                    keyboardType = KeyboardType.Email,
                    tag = "signin_identifier_input",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = authState.password,
                    onValueChange = { onUpdateField(null, it) },
                    label = "كلمة المرور",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    tag = "signin_password_input",
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MadarTextButton(
                        text = "استعادة الحساب",
                        onClick = onRecoverClick,
                        tag = "signin_recover_button",
                    )
                    MadarTextButton(
                        text = "التحقق برمز OTP",
                        onClick = onVerifyClick,
                        tag = "signin_verify_button",
                    )
                }
            }

            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تنبيه",
                    message = authState.feedbackMessage,
                )
            }

            MadarPrimaryButton(
                text = "تسجيل الدخول",
                onClick = onSubmit,
                isLoading = authState.isSubmitting,
                tag = "signin_submit_button",
            )
            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                MadarOutlinedButton(
                    text = "استعراض الواجهة في وضع المعاينة",
                    onClick = onEnterPreviewMode,
                    tag = "signin_preview_button",
                )
            }
        }
    }
}

@Composable
fun RegisterParentScreen(
    authState: AuthUiState,
    onUpdateField: (fullName: String?, email: String?, phone: String?, password: String?) -> Unit,
    onSubmit: () -> Unit,
    onVerifyClick: () -> Unit,
    onBack: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "إنشاء حساب ولي أمر", showBack = true, onBackClick = onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "تسجيل حساب أسري",
                        style = MadarEditorialText.editorialIndex,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "حساب واحد للأسرة بالكامل",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ext.navyHeading,
                    )
                    Text(
                        text = "بعد إنشاء الحساب يمكنك ربط أكثر من طالب ومتابعة كل مدرس على حدة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Madar3DIcon(
                    imageVector = Icons.Rounded.FamilyRestroom,
                    size = 62.dp,
                    tone = MadarBadgeTone.POSITIVE,
                    contentDescription = "حساب أسري",
                )
            }

            MadarCard {
                MadarTextField(
                    value = authState.fullName,
                    onValueChange = { onUpdateField(it, null, null, null) },
                    label = "الاسم الكامل",
                    leadingIcon = Icons.Rounded.Person,
                    tag = "register_name_input",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = authState.email,
                    onValueChange = { onUpdateField(null, it, null, null) },
                    label = "البريد الإلكتروني",
                    leadingIcon = Icons.Rounded.Email,
                    keyboardType = KeyboardType.Email,
                    tag = "register_email_input",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = authState.phone,
                    onValueChange = { onUpdateField(null, null, it, null) },
                    label = "رقم الجوال (اختياري)",
                    leadingIcon = Icons.Rounded.Phone,
                    keyboardType = KeyboardType.Phone,
                    tag = "register_phone_input",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = authState.password,
                    onValueChange = { onUpdateField(null, null, null, it) },
                    label = "كلمة المرور",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    tag = "register_password_input",
                )
            }

            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تنبيه",
                    message = authState.feedbackMessage,
                )
            }

            MadarPrimaryButton(
                text = "إنشاء الحساب",
                onClick = onSubmit,
                isLoading = authState.isSubmitting,
                tag = "register_submit_button",
            )
            MadarTextButton(
                text = if (authState.pendingVerificationEmail.isNotBlank()) {
                    "إدخال رمز التحقق المرسل إلى ${authState.pendingVerificationEmail}"
                } else {
                    "لدي رمز تحقق مسبقًا"
                },
                onClick = onVerifyClick,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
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
    val ext = MadarThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "استعادة الحساب", showBack = true, onBackClick = onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "إعادة تعيين الوصول لحساب ولي الأمر",
                style = MaterialTheme.typography.headlineSmall,
                color = ext.navyHeading,
            )
            Text(
                text = "سنرسل رمز تحقق إلى بريدك المسجل. بعد تأكيده يمكنك إنشاء كلمة مرور جديدة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MadarCard {
                MadarTextField(
                    value = authState.identifier,
                    onValueChange = onUpdateIdentifier,
                    label = "البريد الإلكتروني أو رقم الجوال",
                    leadingIcon = Icons.Rounded.Email,
                    tag = "recover_identifier_input",
                )
            }
            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تنبيه",
                    message = authState.feedbackMessage,
                )
            }
            MadarPrimaryButton(
                text = "إرسال رمز استعادة كلمة المرور",
                onClick = onSubmit,
                isLoading = authState.isSubmitting,
                tag = "recover_submit_button",
            )
            MadarOutlinedButton(
                text = "الانتقال لإدخال رمز التحقق",
                onClick = onGoToVerify,
            )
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
    val ext = MadarThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "التحقق من الحساب", showBack = true, onBackClick = onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "أدخل رمز التحقق",
                style = MaterialTheme.typography.headlineSmall,
                color = ext.navyHeading,
            )
            val emailToDisplay = authState.pendingVerificationEmail.ifBlank { authState.email }.ifBlank { "البريد المسجل" }
            Text(
                text = "أرسلنا رمز التحقق إلى: $emailToDisplay",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MadarCard {
                MadarTextField(
                    value = authState.otpCode,
                    onValueChange = onUpdateCode,
                    label = "رمز التحقق",
                    placeholder = "مثال: 123456",
                    leadingIcon = Icons.Rounded.Pin,
                    keyboardType = KeyboardType.Number,
                    imeAction = if (authState.requiresPasswordSetup) ImeAction.Next else ImeAction.Done,
                    tag = "verify_otp_input",
                )
                if (authState.requiresPasswordSetup) {
                    Spacer(Modifier.height(12.dp))
                    MadarTextField(
                        value = authState.password,
                        onValueChange = onUpdatePassword,
                        label = if (authState.otpVerified) "كلمة المرور الجديدة" else "أنشئ كلمة مرور جديدة",
                        placeholder = "8 أحرف على الأقل",
                        leadingIcon = Icons.Rounded.Lock,
                        isPassword = true,
                        imeAction = ImeAction.Done,
                        tag = "verify_new_password_input",
                    )
                    Text(
                        text = "سنربط كلمة المرور الجديدة بهذا الحساب بعد نجاح التحقق من البريد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تنبيه",
                    message = authState.feedbackMessage,
                )
            }
            MadarPrimaryButton(
                text = if (authState.otpVerified) "حفظ كلمة المرور" else "تأكيد الرمز",
                onClick = onSubmit,
                isLoading = authState.isSubmitting,
                tag = "verify_submit_button",
            )
            MadarTextButton(
                text = "إعادة إرسال رمز التحقق",
                onClick = onResendClick,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                enabled = !authState.isSubmitting,
                tag = "verify_resend_button",
            )
        }
    }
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
    val ext = MadarThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "بوابة الطالب", showBack = true, onBackClick = onBack)
        },
        modifier = Modifier.testTag("student_sign_in_screen"),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MadarBadge(text = "حساب الطالب المستقل", tone = MadarBadgeTone.POSITIVE, showDot = true)
                Text(
                    text = "تسجيل دخول الطالب",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ext.navyHeading,
                )
                Text(
                    text = "يتم تحديد صلاحية الطالب وملفه الدراسي من هوية الحساب الموثقة، لعرض مدرسيك وواجباتك وجدولك واختباراتك فقط دون بيانات الأسرة أو المدفوعات.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                MadarTextField(
                    value = authState.identifier,
                    onValueChange = { onUpdateField(it, null) },
                    label = "البريد الإلكتروني للطالب",
                    placeholder = "student@example.com",
                    leadingIcon = Icons.Rounded.Email,
                    keyboardType = KeyboardType.Email,
                    tag = "student_signin_identifier_input",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = authState.password,
                    onValueChange = { onUpdateField(null, it) },
                    label = "كلمة المرور",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    tag = "student_signin_password_input",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MadarTextButton(
                        text = "نسيت كلمة المرور؟",
                        onClick = onRecoverClick,
                        tag = "student_signin_recover_button",
                    )
                }
            }

            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تنبيه",
                    message = authState.feedbackMessage,
                )
            }

            MadarPrimaryButton(
                text = "دخول الطالب",
                onClick = onSubmit,
                isLoading = authState.isSubmitting,
                tag = "student_signin_submit_button",
            )
            MadarTextButton(
                text = "إنشاء حساب طالب بكود الدعوة",
                onClick = onRegisterClick,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                tag = "student_register_open_button",
            )

            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                MadarEditorialBand {
                Text(
                    text = "معاينة تجربة الطالب (أحمد المنصور)",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.navyHeading,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "تُفتح هذه المعاينة بهوية طالب موثقة مرتبطة بالطالب أحمد فقط (3 مدرسين)، دون إتاحة بيانات بقية الأبناء أو المدفوعات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                MadarSecondaryButton(
                    text = "دخول معاينة تجربة الطالب",
                    onClick = onEnterStudentPreviewMode,
                    leadingIcon = Icons.Rounded.PlayCircleOutline,
                    tag = "student_enter_preview_button",
                )
                Spacer(Modifier.height(6.dp))
                MadarTextButton(
                    text = "فتح حالة الطالب الإنتاجية (قبل ربط الخلفية)",
                    onClick = onEnterStudentEmptyProductionMode,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    tag = "student_enter_production_empty_button",
                )
                }
            }
        }
    }
}


@Composable
fun StudentRegisterScreen(
    authState: AuthUiState,
    onSubmit: (email: String, password: String, inviteCode: String) -> Unit,
    onBack: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    var email by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    // Never persist credentials in the Activity saved-state Bundle.
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { MadarTopBar(title = "إنشاء حساب الطالب", showBack = true, onBackClick = onBack) },
        modifier = Modifier.testTag("student_register_screen"),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MadarBadge(text = "ربط آمن بهوية الطالب", tone = MadarBadgeTone.POSITIVE, showDot = true)
                Text(
                    text = "حساب مستقل للطالب",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ext.navyHeading,
                )
                Text(
                    text = "أدخل كود تسجيل الطالب الذي أصدره المدرس من ملفك في مدار Teacher، أو الكود الذي أرسله ولي الأمر من حساب الأسرة. سيُربط حسابك بسجلك الدراسي مباشرة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                MadarTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it.filter { ch -> ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' }.uppercase() },
                    label = "كود تسجيل الطالب",
                    placeholder = "أدخل الكود من المدرس أو ولي الأمر",
                    leadingIcon = Icons.Rounded.Pin,
                    tag = "student_register_invite_code",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "البريد الإلكتروني للطالب",
                    placeholder = "student@example.com",
                    leadingIcon = Icons.Rounded.Email,
                    keyboardType = KeyboardType.Email,
                    tag = "student_register_email",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "كلمة المرور",
                    leadingIcon = Icons.Rounded.Lock,
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    tag = "student_register_password",
                )
                Spacer(Modifier.height(12.dp))
                MadarTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "تأكيد كلمة المرور",
                    leadingIcon = Icons.Rounded.Lock,
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    tag = "student_register_confirm_password",
                )
            }
            if (formError != null) {
                AuthFeedbackBanner(title = "راجع البيانات", message = formError!!)
            }
            if (authState.feedbackMessage != null) {
                AuthFeedbackBanner(
                    title = authState.feedbackTitle ?: "تعذر إنشاء الحساب",
                    message = authState.feedbackMessage,
                )
            }
            MadarPrimaryButton(
                text = "إنشاء الحساب وربطه بسجل الطالب",
                onClick = {
                    val cleanEmail = email.trim().lowercase()
                    formError = when {
                        inviteCode.count { it in 'A'..'Z' || it in '0'..'9' } < 8 -> "كود الدعوة غير مكتمل."
                        !cleanEmail.contains("@") -> "أدخل بريدًا إلكترونيًا صحيحًا."
                        password.length < 8 -> "كلمة المرور يجب ألا تقل عن 8 أحرف."
                        password != confirmPassword -> "كلمتا المرور غير متطابقتين."
                        else -> null
                    }
                    if (formError == null) onSubmit(cleanEmail, password, inviteCode)
                },
                isLoading = authState.isSubmitting,
                tag = "student_register_submit",
            )
            Text(
                text = "الكود صالح للاستخدام مرة واحدة فقط. عند نجاح التسجيل، ارجع إلى شاشة دخول الطالب واستخدم البريد وكلمة المرور اللذين أنشأتهما.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AuthFeedbackBanner(
    title: String,
    message: String,
) {
    Surface(
        color = MadarThemeTokens.colors.citrusContainer,
        border = BorderStroke(1.dp, MadarThemeTokens.colors.citrusBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MadarThemeTokens.colors.onCitrusContainer,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MadarThemeTokens.colors.onCitrusContainer,
            )
        }
    }
}
