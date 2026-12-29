package com.example

import com.example.core.camera.EssayDocumentScannerPageLimit
import org.junit.Assert.assertEquals
import org.junit.Test

class EssayDocumentScannerPageLimitTest {
    @Test
    fun emptyQuestionAndAttemptAllowThirtyPagesPerQuestion() {
        assertEquals(30, EssayDocumentScannerPageLimit.remainingSlots(0, 0, 0))
    }

    @Test
    fun countsExistingAndNewPagesTogether() {
        assertEquals(15, EssayDocumentScannerPageLimit.remainingSlots(12, 25, 3))
    }

    @Test
    fun attemptLimitCanBeReachedBeforeQuestionLimit() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(10, 48, 2))
    }

    @Test
    fun questionLimitCanBeReachedBeforeAttemptLimit() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(28, 28, 2))
    }

    @Test
    fun neverReturnsNegativeCapacity() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(35, 55, 0))
    }

    @Test
    fun negativeCountsAreTreatedAsZero() {
        assertEquals(30, EssayDocumentScannerPageLimit.remainingSlots(-2, -1, -1))
    }

    @Test
    fun nextPageOrderUsesMaximumPersistedOrderRatherThanListSize() {
        assertEquals(6, EssayDocumentScannerPageLimit.nextPageOrder(2, listOf(3, 5)))
    }

    @Test
    fun nextPageOrderCanFillAfterDeletingHighestPage() {
        assertEquals(5, EssayDocumentScannerPageLimit.nextPageOrder(2, listOf(3, 4)))
    }
}
