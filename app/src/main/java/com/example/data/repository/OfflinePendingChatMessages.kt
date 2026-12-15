package com.example.data.repository

import com.example.data.MadarOfflineCache
import com.example.data.MadarOfflineOutbox
import com.example.data.OfflineMutationPayload
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageThread
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Restores locally queued chat messages into the visible thread after process recreation.
 * The durable encrypted Outbox remains the source of pending state until the server accepts
 * the idempotent request; once drained, the authoritative server row replaces this local item.
 */
internal suspend fun appendPendingOfflineChatMessages(
    thread: MessageThread,
    role: String,
    accountId: String?,
): MessageThread {
    if (accountId.isNullOrBlank()) return thread
    val pending = MadarOfflineCache.pendingMutations(accountId, role)
        .mapNotNull { record ->
            val payload = record.payload
            if (
                payload.operationType != MadarOfflineOutbox.OP_SEND_FAMILY_MESSAGE ||
                payload.threadId != thread.id
            ) {
                null
            } else {
                payload.toPendingChatMessage(role)
            }
        }
    if (pending.isEmpty()) return thread

    val knownIds = thread.messages.mapTo(mutableSetOf()) { it.id }
    val newMessages = pending.filterNot { it.id in knownIds }
    return if (newMessages.isEmpty()) thread else thread.copy(messages = thread.messages + newMessages)
}

private fun OfflineMutationPayload.toPendingChatMessage(role: String): ChatMessage {
    val timeLabel = runCatching {
        SimpleDateFormat("hh:mm a", Locale("ar")).format(Date(createdAtMillis))
    }.getOrDefault("الآن")
    return ChatMessage(
        id = "local-$id",
        // The legacy flag means "sent by this session", not "sender role is PARENT".
        senderIsParent = true,
        text = body.orEmpty(),
        timestampLabel = timeLabel,
        attachmentName = fileName,
        deliveryStatusLabel = "محفوظ على الجهاز • بانتظار الإرسال",
        senderRole = role,
        attachmentMimeType = mimeType,
    )
}
