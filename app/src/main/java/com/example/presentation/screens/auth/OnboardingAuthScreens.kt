package com.example.presentation.screens.auth

import com.example.BuildConfig
import com.example.core.designsystem.MadarSizes
import com.example.data.SupabaseClientProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
import com.example.core.components.MadarOtpInput
import com.example.core.components.Madar3DIcon
import com.example.core.components.MadarTopBar
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.formatGroupedCode
import com.example.core.components.madarBringIntoViewOnFocus
import com.example.core.config.MadarCodeConfig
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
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
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val heroImageHeight = (maxHeight * 0.42f).coerceIn(
                        MadarSizes.onboardingImageMinHeight,
                        MadarSizes.onboardingImageMaxHeight,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MadarSizes.maxFormWidth)
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = maxHeight)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            shape = MadarThemeTokens.shapes.asymmetricHero,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(heroImageHeight),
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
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
                // Full-width Rounded-Bottom Gradient Hero Banner
                val heroContent: @Composable () -> Unit = {
                    val heroShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(heroShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        ext.heroGradientStart,
                                        ext.heroGradientMid,
                                        ext.heroGradientEnd,
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                                modifier = Modifier.size(54.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.School,
                                        contentDescription = "شعار مدار",
                                        tint = ext.heroGoldAccent,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = "مدار للأسرة",
                                style = MaterialTheme.typography.displaySmall,
                                color = MadarPalette.EditorialPaper,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "متابعة تعليمية تجمع ولي الأمر والطالب والمدرس في مكان واحد",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MadarPalette.EditorialPaper.copy(alpha = 0.90f),
                            )
                        }
                    }
                }

                if (reduceMotion) {
                    heroContent()
                } else {
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn() + slideInVertically { -it / 8 },
                    ) {
                        heroContent()
                    }
                }

                // Role Picker Cards
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "ادخل بصفتك",
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(16.dp))

                    WelcomeRoleCard(
                        title = "ولي الأمر",
                        subtitle = "تابع أبناءك ومدرسيهم",
                        icon = Icons.Outlined.PeopleOutline,
                        badgeColor = MaterialTheme.colorScheme.primary,
                        iconTint = MaterialTheme.colorScheme.onPrimary,
                        onClick = onSignInClick,
                        tag = "welcome_sign_in",
                    )

                    Spacer(Modifier.height(14.dp))

                    WelcomeRoleCard(
                        title = "طالب",
                        subtitle = "دروسك وواجباتك ومدرسك",
                        icon = Icons.Outlined.School,
                        badgeColor = MaterialTheme.colorScheme.secondary,
                        iconTint = MaterialTheme.colorScheme.onSecondary,
                        onClick = onStudentLoginClick,
                        tag = "welcome_student_login",
                    )
                }

                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 20.dp),
                )

                // Footer Link ("جديد هنا؟ أنشئ حساب")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "جديد هنا؟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCreateParentAccountClick)
                            .padding(horizontal = 6.dp)
                            .testTag("welcome_create_account"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "أنشئ حساب",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 540.dp)
                            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    ) {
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
}

@Composable
private fun WelcomeRoleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    tag: String,
) {
    val ext = MadarThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairline),
        shadowElevation = if (ext.isDark) 0.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 84.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = badgeColor,
                modifier = Modifier.size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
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
    onEnterPreviewMode: () -> Unit,
    onBack: () -> Unit,
    onCreateAccountClick: () -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val visibleFeedback = filterSignInFeedback(authState)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("signin_screen"),
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    SignInHeroHeader(subtitle = "سجّل دخولك كولي أمر", onBack = onBack)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(24.dp))

                    SignInLabeledField(
                        value = authState.identifier,
                        onValueChange = { onUpdateField(it, null) },
                        label = "البريد الإلكتروني",
                        placeholder = "name@example.com",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        tag = "signin_identifier_input",
                    )

                    Spacer(Modifier.height(16.dp))

                    SignInLabeledField(
                        value = authState.password,
                        onValueChange = { onUpdateField(null, it) },
                        label = "كلمة المرور",
                        placeholder = "اكتب كلمة المرور",
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        onImeAction = onSubmit,
                        tag = "signin_password_input",
                    )

                    Spacer(Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onRecoverClick)
                            .padding(horizontal = 4.dp)
                            .testTag("signin_recover_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "نسيت كلمة المرور؟",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    if (visibleFeedback != null) {
                        Spacer(Modifier.height(8.dp))
                        AuthFeedbackBanner(
                            title = visibleFeedback.first,
                            message = visibleFeedback.second,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    MadarPrimaryButton(
                        text = "تسجيل الدخول",
                        onClick = onSubmit,
                        isLoading = authState.isSubmitting,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "signin_submit_button",
                    )

                    Spacer(Modifier.height(12.dp))

                    MadarOutlinedButton(
                        text = "الدخول برمز على البريد",
                        onClick = onVerifyClick,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "signin_verify_button",
                    )
                }

                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 20.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ليس لديك حساب؟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCreateAccountClick)
                            .padding(horizontal = 6.dp)
                            .testTag("signin_create_account"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "أنشئ حساب",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 540.dp)
                            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    ) {
                        MadarEditorialBand {
                            Text(
                                text = "معاينة تجربة ولي الأمر",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.navyHeading,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "استعرض جميع شاشات ولي الأمر ببيانات معاينة منفصلة عن الإنتاج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            MadarOutlinedButton(
                                text = "استعراض الواجهة في وضع المعاينة",
                                onClick = onEnterPreviewMode,
                                tag = "signin_preview_button",
                            )
                        }
                    }
                }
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
    // Always compose at full height so inputs/OTP boxes below never jump vertically when the IME opens.
    val alpha by animateFloatAsState(
        targetValue = if (visible || reduceMotion) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "auth_hero_alpha",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = if (reduceMotion) 1f else alpha },
    ) {
        content()
    }
}

@Composable
private fun SignInHeroHeader(
    subtitle: String,
    onBack: () -> Unit,
    title: String = "أهلًا بعودتك",
) {
    val ext = MadarThemeTokens.colors
    val heroShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        ext.heroGradientStart,
                        ext.heroGradientMid,
                        ext.heroGradientEnd,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MadarPalette.EditorialPaper.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MadarPalette.EditorialPaper.copy(alpha = 0.20f)),
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = "شعار مدار",
                            tint = ext.heroGoldAccent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    color = MadarPalette.EditorialPaper.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MadarPalette.EditorialPaper.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_bar_back"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = MadarPalette.EditorialPaper,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MadarPalette.EditorialPaper,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MadarPalette.EditorialPaper.copy(alpha = 0.90f),
            )
        }
    }
}

@Composable
private fun SignInLabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
    tag: String,
    isPassword: Boolean = false,
    isError: Boolean = false,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
) {
    val ext = MadarThemeTokens.colors
    val focusManager = LocalFocusManager.current
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .madarBringIntoViewOnFocus(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ext.navyHeading,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .testTag(tag),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                null
            },
            isError = isError,
            singleLine = true,
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            keyboardActions = when {
                onImeAction != null -> KeyboardActions(onAny = { onImeAction() })
                imeAction == ImeAction.Next -> KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                else -> KeyboardActions.Default
            },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.hairline,
                errorBorderColor = MaterialTheme.colorScheme.error,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun RegisterRoleTogglePill(
    isStudentSelected: Boolean,
    onSelectParent: () -> Unit,
    onSelectStudent: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RegisterRolePillItem(
                label = "ولي أمر",
                selected = !isStudentSelected,
                onClick = onSelectParent,
                tag = "register_role_parent",
                isDark = ext.isDark,
                modifier = Modifier.weight(1f),
            )
            RegisterRolePillItem(
                label = "طالب",
                selected = isStudentSelected,
                onClick = onSelectStudent,
                tag = "register_role_student",
                isDark = ext.isDark,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RegisterRolePillItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected && !isDark) 2.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun filterSignInFeedback(authState: AuthUiState): Pair<String, String>? {
    val msg = authState.feedbackMessage?.takeIf { it.isNotBlank() } ?: return null
    val title = authState.feedbackTitle?.takeIf { it.isNotBlank() } ?: "تنبيه"
    if (msg.contains("رمز التحقق") || title.contains("رمز التحقق")) return null
    return title to msg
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
    val serverNameError = serverMessage?.takeIf { nameError == null && it.contains("الاسم") }
    val serverEmailError = serverMessage?.takeIf { emailError == null && (it.contains("البريد") || it.contains("email", ignoreCase = true)) }
    val serverPasswordError = serverMessage?.takeIf { passwordError == null && (it.contains("كلمة المرور") || it.contains("password", ignoreCase = true)) }
    val unmappedServerFeedback = serverFeedback?.takeIf {
        serverNameError == null && serverEmailError == null && serverPasswordError == null
    }

    val effectiveNameError = nameError ?: serverNameError
    val effectiveEmailError = emailError ?: serverEmailError
    val effectivePasswordError = passwordError ?: serverPasswordError

    val validateAndSubmit: () -> Unit = {
        val cleanEmail = authState.email.trim()
        val nextNameErr = if (authState.fullName.isBlank()) "يرجى إدخال الاسم الكامل." else null
        val nextEmailErr = if (cleanEmail.isBlank() || !cleanEmail.contains("@")) "يرجى إدخال بريد إلكتروني صحيح." else null
        val nextPassErr = if (authState.password.length < 8) "كلمة المرور يجب ألا تقل عن 8 أحرف." else null
        nameError = nextNameErr
        emailError = nextEmailErr
        passwordError = nextPassErr
        if (nextNameErr == null && nextEmailErr == null && nextPassErr == null) {
            onSubmit()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("register_parent_screen"),
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    SignInHeroHeader(
                        title = "حساب جديد",
                        subtitle = "خطوة واحدة وتبدأ المتابعة",
                        onBack = onBack,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(20.dp))

                    RegisterRoleTogglePill(
                        isStudentSelected = false,
                        onSelectParent = {},
                        onSelectStudent = onSwitchToStudentRegister,
                    )

                    Spacer(Modifier.height(20.dp))

                    SignInLabeledField(
                        value = authState.fullName,
                        onValueChange = {
                            nameError = null
                            onUpdateField(it, null, null, null)
                        },
                        label = "الاسم الكامل",
                        placeholder = "الاسم ثلاثي",
                        leadingIcon = Icons.Outlined.Person,
                        isError = effectiveNameError != null,
                        errorText = effectiveNameError,
                        imeAction = ImeAction.Next,
                        tag = "register_name_input",
                    )

                    Spacer(Modifier.height(14.dp))

                    SignInLabeledField(
                        value = authState.email,
                        onValueChange = {
                            emailError = null
                            onUpdateField(null, it, null, null)
                        },
                        label = "البريد الإلكتروني",
                        placeholder = "name@example.com",
                        leadingIcon = Icons.Outlined.Email,
                        isError = effectiveEmailError != null,
                        errorText = effectiveEmailError,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        tag = "register_email_input",
                    )

                    Spacer(Modifier.height(14.dp))

                    SignInLabeledField(
                        value = authState.password,
                        onValueChange = {
                            passwordError = null
                            onUpdateField(null, null, null, it)
                        },
                        label = "كلمة المرور",
                        placeholder = "8 أحرف على الأقل",
                        leadingIcon = Icons.Outlined.Lock,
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
                        AuthFeedbackBanner(
                            title = unmappedServerFeedback.first,
                            message = unmappedServerFeedback.second,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    MadarPrimaryButton(
                        text = "إنشاء الحساب",
                        onClick = validateAndSubmit,
                        isLoading = authState.isSubmitting,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "register_submit_button",
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "الطالب يدخل كود التسجيل بدل الاسم",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (authState.pendingVerificationEmail.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        MadarTextButton(
                            text = "إدخال الرمز المرسل إلى ${authState.pendingVerificationEmail}",
                            onClick = onVerifyClick,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            tag = "register_open_verify_button",
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                }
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
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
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
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val emailToDisplay = authState.pendingVerificationEmail.ifBlank { authState.email }.ifBlank { "a***@gmail.com" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("verify_code_screen"),
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    SignInHeroHeader(
                        title = "رمز التحقق",
                        subtitle = "أرسلنا رمز التحقق إلى ${emailOrPhoneMasked(emailToDisplay)}",
                        onBack = onBack,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(16.dp))

                    val feedbackTitle = authState.feedbackTitle.orEmpty()
                    val isPositiveFeedback = authState.otpVerified ||
                        feedbackTitle.startsWith("تم ") ||
                        feedbackTitle.startsWith("تمت ") ||
                        feedbackTitle.startsWith("الحساب بانتظار")
                    val otpErrorMessage = authState.feedbackMessage?.takeIf { !isPositiveFeedback }
                    val otpSuccessMessage = authState.feedbackMessage?.takeIf { isPositiveFeedback }

                    MadarOtpInput(
                        otpValue = authState.otpCode,
                        onOtpChange = onUpdateCode,
                        codeLength = authState.otpLength,
                        emailOrPhone = emailToDisplay,
                        onChangeEmailClick = onBack,
                        isSubmitting = authState.isSubmitting,
                        errorMessage = otpErrorMessage,
                        successMessage = otpSuccessMessage,
                        autoSubmit = authState.otpLength != null && (!authState.requiresPasswordSetup || authState.password.length >= 8),
                        confirmEnabledOverride = if (authState.otpVerified) true else null,
                        onSubmit = onSubmit,
                        onResendClick = onResendClick,
                    )

                    if (authState.requiresPasswordSetup) {
                        Spacer(Modifier.height(16.dp))
                        MadarCard {
                            SignInLabeledField(
                                value = authState.password,
                                onValueChange = onUpdatePassword,
                                label = if (authState.otpVerified) "كلمة المرور الجديدة" else "أنشئ كلمة مرور جديدة",
                                placeholder = "8 أحرف على الأقل",
                                leadingIcon = Icons.Outlined.Lock,
                                isPassword = true,
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                onImeAction = onSubmit,
                                tag = "verify_new_password_input",
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "سنربط كلمة المرور الجديدة بهذا الحساب بعد نجاح التحقق من الرمز.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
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
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { visible = true }

    val visibleFeedback = filterSignInFeedback(authState)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("student_sign_in_screen"),
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    SignInHeroHeader(subtitle = "سجّل دخولك كطالب", onBack = onBack)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(24.dp))

                    SignInLabeledField(
                        value = authState.identifier,
                        onValueChange = { onUpdateField(it, null) },
                        label = "البريد الإلكتروني للطالب",
                        placeholder = "student@example.com",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        tag = "student_signin_identifier_input",
                    )

                    Spacer(Modifier.height(16.dp))

                    SignInLabeledField(
                        value = authState.password,
                        onValueChange = { onUpdateField(null, it) },
                        label = "كلمة المرور",
                        placeholder = "اكتب كلمة المرور",
                        leadingIcon = Icons.Outlined.Lock,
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
                            .clickable(onClick = onRecoverClick)
                            .padding(horizontal = 4.dp)
                            .testTag("student_signin_recover_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "نسيت كلمة المرور؟",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    if (visibleFeedback != null) {
                        Spacer(Modifier.height(8.dp))
                        AuthFeedbackBanner(
                            title = visibleFeedback.first,
                            message = visibleFeedback.second,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    MadarPrimaryButton(
                        text = "دخول الطالب",
                        onClick = onSubmit,
                        isLoading = authState.isSubmitting,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "student_signin_submit_button",
                    )

                    Spacer(Modifier.height(12.dp))

                    MadarOutlinedButton(
                        text = "إنشاء حساب طالب بكود الدعوة",
                        onClick = onRegisterClick,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "student_register_open_button",
                    )
                }

                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 20.dp),
                )

                if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 540.dp)
                            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    ) {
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("student_register_screen"),
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    SignInHeroHeader(
                        title = "حساب جديد",
                        subtitle = "خطوة واحدة وتبدأ المتابعة",
                        onBack = onBack,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(20.dp))

                    RegisterRoleTogglePill(
                        isStudentSelected = true,
                        onSelectParent = onSwitchToParentRegister,
                        onSelectStudent = {},
                    )

                    Spacer(Modifier.height(20.dp))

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
                    )

                    Spacer(Modifier.height(14.dp))

                    SignInLabeledField(
                        value = email,
                        onValueChange = {
                            emailError = null
                            email = it
                        },
                        label = "البريد الإلكتروني للطالب",
                        placeholder = "student@example.com",
                        leadingIcon = Icons.Outlined.Email,
                        isError = effectiveEmailError != null,
                        errorText = effectiveEmailError,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        tag = "student_register_email",
                    )

                    Spacer(Modifier.height(14.dp))

                    SignInLabeledField(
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
                        leadingIcon = Icons.Outlined.Lock,
                        isPassword = true,
                        isError = effectivePasswordError != null,
                        errorText = effectivePasswordError,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                        tag = "student_register_password",
                    )

                    Spacer(Modifier.height(14.dp))

                    SignInLabeledField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPasswordError = null
                            confirmPassword = it
                        },
                        label = "تأكيد كلمة المرور",
                        placeholder = "أعد كتابة كلمة المرور",
                        leadingIcon = Icons.Outlined.Lock,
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
                        AuthFeedbackBanner(
                            title = unmappedServerFeedback.first,
                            message = unmappedServerFeedback.second,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    MadarPrimaryButton(
                        text = "إنشاء الحساب وربطه بسجل الطالب",
                        onClick = validateAndSubmit,
                        isLoading = authState.isSubmitting,
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                        tag = "student_register_submit",
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "الكود صالح للاستخدام مرة واحدة فقط من المدرس أو ولي الأمر.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(20.dp))
                }
            }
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
