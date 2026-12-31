package com.code7.techupdates.ui.topics

import androidx.compose.runtime.Composable
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.ui.feed.labelRes
import org.jetbrains.compose.resources.stringResource

/** The name of [topic] as the chips show it. */
@Composable
internal fun topicName(topic: FeedTopic): String = topic.builtIn?.let { stringResource(it.labelRes) } ?: topic.label
