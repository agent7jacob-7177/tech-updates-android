package com.code7.techupdates.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much of a screen's bottom the system bars cover (the gesture bar), which its scrolling content takes as
 * content padding: the list then draws to the window's edge and its last row can still be scrolled clear. Zero on
 * phones (the bottom bar covers it) and wherever something else sits below the screen (the discussion sheet).
 */
val LocalBottomEdge = compositionLocalOf { 0.dp }

/**
 * [content] of a Scaffold laid out with [padding] but without its bottom: that goes to [LocalBottomEdge], for the
 * lists to use as content padding. With no bottom padding (phones) nothing changes.
 */
@Composable
fun BottomEdgeContent(
    padding: PaddingValues,
    content: @Composable (PaddingValues) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val withoutBottom =
        PaddingValues.Absolute(
            left = padding.calculateLeftPadding(direction),
            top = padding.calculateTopPadding(),
            right = padding.calculateRightPadding(direction),
        )
    val bottom: Dp = padding.calculateBottomPadding()
    CompositionLocalProvider(LocalBottomEdge provides bottom) { content(withoutBottom) }
}
