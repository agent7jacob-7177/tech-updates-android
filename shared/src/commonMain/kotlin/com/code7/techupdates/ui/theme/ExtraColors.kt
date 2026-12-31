package com.code7.techupdates.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic

/** Colour for "hot" point counts (web `.meta .hot`), picked to contrast with the current surface. */
val ColorScheme.hot: Color get() = if (surface.luminance() < 0.5f) HotDark else HotLight

/** Swipe background of "Read later", the same in both themes; its content is [onSwipeAction]. */
val ColorScheme.saveAction: Color get() = Indigo600

/** Swipe background of "Mark read", the same in both themes; its content is [onSwipeAction]. */
val ColorScheme.readAction: Color get() = Teal700

/** Content colour on [saveAction] and [readAction]. */
val ColorScheme.onSwipeAction: Color get() = Color.White

/** Rail colour for comment nesting [level] (1-based), cycling through a palette tuned for the surface. */
fun ColorScheme.commentRail(level: Int): Color {
    val rails = if (surface.luminance() < 0.5f) RailsDark else RailsLight
    return rails[(level - 1).mod(rails.size)]
}

/** Colour of [topic]'s dot and tag border. For text use [topicTextColor]. */
fun ColorScheme.topicColor(topic: Topic): Color =
    when (topic) {
        Topic.AI -> commentRail(1)
        Topic.ML -> commentRail(5)
        Topic.SECURITY -> commentRail(4)
        Topic.PROGRAMMING -> commentRail(2)
        Topic.HARDWARE -> commentRail(3)
        Topic.SPACE -> commentRail(6)
        Topic.STARTUPS -> hot
        else -> primary
    }

/** Built-in topics keep their colour; own ones take turns with two, in the order they were added. */
fun ColorScheme.topicColor(topic: FeedTopic): Color {
    topic.builtIn?.let { return topicColor(it) }
    val own = if (surface.luminance() < 0.5f) OwnTopicsDark else OwnTopicsLight
    return own[(topic.addedIndex ?: 0).mod(own.size)]
}

/** Text that says something is fine: the second rail, a teal, made readable. */
val ColorScheme.okText: Color get() = readableOnSurface(commentRail(2))

/**
 * [topicColor] moved toward [ColorScheme.onSurface] until it is readable as small text on
 * [ColorScheme.surface] (most light rails are below 4.5:1 on their own).
 */
fun ColorScheme.topicTextColor(topic: Topic): Color = readableOnSurface(topicColor(topic))

fun ColorScheme.topicTextColor(topic: FeedTopic): Color = readableOnSurface(topicColor(topic))

private fun ColorScheme.readableOnSurface(base: Color): Color =
    (0..Contrast.STEPS)
        .map { lerp(base, onSurface, it / Contrast.STEPS.toFloat()) }
        .firstOrNull { contrast(it, surface) >= Contrast.MIN_TEXT }
        ?: onSurface

/** WCAG contrast ratio of two opaque colours. */
internal fun contrast(
    a: Color,
    b: Color,
): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

internal object Contrast {
    /** WCAG AA for body text. */
    const val MIN_TEXT = 4.5f

    /** Steps tried between a colour and the text colour. */
    const val STEPS = 20
}
