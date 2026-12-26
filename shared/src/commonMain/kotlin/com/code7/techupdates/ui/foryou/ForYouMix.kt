package com.code7.techupdates.ui.foryou

import com.code7.techupdates.data.toItem
import com.code7.techupdates.domain.MakerSpacing
import com.code7.techupdates.domain.Story
import com.code7.techupdates.recommender.Model
import com.code7.techupdates.recommender.Ranked
import com.code7.techupdates.recommender.Ranking
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * "For you" over several sources (docs/SOURCES_V2_PLAN.md, "Learning"). Points of one source say nothing about
 * another, so a story's popularity is its place within its own source, and every source has a share of the picks.
 * The scoring itself is [Ranking.rank], unchanged.
 */
internal object ForYouMix {
    /** Turns popularity 0..1 into the points [Ranking.popularity] reads back as that value. */
    private const val POINTS_DECADES = 3

    /**
     * At most [Ranking.LIMIT] picks. Each list of [sources] holds one source's candidates, the most popular first;
     * their order is the order the sources take turns in. Without a [model] the picks are one per source per round.
     * With one, every other pick is the best score of any source and the picks between go to the sources in turn,
     * so learned interest can give a source more places, but none loses its turn. The exception are the maker's blogs:
     * while they have to wait ([MakerSpacing]) they get neither kind of pick.
     */
    fun mix(
        sources: List<List<Story>>,
        model: Model?,
    ): List<Ranked<Story>> {
        val lanes = MakerSpacing.joined(sources).filter { it.isNotEmpty() }.map { ArrayDeque(rankWithin(it, model)) }
        val picks = mutableListOf<Ranked<Story>>()
        var turn = 0
        while (picks.size < Ranking.LIMIT && lanes.any { it.isNotEmpty() }) {
            val open = openLanes(lanes, picks)
            val best = model != null && picks.size % 2 == 0
            val lane =
                if (best) {
                    open.maxBy { it.first().score }
                } else {
                    while (lanes[turn % lanes.size] !in open) turn++
                    lanes[turn++ % lanes.size]
                }
            picks += lane.removeFirst()
        }
        return picks
    }

    /** The lanes that may give the next pick: those with a story, without the maker's blogs while these wait. */
    private fun openLanes(
        lanes: List<ArrayDeque<Ranked<Story>>>,
        picks: List<Ranked<Story>>,
    ): List<ArrayDeque<Ranked<Story>>> {
        val filled = lanes.filter { it.isNotEmpty() }
        if (!MakerSpacing.holds(picks.size, picks.count { MakerSpacing.isMaker(it.value.sourceId) })) return filled
        return filled.filterNot { MakerSpacing.isMaker(it.first().value.sourceId) }.ifEmpty { filled }
    }

    /** One source on its own: the first story has popularity 1, the last one nearly 0. */
    private fun rankWithin(
        stories: List<Story>,
        model: Model?,
    ): List<Ranked<Story>> =
        Ranking
            .rank(stories.withIndex().toList(), model, { it.value.toItem() }) {
                points((stories.size - it.index).toDouble() / stories.size)
            }.map { Ranked(it.value.value, it.score, it.why) }

    private fun points(popularity: Double): Int = (10.0.pow(POINTS_DECADES * popularity) - 1).roundToInt()
}
