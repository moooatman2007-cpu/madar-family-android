package com.example.presentation.screens.student

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarConfirmDialog
import com.example.core.components.MadarInfoDialog
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.PaymentReceiptCard
import com.example.core.components.StudentBarcodeCard
import com.example.core.components.formatGroupedCode
import com.example.core.config.MadarCodeConfig
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.account.ChangePasswordDialog
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.screens.student.cosmic.cosmicInviteOtpColors
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.StudentDashboardUiState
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
    val context = LocalContext.current
    var scannerNotice by remember { mutableStateOf<String?>(null) }
    val result = uiState.joinCodeResult

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .testTag("student_join_teacher_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding(),
            ) {
                CosmicTopBar(
                    title = "الانضمام إلى معلم",
                    subtitle = "أضف معلمًا إلى حسابك",
                    showBack = true,
                    onBackClick = onBack,
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 112.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "st_join_info") {
                        CosmicCard(
                            borderColor = CosmicPalette.Border,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "• حساب طالب موحد",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = CosmicPalette.Lime,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "كل معلميك في حساب واحد",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = CosmicPalette.TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "أدخل كود الدعوة أو امسح رمز QR. نعرض بيانات الدعوة أولًا، ولا يتم الربط إلا بعد تأكيدك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicPalette.TextSecondary,
                            )
                        }
                    }

                    item(key = "st_join_form") {
                        CosmicCard(
                            borderColor = CosmicPalette.Border,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "كود دعوة المعلم",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CosmicPalette.TextPrimary,
                            )
                            Spacer(Modifier.height(12.dp))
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
                                helperText = "اكتب الكود الموجود لدى المعلم",
                                isError = result?.validationState in setOf(
                                    LinkCodeValidationState.INVALID,
                                    LinkCodeValidationState.EXPIRED,
                                ),
                                errorMessage = null,
                                inputTag = "student_join_code_input",
                                boxTagPrefix = "student_join_code_box",
                                containerTag = "student_join_code_container",
                                visualColors = cosmicInviteOtpColors(),
                            )
                            Spacer(Modifier.height(14.dp))
                            val onScanQrClick: () -> Unit = {
                                // Create the Google Play scanner only on demand so composition stays independent of GMS.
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
                                        CosmicPillButton(
                                            text = verifyLabel,
                                            onClick = onVerifyClick,
                                            isPrimary = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            testTag = "student_join_verify_btn",
                                        )
                                        CosmicPillButton(
                                            text = "مسح QR",
                                            onClick = onScanQrClick,
                                            isPrimary = false,
                                            modifier = Modifier.fillMaxWidth(),
                                            testTag = "student_join_qr_btn",
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CosmicPillButton(
                                            text = verifyLabel,
                                            onClick = onVerifyClick,
                                            isPrimary = true,
                                            modifier = Modifier.weight(1f),
                                            testTag = "student_join_verify_btn",
                                        )
                                        CosmicPillButton(
                                            text = "مسح QR",
                                            onClick = onScanQrClick,
                                            isPrimary = false,
                                            modifier = Modifier.weight(0.85f),
                                            testTag = "student_join_qr_btn",
                                        )
                                    }
                                }
                            }
                            if (uiState.isEvaluatingJoinCode) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "يتم التحقق من الدعوة مع الخادم...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.Cyan,
                                )
                            }
                            result?.let { checked ->
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = CosmicPalette.BorderSubtle)
                                Spacer(Modifier.height(12.dp))
                                val (label, accent) = when (checked.validationState) {
                                    LinkCodeValidationState.VALID -> "دعوة صالحة" to CosmicPalette.Lime
                                    LinkCodeValidationState.LINK_SUCCESS -> "تم الانضمام" to CosmicPalette.Lime
                                    LinkCodeValidationState.ALREADY_LINKED -> "مرتبط بالفعل" to CosmicPalette.Cyan
                                    LinkCodeValidationState.EXPIRED -> "دعوة منتهية" to CosmicPalette.Gold
                                    LinkCodeValidationState.NEEDS_APPROVAL -> "تحتاج مراجعة" to CosmicPalette.Gold
                                    LinkCodeValidationState.INVALID, LinkCodeValidationState.IDLE -> "تعذر قبول الكود" to CosmicPalette.Pink
                                }
                                CosmicBadge(text = label, accentColor = accent)
                                Spacer(Modifier.height(8.dp))
                                if (!checked.teacherName.isNullOrBlank()) {
                                    Text(
                                        text = "المعلم: ${checked.teacherName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        text = checked.subjectName.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.Cyan,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                Text(
                                    text = checked.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.TextSecondary,
                                )
                                if (checked.validationState == LinkCodeValidationState.VALID) {
                                    Spacer(Modifier.height(12.dp))
                                    CosmicPillButton(
                                        text = if (uiState.isJoiningTeacher) "جارٍ الانضمام..." else "انضم إلى هذا المعلم",
                                        onClick = { if (!uiState.isJoiningTeacher) onJoinTeacher() },
                                        isPrimary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "student_join_confirm_btn",
                                    )
                                }
                            }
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
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleRtl: (Boolean) -> Unit,
    onOpenJoinTeacher: () -> Unit,
    onOpenMessaging: () -> Unit,
    onOpenNotificationsSettings: () -> Unit,
    onDeleteAccount: (onResult: (String?) -> Unit) -> Unit,
    onChangePassword: (String, String, (String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPayments: () -> Unit = {},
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
    var selectedStudentReceipt by remember { mutableStateOf<com.example.domain.model.PaymentReceipt?>(null) }
    val paymentReceipts = (uiState.paymentReceipts as? ScreenUiState.Success)?.data.orEmpty()

    StudentCosmicTheme {
        CosmicBackground(
            modifier = modifier
                .fillMaxSize()
                .testTag("student_account_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "حسابي",
                    subtitle = "ملفك الشخصي وإعداداتك",
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("student_account_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 116.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "st_acc_identity") {
                        CosmicAccountIdentityPanel(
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

                    item(key = "st_acc_payments_shortcut") {
                        CosmicCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_account_payments_btn"),
                            borderColor = CosmicPalette.Gold,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            onClick = onOpenPayments,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "المدفوعات",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        text = "سجل الشهور والمدرسين وإيصالات السداد",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = CosmicPalette.Gold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (barcodeTeachers.isNotEmpty()) {
                        item(key = "st_acc_barcodes_header") {
                            CosmicAccountSectionTitle("أكواد الحضور")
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
                            CosmicAccountSectionTitle("إيصالاتك")
                        }
                        items(paymentReceipts, key = { "student_receipt_${it.transactionId}" }) { receipt ->
                            PaymentReceiptCard(
                                receipt = receipt,
                                pdfContext = null,
                                onClick = { selectedStudentReceipt = receipt },
                            )
                        }
                    }

                    item(key = "st_acc_connections_header") {
                        CosmicAccountSectionTitle("الحساب والتواصل")
                    }
                    item(key = "st_acc_connections_group") {
                        CosmicCard(
                            modifier = Modifier.testTag("student_account_connections_group"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            CosmicAccountActionRow(
                                title = "الانضمام إلى مدرس",
                                subtitle = "أضف مدرسًا جديدًا",
                                onClick = onOpenJoinTeacher,
                                tag = "student_settings_join_teacher",
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountActionRow(
                                title = "محادثات المدرسين",
                                subtitle = "قنوات التواصل",
                                onClick = onOpenMessaging,
                                tag = "student_settings_messaging",
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountActionRow(
                                title = "إشعاراتي",
                                subtitle = "تنبيهات كل مدرس ونوع",
                                onClick = onOpenNotificationsSettings,
                                tag = "student_settings_notifications",
                            )
                        }
                    }

                    item(key = "st_acc_preferences_header") {
                        CosmicAccountSectionTitle("تفضيلات العرض")
                    }
                    item(key = "st_acc_preferences_group") {
                        CosmicCard(
                            modifier = Modifier.testTag("student_account_preferences_group"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            CosmicAccountPreferenceRow(
                                title = "الوضع الداكن",
                                checked = sessionState.isDarkTheme,
                                onCheckedChange = onToggleDarkTheme,
                                tag = "student_switch_dark_theme",
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountPreferenceRow(
                                title = "اللغة العربية واتجاه RTL",
                                checked = sessionState.isRtl,
                                onCheckedChange = onToggleRtl,
                                tag = "student_switch_rtl",
                            )
                        }
                    }

                    item(key = "st_acc_security_header") {
                        CosmicAccountSectionTitle("الأمان والخصوصية")
                    }
                    item(key = "st_acc_security_group") {
                        CosmicCard(
                            modifier = Modifier.testTag("student_account_security_group"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            CosmicAccountActionRow(
                                title = "تغيير كلمة المرور",
                                subtitle = "حدّث كلمة مرور الحساب",
                                onClick = { showChangePasswordDialog = true },
                                tag = "student_settings_change_password",
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountActionRow(
                                title = "سياسة الخصوصية",
                                subtitle = "كيف تُستخدم بياناتك",
                                onClick = {
                                    runCatching { uriHandler.openUri("https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/madar-family-privacy") }
                                },
                                tag = "student_settings_privacy_policy",
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountActionRow(
                                title = "حدود صلاحيات الطالب",
                                subtitle = "تظهر لك بياناتك ومدرسوك فقط",
                                onClick = {
                                    infoDialog = "الخصوصية ونطاق الطالب" to
                                        "تُحدد صلاحية حساب الطالب من الهوية الموثقة عند تسجيل الدخول، ولا يعرض أي بيانات لطلاب آخرين أو أي سجلات مدفوعات عائلية."
                                },
                            )
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            CosmicAccountActionRow(
                                title = "المساعدة والدليل",
                                subtitle = "أقسام بوابة الطالب",
                                onClick = {
                                    infoDialog = "مساعدة الطالب" to
                                        "تابع حضورك وواجباتك واختباراتك وجدولك من قائمة دراستي، واستخدم كود الدعوة للانضمام إلى مدرسين إضافيين بنفس الحساب."
                                },
                            )
                        }
                    }

                    item(key = "st_acc_danger_group") {
                        CosmicCard(
                            modifier = Modifier.testTag("student_account_session_group"),
                            borderColor = CosmicPalette.Pink.copy(alpha = 0.7f),
                            containerColor = CosmicPalette.PinkContainer.copy(alpha = 0.35f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clickable { confirmSignOut = true }
                                    .padding(vertical = 8.dp)
                                    .testTag("student_settings_sign_out"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "تسجيل الخروج",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Pink,
                                    )
                                    Text(
                                        text = "العودة لشاشة الترحيب",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                                Text(
                                    text = "خروج",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = CosmicPalette.Pink,
                                )
                            }
                            HorizontalDivider(color = CosmicPalette.Pink.copy(alpha = 0.25f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clickable { confirmDeleteAccount = true }
                                    .padding(vertical = 8.dp)
                                    .testTag("student_settings_delete_account"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "حذف الحساب وبياناته",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.Pink,
                                    )
                                    Text(
                                        text = "طلب حذف نهائي",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = CosmicPalette.Pink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedStudentReceipt?.let { receipt ->
        com.example.core.components.PaymentReceiptDetailSheet(
            receipt = receipt,
            balanceContext = null,
            onDismiss = { selectedStudentReceipt = null },
        )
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
private fun CosmicAccountIdentityPanel(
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
    CosmicCard(
        borderColor = CosmicPalette.Border,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("student_account_identity_panel"),
    ) {
        Text(
            text = if (isPreviewMode) "ملف الطالب • وضع المعاينة" else "ملف الطالب • حساب موثق",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = CosmicPalette.Gold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = fullName,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = CosmicPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val metaLine = listOfNotNull(
            studentCode.takeIf { it.isNotBlank() },
            schoolLabel.takeIf { it.isNotBlank() },
            gradeLabel.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
        if (metaLine.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicPalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (email.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = email,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicPalette.TextSecondary.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (teachersCount != null && pendingHomeworkCount != null && upcomingExamsCount != null) {
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CosmicAccountMetric(teachersCount.toString(), "مدرسون", Modifier.weight(1f))
                CosmicAccountMetric(pendingHomeworkCount.toString(), "واجبات", Modifier.weight(1f))
                CosmicAccountMetric(upcomingExamsCount.toString(), "اختبارات", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CosmicAccountMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CosmicPalette.SurfaceMuted,
        border = BorderStroke(1.dp, CosmicPalette.BorderSubtle),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = CosmicPalette.Lime,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicPalette.TextSecondary,
            )
        }
    }
}

@Composable
private fun CosmicAccountSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = CosmicPalette.Lime,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun CosmicAccountActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .let { if (tag != null) it.testTag(tag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicPalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = CosmicPalette.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CosmicAccountPreferenceRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = CosmicPalette.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = CosmicPalette.Lime,
                checkmarkColor = CosmicPalette.TextOnBright,
                uncheckedColor = CosmicPalette.Border,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}
