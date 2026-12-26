package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val NOW = 1_800_000_000L
private const val HOUR = 3_600L
private const val DAY = 24 * HOUR

private fun news(
    id: Int,
    ageSec: Long = id * HOUR,
    url: String = "https://hn.example/$id",
) = Story("$id", "Story $id", url, "pg", 100, 1, NOW - ageSec, null)

private fun post(
    source: String,
    key: String,
    ageSec: Long,
    url: String = "https://$source.example/$key",
    title: String = "Post $key",
) = Story("f:$source:$key", title, url, "", 0, 0, NOW - ageSec, null, source)

private fun mix(
    feed: FeedType,
    pages: List<List<Story>>,
    sites: List<List<Story>>,
    hasMore: Boolean = false,
    affinity: ((Story) -> Double)? = null,
) = FeedMix.mix(MixInput(feed, pages, hasMore, sites, NOW), { it }, affinity)

private fun List<Story>.ids() = map { it.id }

class FeedMixTest {
    private val pages = listOf(listOf(news(1), news(2), news(3)), listOf(news(4), news(5), news(6)))
    private val blog = listOf(post("blog", "old", 9 * DAY), post("blog", "new", 2 * DAY))
    private val busy = (1..5).map { post("busy", "$it", it * 30 * 60L) }

    @Test
    fun withoutSiteStories_thePagesAreAsTheyCame_alsoWithALearnedInterest() {
        val unsorted = listOf(listOf(news(3), news(1)), listOf(news(1), news(2)))

        FeedType.entries.forEach { feed ->
            val mixed = mix(feed, unsorted, listOf(emptyList()), hasMore = true) { it.id.toDouble() }
            assertEquals(listOf("3", "1", "2"), mixed.ids())
        }
    }

    @Test
    fun top_aWeeklyBlog_getsOneTurnForItsFreshPost_andTheOldOneComesAfterTheMix() {
        val mixed = mix(FeedType.TOP, pages, listOf(blog))

        assertEquals(listOf("1", "f:blog:new", "2", "3", "4", "5", "6", "f:blog:old"), mixed.ids())
    }

    @Test
    fun top_theOldPost_waitsUntilHackerNewsHasNoMorePages() {
        val first = mix(FeedType.TOP, pages.take(1), listOf(blog), hasMore = true)

        assertEquals(listOf("1", "f:blog:new", "2", "3"), first.ids())
    }

    @Test
    fun top_sevenDaysIsStillFresh() {
        val edge = listOf(post("blog", "edge", 7 * DAY), post("blog", "past", 7 * DAY + 1))

        val mixed = mix(FeedType.TOP, pages.take(1), listOf(edge))

        assertEquals(listOf("1", "f:blog:edge", "2", "3", "f:blog:past"), mixed.ids())
    }

    @Test
    fun top_takesTurns_soNoSourceTakesOver() {
        val mixed = mix(FeedType.TOP, pages.take(1), listOf(busy, listOf(post("small", "a", DAY))))

        assertEquals(
            listOf("1", "f:busy:1", "f:small:a", "2", "f:busy:2", "3", "f:busy:3", "f:busy:4", "f:busy:5"),
            mixed.ids(),
        )
    }

    @Test
    fun addingAPage_onlyAddsAtTheEnd_inEveryList() {
        val sites = listOf(busy, blog, listOf(post("slow", "a", 4 * HOUR), post("slow", "b", 8 * DAY)))
        val three = pages + listOf(listOf(news(7), news(8)))

        FeedType.entries.forEach { feed ->
            var before = emptyList<String>()
            (1..three.size).forEach { count ->
                val now = mix(feed, three.take(count), sites, hasMore = count < three.size).ids()
                assertEquals(before, now.take(before.size), "$feed, $count pages")
                assertEquals(now.distinct(), now, "$feed repeats")
                before = now
            }
        }
    }

    @Test
    fun latest_isNewestFirst_andHoldsBackSiteStoriesOlderThanTheLoadedPages() {
        val site = listOf(post("a", "new", 90 * 60L), post("a", "older", 10 * HOUR))

        val first = mix(FeedType.LATEST, pages.take(1), listOf(site), hasMore = true)
        assertEquals(listOf("1", "f:a:new", "2", "3"), first.ids())

        val all = mix(FeedType.LATEST, pages, listOf(site))
        assertEquals(listOf("1", "f:a:new", "2", "3", "4", "5", "6", "f:a:older"), all.ids())
    }

    @Test
    fun week_leavesOutSiteStoriesOlderThanSevenDays() {
        val mixed = mix(FeedType.WEEK, pages.take(1), listOf(blog))

        assertEquals(listOf("1", "f:blog:new", "2", "3"), mixed.ids())
    }

    @Test
    fun theSameArticle_isShownOnce_asTheHackerNewsEntry() {
        val shared = "https://a.example/x"
        val site = listOf(post("a", "x", HOUR, shared), post("a", "y", 2 * HOUR))
        val page = listOf(news(1), news(2, url = shared), news(3))

        FeedType.entries.forEach { feed ->
            val mixed = mix(feed, listOf(page), listOf(site))
            assertEquals(1, mixed.count { it.url == shared }, "$feed")
            assertEquals("2", mixed.first { it.url == shared }.id, "$feed")
        }
    }

    @Test
    fun theSameArticle_onALaterPage_takesThePlaceTheSiteStoryHad() {
        val shared = "https://a.example/x"
        val site = listOf(post("a", "x", DAY, shared))
        val later = listOf(news(3), news(4, url = shared))

        val first = mix(FeedType.TOP, listOf(listOf(news(1), news(2))), listOf(site), hasMore = true)
        val second = mix(FeedType.TOP, listOf(listOf(news(1), news(2)), later), listOf(site))

        assertEquals(listOf("1", "f:a:x", "2"), first.ids())
        assertEquals(listOf("1", "4", "2", "3"), second.ids())
    }

    @Test
    fun twoSitesWithOneArticle_listItOnce_andTwoHackerNewsPostsOfItBoth() {
        val shared = "https://a.example/x"
        val twice = listOf(news(1, url = shared), news(2, url = shared))

        val sites = listOf(listOf(post("a", "x", HOUR, shared)), listOf(post("b", "x", HOUR, shared)))

        assertEquals(listOf("1", "2"), mix(FeedType.TOP, listOf(twice), sites).ids())
        assertEquals(listOf("f:a:x"), mix(FeedType.TOP, emptyList(), sites).ids())
    }

    @Test
    fun learnedInterest_reordersEachSourceInTop_withoutChangingWhoseTurnItIs() {
        val liked = setOf("3", "f:busy:2")

        val mixed =
            mix(FeedType.TOP, pages.take(1), listOf(busy.take(2))) { if (it.id in liked) 1.0 else 0.0 }

        assertEquals(listOf("3", "f:busy:2", "1", "f:busy:1", "2"), mixed.ids())
    }

    @Test
    fun learnedInterest_inWeek_reordersTheSitesOnly() {
        val mixed =
            mix(FeedType.WEEK, pages.take(1), listOf(busy.take(2))) {
                if (it.id in
                    setOf("3", "f:busy:2")
                ) {
                    1.0
                } else {
                    0.0
                }
            }

        assertEquals(listOf("1", "f:busy:2", "2", "f:busy:1", "3"), mixed.ids())
    }

    @Test
    fun learnedInterest_movesAStoryOnlyWithinItsWindow() {
        val many = (1..12).map { post("a", "$it".padStart(2, '0'), it * HOUR) }

        val mixed = mix(FeedType.TOP, emptyList(), listOf(many)) { if (it.id == "f:a:12") 1.0 else 0.0 }

        assertEquals("f:a:12", mixed[FeedMix.LEARNED_WINDOW].id)
    }

    @Test
    fun headlines_matchTheSearchAndTheTopic() {
        val story = post("a", "1", HOUR, title = "A new Rust compiler")

        assertTrue(FeedMix.matches(story, "", ""))
        assertTrue(FeedMix.matches(story, "rust", "Programming"))
        assertFalse(FeedMix.matches(story, "python", ""))
        assertFalse(FeedMix.matches(story, "", "Space"))
    }
}
