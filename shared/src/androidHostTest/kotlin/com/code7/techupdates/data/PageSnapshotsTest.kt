package com.code7.techupdates.data

import com.code7.techupdates.data.remote.Fixtures.json
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PageSnapshotsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dir by lazy { File(tmp.root, "feed_pages") }
    private val snapshots by lazy { FilePageSnapshots(Path(dir.path)) }
    private val page =
        Page(
            listOf(prefetchStory("1"), prefetchStory("2", url = null).copy(storyText = "<p>Ask</p>")),
            page = 0,
            nbPages = 3,
            fetchedAtEpochSec = 1_795_822_000L,
        )

    @Test
    fun saveThenLoad_roundTripsTheFirstPage() =
        runTest {
            snapshots.save(FeedQuery(FeedType.TOP, topicId = "AI"), page)
            assertEquals(page, snapshots.load(FeedQuery(FeedType.TOP, topicId = "AI")))
            assertNull(snapshots.load(FeedQuery(FeedType.TOP)))
            assertNull(snapshots.load(FeedQuery(FeedType.LATEST, topicId = "AI")))
        }

    @Test
    fun searchesAndLaterPages_areNotKept() =
        runTest {
            snapshots.save(FeedQuery(FeedType.TOP, query = "rust"), page)
            snapshots.save(FeedQuery(FeedType.TOP, page = 1), page.copy(page = 1))
            assertFalse(dir.exists() && dir.list().orEmpty().isNotEmpty())
            assertNull(snapshots.load(FeedQuery(FeedType.TOP, query = "rust")))
            assertNull(snapshots.load(FeedQuery(FeedType.TOP, page = 1)))
        }

    @Test
    fun aDamagedFile_countsAsNothingSaved() =
        runTest {
            snapshots.save(FeedQuery(FeedType.TOP), page)
            dir.listFiles().orEmpty().forEach { it.writeText("{not json") }
            assertNull(snapshots.load(FeedQuery(FeedType.TOP)))
        }

    @Test
    fun aPageSavedBeforeSourceIds_stillLoads() =
        runTest {
            dir.mkdirs()
            File(dir, "top_all.json").writeText(
                """{"stories":[{"id":"1","title":"Placeholder","url":"https://example.com/1","author":"pg",""" +
                    """"points":10,"numComments":3,"createdAtEpochSec":1000}],"nbPages":3,"fetchedAtEpochSec":500}""",
            )
            val story = snapshots.load(FeedQuery(FeedType.TOP))?.stories?.single()
            assertEquals("1", story?.id)
            assertEquals("hn", story?.sourceId)
        }

    @Test
    fun theSourceId_isKept() =
        runTest {
            val other = page.copy(stories = listOf(prefetchStory("1").copy(sourceId = "lwn")))
            snapshots.save(FeedQuery(FeedType.TOP), other)
            assertEquals(other, snapshots.load(FeedQuery(FeedType.TOP)))
        }

    @Test
    fun repository_opensFromTheSavedCopyWhenOffline() =
        runTest {
            var failing = false
            val engine =
                MockEngine {
                    if (failing) respond("", HttpStatusCode.InternalServerError) else json("search_front_page.json")
                }
            val online = StoryRepository(HnApi(engine), nowEpochSec = { 1_795_822_000L }, snapshots = snapshots)
            val fresh = online.feed(FeedQuery(FeedType.TOP)).getOrThrow()

            // A new process: nothing in memory, no network.
            failing = true
            val restarted = StoryRepository(HnApi(engine), nowEpochSec = { 1_795_900_000L }, snapshots = snapshots)
            val offline = restarted.feed(FeedQuery(FeedType.TOP)).getOrThrow()

            assertTrue(offline.offline)
            assertTrue(offline.fromCache)
            assertEquals(fresh.stories, offline.stories)
            assertEquals(1_795_822_000L, offline.fetchedAtEpochSec)
            assertEquals(fresh.stories.first(), restarted.story(fresh.stories.first().id))
            assertTrue(restarted.feed(FeedQuery(FeedType.LATEST)).isFailure)
        }
}
