package com.code7.techupdates.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderProgressTest {
    @Test
    fun goesFromZeroAtTheTopToOneAtTheEnd() {
        assertEquals(0f, readingProgress(0, 400))
        assertEquals(0.25f, readingProgress(100, 400))
        assertEquals(1f, readingProgress(400, 400))
    }

    @Test
    fun staysInRange() {
        assertEquals(0f, readingProgress(-10, 400))
        assertEquals(1f, readingProgress(500, 400))
    }

    @Test
    fun isZero_whenNothingScrolls_orNotMeasuredYet() {
        assertEquals(0f, readingProgress(0, 0))
        assertEquals(0f, readingProgress(0, Int.MAX_VALUE))
    }
}
