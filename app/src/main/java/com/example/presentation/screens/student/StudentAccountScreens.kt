package com.example.presentation.screens.student

import com.example.BuildConfig
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.presentation.screens.account.ChangePasswordDialog
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarConfirmDialog
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.components.StudentBarcodeCard
import com.example.core.components.PaymentReceiptCard
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.formatGroupedCode
import com.example.core.config.MadarCodeConfig
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.StudentDashboardUiState
import com.example.presentation.state.UiStateSimulation
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun StudentJoinTeacherScreen(
    uiState: StudentDashboardUiState,
    onCodeChange: (String) -> Unit,
    onEvaluateCode: (String?) -> Unit,
    onJoinTeacher: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    val context = LocalContext.current
    var scannerNotice by remember { mutableStateOf<String?>(null) }
    val result = uiState.joinCodeResult

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الانضمام إلى معلم",
                subtitle = "أضف معلمًا إلى حسابك الدراسي",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_join_teacher_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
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
                    Text("كل معلميك في حساب واحد", style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "أدخل كود الدعوة الذي أنشأه المعلم أو امسح رمز QR. سنعرض بيانات الدعوة أولًا، ولن يتم الربط إلا بعد تأكيدك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "st_join_form") {
                MadarCard {
                    Text("كود دعوة المعلم", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                    Spacer(Modifier.height(10.dp))
                    OtpInput(
                        length = uiState.joinCodeLength,
                        value = uiState.joinCodeInput,
                        onValueChange = { clean -> onCodeChange(formatGroupedCode(clean)) },
                        onComplete = {},
                        mode = OtpInputMode.ALPHANUMERIC,
                        groupSize = MadarCodeConfig.INVITE_CODE_GROUP_SIZE,
                        autoSubmit = false,
                        showConfirmButton = false,
                        showResend = false,
                        label = "أدخل كود الدعوة",
                        helperText = "اكتب الكود الموجود لدى المعلم",
                        isError = result?.validationState in setOf(
                            LinkCodeValidationState.INVALID,
                            LinkCodeValidationState.EXPIRED,
                        ),
                        errorMessage = null,
                        inputTag = "student_join_code_input",
                        boxTagPrefix = "student_join_code_box",
                        containerTag = "student_join_code_container",
                    )
                    Spacer(Modifier.height(10.dp))
                    val onScanQrClick: () -> Unit = {
                        // Create the Google Play scanner only on demand. This keeps
                        // screen composition independent from Google Play Services,
                        // including Robolectric UI tests and devices before first use.
                        GmsBarcodeScanning.getClient(
                            context,
                            GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .build(),
                        ).startScan()
                            .addOnSuccessListener { barcode ->
                                val raw = barcode.rawValue.orEmpty().trim()
                                val uri = runCatching { Uri.parse(raw) }.getOrNull()
                                val candidate = uri?.getQueryParameter("inviteCode")
                                    ?: uri?.getQueryParameter("code")
                                    ?: raw.takeUnless { it.startsWith("http://") || it.startsWith("https://") }
                                if (!candidate.isNullOrBlank() && Regex("^[A-Za-z0-9-]{8,80}$").matches(candidate)) {
                                    onCodeChange(candidate)
                                    onEvaluateCode(candidate)
                                    scannerNotice = null
                                } else {
                                    scannerNotice = "رمز QR لا يحتوي على كود دعوة مدار صالح."
                                }
                            }
                            .addOnFailureListener {
                                scannerNotice = "تعذر قراءة رمز QR. تحقق من خدمات Google Play وحاول مرة أخرى."
                            }
                    }
                    val verifyLabel = if (uiState.isEvaluatingJoinCode) "جارٍ التحقق..." else "تحقق من الكود"
                    val onVerifyClick: () -> Unit = {
                        if (!uiState.isEvaluatingJoinCode && !uiState.isJoiningTeacher) onEvaluateCode(null)
                    }
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 290.dp && fontScale >= 1.3f) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MadarPrimaryButton(
                                    text = verifyLabel,
                                    onClick = onVerifyClick,
                                    modifier = Modifier.fillMaxWidth(),
                                    tag = "student_join_verify_btn",
                                )
                                MadarOutlinedButton(
                                    text = "مسح QR",
                                    onClick = onScanQrClick,
                                    leadingIcon = Icons.Rounded.QrCodeScanner,
                                    modifier = Modifier.fillMaxWidth(),
                                    tag = "student_join_qr_btn",
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MadarPrimaryButton(
                                    text = verifyLabel,
                                    onClick = onVerifyClick,
                                    modifier = Modifier.weight(1f),
                                    tag = "student_join_verify_btn",
                                )
                                MadarOutlinedButton(
                                    text = "مسح QR",
                                    onClick = onScanQrClick,
                                    leadingIcon = Icons.Rounded.QrCodeScanner,
                                    modifier = Modifier.weight(0.75f),
                                    tag = "student_join_qr_btn",
                                )
                            }
                        }
                    }
                    if (uiState.isEvaluatingJoinCode) {
                        Spacer(Modifier.height(12.dp))
                        Text("يتم التحقق من الدعوة مع الخادم...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    result?.let { checked ->
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(12.dp))
                        val (label, tone) = when (checked.validationState) {
                            LinkCodeValidationState.VALID -> "دعوة صالحة" to MadarBadgeTone.POSITIVE
                            LinkCodeValidationState.LINK_SUCCESS -> "تم الانضمام" to MadarBadgeTone.POSITIVE
                            LinkCodeValidationState.ALREADY_LINKED -> "مرتبط بالفعل" to MadarBadgeTone.INFO
                            LinkCodeValidationState.EXPIRED -> "دعوة منتهية" to MadarBadgeTone.WARNING
                            LinkCodeValidationState.NEEDS_APPROVAL -> "تحتاج مراجعة" to MadarBadgeTone.WARNING
                            LinkCodeValidationState.INVALID, LinkCodeValidationState.IDLE -> "تعذر قبول الكود" to MadarBadgeTone.DANGER
                        }
                        MadarBadge(text = label, tone = tone, showDot = true)
                        Spacer(Modifier.height(8.dp))
                        if (!checked.teacherName.isNullOrBlank()) {
                            Text("المعلم: ${checked.teacherName}", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                            Text(checked.subjectName.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(checked.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (checked.validationState == LinkCodeValidationState.VALID) {
                            Spacer(Modifier.height(12.dp))
                            MadarPrimaryButton(
                                text = if (uiState.isJoiningTeacher) "جارٍ الانضمام..." else "انضم إلى هذا المعلم",
                                onClick = { if (!uiState.isJoiningTeacher) onJoinTeacher() },
                                modifier = Modifier.fillMaxWidth(),
                                tag = "student_join_confirm_btn",
                            )
                        }
                    }
                }
            }
        }
    }
    scannerNotice?.let { message ->
        MadarInfoDialog(
            title = "قارئ رمز QR",
            message = message,
            onDismiss = { scannerNotice = null },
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
    onDeleteAccount: (onResult: (String?) -> Unit) -> Unit,
    onChangePassword: (String, String, (String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    val barcodeTeachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
        .filter { !it.studentCode.isNullOrBlank() }
    val paymentReceipts = (uiState.paymentReceipts as? ScreenUiState.Success)?.data.orEmpty()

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
                    if (profile != null && (profile.studentCode.isNotBlank() || profile.email.isNotBlank())) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = listOfNotNull(
                                profile.studentCode.takeIf { it.isNotBlank() }?.let { "الرمز: $it" },
                                profile.email.takeIf { it.isNotBlank() }?.let { "البريد: $it" },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (barcodeTeachers.isNotEmpty()) {
                item(key = "st_acc_barcodes_hdr") {
                    MadarSectionHeader(
                        title = "أكواد الحضور الخاصة بك",
                        subtitle = "لكل مدرس رمز مستقل؛ اعرض الرمز الخاص به عند تسجيل الحضور.",
                        showRule = true,
                    )
                }
                items(barcodeTeachers, key = { "student_qr_${it.id}" }) { teacher ->
                    StudentBarcodeCard(
                        studentName = profile?.fullName ?: sessionState.verifiedSession?.fullName ?: "الطالب",
                        teacherName = teacher.teacherName,
                        subjectName = teacher.subjectName,
                        studentCode = teacher.studentCode.orEmpty(),
                    )
                }
            }

            if (paymentReceipts.isNotEmpty()) {
                item(key = "st_acc_receipts_hdr") {
                    MadarSectionHeader(
                        title = "إيصالات الدفع",
                        subtitle = "إيصالات الدفعات المسجلة لك لدى معلميك.",
                        showRule = true,
                    )
                }
                items(paymentReceipts, key = { "student_receipt_${it.transactionId}" }) { receipt ->
                    PaymentReceiptCard(receipt = receipt)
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
                        icon = Icons.Rounded.PrivacyTip,
                        title = "تغيير كلمة المرور",
                        subtitle = "تحديث كلمة مرور حساب الطالب",
                        onClick = { showChangePasswordDialog = true },
                        tag = "student_settings_change_password",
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
                        title = "سياسة الخصوصية",
                        subtitle = "معلومات البيانات والحقوق وطرق التواصل",
                        onClick = { runCatching { uriHandler.openUri("https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/madar-family-privacy") } },
                        tag = "student_settings_privacy_policy",
                    )
                    StudentSettingsTile(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "حذف الحساب وبياناته",
                        subtitle = "طلب حذف مستقل للحساب والبيانات الخاصة",
                        onClick = { confirmDeleteAccount = true },
                        tag = "student_settings_delete_account",
                        isDanger = true,
                    )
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


    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onSubmit = onChangePassword,
        )
    }

    if (confirmDeleteAccount) {
        MadarConfirmDialog(
            title = "حذف حساب الطالب وبياناته نهائيًا",
            message = "سيتم حذف حساب الطالب وبياناته الخاصة وملفاته، مع الاحتفاظ فقط بالسجلات التعليمية التي تخص مدرسًا أو ولي أمر آخر بعد فصلها عن الحساب. لا يمكن التراجع عن هذا الإجراء.",
            confirmLabel = "تأكيد الحذف النهائي",
            onConfirm = {
                confirmDeleteAccount = false
                onDeleteAccount { error ->
                    if (error == null) onSignOut()
                    else infoDialog = "تعذر حذف الحساب" to error
                }
            },
            onDismiss = { confirmDeleteAccount = false },
        )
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
