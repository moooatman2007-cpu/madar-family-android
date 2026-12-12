package com.example.presentation.screens.messaging

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.MessageAttachment
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun MessagingListScreen(
    uiState: ParentDashboardUiState,
    onOpenThread: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "التواصل مع المدرسين",
                subtitle = "محادثة مستقلة مع كل مدرس حسب الطالب",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("messaging_list_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.messageThreads,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { threads ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (threads.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "لا توجد محادثات",
                            description = "ستظهر هنا قنوات التواصل المستقلة مع مدرسي أبنائك.",
                        )
                    }
                } else {
                    items(threads, key = { it.id }) { thread ->
                        val accent = ext.teacherAccentAt(thread.accentIndex)
                        MadarCard(
                            onClick = { onOpenThread(thread.id) },
                            accentStripColor = accent,
                            modifier = Modifier.testTag("thread_card_${thread.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MadarAvatar(name = thread.teacherName, accentIndex = thread.accentIndex, size = 48.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = thread.teacherName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.navyHeading,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = thread.lastTimestampLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MadarBadge(text = thread.subjectName, tone = MadarBadgeTone.NAVY)
                                        MadarBadge(text = thread.studentName, tone = MadarBadgeTone.NEUTRAL)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = thread.lastMessagePreview,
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

@Composable
fun MessageThreadScreen(
    threadId: String,
    uiState: ParentDashboardUiState,
    onAttemptSend: (String, MessageAttachment?) -> Unit,
    onRefreshThread: (String) -> Unit,
    onAttachmentSelected: (MessageAttachment?) -> Unit,
    onOpenAttachment: (String) -> Unit,
    onClearAttachmentUrl: () -> Unit,
    onDismissBlockedNotice: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val threads = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
    val thread = threads.firstOrNull { it.id == threadId }
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(threadId) {
        onRefreshThread(threadId)
        while (true) {
            delay(5_000)
            onRefreshThread(threadId)
        }
    }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "attachment"
        val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val attachment = bytes?.let { MessageAttachment(name, mime, it.size, it) }
        onAttachmentSelected(attachment)
    }

    LaunchedEffect(uiState.attachmentUrlToOpen) {
        uiState.attachmentUrlToOpen?.let { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
            onClearAttachmentUrl()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = thread?.teacherName ?: "محادثة المدرس",
                subtitle = thread?.let { "${it.subjectName} • ${it.studentName}" },
                showBack = true,
                onBackClick = onBack,
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairline),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    uiState.selectedMessageAttachment?.let { attachment ->
                        Text(
                            text = "مرفق: ${attachment.fileName} (${attachment.byteSize / 1024} ك.ب)",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    IconButton(
                        onClick = { picker.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf")) },
                        enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true && thread.isThreadOpen,
                        modifier = Modifier.testTag("message_attachment_btn"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "إرفاق ملف")
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_draft_input"),
                        placeholder = {
                            Text(
                                if (thread?.isThreadOpen == false) "المحادثة مغلقة" else if (thread?.isMessagingBackendEnabled == true) "اكتب رسالتك هنا..."
                                else "الخدمة غير مفعلة حاليًا (واجهة معاينة)...",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ext.hairlineStrong,
                        ),
                        singleLine = true,
                        enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val text = draft
                                if (thread?.isMessagingBackendEnabled == true && thread.isThreadOpen && text.isNotBlank() && !uiState.isSendingMessage) {
                                    draft = ""
                                }
                                onAttemptSend(text, uiState.selectedMessageAttachment)
                            },
                            enabled = !uiState.isSendingMessage && thread?.isMessagingBackendEnabled == true,
                            modifier = Modifier.testTag("message_send_btn"),
                        ) {
                            if (uiState.isSendingMessage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "إرسال",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }
                }
            }
            }
        },
        modifier = Modifier.testTag("message_thread_screen"),
    ) { padding ->
        if (thread == null) {
            MadarEmptyState(
                title = "المحادثة غير مفعلة بعد",
                description = "هذه القناة مخصصة للتواصل المستقل مع المدرس عند تفعيل خدمة الرسائل من الخادم.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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

                items(thread.messages, key = { it.id }) { msg ->
                    val bubbleShape = if (msg.senderIsParent) {
                        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                    } else {
                        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.senderIsParent) Alignment.Start else Alignment.End,
                    ) {
                        Surface(
                            color = if (msg.senderIsParent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shape = bubbleShape,
                            border = if (msg.senderIsParent) null else BorderStroke(1.dp, ext.hairline),
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (msg.senderIsParent) "أنت" else when (msg.senderRole) {
                                        "STUDENT" -> "الطالب"
                                        "PARENT" -> "ولي الأمر"
                                        else -> "المدرس"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                                if (!msg.attachmentName.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(
                                        color = if (msg.senderIsParent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                        else ext.hairline,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.AttachFile,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            msg.attachmentName,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = if (msg.attachmentPath != null) Modifier.clickable { onOpenAttachment(msg.attachmentPath) } else Modifier,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = buildString {
                                        append(msg.timestampLabel)
                                        if (!msg.deliveryStatusLabel.isNullOrBlank()) append(" • ${msg.deliveryStatusLabel}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.senderIsParent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.messagingBlockedNotice?.let { notice ->
        MadarInfoDialog(
            title = "خدمة المراسلة غير مفعلة بعد",
            message = notice,
            onDismiss = onDismissBlockedNotice,
        )
    }
}
