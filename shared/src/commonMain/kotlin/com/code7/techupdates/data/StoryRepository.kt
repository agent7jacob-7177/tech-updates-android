package com.code7.techupdates.data

import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.SearchResult
import com.code7.techupdates.data.remote.toComment
import com.code7.techupdates.data.remote.toStory
import com.code7.techupdates.domain.Comment
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.SearchRequest
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isHackerNews
import io.ktor.util.collections.ConcurrentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A page of feed results. [fromCache] is true when served from the in-memory cache; [offline] is
 * true only when that happened because the network failed (the web app's "Offline: showing saved
 * stories" case).
 */
data class Page(
    val stories: List<Story>,
    val page: Int,
    val nbPages: Int,
    val fetchedAtEpochSec: Long,
    val fromCache: Boolean = false,
    val offline: Boolean = false,
)

/** What the feed screen needs from [StoryRepository] (a seam for fakes in tests). */
interface FeedSource {
    suspend fun feed(
        query: FeedQuery,
        forceRefresh: Boolean = false,
    ): Result<Page>

    /** Keeps [story] in memory so the reader can open it by id (JS `byId`). */
    fun remember(story: Story)

    /** A story seen in a feed this session, or null. */
    fun story(id: String): Story?
}

/** Where "For you" candidates come from (a seam for fakes in tests). */
interface CandidateSource {
    /** One uncached search; the stories are remembered so the reader can open them. */
    suspend fun candidates(request: SearchRequest): Result<List<Story>>
}

/** What the reader needs to resolve a story id (a seam for fakes in tests). */
interface StoryLookup {
    /** A story seen in a feed this session, or null. */
    fun story(id: String): Story?

    fun remember(story: Story)

    /** Loads the story from the network (`items/{id}`), e.g. for a deep link. */
    suspend fun fetchStory(id: String): Result<Story>
}

/** A story and its comment tree, from one `items/{id}` call. */
data class Discussion(
    val story: Story,
    val comments: List<Comment>,
)

/** What the comments screen needs (a seam for fakes in tests). */
interface DiscussionSource {
    /** A story seen in a feed this session, or null (shown as the header while loading). */
    fun story(id: String): Story?

    /** Loads the story with its full comment tree. */
    suspend fun discussion(storyId: String): Result<Discussion>
}

class StoryRepository(
    private val api: HnApi,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    private val snapshots: PageSnapshots = PageSnapshots.None,
    /**
     * False while Hacker News is switched off or removed: the lists, "For you" and the background download then
     * get nothing and no request is made. Items by id ([fetchStory], [discussion]) still load, so saved and read
     * stories keep their discussions.
     */
    private val hackerNewsOn: suspend () -> Boolean = { true },
) : FeedSource,
    StoryLookup,
    DiscussionSource,
    CandidateSource {
    private val mutex = Mutex()
    private val cache = mutableMapOf<FeedQuery, Page>()
    private val byId = ConcurrentMap<String, Story>()

    override fun remember(story: Story) {
        byId[story.id] = story
    }

    override fun story(id: String): Story? = byId[id]

    /**
     * Loads one feed page. Results are cached per [FeedQuery]; a cached page is returned unless
     * [forceRefresh]. If the network fails, a previously cached page is returned instead (the web
     * app's offline fallback): from memory, else the copy saved on the device ([snapshots]), else the
     * failure.
     *
     * The results of an own topic are matched here. A page with nothing left asks the next one, up to
     * [MAX_PAGES_PER_LOAD]; [Page.page] is then the last one asked, so the next load goes on after it.
     */
    override suspend fun feed(
        query: FeedQuery,
        forceRefresh: Boolean,
    ): Result<Page> {
        val on = hackerNewsOn()
        val cached = mutex.withLock { cache[query] }
        // What is answered without a request.
        val known =
            when {
                !on -> Page(emptyList(), query.page, nbPages = 0, nowEpochSec())
                !forceRefresh -> cached?.copy(fromCache = true)
                else -> null
            }
        return known?.let { Result.success(it) } ?: try {
            val now = nowEpochSec()
            val result = search(query, now)
            val stories = if (query.sortsByPoints) result.stories.sortedByDescending { it.points } else result.stories
            val page = Page(stories, result.page, result.nbPages, now)
            mutex.withLock { cache[query] = page }
            stories.forEach(::remember)
            snapshots.save(query, page)
            Result.success(page)
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            val saved = cached ?: snapshots.load(query)?.also { it.stories.forEach(::remember) }
            if (saved != null) Result.success(saved.copy(fromCache = true, offline = true)) else Result.failure(e)
        }
    }

    private suspend fun search(
        query: FeedQuery,
        now: Long,
    ): SearchResult {
        val topic = query.ownTopic ?: return api.search(query.buildRequest(now))
        var page = query.page
        var asked = 0
        while (true) {
            val result = api.search(query.copy(page = page).buildRequest(now))
            asked++
            val matching = result.stories.filter { topic.matches(it.title) }
            if (matching.isNotEmpty() || asked == MAX_PAGES_PER_LOAD || result.page + 1 >= result.nbPages) {
                return result.copy(stories = matching)
            }
            page = result.page + 1
        }
    }

    override suspend fun candidates(request: SearchRequest): Result<List<Story>> =
        try {
            val stories = if (hackerNewsOn()) api.search(request).stories else emptyList()
            Result.success(stories.onEach(::remember))
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Result.failure(e)
        }

    override suspend fun fetchStory(id: String): Result<Story> =
        try {
            Result.success(api.item(hackerNewsId(id)).toStory().also(::remember))
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Result.failure(e)
        }

    /** Top-level comments (with nested replies) of a story. */
    suspend fun comments(storyId: String): Result<List<Comment>> = discussion(storyId).map { it.comments }

    override suspend fun discussion(storyId: String): Result<Discussion> =
        try {
            val item = api.item(hackerNewsId(storyId))
            Result.success(Discussion(item.toStory(), item.children.map { it.toComment() }))
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Result.failure(e)
        }

    /** [id] if Hacker News has such an item; feed story ids must not be sent to it. */
    private fun hackerNewsId(id: String): String {
        require(isHackerNews(id)) { "Not a Hacker News id" }
        return id
    }

    suspend fun clearCache() = mutex.withLock { cache.clear() }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val MAX_PAGES_PER_LOAD = 3
    }
}
