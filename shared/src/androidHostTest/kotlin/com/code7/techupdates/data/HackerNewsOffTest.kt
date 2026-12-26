package com.code7.techupdates.data

import com.code7.techupdates.data.remote.Fixtures.json
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.SearchRequest
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hacker News switched off or removed: no list, For you search or background run asks it for stories. */
class HackerNewsOffTest {
    private val paths = mutableListOf<String>()
    private var on = false
    private val repo =
        StoryRepository(
            HnApi(
                MockEngine { request ->
                    paths += request.url.encodedPath
                    if (request.url.encodedPath.contains("/items/")) {
                        json("item_story.json")
                    } else {
                        json("search_front_page.json")
                    }
                },
            ),
            nowEpochSec = { 1_795_822_000L },
            hackerNewsOn = { on },
        )

    @Test
    fun feedsAndCandidates_areEmpty_withoutARequest_alsoWithACachedPage() =
        runTest {
            on = true
            repo.feed(FeedQuery(FeedType.TOP))
            on = false
            paths.clear()

            FeedType.entries.forEach { type ->
                assertTrue(
                    repo
                        .feed(FeedQuery(type))
                        .getOrThrow()
                        .stories
                        .isEmpty(),
                )
                assertTrue(
                    repo
                        .feed(FeedQuery(type), forceRefresh = true)
                        .getOrThrow()
                        .stories
                        .isEmpty(),
                )
            }
            assertTrue(repo.candidates(SearchRequest("search", emptyMap())).getOrThrow().isEmpty())
            assertEquals(emptyList<String>(), paths)
        }

    @Test
    fun aSavedStorysDiscussion_stillOpens() =
        runTest {
            assertTrue(repo.fetchStory("1").isSuccess)
            assertTrue(repo.discussion("1").isSuccess)
            assertEquals(2, paths.size)
        }
}
