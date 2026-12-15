package com.example

import com.example.domain.model.MessageAttachment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageAttachmentUnitTest {
    @Test
    fun acceptsImagesPdfAudioAndVideoWithinTheMessageLimit() {
        assertTrue(MessageAttachment("photo.jpg", "image/jpeg", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("photo.png", "image/png", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("photo.webp", "image/webp", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("document.pdf", "application/pdf", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("lesson.mp4", "video/mp4", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("lesson.webm", "video/webm", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("voice.m4a", "audio/mp4", 1024, ByteArray(1024)).isAllowed())
        assertTrue(
            MessageAttachment(
                "boundary.mp4",
                "video/mp4",
                MessageAttachment.MAX_BYTES,
                ByteArray(MessageAttachment.MAX_BYTES),
            ).isAllowed(),
        )
    }

    @Test
    fun messageLimitIsLargerThanHomeworkLimitAndAcceptsFilesAboveFiveMib() {
        val size = MessageAttachment.HOMEWORK_MAX_BYTES + 1
        val attachment = MessageAttachment("long-voice.m4a", "audio/mp4", size, ByteArray(size))

        assertTrue(attachment.isAllowed())
        assertFalse(attachment.isAllowedForHomework())
    }

    @Test
    fun rejectsUnsupportedMimeTypesAndOversizedFiles() {
        assertFalse(MessageAttachment("script.js", "text/javascript", 1024, ByteArray(1024)).isAllowed())
        assertFalse(MessageAttachment("archive.zip", "application/zip", 1024, ByteArray(1024)).isAllowed())
        assertFalse(
            MessageAttachment(
                "large.pdf",
                "application/pdf",
                MessageAttachment.MAX_BYTES + 1,
                ByteArray(1),
            ).isAllowed(),
        )
        assertFalse(
            MessageAttachment("truncated.pdf", "application/pdf", 1024, ByteArray(1)).isAllowed(),
        )
    }
}
