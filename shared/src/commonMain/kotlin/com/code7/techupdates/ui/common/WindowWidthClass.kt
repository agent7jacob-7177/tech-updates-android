package com.code7.techupdates.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Horizontal window size bucket used to adapt layouts across phone, portrait tablet, and landscape tablet. */
enum class WindowWidthClass {
    Compact,
    Medium,
    Expanded,
}

/** Material 3 width-class thresholds: < 600 dp compact, 600..839 dp medium, >= 840 dp expanded. */
object WindowWidthBreakpoints {
    val Medium = 600.dp
    val Expanded = 840.dp
}

/** Maps an available width in [Dp] to its [WindowWidthClass]. */
fun windowWidthClass(width: Dp): WindowWidthClass =
    when {
        width < WindowWidthBreakpoints.Medium -> WindowWidthClass.Compact
        width < WindowWidthBreakpoints.Expanded -> WindowWidthClass.Medium
        else -> WindowWidthClass.Expanded
    }

val LocalWindowWidthClass = compositionLocalOf { WindowWidthClass.Compact }

/** Measures the available width and provides [WindowWidthClass] via [LocalWindowWidthClass] and [content]. */
@Composable
fun WithWindowWidthClass(
    modifier: Modifier = Modifier,
    content: @Composable (WindowWidthClass) -> Unit,
) {
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val widthClass = windowWidthClass(maxWidth)
        CompositionLocalProvider(LocalWindowWidthClass provides widthClass) {
            content(widthClass)
        }
    }
}
