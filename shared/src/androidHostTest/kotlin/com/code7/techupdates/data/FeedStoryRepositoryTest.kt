package com.code7.techupdates.data

import com.code7.techupdates.data.local.inMemoryDb
import com.code7.techupdates.data.remote.FeedEntry
import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators
import com.code7.techupdates.data.remote.ParsedFeed
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.customSourceId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.coroutines.CoroutineContext

private object Times {
    const val START = 1_800_000_000L
    const val HALF_HOUR = 30 * 60L
    const val DAY = 24 * 60 * 60L
}

/** Answers per URL; a URL in [held] answers when its deferred is completed, one in [hanging] never does. */
private class Fetcher : FeedFetcher {
    val answers = mutableMapOf<String, FeedResponse>()
    val held = mutableMapOf<String, CompletableDeferred<FeedResponse>>()
    val hanging = mutableSetOf<String>()
    val started = Channel<String>(Channel.UNLIMITED)
    val requests = mutableListOf<Pair<String, FeedValidators>>()

    override suspend fun fetch(
        url: String,
        validators: FeedValidators,
    ): FeedResponse {
        synchronized(requests) { requests += url to validators }
        started.send(url)
        if (url in hanging) awaitCancellation()
        return held[url]?.await() ?: answers[url] ?: FeedResponse.Failed(FeedFailure.HTTP_STATUS, 404)
    }
}

private class FrontPage : FeedSource {
    var stories = emptyList<Story>()
    var offline = false

    @Volatile var loads = 0
    var held: CompletableDeferred<Unit>? = null

    override suspend fun feed(
        query: FeedQuery,
        forceRefresh: Boolean,
    ): Result<Page> {
        loads++
        held?.await()
        return Result.success(Page(stories, 0, 1, Times.START, fromCache = offline, offline = offline))
    }

    override fun remember(story: Story) = Unit

    override fun story(id: String): Story? = null
}

@RunWith(RobolectricTestRunner::class)
class FeedStoryRepositoryTest {
    private val db = inMemoryDb()
    private val fetcher = Fetcher()
    private val frontPage = FrontPage()
    private val parser = FakeFeedParser()
    private var now = Times.START
    private val repo = repository()

    private val verge = StarterSources.all.first { it.id == "verge" }
    private val lobsters = StarterSources.all.first { it.id == "lobsters" }
    private val lwn = StarterSources.all.first { it.id == "lwn" }
    private val custom =
        Source(
            customSourceId("https://own.example/feed"),
            "Own",
            "https://own.example",
            "https://own.example/feed",
            SourceKind.CUSTOM,
            enabled = true,
        )

    /** The maker's blogs are on by default; off here, so that each test has only the sources it names. */
    @Before fun makersOff() = runBlocking { StarterSources.makers.forEach { repo.setEnabled(it.id, false) } }

    @After fun tearDown() = db.close()

    private fun repository(
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        parseDispatcher: CoroutineDispatcher = dispatcher,
    ) = FeedStoryRepository(db, fetcher, frontPage, parser, { now }, dispatcher, parseDispatcher)

    private fun entry(
        key: String,
        date: Long? = Times.START - 100,
    ) = FeedEntry(key, key, "https://example.com/$key", "", date)

    /** The next fetch of [source] gets a feed of [entries]. */
    private fun serve(
        source: Source,
        vararg entries: FeedEntry,
        etag: String? = null,
    ): FeedResponse {
        val body = "${source.id}:${entries.joinToString { it.title }}"
        parser.feeds[body] = ParsedFeed("", null, entries.toList())
        val response = fetched(source, body, etag)
        fetcher.answers[source.feedUrl] = response
        return response
    }

    private fun fetched(
        source: Source,
        body: String,
        etag: String? = null,
    ) = FeedResponse.Fetched(source.feedUrl, body.encodeToByteArray(), null, FeedValidators(etag))

    private fun fail(source: Source) {
        fetcher.answers[source.feedUrl] = FeedResponse.Failed(FeedFailure.NETWORK)
    }

    private suspend fun on(vararg sources: Source) = sources.forEach { repo.setEnabled(it.id, true) }

    private suspend fun titles() = repo.stories.first().map { it.title }

    private suspend fun status(source: Source) = repo.statuses.first()[source.id]

    private fun asked(source: Source) = fetcher.requests.count { it.first == source.feedUrl }

    @Test
    fun oneFailingSiteAmongThree_keepsItsStories_andDoesNotHoldUpTheOthers() =
        runBlocking {
            on(verge, lobsters, lwn)
            serve(verge, entry("v1", Times.START - 10))
            serve(lobsters, entry("l1", Times.START - 20))
            serve(lwn, entry("w1", Times.START - 30))
            assertTrue(repo.refresh().isSuccess)

            now += Times.HALF_HOUR
            serve(verge, entry("v2", Times.START + 10), entry("v1", Times.START - 10))
            fail(lobsters)
            serve(lwn, entry("w2", Times.START + 5), entry("w1", Times.START - 30))

            assertTrue(repo.refresh().isSuccess)
            assertEquals(listOf("v2", "w2", "v1", "l1", "w1"), titles())
            assertEquals(SourceStatus(now, failing = false), status(verge))
            assertEquals(SourceStatus(Times.START, failing = true), status(lobsters))
            assertEquals(SourceStatus(now, failing = false), status(lwn))
        }

    @Test
    fun onAFreshInstall_theMakersBlogsAreFetchedWithoutBeingTouched() =
        runBlocking {
            // Undo the setup: no rows at all.
            db.clearAllTables()
            val (notes, news) = StarterSources.makers
            serve(notes, entry("n1", Times.START - 10))
            serve(news, entry("a1", Times.START - 20))

            assertTrue(repo.refresh().isSuccess)

            assertEquals(listOf("n1", "a1"), titles())
            assertEquals(SourceStatus(Times.START, failing = false), status(notes))
            assertEquals(0, asked(verge))

            repo.remove(news.id)
            now += Times.HALF_HOUR
            repo.refresh()
            assertEquals(listOf("n1"), titles())
            assertEquals(1, asked(news))
        }

    @Test
    fun refreshFailsOnlyWhenEverySourceTriedFailed() =
        runBlocking {
            repo.setEnabled(Source.HN_ID, false)
            on(verge, lobsters)
            fail(verge)
            fail(lobsters)

            assertTrue(repo.refresh().isFailure)
            assertEquals(SourceStatus(null, failing = true), status(verge))
            // Nothing is due, so nothing failed.
            assertTrue(repo.refresh().isSuccess)
        }

    @Test
    fun aPageThatIsNotAFeed_orAThrowingParser_isAFailureOfThatSiteOnly() =
        runBlocking {
            on(verge, lobsters)
            fetcher.answers[verge.feedUrl] = fetched(verge, "<html/>")
            serve(lobsters, entry("l1"))

            assertTrue(repo.refresh().isSuccess)
            assertEquals(true, status(verge)?.failing)
            assertEquals(listOf("l1"), titles())
        }

    @Test
    fun sourcesAreDueEvery30Minutes_andForceIgnoresThat() =
        runBlocking {
            on(Source.HackerNews, verge)
            serve(verge, entry("v1"))
            repo.refresh()
            now += Times.HALF_HOUR - 1
            repo.refresh()
            assertEquals(1, asked(verge))
            assertEquals(1, frontPage.loads)

            repo.refresh(force = true)
            assertEquals(2, asked(verge))
            assertEquals(2, frontPage.loads)

            now += Times.HALF_HOUR
            repo.refresh()
            assertEquals(3, asked(verge))
            assertEquals(3, frontPage.loads)

            // The device clock was set back.
            now = Times.START - Times.DAY
            repo.refresh()
            assertEquals(4, asked(verge))
        }

    @Test
    fun withoutAFeedSourceOnNothingIsFetched() =
        runBlocking {
            assertTrue(repo.refresh(force = true).isSuccess)

            assertEquals(0, frontPage.loads)
            assertTrue(fetcher.requests.isEmpty())
        }

    @Test
    fun validatorsGoBackOnlyWhileStoriesAreStored_anda304KeepsThem() =
        runBlocking {
            on(verge)
            serve(verge, entry("v1"), etag = "\"1\"")
            repo.refresh()
            fetcher.answers[verge.feedUrl] = FeedResponse.NotModified
            now += Times.HALF_HOUR

            assertTrue(repo.refresh().isSuccess)
            assertEquals(FeedValidators("\"1\""), fetcher.requests.last().second)
            assertEquals(listOf("v1"), titles())
            assertEquals(SourceStatus(now, failing = false), status(verge))

            db.feedItemDao().deleteForSource(verge.id)
            repo.refresh(force = true)
            assertEquals(FeedValidators(), fetcher.requests.last().second)
            // A 304 to a request without validators is no answer.
            assertEquals(true, status(verge)?.failing)
        }

    @Test
    fun retryAfterIsRespected_alsoWhenForced_andIsAtMostADay() =
        runBlocking {
            on(verge, lobsters, lwn)
            fetcher.answers[verge.feedUrl] = FeedResponse.RateLimited(2 * Times.HALF_HOUR)
            fetcher.answers[lobsters.feedUrl] = FeedResponse.RateLimited(null)
            fetcher.answers[lwn.feedUrl] = FeedResponse.RateLimited(Long.MAX_VALUE)
            repo.refresh()

            now += Times.HALF_HOUR - 1
            repo.refresh(force = true)
            assertEquals(listOf(1, 1, 1), listOf(verge, lobsters, lwn).map(::asked))
            now += 1
            repo.refresh(force = true)
            assertEquals(listOf(1, 2, 1), listOf(verge, lobsters, lwn).map(::asked))
            now = Times.START + 2 * Times.HALF_HOUR
            repo.refresh(force = true)
            assertEquals(listOf(2, 3, 1), listOf(verge, lobsters, lwn).map(::asked))
            now = Times.START + Times.DAY
            repo.refresh()
            assertEquals(2, asked(lwn))
        }

    @Test
    @Suppress("SpreadOperator")
    fun storedStoriesAreThe50Newest_andKeepTheFirstSeenTime() =
        runBlocking {
            on(verge)
            serve(verge, *(1..60).map { entry("$it", Times.START - 1000 + it) }.toTypedArray())
            repo.refresh()
            assertEquals((60 downTo 11).map { "$it" }, titles())

            serve(verge, entry("undated", null))
            repo.refresh(force = true)
            now += Times.DAY
            serve(verge, entry("undated", null), entry("future", now + Times.DAY))
            repo.refresh(force = true)
            val times = repo.stories.first().associate { it.title to it.createdAtEpochSec }
            assertEquals(mapOf("future" to now, "undated" to Times.START), times)
        }

    @Test
    fun mySitesListsTheSourcesThatAreOn_withTheFrontPageOnceAndWithoutHiddenSites() =
        runBlocking {
            frontPage.stories =
                listOf(
                    Story("1", "hn-same", "https://example.com/same", "pg", 5, 2, Times.START - 500, null),
                    Story("2", "hn-hidden", "https://hidden.example/x", "pg", 5, 2, Times.START - 1, null),
                )
            on(Source.HackerNews, verge, lobsters)
            serve(verge, entry("same"), entry("v1", Times.START - 150))
            serve(lobsters, entry("l1", Times.START - 200))
            repo.hide("WWW.Hidden.example")

            repo.refresh()

            assertEquals(listOf("v1", "l1", "hn-same"), titles())
            assertEquals(listOf("hidden.example"), repo.hidden.first())
            repo.show("hidden.example")
            assertEquals(listOf("hn-hidden", "v1", "l1", "hn-same"), titles())
            repo.setEnabled(Source.HN_ID, false)
            repo.setEnabled(lobsters.id, false)
            assertEquals(listOf("same", "v1"), titles())
        }

    @Test
    fun hackerNewsStartsOn_andTheUsersChoiceIsKept() =
        runBlocking {
            frontPage.stories = listOf(Story("1", "front", null, "pg", 1, 0, Times.START, null))
            on(verge)
            serve(verge, entry("v1"))
            repo.refresh()

            assertEquals(listOf("front", "v1"), titles())
            assertEquals(1, frontPage.loads)

            suspend fun hnIsOn() =
                repository()
                    .sources
                    .first()
                    .first { it.id == Source.HN_ID }
                    .enabled
            assertTrue(hnIsOn())
            repo.setEnabled(Source.HN_ID, false)
            assertFalse(hnIsOn())
            assertEquals(listOf("v1"), titles())
        }

    @Test
    fun anOfflineFrontPageIsStillShown_butCountsAsFailed() =
        runBlocking {
            frontPage.stories = listOf(Story("1", "saved", null, "pg", 1, 0, Times.START, null))
            frontPage.offline = true
            on(Source.HackerNews, verge)
            fail(verge)

            assertTrue(repo.refresh().isFailure)
            assertEquals(listOf("saved"), titles())
        }

    @Test
    fun aRefreshCancelledWhileTheFrontPageLoads_triesItAgain() =
        runBlocking {
            on(Source.HackerNews, verge)
            frontPage.held = CompletableDeferred()
            val refresh = async(Dispatchers.Default) { repo.refresh() }
            while (frontPage.loads == 0) delay(1)
            refresh.cancelAndJoin()
            frontPage.held = null

            repo.refresh()

            assertEquals(2, frontPage.loads)
        }

    @Test
    fun storyFindsFeedStoriesOnly() =
        runBlocking {
            on(verge)
            serve(verge, entry("v1"))
            repo.refresh()
            val id =
                repo.stories
                    .first()
                    .single()
                    .id

            assertEquals("verge", repo.story(id)?.sourceId)
            assertNull(repo.story("123"))
            assertNull(repo.story("f:verge:0000000000000000"))
        }

    /** Starts a refresh, runs [meanwhile] while [source]'s fetch is in flight, then answers it. */
    private suspend fun duringFetch(
        source: Source,
        answer: FeedResponse,
        meanwhile: suspend () -> Unit,
    ) = kotlinx.coroutines.coroutineScope {
        val response = CompletableDeferred<FeedResponse>()
        fetcher.held[source.feedUrl] = response
        while (fetcher.started.tryReceive().isSuccess) yield()
        val refresh = async(Dispatchers.Default) { repo.refresh(force = true) }
        while (fetcher.started.receive() != source.feedUrl) yield()
        meanwhile()
        response.complete(answer)
        assertTrue(refresh.await().isSuccess)
        fetcher.held.remove(source.feedUrl)
    }

    @Test
    fun aSourceSwitchedOffDuringItsFetch_staysOff_andNothingIsStored() =
        runBlocking {
            on(verge)
            val answer = serve(verge, entry("v1"))

            duringFetch(verge, answer) { repo.setEnabled(verge.id, false) }

            assertEquals(false, db.sourceDao().get(verge.id)?.enabled)
            assertNull(db.sourceDao().get(verge.id)?.lastAttemptAt)
            assertTrue(db.feedItemDao().forSource(verge.id).isEmpty())
        }

    @Test
    fun aSourceRenamedDuringItsFetch_keepsTheNewName() =
        runBlocking {
            repo.add(custom)
            val answer = serve(custom, entry("o1"), etag = "\"1\"")

            duringFetch(custom, answer) { repo.rename(custom.id, " Mine ") }

            val row = db.sourceDao().get(custom.id)
            assertEquals("Mine", row?.name)
            assertEquals("\"1\"", row?.etag)
            assertEquals(listOf("o1"), titles())
        }

    @Test
    fun aSourceRemovedDuringItsFetch_staysRemoved() =
        runBlocking {
            repo.add(custom)
            val answer = serve(custom, entry("o1"))

            duringFetch(custom, answer) { repo.remove(custom.id) }

            assertNull(db.sourceDao().get(custom.id))
            assertTrue(db.feedItemDao().forSource(custom.id).isEmpty())
            repo.remove(verge.id)
            assertEquals(emptyList<String>(), titles())
            assertTrue(db.feedItemDao().forSource(verge.id).isEmpty())
        }

    @Test
    fun a304ForStoriesRemovedMeanwhile_leavesTheNewSourceDue() =
        runBlocking {
            repo.add(custom)
            serve(custom, entry("o1"), etag = "\"1\"")
            repo.refresh()

            duringFetch(custom, FeedResponse.NotModified) {
                repo.remove(custom.id)
                repo.add(custom)
            }

            assertNull(db.sourceDao().get(custom.id)?.lastAttemptAt)
        }

    @Test
    fun twoRefreshesAtOnceFetchASourceOnce() =
        runBlocking {
            on(verge)
            val answer = serve(verge, entry("v1"))
            val response = CompletableDeferred<FeedResponse>()
            fetcher.held[verge.feedUrl] = response
            val first = async(Dispatchers.Default) { repo.refresh() }
            fetcher.started.receive()
            val second = async(Dispatchers.Default) { repo.refresh() }

            response.complete(answer)
            first.await()
            second.await()

            assertEquals(1, asked(verge))
        }

    @Test
    fun aSiteThatNeverAnswers_isGivenUpAfter20Seconds_andTheOthersAreStored() =
        runTest {
            val timed = repository(StandardTestDispatcher(testScheduler))
            on(verge, lobsters, lwn)
            fetcher.hanging += lobsters.feedUrl
            serve(verge, entry("v1"))
            serve(lwn, entry("w1"))

            assertTrue(timed.refresh().isSuccess)

            assertEquals(2, titles().size)
            assertEquals(true, status(lobsters)?.failing)
        }

    @Test
    fun aParseThatTakesTooLong_isGivenUpToo() =
        runTest {
            val never =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: CoroutineContext,
                        block: Runnable,
                    ) = Unit
                }
            val timed = repository(StandardTestDispatcher(testScheduler), parseDispatcher = never)
            on(verge)
            serve(verge, entry("v1"))

            timed.refresh()

            assertEquals(true, status(verge)?.failing)
        }

    @Test
    fun sourcesAreHackerNewsThenStartersThenAddedSites_oldestFirst() =
        runBlocking {
            val second = custom.copy(id = "c-2", feedUrl = "https://two.example/feed")
            assertEquals(AddSourceResult.ADDED, repo.add(custom))
            now += 1
            assertEquals(AddSourceResult.ADDED, repo.add(second.copy(enabled = false)))
            on(lwn)

            val all = repo.sources.first()

            assertEquals(
                listOf("hn") +
                    (StarterSources.makers + StarterSources.all).map {
                        it.id
                    } + custom.id + "c-2",
                all.map { it.id },
            )
            assertEquals(listOf("hn", "lwn", custom.id, "c-2"), all.filter { it.enabled }.map { it.id })
            assertNotNull(db.sourceDao().get("lwn"))
        }

    @Test
    fun namesAreCappedWhenAddedAndRenamed() =
        runTest {
            suspend fun name() =
                repo.sources
                    .first()
                    .first { it.id == custom.id }
                    .name
            repo.add(custom.copy(name = "a".repeat(100)))
            assertEquals("a".repeat(60), name())
            repo.rename(custom.id, "  " + "b".repeat(100))
            assertEquals("b".repeat(60), name())
        }

    @Test
    fun addingRefusesRepeatsAndTheTwentyFirstSite() =
        runBlocking {
            assertEquals(AddSourceResult.ALREADY_ADDED, repo.add(custom.copy(id = "c-9", feedUrl = lwn.feedUrl)))
            repeat(SourceSettings.MAX_CUSTOM) {
                repo.add(custom.copy(id = "c-$it", feedUrl = "https://$it.example/feed"))
            }

            assertEquals(AddSourceResult.ALREADY_ADDED, repo.add(custom.copy(id = "c-0")))
            assertEquals(AddSourceResult.LIMIT_REACHED, repo.add(custom))
        }

    @Test
    fun onlyAddedSitesCanBeRenamed_andRemovingDropsTheSitesStories() =
        runBlocking {
            on(verge)
            repo.add(custom)
            serve(verge, entry("v1"))
            serve(custom, entry("o1"))
            repo.refresh()

            repo.rename(verge.id, "Other")
            repo.rename(custom.id, "  ")
            repo.setEnabled("unknown", true)
            assertEquals(
                "The Verge",
                repo.sources
                    .first()
                    .first { it.id == verge.id }
                    .name,
            )
            assertEquals("Own", db.sourceDao().get(custom.id)?.name)
            assertNull(db.sourceDao().get("unknown"))

            repo.remove(custom.id)
            assertEquals(listOf("v1"), titles())
            assertTrue(db.feedItemDao().forSource(custom.id).isEmpty())
        }

    @Test
    fun siteStories_keepRepeatedAddresses_andLeaveOutSourcesThatAreOff() =
        runTest {
            serve(verge, entry("same"))
            serve(lwn, entry("same"))
            repo.setEnabled(verge.id, true)
            repo.setEnabled(lwn.id, true)
            repo.refreshSites()

            assertEquals(
                setOf(verge.id, lwn.id),
                repo.siteStories
                    .first()
                    .map { it.sourceId }
                    .toSet(),
            )
            repo.setEnabled(lwn.id, false)
            assertEquals(listOf(verge.id), repo.siteStories.first().map { it.sourceId })
        }

    @Test
    fun refreshSites_doesNotAskHackerNews() =
        runTest {
            serve(verge, entry("a"))
            repo.setEnabled(verge.id, true)

            repo.refreshSites(force = true)

            assertEquals(0, frontPage.loads)
            assertEquals(listOf(verge.feedUrl), fetcher.requests.map { it.first })
        }
}
