package com.example

import com.example.core.camera.EssayDocumentScannerPageLimit
import org.junit.Assert.assertEquals
import org.junit.Test

class EssayDocumentScannerPageLimitTest {
    @Test
    fun emptyQuestionAllowsFiftyPages() {
        assertEquals(50, EssayDocumentScannerPageLimit.remainingSlots(0, 0))
    }

    @Test
    fun countsExistingAndNewPagesTogether() {
        assertEquals(35, EssayDocumentScannerPageLimit.remainingSlots(12, 3))
    }

    @Test
    fun reachesZeroAtFiftyPages() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(40, 10))
    }

    @Test
    fun neverReturnsNegativeCapacity() {
        assertEquals(0, EssayDocumentScannerPageLimit.remainingSlots(55, 0))
    }

    @Test
    fun negativeCountsAreTreatedAsZero() {
        assertEquals(50, EssayDocumentScannerPageLimit.remainingSlots(-2, -1))
    }
}
