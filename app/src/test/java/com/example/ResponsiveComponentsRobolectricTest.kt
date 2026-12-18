package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.core.components.AppSegmentedTabItem
import com.example.core.components.AppSegmentedTabs
import com.example.core.components.MadarBottomBar
import com.example.core.components.MadarBottomTab
import com.example.core.components.MadarChatComposer
import com.example.core.components.MadarChatReactionOverlay
import com.example.core.components.MadarChatTopBar
import com.example.core.components.MadarConfirmDialog
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarNotificationItem
import com.example.core.components.MadarOtpInput
import com.example.core.components.MadarStudentCard
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTopBar
import com.example.core.components.StatTile
import com.example.core.components.StudentBottomBar
import com.example.core.components.StudentBottomTab
import com.example.core.designsystem.MadarSemanticTone
import com.example.domain.model.ChatMessage
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.screens.student.StudentJoinTeacherScreen
import com.example.presentation.state.ParentSessionViewModel
import com.example.preview.MadarPreviewData
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveComponentsRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `stat tile keeps 96dp minimum at 1_0x and expands at 1_5x with subtitle`() {
        var fontScale by mutableStateOf(1.0f)
        var subtitle by mutableStateOf<String?>(null)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = fontScale, darkTheme = false) {
                StatTile(
                    title = "نسبة الحضور",
                    value = "96%",
                    icon = Icons.Rounded.School,
                    statusTone = MadarSemanticTone.SUCCESS,
                    onClick = {},
                    subtitle = subtitle,
                    tag = "audit_stat_tile",
                )
            }
        }
        composeRule.settleFrames()
        val baseHeight = composeRule.onNodeWithTag("audit_stat_tile").getUnclippedBoundsInRoot().height
        assertTrue("Expected base height >= 95dp, got $baseHeight", baseHeight >= 95.dp)

        composeRule.runOnUiThread {
            fontScale = 1.5f
            subtitle = "ممتاز خلال آخر أربعة أسابيع دراسية متتالية"
        }
        composeRule.settleFrames()
        composeRule.onNodeWithText("ممتاز", substring = true, useUnmergedTree = true).assertExists()
        val expandedHeight = composeRule.onNodeWithTag("audit_stat_tile").getUnclippedBoundsInRoot().height
        assertTrue(
            "Expected expanded height ($expandedHeight) > base height ($baseHeight)",
            expandedHeight > baseHeight,
        )
        assertTrue(composeRule.collectHorizontalOverflowIssues(320, "StatTile@320/1.5x").isEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `segmented tabs stay aligned on one row and allow horizontal scroll on 320dp 1_5x`() {
        val tabs = listOf("عامة", "المتابعة", "المستوى", "المدفوعات", "المدرسون").mapIndexed { i, label ->
            AppSegmentedTabItem(label = label, testTag = "seg_$i")
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.5f, darkTheme = false) {
                AppSegmentedTabs(
                    tabs = tabs,
                    selectedIndex = 0,
                    onTabSelected = {},
                    modifier = Modifier.padding(horizontal = 16.dp).testTag("seg_container"),
                )
            }
        }
        composeRule.settleFrames()
        val tops = (0..4).map { composeRule.onNodeWithTag("seg_$it").getUnclippedBoundsInRoot().top }
        val heights = (0..4).map { composeRule.onNodeWithTag("seg_$it").getUnclippedBoundsInRoot().height }
        assertTrue("Expected all tabs on same top, got $tops", tops.distinct().size == 1)
        assertTrue("Expected all tabs >= 48dp tall, got $heights", heights.all { it >= 48.dp })
        val issues = composeRule.collectHorizontalOverflowIssues(320, "AppSegmentedTabs@320/1.5x")
        assertTrue("Unexpected overflow: $issues", issues.isEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `parent and student bottom bars fit cleanly at 320dp across fontScales and themes`() {
        var fontScale by mutableStateOf(1.0f)
        var darkTheme by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = fontScale, darkTheme = darkTheme) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MadarBottomBar(
                        currentTab = MadarBottomTab.HOME,
                        unreadNotificationsCount = 4,
                        onTabSelected = {},
                    )
                    StudentBottomBar(
                        currentTab = StudentBottomTab.HOME,
                        unreadNotificationsCount = 2,
                        onTabSelected = {},
                    )
                }
            }
        }
        for (scale in listOf(1.0f, 1.3f, 1.5f)) {
            for (dark in listOf(false, true)) {
                composeRule.runOnUiThread {
                    fontScale = scale
                    darkTheme = dark
                }
                composeRule.settleFrames()
                composeRule.onNodeWithTag("parent_bottom_bar").assertHeightIsAtLeast(56.dp)
                composeRule.onNodeWithTag("student_bottom_bar").assertHeightIsAtLeast(56.dp)
                val issues = composeRule.collectHorizontalOverflowIssues(
                    320,
                    "BottomBars@320/${scale}x/${if (dark) "dark" else "light"}",
                )
                assertTrue("BottomBar overflow: $issues", issues.isEmpty())
            }
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `top bar cards otp and chat components handle long Arabic text at 320dp 1_5x`() {
        val longStudent = MadarPreviewData.children.first().copy(
            fullName = "عبدالرحمن محمد إبراهيم المنصور القحطاني",
        )
        val longTeacher = MadarPreviewData.teachers.first().copy(
            teacherName = "الأستاذ الدكتور فهد عبدالعزيز الزهراني",
            subjectName = "الرياضيات المتقدمة والتفاضل والتكامل",
        )
        val longNotification = MadarPreviewData.notifications.first().copy(
            title = "تنبيه هام حول موعد الاختبار الشهري الشامل لمادة الرياضيات",
            body = "يرجى مراجعة الوحدة الثالثة والرابعة قبل موعد الحصة القادمة مع إحضار كراسة التمارين كاملة.",
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.5f, darkTheme = false) {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    MadarTopBar(
                        title = "عنوان طويل جدًا للشاشة الرئيسية",
                        subtitle = "وصف فرعي تفصيلي يوضح حالة المتابعة اليومية",
                        showBack = true,
                        onBackClick = {},
                    )
                    MadarChatTopBar(
                        title = "الأستاذ الدكتور فهد عبدالعزيز الزهراني",
                        subtitle = "الرياضيات المتقدمة • متصل الآن",
                        accentIndex = 0,
                        isBackendEnabled = true,
                        isThreadOpen = true,
                        onBack = {},
                    )
                    MadarStudentCard(student = longStudent, onClick = {})
                    MadarTeacherCard(teacher = longTeacher, onClick = {})
                    MadarNotificationItem(notification = longNotification, onClick = {}, onArchive = {})
                    MadarOtpInput(
                        otpValue = "123456",
                        onOtpChange = {},
                        emailOrPhone = "very.long.parent.email.address@madarfamily.example.com",
                        onSubmit = {},
                        onResendClick = {},
                    )
                    MadarChatComposer(
                        draft = "السلام عليكم أستاذ فهد",
                        onDraftChange = {},
                        attachmentName = "ملخص_الواجب_الأسبوعي.pdf",
                        attachmentSizeLabel = "1.4 MB",
                        onPickAttachment = {},
                        onClearAttachment = {},
                        onSend = {},
                        isThreadWritable = true,
                        isSending = false,
                        placeholder = "اكتب رسالتك هنا...",
                        inputTag = "audit_chat_input",
                        attachmentTag = "audit_chat_attach",
                        sendTag = "audit_chat_send",
                        onRecordVoice = {},
                    )
                }
            }
        }
        composeRule.settleFrames()
        composeRule.onNodeWithTag("chat_back_button").assertHeightIsAtLeast(48.dp)
        val inputWidth = composeRule.onNodeWithTag("audit_chat_input").getUnclippedBoundsInRoot().width
        assertTrue("Expected chat input width > 80dp, got $inputWidth", inputWidth > 80.dp)
        val issues = composeRule.collectHorizontalOverflowIssues(320, "CoreComponents@320/1.5x")
        assertTrue("Core component overflow:\n${issues.joinToString("\n")}", issues.isEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `chat reaction overlay and dialogs render cleanly at 320dp 1_5x`() {
        var mode by mutableStateOf(0)
        val longMessage = "هذا نص طويل جدًا لاختبار التفاف النص والتمرير العمودي داخل نوافذ الحوار. ".repeat(14)
        val targetMsg = ChatMessage(
            id = "m_audit",
            senderIsParent = false,
            text = "رسالة لاختبار التفاعلات",
            timestampLabel = "04:30 م",
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.5f, darkTheme = true) {
                when (mode) {
                    0 -> MadarChatReactionOverlay(
                        targetMessage = targetMsg,
                        targetBoundsInRoot = Rect(40f, 120f, 260f, 180f),
                        onSelectReaction = { _, _ -> },
                        onDismiss = {},
                    )
                    1 -> MadarConfirmDialog(
                        title = "تأكيد الإجراء المهم",
                        message = longMessage,
                        confirmLabel = "تأكيد الآن",
                        onConfirm = {},
                        onDismiss = {},
                    )
                    else -> MadarInfoDialog(
                        title = "معلومات هامة للأسرة",
                        message = longMessage,
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.settleFrames()
        assertTrue(composeRule.collectHorizontalOverflowIssues(320, "ReactionOverlay@320/1.5x").isEmpty())

        composeRule.runOnUiThread { mode = 1 }
        composeRule.settleFrames()
        composeRule.onNodeWithText("تأكيد الإجراء المهم").assertExists()

        composeRule.runOnUiThread { mode = 2 }
        composeRule.settleFrames()
        composeRule.onNodeWithText("معلومات هامة للأسرة").assertExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `student join teacher verify and qr buttons stack vertically at 320dp 1_5x`() {
        val studentState = ResponsiveAuditFixtures.buildStudentUiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.5f, darkTheme = false) {
                StudentJoinTeacherScreen(
                    uiState = studentState,
                    onCodeChange = {},
                    onEvaluateCode = {},
                    onJoinTeacher = {},
                    onBack = {},
                )
            }
        }
        composeRule.settleFrames()
        val verifyBounds = composeRule.onNodeWithText("تحقق من الكود").getUnclippedBoundsInRoot()
        val qrBounds = composeRule.onNodeWithText("مسح QR").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected QR button (${qrBounds.top}) below Verify button (${verifyBounds.bottom}) at 320dp 1.5x",
            qrBounds.top >= verifyBounds.bottom - 2.dp,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `student join teacher verify and qr buttons sit side by side at 411dp 1_0x`() {
        val studentState = ResponsiveAuditFixtures.buildStudentUiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.0f, darkTheme = false) {
                StudentJoinTeacherScreen(
                    uiState = studentState,
                    onCodeChange = {},
                    onEvaluateCode = {},
                    onJoinTeacher = {},
                    onBack = {},
                )
            }
        }
        composeRule.settleFrames()
        val verifyBounds = composeRule.onNodeWithText("تحقق من الكود").getUnclippedBoundsInRoot()
        val qrBounds = composeRule.onNodeWithText("مسح QR").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Verify (${verifyBounds.top}) and QR (${qrBounds.top}) on same row at 411dp 1.0x",
            kotlin.math.abs((verifyBounds.top - qrBounds.top).value) <= 6f,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `app root uses bottom bar on 360dp compact width`() {
        composeRule.mainClock.autoAdvance = false
        val sessionViewModelForTest1 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest1,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.settleFrames(800L)
        composeRule.onNodeWithTag("parent_bottom_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("parent_navigation_rail").fetchSemanticsNodes().isEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h600dp")
    fun `app root switches to navigation rail on 800dp expanded width`() {
        composeRule.mainClock.autoAdvance = false
        val sessionViewModelForTest2 = ParentSessionViewModel(initialPreviewMode = true)
        composeRule.setContent {
            MadarAppRoot(
                sessionViewModel = sessionViewModelForTest2,
                startDestination = MadarRoutes.HOME,
            )
        }
        composeRule.settleFrames(800L)
        composeRule.onNodeWithTag("parent_navigation_rail").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("parent_bottom_bar").fetchSemanticsNodes().isEmpty())
        val railNodes = composeRule.onNodeWithTag("parent_navigation_rail").fetchSemanticsNode()
        assertTrue(
            railNodes.config.getOrNull(SemanticsProperties.TestTag) == "parent_navigation_rail",
        )
    }
}
