package com.example

import com.example.core.util.MadarDateTimeFormatter
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineRecitation
import com.example.domain.model.canSubmitAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class MadarDateTimeFormatterTest {

    private val cairoTz: TimeZone = TimeZone.getTimeZone("GMT+02:00")
    private val utcTz: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun parseInstantEpochMillis_handlesPostgresOffsetsAndVariants() {
        val zMillis = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T15:04:00Z")
        val plusZeroColon = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T15:04:00+00:00")
        val fracPlusZero = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T15:04:00.123456+00:00")
        val spaceSep = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26 15:04:00+00:00")
        val noSeconds = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T15:04+00:00")
        val cairoOffset = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T17:04:00+02:00")

        assertNotNull(zMillis)
        assertEquals(zMillis, plusZeroColon)
        assertEquals(zMillis!! + 123L, fracPlusZero)
        assertEquals(zMillis, spaceSep)
        assertEquals(zMillis, noSeconds)
        assertEquals(zMillis, cairoOffset)

        assertNull(MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26"))
        assertNull(MadarDateTimeFormatter.parseInstantEpochMillis("أمس"))
        assertNull(MadarDateTimeFormatter.parseInstantEpochMillis("   "))
    }

    @Test
    fun formatDateTime_convertsPostgresUtcTimestampsToLocalArabicWithoutRawIsoLeak() {
        val start = MadarDateTimeFormatter.formatDateTime(
            raw = "2026-12-26T15:04:00+00:00",
            timeZone = cairoTz,
        )
        val end = MadarDateTimeFormatter.formatDateTime(
            raw = "2026-12-27T14:57:00+00:00",
            timeZone = cairoTz,
        )

        assertEquals("26 ديسمبر 2026 • 5:04 م", start)
        assertEquals("27 ديسمبر 2026 • 4:57 م", end)
        assertFalse(start.contains("T"))
        assertFalse(start.contains("+00:00"))
    }

    @Test
    fun formatDate_handlesDatesYearMonthsTimestampsAndArabicPassThroughs() {
        assertEquals("26 ديسمبر 2026", MadarDateTimeFormatter.formatDate("2026-12-26"))
        assertEquals("ديسمبر 2026", MadarDateTimeFormatter.formatDate("2026-12"))
        // 22:30 UTC rolls over to Dec 27 in Cairo (+02:00)
        assertEquals("27 ديسمبر 2026", MadarDateTimeFormatter.formatDate("2026-12-26T22:30:00+00:00", timeZone = cairoTz))
        assertEquals("أمس", MadarDateTimeFormatter.formatDate("أمس"))
        assertEquals("10 ديسمبر", MadarDateTimeFormatter.formatDate("10 ديسمبر"))
        assertEquals("غير محدد", MadarDateTimeFormatter.formatDate(null))
        assertEquals("غير محدد", MadarDateTimeFormatter.formatDate(""))
    }

    @Test
    fun formatTimeAndScheduleLabel_formats24hToArabic12h() {
        assertEquals("4:30 م", MadarDateTimeFormatter.formatTime12h("16:30"))
        assertEquals("12:15 ص", MadarDateTimeFormatter.formatTime12h("00:15"))
        assertEquals("12:00 م", MadarDateTimeFormatter.formatTime12h("12:00"))
        assertEquals("9:05 ص", MadarDateTimeFormatter.formatTime12h("09:05:00"))
        assertEquals("4:30 م – 5:30 م", MadarDateTimeFormatter.formatScheduleLabel("16:30 - 17:30"))
        assertEquals(
            "الإثنين 28 ديسمبر • 4:30 م – 5:30 م",
            MadarDateTimeFormatter.formatScheduleLabel("2026-12-28 • الإثنين • 16:30 - 17:30"),
        )
        assertEquals("الإثنين • 4:30 م – 5:30 م", MadarDateTimeFormatter.formatScheduleLabel("الإثنين • 16:30 - 17:30"))
        assertEquals("حسب جدول المجموعة", MadarDateTimeFormatter.formatScheduleLabel("حسب جدول المجموعة"))
    }

    @Test
    fun formatNotificationTimestamp_andBucketClassification_stayConsistent() {
        val nowMs = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-28T14:00:00+02:00")!!

        val todayRaw = "2026-12-28T09:15:00+00:00" // 11:15 ص in Cairo
        val yesterdayRaw = "2026-12-27T18:30:00+00:00" // 8:30 م in Cairo
        val earlierRaw = "2026-12-20T17:45:00+00:00" // 7:45 م in Cairo
        val legacyTruncated = "2026-12-20 17:45"

        assertEquals("اليوم • 11:15 ص", MadarDateTimeFormatter.formatNotificationTimestamp(todayRaw, nowMs, cairoTz))
        assertEquals("أمس • 8:30 م", MadarDateTimeFormatter.formatNotificationTimestamp(yesterdayRaw, nowMs, cairoTz))
        assertEquals("20 ديسمبر • 7:45 م", MadarDateTimeFormatter.formatNotificationTimestamp(earlierRaw, nowMs, cairoTz))
        assertEquals("20 ديسمبر • 7:45 م", MadarDateTimeFormatter.formatNotificationTimestamp(legacyTruncated, nowMs, cairoTz))
        assertEquals("منذ 10 د", MadarDateTimeFormatter.formatNotificationTimestamp("منذ 10 د", nowMs, cairoTz))

        assertEquals(0, MadarDateTimeFormatter.classifyRelativeDateBucket(todayRaw, nowMs, cairoTz))
        assertEquals(1, MadarDateTimeFormatter.classifyRelativeDateBucket(yesterdayRaw, nowMs, cairoTz))
        assertEquals(2, MadarDateTimeFormatter.classifyRelativeDateBucket(earlierRaw, nowMs, cairoTz))
        assertEquals(0, MadarDateTimeFormatter.classifyRelativeDateBucket("منذ 10 د", nowMs, cairoTz))
        assertEquals(1, MadarDateTimeFormatter.classifyRelativeDateBucket("أمس", nowMs, cairoTz))
    }

    @Test
    fun formatChatTimestamp_andDateRange_formatCleanly() {
        val nowMs = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-28T14:00:00Z")!!
        assertEquals("11:15 ص", MadarDateTimeFormatter.formatChatTimestamp("2026-12-28T11:15:00Z", nowMs, utcTz))
        assertEquals("أمس • 8:30 م", MadarDateTimeFormatter.formatChatTimestamp("2026-12-27T20:30:00Z", nowMs, utcTz))
        assertEquals("20 ديسمبر • 5:45 م", MadarDateTimeFormatter.formatChatTimestamp("2026-12-20T17:45:00+00:00", nowMs, utcTz))

        assertEquals(
            "20 ديسمبر — 26 ديسمبر",
            MadarDateTimeFormatter.formatDateRange(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 26), currentYear = 2026),
        )
        assertEquals(
            "27 ديسمبر 2026 — 2 يناير 2027",
            MadarDateTimeFormatter.formatDateRange(LocalDate.of(2026, 12, 27), LocalDate.of(2027, 1, 2), currentYear = 2026),
        )
    }

    @Test
    fun domainWindows_parsePostgresOffsetsCorrectly() {
        val start = "2026-12-26T15:04:00+00:00"
        val end = "2026-12-27T14:57:00+00:00"
        val insideMs = MadarDateTimeFormatter.parseInstantEpochMillis("2026-12-26T16:00:00+00:00")!!

        assertEquals(
            MadarDateTimeFormatter.parseInstantEpochMillis(start),
            OnlineAssessmentV2.parseIsoSafe(start),
        )

        val assessment = OnlineAssessment(
            targetId = "t1",
            assessmentId = "e1",
            teacherId = "teacher-1",
            teacherName = "أ. محمد",
            subject = "رياضيات",
            title = "اختبار",
            maxScore = 10.0,
            startsAt = start,
            endsAt = end,
            targetStatus = "NOT_RECORDED",
            attemptsCount = 0,
            maxAttempts = 1,
        )
        assertTrue(assessment.canSubmitAt(insideMs))

        val recitation = OnlineRecitation(
            targetId = "r1",
            recitationId = "rec1",
            teacherId = "teacher-1",
            teacherName = "أ. محمد",
            subjectName = "قرآن",
            title = "تسميع",
            contentReference = "سورة الملك",
            maxScore = 10.0,
            startsAt = start,
            endsAt = end,
            targetStatus = "NOT_RECORDED",
            attemptsCount = 0,
            maxAttempts = 1,
        )
        assertTrue(recitation.canStartAt(insideMs))
        assertFalse(recitation.isUpcomingAt(insideMs))
        assertFalse(recitation.isExpiredAt(insideMs))
    }
}
