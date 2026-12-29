package com.example.core.camera

/**
 * Client-side capture guard matching the live upload-intent contract.
 *
 * The backend remains authoritative: up to 30 pages per question and 50
 * upload intents across the entire attempt.
 */
object EssayDocumentScannerPageLimit {
    const val MAX_PAGES_PER_QUESTION = 30
    const val MAX_PAGES_PER_ATTEMPT = 50

    fun remainingSlots(
        existingQuestionPages: Int,
        existingAttemptPages: Int,
        newlyCapturedPages: Int,
    ): Int {
        val questionCount = existingQuestionPages.coerceAtLeast(0)
        val attemptCount = existingAttemptPages.coerceAtLeast(questionCount)
        val capturedCount = newlyCapturedPages.coerceAtLeast(0)
        val questionCapacity = MAX_PAGES_PER_QUESTION - questionCount - capturedCount
        val attemptCapacity = MAX_PAGES_PER_ATTEMPT - attemptCount - capturedCount
        return minOf(questionCapacity, attemptCapacity).coerceAtLeast(0)
    }

    fun nextPageOrder(existingMaxPageOrder: Int, capturedPageOrders: Iterable<Int>): Int {
        val lastExisting = existingMaxPageOrder.coerceAtLeast(0)
        val lastCaptured = capturedPageOrders.maxOrNull()?.coerceAtLeast(0) ?: 0
        return maxOf(lastExisting, lastCaptured) + 1
    }
}
