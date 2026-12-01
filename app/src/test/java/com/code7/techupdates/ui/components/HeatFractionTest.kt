package com.code7.techupdates.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class HeatFractionTest {
    @Test
    fun isShareOfTheMaximum() {
        assertEquals(0.5f, heatFraction(points = 150, maxPoints = 300), 0f)
        assertEquals(1f, heatFraction(points = 300, maxPoints = 300), 0f)
    }

    @Test
    fun isClampedToZeroAndOne() {
        assertEquals(1f, heatFraction(points = 900, maxPoints = 300), 0f)
        assertEquals(0f, heatFraction(points = -5, maxPoints = 300), 0f)
    }

    @Test
    fun isZeroWithoutAMaximum() {
        assertEquals(0f, heatFraction(points = 0, maxPoints = 0), 0f)
        assertEquals(0f, heatFraction(points = 10, maxPoints = 0), 0f)
    }
}
