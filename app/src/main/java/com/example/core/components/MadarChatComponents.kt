package com.example.core.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageAttachment
import com.example.domain.model.MessageReaction
import java.io.ByteArrayOutputStream

@Composable
fun MadarChatTopBar(
    title: String,
    subtitle: String,
    accentIndex: Int,
    isBackendEnabled: Boolean,
    isThreadOpen: Boolean,
    onBack: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, ext.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
            }
            MadarAvatar(name = title, accentIndex = accentIndex, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.navyHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MadarBadge(
                text = when {
                    !isBackendEnabled -> "قيد التفعيل"
                    !isThreadOpen -> "مغلقة"
                    else -> "مفتوحة"
                },
                tone = when {
                    !isBackendEnabled || !isThreadOpen -> MadarBadgeTone.WARNING
                    else -> MadarBadgeTone.POSITIVE
                },
                showDot = true,
            )
        }
    }
}

@Composable
fun MadarChatMessageBubble(
    message: ChatMessage,
    ownBubbleColor: Color,
    ownContentColor: Color,
    onOpenAttachment: (String) -> Unit,
    onToggleReaction: ((String, String) -> Unit)? = null,
) {
    val isOwn = message.senderIsParent
    val ext = MadarThemeTokens.colors
    val roleLabel = if (isOwn) "أنت" else when (message.senderRole) {
        "PARENT" -> "ولي الأمر"
        "STUDENT" -> "الطالب"
        else -> "المدرس"
    }
    val bubbleShape = if (isOwn) {
        RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    }
    val bubbleModifier = Modifier
        .widthIn(max = 320.dp)
        .shadow(4.dp, bubbleShape)
        .clip(bubbleShape)
        .then(
            if (isOwn) {
                Modifier.background(
                    Brush.linearGradient(
                        colors = listOf(ownBubbleColor, ownBubbleColor.copy(alpha = 0.88f)),
                    ),
                )
            } else {
                Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, bubbleShape)
            },
        )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_${message.id}"),
        horizontalAlignment = if (isOwn) Alignment.Start else Alignment.End,
    ) {
        Column(
            modifier = bubbleModifier.padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isOwn) ownContentColor.copy(alpha = 0.78f) else MaterialTheme.colorScheme.secondary,
            )
            if (message.text.isNotBlank()) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOwn) ownContentColor else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (!message.attachmentName.isNullOrBlank()) {
                val isVoice = message.attachmentMimeType?.startsWith("audio/") == true
                val isImage = message.attachmentMimeType?.startsWith("image/") == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isOwn) Color.White.copy(alpha = 0.12f)
                            else ext.linenSurface,
                        )
                        .clickable(enabled = !message.attachmentPath.isNullOrBlank()) {
                            message.attachmentPath?.let(onOpenAttachment)
                        }
                        .padding(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isVoice) Icons.Rounded.PlayCircle else Icons.Rounded.AttachFile,
                        contentDescription = if (isVoice) "تشغيل التسجيل الصوتي" else if (isImage) "فتح الصورة" else "فتح المرفق",
                        tint = if (isOwn) ownContentColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isVoice -> "رسالة صوتية"
                                isImage -> "صورة"
                                else -> message.attachmentName
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOwn) ownContentColor else ext.navyHeading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (message.attachmentPath.isNullOrBlank()) {
                                message.deliveryStatusLabel?.takeIf { it.contains("إرسال") || it.contains("الحفظ") } ?: "المرفق غير متاح"
                            } else if (isVoice) "اضغط للاستماع" else "اضغط لفتح المرفق",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwn) ownContentColor.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isVoice) {
                        Text("▶", color = if (isOwn) ownContentColor else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (onToggleReaction != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "👏").forEach { emoji ->
                        val active = message.reactions.firstOrNull { it.emoji == emoji }?.reactedByMe == true
                        Surface(
                            onClick = { onToggleReaction(message.id, emoji) },
                            enabled = true,
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else ext.linenSurface,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else ext.hairline),
                        ) {
                            Text(
                                text = emoji,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (message.reactions.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        message.reactions.forEach { reaction ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (reaction.reactedByMe) MaterialTheme.colorScheme.primaryContainer else ext.linenSurface,
                                border = BorderStroke(1.dp, ext.hairline),
                            ) {
                                Text(
                                    text = "${reaction.emoji} ${reaction.count}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val footer = buildString {
                    append(message.timestampLabel)
                    if (!message.deliveryStatusLabel.isNullOrBlank()) {
                        append(" • ")
                        append(message.deliveryStatusLabel)
                    }
                }
                Text(
                    text = footer,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOwn) ownContentColor.copy(alpha = 0.76f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun MadarChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    attachmentName: String?,
    attachmentSizeLabel: String?,
    onPickAttachment: () -> Unit,
    onClearAttachment: () -> Unit,
    onSend: () -> Unit,
    isThreadWritable: Boolean,
    isSending: Boolean,
    placeholder: String,
    inputTag: String,
    attachmentTag: String,
    sendTag: String,
    onRecordVoice: (() -> Unit)? = null,
    isRecording: Boolean = false,
    voiceTag: String = "chat_voice_btn",
) {
    val ext = MadarThemeTokens.colors
    val canEdit = isThreadWritable && !isSending
    val canSend = canEdit && !isRecording && (draft.isNotBlank() || !attachmentName.isNullOrBlank())
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, ext.hairline),
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!attachmentName.isNullOrBlank()) {
                Surface(
                    color = ext.linenSurface,
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.dp, ext.hairline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Madar3DIcon(
                            imageVector = Icons.Rounded.AttachFile,
                            size = 32.dp,
                            tone = MadarBadgeTone.INFO,
                            animated = false,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachmentName,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.navyHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = attachmentSizeLabel.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onClearAttachment, enabled = canEdit) {
                            Icon(Icons.Rounded.Close, contentDescription = "إزالة المرفق")
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = ext.linenSurface,
                    shape = RoundedCornerShape(17.dp),
                    border = BorderStroke(1.dp, ext.hairline),
                ) {
                    IconButton(
                        onClick = onPickAttachment,
                        enabled = canEdit,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag(attachmentTag),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "إرفاق صورة أو ملف")
                    }
                }
                if (onRecordVoice != null) {
                    Surface(
                        color = if (isRecording) MaterialTheme.colorScheme.errorContainer else ext.linenSurface,
                        shape = RoundedCornerShape(17.dp),
                        border = BorderStroke(1.dp, if (isRecording) MaterialTheme.colorScheme.error else ext.hairline),
                    ) {
                        IconButton(
                            onClick = onRecordVoice,
                            enabled = isThreadWritable && (!isSending || isRecording),
                            modifier = Modifier.size(50.dp).testTag(voiceTag),
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (isRecording) "إنهاء التسجيل الصوتي" else "تسجيل رسالة صوتية",
                                tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(inputTag),
                    placeholder = { Text(placeholder) },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairlineStrong,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    minLines = 1,
                    maxLines = 4,
                    enabled = canEdit,
                )
                Surface(
                    color = if (canSend) MaterialTheme.colorScheme.primary else ext.hairlineStrong,
                    shape = RoundedCornerShape(17.dp),
                ) {
                    IconButton(
                        onClick = onSend,
                        enabled = canSend,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag(sendTag),
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(21.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "إرسال الرسالة",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (isRecording) {
                Text(
                    text = "جارٍ تسجيل الرسالة الصوتية… اضغط زر الميكروفون لإنهاء التسجيل",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            if (!isThreadWritable) {
                Text(
                    text = "هذه المحادثة للقراءة فقط حاليًا.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

fun loadMessageAttachment(context: Context, uri: Uri): MessageAttachment? {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri).orEmpty().lowercase()
    var fileName = "attachment"
    var advertisedSize = -1L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) advertisedSize = cursor.getLong(sizeIndex)
        }
    }
    if (advertisedSize > MessageAttachment.MAX_BYTES) {
        return MessageAttachment(fileName, mimeType, MessageAttachment.MAX_BYTES + 1, byteArrayOf())
    }

    val input = resolver.openInputStream(uri) ?: return null
    val output = ByteArrayOutputStream()
    input.use { stream ->
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            if (total > MessageAttachment.MAX_BYTES) {
                return MessageAttachment(fileName, mimeType, MessageAttachment.MAX_BYTES + 1, byteArrayOf())
            }
            output.write(buffer, 0, count)
        }
    }
    val content = output.toByteArray()
    return MessageAttachment(fileName, mimeType, content.size, content)
}
