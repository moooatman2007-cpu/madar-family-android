package com.example

import com.example.core.camera.EssayDocumentScannerPageLimit
import org.junit.Assert.assertEquals
import org.junit.Test

class EssayDocumentScannerPageLimitTest {
    @Test
    fun emptyQuestionAllowsThirtyPages() {
        assertEquals(30, EssayDocumentScannerPageLimit.remainingSlots(0, 0))
    }

    @Test
    fun countsExistingAndNewPagesTogether() {
        assertEquals(15, EssayDocumentScannerPageLimit.remainingSlots(12, 3))
    }

    @Test
    fun reachesZeroAtThirtyPages() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(20, 10))
    }

    @Test
    fun neverReturnsNegativeCapacity() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(35, 0))
    }

    @Test
    fun negativeCountsAreTreatedAsZero() {
        assertEquals(30, EssayDocumentScannerPageLimit.remainingSlots(-2, -1))
    }
}
