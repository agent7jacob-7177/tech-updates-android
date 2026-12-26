package com.code7.techupdates.work

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.androidAppContainer
import com.code7.techupdates.data.FakeFeedFetcher
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.StarterSources
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val ARTICLE = "https://www.theverge.com/story"
private const val FEED =
    """<rss version="2.0"><channel><title>Site</title><link>https://www.theverge.com</link>""" +
        """<item><title>A story of a website</title><link>$ARTICLE</link></item></channel></rss>"""
private const val PAGE = """{"hits":[],"page":0,"nbPages":1}"""

/** The background job with a website switched on (task 2491): its feed is fetched, its article never is. */
@RunWith(AndroidJUnit4::class)
class BackgroundSourcesTest {
    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
    private val verge = StarterSources.all.first()
    private val feeds =
        FakeFeedFetcher(
            mutableMapOf(
                verge.feedUrl to
                    FeedResponse.Fetched(verge.feedUrl, FEED.encodeToByteArray(), "text/xml", FeedValidators()),
            ),
        )
    private val articleRequests = mutableListOf<String>()
    private val hackerNewsRequests = mutableListOf<String>()

    @After
    fun close() = database.close()

    private fun container() =
        androidAppContainer(
            context = app,
            createHnApi = {
                HnApi(
                    MockEngine {
                        hackerNewsRequests += it.url.toString()
                        respond(PAGE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                )
            },
            createReaderApi = {
                ReaderApi(
                    MockEngine {
                        articleRequests += it.url.toString()
                        respond("")
                    },
                )
            },
            createDatabase = { database },
            createPageSnapshots = { PageSnapshots.None },
            createFeedApi = { feeds },
        )

    @Test
    fun oneRun_refreshesTheEnabledFeeds_andDownloadsNoArticleOfTheirs() =
        runBlocking {
            val container = container()
            // The maker's blogs are on by default; only the one feed this test serves stays on.
            StarterSources.makers.forEach { container.sourceSettings.setEnabled(it.id, false) }
            container.sourceSettings.setEnabled(verge.id, true)

            container.articlePrefetcher.run()

            assertEquals(listOf(verge.feedUrl), feeds.requests.map { it.first })
            val stored = container.feedStories.stories.first()
            assertEquals(listOf(ARTICLE), stored.map { it.url })
            assertEquals(emptyList<String>(), articleRequests)
        }

    @Test
    fun oneRun_downloadsTheArticlesOfASiteThatOpensInTheReader() =
        runBlocking {
            val container = container()
            StarterSources.makers.forEach { container.sourceSettings.setEnabled(it.id, false) }
            val lobsters = StarterSources.all.single { it.id == "lobsters" }
            val feed = FEED.replace(ARTICLE, "https://elsewhere.test/article")
            feeds.responses[lobsters.feedUrl] =
                FeedResponse.Fetched(lobsters.feedUrl, feed.encodeToByteArray(), "text/xml", FeedValidators())
            container.sourceSettings.setEnabled(lobsters.id, true)

            container.articlePrefetcher.run()

            assertEquals(listOf("https://r.jina.ai/https://elsewhere.test/article"), articleRequests)
        }

    @Test
    fun withHackerNewsRemoved_aRunNeverAsksIt() =
        runBlocking {
            val container = container()
            // The maker's blogs are on by default; only the one feed this test serves stays on.
            StarterSources.makers.forEach { container.sourceSettings.setEnabled(it.id, false) }
            container.sourceSettings.setEnabled(verge.id, true)
            container.sourceSettings.remove(Source.HN_ID)

            container.articlePrefetcher.run()

            assertEquals(emptyList<String>(), hackerNewsRequests)
            assertEquals(listOf(verge.feedUrl), feeds.requests.map { it.first })
        }
}
