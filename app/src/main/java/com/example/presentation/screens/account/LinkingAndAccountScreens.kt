package com.example.presentation.screens.account

import com.example.data.SupabaseClientProvider
import com.example.BuildConfig
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PrivacyTip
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.presentation.screens.account.ChangePasswordDialog
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarConfirmDialog
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.components.OtpInput
import com.example.core.components.OtpInputMode
import com.example.core.components.formatGroupedCode
import com.example.core.config.MadarCodeConfig
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.LinkCodeValidationState
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.UiStateSimulation

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkChildScreen(
    uiState: ParentDashboardUiState,
    onCodeChange: (String) -> Unit,
    onEvaluateCode: (String?) -> Unit,
    onSelectTargetChild: (String?) -> Unit = {},
    onRelationshipChange: (String) -> Unit = {},
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    val existingChildren = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val childrenReady = uiState.children is ScreenUiState.Success || uiState.children is ScreenUiState.Empty
    val selectedChild = existingChildren.firstOrNull { it.id == uiState.linkTargetChildId }
    val targetChildCanBeManaged =
        uiState.linkTargetChildId == null || selectedChild?.canManageLinks == true
    val canRedeem = childrenReady &&
        targetChildCanBeManaged &&
        uiState.linkCodeInput.count { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } >= MadarCodeConfig.INVITE_CODE_MIN_LENGTH &&
        !uiState.isRedeemingLinkCode

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "إضافة ابن وربط المدرسين",
                subtitle = "نفس الحساب الأسري الموحد لجميع الأبناء",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("link_child_screen"),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .testTag("link_child_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "link_explanation") {
                MadarEditorialBand(
                    containerColor = ext.mintContainer,
                    shape = MadarThemeTokens.shapes.asymmetricHero,
                ) {
                    MadarBadge(text = "حساب واحد موحد", tone = MadarBadgeTone.POSITIVE, showDot = true)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "إضافة مدرس جديد لا تعني إنشاء حساب أسري جديد",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "تستطيع ربط نفس حسابك بأكثر من طالب، ومن خلال ملف كل طالب تشاهد جميع المدرسين المرتبطين به بشكل مستقل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "link_code_form") {
                MadarCard {
                    Text(
                        text = "ربط ابن أو إضافة مدرس",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "احصل على كود دعوة من المدرس. إذا كان الابن مرتبطًا بحسابك بالفعل، اختره لإضافة مدرس آخر إلى نفس الملف دون إنشاء ابن مكرر.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "اختر طريقة الربط",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.navyHeading,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AssistChip(
                            onClick = { onSelectTargetChild(null) },
                            modifier = Modifier.testTag("link_target_new_child"),
                            label = {
                                Text(
                                    if (uiState.linkTargetChildId == null) "✓ إضافة ابن جديد" else "إضافة ابن جديد",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                        existingChildren.forEach { child ->
                            AssistChip(
                                onClick = { onSelectTargetChild(child.id) },
                                enabled = child.canManageLinks,
                                modifier = Modifier.testTag("link_target_child_${child.id}"),
                                label = {
                                    Text(
                                        when {
                                            !child.canManageLinks -> "${child.fullName} • متابعة فقط"
                                            uiState.linkTargetChildId == child.id -> "✓ ${child.fullName} • ${child.teachersCount} مدرس"
                                            else -> "${child.fullName} • ${child.teachersCount} مدرس"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                    }

                    if (!childrenReady) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "يتم تحميل الأبناء المرتبطين. لن نسمح بإنشاء ملف جديد قبل اكتمال التحميل حتى لا يتكرر ملف الابن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("link_children_not_ready"),
                        )
                    }

                    if (uiState.linkTargetChildId == null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "صلة قرابتك بالابن",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.navyHeading,
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "father" to "الأب",
                                "mother" to "الأم",
                                "guardian" to "ولي أمر",
                                "other" to "أخرى",
                            ).forEach { (value, label) ->
                                AssistChip(
                                    onClick = { onRelationshipChange(value) },
                                    modifier = Modifier.testTag("link_relationship_$value"),
                                    label = {
                                        Text(
                                            if (uiState.linkRelationship == value) "✓ $label" else label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                            }
                        }
                        Text(
                            text = "سيتم إنشاء ملف عائلي موحد للابن من بيانات الدعوة الصادرة عن المدرس.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (selectedChild != null && selectedChild.canManageLinks) {
                        Spacer(Modifier.height(10.dp))
                        MadarBadge(
                            text = "إضافة مدرس إلى ${selectedChild.fullName}",
                            tone = MadarBadgeTone.INFO,
                            showDot = true,
                        )
                        Text(
                            text = "سيظل الابن نفسه داخل حسابك، وستظهر له علاقة مدرس جديدة بجانب المدرسين الحاليين.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (uiState.linkTargetChildId != null) {
                        Spacer(Modifier.height(10.dp))
                        MadarBadge(
                            text = "صلاحية متابعة فقط",
                            tone = MadarBadgeTone.WARNING,
                            showDot = true,
                        )
                        Text(
                            text = "هذا الحساب لا يملك صلاحية إضافة مدرس لهذا الابن. اطلب من ولي الأمر الأساسي إدارة الربط من حسابه.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(10.dp))
                    OtpInput(
                        length = uiState.inviteCodeLength,
                        value = uiState.linkCodeInput,
                        onValueChange = { clean -> onCodeChange(formatGroupedCode(clean)) },
                        onComplete = {},
                        mode = OtpInputMode.ALPHANUMERIC,
                        groupSize = MadarCodeConfig.INVITE_CODE_GROUP_SIZE,
                        autoSubmit = false,
                        showConfirmButton = false,
                        showResend = false,
                        label = "كود الدعوة الصادر من المدرس",
                        helperText = "مثال: AB12-CD34-EF56",
                        isError = uiState.linkCodeResult?.validationState in setOf(
                            LinkCodeValidationState.INVALID,
                            LinkCodeValidationState.EXPIRED,
                        ),
                        errorMessage = null,
                        inputTag = "link_code_input",
                        boxTagPrefix = "link_code_box",
                        containerTag = "link_code_container",
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "كل كود صالح يربط سجل مدرس واحدًا. لإضافة مدرس آخر، استخدم كوده واختر نفس الابن مرة أخرى.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    MadarPrimaryButton(
                        text = if (uiState.linkTargetChildId == null) "إضافة الابن وربطه بالمدرس" else "إضافة المدرس لهذا الابن",
                        onClick = { onEvaluateCode(null) },
                        enabled = canRedeem,
                        isLoading = uiState.isRedeemingLinkCode,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "link_verify_btn",
                    )

                    uiState.linkCodeResult?.let { result ->
                        Spacer(Modifier.height(12.dp))
                        val tone = when (result.validationState) {
                            LinkCodeValidationState.VALID, LinkCodeValidationState.LINK_SUCCESS -> MadarBadgeTone.POSITIVE
                            LinkCodeValidationState.ALREADY_LINKED, LinkCodeValidationState.NEEDS_APPROVAL -> MadarBadgeTone.INFO
                            LinkCodeValidationState.EXPIRED -> MadarBadgeTone.WARNING
                            LinkCodeValidationState.INVALID, LinkCodeValidationState.IDLE -> MadarBadgeTone.DANGER
                        }
                        val label = when (result.validationState) {
                            LinkCodeValidationState.IDLE -> "لم يبدأ التحقق"
                            LinkCodeValidationState.VALID -> "الكود صالح"
                            LinkCodeValidationState.INVALID -> "الكود غير صالح"
                            LinkCodeValidationState.EXPIRED -> "انتهت صلاحية الدعوة"
                            LinkCodeValidationState.ALREADY_LINKED -> "الربط موجود بالفعل"
                            LinkCodeValidationState.NEEDS_APPROVAL -> "بانتظار الموافقة"
                            LinkCodeValidationState.LINK_SUCCESS -> "تم الربط بنجاح"
                        }
                        MadarBadge(text = label, tone = tone, showDot = true)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.validationState == LinkCodeValidationState.LINK_SUCCESS) ext.navyHeading else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (result.validationState == LinkCodeValidationState.LINK_SUCCESS) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "يمكنك الآن إدخال كود مدرس آخر مع اختيار نفس الابن لإكمال قائمة مدرسيه.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item(key = "pending_requests_hdr") {
                MadarSectionHeader(title = "الطلبات المعلقة وقبول الدعوات", showRule = true)
            }

            item(key = "pending_requests_list") {
                MadarScreenStateView(
                    state = uiState.pendingLinks,
                    onRetry = onRetry,
                ) { requests ->
                    if (requests.isEmpty()) {
                        MadarEmptyState(
                            title = "لا توجد طلبات معلقة",
                            description = "ستظهر هنا طلبات الربط التي تنتظر موافقة المعلم أو ولي الأمر.",
                            showIllustration = false,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            requests.forEach { req ->
                                MadarCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(req.studentName, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                        MadarBadge(text = req.statusLabel, tone = MadarBadgeTone.INFO)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("${req.teacherName} • ${req.subjectName}", style = MaterialTheme.typography.bodySmall)
                                    Text(req.requestedAtLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }


}

enum class MadarThemeMode(val label: String) {
    AUTO("تلقائي"),
    LIGHT("فاتح"),
    DARK("داكن"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSettingsScreen(
    sessionState: ParentSessionUiState,
    uiState: ParentDashboardUiState,
    onTogglePreviewMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleRtl: (Boolean) -> Unit,
    onSelectSimulation: (UiStateSimulation) -> Unit,
    onOpenLinkChild: () -> Unit,
    onOpenNotificationsSettings: () -> Unit,
    onOpenMessaging: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenFamilyRelations: () -> Unit,
    onDeleteAccount: (onResult: (String?) -> Unit) -> Unit,
    onChangePassword: (String, String, (String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    themeMode: MadarThemeMode = if (sessionState.isDarkTheme) MadarThemeMode.DARK else MadarThemeMode.LIGHT,
    onSelectThemeMode: (MadarThemeMode) -> Unit = { mode ->
        when (mode) {
            MadarThemeMode.LIGHT -> onToggleDarkTheme(false)
            MadarThemeMode.DARK -> onToggleDarkTheme(true)
            MadarThemeMode.AUTO -> Unit
        }
    },
    showBack: Boolean = false,
    onBack: () -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val account = (uiState.parentAccount as? ScreenUiState.Success)?.data
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    val rolePillText = when (children.size) {
        0 -> "ولي أمر"
        1 -> "ولي أمر · ابن واحد"
        else -> "ولي أمر · ${children.size} أبناء"
    }

    Scaffold(
        modifier = modifier.testTag("account_settings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("parent_account_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "acc_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showBack) {
                        androidx.compose.material3.Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ext.hairlineStrong),
                            shadowElevation = 0.dp,
                        ) {
                            androidx.compose.material3.IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_bar_back"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Text(
                        text = "حسابي",
                        style = com.example.core.designsystem.MadarTextScale.Display,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            item(key = "acc_profile_card") {
                MadarCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.testTag("acc_profile_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        com.example.core.components.Avatar(
                            name = account?.fullName ?: "ولي الأمر",
                            accentIndex = 0,
                            size = 56.dp,
                            containerColor = ext.heroGradientStart,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                            borderColor = ext.goldAccent,
                            borderWidth = 1.5.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = account?.fullName ?: "ولي الأمر (غير متصل)",
                                style = com.example.core.designsystem.MadarTextScale.Title,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Text(
                                text = account?.email ?: "الحساب غير مرتبط بالخادم بعد",
                                style = com.example.core.designsystem.MadarTextScale.Caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            com.example.core.components.StatusChip(
                                label = rolePillText,
                                tone = com.example.core.designsystem.MadarSemanticTone.PRIMARY,
                            )
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) item(key = "acc_mode_switch") {
                MadarCard(shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "وضع المعاينة (Preview Data)",
                                style = com.example.core.designsystem.MadarTextScale.BodyStrong,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "عرض بيانات توضيحية منفصلة لاختبار جميع الشاشات",
                                style = com.example.core.designsystem.MadarTextScale.Caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = sessionState.isPreviewMode,
                            onCheckedChange = onTogglePreviewMode,
                            modifier = Modifier.testTag("switch_preview_mode"),
                        )
                    }
                }
            }

            item(key = "acc_services_grouped") {
                androidx.compose.material3.Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("acc_services_grouped_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.hairline),
                    shadowElevation = 0.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GroupedSettingsRow(
                            icon = Icons.Rounded.PersonAdd,
                            title = "إضافة ابن وربط المدرسين",
                            subtitle = "كود الدعوة أو الطلبات المعلقة",
                            onClick = onOpenLinkChild,
                            tag = "settings_link_child",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.FamilyRestroom,
                            title = "إدارة العلاقات الأسرية",
                            subtitle = "متابعة صلاحيات أفراد الأسرة",
                            onClick = onOpenFamilyRelations,
                            tag = "settings_family_relations",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.Payments,
                            title = "المركز المالي والمدفوعات",
                            subtitle = "مستحقات وإيصالات كل مدرس على حدة",
                            onClick = onOpenPayments,
                            tag = "settings_payments",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.Notifications,
                            title = "إعدادات الإشعارات",
                            subtitle = "تخصيص التنبيهات لكل ابن ومدرس",
                            onClick = onOpenNotificationsSettings,
                            tag = "settings_notifications",
                        )
                    }
                }
            }

            item(key = "acc_theme_segmented") {
                androidx.compose.material3.Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_mode_segmented"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.hairline),
                    shadowElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "المظهر",
                            style = com.example.core.designsystem.MadarTextScale.BodyStrong,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MadarThemeMode.entries.forEach { mode ->
                                    val selected = themeMode == mode
                                    val tag = when (mode) {
                                        MadarThemeMode.AUTO -> "theme_option_auto"
                                        MadarThemeMode.LIGHT -> "theme_option_light"
                                        MadarThemeMode.DARK -> "theme_option_dark"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                            )
                                            .clickable { onSelectThemeMode(mode) }
                                            .padding(horizontal = 12.dp)
                                            .testTag(tag),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = if (selected) com.example.core.designsystem.MadarTextScale.CaptionStrong
                                            else com.example.core.designsystem.MadarTextScale.Caption,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) item(key = "acc_state_inspector") {
                MadarSectionHeader(
                    title = "مختبر حالات الواجهة (UI States)",
                    subtitle = "اختبر Loading / Empty / Error / NoInternet / NoPermission / PartialData",
                    showRule = true,
                )
            }
            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) item(key = "acc_sim_chips") {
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

            item(key = "acc_privacy_help") {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.hairline),
                    shadowElevation = 0.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GroupedSettingsRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "الخصوصية وفصل البيانات",
                            subtitle = "كيف يحمي مدار بيانات كل مدرس وطالب",
                            onClick = {
                                infoDialog = "الخصوصية وفصل البيانات" to "يعزل مدار للأسرة بيانات كل مدرس عن الآخر تمامًا، ولا يتيح للمدرسين الاطلاع على المدفوعات أو التقييمات الخاصة بمدرسين آخرين."
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "سياسة الخصوصية",
                            subtitle = "البيانات التي يعالجها مدار فاملي وحقوقك",
                            onClick = { runCatching { uriHandler.openUri("https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/madar-family-privacy") } },
                            tag = "settings_privacy_policy",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.HelpOutline,
                            title = "المساعدة والدعم",
                            subtitle = "إرشادات استخدام حساب ولي الأمر الموحد",
                            onClick = {
                                infoDialog = "المساعدة" to "يمكنك من شاشة الرئيسية التبديل الفوري بين جميع أبنائك، ومتابعة الحضور والواجبات والنتائج والمدفوعات لكل مدرس دون تسجيل خروج."
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "تغيير كلمة المرور",
                            subtitle = "تحديث كلمة مرور حسابك المحمي عبر Supabase",
                            onClick = { showChangePasswordDialog = true },
                            tag = "settings_change_password",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.hairline)
                        GroupedSettingsRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "حذف الحساب وبياناته",
                            subtitle = "طلب حذف مستقل مع إعادة التحقق من ملكية الحساب",
                            onClick = { confirmDeleteAccount = true },
                            tag = "settings_delete_account",
                            isDanger = true,
                        )
                    }
                }
            }

            item(key = "acc_sign_out") {
                androidx.compose.material3.Surface(
                    onClick = { confirmSignOut = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("settings_sign_out"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.errorBorder),
                    shadowElevation = 0.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "تسجيل الخروج",
                            style = com.example.core.designsystem.MadarTextScale.BodyStrong,
                            color = ext.error,
                        )
                    }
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
            title = "حذف الحساب وبياناته نهائيًا",
            message = "سيتم حذف حسابك وبياناته الخاصة وملفاته، وفصل سجلاتك عن أي مدرس أو ولي أمر آخر. لا يمكن التراجع عن هذا الإجراء. تابع فقط إذا كنت متأكدًا.",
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
            message = "هل تريد العودة إلى شاشة الترحيب وتسجيل الخروج من الجلسة الحالية؟",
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
private fun GroupedSettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
    isDanger: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val iconBg = if (isDanger) ext.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val iconFg = if (isDanger) ext.error else MaterialTheme.colorScheme.onPrimaryContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .let { if (tag != null) it.testTag(tag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = com.example.core.designsystem.MadarTextScale.BodyStrong,
                color = if (isDanger) ext.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = com.example.core.designsystem.MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FamilyRelationsScreen(
    uiState: ParentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "إدارة العلاقات الأسرية",
                subtitle = "الأشخاص المصرح لهم بمتابعة الأبناء",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("family_relations_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.familyRelations,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { relations ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(relations, key = { it.id }) { rel ->
                    MadarCard(accentStripColor = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rel.memberName,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            MadarBadge(text = rel.roleLabel, tone = MadarBadgeTone.NAVY)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "الأبناء المرتبطون: ${rel.linkedChildrenNames.joinToString("، ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
