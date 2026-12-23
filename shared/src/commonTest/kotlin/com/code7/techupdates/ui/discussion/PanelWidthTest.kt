package com.code7.techupdates.ui.discussion

import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.common.WindowSizeBreakpoints
import com.code7.techupdates.ui.sidebar.SidebarWidth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PanelWidthTest {
    @Test
    fun wideWindows_getThe420Panel() {
        assertEquals(420.dp, discussionPanelWidth(1280.dp))
        assertEquals(420.dp, discussionPanelWidth(1366.dp))
        assertEquals(420.dp, discussionPanelWidth(1920.dp))
    }

    @Test
    fun iPadMiniOnItsSide_getsThe360Panel() {
        assertEquals(360.dp, discussionPanelWidth(1133.dp))
    }

    @Test
    fun narrowestExpandedWindow_getsThe360Panel() {
        assertEquals(360.dp, discussionPanelWidth(WindowSizeBreakpoints.ExpandedWidth))
    }

    @Test
    fun theListNeverGetsLessThan360_atAnyExpandedWidth() {
        var width = WindowSizeBreakpoints.ExpandedWidth
        while (width <= 3000.dp) {
            val list = width - SidebarWidth - discussionPanelWidth(width)
            assertTrue(list >= 360.dp, "list at $width is $list")
            width += 1.dp
        }
    }

    @Test
    fun panelIsNeverNarrowerThan360_norWiderThan420() {
        var width = WindowSizeBreakpoints.ExpandedWidth
        while (width <= 3000.dp) {
            assertTrue(discussionPanelWidth(width) in 360.dp..420.dp)
            width += 1.dp
        }
    }
}
