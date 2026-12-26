package com.code7.techupdates.ui.foryou

import com.code7.techupdates.data.toItem
import com.code7.techupdates.domain.MakerSpacing
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.recommender.Event
import com.code7.techupdates.recommender.Model
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.recommender.Recommender
import com.code7.techupdates.recommender.Seen
import com.code7.techupdates.recommender.Signal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** All data is invented. */
class ForYouMixTest {
    private val subjects =
        listOf("lantern", "harbour", "orchard", "compass", "meadow", "quarry", "bridge", "violin", "glacier", "pottery")
    private val angles = listOf("survey", "repair", "history", "pricing", "festival", "archive", "workshop")

    private fun story(
        source: String,
        index: Int,
        points: Int = 0,
    ) = Story(
        id = if (source == "hn") "${1000 + index}" else "f:$source:$index",
        title = "${subjects[(index + source.length) % subjects.size]} ${angles[index % angles.size]} number $index",
        url = if (source == "hn") "https://paper$index.test/a" else "https://$source.test/$index",
        author = "someone",
        points = points,
        numComments = 0,
        createdAtEpochSec = 10_000L - index,
        storyText = null,
        sourceId = source,
    )

    /** 120 Hacker News stories from 900 points down, and three sites of 15. */
    private val hackerNews = List(120) { story("hn", it, points = 900 - 7 * it) }
    private val sites = listOf("kitelog", "gardennotes", "tidepaper").map { id -> List(15) { story(id, it) } }
    private val read = "gardennotes"

    /** Five stories read on one site, and ten from Hacker News scrolled past. */
    private fun model(): Model =
        Recommender.train(
            List(5) { Event(Signal.READ, story(read, 100 + it).toItem(), it.toLong()) },
            List(10) { Seen(story("hn", 200 + it).toItem(), 1, it.toLong()) },
        )

    private fun shareOfFirst20(picks: List<Story>) = picks.take(20).count { it.sourceId == read }

    /** How "For you" ranked before: one list, every site story with 30 points. */
    private fun before(model: Model?) =
        Ranking
            .rank(hackerNews + sites.flatten(), model, Story::toItem) { if (it.sourceId == "hn") it.points else 30 }
            .map { it.value }

    private fun after(model: Model?) = ForYouMix.mix(listOf(hackerNews) + sites, model).map { it.value }

    @Test
    fun measure_theReadSitesShareOfTheFirst20Picks() {
        val model = model()

        // Nothing learned: 30 points never beat Hacker News; now an equal share of four sources.
        assertEquals(0, shareOfFirst20(before(null)))
        assertEquals(5, shareOfFirst20(after(null)))
        // Five reads: the site's domain alone already lifted all 15 of its stories before. Now it gets every
        // "best" place, and the other sources keep their turns.
        assertEquals(15, shareOfFirst20(before(model)))
        assertEquals(12, shareOfFirst20(after(model)))
    }

    @Test
    fun withoutAModel_theSourcesTakeTurns() {
        assertEquals(
            List(5) { listOf("hn", "kitelog", "gardennotes", "tidepaper") }.flatten(),
            after(null).take(20).map { it.sourceId },
        )
    }

    @Test
    fun withAModel_noSourceLosesItsTurn() {
        val picks = after(model())

        assertEquals(Ranking.LIMIT, picks.size)
        assertEquals(picks.size, picks.distinctBy { it.id }.size)
        // Every other place of the first 20 goes to the four sources in turn.
        picks.take(20).groupingBy { it.sourceId }.eachCount().let { counts ->
            assertEquals(4, counts.size)
            assertTrue(counts.values.all { it >= 2 })
        }
    }

    @Test
    fun aSourceThatRunsOut_dropsOut() {
        val short = listOf(story("kitelog", 0))
        val picks = ForYouMix.mix(listOf(hackerNews.take(3), short, emptyList()), null)

        assertEquals(listOf("1000", "f:kitelog:0", "1001", "1002"), picks.map { it.value.id })
    }

    private val blogs = StarterSources.makers.map { blog -> List(8) { story(blog.id, it) } }

    private fun makerPlaces(picks: List<Story>) =
        picks.indices.filter { MakerSpacing.isMaker(picks[it].sourceId) }.map { it + 1 }

    /** Trained on the maker's blogs, so their stories score best. */
    private fun likesMakers(): Model =
        Recommender.train(
            List(10) { Event(Signal.READ, story(blogs[it % 2][0].sourceId, 100 + it).toItem(), it.toLong()) },
            List(10) { Seen(story("hn", 200 + it).toItem(), 1, it.toLong()) },
        )

    private fun picks(
        sources: List<List<Story>>,
        model: Model?,
    ) = ForYouMix.mix(sources, model).map { it.value }

    @Test
    fun freshInstall_theKthMakerStoryIsPick5kOrLater() {
        listOf(null, likesMakers()).forEach { model ->
            val places = makerPlaces(picks(listOf(hackerNews) + blogs, model))

            assertEquals(5, places.first())
            places.forEachIndexed { k, place -> assertTrue(place >= 5 * (k + 1), "$places") }
            assertEquals(8, places.size)
        }
        assertEquals((1..8).map { it * 5 }, makerPlaces(picks(listOf(hackerNews) + blogs, null)))
        // The model does favour them: every one stands at the first place it may.
        assertEquals((1..8).map { it * 5 }, makerPlaces(picks(listOf(hackerNews) + blogs, likesMakers())))
    }

    @Test
    fun manySites_andNoHackerNews_holdThemBackToo() {
        listOf(null, likesMakers()).forEach { model ->
            listOf(listOf(hackerNews) + sites + blogs, sites + blogs).forEach { sources ->
                val places = makerPlaces(picks(sources, model))

                assertTrue(places.isNotEmpty())
                places.forEachIndexed { k, place -> assertTrue(place >= 5 * (k + 1), "$places") }
            }
        }
    }

    @Test
    fun onlyTheMakersBlogs_areNotHeldBack_andFollowWhenTheOthersRunOut() {
        listOf(null, likesMakers()).forEach { model ->
            assertEquals((1..16).toList(), makerPlaces(picks(blogs, model)))
            val short = picks(listOf(hackerNews.take(6)) + blogs, model)
            assertEquals(listOf(5) + (8..22), makerPlaces(short))
        }
    }
}
