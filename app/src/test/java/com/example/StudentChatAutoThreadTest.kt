package com.example

import com.example.data.remote.MessageThreadDto
import com.example.data.repository.MadarDtoMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentChatAutoThreadTest {

    @Test
    fun `auto created contact thread is empty and waits for parent consent`() {
        val dto = MessageThreadDto(
            threadId = "thread-1",
            familyStudentId = "family-student-1",
            teacherId = "teacher-1",
            teacherStudentId = "teacher-student-1",
            teacherName = "مدرس الرياضيات",
            subjectName = "الرياضيات",
            lastMessagePreview = null,
            allowStudentParticipation = false,
        )

        val thread = MadarDtoMappers.mapMessages(
            threadDto = dto,
            messages = emptyList(),
            selfIsStudent = true,
        )

        assertTrue(thread.messages.isEmpty())
        assertFalse(thread.allowStudentParticipation)
        assertEquals("ابدأ المحادثة مع المعلم", thread.lastMessagePreview)
    }

    @Test
    fun `parent consent enables student participation without changing the thread identity`() {
        val dto = MessageThreadDto(
            threadId = "thread-2",
            familyStudentId = "family-student-2",
            teacherId = "teacher-2",
            teacherStudentId = "teacher-student-2",
            teacherName = "مدرس العلوم",
            subjectName = "العلوم",
            allowStudentParticipation = true,
        )

        val thread = MadarDtoMappers.mapMessages(
            threadDto = dto,
            messages = emptyList(),
            selfIsStudent = true,
        )

        assertTrue(thread.allowStudentParticipation)
        assertEquals("thread-2", thread.id)
        assertTrue(thread.messages.isEmpty())
    }
}
