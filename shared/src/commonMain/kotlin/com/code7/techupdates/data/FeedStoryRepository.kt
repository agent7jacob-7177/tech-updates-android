package com.code7.techupdates.data

import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.local.SourceEntity
import com.code7.techupdates.data.local.inTransaction
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.FeedLimits
import com.code7.techupdates.data.remote.FeedParser
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators
import com.code7.techupdates.data.remote.ParsedFeed
import com.code7.techupdates.data.remote.XmlFeedParser
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isHackerNews
import com.code7.techupdates.domain.showsMySites
import io.ktor.util.collections.ConcurrentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private fun FeedItemEntity.toStory() =
    Story(storyId, title, url, author, points = 0, numComments = 0, publishedAt, storyText = null, sourceId)

private fun SourceEntity.isDue(
    now: Long,
    force: Boolean,
): Boolean {
    val waiting = retryAfterUntil?.let { it - now in 1..FeedLimits.MAX_RETRY_AFTER_SEC } == true
    return !waiting && (force || isStale(lastAttemptAt, now))
}

/** Also true for a time far ahead of [now]: the device clock was set back. */
private fun isStale(
    triedAt: Long?,
    now: Long,
): Boolean =
    triedAt == null ||
        now - triedAt >= FeedStories.REFRESH_AFTER_SEC ||
        triedAt - now > FeedStories.REFRESH_AFTER_SEC

private fun SourceEntity.succeeded(at: Long) = copy(lastAttemptAt = at, lastSuccessAt = at, retryAfterUntil = null)

/** `failing` is told apart by the two times differing, also when both fall in one second. */
private fun SourceEntity.failed(at: Long) =
    copy(lastAttemptAt = if (at == lastSuccessAt) at + 1 else at, retryAfterUntil = null)

/**
 * The sources, their stories and the hidden sites (docs/SOURCES_PLAN.md).
 *
 * A fetch can take a while and the user can switch, rename or remove the source meanwhile, so its result is
 * applied in one transaction that reads the row again, changes only the fetch columns and stores nothing for a
 * source that is gone or off.
 */
@Suppress("LongParameterList") // its collaborators, plus the two objects it delegates to
class FeedStoryRepository private constructor(
    private val database: AppDatabase,
    private val fetcher: FeedFetcher,
    private val frontPageSource: FeedSource,
    private val parser: FeedParser,
    private val nowEpochSec: () -> Long,
    private val dispatcher: CoroutineDispatcher,
    parseDispatcher: CoroutineDispatcher,
    private val settings: RoomSourceSettings,
    hiddenSites: RoomHiddenSites,
) : FeedStories,
    SourceSettings by settings,
    HiddenSites by hiddenSites {
    constructor(
        database: AppDatabase,
        fetcher: FeedFetcher,
        frontPage: FeedSource,
        parser: FeedParser = XmlFeedParser(),
        nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
        /** Where feeds are read and parsed: never the main thread. */
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        /** A seam for a parse that takes too long. */
        parseDispatcher: CoroutineDispatcher = dispatcher,
    ) : this(
        database,
        fetcher,
        frontPage,
        parser,
        nowEpochSec,
        dispatcher,
        parseDispatcher,
        RoomSourceSettings(database, nowEpochSec),
        RoomHiddenSites(database.hiddenSiteDao(), nowEpochSec),
    )

    private val sourceDao = database.sourceDao()
    private val itemDao = database.feedItemDao()

    /** The Hacker News front page of the last refresh; empty until the first one. */
    private val frontPage = MutableStateFlow(emptyList<Story>())
    private val frontPageLock = Mutex()
    private var frontPageTriedAt: Long? = null

    /** One fetch per source at a time: a second refresh waits for it and then finds the source not due. */
    private val locks = ConcurrentMap<String, Mutex>()
    private val downloads = Semaphore(PARALLEL_DOWNLOADS)

    /** Parsing cannot be cancelled, so it runs outside the fetch that may give up waiting for it. */
    private val parsing = CoroutineScope(SupervisorJob() + parseDispatcher)

    override val stories: Flow<List<Story>> =
        combine(settings.sources, itemDao.observeAll(), frontPage, hiddenSites.hidden) { sources, items, top, hidden ->
            val on = sources.filter { it.enabled }
            val bySource = items.groupBy { it.sourceId }
            val feeds = on.flatMap { source -> bySource[source.id].orEmpty().map { it.toStory() } }
            mergeStories(if (on.any { it.id == Source.HN_ID }) top else emptyList(), feeds, hidden)
        }.distinctUntilChanged()
            .flowOn(dispatcher)

    override val siteStories: Flow<List<Story>> =
        combine(settings.sources, itemDao.observeAll()) { sources, items ->
            val on = sources.filter { it.enabled && it.id != Source.HN_ID }.mapTo(HashSet()) { it.id }
            items.filter { it.sourceId in on }.map { it.toStory() }
        }.distinctUntilChanged()
            .flowOn(dispatcher)

    override suspend fun refresh(force: Boolean): Result<Unit> = refresh(force, frontPageToo = true)

    override suspend fun refreshSites(force: Boolean): Result<Unit> = refresh(force, frontPageToo = false)

    private suspend fun refresh(
        force: Boolean,
        frontPageToo: Boolean,
    ): Result<Unit> =
        withContext(dispatcher) {
            val on = settings.sources.first().filter { it.enabled }
            if (!on.showsMySites()) return@withContext Result.success(Unit)
            val outcomes =
                coroutineScope {
                    on
                        .filter { frontPageToo || it.id != Source.HN_ID }
                        .map { source ->
                            async {
                                if (source.id == Source.HN_ID) {
                                    refreshFrontPage(force)
                                } else {
                                    refreshSafely(source, force)
                                }
                            }
                        }.awaitAll()
                        .filterNotNull()
                }
            if (outcomes.isNotEmpty() && outcomes.none { it }) {
                Result.failure(IllegalStateException("No source could be refreshed"))
            } else {
                Result.success(Unit)
            }
        }

    override suspend fun story(id: String): Story? = if (isHackerNews(id)) null else itemDao.get(id)?.toStory()

    /** Whether the front page came from the network; null when it was not due. */
    private suspend fun refreshFrontPage(force: Boolean): Boolean? =
        frontPageLock.withLock {
            val now = nowEpochSec()
            if (!force && !isStale(frontPageTriedAt, now)) return@withLock null
            val result = frontPageSource.feed(FeedQuery(FeedType.TOP), forceRefresh = true)
            // Only now: a refresh cancelled while loading has not tried.
            frontPageTriedAt = now
            result.fold(
                onSuccess = { page ->
                    frontPage.value = page.stories
                    !page.offline
                },
                onFailure = { false },
            )
        }

    /** [refreshSource], so that whatever goes wrong with one site stays with that site. */
    private suspend fun refreshSafely(
        source: Source,
        force: Boolean,
    ): Boolean? =
        runCatching { locks.computeIfAbsent(source.id) { Mutex() }.withLock { refreshSource(source, force) } }
            .getOrElse { if (it is CancellationException) throw it else false }

    /** Whether the fetch worked; null when the source was not due, or is gone or off by the time it answered. */
    private suspend fun refreshSource(
        source: Source,
        force: Boolean,
    ): Boolean? {
        val row = settings.storedRow(source.id)
        val started = nowEpochSec()
        if (row == null || !row.enabled || !row.isDue(started, force)) return null
        // Without stored stories a 304 would leave the source empty.
        val validators =
            if (itemDao.forSource(source.id).isEmpty()) {
                FeedValidators()
            } else {
                FeedValidators(row.etag, row.lastModified)
            }
        val answer =
            downloads.withPermit {
                withTimeoutOrNull(FeedLimits.TIMEOUT_MILLIS) { load(source.feedUrl, validators) } ?: Answer.Failed
            }
        return store(source.id, started, answer)
    }

    private sealed interface Answer {
        class Feed(
            val feed: ParsedFeed,
            val validators: FeedValidators,
        ) : Answer

        data object Unchanged : Answer

        class Limited(
            val retryAfterSec: Long?,
        ) : Answer

        data object Failed : Answer
    }

    private suspend fun load(
        url: String,
        validators: FeedValidators,
    ): Answer =
        when (val response = fetcher.fetch(url, validators)) {
            is FeedResponse.Fetched -> {
                parsing
                    .async { parser.parse(response.body, response.contentType, response.url) }
                    .await()
                    ?.let { Answer.Feed(it, response.validators) }
                    ?: Answer.Failed
            }

            FeedResponse.NotModified -> {
                // Only an answer to what we sent.
                if (validators == FeedValidators()) Answer.Failed else Answer.Unchanged
            }

            is FeedResponse.RateLimited -> {
                Answer.Limited(response.retryAfterSec)
            }

            is FeedResponse.Failed -> {
                Answer.Failed
            }
        }

    private suspend fun store(
        sourceId: String,
        started: Long,
        answer: Answer,
    ): Boolean? =
        database.inTransaction {
            val row = sourceDao.get(sourceId)
            if (row == null || !row.enabled) return@inTransaction null
            val stored = itemDao.forSource(sourceId)
            // The stories this 304 spoke of are gone (removed and added again): leave the source due.
            if (answer == Answer.Unchanged && stored.isEmpty()) return@inTransaction null
            val updated =
                when (answer) {
                    is Answer.Feed -> {
                        val items = feedItems(sourceId, answer.feed.entries, stored, nowEpochSec())
                        itemDao.replaceForSource(sourceId, items)
                        row.succeeded(started).copy(
                            etag = answer.validators.etag,
                            lastModified = answer.validators.lastModified,
                        )
                    }

                    Answer.Unchanged -> {
                        row.succeeded(started)
                    }

                    is Answer.Limited -> {
                        val wait = (answer.retryAfterSec ?: FeedStories.REFRESH_AFTER_SEC)
                        row.failed(started).copy(
                            retryAfterUntil =
                                started + wait.coerceIn(0, FeedLimits.MAX_RETRY_AFTER_SEC),
                        )
                    }

                    Answer.Failed -> {
                        row.failed(started)
                    }
                }
            sourceDao.upsert(updated)
            answer is Answer.Feed || answer == Answer.Unchanged
        }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val PARALLEL_DOWNLOADS = 6
    }
}
