package com.example

import com.example.core.util.ExamTimerNotice
import com.example.core.util.ExamTimerNoticeResolver
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamTimerNoticeResolverTest {

    @Test
    fun `warns after half the server duration has elapsed`() {
        assertEquals(
            ExamTimerNotice.HALF_TIME_ELAPSED,
            ExamTimerNoticeResolver.resolve(
                serverStartedAtIso = "2026-12-28T10:00:00Z",
                serverExpiresAtIso = "2026-12-28T10:40:00Z",
                remainingSeconds = 19 * 60,
            ),
        )
    }

    @Test
    fun `does not warn before half the server duration has elapsed`() {
        assertEquals(
            ExamTimerNotice.NONE,
            ExamTimerNoticeResolver.resolve(
                serverStartedAtIso = "2026-12-28T10:00:00Z",
                serverExpiresAtIso = "2026-12-28T10:40:00Z",
                remainingSeconds = 21 * 60,
            ),
        )
    }

    @Test
    fun `last ten minutes have higher priority than halfway warning`() {
        assertEquals(
            ExamTimerNotice.FINAL_TEN_MINUTES,
            ExamTimerNoticeResolver.resolve(
                serverStartedAtIso = "2026-12-28T10:00:00Z",
                serverExpiresAtIso = "2026-12-28T10:40:00Z",
                remainingSeconds = 10 * 60,
            ),
        )
    }

    @Test
    fun `expired timer never reports a positive warning state`() {
        assertEquals(
            ExamTimerNotice.EXPIRED,
            ExamTimerNoticeResolver.resolve(
                serverStartedAtIso = "2026-12-28T10:00:00Z",
                serverExpiresAtIso = "2026-12-28T10:40:00Z",
                remainingSeconds = 0,
            ),
        )
    }

    @Test
    fun `unlimited or untrusted duration does not invent halfway warning`() {
        assertEquals(ExamTimerNotice.NONE, ExamTimerNoticeResolver.resolve(null, null, 30 * 60))
        assertEquals(
            ExamTimerNotice.NONE,
            ExamTimerNoticeResolver.resolve("not-a-date", "2026-12-28T10:40:00Z", 20 * 60),
        )
    }
}
