package com.example.core.util

import java.time.OffsetDateTime

/**
 * Presentation-only warning policy for a timer that is already anchored to server time.
 * This helper never reads the device wall clock.
 */
internal enum class ExamTimerNotice {
    NONE,
    HALF_TIME_ELAPSED,
    FINAL_TEN_MINUTES,
    EXPIRED,
}

internal object ExamTimerNoticeResolver {
    private const val FINAL_TEN_MINUTES_SECONDS = 10 * 60

    fun resolve(
        serverStartedAtIso: String?,
        serverExpiresAtIso: String?,
        remainingSeconds: Int?,
    ): ExamTimerNotice {
        val remaining = remainingSeconds ?: return ExamTimerNotice.NONE
        if (remaining <= 0) return ExamTimerNotice.EXPIRED
        if (remaining <= FINAL_TEN_MINUTES_SECONDS) return ExamTimerNotice.FINAL_TEN_MINUTES

        val startedAt = parseEpochMillis(serverStartedAtIso) ?: return ExamTimerNotice.NONE
        val expiresAt = parseEpochMillis(serverExpiresAtIso) ?: return ExamTimerNotice.NONE
        val totalDurationMs = expiresAt - startedAt
        if (totalDurationMs <= 0L) return ExamTimerNotice.NONE

        val remainingMs = (remaining.toLong() * 1_000L).coerceAtMost(totalDurationMs)
        val elapsedMs = (totalDurationMs - remainingMs).coerceAtLeast(0L)
        return if (elapsedMs >= totalDurationMs / 2L) {
            ExamTimerNotice.HALF_TIME_ELAPSED
        } else {
            ExamTimerNotice.NONE
        }
    }

    private fun parseEpochMillis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.Instant.parse(value).toEpochMilli() }.getOrNull()
    }
}
