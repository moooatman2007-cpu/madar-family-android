package com.example.data

import com.example.data.repository.StudentChatGroupMessageDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MadarOfflineChatMutationsTest {

    @Test
    fun `queued group messages appear after a process restart in chronological order`() {
        val queued = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "00000000-0000-0000-0000-000000000401",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE,
                // Keep the offline message later than the server fixture below.
                createdAtMillis = Instant.parse("2026-12-18T10:00:10Z").toEpochMilli(),
                boundStudentId = "student-1",
                chatGroupId = "00000000-0000-0000-0000-000000000402",
                body = "وصلت الرسالة دون إنترنت",
            ),
            attemptCount = 0,
        )
        val groupId = queued.payload.chatGroupId!!
        val server = StudentChatGroupMessageDto(
            messageId = "server-message",
            groupId = groupId,
            senderUserId = "teacher-account",
            senderRole = "TEACHER",
            senderName = "المدرس",
            body = "الدرس القادم غدًا",
            // Same UTC instant as 10:00Z, but serialized with Cairo's +02:00 offset.
            createdAt = "2026-12-18T12:00:00+02:00",
        )

        val merged = overlayPendingStudentChatGroupMessages(
            serverMessages = listOf(server),
            pendingMutations = listOf(queued),
            boundStudentId = "student-1",
            groupId = groupId,
            senderUserId = "student-account",
        )

        assertEquals(2, merged.size)
        assertEquals("الدرس القادم غدًا", merged.first().body)
        assertEquals("وصلت الرسالة دون إنترنت", merged.last().body)
        assertTrue(merged.last().isPendingSync)
    }

    @Test
    fun `queued group messages never leak across student or group boundaries`() {
        val mutation = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "00000000-0000-0000-0000-000000000411",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE,
                createdAtMillis = 1_700_000_000_000L,
                boundStudentId = "student-1",
                chatGroupId = "00000000-0000-0000-0000-000000000412",
                body = "رسالة خاصة بالمجموعة الأولى",
            ),
            attemptCount = 0,
        )

        val otherStudent = overlayPendingStudentChatGroupMessages(
            serverMessages = emptyList(),
            pendingMutations = listOf(mutation),
            boundStudentId = "student-2",
            groupId = mutation.payload.chatGroupId!!,
            senderUserId = "student-account",
        )
        val otherGroup = overlayPendingStudentChatGroupMessages(
            serverMessages = emptyList(),
            pendingMutations = listOf(mutation),
            boundStudentId = "student-1",
            groupId = "00000000-0000-0000-0000-000000000499",
            senderUserId = "student-account",
        )

        assertTrue(otherStudent.isEmpty())
        assertTrue(otherGroup.isEmpty())
    }
}
