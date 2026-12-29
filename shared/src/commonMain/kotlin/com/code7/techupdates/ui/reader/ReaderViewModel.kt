package com.code7.techupdates.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.ArticleSource
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReaderLibrary
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.StoryLookup
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.Reading
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.markdownPlainText
import com.code7.techupdates.domain.resolveMarkdownUrls
import com.code7.techupdates.domain.stripHtml
import com.code7.techupdates.domain.tidyMarkdown
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Reader for one story (port of JS `showReader`, `getArticle`, `tidyArticle`, `updateReadingTime`
 * and the reader's `markRead` triggers). The story comes from the feed cache, the library, or the
 * network (deep links). A followed site's story comes from the feed cache, [feedStories] or the library, never
 * from Hacker News, and one whose site does not allow reader copies is not asked for one. Article text comes from
 * the persistent article cache or the Jina reader, self posts show their own text. A cached article is shown at once,
 * without a Loading state.
 *
 * It is one page of the reader, and a page can be dragged in and let go again. So it prepares itself from what is on
 * the device ([prepare]) and leaves the rest to [onSettled]: recording the open, the mark-as-read clock, the network.
 * [nowMillis] is the clock for the mark-as-read delay and `timeAgo`.
 */
@Suppress("TooManyFunctions") // one entry point per user action
class ReaderViewModel(
    val storyId: String,
    private val stories: StoryLookup,
    private val library: ReaderLibrary,
    private val articles: ArticleSource,
    private val learner: LearnerStore,
    private val nowMillis: () -> Long = ::currentTimeMillis,
    private val feedStories: FeedStories? = null,
    /** Names a feed story's site and says whether it allows reader copies. */
    private val sourceSettings: SourceSettings? = null,
) : ViewModel() {
    private val content = MutableStateFlow(ReaderUiState(storyId, nowEpochSec = nowEpochSec()))
    private val events = Channel<ReaderEvent>(Channel.BUFFERED)

    /** This page is the one that rests on screen. */
    private var settled = false

    /** Since when it does, for the mark-as-read delay. */
    private var settledAt = 0L

    /** [SignalKind.OPEN] is recorded. */
    private var opened = false
    private var contentWords = 0
    private val localStories = LocalStories(stories, library, feedStories, sourceSettings)
    private var prepareJob: Job? = null
    private var loadJob: Job? = null
    private var markingRead = false
    private val closes = Channel<ReaderClose>(Channel.BUFFERED)
    private var closing = false
    private val failedRetries = Channel<Unit>(Channel.BUFFERED)

    val uiEvents: Flow<ReaderEvent> = events.receiveAsFlow()

    /** The reader asks to be closed; the list below shows the receipt's Undo snackbar. */
    val closeEvents: Flow<ReaderClose> = closes.receiveAsFlow()

    /** A Retry of the page in view ended without a text again. */
    val retryFailures: Flow<Unit> = failedRetries.receiveAsFlow()

    val uiState: StateFlow<ReaderUiState> =
        combine(content, library.isLater(storyId), library.isRead(storyId)) { state, saved, read ->
            state.copy(isSaved = saved, isRead = read)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), content.value)

    init {
        prepare()
    }

    /**
     * Shows what is on the device: the story, and its text if that is cached. Never the network. Called again it looks
     * for a text that has been cached since.
     */
    fun prepare() {
        if (loadJob != null) return
        val before = prepareJob
        prepareJob =
            viewModelScope.launch {
                before?.join()
                val shown = content.value.story
                if (shown == null) {
                    localStories.find(storyId)?.let { show(it) }
                } else if (content.value.body == ReaderBody.Loading) {
                    instantBody(shown)?.let(::showBody)
                }
            }
    }

    /** The page has come to rest on screen: the story counts as opened, and what is missing is fetched. */
    fun onSettled() {
        if (settled) return
        settled = true
        settledAt = nowMillis()
        if (!opened && loadJob?.isActive != true) loadJob = viewModelScope.launch { open() }
    }

    /** Another page has come to rest: nothing here marks the story read, and coming back starts the clock anew. */
    fun onLeft() {
        settled = false
    }

    /** "Try again" after the story or its article failed to load. */
    fun retry() {
        if (loadJob?.isActive == true) return
        val story = content.value.story
        loadJob =
            viewModelScope.launch {
                if (story == null) open() else loadBody(story)
                if (settled && content.value.hasNoText) failedRetries.send(Unit)
            }
    }

    /**
     * The end of the article (the "Continue on …" block) is on screen. Marks the story read once
     * the page has been settled for [Reading.markReadDelayMillis] (JS scroll handler).
     */
    fun onReachedEnd() {
        val state = uiState.value
        val unread = state.story != null && state.body.canBeFinished && !state.isRead
        if (!settled || !unread) return
        if (nowMillis() - settledAt <= Reading.markReadDelayMillis(contentWords)) return
        markRead(ReadHow.AUTO)
    }

    /** "Continue on <site>" was tapped: counts as read (JS `markRead(current, "continue")`). */
    fun onContinueOnSite() {
        if (!uiState.value.isRead) markRead(ReadHow.CONTINUE)
    }

    /**
     * The reader was pulled up past its end, or "Mark read and close" was chosen: marks the story read
     * (counted like reaching the end, [ReadHow.AUTO]) and then closes. An already-read story just
     * closes, with no receipt.
     */
    fun markReadAndClose() {
        if (closing) return
        closing = true
        val story = content.value.story?.story
        viewModelScope.launch {
            // The repository returns null when the story is already read: nothing to undo.
            val receipt = story?.let { library.markRead(it, ReadHow.AUTO) }
            closes.send(ReaderClose(receipt))
        }
    }

    fun toggleLater() {
        val story = content.value.story?.story ?: return
        viewModelScope.launch { events.send(ReaderEvent.LaterToggled(library.toggleLater(story))) }
    }

    /** Takes [event] back. For a Later toggle the result says whether the story is saved now; else it is null. */
    fun undo(event: ReaderEvent): Deferred<Boolean?> =
        viewModelScope.async {
            when (event) {
                is ReaderEvent.MarkedRead -> {
                    library.undoMarkRead(event.receipt)
                    null
                }

                is ReaderEvent.LaterToggled -> {
                    content.value.story
                        ?.story
                        ?.let { library.toggleLater(it, !event.saved) }
                }
            }
        }

    private fun markRead(how: ReadHow) {
        val story = content.value.story?.story ?: return
        if (markingRead) return
        markingRead = true
        viewModelScope.launch {
            try {
                library
                    .markRead(
                        story,
                        how,
                    )?.let { events.send(ReaderEvent.MarkedRead(it, auto = how == ReadHow.AUTO)) }
            } finally {
                markingRead = false
            }
        }
    }

    private suspend fun open() {
        prepareJob?.join()
        content.update { it.copy(storyFailed = false) }
        if (content.value.story == null) {
            val found = if (content.value.isSiteStory) null else stories.fetchStory(storyId).getOrNull()
            if (found == null) {
                content.update { it.copy(storyFailed = true) }
                return
            }
            show(localStories.resolved(found))
            settledAt = nowMillis()
        }
        val reader = checkNotNull(content.value.story)
        opened = true
        learner.record(SignalKind.OPEN, reader.story)
        if (content.value.body == ReaderBody.Loading) loadBody(reader)
    }

    /** A self post or a cached article is shown together with the story: no Loading state. */
    private suspend fun show(reader: ReaderStory) {
        stories.remember(reader.story)
        val instant = instantBody(reader)?.let(::readyBody)
        content.update {
            it.copy(
                story = reader,
                storyFailed = false,
                nowEpochSec = nowEpochSec(),
                body = instant ?: ReaderBody.Loading,
            )
        }
    }

    /** The body when it needs no network: a self post's text, or an article from the cache. */
    private suspend fun instantBody(reader: ReaderStory): Pair<ReaderBody.Ready, Int>? {
        val story = reader.story
        val textWords = Reading.wordCount(stripHtml(story.storyText))
        val url = reader.originalUrl
        return when {
            !reader.opensInReader -> ReaderBody.Ready(note = ReaderNote.BLOCKED) to 0
            url == null -> ReaderBody.Ready(storyHtml = story.storyText) to textWords
            else -> articles.cached(url)?.let { articleBody(story, url, it, textWords) }
        }
    }

    private suspend fun loadBody(reader: ReaderStory) {
        val story = reader.story
        val url = reader.originalUrl
        if (url == null) {
            showBody(checkNotNull(instantBody(reader)))
            return
        }
        val textWords = Reading.wordCount(stripHtml(story.storyText))
        content.update { it.copy(body = ReaderBody.Loading) }
        articles.article(url).fold(
            onSuccess = { md -> showBody(articleBody(story, url, md, textWords)) },
            onFailure = { e -> showBody(ReaderBody.Ready(story.storyText, note = noteFor(e)) to textWords) },
        )
    }

    private fun articleBody(
        story: Story,
        url: String,
        md: String,
        textWords: Int,
    ): Pair<ReaderBody.Ready, Int> {
        val tidy = tidyMarkdown(resolveMarkdownUrls(md, url), story.title)
        val words = Reading.wordCount(markdownPlainText(tidy))
        val note = if (words < Reading.SHORT_PREVIEW_WORDS) ReaderNote.SHORT_PREVIEW else null
        return ReaderBody.Ready(story.storyText, tidy.ifEmpty { null }, note) to textWords + words
    }

    private fun showBody(body: Pair<ReaderBody.Ready, Int>) {
        val ready = readyBody(body)
        content.update { it.copy(body = ready) }
    }

    /** Remembers the word count (for the mark-as-read delay) and adds the reading time. */
    private fun readyBody(body: Pair<ReaderBody.Ready, Int>): ReaderBody.Ready {
        val (ready, words) = body
        contentWords = words
        return ready.copy(readingMinutes = Reading.readingMinutes(words))
    }

    private fun noteFor(e: Throwable): ReaderNote =
        when ((e as? ReaderException)?.failure) {
            ReaderFailure.RATE_LIMITED -> ReaderNote.RATE_LIMITED
            ReaderFailure.BLOCKED -> ReaderNote.BLOCKED
            else -> ReaderNote.FETCH_FAILED
        }

    private fun nowEpochSec() = nowMillis() / MILLIS_PER_SECOND

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val MILLIS_PER_SECOND = 1000L

        /** The model of the page of [storyId]. */
        fun factoryFor(storyId: String) =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    ReaderViewModel(
                        storyId = storyId,
                        stories = container.storyRepository,
                        library = container.libraryRepository,
                        articles = container.articleRepository,
                        learner = container.learnerStore,
                        feedStories = container.feedStories,
                        sourceSettings = container.sourceSettings,
                    )
                }
            }
    }
}
