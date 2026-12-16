package com.example.presentation.screens.messaging

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.geometry.Rect
import com.example.core.components.Avatar
import com.example.core.components.KeepChatScrolledToBottom
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChatComposer
import com.example.core.components.MadarChatDateHeader
import com.example.core.components.MadarChatMessageBubble
import com.example.core.components.MadarChatReactionOverlay
import com.example.core.components.MadarChatTopBar
import com.example.core.components.MadarVoiceRecorder
import com.example.core.components.Madar3DIcon
import com.example.core.components.loadMessageAttachment
import com.example.core.components.MadarSearchBar
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.MadarChatTimeFormatter
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageAttachment
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessagingListScreen(
    uiState: ParentDashboardUiState,
    onOpenThread: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    showBack: Boolean = false,
) {
    BackHandler(enabled = showBack, onBack = onBack)
    val ext = MadarThemeTokens.colors
    var search by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("messaging_list_screen"),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showBack) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        shadowElevation = 0.dp,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(MadarSizes.minTouchTarget)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التواصل مع المدرسين",
                        style = MadarTextScale.Display,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "محادثة مستقلة مع كل مدرس حسب الطالب",
                        style = MadarTextScale.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            MadarScreenStateView(
                state = uiState.messageThreads,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize(),
            ) { threads ->
                val visibleThreads = threads.filter { thread ->
                    search.isBlank() ||
                        thread.teacherName.contains(search, ignoreCase = true) ||
                        thread.subjectName.contains(search, ignoreCase = true) ||
                        thread.studentName.contains(search, ignoreCase = true) ||
                        thread.lastMessagePreview.contains(search, ignoreCase = true)
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "parent_chat_search") {
                        MadarSearchBar(
                            query = search,
                            onQueryChange = { search = it },
                            placeholder = "ابحث باسم المدرس أو الطالب أو الرسالة...",
                            tag = "parent_chat_search",
                        )
                    }
                    if (threads.isEmpty()) {
                        item {
                            MadarEmptyState(
                                title = "لا توجد محادثات",
                                description = "ستظهر هنا قنوات التواصل المستقلة مع مدرسي أبنائك.",
                            )
                        }
                    } else if (visibleThreads.isEmpty()) {
                        item {
                            MadarEmptyState(
                                title = "لا توجد نتائج مطابقة",
                                description = "جرّب البحث باسم المدرس أو الطالب أو المادة.",
                                showIllustration = false,
                            )
                        }
                    } else {
                        items(visibleThreads, key = { it.id }) { thread ->
                            MadarCard(
                                onClick = { onOpenThread(thread.id) },
                                shape = RoundedCornerShape(22.dp),
                                accentStripColor = null,
                                modifier = Modifier.testTag("thread_card_${thread.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Avatar(
                                        name = thread.teacherName,
                                        accentIndex = thread.accentIndex,
                                        size = 48.dp,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        borderColor = Color.Transparent,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = thread.teacherName,
                                                style = MadarTextScale.Title,
                                                color = ext.navyHeading,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = thread.lastTimestampLabel,
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            MadarBadge(text = thread.subjectName, tone = MadarBadgeTone.NEUTRAL)
                                            MadarBadge(text = thread.studentName, tone = MadarBadgeTone.NEUTRAL)
                                            MadarBadge(
                                                text = if (!thread.isMessagingBackendEnabled) "قيد التفعيل" else if (thread.isThreadOpen) "مفتوحة" else "مغلقة",
                                                tone = if (thread.isMessagingBackendEnabled && thread.isThreadOpen) MadarBadgeTone.POSITIVE else MadarBadgeTone.WARNING,
                                            )
                                        }
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = thread.lastMessagePreview.ifBlank { "ابدأ المحادثة مع المدرس" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MadarChatSafetyActions(
    onReportThread: () -> Unit,
    onBlockThread: () -> Unit,
) {
    var showReportConfirmation by remember { mutableStateOf(false) }
    var showBlockConfirmation by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "أدوات السلامة والخصوصية",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = { showReportConfirmation = true }) {
                Text("الإبلاغ عن المحادثة")
            }
            TextButton(onClick = { showBlockConfirmation = true }) {
                Text("حظر المحادثة")
            }
        }
    }

    if (showReportConfirmation) {
        AlertDialog(
            onDismissRequest = { showReportConfirmation = false },
            title = { Text("إرسال بلاغ سلامة") },
            text = { Text("سيصل البلاغ إلى فريق المراجعة مع ربطه بالمحادثة. لن يظهر البلاغ للطرف الآخر.") },
            confirmButton = {
                TextButton(onClick = {
                    showReportConfirmation = false
                    onReportThread()
                }) { Text("إرسال البلاغ") }
            },
            dismissButton = {
                TextButton(onClick = { showReportConfirmation = false }) { Text("إلغاء") }
            },
        )
    }

    if (showBlockConfirmation) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmation = false },
            title = { Text("حظر وإغلاق المحادثة") },
            text = { Text("سيتم إغلاق المحادثة ومنع إرسال الرسائل ورفع مرفقات جديدة من أطراف الأسرة حتى مراجعة البلاغ من المسؤول المختص.") },
            confirmButton = {
                TextButton(onClick = {
                    showBlockConfirmation = false
                    onBlockThread()
                }) { Text("حظر المحادثة") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmation = false }) { Text("رجوع") }
            },
        )
    }
}


@Composable
fun MessageThreadScreen(
    threadId: String,
    uiState: ParentDashboardUiState,
    onAttemptSend: (String, MessageAttachment?) -> Unit,
    onRefreshThread: (String) -> Unit,
    onAttachmentSelected: (MessageAttachment?) -> Unit,
    onOpenAttachment: (String) -> Unit,
    onResolveAttachmentUrl: suspend (String) -> String? = { null },
    onClearAttachmentUrl: () -> Unit,
    onDismissBlockedNotice: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onReportThread: () -> Unit = {},
    onBlockThread: () -> Unit = {},
    onStartRealtime: (String) -> Unit,
    onStopRealtime: (String) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = { onRefreshThread(threadId) },
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val threads = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
    val thread = threads.firstOrNull { it.id == threadId }
    var draft by remember(threadId) { mutableStateOf("") }
    var pendingDraft by remember { mutableStateOf<String?>(null) }
    var messageCountAtSubmit by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val messages = thread?.messages.orEmpty()
    val messageCount = messages.size
    var reactionTargetId by remember(threadId) { mutableStateOf<String?>(null) }
    var reactionTargetBounds by remember(threadId) { mutableStateOf<Rect?>(null) }
    val reactionTargetMessage = remember(messages, reactionTargetId) {
        reactionTargetId?.let { id -> messages.firstOrNull { it.id == id } }
    }

    val groupedItems = remember(messages) {
        buildParentThreadItems(messages)
    }

    LaunchedEffect(messageCount, thread?.messages?.lastOrNull()?.id, pendingDraft) {
        val pending = pendingDraft ?: return@LaunchedEffect
        val delivered = thread?.messages
            ?.drop(messageCountAtSubmit)
            ?.any { it.senderIsParent && it.text == pending && !it.id.startsWith("local-") } == true
        if (delivered) {
            if (draft.trim() == pending) draft = ""
            pendingDraft = null
        }
    }

    LaunchedEffect(uiState.isSendingMessage, uiState.messagingBlockedNotice) {
        if (!uiState.isSendingMessage &&
            uiState.messagingBlockedNotice?.startsWith("تم حفظ الرسالة") == true
        ) {
            if (draft.trim() == pendingDraft) draft = ""
            pendingDraft = null
        }
    }

    val noticeCount = (if (thread?.isMessagingBackendEnabled == false) 1 else 0) +
        (if (thread?.isThreadOpen == false) 1 else 0)
    val lastItemIndex = if (groupedItems.isNotEmpty()) groupedItems.size + noticeCount - 1 else -1
    KeepChatScrolledToBottom(
        listState = listState,
        threadId = threadId,
        lastItemIndex = lastItemIndex,
    )

    LaunchedEffect(threadId) {
        onRefreshThread(threadId)
        onStartRealtime(threadId)
        while (true) {
            delay(30_000)
            onRefreshThread(threadId)
        }
    }
    DisposableEffect(threadId) {
        onDispose { onStopRealtime(threadId) }
    }
    val context = LocalContext.current
    val recorder = remember(context) { MadarVoiceRecorder(context) }
    var isRecording by remember(threadId) { mutableStateOf(false) }
    val recordPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching { recorder.start(); isRecording = true }
                .onFailure { Toast.makeText(context, "تعذر بدء التسجيل الصوتي.", Toast.LENGTH_SHORT).show() }
        } else {
            Toast.makeText(context, "اسمح باستخدام الميكروفون لتسجيل رسالة صوتية.", Toast.LENGTH_SHORT).show()
        }
    }
    val toggleVoiceRecording: () -> Unit = {
        if (isRecording) {
            val voice = recorder.stop()
            isRecording = false
            if (voice != null) onAttachmentSelected(voice)
            else Toast.makeText(context, "التسجيل قصير جدًا أو تعذر حفظه.", Toast.LENGTH_SHORT).show()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            runCatching { recorder.start(); isRecording = true }
                .onFailure { Toast.makeText(context, "تعذر بدء التسجيل الصوتي.", Toast.LENGTH_SHORT).show() }
        } else {
            recordPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(recorder) {
        onDispose { recorder.cancel() }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val attachment = runCatching { loadMessageAttachment(context, uri) }.getOrNull()
        if (attachment != null) onAttachmentSelected(attachment)
    }

    LaunchedEffect(uiState.attachmentUrlToOpen) {
        uiState.attachmentUrlToOpen?.let { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
            onClearAttachmentUrl()
        }
    }

    var showSafetyMenu by remember { mutableStateOf(false) }
    var showReportConfirmation by remember { mutableStateOf(false) }
    var showBlockConfirmation by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                MadarChatTopBar(
                    title = thread?.teacherName ?: "محادثة المدرس",
                    subtitle = thread?.let { "${it.subjectName} • ${it.studentName}" } ?: "قناة تواصل مستقلة",
                    accentIndex = thread?.accentIndex ?: 0,
                    isBackendEnabled = thread?.isMessagingBackendEnabled == true,
                    isThreadOpen = thread?.isThreadOpen == true,
                    onBack = onBack,
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showSafetyMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_safety_menu_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "خيارات المحادثة",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = showSafetyMenu,
                                onDismissRequest = { showSafetyMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("الإبلاغ عن المحادثة") },
                                    onClick = {
                                        showSafetyMenu = false
                                        showReportConfirmation = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("حظر المحادثة", color = ext.error) },
                                    onClick = {
                                        showSafetyMenu = false
                                        showBlockConfirmation = true
                                    },
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                MadarChatComposer(
                    draft = draft,
                    onDraftChange = { draft = it },
                    attachmentName = uiState.selectedMessageAttachment?.fileName,
                    attachmentSizeLabel = uiState.selectedMessageAttachment?.let { "${(it.byteSize + 1023) / 1024} ك.ب" },
                    onPickAttachment = {
                        picker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf", "audio/*", "video/mp4", "video/webm"))
                    },
                    onClearAttachment = { onAttachmentSelected(null) },
                    onSend = {
                        val messageText = draft.trim().ifBlank {
                            if (uiState.selectedMessageAttachment?.isAudio == true) "رسالة صوتية" else "مرفق"
                        }
                        if (draft.isNotBlank() || uiState.selectedMessageAttachment != null) {
                            pendingDraft = messageText
                            messageCountAtSubmit = messageCount
                            onAttemptSend(messageText, uiState.selectedMessageAttachment)
                        }
                    },
                    isThreadWritable = thread?.let { it.isMessagingBackendEnabled && it.isThreadOpen } == true,
                    isSending = uiState.isSendingMessage,
                    placeholder = when {
                        thread == null && uiState.messageThreads is ScreenUiState.Loading -> "جارٍ تحميل المحادثة..."
                        thread == null -> "المحادثة غير متاحة حاليًا"
                        !thread.isThreadOpen -> "المحادثة مغلقة"
                        thread.isMessagingBackendEnabled -> "اكتب رسالتك هنا..."
                        else -> "المراسلة غير مفعلة حاليًا"
                    },
                    inputTag = "message_draft_input",
                    attachmentTag = "message_attachment_btn",
                    sendTag = "message_send_btn",
                    onRecordVoice = toggleVoiceRecording,
                    isRecording = isRecording,
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("message_thread_screen"),
        ) { padding ->
            if (thread == null) {
                if (uiState.messageThreads is ScreenUiState.Success) {
                    MadarEmptyState(
                        title = "المحادثة غير متاحة",
                        description = "تعذر العثور على هذه القناة أو لم يتم تفعيلها بعد.",
                        actionLabel = "إعادة المحاولة",
                        onActionClick = onRetry,
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    MadarScreenStateView(
                        state = uiState.messageThreads,
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {}
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .testTag("chat_messages_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (thread.isMessagingBackendEnabled.not()) {
                        item(key = "thread_notice") {
                            MadarEditorialBand {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MadarBadge(text = "خدمة غير مفعلة", tone = MadarBadgeTone.WARNING)
                                    Text(
                                        text = "محادثة مستقلة بين ولي الأمر و${thread.teacherName} (${thread.studentName})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.navyHeading,
                                    )
                                }
                            }
                        }
                    }

                    if (!thread.isThreadOpen) {
                        item(key = "closed_thread_notice") {
                            MadarEditorialBand(
                                containerColor = ext.amberContainer,
                                shape = MadarThemeTokens.shapes.hairlineBlock,
                            ) {
                                MadarBadge(text = "المحادثة مغلقة", tone = MadarBadgeTone.WARNING)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "يمكنك قراءة الرسائل السابقة، لكن لا يمكن إرسال رد جديد في هذه المحادثة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.onAmberContainer,
                                )
                            }
                        }
                    }

                    if (messageCount == 0) {
                        item(key = "empty_message_thread") {
                            MadarEditorialBand(
                                containerColor = ext.infoContainer,
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Madar3DIcon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        size = 42.dp,
                                        tone = MadarBadgeTone.INFO,
                                        contentDescription = "بداية المحادثة",
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("ابدأ تواصلك مع المدرس", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                        Text("اكتب رسالتك الأولى من الأسفل، وستظهر الردود هنا.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    } else {
                        items(groupedItems, key = { it.key }) { item ->
                            when (item) {
                                is ParentThreadListItem.DateHeader -> {
                                    MadarChatDateHeader(label = item.label)
                                }
                                is ParentThreadListItem.Message -> {
                                    MadarChatMessageBubble(
                                        message = item.message,
                                        ownBubbleColor = MaterialTheme.colorScheme.primary,
                                        ownContentColor = MaterialTheme.colorScheme.onPrimary,
                                        isFirstInGroup = item.isFirstInGroup,
                                        onOpenAttachment = onOpenAttachment,
                                        onResolveAttachmentUrl = onResolveAttachmentUrl,
                                        onLongPressMessage = { msg, bounds ->
                                            reactionTargetId = msg.id
                                            reactionTargetBounds = bounds
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MadarChatReactionOverlay(
            targetMessage = reactionTargetMessage,
            targetBoundsInRoot = reactionTargetBounds,
            onSelectReaction = onToggleReaction,
            onDismiss = {
                reactionTargetId = null
                reactionTargetBounds = null
            },
        )
    }

    uiState.messagingBlockedNotice?.let { notice ->
        MadarInfoDialog(
            title = "خدمة المراسلة غير مفعلة بعد",
            message = notice,
            onDismiss = onDismissBlockedNotice,
        )
    }

    if (showReportConfirmation) {
        AlertDialog(
            onDismissRequest = { showReportConfirmation = false },
            title = { Text("إرسال بلاغ سلامة") },
            text = { Text("سيصل البلاغ إلى فريق المراجعة مع ربطه بالمحادثة. لن يظهر البلاغ للطرف الآخر.") },
            confirmButton = {
                TextButton(onClick = {
                    showReportConfirmation = false
                    onReportThread()
                }) { Text("إرسال البلاغ") }
            },
            dismissButton = {
                TextButton(onClick = { showReportConfirmation = false }) { Text("إلغاء") }
            },
        )
    }

    if (showBlockConfirmation) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmation = false },
            title = { Text("حظر وإغلاق المحادثة") },
            text = { Text("سيتم إغلاق المحادثة ومنع إرسال الرسائل ورفع مرفقات جديدة من أطراف الأسرة حتى مراجعة البلاغ من المسؤول المختص.") },
            confirmButton = {
                TextButton(onClick = {
                    showBlockConfirmation = false
                    onBlockThread()
                }) { Text("حظر المحادثة") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmation = false }) { Text("رجوع") }
            },
        )
    }
}

private sealed interface ParentThreadListItem {
    val key: String

    data class DateHeader(
        override val key: String,
        val label: String,
    ) : ParentThreadListItem

    data class Message(
        val message: ChatMessage,
        val isFirstInGroup: Boolean,
    ) : ParentThreadListItem {
        override val key: String = "msg_${message.id}"
    }
}

private fun buildParentThreadItems(messages: List<ChatMessage>): List<ParentThreadListItem> {
    if (messages.isEmpty()) return emptyList()
    val result = ArrayList<ParentThreadListItem>(messages.size + 4)
    var previous: ChatMessage? = null
    for (msg in messages) {
        val currentDay = MadarChatTimeFormatter.localDayKey(msg.createdAtMillis)
        val previousDay = previous?.let { MadarChatTimeFormatter.localDayKey(it.createdAtMillis) } ?: -1
        val showHeader = msg.createdAtMillis > 0L && (previous == null || previousDay != currentDay)
        if (showHeader) {
            val label = MadarChatTimeFormatter.formatDateSeparatorLabel(msg.createdAtMillis)
            if (label.isNotBlank()) {
                result += ParentThreadListItem.DateHeader(
                    key = "date_${currentDay}_${msg.id}",
                    label = label,
                )
            }
        }
        val isFirstInGroup = showHeader || !MadarChatTimeFormatter.isGroupedWithPrevious(previous, msg)
        result += ParentThreadListItem.Message(message = msg, isFirstInGroup = isFirstInGroup)
        previous = msg
    }
    return result
}
