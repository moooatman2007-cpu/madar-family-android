package com.example.core.camera

/**
 * Local per-question capture guard for the document scanner.
 *
 * The backend independently enforces the authoritative 50-page per-attempt limit;
 * the camera screen only knows the number of pages already attached to this question.
 */
object EssayDocumentScannerPageLimit {
    const val MAX_PAGES_PER_QUESTION = 30

    fun remainingSlots(existingQuestionPages: Int, newlyCapturedQuestionPages: Int): Int {
        val existing = existingQuestionPages.coerceAtLeast(0)
        val staged = newlyCapturedQuestionPages.coerceAtLeast(0)
        return (MAX_PAGES_PER_QUESTION - existing - staged).coerceAtLeast(0)
    }
}
