package com.example

import com.example.core.util.MadarChatTimeFormatter
import com.example.data.remote.FamilyMessageDto
import com.example.data.remote.MessageThreadDto
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class FamilyMessagingRolesUnitTest {

    @Test
    fun mapperPreservesParentStudentAndTeacherRolesForBothFamilyViews() {
        val thread = MessageThreadDto(
            threadId = "thread-1",
            familyStudentId = "family-student-1",
            studentName = "أحمد",
            teacherId = "teacher-1",
            teacherStudentId = "teacher-student-1",
            teacherName = "أ. محمد",
            subjectName = "الرياضيات",
            lastMessageAt = "2026-12-12T10:03:00Z",
            allowStudentParticipation = true,
        )
        // The RPC returns newest-first; the mapper reverses this to chronological order.
        val messages = listOf(
            message("teacher-message", "TEACHER", "رد المدرس", "2026-12-12T10:02:00Z"),
            message("student-message", "STUDENT", "رسالة الطالب", "2026-12-12T10:01:00Z"),
            message("parent-message", "PARENT", "رسالة ولي الأمر", "2026-12-12T10:00:00Z"),
        )

        val parentView = MadarDtoMappers.mapMessages(thread, messages, selfIsStudent = false)
        val studentView = MadarDtoMappers.mapMessages(thread, messages, selfIsStudent = true)

        assertEquals(listOf("PARENT", "STUDENT", "TEACHER"), parentView.messages.map { it.senderRole })
        assertEquals(listOf("PARENT", "STUDENT", "TEACHER"), studentView.messages.map { it.senderRole })

        assertTrue(parentView.messages[0].senderIsParent)
        assertFalse(parentView.messages[1].senderIsParent)
        assertTrue(studentView.messages[1].senderIsParent)
        assertFalse(studentView.messages[0].senderIsParent)

        assertEquals("أحمد", parentView.studentName)
        assertEquals("أ. محمد", studentView.teacherName)
        assertTrue(parentView.isThreadOpen)
        assertTrue(studentView.isThreadOpen)
        assertTrue(parentView.allowStudentParticipation)
        assertTrue(studentView.allowStudentParticipation)
    }

    @Test
    fun mapperMarksClosedThreadsAsReadOnly() {
        val thread = MessageThreadDto(
            threadId = "closed-thread",
            familyStudentId = "family-student",
            teacherId = "teacher",
            teacherStudentId = "teacher-student",
            teacherName = "أ. محمد",
            status = "closed",
        )

        val mapped = MadarDtoMappers.mapMessages(thread, emptyList())

        assertFalse(mapped.isThreadOpen)
        assertFalse(mapped.allowStudentParticipation)
    }

    @Test
    fun mapperPreservesAttachmentClientIdAndStripsLegacyPlaceholderBody() {
        val thread = MessageThreadDto(
            threadId = "thread-2",
            familyStudentId = "family-student-2",
            teacherId = "teacher-2",
            teacherStudentId = "teacher-student-2",
            teacherName = "أ. سارة",
        )
        val attachmentPath = "thread-2/user-1/voice_note.m4a"
        val mapped = MadarDtoMappers.mapMessages(
            thread,
            listOf(
                FamilyMessageDto(
                    messageId = "message-2",
                    threadId = "thread-2",
                    senderUserId = "teacher-2",
                    senderRole = "TEACHER",
                    body = "رسالة صوتية",
                    attachmentPath = attachmentPath,
                    readAt = "2026-12-12T10:05:00Z",
                    createdAt = "2026-12-12T10:04:00Z",
                    clientRequestId = "client-uuid-99",
                ),
            ),
        )

        val message = mapped.messages.single()
        assertEquals("voice_note.m4a", message.attachmentName)
        assertEquals(attachmentPath, message.attachmentPath)
        assertEquals("audio/mp4", message.attachmentMimeType)
        assertEquals("TEACHER", message.senderRole)
        assertEquals("مقروءة", message.deliveryStatusLabel)
        assertEquals("client-uuid-99", message.clientId)
        assertEquals("", message.text)
        assertEquals("", message.displayText)
    }

    @Test
    fun timeFormatterConvertsUtcToLocalZoneFormatsDateHeadersAndGroupsWithinTwoMinutes() {
        val cairo = TimeZone.getTimeZone("Africa/Cairo") // UTC+2 in December
        val msgMillis = MadarChatTimeFormatter.parseIsoTimestampMillis("2026-12-14T09:15:30.123456Z")
        assertNotNull(msgMillis)
        val ts = msgMillis!!
        assertEquals("11:15 ص", MadarChatTimeFormatter.formatMessageTime(ts, cairo))

        val sameDayNow = MadarChatTimeFormatter.parseIsoTimestampMillis("2026-12-14T18:00:00Z")!!
        val nextDayNow = MadarChatTimeFormatter.parseIsoTimestampMillis("2026-12-15T18:00:00Z")!!
        val weekLaterNow = MadarChatTimeFormatter.parseIsoTimestampMillis("2026-12-21T18:00:00Z")!!

        assertEquals("النهارده", MadarChatTimeFormatter.formatDateSeparatorLabel(ts, sameDayNow, cairo))
        assertEquals("أمس", MadarChatTimeFormatter.formatDateSeparatorLabel(ts, nextDayNow, cairo))
        assertEquals("14 ديسمبر", MadarChatTimeFormatter.formatDateSeparatorLabel(ts, weekLaterNow, cairo))

        val first = ChatMessage("m1", senderIsParent = true, text = "أول رسالة", timestampLabel = "11:15 ص", createdAtMillis = ts)
        val withinTwoMin = ChatMessage("m2", senderIsParent = true, text = "تاني رسالة", timestampLabel = "11:16 ص", createdAtMillis = ts + 90_000L)
        val afterTwoMin = ChatMessage("m3", senderIsParent = true, text = "تالت رسالة", timestampLabel = "11:18 ص", createdAtMillis = ts + 150_000L)
        val otherSender = ChatMessage("m4", senderIsParent = false, text = "رد", timestampLabel = "11:16 ص", createdAtMillis = ts + 60_000L)

        assertTrue(MadarChatTimeFormatter.isGroupedWithPrevious(first, withinTwoMin, cairo))
        assertFalse(MadarChatTimeFormatter.isGroupedWithPrevious(first, afterTwoMin, cairo))
        assertFalse(MadarChatTimeFormatter.isGroupedWithPrevious(first, otherSender, cairo))

        assertEquals("11:15 ص", MadarChatTimeFormatter.formatThreadListTimestamp(ts, sameDayNow, cairo))
        assertEquals("أمس", MadarChatTimeFormatter.formatThreadListTimestamp(ts, nextDayNow, cairo))
        assertEquals("14 ديسمبر", MadarChatTimeFormatter.formatThreadListTimestamp(ts, weekLaterNow, cairo))

        val attachmentWithCaption = ChatMessage(
            id = "m5",
            senderIsParent = true,
            text = "ملخص الحصة",
            timestampLabel = "11:15 ص",
            attachmentName = "summary.pdf",
            attachmentPath = "t/u/summary.pdf",
        )
        assertEquals("ملخص الحصة", attachmentWithCaption.displayText)

        val attachmentPlaceholder = attachmentWithCaption.copy(text = "مرفق")
        assertEquals("", attachmentPlaceholder.displayText)
    }

    private fun message(id: String, role: String, body: String, createdAt: String) =
        FamilyMessageDto(
            messageId = id,
            threadId = "thread-1",
            senderUserId = "user-$role",
            senderRole = role,
            body = body,
            createdAt = createdAt,
        )
}
