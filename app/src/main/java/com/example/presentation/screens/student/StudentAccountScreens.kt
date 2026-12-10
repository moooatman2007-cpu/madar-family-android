package com.example.presentation.screens.student

import com.example.BuildConfig
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarConfirmDialog
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTextField
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.StudentDashboardUiState
import com.example.presentation.state.UiStateSimulation

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentJoinTeacherScreen(
    uiState: StudentDashboardUiState,
    onCodeChange: (String) -> Unit,
    onEvaluateCode: (String?) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    var showQrNotice by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الانضمام إلى معلم",
                subtitle = "نفس حسابك الدراسي لجميع معلميك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_join_teacher_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "st_join_info") {
                MadarEditorialBand(
                    containerColor = ext.mintContainer,
                    shape = MadarThemeTokens.shapes.asymmetricHero,
                ) {
                    MadarBadge(text = "حساب طالب موحد", tone = MadarBadgeTone.POSITIVE, showDot = true)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "انضم لجميع معلميك من حساب واحد",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "لا تحتاج إلى إنشاء حساب جديد عند الانضمام لمعلم أو مادة جديدة؛ أدخل كود الدعوة المقدم من المعلم ليظهر في قائمة مدرسيك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "st_join_form") {
                MadarCard {
                    Text(
                        text = "إدخال كود دعوة المعلم",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(10.dp))
                    MadarTextField(
                        value = uiState.joinCodeInput,
                        onValueChange = onCodeChange,
                        label = "كود الدعوة",
                        placeholder = "مثال: MADAR-VALID",
                        tag = "student_join_code_input",
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MadarPrimaryButton(
                            text = "تحقق من الكود",
                            onClick = { onEvaluateCode(null) },
                            modifier = Modifier.weight(1f),
                            tag = "student_join_verify_btn",
                        )
                        MadarOutlinedButton(
                            text = "مسح QR",
                            onClick = { showQrNotice = true },
                            leadingIcon = Icons.Rounded.QrCodeScanner,
                            modifier = Modifier.weight(0.75f),
                            tag = "student_join_qr_btn",
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "MADAR-VALID" to "كود صالح",
                            "MADAR-INVALID" to "غير صالح",
                            "MADAR-EXPIRED" to "منتهي",
                            "MADAR-LINKED" to "منضم مسبقًا",
                            "MADAR-APPROVAL" to "ينتظر الموافقة",
                        ).forEach { (code, label) ->
                            AssistChip(
                                onClick = { onEvaluateCode(code) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    uiState.joinCodeResult?.let { result ->
                        Spacer(Modifier.height(12.dp))
                        val tone = when (result.validationState) {
                            LinkCodeValidationState.VALID, LinkCodeValidationState.LINK_SUCCESS -> MadarBadgeTone.POSITIVE
                            LinkCodeValidationState.ALREADY_LINKED, LinkCodeValidationState.NEEDS_APPROVAL -> MadarBadgeTone.INFO
                            LinkCodeValidationState.EXPIRED -> MadarBadgeTone.WARNING
                            LinkCodeValidationState.INVALID, LinkCodeValidationState.IDLE -> MadarBadgeTone.DANGER
                        }
                        MadarBadge(text = result.validationState.name, tone = tone, showDot = true)
                        Spacer(Modifier.height(6.dp))
                        if (result.teacherName != null) {
                            Text(
                                text = "المعلم: ${result.teacherName} (${result.subjectName ?: ""})",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.navyHeading,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(result.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showQrNotice) {
        MadarInfoDialog(
            title = "مسح رمز QR",
            message = "واجهة مسح QR للانضمام لحصة المعلم جاهزة للربط مع وحدة الكاميرا عند تفعيل الخادم.",
            onDismiss = { showQrNotice = false },
        )
    }
}

/**
 * Student-only Account & Settings screen.
 * Intentionally excludes Parent-only features (Payments, Family Relations, Child Switching)
 * and has NO client-side role switcher to prevent privilege escalation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentAccountSettingsScreen(
    sessionState: ParentSessionUiState,
    uiState: StudentDashboardUiState,
    onTogglePreviewMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleRtl: (Boolean) -> Unit,
    onSelectSimulation: (UiStateSimulation) -> Unit,
    onOpenJoinTeacher: () -> Unit,
    onOpenMessaging: () -> Unit,
    onOpenNotificationsSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.testTag("student_account_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "حسابي والإعدادات")
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("student_account_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "st_acc_profile") {
                MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        MadarAvatar(
                            name = profile?.fullName ?: sessionState.verifiedSession?.fullName ?: "طالب مدار",
                            accentIndex = profile?.avatarColorIndex ?: 1,
                            size = 58.dp,
                            showOnlineIndicator = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ملف الطالب الموثق",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile?.fullName ?: sessionState.verifiedSession?.fullName ?: "حساب الطالب",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = profile?.let { "${it.gradeLevel} • ${it.schoolName}" }
                                    ?: "هوية طالب موثقة (${sessionState.verifiedStudentId ?: ""})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            MadarBadge(
                                text = if (sessionState.isPreviewMode) "معاينة طالب موثق" else "طالب • الوضع الإنتاجي",
                                tone = MadarBadgeTone.POSITIVE,
                                showDot = true,
                            )
                        }
                    }
                    if (profile != null) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "الرمز الطلابي: ${profile.studentCode} • البريد: ${profile.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (BuildConfig.DEBUG) item(key = "st_acc_preview_toggle") {
                MadarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("بيانات معاينة الطالب", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                            Text(
                                text = "تبديل مصدر العرض لنفس هوية الطالب الحالية فقط",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = sessionState.isPreviewMode,
                            onCheckedChange = onTogglePreviewMode,
                            modifier = Modifier.testTag("student_switch_preview"),
                        )
                    }
                }
            }

            item(key = "st_acc_services_hdr") {
                MadarSectionHeader(title = "الخدمات المتاحة للطالب", showRule = true)
            }

            item(key = "st_acc_services") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudentSettingsTile(
                        icon = Icons.Rounded.AddLink,
                        title = "الانضمام إلى معلم بكود",
                        subtitle = "ربط معلم جديد بحسابك الدراسي الموحد",
                        onClick = onOpenJoinTeacher,
                        tag = "student_settings_join_teacher",
                    )
                    StudentSettingsTile(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "التواصل مع معلميك",
                        subtitle = "قنوات المعلمين المرتبطين بك فقط",
                        onClick = onOpenMessaging,
                        tag = "student_settings_messaging",
                    )
                    StudentSettingsTile(
                        icon = Icons.Rounded.Notifications,
                        title = "إعدادات إشعاراتي",
                        subtitle = "تخصيص التنبيهات لكل معلم ونوع إشعار",
                        onClick = onOpenNotificationsSettings,
                        tag = "student_settings_notifications",
                    )
                }
            }

            item(key = "st_acc_appearance_hdr") {
                MadarSectionHeader(title = "المظهر واللغة", showRule = true)
            }

            item(key = "st_acc_appearance") {
                MadarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text("المظهر الداكن (Graphite)", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text("واجهة داكنة مريحة للمذاكرة الليلية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sessionState.isDarkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            modifier = Modifier.testTag("student_switch_dark_theme"),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("اتجاه العربية (RTL)", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text("تبديل اتجاه العرض من اليمين لليسار", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sessionState.isRtl,
                            onCheckedChange = onToggleRtl,
                            modifier = Modifier.testTag("student_switch_rtl"),
                        )
                    }
                }
            }

            if (BuildConfig.DEBUG) item(key = "st_acc_sim_hdr") {
                MadarSectionHeader(
                    title = "مختبر حالات الواجهة (UI States)",
                    subtitle = "اختبر Loading / Empty / Error / NoInternet / PartialData",
                    showRule = true,
                )
            }

            if (BuildConfig.DEBUG) item(key = "st_acc_sim_chips") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UiStateSimulation.entries.forEach { sim ->
                        AssistChip(
                            onClick = { onSelectSimulation(sim) },
                            label = {
                                Text(
                                    text = if (sessionState.stateSimulation == sim) "✓ ${sim.labelAr}" else sim.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }

            item(key = "st_acc_footer") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudentSettingsTile(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "نطاق صلاحية الطالب والخصوصية",
                        subtitle = "يعرض بياناتك ومدرسيك فقط",
                        onClick = {
                            infoDialog = "الخصوصية ونطاق الطالب" to "تُحدد صلاحية حساب الطالب من الهوية الموثقة عند تسجيل الدخول، ولا يعرض أي بيانات لطلاب آخرين أو أي سجلات مدفوعات عائلية."
                        },
                    )
                    StudentSettingsTile(
                        icon = Icons.Rounded.HelpOutline,
                        title = "المساعدة",
                        subtitle = "دليل بوابة الطالب",
                        onClick = {
                            infoDialog = "مساعدة الطالب" to "تابع حضورك وواجباتك واختباراتك وجدولك من القائمة الرئيسية، واستخدم كود المعلم للانضمام لمواد إضافية بنفس الحساب."
                        },
                    )
                    StudentSettingsTile(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "تسجيل الخروج",
                        subtitle = "إنهاء جلسة الطالب والعودة لشاشة الترحيب",
                        onClick = { confirmSignOut = true },
                        tag = "student_settings_sign_out",
                        isDanger = true,
                    )
                }
            }
        }
    }

    infoDialog?.let { (title, msg) ->
        MadarInfoDialog(title = title, message = msg, onDismiss = { infoDialog = null })
    }

    if (confirmSignOut) {
        MadarConfirmDialog(
            title = "تسجيل الخروج",
            message = "هل تريد تسجيل الخروج من حساب الطالب والعودة لشاشة الترحيب؟",
            confirmLabel = "خروج",
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false },
        )
    }
}

@Composable
private fun StudentSettingsTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
    isDanger: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val iconBg = if (isDanger) ext.coralContainer else ext.mintContainer
    val iconFg = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    MadarCard(
        onClick = onClick,
        modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = iconFg, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDanger) MaterialTheme.colorScheme.error else ext.navyHeading,
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
