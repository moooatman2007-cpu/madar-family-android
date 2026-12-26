package com.example

import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.canSubmitAt
import com.example.presentation.state.madarOnlineAssessmentAttemptId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MadarOnlineAssessmentIdTest {
    private fun attachment(name: String, mime: String, bytes: String) = MessageAttachment(
        fileName = name,
        mimeType = mime,
        byteSize = bytes.toByteArray(Charsets.UTF_8).size,
        content = bytes.toByteArray(Charsets.UTF_8),
    )

    @Test
    fun `same ordered files after an app restart reuse the same attempt id`() {
        val first = listOf(
            attachment("page-1.jpg", "image/jpeg", "answer page one"),
            attachment("page-2.jpg", "image/jpeg", "answer page two"),
        )
        val afterRestart = listOf(
            attachment("renamed-1.jpg", "image/jpeg", "answer page one"),
            attachment("renamed-2.jpg", "image/jpeg", "answer page two"),
        )

        assertEquals(
            madarOnlineAssessmentAttemptId("target-1", first),
            madarOnlineAssessmentAttemptId("target-1", afterRestart),
        )
    }

    @Test
    fun `attempt id changes when student target file contents or order changes`() {
        val pageOne = attachment("1.jpg", "image/jpeg", "page one")
        val pageTwo = attachment("2.jpg", "image/jpeg", "page two")
        val base = madarOnlineAssessmentAttemptId("target-1", listOf(pageOne, pageTwo))

        assertNotEquals(base, madarOnlineAssessmentAttemptId("target-2", listOf(pageOne, pageTwo)))
        assertNotEquals(base, madarOnlineAssessmentAttemptId("target-1", listOf(pageTwo, pageOne)))
        assertNotEquals(base, madarOnlineAssessmentAttemptId("target-1", listOf(pageOne, attachment("2.jpg", "image/jpeg", "changed"))))
        assertNotEquals(base, madarOnlineAssessmentAttemptId("target-1", listOf(pageOne, pageTwo), attemptSequence = 1))
    }

    @Test
    fun `attempt id is a valid deterministic RFC 9562 version 8 UUID`() {
        val id = madarOnlineAssessmentAttemptId(
            "target-1",
            listOf(attachment("answer.pdf", "application/pdf", "pdf bytes")),
        )
        assertEquals(36, id.length)
        assertEquals('-', id[8])
        assertEquals('-', id[13])
        assertEquals('-', id[18])
        assertEquals('-', id[23])
        assertEquals('8', id[14])
        assertTrue(id[19].lowercaseChar() in setOf('8', '9', 'a', 'b'))
    }
}


class MadarOnlineAssessmentRetakePolicyTest {
    private val start = "2026-01-01T09:00:00Z"
    private val end = "2026-01-01T11:00:00Z"
    private val retakeStart = "2026-01-02T09:00:00Z"
    private val retakeEnd = "2026-01-02T12:00:00Z"
    private val beforeStart = java.time.Instant.parse("2026-01-01T08:59:00Z").toEpochMilli()
    private val inFirstWindow = java.time.Instant.parse("2026-01-01T10:00:00Z").toEpochMilli()
    private val beforeRetake = java.time.Instant.parse("2026-01-02T08:59:00Z").toEpochMilli()
    private val inRetakeWindow = java.time.Instant.parse("2026-01-02T10:00:00Z").toEpochMilli()
    private val afterRetake = java.time.Instant.parse("2026-01-02T12:01:00Z").toEpochMilli()

    private fun assessment(
        targetStatus: String = "NOT_RECORDED",
        attemptsCount: Int = 0,
        maxAttempts: Int = 1,
        lastAttemptStatus: String? = null,
        retakesAllowed: Boolean = false,
    ) = OnlineAssessment(
        targetId = "target",
        assessmentId = "assessment",
        teacherId = "teacher",
        title = "Essay",
        subject = "Arabic",
        startsAt = start,
        endsAt = end,
        retakesAllowed = retakesAllowed,
        retakeStartsAt = retakeStart,
        retakeEndsAt = retakeEnd,
        maxScore = 20.0,
        targetStatus = targetStatus,
        attemptsCount = attemptsCount,
        maxAttempts = maxAttempts,
        lastAttemptStatus = lastAttemptStatus,
    )

    @Test
    fun `first attempt is allowed only inside its initial time window`() {
        val exam = assessment()
        assertTrue(exam.canSubmitAt(inFirstWindow))
        assertTrue(!exam.canSubmitAt(beforeStart))
    }

    @Test
    fun `retakes stay blocked unless teacher explicitly enables them`() {
        val noRetakes = assessment(targetStatus = "PERFORMED", attemptsCount = 1, maxAttempts = 1)
        val enabled = assessment(targetStatus = "PERFORMED", attemptsCount = 1, maxAttempts = 2, lastAttemptStatus = "APPROVED", retakesAllowed = true)
        assertTrue(!noRetakes.canSubmitAt(inRetakeWindow))
        assertTrue(enabled.canSubmitAt(inRetakeWindow))
    }

    @Test
    fun `retake window is enforced on both boundaries`() {
        val exam = assessment(targetStatus = "PERFORMED", attemptsCount = 1, maxAttempts = 2, lastAttemptStatus = "APPROVED", retakesAllowed = true)
        assertTrue(!exam.canSubmitAt(beforeRetake))
        assertTrue(exam.canSubmitAt(inRetakeWindow))
        assertTrue(!exam.canSubmitAt(afterRetake))
    }

    @Test
    fun `voided only attempt can be replaced inside the original window`() {
        val exam = assessment(
            targetStatus = "PERFORMED",
            attemptsCount = 0,
            maxAttempts = 1,
            lastAttemptStatus = "VOID",
        )
        assertTrue(exam.canSubmitAt(inFirstWindow))
    }

    @Test
    fun `a pending review cannot be bypassed by starting another retake`() {
        val exam = assessment(
            targetStatus = "PERFORMED",
            attemptsCount = 1,
            maxAttempts = 2,
            lastAttemptStatus = "RECORDED",
            retakesAllowed = true,
        )
        assertTrue(!exam.canSubmitAt(inRetakeWindow))
    }

    @Test
    fun `maximum valid attempts blocks additional retakes`() {
        val exam = assessment(
            targetStatus = "PERFORMED",
            attemptsCount = 2,
            maxAttempts = 2,
            retakesAllowed = true,
        )
        assertTrue(!exam.canSubmitAt(inRetakeWindow))
    }
}
