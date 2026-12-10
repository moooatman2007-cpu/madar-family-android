package com.example

import com.example.domain.model.MessageAttachment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageAttachmentUnitTest {
    @Test
    fun acceptsAllowedImageAndPdfTypesWithinFiveMegabytes() {
        assertTrue(MessageAttachment("photo.jpg", "image/jpeg", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("photo.png", "image/png", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("photo.webp", "image/webp", 1024, ByteArray(1024)).isAllowed())
        assertTrue(MessageAttachment("document.pdf", "application/pdf", 1024, ByteArray(1024)).isAllowed())
        assertTrue(
            MessageAttachment(
                "boundary.pdf",
                "application/pdf",
                MessageAttachment.MAX_BYTES,
                ByteArray(MessageAttachment.MAX_BYTES),
            ).isAllowed(),
        )
    }

    @Test
    fun rejectsUnsupportedMimeTypesAndOversizedFiles() {
        assertFalse(MessageAttachment("script.js", "text/javascript", 1024, ByteArray(1024)).isAllowed())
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
