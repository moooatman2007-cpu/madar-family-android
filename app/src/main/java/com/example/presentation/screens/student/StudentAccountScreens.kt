package com.example.presentation.screens.student

import com.example.BuildConfig
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val uriHandler = LocalUriHandler.current
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    val studentName = profile?.fullName ?: sessionState.verifiedSession?.fullName ?: "طالب مدار"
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
        topBar = { MadarTopBar(title = "حسابي", subtitle = "ملفك الشخصي وإعداداتك في مكان واحد") },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("student_account_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "st_acc_identity") {
                StudentAccountIdentityPanel(
                    fullName = studentName,
                    gradeLabel = profile?.gradeLevel ?: "ملف الطالب",
                    schoolLabel = profile?.schoolName.orEmpty(),
                    email = profile?.email.orEmpty(),
                    studentCode = profile?.studentCode.orEmpty(),
                    isPreviewMode = sessionState.isPreviewMode,
                    teachersCount = profile?.teachersCount,
                    pendingHomeworkCount = profile?.pendingHomeworkCount,
                    upcomingExamsCount = profile?.upcomingExamsCount,
                )
            }

            if (barcodeTeachers.isNotEmpty()) {
                item(key = "st_acc_barcodes_header") {
                    StudentAccountSectionTitle("01", "أكواد الحضور", "اختر كود المدرس الذي تريد تسجيل حضورك معه.")
                }
                items(barcodeTeachers, key = { "student_attendance_code_${it.id}" }) { teacher ->
                    StudentBarcodeCard(
                        studentName = studentName,
                        teacherName = teacher.teacherName,
                        subjectName = teacher.subjectName,
                        studentCode = teacher.studentCode.orEmpty(),
                    )
                }
            }

            if (paymentReceipts.isNotEmpty()) {
                item(key = "st_acc_receipts_header") {
                    StudentAccountSectionTitle("02", "إيصالاتك", "الدفعات المسجلة لك لدى معلميك.")
                }
                items(paymentReceipts, key = { "student_receipt_${it.transactionId}" }) { receipt ->
                    PaymentReceiptCard(receipt = receipt)
                }
            }

            item(key = "st_acc_connections_header") {
                StudentAccountSectionTitle("03", "الحساب والتواصل", "إدارة ارتباطك بمدرسيك وطريقة وصول التحديثات.")
            }
            item(key = "st_acc_connections_group") {
                MadarCard(
                    modifier = Modifier.testTag("student_account_connections_group"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    StudentAccountActionRow(
                        icon = Icons.Rounded.AddLink,
                        title = "الانضمام إلى مدرس",
                        subtitle = "أضف مدرسًا جديدًا إلى حسابك الدراسي",
                        onClick = onOpenJoinTeacher,
                        tag = "student_settings_join_teacher",
                    )
                    StudentAccountDivider()
                    StudentAccountActionRow(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "محادثات المدرسين",
                        subtitle = "افتح قنوات التواصل المرتبطة بحسابك",
                        onClick = onOpenMessaging,
                        tag = "student_settings_messaging",
                    )
                    StudentAccountDivider()
                    StudentAccountActionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "إشعاراتي",
                        subtitle = "تحكم في تنبيهات كل مدرس ونوع إشعار",
                        onClick = onOpenNotificationsSettings,
                        tag = "student_settings_notifications",
                    )
                }
            }

            item(key = "st_acc_preferences_header") {
                StudentAccountSectionTitle("04", "تفضيلات العرض", "خصص شكل التطبيق وطريقة عرض اللغة.")
            }
            item(key = "st_acc_preferences_group") {
                MadarCard(
                    modifier = Modifier.testTag("student_account_preferences_group"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    StudentAccountPreferenceRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "الوضع الداكن",
                        subtitle = "مظهر مريح للاستخدام في الإضاءة المنخفضة",
                        checked = sessionState.isDarkTheme,
                        onCheckedChange = onToggleDarkTheme,
                        tag = "student_switch_dark_theme",
                    )
                    StudentAccountDivider()
                    StudentAccountPreferenceRow(
                        icon = Icons.Rounded.Language,
                        title = "اللغة العربية واتجاه RTL",
                        subtitle = "عرض القوائم من اليمين إلى اليسار",
                        checked = sessionState.isRtl,
                        onCheckedChange = onToggleRtl,
                        tag = "student_switch_rtl",
                    )
                }
            }

            item(key = "st_acc_security_header") {
                StudentAccountSectionTitle("05", "الأمان والخصوصية", "إعدادات حماية حسابك وبياناتك.")
            }
            item(key = "st_acc_security_group") {
                MadarCard(
                    modifier = Modifier.testTag("student_account_security_group"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    StudentAccountActionRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "تغيير كلمة المرور",
                        subtitle = "حدّث كلمة مرور حساب الطالب",
                        onClick = { showChangePasswordDialog = true },
                        tag = "student_settings_change_password",
                    )
                    StudentAccountDivider()
                    StudentAccountActionRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "سياسة الخصوصية",
                        subtitle = "اعرف كيف تُستخدم بياناتك وتُحمى",
                        onClick = {
                            runCatching { uriHandler.openUri("https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/madar-family-privacy") }
                        },
                        tag = "student_settings_privacy_policy",
                    )
                    StudentAccountDivider()
                    StudentAccountActionRow(
                        icon = Icons.Rounded.HelpOutline,
                        title = "حدود صلاحيات الطالب",
                        subtitle = "تظهر لك بياناتك ومدرسوك فقط",
                        onClick = {
                            infoDialog = "الخصوصية ونطاق الطالب" to
                                "تُحدد صلاحية حساب الطالب من الهوية الموثقة عند تسجيل الدخول، ولا يعرض أي بيانات لطلاب آخرين أو أي سجلات مدفوعات عائلية."
                        },
                    )
                    StudentAccountDivider()
                    StudentAccountActionRow(
                        icon = Icons.Rounded.HelpOutline,
                        title = "المساعدة والدليل",
                        subtitle = "تعرف على أقسام بوابة الطالب",
                        onClick = {
                            infoDialog = "مساعدة الطالب" to
                                "تابع حضورك وواجباتك واختباراتك وجدولك من قائمة دراستي، واستخدم كود الدعوة للانضمام إلى مدرسين إضافيين بنفس الحساب."
                        },
                    )
                }
            }

            if (BuildConfig.DEBUG) {
                item(key = "st_acc_developer_header") {
                    StudentAccountSectionTitle("DEV", "أدوات المعاينة", "تظهر في نسخ التطوير فقط.")
                }
                item(key = "st_acc_developer_group") {
                    MadarCard(
                        modifier = Modifier.testTag("student_account_developer_group"),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("وضع المعاينة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "تبديل مصدر العرض لنفس هوية الطالب الحالية فقط",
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
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("حالات الواجهة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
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
                }
            }

            item(key = "st_acc_signout") {
                MadarCard(
                    modifier = Modifier.fillMaxWidth().testTag("student_account_session_group"),
                    shape = RoundedCornerShape(22.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.62f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(onClick = { confirmSignOut = true })
                            .testTag("student_settings_sign_out"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "تسجيل الخروج",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                "إنهاء جلسة الطالب والعودة لشاشة الترحيب",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "خروج",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            item(key = "st_acc_delete_account") {
                StudentAccountActionRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "حذف الحساب وبياناته",
                    subtitle = "طلب حذف الحساب وبياناته الخاصة نهائيًا",
                    onClick = { confirmDeleteAccount = true },
                    tag = "student_settings_delete_account",
                    isDanger = true,
                    asStandaloneCard = true,
                )
            }
        }
    }

    infoDialog?.let { (title, msg) ->
        MadarInfoDialog(title = title, message = msg, onDismiss = { infoDialog = null })
    }
    if (showChangePasswordDialog) {
        ChangePasswordDialog(onDismiss = { showChangePasswordDialog = false }, onSubmit = onChangePassword)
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
private fun StudentAccountIdentityPanel(
    fullName: String,
    gradeLabel: String,
    schoolLabel: String,
    email: String,
    studentCode: String,
    isPreviewMode: Boolean,
    teachersCount: Int?,
    pendingHomeworkCount: Int?,
    upcomingExamsCount: Int?,
) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF132A49), Color(0xFF1B456A), Color(0xFF2F6173)),
                ),
            )
            .testTag("student_account_identity_panel"),
    ) {
        Box(
            modifier = Modifier.align(Alignment.TopStart).offset(x = (-52).dp, y = (-58).dp)
                .size(166.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.055f)),
        ) {}
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                MadarAvatar(name = fullName, accentIndex = 1, size = 62.dp, showOnlineIndicator = false)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ملف الطالب", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF0D18F), fontWeight = FontWeight.SemiBold)
                    Text(
                        fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(gradeLabel, schoolLabel.takeIf { it.isNotBlank() }).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = Color.White.copy(alpha = 0.13f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        if (isPreviewMode) "وضع المعاينة" else "حساب طالب موثق",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (email.isNotBlank()) {
                    Text(
                        email,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.76f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (teachersCount != null && pendingHomeworkCount != null && upcomingExamsCount != null) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.17f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudentAccountMetric(teachersCount.toString(), "مدرسون", Modifier.weight(1f))
                    StudentAccountMetric(pendingHomeworkCount.toString(), "واجبات", Modifier.weight(1f))
                    StudentAccountMetric(upcomingExamsCount.toString(), "اختبارات", Modifier.weight(1f))
                }
            }
            if (studentCode.isNotBlank()) {
                Text("كود الطالب  •  $studentCode", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.86f))
            }
        }
    }
}

@Composable
private fun StudentAccountMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Color.White.copy(alpha = 0.10f), shape = RoundedCornerShape(15.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        }
    }
}

@Composable
private fun StudentAccountSectionTitle(index: String, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
            Text(
                index,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StudentAccountDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 54.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    )
}

@Composable
private fun StudentAccountActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
    isDanger: Boolean = false,
    asStandaloneCard: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val iconBg = if (isDanger) ext.coralContainer else ext.mintContainer
    val iconFg = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 2.dp, vertical = 10.dp)
                .let { if (tag != null) it.testTag(tag) else it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp),
            )
        }
    }
    if (asStandaloneCard) {
        MadarCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            containerColor = if (isDanger) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.52f) else MaterialTheme.colorScheme.surface,
        ) { rowContent() }
    } else {
        rowContent()
    }
}

@Composable
private fun StudentAccountPreferenceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
    }
}
