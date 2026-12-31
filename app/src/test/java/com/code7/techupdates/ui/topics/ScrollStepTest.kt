package com.code7.techupdates.ui.topics

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollStepTest {
    @Test
    fun aSecondScrollsAsFar_atAnyFrameRate() {
        listOf(60, 90, 120).forEach { frames ->
            val scrolled = (1..frames).sumOf { scrollStep(720f, 1_000_000_000L / frames).toDouble() }
            assertEquals("$frames Hz", 720.0, scrolled, 0.1)
        }
    }

    @Test
    fun aLongFrame_doesNotJump() {
        assertEquals(36f, scrollStep(720f, 2_000_000_000L), 0.01f)
        assertEquals(-36f, scrollStep(-720f, 2_000_000_000L), 0.01f)
    }
}
