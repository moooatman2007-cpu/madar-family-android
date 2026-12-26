package com.example

import com.example.data.remote.ParentOnlineAssessmentResultDto
import com.example.data.remote.toApprovedDomainOrNull
import com.example.domain.model.OnlineAssessmentResultState
import com.example.domain.model.ParentOnlineAssessmentResult
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentOnlineAssessmentResultsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parent DTO structurally drops provisional_score and mcq_auto_score`() {
        val raw = """
            {
              "attempt_id": "att-p1",
              "target_id": "tgt-p1",
              "assessment_id": "asm-p1",
              "family_student_id": "child-1",
              "teacher_id": "teach-1",
              "teacher_name": "أ. سارة",
              "subject": "الفيزياء",
              "title": "امتحان الديناميكا",
              "provisional_score": 8.5,
              "mcq_auto_score": 8.5,
              "show_preliminary_to_parent": true,
              "final_score": 27.0,
              "max_score": 30.0,
              "approved_at": "2026-12-26T14:00:00Z",
              "status": "APPROVED"
            }
        """.trimIndent()

        val dto = json.decodeFromString<ParentOnlineAssessmentResultDto>(raw)
        assertFalse(dto.toString().contains("8.5"))
        assertFalse(dto.toString().contains("show_preliminary_to_parent"))

        val domain = dto.toApprovedDomainOrNull(expectedStudentId = "child-1")
        assertNotNull(domain)
        assertEquals(27.0, domain!!.finalScore, 0.001)
        assertEquals(30.0, domain.maxScore, 0.001)
        assertEquals(OnlineAssessmentResultState.APPROVED, domain.status)
        assertTrue(domain.isApprovedAndFinal)
        assertFalse(domain.toString().contains("8.5"))
    }

    @Test
    fun `parent mapper accepts FINAL status with approved_at and rejects non-approved statuses`() {
        val base = ParentOnlineAssessmentResultDto(
            attemptId = "att-1",
            targetId = "tgt-1",
            assessmentId = "asm-1",
            familyStudentId = "child-1",
            title = "اختبار",
            finalScore = 18.0,
            maxScore = 20.0,
            approvedAt = "2026-12-26T15:00:00Z",
            status = "FINAL",
        )

        val finalDomain = base.toApprovedDomainOrNull("child-1")
        assertNotNull(finalDomain)
        assertEquals(OnlineAssessmentResultState.FINAL, finalDomain!!.status)
        assertTrue(finalDomain.isApprovedAndFinal)

        // Rejected statuses
        assertNull(base.copy(status = "PENDING_REVIEW").toApprovedDomainOrNull("child-1"))
        assertNull(base.copy(status = "SUBMITTED").toApprovedDomainOrNull("child-1"))
        assertNull(base.copy(status = "PROVISIONAL_RESULT").toApprovedDomainOrNull("child-1"))
        assertNull(base.copy(status = "IN_PROGRESS").toApprovedDomainOrNull("child-1"))
        assertNull(base.copy(status = "GRADED").toApprovedDomainOrNull("child-1"))
    }

    @Test
    fun `parent mapper enforces approved_at, non-null final_score, and multi-child isolation`() {
        val valid = ParentOnlineAssessmentResultDto(
            attemptId = "att-2",
            targetId = "tgt-2",
            assessmentId = "asm-2",
            familyStudentId = "child-A",
            title = "امتحان الكيمياء",
            finalScore = 19.5,
            maxScore = 20.0,
            approvedAt = "2026-12-26T16:00:00Z",
            status = "APPROVED",
        )

        // Missing or blank approved_at
        assertNull(valid.copy(approvedAt = null).toApprovedDomainOrNull("child-A"))
        assertNull(valid.copy(approvedAt = "   ").toApprovedDomainOrNull("child-A"))

        // Null final_score
        assertNull(valid.copy(finalScore = null).toApprovedDomainOrNull("child-A"))

        // Wrong child (multi-child isolation)
        assertNull(valid.toApprovedDomainOrNull("child-B"))

        // Blank attempt_id
        assertNull(valid.copy(attemptId = "").toApprovedDomainOrNull("child-A"))
    }

    @Test
    fun `parent domain model exposes zero provisional score or preliminary toggle properties`() {
        val propertyNames = ParentOnlineAssessmentResult::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(propertyNames.any { it.contains("provisional") })
        assertFalse(propertyNames.any { it.contains("preliminary") })
        assertFalse(propertyNames.any { it.contains("mcq") })
    }
}
