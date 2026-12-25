package com.example

import com.example.domain.model.MessageAttachment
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
