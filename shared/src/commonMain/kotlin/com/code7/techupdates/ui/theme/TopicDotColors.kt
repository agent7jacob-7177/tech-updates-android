package com.code7.techupdates.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.code7.techupdates.domain.FeedTopic

private val OwnTopicsDark = listOf(Color(0xFFC084FC), Color(0xFFF472B6))
private val OwnTopicsLight = listOf(Color(0xFF9333EA), Color(0xFFBE185D))

/** The dot of [topic]: built-in ones as ever, own ones take turns in the order they were added (rule 9). */
fun ColorScheme.topicDotColor(topic: FeedTopic): Color {
    topic.builtIn?.let { return topicColor(it) }
    val colors = if (surface.luminance() < 0.5f) OwnTopicsDark else OwnTopicsLight
    return colors[(topic.addedIndex ?: 0).mod(colors.size)]
}
