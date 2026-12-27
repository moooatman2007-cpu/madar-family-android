package com.example.presentation.screens.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NotificationTimestampFormatterTest {

    @Test
    fun parsesBackendIsoLabelAndFormatsArabicDateAndTime() {
        val result = formatNotificationTimestamp("2026-12-20 17:45")

        assertNotNull(result)
        assertEquals(LocalDateTime.of(2026, 12, 20, 17, 45), result?.parsedDateTime)
        assertTrue(result?.date.orEmpty().contains("ديسمبر"))
        assertTrue(result?.time.orEmpty().contains(":"))
        assertTrue(result?.time.orEmpty().contains("م"))
    }

    @Test
    fun parsesTimestampInScreenshotOrder() {
        val result = formatNotificationTimestamp("17:45 · 20-12-2026")

        assertNotNull(result)
        assertEquals(LocalDateTime.of(2026, 12, 20, 17, 45), result?.parsedDateTime)
    }

    @Test
    fun parsesDateFirstAndBulletSeparatedTimestamp() {
        val result = formatNotificationTimestamp("20-12-2026 • 17:45")

        assertNotNull(result)
        assertEquals(LocalDateTime.of(2026, 12, 20, 17, 45), result?.parsedDateTime)
    }

    @Test
    fun keepsRelativeOrUnknownTimestampForOriginalRendering() {
        assertNull(formatNotificationTimestamp("منذ 5 دقائق"))
        assertNull(formatNotificationTimestamp(""))
    }
}
