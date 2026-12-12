package com.example

import com.example.data.remote.FamilyMessageDto
import com.example.data.remote.MessageThreadDto
import com.example.data.repository.MadarDtoMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun mapperPreservesAttachmentAndReadReceiptMetadata() {
        val thread = MessageThreadDto(
            threadId = "thread-2",
            familyStudentId = "family-student-2",
            teacherId = "teacher-2",
            teacherStudentId = "teacher-student-2",
            teacherName = "أ. سارة",
        )
        val attachmentPath = "thread-2/user-1/document.pdf"
        val mapped = MadarDtoMappers.mapMessages(
            thread,
            listOf(
                FamilyMessageDto(
                    messageId = "message-2",
                    threadId = "thread-2",
                    senderUserId = "teacher-2",
                    senderRole = "TEACHER",
                    body = "الملف المرفق",
                    attachmentPath = attachmentPath,
                    readAt = "2026-12-12T10:05:00Z",
                    createdAt = "2026-12-12T10:04:00Z",
                ),
            ),
        )

        val message = mapped.messages.single()
        assertEquals("document.pdf", message.attachmentName)
        assertEquals(attachmentPath, message.attachmentPath)
        assertEquals("TEACHER", message.senderRole)
        assertEquals("مقروءة", message.deliveryStatusLabel)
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
