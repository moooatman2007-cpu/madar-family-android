package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.width
import com.example.core.components.PHASE_A_CHAT_REACTIONS
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageReaction
import com.example.domain.model.MessageThread
import com.example.domain.model.ScreenUiState
import com.example.presentation.screens.messaging.MessageThreadScreen
import com.example.presentation.screens.student.StudentMessageThreadScreen
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.StudentDashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatPhaseAUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleThread(withReaction: Boolean = false): MessageThread = MessageThread(
        id = "thread-a",
        studentId = "s-1",
        studentName = "أحمد",
        teacherId = "t-1",
        teacherName = "أ. سارة",
        subjectName = "الرياضيات",
        accentIndex = 0,
        lastMessagePreview = "مرحبًا",
        lastTimestampLabel = "10:00 ص",
        isMessagingBackendEnabled = true,
        isThreadOpen = true,
        messages = listOf(
            ChatMessage(
                id = "msg-text-1",
                senderIsParent = true,
                text = "السلام عليكم",
                timestampLabel = "10:00 ص",
                senderRole = "PARENT",
                createdAtMillis = 1_765_706_400_000L,
                reactions = if (withReaction) listOf(MessageReaction("👍", 2, reactedByMe = true)) else emptyList(),
            ),
            ChatMessage(
                id = "msg-teacher-2",
                senderIsParent = false,
                text = "وعليكم السلام ورحمة الله وبركاته، هذه رسالة طويلة لاختبار الحد الأقصى لعرض الفقاعة في شاشة المحادثة داخل تطبيق مدار.",
                timestampLabel = "10:01 ص",
                senderRole = "TEACHER",
                createdAtMillis = 1_765_706_460_000L,
            ),
            ChatMessage(
                id = "msg-file-3",
                senderIsParent = false,
                text = "مرفق",
                timestampLabel = "10:02 ص",
                attachmentName = "homework.pdf",
                attachmentPath = "thread-a/t-1/homework.pdf",
                attachmentMimeType = "application/pdf",
                senderRole = "TEACHER",
                createdAtMillis = 1_765_706_520_000L,
            ),
            ChatMessage(
                id = "msg-voice-4",
                senderIsParent = true,
                text = "رسالة صوتية",
                timestampLabel = "10:03 ص",
                attachmentName = "voice.m4a",
                attachmentPath = "thread-a/p-1/voice.m4a",
                attachmentMimeType = "audio/mp4",
                senderRole = "PARENT",
                createdAtMillis = 1_765_706_580_000L,
            ),
            ChatMessage(
                id = "msg-image-5",
                senderIsParent = false,
                text = "مرفق",
                timestampLabel = "10:04 ص",
                attachmentName = "board.png",
                attachmentPath = "thread-a/t-1/board.png",
                attachmentMimeType = "image/png",
                senderRole = "TEACHER",
                createdAtMillis = 1_765_706_640_000L,
            ),
        ),
    )

    private fun scrollToMessage(messageId: String) {
        composeRule.onNodeWithTag("chat_messages_list")
            .performScrollToNode(hasTestTag("chat_message_$messageId"))
    }

    @Test
    fun parentChatHidesRoleLabelsAndPlaceholdersSizesBubblesAndIgnoresTapOrDoubleTap() {
        val thread = sampleThread(withReaction = false)
        composeRule.setContent {
            MadarTheme {
                MessageThreadScreen(
                    threadId = thread.id,
                    uiState = ParentDashboardUiState(messageThreads = ScreenUiState.Success(listOf(thread))),
                    onAttemptSend = { _, _ -> },
                    onRefreshThread = {},
                    onAttachmentSelected = {},
                    onOpenAttachment = {},
                    onResolveAttachmentUrl = { path -> "https://example.test/$path" },
                    onClearAttachmentUrl = {},
                    onDismissBlockedNotice = {},
                    onToggleReaction = { _, _ -> },
                    onStartRealtime = {},
                    onStopRealtime = {},
                    onBack = {},
                )
            }
        }

        // Verify placeholders, role labels, and permanent emoji row never render.
        composeRule.onAllNodesWithText("أنت").assertCountEquals(0)
        composeRule.onAllNodesWithText("المدرس").assertCountEquals(0)
        composeRule.onAllNodesWithText("مرفق").assertCountEquals(0)
        composeRule.onAllNodesWithText("رسالة صوتية").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        scrollToMessage("msg-text-1")
        composeRule.onAllNodesWithText("أنت").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chat_reaction_badge_msg-text-1").assertCountEquals(0)

        // Short bubble must wrap content (< 65% of row width).
        val shortRowWidth = composeRule.onNodeWithTag("chat_message_row_msg-text-1")
            .getUnclippedBoundsInRoot().width
        val shortBubbleWidth = composeRule.onNodeWithTag("chat_message_msg-text-1")
            .getUnclippedBoundsInRoot().width
        assertTrue(
            "Expected compact short bubble ($shortBubbleWidth) < 65% of row ($shortRowWidth)",
            shortBubbleWidth.value < shortRowWidth.value * 0.65f,
        )

        // Normal click and double click must NOT open any emoji picker.
        composeRule.onNodeWithTag("chat_message_msg-text-1").performClick()
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        composeRule.onNodeWithTag("chat_message_msg-text-1").performTouchInput { doubleClick() }
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        // Long bubble must stay capped at <= 80% of row width.
        scrollToMessage("msg-teacher-2")
        val longRowWidth = composeRule.onNodeWithTag("chat_message_row_msg-teacher-2")
            .getUnclippedBoundsInRoot().width
        val longBubbleWidth = composeRule.onNodeWithTag("chat_message_msg-teacher-2")
            .getUnclippedBoundsInRoot().width
        assertTrue(
            "Expected long bubble ($longBubbleWidth) <= 80% of row ($longRowWidth)",
            longBubbleWidth.value <= longRowWidth.value * 0.805f,
        )
    }

    @Test
    fun parentChatLongPressWorksOnTextFileAudioAndImageAndDismissesViaSelectOutsideAndBack() {
        val thread = sampleThread(withReaction = true)
        var pickedReaction: Pair<String, String>? = null
        composeRule.setContent {
            MadarTheme {
                MessageThreadScreen(
                    threadId = thread.id,
                    uiState = ParentDashboardUiState(messageThreads = ScreenUiState.Success(listOf(thread))),
                    onAttemptSend = { _, _ -> },
                    onRefreshThread = {},
                    onAttachmentSelected = {},
                    onOpenAttachment = {},
                    onResolveAttachmentUrl = { path -> "https://example.test/$path" },
                    onClearAttachmentUrl = {},
                    onDismissBlockedNotice = {},
                    onToggleReaction = { id, emoji -> pickedReaction = id to emoji },
                    onStartRealtime = {},
                    onStopRealtime = {},
                    onBack = {},
                )
            }
        }

        // Only the message that already has a reaction shows the compact badge.
        scrollToMessage("msg-text-1")
        composeRule.onNodeWithTag("chat_reaction_badge_msg-text-1").assertIsDisplayed()

        // 1) Long press on text opens reaction bar, selecting ❤️ calls toggle & dismisses.
        scrollToMessage("msg-teacher-2")
        composeRule.onAllNodesWithTag("chat_reaction_badge_msg-teacher-2").assertCountEquals(0)
        composeRule.onNodeWithTag("chat_message_msg-teacher-2").performTouchInput { longClick() }
        composeRule.onNodeWithTag("chat_reaction_bar").assertIsDisplayed()
        PHASE_A_CHAT_REACTIONS.forEach { emoji ->
            composeRule.onNodeWithTag("chat_reaction_option_$emoji").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("chat_reaction_option_❤️").performClick()
        assertEquals("msg-teacher-2" to "❤️", pickedReaction)
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        // 2) Long press directly on PDF/file attachment opens bar; tapping outside scrim dismisses.
        scrollToMessage("msg-file-3")
        composeRule.onNodeWithTag("chat_attachment_msg-file-3").performTouchInput { longClick() }
        composeRule.onNodeWithTag("chat_reaction_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_reaction_overlay").performTouchInput { click(Offset(8f, 8f)) }
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        // 3) Long press directly on Audio player attachment opens bar; system Back dismisses without closing screen.
        scrollToMessage("msg-voice-4")
        composeRule.onAllNodesWithText("رسالة صوتية").assertCountEquals(0)
        composeRule.onNodeWithTag("chat_attachment_msg-voice-4").performTouchInput { longClick() }
        composeRule.onNodeWithTag("chat_reaction_bar").assertIsDisplayed()
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)
        composeRule.onNodeWithTag("message_thread_screen").assertIsDisplayed()

        // 4) Long press directly on Image attachment opens bar; selecting 👍 calls toggle.
        scrollToMessage("msg-image-5")
        composeRule.onAllNodesWithText("مرفق").assertCountEquals(0)
        composeRule.onNodeWithTag("chat_attachment_msg-image-5").performTouchInput { longClick() }
        composeRule.onNodeWithTag("chat_reaction_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_reaction_option_👍").performClick()
        assertEquals("msg-image-5" to "👍", pickedReaction)
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)
    }

    @Test
    fun studentChatSupportsLongPressReactionOverlayInDarkThemeAndHidesPermanentEmojiRow() {
        val thread = sampleThread(withReaction = true)
        var pickedReaction: Pair<String, String>? = null
        composeRule.setContent {
            MadarTheme(darkTheme = true) {
                StudentMessageThreadScreen(
                    threadId = thread.id,
                    uiState = StudentDashboardUiState(messageThreads = ScreenUiState.Success(listOf(thread))),
                    onAttemptSend = { _, _ -> },
                    onRefreshThread = {},
                    onAttachmentSelected = {},
                    onOpenAttachment = {},
                    onResolveAttachmentUrl = { path -> "https://example.test/$path" },
                    onClearAttachmentUrl = {},
                    onDismissBlockedNotice = {},
                    onToggleReaction = { id, emoji -> pickedReaction = id to emoji },
                    onStartRealtime = {},
                    onStopRealtime = {},
                    onBack = {},
                )
            }
        }

        composeRule.onAllNodesWithText("أنت").assertCountEquals(0)
        composeRule.onAllNodesWithText("المدرس").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)

        scrollToMessage("msg-text-1")
        composeRule.onNodeWithTag("chat_reaction_badge_msg-text-1").assertIsDisplayed()

        scrollToMessage("msg-teacher-2")
        composeRule.onNodeWithTag("chat_message_msg-teacher-2").performTouchInput { longClick() }
        composeRule.onNodeWithTag("chat_reaction_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_reaction_option_👏").performClick()
        assertEquals("msg-teacher-2" to "👏", pickedReaction)
        composeRule.onAllNodesWithTag("chat_reaction_bar").assertCountEquals(0)
    }
}
