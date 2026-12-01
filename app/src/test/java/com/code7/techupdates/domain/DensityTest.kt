package com.code7.techupdates.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DensityTest {
    @Test
    fun fromId_roundTripsEveryDensity() {
        Density.entries.forEach { assertEquals(it, Density.fromId(it.id)) }
    }

    @Test
    fun fromId_fallsBackToComfortable() {
        assertEquals(Density.COMFORTABLE, Density.fromId(null))
        assertEquals(Density.COMFORTABLE, Density.fromId(""))
        assertEquals(Density.COMFORTABLE, Density.fromId("COMPACT"))
    }
}
