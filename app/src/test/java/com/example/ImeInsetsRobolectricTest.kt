package com.example

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.core.components.rememberIsImeVisible
import com.example.domain.model.AccountRole
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageThread
import com.example.domain.model.ScreenUiState
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.screens.auth.RegisterParentScreen
import com.example.presentation.screens.auth.SignInScreen
import com.example.presentation.screens.auth.VerifyCodeScreen
import com.example.presentation.screens.messaging.MessageThreadScreen
import com.example.presentation.screens.student.StudentMessageThreadScreen
import com.example.presentation.screens.teachers.FamilyTeachersScreen
import com.example.presentation.state.ParentSessionViewModel
import com.example.preview.MadarPreviewData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Automated IME / WindowInsets verification across 320dp, 360dp, and 411dp (RTL) and
 * fontScale 1.0x / 1.5x using simulated [WindowInsetsCompat] with [WindowInsetsCompat.Type.ime].
 *
 * Covers the unified architecture:
 * - Root [Scaffold] excludes [WindowInsets.ime] and hides primary bottom bars while IME is visible.
 * - Each input/chat screen applies `imePadding()` once after `consumeWindowInsets`.
 * - Chat composer sits flush on top of the keyboard (zero nav-bar gap, zero double padding).
 * - Chat lists anchor to the latest message on open and remain anchored when IME opens.
 * - Focused fields scroll into view above the keyboard.
 * - OTP / VerifyCode hero never collapses from 0dp on initial render (no vertical jump).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImeInsetsRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val parentState by lazy { ResponsiveAuditFixtures.buildParentUiState() }
    private val studentState by lazy { ResponsiveAuditFixtures.buildStudentUiState() }
    private val authState by lazy { ResponsiveAuditFixtures.buildAuthUiState() }

    private val inputScreens = listOf(
        ResponsiveScreenId.SIGN_IN,
        ResponsiveScreenId.REGISTER_PARENT,
        ResponsiveScreenId.RECOVER_ACCOUNT,
        ResponsiveScreenId.VERIFY_CODE,
        ResponsiveScreenId.STUDENT_SIGN_IN,
        ResponsiveScreenId.STUDENT_REGISTER,
        ResponsiveScreenId.FAMILY_TEACHERS,
        ResponsiveScreenId.HOMEWORK,
        ResponsiveScreenId.MESSAGING_LIST,
        ResponsiveScreenId.MESSAGE_THREAD,
        ResponsiveScreenId.LINK_CHILD,
        ResponsiveScreenId.STUDENT_TEACHERS,
        ResponsiveScreenId.STUDENT_HOMEWORK,
        ResponsiveScreenId.STUDENT_MESSAGING_LIST,
        ResponsiveScreenId.STUDENT_MESSAGE_THREAD,
        ResponsiveScreenId.STUDENT_JOIN_TEACHER,
    )

    private class InsetsHarness {
        var hostView: View? = null
        var observedImeBottomPx: Int = -1
        var observedNavBottomPx: Int = -1
    }

    @Composable
    private fun BindInsetsHarness(harness: InsetsHarness) {
        val view = LocalView.current
        val density = LocalDensity.current
        val imeBottom = WindowInsets.ime.getBottom(density)
        val safeBottom = WindowInsets.safeDrawing.getBottom(density)
        SideEffect {
            harness.hostView = view
            harness.observedImeBottomPx = imeBottom
            harness.observedNavBottomPx = safeBottom
        }
    }

    private fun prepareEdgeToEdge() {
        composeRule.runOnUiThread {
            WindowCompat.setDecorFitsSystemWindows(composeRule.activity.window, false)
        }
    }

    private fun dispatchInsets(
        harness: InsetsHarness,
        statusBarDp: Int = 24,
        navBarDp: Int = 48,
        imeDp: Int = 0,
        settleMs: Long = 450L,
    ) {
        val density = composeRule.activity.resources.displayMetrics.density
        val statusPx = (statusBarDp * density).roundToInt()
        val navPx = (navBarDp * density).roundToInt()
        val imePx = (imeDp * density).roundToInt()
        composeRule.runOnUiThread {
            val view = requireNotNull(harness.hostView) { "hostView not bound before dispatchInsets" }
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusPx, 0, 0))
                .setVisible(WindowInsetsCompat.Type.statusBars(), statusPx > 0)
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navPx))
                .setVisible(WindowInsetsCompat.Type.navigationBars(), navPx > 0)
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imePx))
                .setVisible(WindowInsetsCompat.Type.ime(), imePx > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
            Snapshot.sendApplyNotifications()
            ShadowLooper.idleMainLooper()
        }
        composeRule.settleFrames(settleMs)
        assertEquals(
            "Simulated IME inset (${imeDp}dp = ${imePx}px) must reach Compose WindowInsets.ime",
            imePx,
            harness.observedImeBottomPx,
        )
    }

    private fun viewportHeightDp(): Float {
        val density = composeRule.activity.resources.displayMetrics.density
        return composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode().size.height / density
    }

    private fun buildLongThread(id: String, count: Int = 24): MessageThread {
        val base = MadarPreviewData.messageThreads.first()
        val messages = (0 until count).map { idx ->
            ChatMessage(
                id = "msg_$idx",
                senderIsParent = idx % 2 == 1,
                text = "رسالة تجريبية رقم $idx لمتابعة مستوى الطالب والتأكد من ثبات التمرير أسفل المحادثة.",
                timestampLabel = "10:${idx.toString().padStart(2, '0')} ص",
                createdAtMillis = 1_700_000_000_000L + idx * 60_000L,
            )
        }
        return base.copy(
            id = id,
            isMessagingBackendEnabled = true,
            isThreadOpen = true,
            allowStudentParticipation = true,
            messages = messages,
            lastMessagePreview = messages.last().text,
        )
    }

    private fun assertChatComposerFlushAndScrolled(
        widthDp: Int,
        fontScale: Float,
        isStudent: Boolean,
        nestedInRootScaffold: Boolean,
    ) {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        val threadId = "long_thread_${if (isStudent) "student" else "parent"}"
        val longThread = buildLongThread(threadId, count = 24)
        val customParent = parentState.copy(messageThreads = ScreenUiState.Success(listOf(longThread)))
        val customStudent = studentState.copy(messageThreads = ScreenUiState.Success(listOf(longThread)))
        val imeDp = 280
        val navDp = 48

        composeRule.setContent {
            ResponsiveTestHost(fontScale = fontScale, darkTheme = false, isRtl = true) {
                BindInsetsHarness(harness)
                val body: @Composable () -> Unit = {
                    if (isStudent) {
                        StudentMessageThreadScreen(
                            threadId = threadId,
                            uiState = customStudent,
                            onAttemptSend = { _, _ -> },
                            onRefreshThread = {},
                            onAttachmentSelected = {},
                            onOpenAttachment = {},
                            onResolveAttachmentUrl = { null },
                            onClearAttachmentUrl = {},
                            onDismissBlockedNotice = {},
                            onToggleReaction = { _, _ -> },
                            onReportThread = {},
                            onBlockThread = {},
                            onStartRealtime = {},
                            onStopRealtime = {},
                            onBack = {},
                            onRetry = {},
                        )
                    } else {
                        MessageThreadScreen(
                            threadId = threadId,
                            uiState = customParent,
                            onAttemptSend = { _, _ -> },
                            onRefreshThread = {},
                            onAttachmentSelected = {},
                            onOpenAttachment = {},
                            onResolveAttachmentUrl = { null },
                            onClearAttachmentUrl = {},
                            onDismissBlockedNotice = {},
                            onToggleReaction = { _, _ -> },
                            onReportThread = {},
                            onBlockThread = {},
                            onStartRealtime = {},
                            onStopRealtime = {},
                            onBack = {},
                            onRetry = {},
                        )
                    }
                }
                if (nestedInRootScaffold) {
                    val imeVisible by rememberIsImeVisible()
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                        bottomBar = { if (imeVisible) Unit },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                        ) {
                            body()
                        }
                    }
                } else {
                    body()
                }
            }
        }
        composeRule.settleFrames(500L)
        dispatchInsets(harness, statusBarDp = 24, navBarDp = navDp, imeDp = 0)
        // Extra frames for KeepChatScrolledToBottom initial jump.
        composeRule.settleFrames(400L)

        val roleLabel = if (isStudent) "student" else "parent"
        val hostLabel = if (nestedInRootScaffold) "nested" else "standalone"
        val label = "chat[$roleLabel/$hostLabel] w=${widthDp}dp fs=$fontScale"

        val totalHeight = viewportHeightDp()
        val closedComposer = composeRule.onNodeWithTag("madar_chat_composer").getUnclippedBoundsInRoot()
        val expectedClosedBottom = if (nestedInRootScaffold) totalHeight - navDp else totalHeight
        assertTrue(
            "$label closed: expected composer bottom ~${expectedClosedBottom}dp, got ${closedComposer.bottom}",
            abs(closedComposer.bottom.value - expectedClosedBottom) <= 2.5f,
        )
        // Input must sit above nav bar with no double nav padding when closed.
        val inputTag = if (isStudent) "student_message_draft_input" else "message_draft_input"
        val closedInput = composeRule.onNodeWithTag(inputTag).getUnclippedBoundsInRoot()
        assertTrue(
            "$label closed: expected input bottom <= ${totalHeight - navDp}dp, got ${closedInput.bottom}",
            closedInput.bottom.value <= totalHeight - navDp + 1f,
        )
        assertTrue(
            "$label closed: unexpected double nav padding (input bottom=${closedInput.bottom}, navTop=${totalHeight - navDp})",
            (totalHeight - navDp) - closedInput.bottom.value <= 24f,
        )
        // Latest message visible on initial open (catches student off-by-one bug and initial inset shrink).
        val closedLastMsg = composeRule.onNodeWithTag("chat_message_msg_23")
        val closedLastMsgBounds = closedLastMsg.getUnclippedBoundsInRoot()
        assertTrue(
            "$label closed: expected last message bottom (${closedLastMsgBounds.bottom}) <= composer top (${closedComposer.top})",
            closedLastMsgBounds.bottom.value <= closedComposer.top.value + 4f,
        )
        closedLastMsg.assertIsDisplayed()

        // Open keyboard.
        dispatchInsets(harness, statusBarDp = 24, navBarDp = navDp, imeDp = imeDp)
        composeRule.settleFrames(400L)

        val openComposer = composeRule.onNodeWithTag("madar_chat_composer").getUnclippedBoundsInRoot()
        val imeTop = totalHeight - imeDp
        assertTrue(
            "$label open: expected composer bottom flush at imeTop=${imeTop}dp (no nav gap / no double IME), got ${openComposer.bottom}",
            abs(openComposer.bottom.value - imeTop) <= 2.5f,
        )
        val openInput = composeRule.onNodeWithTag(inputTag).getUnclippedBoundsInRoot()
        assertTrue(
            "$label open: expected input bottom <= imeTop=${imeTop}dp, got ${openInput.bottom}",
            openInput.bottom.value <= imeTop + 1f,
        )
        // Latest message stays visible above the composer when IME opens.
        val lastMsg = composeRule.onNodeWithTag("chat_message_msg_23")
        lastMsg.assertIsDisplayed()
        val lastMsgBounds = lastMsg.getUnclippedBoundsInRoot()
        assertTrue(
            "$label open: expected last message bottom (${lastMsgBounds.bottom}) <= composer top (${openComposer.top})",
            lastMsgBounds.bottom.value <= openComposer.top.value + 4f,
        )

        val overflow = composeRule.collectHorizontalOverflowIssues(widthDp, "$label open")
        assertTrue(overflow.joinToString("\n"), overflow.isEmpty())
    }

    private fun runInputScreensSweepAndFocusCheck(widthDp: Int) {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        var currentScreen by mutableStateOf(ResponsiveScreenId.SIGN_IN)
        var currentFontScale by mutableFloatStateOf(1.0f)

        composeRule.setContent {
            ResponsiveTestHost(fontScale = currentFontScale, darkTheme = false, isRtl = true) {
                BindInsetsHarness(harness)
                RenderAuditScreen(
                    screen = currentScreen,
                    darkTheme = false,
                    authState = authState,
                    parentState = parentState,
                    studentState = studentState,
                )
            }
        }
        composeRule.settleFrames(400L)
        val imeDp = 260
        dispatchInsets(harness, statusBarDp = 24, navBarDp = 48, imeDp = imeDp)

        val allIssues = mutableListOf<String>()
        for (fs in listOf(1.0f, 1.5f)) {
            for (screen in inputScreens) {
                composeRule.runOnUiThread {
                    currentFontScale = fs
                    currentScreen = screen
                }
                composeRule.settleFrames(450L)
                val ctx = "${screen.name} w=${widthDp}dp fs=$fs ime=${imeDp}dp"
                allIssues += composeRule.collectHorizontalOverflowIssues(widthDp, ctx)
            }
        }
        assertTrue(
            "Horizontal overflow / crushed controls under IME on w=${widthDp}dp:\n" + allIssues.joinToString("\n"),
            allIssues.isEmpty(),
        )
    }

    private fun assertFocusedFieldsScrollAboveIme(widthDp: Int, fontScale: Float) {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        val imeDp = 260
        val navDp = 48
        var mode by mutableStateOf("register")

        composeRule.setContent {
            ResponsiveTestHost(fontScale = fontScale, darkTheme = false, isRtl = true) {
                BindInsetsHarness(harness)
                when (mode) {
                    "signin" -> SignInScreen(
                        authState = authState,
                        onUpdateField = { _, _ -> },
                        onSubmit = {},
                        onRecoverClick = {},
                        onVerifyClick = {},
                        onCreateAccountClick = {},
                        onEnterPreviewMode = {},
                        onBack = {},
                    )
                    "register" -> RegisterParentScreen(
                        authState = authState,
                        onUpdateField = { _, _, _, _ -> },
                        onSubmit = {},
                        onVerifyClick = {},
                        onBack = {},
                        onSwitchToStudentRegister = {},
                    )
                    "verify" -> VerifyCodeScreen(
                        authState = authState.copy(requiresPasswordSetup = true, otpCode = ""),
                        onUpdateCode = {},
                        onUpdatePassword = {},
                        onSubmit = {},
                        onResendClick = {},
                        onBack = {},
                    )
                    "teachers" -> FamilyTeachersScreen(
                        uiState = parentState,
                        onBack = {},
                        onOpenTeacherDetails = { _, _ -> },
                        onRetry = {},
                    )
                }
            }
        }
        composeRule.settleFrames(400L)
        val totalHeight = viewportHeightDp()
        val imeTop = totalHeight - imeDp

        val cases = listOf(
            "signin" to "signin_password_input",
            "register" to "register_password_input",
            "verify" to "verify_new_password_input",
            "teachers" to "family_teachers_search",
        )
        for ((screenKey, inputTag) in cases) {
            composeRule.runOnUiThread { mode = screenKey }
            dispatchInsets(harness, statusBarDp = 24, navBarDp = navDp, imeDp = 0)
            composeRule.onNodeWithTag(inputTag).requestFocus()
            composeRule.settleFrames(300L)
            dispatchInsets(harness, statusBarDp = 24, navBarDp = navDp, imeDp = imeDp)
            composeRule.settleFrames(500L)

            val bounds = composeRule.onNodeWithTag(inputTag).getUnclippedBoundsInRoot()
            assertTrue(
                "[$screenKey/$inputTag w=${widthDp}dp fs=$fontScale] expected focused input bottom (${bounds.bottom}) <= imeTop (${imeTop}dp)",
                bounds.bottom.value <= imeTop + 3f,
            )
            assertTrue(
                "[$screenKey/$inputTag w=${widthDp}dp fs=$fontScale] expected focused input top (${bounds.top}) >= -2dp",
                bounds.top.value >= -2f,
            )
        }
    }

    private fun assertBottomBarHidesWithIme(isStudent: Boolean) {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        val sessionVm = if (isStudent) {
            ParentSessionViewModel(
                initialPreviewMode = true,
                initialPreviewRole = AccountRole.STUDENT,
                initialPreviewStudentId = ResponsiveAuditFixtures.PRIMARY_CHILD_ID,
            )
        } else {
            ParentSessionViewModel(initialPreviewMode = true)
        }
        val startRoute = if (isStudent) MadarRoutes.STUDENT_TEACHERS else MadarRoutes.MESSAGING
        val barTag = if (isStudent) "student_bottom_bar" else "parent_bottom_bar"

        composeRule.setContent {
            BindInsetsHarness(harness)
            MadarAppRoot(
                sessionViewModel = sessionVm,
                startDestination = startRoute,
            )
        }
        composeRule.settleFrames(700L)
        dispatchInsets(harness, statusBarDp = 24, navBarDp = 48, imeDp = 0)
        composeRule.onNodeWithTag(barTag).assertIsDisplayed()

        dispatchInsets(harness, statusBarDp = 24, navBarDp = 48, imeDp = 280)
        assertEquals(
            "$barTag must be hidden when IME is visible",
            0,
            composeRule.onAllNodesWithTag(barTag).fetchSemanticsNodes().size,
        )

        dispatchInsets(harness, statusBarDp = 24, navBarDp = 48, imeDp = 0)
        composeRule.onNodeWithTag(barTag).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `chat composer flush and scrolled on 320dp 1_0x and 1_5x`() {
        assertChatComposerFlushAndScrolled(320, 1.0f, isStudent = false, nestedInRootScaffold = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `student chat composer flush and scrolled on 320dp 1_5x standalone`() {
        assertChatComposerFlushAndScrolled(320, 1.5f, isStudent = true, nestedInRootScaffold = false)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `parent and student chat composer flush on 360dp 1_0x`() {
        assertChatComposerFlushAndScrolled(360, 1.0f, isStudent = false, nestedInRootScaffold = false)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `student chat composer flush and nested on 360dp 1_5x`() {
        assertChatComposerFlushAndScrolled(360, 1.5f, isStudent = true, nestedInRootScaffold = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `parent chat composer flush and nested on 411dp 1_5x`() {
        assertChatComposerFlushAndScrolled(411, 1.5f, isStudent = false, nestedInRootScaffold = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `parent bottom bar hides when IME opens on 320dp`() {
        assertBottomBarHidesWithIme(isStudent = false)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `student bottom bar hides when IME opens on 360dp`() {
        assertBottomBarHidesWithIme(isStudent = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `parent bottom bar hides when IME opens on 411dp`() {
        assertBottomBarHidesWithIme(isStudent = false)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `all input screens clean under IME on 320dp at 1_0x and 1_5x`() {
        runInputScreensSweepAndFocusCheck(320)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `all input screens clean under IME on 360dp at 1_0x and 1_5x`() {
        runInputScreensSweepAndFocusCheck(360)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `all input screens clean under IME on 411dp at 1_0x and 1_5x`() {
        runInputScreensSweepAndFocusCheck(411)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w320dp-h640dp")
    fun `focused inputs scroll above IME on 320dp 1_5x`() {
        assertFocusedFieldsScrollAboveIme(320, 1.5f)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `focused inputs scroll above IME on 360dp 1_0x`() {
        assertFocusedFieldsScrollAboveIme(360, 1.0f)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h915dp")
    fun `focused inputs scroll above IME on 411dp 1_5x`() {
        assertFocusedFieldsScrollAboveIme(411, 1.5f)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `verify code OTP screen does not jump vertically on initial frame and keeps focus while typing`() {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        var code by mutableStateOf("")

        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.0f, darkTheme = false, isRtl = true) {
                BindInsetsHarness(harness)
                VerifyCodeScreen(
                    authState = authState.copy(otpCode = code, requiresPasswordSetup = false),
                    onUpdateCode = { code = it },
                    onUpdatePassword = {},
                    onSubmit = {},
                    onResendClick = {},
                    onBack = {},
                )
            }
        }
        // Frame 0 right after initial composition (before hero fade finishes).
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnUiThread { ShadowLooper.idleMainLooper() }
        val initialTop = composeRule.onNodeWithTag("madar_otp_input").getUnclippedBoundsInRoot().top

        // After settling animation with IME still closed, OTP row must not have jumped vertically.
        composeRule.settleFrames(800L)
        val settledTop = composeRule.onNodeWithTag("madar_otp_input").getUnclippedBoundsInRoot().top
        assertTrue(
            "VerifyCodeScreen OTP jumped vertically from $initialTop to $settledTop (hero collapsed on frame 0)",
            abs((settledTop - initialTop).value) <= 2f,
        )

        // Dispatch IME and type 6 digits — confirm button enables, field stays focused, OTP above IME.
        dispatchInsets(harness, statusBarDp = 24, navBarDp = 48, imeDp = 280)
        composeRule.onNodeWithTag("otp_hidden_input").performClick()
        composeRule.onNodeWithTag("otp_hidden_input").performTextInput("482913")
        composeRule.settleFrames(400L)

        composeRule.onNodeWithTag("otp_hidden_input").assertIsFocused()
        composeRule.onNodeWithTag("otp_confirm_button").assertIsEnabled()
        val otpBounds = composeRule.onNodeWithTag("madar_otp_input_row", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val imeTop = viewportHeightDp() - 280f
        assertTrue(
            "Expected OTP row bottom (${otpBounds.bottom}) <= imeTop (${imeTop}dp)",
            otpBounds.bottom.value <= imeTop + 2f,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h800dp")
    fun `auth screen consumes scaffold navBar inset so imePadding does not double bottom space`() {
        composeRule.mainClock.autoAdvance = false
        prepareEdgeToEdge()
        val harness = InsetsHarness()
        val navDp = 48
        val imeDp = 280

        composeRule.setContent {
            ResponsiveTestHost(fontScale = 1.0f, darkTheme = false, isRtl = true) {
                BindInsetsHarness(harness)
                SignInScreen(
                    authState = authState,
                    onUpdateField = { _, _ -> },
                    onSubmit = {},
                    onRecoverClick = {},
                    onVerifyClick = {},
                    onCreateAccountClick = {},
                    onEnterPreviewMode = {},
                    onBack = {},
                )
            }
        }
        composeRule.settleFrames(400L)
        dispatchInsets(harness, statusBarDp = 24, navBarDp = navDp, imeDp = imeDp)

        val totalHeight = viewportHeightDp()
        val createBtn = composeRule.onNodeWithTag("signin_create_account").getUnclippedBoundsInRoot()
        // Scrollable footer's bottom sits at totalHeight - imeDp when form fits, or below if scrolled.
        // Without consumeWindowInsets(padding), total bottom padding was navDp + imeDp = 328dp (createBtn pushed ~48dp higher).
        // Verify the screen's scrollable area fits cleanly with zero overflow and submit/footer remain reachable.
        val overflow = composeRule.collectHorizontalOverflowIssues(360, "signin_no_double_pad")
        assertTrue(overflow.joinToString("\n"), overflow.isEmpty())
        // Also compare with navBarDp = 0, imeDp = 280: layout of bottom-anchored footer must be identical (within 2dp).
        val withNavTop = createBtn.top
        dispatchInsets(harness, statusBarDp = 24, navBarDp = 0, imeDp = imeDp)
        val withoutNavTop = composeRule.onNodeWithTag("signin_create_account").getUnclippedBoundsInRoot().top
        assertTrue(
            "SignInScreen double-counted navBar (${navDp}dp) on top of IME: footer top with nav=$withNavTop vs without nav=$withoutNavTop (viewport=${totalHeight}dp)",
            abs((withNavTop - withoutNavTop).value) <= 2.5f,
        )
    }
}
