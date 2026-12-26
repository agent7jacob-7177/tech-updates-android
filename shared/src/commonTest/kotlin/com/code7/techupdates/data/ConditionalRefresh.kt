package com.code7.techupdates.data

import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.FeedApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.customSourceId
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.flow.first
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Two refreshes through the real repository, FeedApi and platform HTTP engine against a server in the test
// process. The app asks only https addresses of public names, so the source has one; the test's engine sends
// the request on to the local server.

object TestFeed {
    /** The public name the test source is on; `.test` never resolves. */
    const val URL = "https://feed.example.test/rss"

    const val ETAG = "\"v1\""

    const val BODY =
        """<?xml version="1.0"?><rss version="2.0"><channel><title>Local test feed</title>
        <item><title>One</title><link>https://example.com/one</link><guid>1</guid></item>
        <item><title>Two</title><link>https://example.com/two</link><guid>2</guid></item>
        </channel></rss>"""
}

/** One line of the server's log. */
data class ServedRequest(
    val ifNoneMatch: String?,
    val status: Int,
)

private object NoFrontPage : FeedSource {
    override suspend fun feed(
        query: FeedQuery,
        forceRefresh: Boolean,
    ): Result<Page> = error("Hacker News is off")

    override fun remember(story: Story) = Unit

    override fun story(id: String): Story? = null
}

suspend fun assertSecondRefreshKeepsStories(
    database: AppDatabase,
    engine: HttpClientEngine,
    log: () -> List<ServedRequest>,
) {
    val api = FeedApi(engine)
    val repository = FeedStoryRepository(database, api, NoFrontPage)
    val source =
        Source(
            customSourceId(TestFeed.URL),
            "Local test feed",
            "https://feed.example.test",
            TestFeed.URL,
            SourceKind.CUSTOM,
            enabled = true,
        )
    // Only the test feed: there is no front page here.
    repository.setEnabled(Source.HN_ID, false)
    StarterSources.makers.forEach { repository.setEnabled(it.id, false) }
    repository.add(source)

    assertTrue(repository.refresh(force = true).isSuccess)
    val first = repository.stories.first()
    assertEquals(setOf("One", "Two"), first.map { it.title }.toSet())

    assertTrue(repository.refresh(force = true).isSuccess)
    println("Server log: ${log()}")
    assertEquals(listOf(ServedRequest(null, 200), ServedRequest(TestFeed.ETAG, 304)), log())
    assertEquals(first, repository.stories.first())
    val status = repository.statuses.first().getValue(source.id)
    assertTrue(!status.failing, "a 304 counts as success")
    assertNull(database.sourceDao().get(source.id)?.retryAfterUntil)
    api.close()
}
