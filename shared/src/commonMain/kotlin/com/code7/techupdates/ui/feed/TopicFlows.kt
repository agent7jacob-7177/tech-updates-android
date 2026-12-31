package com.code7.techupdates.ui.feed

import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.domain.FeedTopic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The user's topics; without a store (tests, previews) the ones of a new install. */
internal fun TopicSettings?.topicsOrDefaults(): Flow<List<FeedTopic>> = this?.topics ?: flowOf(FeedTopic.Defaults)

/** The topic [id] names while it is shown; null is "All" (also for a hidden or deleted one). */
internal fun List<FeedTopic>.shown(id: String): FeedTopic? = firstOrNull { it.id == id && it.visible }
