package com.code7.techupdates.ui.comments

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.code7.techupdates.ui.theme.Contrast
import com.code7.techupdates.ui.theme.commentRail
import com.code7.techupdates.ui.theme.contrast

private object Tint {
    const val BODY = 0.88f
    const val CHIP = 0.14f
}

/** Comment text: slightly softer than the story title. */
internal val ColorScheme.commentBody: Color get() = lerp(background, onSurface, Tint.BODY)

/** Background of the "replies hidden" chip: the rail colour of [level], faintly. */
internal fun ColorScheme.foldChip(level: Int): Color = lerp(background, commentRail(level), Tint.CHIP)

/**
 * The rail colour of [level], moved toward [ColorScheme.onSurface] until it is readable as small text
 * on [on], like `topicTextColor`.
 */
internal fun ColorScheme.commentRailText(
    level: Int,
    on: Color = background,
): Color {
    val rail = commentRail(level)
    return (0..Contrast.STEPS)
        .map { lerp(rail, onSurface, it / Contrast.STEPS.toFloat()) }
        .firstOrNull { contrast(it, on) >= Contrast.MIN_TEXT }
        ?: onSurface
}
