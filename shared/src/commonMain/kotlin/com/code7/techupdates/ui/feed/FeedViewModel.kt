package com.code7.techupdates.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.FeedSource
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.Page
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.ReaderLibrary
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.addressKey
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.isOnHiddenSite
import com.code7.techupdates.data.local.FeedSettings
import com.code7.techupdates.data.toItem
import com.code7.techupdates.domain.FeedMix
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.MixInput
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.hackerNewsOn
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.foryou.LearnerData
import com.code7.techupdates.ui.foryou.ModelCache
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Feed screen (port of the web app's `load()` / `render()` for the live feeds). [nowEpochSec] is
 * the clock used for `timeAgo` labels.
 */
@Suppress("TooManyFunctions") // one entry point per user action
class FeedViewModel(
    private val stories: FeedSource,
    private val library: ReaderLibrary,
    private val learner: LearnerStore,
    private val settings: FeedSettings,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    feedStories: FeedStories? = null,
    sourceSettings: SourceSettings? = null,
    private val hiddenSites: HiddenSites? = null,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val topicSettings: TopicSettings? = null,
) : ViewModel() {
    private enum class Status { LOADING, LOADED, ERROR }

    private data class State(
        val restored: Boolean = false,
        val tab: FeedTab = FeedTab.TOP,
        val topicId: String = "",
        /** The user's topics; null while they are being read. */
        val topics: List<FeedTopic>? = null,
        val searchText: String = "",
        /** Applied (debounced, trimmed) search query. */
        val query: String = "",
        val status: Status = Status.LOADING,
        /** The Hacker News pages loaded for this list. */
        val pages: List<List<Story>> = emptyList(),
        val page: Int = 0,
        val nbPages: Int = 1,
        val offlineSince: Long? = null,
        val refreshing: Boolean = false,
        val appending: Boolean = false,
        val appendFailed: Boolean = false,
        val now: Long = 0,
        /** Every source; null until read, and then as with Hacker News alone. */
        val sources: List<Source>? = null,
        val statuses: Map<String, SourceStatus> = emptyMap(),
        /** The site picked in the "Sites" filter; "" is all of them. */
        val picked: String = "",
        /** The site stories in the list: taken when it loads, so that paging does not move them. */
        val siteStories: List<Story> = emptyList(),
        /** The learned interest, taken with [siteStories]; null while too little is learned. */
        val affinity: ((Story) -> Double)? = null,
        val sitesRefreshing: Boolean = false,
        /** A refresh of the sites has finished, so an empty list is really empty. */
        val sitesRefreshed: Boolean = false,
        /** No site that was tried answered. */
        val sitesFailed: Boolean = false,
    ) {
        /** Null for "All". */
        val selectedTopic: FeedTopic? get() = topics?.shown(topicId)

        fun query(page: Int) =
            FeedQuery(tab.type, topicId, query, page, ownTopic = selectedTopic?.takeIf { it.builtIn == null })

        val hackerNewsOn: Boolean get() = sources?.hackerNewsOn != false

        /** The sources that are on. */
        val on: List<Source> get() = sources.orEmpty().filter { it.enabled }

        /** The websites that are on. */
        val sites: List<Source> get() = on.filter { it.id != Source.HN_ID }

        /** [picked] while the filter offers it: its source is on, and so is a second one. */
        val sourceId: String get() = picked.takeIf { id -> on.size >= 2 && on.any { it.id == id } }.orEmpty()

        val showsHackerNews: Boolean get() = hackerNewsOn && (sourceId.isEmpty() || sourceId == Source.HN_ID)
    }

    private val initialTopics = FeedTopic.Defaults.takeIf { topicSettings == null }
    private val state = MutableStateFlow(State(topics = initialTopics))
    private val searchInput = MutableStateFlow("")
    private val laterIds: StateFlow<Set<String>> =
        library.laterIds().stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    private val events = Channel<FeedEvent>(Channel.BUFFERED)
    private var loadJob: Job? = null
    private var sitesJob: Job? = null
    private val models = ModelCache(computeDispatcher)
    private val feeds = feedStories
    private val sourceSettings = sourceSettings
    private val report = RequestReport(viewModelScope)

    /** How a refresh or Retry the user asked for ended, for the screen to play. */
    val requestFeedback: Flow<FeedbackEvent> = report.feedback

    val uiEvents: Flow<FeedEvent> = events.receiveAsFlow()

    val uiState: StateFlow<FeedUiState> =
        combine(
            state,
            laterIds,
            library.readIds(),
            hiddenSites?.hidden ?: flowOf(emptyList()),
        ) { s, later, read, hidden ->
            s.toUi(later, read, hidden)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            FeedUiState(topics = initialTopics),
        )

    init {
        viewModelScope.launch {
            val tab = FeedTab.fromId(settings.selectedFeed.first())
            val topics = topicSettings.topicsOrDefaults().first()
            val selected = settings.selectedTopic.first()
            val topicId = topics.shown(selected)?.id.orEmpty()
            val sources = sourceSettings?.sources?.first()
            state.update {
                it.copy(restored = true, tab = tab, topicId = topicId, topics = topics, sources = sources)
            }
            load(forceRefresh = false, keepContent = false)
            launch { followTopics() }
            followSources()
        }
        viewModelScope.launch { observeSearch() }
        viewModelScope.launch {
            sourceSettings?.statuses?.collect { map -> state.update { it.copy(statuses = map) } }
        }
    }

    /**
     * The topics changed. The list is built again when the selected one was edited, or is now hidden or deleted
     * (then it is "All"); a new order or a change to another topic keeps the list.
     */
    private suspend fun followTopics() {
        topicSettings?.topics?.collect { all ->
            val before = state.value.selectedTopic
            state.update { it.copy(topics = all, topicId = all.shown(it.topicId)?.id.orEmpty()) }
            if (state.value.selectedTopic != before) load(forceRefresh = false, keepContent = false)
        }
    }

    /** A source was switched on or off, added or removed: the list is built again. */
    private suspend fun followSources() {
        sourceSettings?.sources?.collect { all ->
            val before = state.value.sources
            // A pick the filter no longer offers is forgotten, so that it does not come back by itself.
            state.update {
                val next = it.copy(sources = all)
                next.copy(picked = next.sourceId)
            }
            if (before.onIds() != all.onIds()) {
                // A running refresh does not know a new site.
                sitesJob?.cancel()
                state.update { it.copy(sitesRefreshing = false, sitesRefreshed = false, sitesFailed = false) }
                load(forceRefresh = false, keepContent = false)
            }
        }
    }

    private fun List<Source>?.onIds() = orEmpty().filter { it.enabled }.map { it.id }

    /** News is on screen, also on the way back to it: refresh the sites that are due. */
    fun onShown() {
        if (state.value.restored) refreshSites(force = false)
    }

    /** Takes [domain] and its subdomains out of the Hacker News lists. */
    fun hideSite(domain: String) {
        viewModelScope.launch { hiddenSites?.hide(domain) }
    }

    /** Narrows the lists to one site; "" shows all of them. */
    fun selectSource(sourceId: String) = state.update { it.copy(picked = sourceId) }

    @OptIn(FlowPreview::class)
    private suspend fun observeSearch() {
        searchInput
            .debounce(SEARCH_DEBOUNCE_MS)
            .map(String::trim)
            .distinctUntilChanged()
            .collect { q ->
                if (q == state.value.query) return@collect
                state.update { it.copy(query = q) }
                if (state.value.restored) load(forceRefresh = false, keepContent = false)
            }
    }

    fun selectTab(tab: FeedTab) {
        if (tab == state.value.tab) return
        state.update { it.copy(tab = tab) }
        viewModelScope.launch { settings.setSelectedFeed(tab.id) }
        load(forceRefresh = false, keepContent = false)
    }

    fun selectTopic(topicId: String) {
        val known = topicId.isEmpty() || state.value.topics?.shown(topicId) != null
        if (topicId == state.value.topicId || !known) return
        state.update { it.copy(topicId = topicId) }
        viewModelScope.launch { settings.setSelectedTopic(topicId) }
        load(forceRefresh = false, keepContent = false)
    }

    /** Selects a topic that was just added: [selectTopic] ignores it until it has arrived here. */
    fun selectWhenKnown(topicId: String) {
        viewModelScope.launch {
            state.first { it.restored && it.topics?.shown(topicId) != null }
            selectTopic(topicId)
        }
    }

    fun onSearchTextChange(text: String) {
        state.update { it.copy(searchText = text) }
        searchInput.value = text
    }

    /** Pull-to-refresh: bypasses the cache, keeps current cards visible meanwhile. */
    fun refresh() = ask(pulled = true) { load(forceRefresh = true, keepContent = state.value.status == Status.LOADED) }

    /** Retry from the error state. */
    fun retry() = ask(pulled = false) { load(forceRefresh = true, keepContent = false) }

    /** Next page (infinite scroll / "Load more"), also retries a failed append. */
    fun loadMore() {
        val s = state.value
        val query = s.query(s.page + 1)
        val busy = s.appending || s.refreshing || loadJob?.isActive == true
        val canLoad = s.hackerNewsOn && s.status == Status.LOADED && s.page + 1 < s.nbPages
        if (busy || !canLoad) return
        // After a failed append only the footer's Retry asks again.
        val retrying = s.appendFailed
        state.update { it.copy(appending = true, appendFailed = false) }
        loadJob =
            viewModelScope.launch {
                stories.feed(query).fold(
                    onSuccess = { page ->
                        state.update {
                            it.copy(
                                pages = it.pages + listOf(page.stories),
                                page = page.page,
                                nbPages = page.nbPages,
                                appending = false,
                            )
                        }
                    },
                    onFailure = { state.update { it.copy(appending = false, appendFailed = true) } },
                )
            }
        if (retrying) {
            report.watch(listOfNotNull(loadJob)) { FeedbackEvent.FAILED.takeIf { state.value.appendFailed } }
        }
    }

    /** A card stayed on screen for [IMPRESSION_DELAY_MS]: a mild "not interested" signal (JS `io`). */
    fun onCardShown(story: Story) {
        if (story.id in laterIds.value) return
        viewModelScope.launch { learner.recordImpression(story) }
    }

    /**
     * A card was tapped: record an OPEN signal and keep a story that [opensInReader] for the reader. One that opens
     * on its site is marked read, as the reader's "Continue on <site>" does.
     */
    fun onOpen(
        story: Story,
        opensInReader: Boolean,
    ) {
        if (opensInReader) stories.remember(story)
        viewModelScope.launch {
            learner.record(SignalKind.OPEN, story)
            if (!opensInReader) {
                library.markRead(story, ReadHow.CONTINUE)?.let { events.send(FeedEvent.MarkedRead(it)) }
            }
        }
    }

    /** Remembers [story] before opening its comments. */
    fun onOpenComments(story: Story) = stories.remember(story)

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

    /** Runs the user's [request] and reports how it ended, unless the list is another one by then. */
    private fun ask(
        pulled: Boolean,
        request: () -> Unit,
    ) {
        val before = uiState.value.content.storyIds()
        request()
        val list = state.value.listKey()
        val sites = sitesJob.takeIf { feeds != null && state.value.sites.isNotEmpty() }
        report.watch(listOfNotNull(loadJob, sites)) {
            if (state.value.listKey() == list) outcome(before, pulled) else null
        }
    }

    private suspend fun outcome(
        before: Set<String>?,
        pulled: Boolean,
    ): FeedbackEvent? {
        val now = state.value
        // A page appended meanwhile is not something the refresh brought.
        val refreshed =
            now.copy(pages = now.pages.take(1), page = 0).toUi(
                laterIds.value,
                library.readIds().first(),
                hiddenSites?.hidden?.first().orEmpty(),
            )
        return refreshFeedback(before, refreshed.content.storyIds().orEmpty(), now.failed(), pulled)
    }

    private fun State.listKey() = listOf(tab, topicId, query, sourceId, on.map { it.id })

    /** Whether what the list shows could not be fetched. */
    private suspend fun State.failed(): Boolean =
        when {
            showsHackerNews -> {
                status == Status.ERROR || offlineSince != null
            }

            sitesFailed -> {
                true
            }

            else -> {
                sourceSettings
                    ?.statuses
                    ?.first()
                    ?.get(sourceId)
                    ?.failing == true
            }
        }

    /** Null while the list is loading. */
    private fun FeedContent.storyIds(): Set<String>? =
        when (this) {
            FeedContent.Loading -> null
            FeedContent.Error -> emptySet()
            is FeedContent.Stories -> cards.mapTo(HashSet()) { it.story.id }
        }

    private fun load(
        forceRefresh: Boolean,
        keepContent: Boolean,
    ) {
        loadJob?.cancel()
        // Retry with no headline stored goes back to the first-load state, not to the last failure.
        if (forceRefresh && !keepContent && state.value.siteStories.isEmpty()) {
            state.update { it.copy(sitesRefreshed = false, sitesFailed = false) }
        }
        val query = state.value.query(0)
        val hackerNewsOn = state.value.hackerNewsOn
        state.update {
            if (keepContent) {
                it.copy(refreshing = true, appending = false, appendFailed = false)
            } else {
                it.copy(status = Status.LOADING, refreshing = false, appending = false, appendFailed = false)
            }
        }
        loadJob =
            viewModelScope.launch {
                val result = if (hackerNewsOn) stories.feed(query, forceRefresh) else Result.success(NoPage)
                // Read after the pages, so that a refresh of the sites that ended meanwhile is in it.
                val sites = storedSiteStories()
                val affinity = learnedInterest(sites)
                state.update {
                    val next = it.copy(siteStories = sites, affinity = affinity, now = nowEpochSec())
                    result.fold(
                        onSuccess = { page -> next.withPage(page) },
                        onFailure = { next.copy(status = Status.ERROR, pages = emptyList(), refreshing = false) },
                    )
                }
            }
        refreshSites(forceRefresh)
    }

    private suspend fun storedSiteStories(): List<Story> =
        if (state.value.sites.isEmpty()) emptyList() else feeds?.siteStories?.first().orEmpty()

    /** Nothing to reorder, and so nothing to read, without site stories. */
    private suspend fun learnedInterest(sites: List<Story>): ((Story) -> Double)? {
        val data =
            sites.takeIf { it.isNotEmpty() }?.let {
                LearnerData(
                    learner.events().firstOrNull().orEmpty(),
                    learner.impressions().firstOrNull().orEmpty(),
                )
            }
        return data?.takeIf { it.positives >= Ranking.MIN_SIGNALS }?.let {
            val model = models.modelFor(it)
            val known = HashMap<String, Double>()
            ({ story: Story -> known.getOrPut(story.id) { model.score(story.toItem()).affinity } })
        }
    }

    /**
     * Fetches the sites that are due, or all of them with [force]; Hacker News is not asked. The list takes what
     * they brought only while it shows its first page: later pages keep their places.
     */
    private fun refreshSites(force: Boolean) {
        val source = feeds ?: return
        if (state.value.sites.isEmpty() || (sitesJob?.isActive == true && !force)) return
        sitesJob?.cancel()
        state.update { it.copy(sitesRefreshing = force) }
        sitesJob =
            viewModelScope.launch {
                // After a failure the age does not count: a connection that is back is used at once.
                val result = source.refreshSites(force || state.value.sitesFailed)
                val sites = storedSiteStories()
                val affinity = learnedInterest(sites)
                state.update {
                    val done =
                        it.copy(sitesRefreshing = false, sitesRefreshed = true, sitesFailed = result.isFailure)
                    if (it.page > 0 || it.appending) {
                        done
                    } else {
                        done.copy(siteStories = sites, affinity = it.affinity ?: affinity, now = nowEpochSec())
                    }
                }
            }
    }

    private fun State.withPage(page: Page) =
        copy(
            status = Status.LOADED,
            pages = listOf(page.stories),
            page = page.page,
            nbPages = page.nbPages,
            offlineSince = page.fetchedAtEpochSec.takeIf { page.offline },
            refreshing = false,
        )

    private fun State.toUi(
        later: Set<String>,
        read: Set<String>,
        hidden: List<String>,
    ): FeedUiState {
        // Every source is off or removed.
        val noSource = sources?.none { it.enabled } == true
        val picked = sourceId
        return FeedUiState(
            tab = tab,
            topicId = topicId,
            topics = topics,
            searchText = searchText,
            query = query,
            content =
                if (showsHackerNews) {
                    withHackerNews(later, read, hidden)
                } else {
                    sitesAlone(later, read, noSource)
                },
            isRefreshing = if (showsHackerNews) refreshing else sitesRefreshing,
            sites = on.map { SiteUi(it.id, it.name, domainOf(it.siteUrl)) },
            sourceId = picked,
            noSource = noSource,
            noStoriesYet = !showsHackerNews && !noSource && !hasStored(picked),
            ranked = picked == Source.HN_ID || sites.isEmpty(),
        )
    }

    /** Whether a headline of the sites (of [picked], if any) is stored, whatever the list shows of it. */
    private fun State.hasStored(picked: String) = siteStories.any { picked.isEmpty() || it.sourceId == picked }

    /** The list while Hacker News is in it: it waits for the pages, and site stories do without them. */
    private fun State.withHackerNews(
        later: Set<String>,
        read: Set<String>,
        hidden: List<String>,
    ): FeedContent {
        val failed = status == Status.ERROR
        val news = if (failed) emptyList() else pages.map { page -> page.filterNot { isOnHiddenSite(it.url, hidden) } }
        val others = siteLanes(sourceId)
        val hasMore = !failed && page + 1 < nbPages
        return when {
            status == Status.LOADING -> {
                FeedContent.Loading
            }

            failed && others.all { it.isEmpty() } -> {
                FeedContent.Error
            }

            else -> {
                list(
                    mixed(news, hasMore, others),
                    later,
                    read,
                    canLoadMore = hasMore,
                    offlineSince = if (failed) sitesOfflineSince() else offlineSince,
                )
            }
        }
    }

    private fun State.sitesAlone(
        later: Set<String>,
        read: Set<String>,
        noSource: Boolean,
    ): FeedContent {
        val stored = hasStored(sourceId)
        val offlineSince = sitesOfflineSince()
        val stories = mixed(emptyList(), hasMore = false, siteLanes(sourceId))
        return when {
            noSource -> list(emptyList(), later, read, canLoadMore = false, offlineSince = null)

            // Stored headlines do not wait for anything: not for Hacker News, not for the sites' refresh.
            !stored && (status == Status.LOADING || !sitesRefreshed) -> FeedContent.Loading

            !stored && sitesFailed -> FeedContent.Error

            else -> list(stories, later, read, canLoadMore = false, offlineSince = offlineSince)
        }
    }

    /** The headlines of each site that is on (only of [picked], if any) for this search and topic. */
    private fun State.siteLanes(picked: String): List<List<Story>> {
        val bySource = siteStories.filter { FeedMix.matches(it, query, selectedTopic) }.groupBy { it.sourceId }
        return this.sites
            .filter { picked.isEmpty() || it.id == picked }
            .map { bySource[it.id].orEmpty() }
    }

    private fun State.mixed(
        news: List<List<Story>>,
        hasMore: Boolean,
        others: List<List<Story>>,
    ) = FeedMix.mix(MixInput(tab.type, news, hasMore, others, now), ::addressKey, affinity)

    /** When the sites' stories are from, if they cannot be loaded now (the "Offline" banner). */
    private fun State.sitesOfflineSince(): Long? {
        val allFailing = sites.isNotEmpty() && sites.all { statuses[it.id]?.failing == true }
        if (!sitesFailed && !allFailing) return null
        return sites.mapNotNull { statuses[it.id]?.lastSuccessAtEpochSec }.maxOrNull()
    }

    private fun State.list(
        stories: List<Story>,
        later: Set<String>,
        read: Set<String>,
        canLoadMore: Boolean,
        offlineSince: Long?,
    ): FeedContent.Stories {
        val visible = stories.filter { it.id !in read }
        val byId = sources.orEmpty().associateBy { it.id }
        return FeedContent.Stories(
            cards = visible.map { it.toCard(it.id in later, byId[it.sourceId], topics.orEmpty()) },
            hiddenCount = stories.size - visible.size,
            showFeatured = query.isEmpty(),
            canLoadMore = canLoadMore,
            isAppending = appending,
            appendFailed = appendFailed,
            offlineSinceEpochSec = offlineSince,
            nowEpochSec = now,
        )
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
        const val IMPRESSION_DELAY_MS = 1_200L
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val MILLIS_PER_SECOND = 1000L
        private val NoPage = Page(emptyList(), page = 0, nbPages = 0, fetchedAtEpochSec = 0)

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    FeedViewModel(
                        stories = container.storyRepository,
                        library = container.libraryRepository,
                        learner = container.learnerStore,
                        settings = container.settings,
                        feedStories = container.feedStories,
                        sourceSettings = container.sourceSettings,
                        hiddenSites = container.hiddenSites,
                        topicSettings = container.topicSettings,
                    )
                }
            }
    }
}
