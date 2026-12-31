package com.code7.techupdates.data

import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.Story
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Loading, saving and previewing an own topic (docs/TOPICS_PLAN.md, rules 5 and 7). */
class OwnTopicFeedTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = 1_795_822_000L
    private val requests = mutableListOf<HttpRequestData>()
    private var failing = false
    private var nbPages = 10

    /** Titles and points per page; a page not named has only a story that does not match. */
    private var pages = mapOf<Int, List<Pair<String, Int>>>()
    private val engine =
        MockEngine { request ->
            requests += request
            val page = request.url.parameters["page"]?.toInt() ?: 0
            val hits =
                (pages[page] ?: listOf("Robotics weekly" to 9)).mapIndexed { i, (title, points) ->
                    """{"objectID":"$page$i","title":"$title","points":$points,"created_at_i":$now,"author":"a"}"""
                }
            if (failing) {
                respond("", HttpStatusCode.InternalServerError)
            } else {
                respond(
                    """{"hits":[${hits.joinToString(",")}],"page":$page,"nbPages":$nbPages}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
    private val topic = FeedTopic("own-0000000a", null, "Robots", listOf("robot"), visible = true)
    private val query = FeedQuery(FeedType.TOP, topic.id, ownTopic = topic)
    private val snapshots by lazy { FilePageSnapshots(Path(File(tmp.root, "pages").path)) }

    private fun repository() = StoryRepository(HnApi(engine), nowEpochSec = { now }, snapshots = snapshots)

    private fun asked() = requests.map { it.url.parameters["page"] }

    @Test
    fun anEmptyPageAsksTheNextOne() =
        runTest {
            pages = mapOf(1 to listOf("A robot" to 3, "Robotics" to 8, "Two robots" to 7))
            val page = repository().feed(query).getOrThrow()
            assertEquals(listOf("Two robots", "A robot"), page.stories.map { it.title })
            assertEquals(1, page.page)
            assertEquals(10, page.nbPages)
            assertEquals(listOf("0", "1"), asked())
            assertEquals(page, snapshots.load(query))
        }

    @Test
    fun atMostThreePagesPerLoad() =
        runTest {
            val page = repository().feed(query.copy(page = 2)).getOrThrow()
            assertEquals(emptyList<Story>(), page.stories)
            assertEquals(4, page.page)
            assertEquals(listOf("2", "3", "4"), asked())
        }

    @Test
    fun theLastPageEndsTheSearch() =
        runTest {
            nbPages = 2
            assertEquals(1, repository().feed(query).getOrThrow().page)
            assertEquals(listOf("0", "1"), asked())
        }

    @Test
    fun aSavedPageBelongsToTheKeywords() =
        runTest {
            pages = mapOf(0 to listOf("A robot" to 3))
            repository().feed(query)
            failing = true
            val offline = repository().feed(query).getOrThrow()
            assertEquals(listOf("A robot"), offline.stories.map { it.title })
            val edited = query.copy(ownTopic = topic.copy(keywords = listOf("robot", "arm")))
            assertNull(snapshots.load(edited))
            assertEquals(true, repository().feed(edited).isFailure)
        }

    private fun preview(
        on: Boolean = true,
        sites: List<Story> = emptyList(),
    ) = DefaultTopicPreview(HnApi(engine), { sites }, { on }, { now })

    @Test
    fun previewCountsAndNamesTheTopThree() =
        runTest {
            nbPages = 1
            pages = mapOf(0 to listOf("robot a" to 3, "robot b" to 30, "Robotics" to 99, "robot c" to 5, "robots" to 4))
            val found = preview().check(listOf("Robot")) as TopicPreviewResult.Found
            assertEquals(4, found.count)
            assertEquals(false, found.more)
            assertEquals(false, found.fromSites)
            assertEquals(listOf("robot b", "robot c", "robots"), found.top.map { it.title })
            val parameters = requests.single().url.parameters
            assertEquals("100", parameters["hitsPerPage"])
            assertEquals("robot robots", parameters["optionalWords"])
        }

    @Test
    fun previewSaysWhenThereAreMoreHits() =
        runTest {
            pages = mapOf(0 to (1..100).map { "robot $it" to it })
            val found = preview().check(listOf("robot")) as TopicPreviewResult.Found
            assertEquals(100, found.count)
            assertEquals(true, found.more)
            assertEquals(1, requests.size)
        }

    @Test
    fun previewFails() =
        runTest {
            failing = true
            assertEquals(TopicPreviewResult.Failed, preview().check(listOf("robot")))
        }

    @Test
    fun previewCountsThisWeeksSiteHeadlinesWhileHackerNewsIsOff() =
        runTest {
            fun headline(
                id: String,
                title: String,
                age: Long,
            ) = Story(id, title, null, "a", 0, 0, now - age, storyText = null, sourceId = "lwn")
            val sites =
                listOf(
                    headline("1", "robot one", 400),
                    headline("2", "Robots two", 100),
                    headline("3", "Gardening", 50),
                    headline("4", "robot three", 300),
                    headline("5", "robot four", 200),
                    headline("6", "robot of last month", 30 * 86_400L),
                )
            val found = preview(on = false, sites = sites).check(listOf("robot")) as TopicPreviewResult.Found
            assertEquals(4, found.count)
            assertEquals(true, found.fromSites)
            assertEquals(listOf("2", "5", "4"), found.top.map { it.id })
            assertEquals(0, requests.size)
        }
}
