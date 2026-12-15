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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.core.components.MadarTextField
import com.example.core.components.MadarTopBar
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
        uiState.linkCodeInput.count { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } >= 8 &&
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
                    MadarTextField(
                        value = uiState.linkCodeInput,
                        onValueChange = onCodeChange,
                        label = "كود الدعوة الصادر من المدرس",
                        placeholder = "مثال: AB12-CD34-EF56",
                        tag = "link_code_input",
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
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val account = (uiState.parentAccount as? ScreenUiState.Success)?.data
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.testTag("account_settings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(title = "حسابي والإعدادات")
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("parent_account_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "acc_profile_card") {
                MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        MadarAvatar(
                            name = account?.fullName ?: "ولي الأمر",
                            accentIndex = 0,
                            size = 58.dp,
                            showOnlineIndicator = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ملف ولي الأمر الموحد",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = account?.fullName ?: "ولي الأمر (غير متصل)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = account?.email ?: "الحساب غير مرتبط بالخادم بعد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            MadarBadge(
                                text = if (sessionState.isPreviewMode) "وضع المعاينة التفاعلية" else "الوضع الإنتاجي (بدون بيانات وهمية)",
                                tone = if (sessionState.isPreviewMode) MadarBadgeTone.INFO else MadarBadgeTone.NAVY,
                                showDot = true,
                            )
                        }
                    }
                    if (children.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "الأبناء المرتبطون (${children.size}): ${children.joinToString("، ") { it.fullName }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (BuildConfig.DEBUG && !SupabaseClientProvider.isConfigured) item(key = "acc_mode_switch") {
                MadarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("وضع المعاينة (Preview Data)", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                            Text("عرض بيانات توضيحية منفصلة لاختبار جميع الشاشات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = sessionState.isPreviewMode,
                            onCheckedChange = onTogglePreviewMode,
                            modifier = Modifier.testTag("switch_preview_mode"),
                        )
                    }
                }
            }

            item(key = "acc_shortcuts") {
                MadarSectionHeader(title = "الإدارة والخدمات", overline = "الأدوات الأسرية", showRule = true)
            }

            item(key = "acc_links_row") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsTile(Icons.Rounded.PersonAdd, "إضافة ابن وربط المدرسين", "كود الدعوة أو الطلبات المعلقة", onOpenLinkChild, "settings_link_child")
                    SettingsTile(Icons.Rounded.FamilyRestroom, "إدارة العلاقات الأسرية", "متابعة صلاحيات أفراد الأسرة", onOpenFamilyRelations, "settings_family_relations")
                    SettingsTile(Icons.Rounded.Payments, "المركز المالي والمدفوعات", "مستحقات وإيصالات كل مدرس على حدة", onOpenPayments, "settings_payments")
                    SettingsTile(Icons.Rounded.ChatBubbleOutline, "التواصل مع المدرسين", "محادثات منفصلة لكل مدرس", onOpenMessaging, "settings_messaging")
                    SettingsTile(Icons.Rounded.Notifications, "إعدادات الإشعارات", "تخصيص التنبيهات لكل ابن ومدرس", onOpenNotificationsSettings, "settings_notifications")
                }
            }

            item(key = "acc_appearance") {
                MadarSectionHeader(title = "المظهر واللغة", showRule = true)
            }
            item(key = "acc_toggles") {
                MadarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("المظهر الداكن (Graphite)", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text("خلفية داكنة مريحة للقراءة الليلية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sessionState.isDarkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            modifier = Modifier.testTag("switch_dark_theme"),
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
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text("اتجاه العربية (RTL)", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                Text("تبديل اتجاه العرض من اليمين لليسار", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sessionState.isRtl,
                            onCheckedChange = onToggleRtl,
                            modifier = Modifier.testTag("switch_rtl"),
                        )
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsTile(
                        Icons.Rounded.PrivacyTip,
                        "سياسة الخصوصية",
                        "البيانات التي يعالجها مدار فاملي وحقوقك",
                        onClick = { runCatching { uriHandler.openUri("https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/madar-family-privacy") } },
                        tag = "settings_privacy_policy",
                    )
                    SettingsTile(
                        Icons.Rounded.PrivacyTip,
                        "حذف الحساب وبياناته",
                        "طلب حذف مستقل مع إعادة التحقق من ملكية الحساب",
                        onClick = { confirmDeleteAccount = true },
                        tag = "settings_delete_account",
                        isDanger = true,
                    )
                    SettingsTile(
                        Icons.Rounded.PrivacyTip,
                        "الخصوصية وفصل البيانات",
                        "كيف يحمي مدار بيانات كل مدرس وطالب",
                        onClick = {
                            infoDialog = "الخصوصية وفصل البيانات" to "يعزل مدار للأسرة بيانات كل مدرس عن الآخر تمامًا، ولا يتيح للمدرسين الاطلاع على المدفوعات أو التقييمات الخاصة بمدرسين آخرين."
                        },
                    )
                    SettingsTile(
                        Icons.Rounded.HelpOutline,
                        "المساعدة والدعم",
                        "إرشادات استخدام حساب ولي الأمر الموحد",
                        onClick = {
                            infoDialog = "المساعدة" to "يمكنك من شاشة الرئيسية التبديل الفوري بين جميع أبنائك عبر الشريط العلوي، ومتابعة الحضور والواجبات والنتائج والمدفوعات لكل مدرس دون تسجيل خروج."
                        },
                    )
                    SettingsTile(
                        Icons.AutoMirrored.Rounded.Logout,
                        "تسجيل الخروج",
                        "العودة إلى شاشة الترحيب",
                        onClick = { confirmSignOut = true },
                        tag = "settings_sign_out",
                        isDanger = true,
                    )
                }
            }
        }
    }

    infoDialog?.let { (title, msg) ->
        MadarInfoDialog(title = title, message = msg, onDismiss = { infoDialog = null })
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
private fun SettingsTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
    isDanger: Boolean = false,
) {
    val ext = MadarThemeTokens.colors
    val iconBg = if (isDanger) ext.coralContainer else ext.linenSurface
    val iconFg = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(rel.memberName, style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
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
