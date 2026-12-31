package com.code7.techupdates.ui.foryou

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.CandidateSource
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.LaterToggle
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.addressKey
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.isOnHiddenSite
import com.code7.techupdates.data.toItem
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.SearchRequest
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.domain.forYouRequests
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.recommender.Ranked
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.ui.feed.RequestReport
import com.code7.techupdates.ui.feed.byId
import com.code7.techupdates.ui.feed.refreshFeedback
import com.code7.techupdates.ui.feed.toCard
import com.code7.techupdates.ui.feed.topicsOrDefaults
import com.code7.techupdates.ui.feedback.FeedbackEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The "For you" tab (port of the web app's `loadForYou()` / `renderInsights()`). As on the web, the
 * list is ranked when it is loaded and does not reorder while being read; the model is meanwhile
 * kept up to date in the background so that the next load is quick. [computeDispatcher] runs
 * training and ranking.
 *
 * The stored stories of the websites that are on ([feedStories]) are candidates too; then [ForYouMix] measures
 * popularity inside each source and gives each a share of the picks. With Hacker News stories alone the ranking is
 * the web app's. Loading here fetches no feed. Hacker News stories of [hiddenSites] are left out.
 */
@Suppress("TooManyFunctions") // one entry point per user action
class ForYouViewModel(
    private val source: CandidateSource,
    private val library: LaterToggle,
    private val learner: LearnerStore,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val models: ModelCache = ModelCache(computeDispatcher),
    private val feedStories: FeedStories? = null,
    private val sourceSettings: SourceSettings? = null,
    private val hiddenSites: HiddenSites? = null,
    private val topicSettings: TopicSettings? = null,
) : ViewModel() {
    private data class State(
        val content: Content = Content.Loading,
        val insights: Insights? = null,
        val refreshing: Boolean = false,
        /** Every candidate search failed, whatever stored stories the list could be built from. */
        val offline: Boolean = false,
    )

    private sealed interface Content {
        data object Loading : Content

        data object Error : Content

        data class Loaded(
            val picks: List<Ranked<Story>>,
            val at: Long,
        ) : Content
    }

    private val state = MutableStateFlow(State())
    private var filter: ForYouFilter? = null
    private var stale = true
    private var loadJob: Job? = null
    private val report = RequestReport(viewModelScope)

    /** How a refresh or Retry the user asked for ended, for the screen to play. */
    val requestFeedback: Flow<FeedbackEvent> = report.feedback

    val uiState: StateFlow<ForYouUiState> =
        combine(
            state,
            library.laterIds(),
            library.readIds(),
            sourceSettings.byId(),
            combine(hiddenSites?.hidden ?: flowOf(emptyList()), topicSettings.topicsOrDefaults(), ::Pair),
        ) { s, later, read, sources, (hidden, topics) ->
            s.toUi(later, read, sources, hidden, topics)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ForYouUiState())

    init {
        viewModelScope.launch { keepModelTrained() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun keepModelTrained() {
        combine(learner.events(), learner.impressions(), ::LearnerData)
            .debounce(RETRAIN_DEBOUNCE_MS)
            .collectLatest { models.modelFor(it) }
    }

    /** The tab is on screen with [filter]: loads unless the current list is still wanted. */
    fun show(filter: ForYouFilter) {
        if (!stale && filter == this.filter) return
        // Entering the tab again keeps its list (and place in it) on screen until the new ranking is ready.
        val keepContent = filter == this.filter && state.value.content is Content.Loaded
        this.filter = filter
        load(keepContent)
    }

    /** The user switched to the tab: the next [show] ranks afresh (the web app reloads on tab clicks). */
    fun onTabEntered() {
        stale = true
    }

    /** Pull-to-refresh. */
    fun refresh() = ask(pulled = true) { load(keepContent = state.value.content is Content.Loaded) }

    fun retry() = ask(pulled = false) { load(keepContent = false) }

    /** Runs the user's [request] and reports how it ended, unless another load replaces it. */
    private fun ask(
        pulled: Boolean,
        request: () -> Unit,
    ) {
        val before =
            when (val shown = uiState.value.content) {
                ForYouContent.Loading -> null
                ForYouContent.Error -> emptySet()
                is ForYouContent.Picks -> shown.cards.mapTo(HashSet()) { it.story.id }
            }
        val previous = loadJob
        request()
        val job = loadJob?.takeIf { it !== previous } ?: return
        report.watch(listOf(job)) {
            val now = state.value
            val after = (now.content as? Content.Loaded)?.picks.orEmpty().mapTo(HashSet()) { it.value.id }
            refreshFeedback(before, after, now.offline || now.content == Content.Error, pulled)
        }
    }

    /** Forgets everything learned (the Read later and Read lists are kept) and starts over. */
    fun reset() {
        viewModelScope.launch {
            learner.reset()
            load(keepContent = false)
        }
    }

    private fun load(keepContent: Boolean) {
        val wanted = filter ?: return
        stale = false
        loadJob?.cancel()
        state.update {
            if (keepContent) {
                it.copy(refreshing = true)
            } else {
                it.copy(content = Content.Loading, refreshing = false)
            }
        }
        loadJob = viewModelScope.launch { state.value = buildFeed(wanted) }
    }

    private suspend fun buildFeed(filter: ForYouFilter): State {
        val before = learner.snapshot()
        val interests =
            if (before.positives >= Ranking.MIN_SIGNALS) {
                models.modelFor(before).interests(QUERY_INTERESTS)
            } else {
                emptyList()
            }
        val hidden =
            hiddenSites
                ?.hidden
                ?.first()
                .orEmpty()
        // The usual candidates rarely have an own topic's keywords, so it gets a search of its own.
        val ownTopic = filter.ownTopic?.let { ownTopicRequest(it, nowEpochSec()) }
        val answers = search(forYouRequests(interests, nowEpochSec()) + listOfNotNull(ownTopic))
        val topicFailed = ownTopic != null && answers.last().isFailure
        val offline = answers.isNotEmpty() && answers.all { it.isFailure }
        val hackerNews = pool(answers).filterNot { isOnHiddenSite(it.url, hidden) }
        val sites =
            siteCandidates(
                stories = feedStories?.siteStories?.first().orEmpty(),
                since = nowEpochSec() - FEED_MAX_AGE_SEC,
                // One that the filter leaves out must not take a site's story at the same address with it.
                hackerNews = hackerNews.filter { it.matches(filter) },
                order =
                    sourceSettings
                        ?.sources
                        ?.first()
                        .orEmpty()
                        .map { it.id },
            )
        // Read again: signals may have arrived while fetching.
        val data = learner.snapshot()
        val ready = data.positives >= Ranking.MIN_SIGNALS
        val model = if (ready) models.modelFor(data) else null
        val insights =
            Insights(
                isReady = ready,
                positives = data.positives,
                interests = model?.let { withContext(computeDispatcher) { it.interests() } }.orEmpty(),
            )
        if (hackerNews.isEmpty() && sites.isEmpty()) return State(Content.Error, insights, offline = offline)
        val excluded = library.readIds().first() + library.laterIds().first()
        val picks =
            withContext(computeDispatcher) {
                fun List<Story>.wanted() = filter { it.id !in excluded && it.matches(filter) }
                val news = hackerNews.wanted()
                val lanes = sites.map { it.wanted() }.filter { it.isNotEmpty() }
                if (lanes.isEmpty()) {
                    Ranking.rank(news, model, Story::toItem, Story::points)
                } else {
                    ForYouMix.mix(listOf(news.sortedByDescending { it.points }) + lanes, model)
                }
            }
        // "Nothing found" would be wrong when the search for the topic is what failed.
        val content = if (picks.isEmpty() && topicFailed) Content.Error else Content.Loaded(picks, nowEpochSec())
        return State(content, insights, offline = offline)
    }

    /** Runs every search in parallel. */
    private suspend fun search(requests: List<SearchRequest>): List<Result<List<Story>>> =
        coroutineScope {
            requests.map { async { source.candidates(it) } }.awaitAll()
        }

    /** The stories the searches found; failed ones are skipped (JS `Promise.allSettled`). */
    private fun pool(answers: List<Result<List<Story>>>): List<Story> =
        answers.flatMap { it.getOrDefault(emptyList()) }.distinctBy(Story::id)

    private fun State.toUi(
        later: Set<String>,
        read: Set<String>,
        sources: Map<String, Source>,
        hidden: List<String>,
        topics: List<FeedTopic>,
    ): ForYouUiState {
        val shown =
            when (content) {
                Content.Loading -> {
                    ForYouContent.Loading
                }

                Content.Error -> {
                    ForYouContent.Error
                }

                is Content.Loaded -> {
                    // A site hidden from the list on screen leaves it at once, without a new ranking.
                    val listed =
                        content.picks.filterNot { it.value.isHackerNews && isOnHiddenSite(it.value.url, hidden) }
                    val visible = listed.filter { it.value.id !in read }
                    ForYouContent.Picks(
                        cards =
                            visible.map {
                                val story = it.value
                                story
                                    .toCard(story.id in later, sources[story.sourceId], topics)
                                    .copy(why = it.why)
                            },
                        hiddenCount = listed.size - visible.size,
                        updatedAtEpochSec = content.at,
                    )
                }
            }
        return ForYouUiState(shown, insights, refreshing)
    }

    companion object {
        const val RETRAIN_DEBOUNCE_MS = 500L

        /** Learned interests that get their own candidate search. */
        const val QUERY_INTERESTS = 4

        /** An older feed story is no candidate: it has no points to weigh against its age. */
        const val FEED_MAX_AGE_SEC = 14 * 24 * 60 * 60L
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val MILLIS_PER_SECOND = 1000L

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    ForYouViewModel(
                        source = container.storyRepository,
                        library = container.libraryRepository,
                        learner = container.learnerStore,
                        feedStories = container.feedStories,
                        sourceSettings = container.sourceSettings,
                        hiddenSites = container.hiddenSites,
                        topicSettings = container.topicSettings,
                    )
                }
            }
    }
}

/**
 * This week's stories for an own topic. One large page: any word of a phrase is a hit there, so the first 30 may hold
 * few that match.
 */
private fun ownTopicRequest(
    topic: FeedTopic,
    nowEpochSec: Long,
): SearchRequest {
    val request = FeedQuery(FeedType.WEEK, topic.id, ownTopic = topic).buildRequest(nowEpochSec)
    return request.copy(params = request.params + ("hitsPerPage" to "100"))
}

/**
 * The [stories] of each website from [since] on, newest first, the websites in [order]. One at the address of a
 * [hackerNews] candidate, or of another site's story, is left out.
 */
private fun siteCandidates(
    stories: List<Story>,
    since: Long,
    hackerNews: List<Story>,
    order: List<String>,
): List<List<Story>> {
    val listed = hackerNews.mapNotNullTo(HashSet()) { story -> story.url?.let(::addressKey) }
    val bySource =
        stories
            .filter { it.createdAtEpochSec >= since }
            .filter { story -> story.url?.let { listed.add(addressKey(it)) } != false }
            .groupBy { it.sourceId }
    return bySource.keys
        .sortedBy { order.indexOf(it) }
        .map { id -> bySource.getValue(id).sortedByDescending { it.createdAtEpochSec } }
}

private val Story.isHackerNews: Boolean get() = !isFeedStory

private fun Story.matches(filter: ForYouFilter): Boolean =
    matches(filter.query, filter.ownTopic ?: Topic.byId(filter.topicId)?.let { FeedTopic.builtIn(it, visible = true) })

/** The "For you" filter for a topic of the user's list, built-in or own; null is "All". */
internal fun Story.matches(
    query: String,
    topic: FeedTopic?,
): Boolean = (query.isEmpty() || title.lowercase().contains(query.lowercase())) && topic?.matches(title) != false

private suspend fun LearnerStore.snapshot() = LearnerData(events().first(), impressions().first())
