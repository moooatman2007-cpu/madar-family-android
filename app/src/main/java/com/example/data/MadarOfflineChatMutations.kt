package com.example.data

import com.example.data.repository.StudentChatGroupMessageDto
import java.time.Instant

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
        .sortedWith(compareBy<StudentChatGroupMessageDto> { it.createdAt }.thenBy { it.messageId })
}
