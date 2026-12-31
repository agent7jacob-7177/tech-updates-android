package com.code7.techupdates.ui.topics

import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.TopicLimits

/** The Topics screen. [isLoading] is true until the stored topics have been read. */
data class TopicsUiState(
    val isLoading: Boolean = true,
    /** All topics, shown and hidden, in the user's order. */
    val topics: List<FeedTopic> = emptyList(),
    /** The own topic "Delete?" asks about. */
    val deleting: FeedTopic? = null,
    val confirmingReset: Boolean = false,
) {
    val isFull: Boolean get() = topics.count { it.builtIn == null } >= TopicLimits.MAX_OWN_TOPICS
}

/** UI callbacks, defaulted for previews. */
data class TopicsActions(
    val onBack: () -> Unit = {},
    val onSetVisible: (id: String, visible: Boolean) -> Unit = { _, _ -> },
    /** Puts the topic at this index of the list. */
    val onMove: (id: String, toIndex: Int) -> Unit = { _, _ -> },
    val onAdd: () -> Unit = {},
    val onEdit: (id: String) -> Unit = {},
    val onRequestDelete: (id: String) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onRequestReset: () -> Unit = {},
    val onConfirmReset: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
)
