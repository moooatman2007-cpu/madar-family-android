package com.example.presentation.screens.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class NotificationTimestampPresentationTest {
    private val cairo = TimeZone.getTimeZone("GMT+02:00")
    private val now = 1798466400000L // 2026-12-28 14:00 UTC / 16:00 in Cairo

    @Test
    fun formatsUtcTimestampAsSeparateArabicDateAndTime() {
        val result = formatNotificationTimestampPresentation(
            raw = "2026-12-20T17:45:00+00:00",
            nowMillis = now,
            timeZone = cairo,
        )

        assertEquals("20 ديسمبر", result?.date)
        assertEquals("7:45 م", result?.time)
    }

    @Test
    fun formatsTodayAndYesterdayUsingTheCanonicalFormatter() {
        val today = formatNotificationTimestampPresentation(
            raw = "2026-12-28T09:15:00+00:00",
            nowMillis = now,
            timeZone = cairo,
        )
        val yesterday = formatNotificationTimestampPresentation(
            raw = "2026-12-27T18:30:00+00:00",
            nowMillis = now,
            timeZone = cairo,
        )

        assertEquals("اليوم", today?.date)
        assertEquals("11:15 ص", today?.time)
        assertEquals("أمس", yesterday?.date)
        assertEquals("8:30 م", yesterday?.time)
    }

    @Test
    fun keepsRelativeAndUnknownLabelsOnFallbackPath() {
        assertNull(formatNotificationTimestampPresentation("منذ 5 دقائق", now, cairo))
        assertNull(formatNotificationTimestampPresentation("وقت غير معروف", now, cairo))
        assertNull(formatNotificationTimestampPresentation(""))
    }

    @Test
    fun acceptsAlreadyFormattedArabicDateAndTime() {
        val result = formatNotificationTimestampPresentation("أمس • 8:30 م", now, cairo)

        assertEquals("أمس", result?.date)
        assertEquals("8:30 م", result?.time)
    }
}
