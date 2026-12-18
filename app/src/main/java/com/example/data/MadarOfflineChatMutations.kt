package com.example.data

import com.example.data.repository.StudentChatGroupMessageDto
import java.time.Instant
import java.time.OffsetDateTime

/** Adds the signed-in student's queued group messages to the encrypted server snapshot. */
internal fun overlayPendingStudentChatGroupMessages(
    serverMessages: List<StudentChatGroupMessageDto>,
    pendingMutations: List<OfflineMutationRecord>,
    boundStudentId: String,
    groupId: String,
    senderUserId: String,
): List<StudentChatGroupMessageDto> {
    if (boundStudentId.isBlank() || groupId.isBlank() || senderUserId.isBlank()) {
        return serverMessages
    }

    val queued = pendingMutations
        .asSequence()
        .map { it.payload }
        .filter {
            it.role == "STUDENT" &&
                it.boundStudentId == boundStudentId &&
                it.operationType == MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE &&
                it.chatGroupId == groupId &&
                !it.body.isNullOrBlank()
        }
        .map { payload ->
            StudentChatGroupMessageDto(
                messageId = payload.id,
                groupId = groupId,
                senderUserId = senderUserId,
                senderRole = "STUDENT",
                senderStudentId = null,
                senderName = "أنت",
                body = payload.body.orEmpty(),
                messageType = "text",
                createdAt = Instant.ofEpochMilli(payload.createdAtMillis).toString(),
                isPendingSync = true,
            )
        }
        .toList()

    return (serverMessages + queued)
        .distinctBy { it.messageId }
        // Compare instants, not timestamp strings: Supabase may serialize equivalent
        // timestamps using either Z or a local UTC offset such as +02:00.
        .sortedWith(
            compareBy<StudentChatGroupMessageDto> { it.createdAt.toInstantOrNull() ?: Instant.MAX }
                .thenBy { it.createdAt }
                .thenBy { it.messageId },
        )
}

private fun String.toInstantOrNull(): Instant? =
    runCatching { OffsetDateTime.parse(this).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(this) }.getOrNull()
