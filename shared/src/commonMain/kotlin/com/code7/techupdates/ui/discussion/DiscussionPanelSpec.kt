package com.code7.techupdates.ui.discussion

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.sidebar.SidebarWidth

/** Sizes of the discussion panel at the right of an Expanded window. */
object DiscussionPanelSpec {
    /** The panel's usual width. */
    val Width = 420.dp

    /** Its width on narrower Expanded windows (iPad mini on its side, 1133 dp). */
    val NarrowWidth = 360.dp

    /** The list between sidebar and panel must keep at least this much, or the panel gives way to [NarrowWidth]. */
    val ListMinWidth = 440.dp
}

/**
 * The panel's width in a window [windowWidth] wide: [DiscussionPanelSpec.Width] when the list keeps at least
 * [DiscussionPanelSpec.ListMinWidth] beside it, else [DiscussionPanelSpec.NarrowWidth]. The narrowest Expanded window
 * (1080 dp) then still leaves the list 440 dp, and a row never gets less than the 360 dp it is designed for.
 */
fun discussionPanelWidth(
    windowWidth: Dp,
    sidebarWidth: Dp = SidebarWidth,
): Dp {
    val listWithWidePanel = windowWidth - sidebarWidth - DiscussionPanelSpec.Width
    return if (listWithWidePanel >= DiscussionPanelSpec.ListMinWidth) {
        DiscussionPanelSpec.Width
    } else {
        DiscussionPanelSpec.NarrowWidth
    }
}

/** Sizes of the discussion sheet at the bottom of a Tall window (a tablet held upright). */
object DiscussionSheetSpec {
    /** The sheet's share of the window's height. */
    const val HEIGHT_SHARE = 0.45f

    /** How long it takes to open and close (not with reduced motion). */
    const val ANIMATION_MILLIS = 250
}

/** Where the discussion is: the panel at the right of an Expanded window, or the sheet at the bottom of a Tall one. */
enum class PanelLayout {
    Side,
    Sheet,
}
