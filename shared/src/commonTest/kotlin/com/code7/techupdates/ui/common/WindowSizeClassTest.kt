package com.code7.techupdates.ui.common

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class WindowSizeClassTest {
    private fun sizeClass(
        width: Int,
        height: Int,
    ) = windowSizeClass(width.dp, height.dp)

    @Test
    fun phones_keepTheBottomBar() {
        assertEquals(WindowSizeClass.Compact, sizeClass(393, 851))
        assertEquals(WindowSizeClass.Medium, sizeClass(915, 412))
        assertEquals(WindowSizeClass.Medium, sizeClass(960, 440))
    }

    @Test
    fun tabletsOnTheirSide_areExpanded() {
        assertEquals(WindowSizeClass.Expanded, sizeClass(1133, 744))
        assertEquals(WindowSizeClass.Expanded, sizeClass(1194, 834))
        assertEquals(WindowSizeClass.Expanded, sizeClass(1376, 1032))
        assertEquals(WindowSizeClass.Expanded, sizeClass(1280, 800))
    }

    @Test
    fun tabletsUpright_areTall() {
        assertEquals(WindowSizeClass.Tall, sizeClass(744, 1133))
        assertEquals(WindowSizeClass.Tall, sizeClass(834, 1194))
        assertEquals(WindowSizeClass.Tall, sizeClass(1032, 1376))
        assertEquals(WindowSizeClass.Tall, sizeClass(800, 1280))
        assertNotEquals(WindowSizeClass.Expanded, sizeClass(834, 1194))
        assertNotEquals(WindowSizeClass.Expanded, sizeClass(1032, 1376))
    }

    @Test
    fun smallWindowsAndLowTablets_keepTheBottomBar() {
        assertEquals(WindowSizeClass.Medium, sizeClass(673, 841))
        assertEquals(WindowSizeClass.Medium, sizeClass(1024, 768))
        assertEquals(WindowSizeClass.Compact, sizeClass(393, 851))
    }

    @Test
    fun tallNeedsBothWidthAndHeight() {
        assertEquals(WindowSizeClass.Tall, sizeClass(700, 800))
        assertEquals(WindowSizeClass.Medium, sizeClass(699, 800))
        assertEquals(WindowSizeClass.Medium, sizeClass(700, 799))
        assertEquals(WindowSizeClass.Tall, sizeClass(1079, 800))
    }

    @Test
    fun widthBuckets() {
        assertEquals(WindowSizeClass.Compact, sizeClass(0, 0))
        assertEquals(WindowSizeClass.Compact, sizeClass(599, 900))
        assertEquals(WindowSizeClass.Medium, sizeClass(600, 900))
        assertEquals(WindowSizeClass.Medium, sizeClass(699, 900))
        assertEquals(WindowSizeClass.Medium, sizeClass(839, 700))
        assertEquals(WindowSizeClass.Medium, sizeClass(1079, 700))
    }

    @Test
    fun expandedNeedsBothWidthAndHeight() {
        assertEquals(WindowSizeClass.Expanded, sizeClass(1080, 600))
        assertEquals(WindowSizeClass.Medium, sizeClass(1080, 599))
        assertEquals(WindowSizeClass.Medium, sizeClass(1079, 600))
        // Wide but low, e.g. a tablet window in split screen or a big foldable's cover screen.
        assertEquals(WindowSizeClass.Medium, sizeClass(1400, 500))
    }
}
