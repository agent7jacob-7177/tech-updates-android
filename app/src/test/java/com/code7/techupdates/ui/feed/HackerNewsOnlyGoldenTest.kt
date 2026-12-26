package com.code7.techupdates.ui.feed

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.data.FakeFeedFetcher
import com.code7.techupdates.data.FeedStoryRepository
import com.code7.techupdates.data.StoryRepository
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.hackerNewsOn
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

private const val NOW = 1_800_000_000L

/**
 * With only Hacker News on, Top, Latest and This week make the requests and show the order they did before
 * sources: the old repository (no sources, no gate) is driven side by side with the screen's model.
 */
@RunWith(AndroidJUnit4::class)
class HackerNewsOnlyGoldenTest {
    @get:Rule val main = MainDispatcherRule()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()

    @After
    fun close() = database.close()

    /** Every query gets stories of its own, points out of order, and page 2 repeats one of page 1. */
    private fun api(requests: MutableList<Url>) =
        HnApi(
            MockEngine { request ->
                requests += request.url
                val number = request.url.parameters["page"]!!.toInt()
                val key =
                    request.url.encodedQuery
                        .replace(Regex("[^a-z0-9]"), "")
                        .hashCode()
                        .toUInt() % 10_000u
                val hits =
                    listOf(20, 90, 55).mapIndexed { index, points ->
                        val id = if (number == 1 && index == 0) "${key}00" else "$key$number$index"
                        """{"objectID":"$id","title":"Story $id","url":"https://example.com/$id",""" +
                            """"author":"a","points":$points,"num_comments":1,"created_at_i":${NOW - index}}"""
                    }
                respond(
                    """{"hits":[${hits.joinToString(",")}],"page":$number,"nbPages":2}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            },
        )

    private suspend fun ReceiveTurbine<FeedUiState>.awaitIds(expected: List<String>) {
        while (true) {
            val content = awaitItem().content
            if (content is FeedContent.Stories && content.cards.map { it.story.id } == expected) return
        }
    }

    @Test
    fun requestsAndOrder_areThoseOfTheOldRepository() =
        runTest {
            val oldRequests = Collections.synchronizedList(mutableListOf<Url>())
            val newRequests = Collections.synchronizedList(mutableListOf<Url>())
            val old = StoryRepository(api(oldRequests), nowEpochSec = { NOW })

            suspend fun expected(query: FeedQuery): List<Story> = old.feed(query).getOrThrow().stories

            lateinit var feeds: FeedStoryRepository
            val gated =
                StoryRepository(
                    api(newRequests),
                    nowEpochSec = { NOW },
                    hackerNewsOn = { feeds.sources.first().hackerNewsOn },
                )
            val fetcher = FakeFeedFetcher()
            feeds = FeedStoryRepository(database, fetcher, gated, nowEpochSec = { NOW })
            // The maker's blogs are on by default.
            StarterSources.makers.forEach { feeds.setEnabled(it.id, false) }
            val vm =
                FeedViewModel(
                    gated,
                    FakeLibrary(),
                    FakeLearner(),
                    FakeSettings(),
                    nowEpochSec = { NOW },
                    feedStories = feeds,
                    sourceSettings = feeds,
                    hiddenSites = feeds,
                )

            vm.uiState.test {
                suspend fun check(
                    query: FeedQuery,
                    act: () -> Unit,
                ) {
                    val first = expected(query)
                    act()
                    awaitIds(first.map { it.id })
                    val second = expected(query.copy(page = 1))
                    vm.loadMore()
                    awaitIds((first + second).distinctBy { it.id }.map { it.id })
                }

                check(FeedQuery(FeedType.TOP)) {}
                check(FeedQuery(FeedType.LATEST)) { vm.selectTab(FeedTab.LATEST) }
                check(FeedQuery(FeedType.WEEK)) { vm.selectTab(FeedTab.WEEK) }
                check(FeedQuery(FeedType.WEEK, topicId = "AI")) { vm.selectTopic("AI") }
                check(FeedQuery(FeedType.TOP, topicId = "AI")) { vm.selectTab(FeedTab.TOP) }
                check(FeedQuery(FeedType.TOP, topicId = "AI", query = "rust")) { vm.onSearchTextChange("rust") }
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(oldRequests.toList(), newRequests.toList())
            assertTrue(fetcher.requests.isEmpty())
        }
}
