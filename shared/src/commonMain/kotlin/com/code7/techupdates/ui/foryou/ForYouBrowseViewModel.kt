package com.code7.techupdates.ui.foryou

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.ReaderLibrary
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.ui.feed.FeedEvent
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.feed.shown
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the search field shows and the [filter] (debounced search, topic chip) applied to the picks. */
data class ForYouBrowse(
    val searchText: String = "",
    val filter: ForYouFilter = ForYouFilter(),
    /** The user's topics, also the hidden ones; null while they are being read. */
    val topics: List<FeedTopic>? = FeedTopic.Defaults,
)

/**
 * The "For you" screen's search, topic chips and card actions, which work like the feed's; the picks
 * themselves come from [ForYouViewModel]. The search and topic survive process death.
 */
@Suppress("TooManyFunctions") // one entry point per user action
class ForYouBrowseViewModel(
    private val library: ReaderLibrary,
    private val learner: LearnerStore,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val hiddenSites: HiddenSites? = null,
    /** Keeps a site's story for the reader: the candidate source only has the Hacker News ones. */
    private val remember: (Story) -> Unit = {},
    private val topicSettings: TopicSettings? = null,
) : ViewModel() {
    private val searchText = savedState.getStateFlow(KEY_SEARCH, "")
    private val topicId = savedState.getStateFlow(KEY_TOPIC, "")
    private val query = MutableStateFlow(searchText.value.trim())
    private val laterIds: StateFlow<Set<String>> =
        library.laterIds().stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    private val events = Channel<FeedEvent>(Channel.BUFFERED)
    private val topics = MutableStateFlow(FeedTopic.Defaults.takeIf { topicSettings == null })

    val uiEvents: Flow<FeedEvent> = events.receiveAsFlow()

    val uiState: StateFlow<ForYouBrowse> =
        combine(searchText, query, topicId, topics, ::browse)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                browse(searchText.value, query.value, topicId.value, topics.value),
            )

    init {
        viewModelScope.launch { applySearch() }
        viewModelScope.launch { followTopics() }
    }

    /** A selected topic that is now hidden or deleted gives way to "All", and stays given up. */
    private suspend fun followTopics() {
        topicSettings?.topics?.collect { all ->
            if (all.shown(topicId.value) == null) savedState[KEY_TOPIC] = ""
            topics.value = all
        }
    }

    private fun browse(
        text: String,
        query: String,
        topicId: String,
        topics: List<FeedTopic>?,
    ): ForYouBrowse {
        val own = topics?.shown(topicId)?.takeIf { it.builtIn == null }
        return ForYouBrowse(text, ForYouFilter(query, topicId, own), topics)
    }

    @OptIn(FlowPreview::class)
    private suspend fun applySearch() {
        searchText.debounce(FeedViewModel.SEARCH_DEBOUNCE_MS).map(String::trim).collect { query.value = it }
    }

    fun onSearchTextChange(text: String) {
        savedState[KEY_SEARCH] = text
    }

    /** Takes [domain] and its subdomains out of the Hacker News picks. */
    fun hideSite(domain: String) {
        viewModelScope.launch { hiddenSites?.hide(domain) }
    }

    fun selectTopic(topicId: String) {
        val known = topicId.isEmpty() || topics.value?.shown(topicId) != null
        if (known) savedState[KEY_TOPIC] = topicId
    }

    /** Selects a topic that was just added: [selectTopic] ignores it until it has arrived here. */
    fun selectWhenKnown(topicId: String) {
        viewModelScope.launch {
            topics.first { it?.shown(topicId) != null }
            selectTopic(topicId)
        }
    }

    /** A card stayed on screen: a mild "not interested" signal, unless it is saved. */
    fun onCardShown(story: Story) {
        if (story.id in laterIds.value) return
        viewModelScope.launch { learner.recordImpression(story) }
    }

    /** A card was tapped: as [FeedViewModel.onOpen]. */
    fun onOpen(
        story: Story,
        opensInReader: Boolean,
    ) {
        if (opensInReader && story.isFeedStory) remember(story)
        viewModelScope.launch {
            learner.record(SignalKind.OPEN, story)
            if (!opensInReader) {
                library.markRead(story, ReadHow.CONTINUE)?.let { events.send(FeedEvent.MarkedRead(it)) }
            }
        }
    }

    fun toggleLater(story: Story) {
        viewModelScope.launch {
            val saved = library.toggleLater(story)
            events.send(FeedEvent.LaterToggled(story, saved))
        }
    }

    fun undoToggleLater(event: FeedEvent.LaterToggled) {
        viewModelScope.launch { library.toggleLater(event.story, !event.saved) }
    }

    /** "Mark read": the story leaves the list. */
    fun markRead(story: Story) {
        viewModelScope.launch {
            library.markRead(story, ReadHow.MANUAL)?.let { events.send(FeedEvent.MarkedRead(it)) }
        }
    }

    fun undoMarkRead(event: FeedEvent.MarkedRead) {
        viewModelScope.launch { library.undoMarkRead(event.receipt) }
    }

    /** The reader marked [receipt]'s story read on its way back here: offer the same Undo. */
    fun showMarkedRead(receipt: ReadReceipt) {
        viewModelScope.launch { events.send(FeedEvent.MarkedRead(receipt, fromReader = true)) }
    }

    companion object {
        private const val KEY_SEARCH = "search"
        private const val KEY_TOPIC = "topic"

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    ForYouBrowseViewModel(
                        library = container.libraryRepository,
                        learner = container.learnerStore,
                        savedState = createSavedStateHandle(),
                        hiddenSites = container.hiddenSites,
                        remember = container.storyRepository::remember,
                        topicSettings = container.topicSettings,
                    )
                }
            }
    }
}
