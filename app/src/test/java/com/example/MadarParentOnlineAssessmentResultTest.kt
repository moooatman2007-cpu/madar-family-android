package com.example.data.repository

import com.example.data.remote.ExamDto
import com.example.domain.model.ExamStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class MadarParentOnlineAssessmentResultTest {
    private fun row(
        id: String,
        date: String,
        title: String,
        score: Double? = 18.0,
    ) = ExamDto(
        sourceId = id,
        familyStudentId = "family-student-0001",
        teacherStudentId = "teacher-student-0001",
        teacherId = "teacher-0001",
        organizationId = "org-0001",
        teacherName = "مدرس تجريبي",
        subjectName = "الأحياء",
        examName = title,
        examDate = date,
        score = score,
        maxScore = 20.0,
        percentage = score?.div(20.0)?.times(100.0),
        note = null,
        createdAt = date + "T12:00:00Z",
    )

    @Test
    fun `approved online essay result maps to the existing parent exam card contract`() {
        val result = MadarDtoMappers.mapExam(
            row("attempt-0001", "2026-12-26", "امتحان مقالي تجريبي"),
        )

        assertEquals("attempt-0001", result.id)
        assertEquals("امتحان مقالي تجريبي", result.title)
        assertEquals("الأحياء", result.subjectName)
        assertEquals("مدرس تجريبي", result.teacherName)
        assertEquals("2026-12-26", result.dateLabel)
        assertEquals(ExamStatus.GRADED, result.status)
        assertEquals(18.0, result.score!!, 0.001)
        assertEquals(20.0, result.maxScore!!, 0.001)
        assertEquals("النسبة: 90.0%", result.detailsNote)
    }

    @Test
    fun `parent result merge preserves traditional rows deduplicates ids and sorts newest first`() {
        val traditional = listOf(
            row("legacy-1", "2026-12-10", "امتحان تقليدي"),
            row("shared-id", "2026-12-11", "نتيجة تقليدية"),
        )
        val essay = listOf(
            row("attempt-1", "2026-12-26", "امتحان مقالي"),
            row("shared-id", "2026-12-11", "تكرار مصدر"),
        )

        val merged = mergeParentExamResults(traditional, essay)

        assertEquals(listOf("attempt-1", "shared-id", "legacy-1"), merged.map { it.sourceId })
        assertEquals(3, merged.size)
        assertEquals("امتحان مقالي", merged.first().examName)
    }

    @Test
    fun `unapproved essay result is not represented as a graded result`() {
        val result = MadarDtoMappers.mapExam(
            row("attempt-pending", "2026-12-26", "إجابة قيد المراجعة", score = null),
        )

        assertEquals(ExamStatus.UPCOMING, result.status)
        assertEquals(null, result.score)
    }
}
