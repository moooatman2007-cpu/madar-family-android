package com.example

import com.example.core.util.PersistedExamSessionV2
import com.example.domain.model.ExamTimerState
import com.example.domain.model.OnlineAssessmentV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ExamV2TimerAndRebootTest {

    private fun baseTimedSession(
        bootCount: Int = 5,
        anchorElapsedMs: Long = 100_000L,
        serverRemainingAtAnchorMs: Long? = 30 * 60_000L,
        expiresAtIso: String? = "2026-12-26T12:30:00Z",
        needsResync: Boolean = false,
    ): PersistedExamSessionV2 = PersistedExamSessionV2(
        studentId = "stu-timer",
        targetId = "tgt-timer",
        assessmentId = "asm-timer",
        attemptId = "att-timer",
        idempotencyKey = "idem-timer",
        serverStartedAtIso = "2026-12-26T12:00:00Z",
        serverNowIso = "2026-12-26T12:00:00Z",
        serverExpiresAtIso = expiresAtIso,
        serverRemainingAtAnchorMs = serverRemainingAtAnchorMs,
        monotonicAnchorElapsedMs = anchorElapsedMs,
        bootCount = bootCount,
        needsServerTimeSync = needsResync,
    )

    @Test
    fun `same boot monotonic countdown resists backwards and forwards wall clock jumps`() {
        val session = baseTimedSession(bootCount = 10, anchorElapsedMs = 50_000L)
        val elapsedAfterTenMin = 50_000L + 10 * 60_000L

        val state = session.computeTimerState(currentElapsedRealtimeMs = elapsedAfterTenMin, currentBootCount = 10)
        assertEquals(ExamTimerState.Active(20 * 60), state)

        // Roll wall clock back 5 hours
        val backward = session.computeRemainingSeconds(
            currentElapsedRealtimeMs = elapsedAfterTenMin,
            currentWallClockMs = Instant.parse("2026-12-26T07:00:00Z").toEpochMilli(),
            currentBootCount = 10,
        )
        // Jump wall clock forward 5 hours
        val forward = session.computeRemainingSeconds(
            currentElapsedRealtimeMs = elapsedAfterTenMin,
            currentWallClockMs = Instant.parse("2026-12-26T17:00:00Z").toEpochMilli(),
            currentBootCount = 10,
        )
        assertEquals(20 * 60, backward)
        assertEquals(20 * 60, forward)
    }

    @Test
    fun `device reboot changing boot count forces NeedsServerResync and hides remaining seconds`() {
        val session = baseTimedSession(bootCount = 10, anchorElapsedMs = 50_000L)

        val state = session.computeTimerState(currentElapsedRealtimeMs = 80_000L, currentBootCount = 11)
        assertTrue(state is ExamTimerState.NeedsServerResync)
        assertEquals("DEVICE_REBOOTED", (state as ExamTimerState.NeedsServerResync).reason)
        assertNull(session.computeRemainingSeconds(currentElapsedRealtimeMs = 80_000L, currentBootCount = 11))
    }

    @Test
    fun `legacy session with unknown bootCount meeting real bootCount requires server resync`() {
        val legacySession = baseTimedSession(bootCount = -1, anchorElapsedMs = 50_000L)

        val state = legacySession.computeTimerState(currentElapsedRealtimeMs = 60_000L, currentBootCount = 3)
        assertTrue(state is ExamTimerState.NeedsServerResync)
        assertEquals("DEVICE_REBOOTED", (state as ExamTimerState.NeedsServerResync).reason)
    }

    @Test
    fun `monotonic clock reset behind anchor forces NeedsServerResync`() {
        val session = baseTimedSession(bootCount = 5, anchorElapsedMs = 500_000L)

        val state = session.computeTimerState(currentElapsedRealtimeMs = 12_000L, currentBootCount = 5)
        assertTrue(state is ExamTimerState.NeedsServerResync)
        assertEquals("MONOTONIC_CLOCK_RESET", (state as ExamTimerState.NeedsServerResync).reason)
        assertNull(session.computeRemainingSeconds(currentElapsedRealtimeMs = 12_000L, currentBootCount = 5))
    }

    @Test
    fun `flagged session stays locked until server resync clears needsServerTimeSync`() {
        val locked = baseTimedSession(needsResync = true)
        val state = locked.computeTimerState(currentElapsedRealtimeMs = 120_000L, currentBootCount = 5)
        assertEquals(ExamTimerState.NeedsServerResync("SESSION_FLAGGED_FOR_RESYNC"), state)
        assertNull(locked.computeRemainingSeconds(currentElapsedRealtimeMs = 120_000L, currentBootCount = 5))
    }

    @Test
    fun `missing anchor with expiresAt forces NeedsServerResync and never uses wall clock`() {
        val sessionNoRemaining = baseTimedSession(serverRemainingAtAnchorMs = null, expiresAtIso = "2026-12-26T12:30:00Z")
        assertEquals(
            ExamTimerState.NeedsServerResync("MISSING_SERVER_ANCHOR"),
            sessionNoRemaining.computeTimerState(currentElapsedRealtimeMs = 120_000L, currentBootCount = 5),
        )

        val sessionZeroElapsed = baseTimedSession(anchorElapsedMs = 0L)
        assertEquals(
            ExamTimerState.NeedsServerResync("MISSING_MONOTONIC_ANCHOR"),
            sessionZeroElapsed.computeTimerState(currentElapsedRealtimeMs = 120_000L, currentBootCount = 5),
        )

        val sessionNoLimit = baseTimedSession(serverRemainingAtAnchorMs = null, expiresAtIso = null)
        assertEquals(
            ExamTimerState.NoLimit,
            sessionNoLimit.computeTimerState(currentElapsedRealtimeMs = 120_000L, currentBootCount = 5),
        )
    }

    @Test
    fun `auto timeout grace window enforces exact 15 minute server boundary`() {
        val expiresAt = Instant.parse("2026-12-26T12:00:00Z").toEpochMilli()
        val at14Min59Sec = expiresAt + 14 * 60_000L + 59_000L
        val at15MinExact = expiresAt + 15 * 60_000L
        val at15Min1Ms = expiresAt + 15 * 60_000L + 1L

        assertFalse(OnlineAssessmentV2.isPastAutoTimeoutGraceWindow(at14Min59Sec, expiresAt))
        assertFalse(OnlineAssessmentV2.isPastAutoTimeoutGraceWindow(at15MinExact, expiresAt))
        assertTrue(OnlineAssessmentV2.isPastAutoTimeoutGraceWindow(at15Min1Ms, expiresAt))
    }
}
