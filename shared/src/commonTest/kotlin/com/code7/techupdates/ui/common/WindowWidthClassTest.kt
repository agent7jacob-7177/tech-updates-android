package com.code7.techupdates.ui.common

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowWidthClassTest {
    @Test
    fun windowWidthClass_mapsCompactBelowMediumBreakpoint() {
        assertEquals(WindowWidthClass.Compact, windowWidthClass(0.dp))
        assertEquals(WindowWidthClass.Compact, windowWidthClass(393.dp))
        assertEquals(WindowWidthClass.Compact, windowWidthClass(599.dp))
    }

    @Test
    fun windowWidthClass_mapsMediumBetween600And840Dp() {
        assertEquals(WindowWidthClass.Medium, windowWidthClass(600.dp))
        assertEquals(WindowWidthClass.Medium, windowWidthClass(834.dp))
        assertEquals(WindowWidthClass.Medium, windowWidthClass(839.dp))
    }

    @Test
    fun windowWidthClass_mapsExpandedFrom840DpUp() {
        assertEquals(WindowWidthClass.Expanded, windowWidthClass(840.dp))
        assertEquals(WindowWidthClass.Expanded, windowWidthClass(1280.dp))
    }
}
