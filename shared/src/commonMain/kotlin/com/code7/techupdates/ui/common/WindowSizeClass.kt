package com.code7.techupdates.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much room the window gives the app: [Compact] and [Medium] keep the bottom bar (phones, portrait
 * tablets), [Expanded] has a sidebar beside the content.
 */
enum class WindowSizeClass {
    Compact,
    Medium,
    Expanded,
}

/** Thresholds of [windowSizeClass]. */
object WindowSizeBreakpoints {
    /** From this width on, a window is at least [WindowSizeClass.Medium]. */
    val Medium = 600.dp

    /** Expanded needs at least this width ... */
    val ExpandedWidth = 1080.dp

    /** ... and this height: a phone on its side is wide but low, and would be left with a feed of 150 dp. */
    val ExpandedHeight = 600.dp
}

/** Maps the window's [width] and [height] to its [WindowSizeClass]. */
fun windowSizeClass(
    width: Dp,
    height: Dp,
): WindowSizeClass =
    when {
        width >= WindowSizeBreakpoints.ExpandedWidth && height >= WindowSizeBreakpoints.ExpandedHeight -> {
            WindowSizeClass.Expanded
        }

        width >= WindowSizeBreakpoints.Medium -> {
            WindowSizeClass.Medium
        }

        else -> {
            WindowSizeClass.Compact
        }
    }

val LocalWindowSizeClass = compositionLocalOf { WindowSizeClass.Compact }

/** The window's width, set with [LocalWindowSizeClass]; the discussion panel's width depends on it. */
val LocalWindowWidth = compositionLocalOf { 0.dp }

/** True when the app shell shows the sidebar, so the controls it holds are left out of the screens. */
val isExpandedWindow: Boolean
    @Composable get() = LocalWindowSizeClass.current == WindowSizeClass.Expanded

/** Measures the available size and provides [WindowSizeClass] via [LocalWindowSizeClass] and [content]. */
@Composable
fun WithWindowSizeClass(
    modifier: Modifier = Modifier,
    content: @Composable (WindowSizeClass) -> Unit,
) {
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val sizeClass = windowSizeClass(maxWidth, maxHeight)
        CompositionLocalProvider(LocalWindowSizeClass provides sizeClass, LocalWindowWidth provides maxWidth) {
            content(sizeClass)
        }
    }
}
