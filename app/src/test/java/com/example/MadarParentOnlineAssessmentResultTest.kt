package com.example

import com.example.data.remote.ExamDto
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.ExamStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class MadarParentOnlineAssessmentResultTest {
    @Test
    fun `approved online essay result maps to the existing parent exam card contract`() {
        val dto = ExamDto(
            sourceId = "attempt-0001",
            familyStudentId = "family-student-0001",
            teacherStudentId = "teacher-student-0001",
            teacherId = "teacher-0001",
            organizationId = "org-0001",
            teacherName = "مدرس تجريبي",
            subjectName = "الأحياء",
            examName = "امتحان مقالي تجريبي",
            examDate = "2026-12-26",
            score = 18.0,
            maxScore = 20.0,
            percentage = 90.0,
            note = null,
            createdAt = "2026-12-26T12:00:00Z",
        )

        val result = MadarDtoMappers.mapExam(dto)

        assertEquals("attempt-0001", result.id)
        assertEquals("امتحان مقالي تجريبي", result.title)
        assertEquals("الأحياء", result.subjectName)
        assertEquals("مدرس تجريبي", result.teacherName)
        assertEquals(ExamStatus.GRADED, result.status)
        assertEquals(18.0, result.score!!, 0.001)
        assertEquals(20.0, result.maxScore!!, 0.001)
    }
}
