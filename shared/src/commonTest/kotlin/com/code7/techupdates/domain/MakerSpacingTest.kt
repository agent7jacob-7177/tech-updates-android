package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NOW = 1_800_000_000L
private const val JBJ = "jacobbennyjohn"
private const val AGENT = "agent7"

private fun news(
    id: Int,
    url: String = "https://hn.example/$id",
) = Story("$id", "Story $id", url, "pg", 100, 1, NOW - id * 3_600L, null)

private fun posts(
    source: String,
    count: Int,
    ageDays: Long = 1,
) = (1..count).map {
    val age = ageDays * 86_400L + it
    Story("f:$source:$it", "Post $it", "https://$source.example/$it", "", 0, 0, NOW - age, null, source)
}

private fun mix(
    feed: FeedType,
    pages: List<List<Story>>,
    sites: List<List<Story>>,
    hasMore: Boolean = false,
    affinity: ((Story) -> Double)? = null,
) = FeedMix.mix(MixInput(feed, pages, hasMore, sites, NOW), { it }, affinity)

/** The 1-based places of the maker's stories. */
private fun List<Story>.makerPlaces() = indices.filter { MakerSpacing.isMaker(this[it].sourceId) }.map { it + 1 }

private fun List<Story>.ids() = map { it.id }

/** The maker's blogs in Top and This week ([MakerSpacing]). */
class MakerSpacingTest {
    private val mixed = listOf(FeedType.TOP, FeedType.WEEK)
    private val pages = (0..3).map { page -> (1..10).map { news(page * 10 + it) } }
    private val blogs = listOf(posts(JBJ, 4), posts(AGENT, 4))

    @Test
    fun freshInstall_theKthMakerStoryStandsAtPlace5k_withAndWithoutALearnedInterest() {
        val likesMakers: (Story) -> Double = { if (MakerSpacing.isMaker(it.sourceId)) 1.0 else 0.0 }
        mixed.forEach { feed ->
            listOf(null, likesMakers).forEach { affinity ->
                val list = mix(feed, pages, blogs, affinity = affinity)

                assertEquals((1..8).map { it * 5 }, list.makerPlaces(), "$feed")
                assertEquals((1..40).map { "$it" }, list.filter { it.sourceId == Source.HN_ID }.ids(), "$feed")
                assertEquals(48, list.size)
            }
        }
    }

    @Test
    fun theNewestPostOfEitherBlogIsNext() {
        val old = posts(JBJ, 2, ageDays = 3)
        val recent = posts(AGENT, 1, ageDays = 1)
        mixed.forEach { feed ->
            val list = mix(feed, pages, listOf(old, recent))

            assertEquals((recent + old).ids(), list.filter { MakerSpacing.isMaker(it.sourceId) }.ids(), "$feed")
        }
    }

    @Test
    fun manySites_keepTheirOrder_andOneTakesTheSkippedPlace() {
        val others = listOf("a", "b", "c").map { posts(it, 6) }
        mixed.forEach { feed ->
            val without = mix(feed, pages, others)
            val with = mix(feed, pages, blogs + others)

            assertEquals(without.ids(), with.filterNot { MakerSpacing.isMaker(it.sourceId) }.ids(), "$feed")
            with.makerPlaces().forEachIndexed { k, place -> assertTrue(place >= 5 * (k + 1), "$feed $place") }
            // Hacker News and the three sites have places 1 to 5: the first round, then Hacker News again.
            assertEquals(6, with.makerPlaces().first())
        }
    }

    @Test
    fun whenTheOtherSourcesRunOut_theMakerStoriesFollow() {
        mixed.forEach { feed ->
            val list = mix(feed, listOf((1..6).map { news(it) }), blogs)

            assertEquals(listOf(5) + (8..14), list.makerPlaces(), "$feed")
            assertEquals(14, list.size)
        }
    }

    @Test
    fun withoutHackerNews_theOtherSitesHoldThemBack() {
        mixed.forEach { feed ->
            val list = mix(feed, emptyList(), blogs + listOf(posts("a", 12)))

            assertEquals(listOf(5, 10), list.makerPlaces().take(2), "$feed")
            assertEquals(20, list.size)
        }
    }

    @Test
    fun onlyTheBlogs_orOneOfThem_holdNothingBack() {
        mixed.forEach { feed ->
            assertEquals((1..8).toList(), mix(feed, emptyList(), blogs).makerPlaces(), "$feed")
            assertEquals((1..4).toList(), mix(feed, emptyList(), blogs.take(1)).makerPlaces(), "$feed")
        }
    }

    @Test
    fun aBlogTheUserAddedThemselves_isAnOrdinarySource() {
        val own = posts(customSourceId("https://agent7jacob.com/blog/feed.xml"), 2)

        assertEquals(own[0].id, mix(FeedType.TOP, pages, listOf(own))[1].id)
    }

    @Test
    fun aPostThatIsAlsoOnHackerNews_isShownOnce_andDoesNotBreakPaging() {
        val shared = blogs[0][0].url!!
        val sites = listOf(blogs[0], posts(AGENT, 4, ageDays = 2))
        val first = listOf((1..10).map { news(it) })
        val second = first + listOf(listOf(news(11, url = shared), news(12)))

        mixed.forEach { feed ->
            val before = mix(feed, first, sites, hasMore = true)
            val after = mix(feed, second, sites)

            // The Hacker News entry takes the place the post had; no other place moves.
            assertEquals(blogs[0][0].id, before[4].id, "$feed")
            assertEquals("11", after[4].id, "$feed")
            assertEquals(before.ids().map { if (it == blogs[0][0].id) "11" else it }, after.ids().take(before.size))
            assertEquals(1, after.count { it.url == shared })
        }
    }

    @Test
    fun paging_onlyAddsAtTheEnd_andDoesNotFillUpWithMakerStories() {
        val few = pages.map { it.take(3) }
        val sites = blogs + listOf(posts("a", 2), posts("b", 1, ageDays = 9))
        mixed.forEach { feed ->
            var before = emptyList<String>()
            (1..few.size).forEach { count ->
                val more = count < few.size
                val list = mix(feed, few.take(count), sites, hasMore = more)
                assertEquals(before, list.ids().take(before.size), "$feed, $count pages")
                if (more) {
                    list.makerPlaces().forEachIndexed { k, place -> assertTrue(place >= 5 * (k + 1), "$feed $place") }
                }
                before = list.ids()
            }
        }
    }

    @Test
    fun latest_isStillNewestFirst() {
        val list = mix(FeedType.LATEST, pages, blogs)

        assertEquals(list.sortedByDescending { it.createdAtEpochSec }.ids(), list.ids())
    }
}
