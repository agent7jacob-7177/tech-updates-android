package com.code7.techupdates.domain

/** What [FeedMix.mix] mixes: the Hacker News pages loaded so far and the stored stories of the sites. */
data class MixInput(
    val feed: FeedType,
    /** In the order they were loaded, each page in the API's order. */
    val hackerNews: List<List<Story>>,
    /** Whether Hacker News has a page that is not loaded yet. */
    val hasMore: Boolean,
    /** One list per site, in the order the sites take turns. */
    val sites: List<List<Story>>,
    val nowEpochSec: Long,
)

/**
 * Top, Latest and This week over all followed sources (docs/SOURCES_V2_PLAN.md). In the rounds of Top and This week
 * the maker's blogs wait for their places ([MakerSpacing]).
 *
 * The result only grows at its end when a Hacker News page is added: what [mix] returned for pages 1..n is the
 * start of what it returns for pages 1..n+1, so nothing repeats or jumps while paging. For that it stops where
 * the next Hacker News story is needed and not loaded yet. The one change to an earlier place: a site story whose
 * article turns up on a later Hacker News page is shown as that Hacker News entry, where it already was.
 */
object FeedMix {
    /** An older site story has no turn of its own in Top; it is listed after the mix. */
    const val RESERVED_MAX_AGE_SEC = 7 * 86_400L

    /** The learned interest reorders stories of one source only within this many neighbours. */
    const val LEARNED_WINDOW = 10

    /**
     * The mixed list. With no site story it is the Hacker News pages as they came. [address] says which links are
     * the same article. [affinity] is the learned interest in a story, or null while too little has been learned;
     * it reorders Top (every source) and This week (sites only).
     */
    fun mix(
        input: MixInput,
        address: (String) -> String,
        affinity: ((Story) -> Double)? = null,
    ): List<Story> {
        val hackerNews = input.hackerNews.flatten()
        if (input.sites.all { it.isEmpty() }) return hackerNews.distinctBy(Story::id)
        val out = Listing(hackerNews, address)
        when (input.feed) {
            FeedType.LATEST -> latest(input, hackerNews, out)
            FeedType.TOP -> top(input, affinity, out)
            FeedType.WEEK -> week(input, affinity, out)
        }
        return out.stories
    }

    /** Whether a stored site headline belongs in the list for a search and a topic. */
    fun matches(
        story: Story,
        query: String,
        topicId: String,
    ): Boolean = matches(story, query, Topic.byId(topicId)?.let { FeedTopic.builtIn(it, visible = true) })

    /** The same for a topic of the user's list, built-in or own; null is "All". */
    fun matches(
        story: Story,
        query: String,
        topic: FeedTopic?,
    ): Boolean = story.title.contains(query, ignoreCase = true) && topic?.matches(story.title) != false

    private fun latest(
        input: MixInput,
        hackerNews: List<Story>,
        out: Listing,
    ) {
        val news = Lane(hackerNews)
        val sites = Lane(newestFirst(input.sites.flatten()))
        while (true) {
            val next = out.peek(news)
            // Older site stories wait: the next page may hold newer ones.
            if (next == null && input.hasMore) return
            val site = out.peek(sites)
            val lane =
                when {
                    site != null && (next == null || site.createdAtEpochSec > next.createdAtEpochSec) -> sites
                    next != null -> news
                    else -> return
                }
            out.take(lane)
        }
    }

    private fun top(
        input: MixInput,
        affinity: ((Story) -> Double)?,
        out: Listing,
    ) {
        val since = input.nowEpochSec - RESERVED_MAX_AGE_SEC
        val news = input.hackerNews.flatMap { learned(it, affinity) }
        val sites = MakerSpacing.joined(input.sites)
        val fresh = sites.map { site -> newestFirst(site).filter { it.createdAtEpochSec >= since } }
        takeTurns(Lane(news), input.hasMore, fresh.map { Lane(learned(it, affinity)) }, out)
        if (input.hasMore) return
        val old = Lane(newestFirst(input.sites.flatten().filter { it.createdAtEpochSec < since }))
        while (out.peek(old) != null) out.take(old)
    }

    private fun week(
        input: MixInput,
        affinity: ((Story) -> Double)?,
        out: Listing,
    ) {
        val since = input.nowEpochSec - FeedQuery.WEEK_SECONDS
        val sites =
            MakerSpacing.joined(input.sites).map { site ->
                Lane(learned(newestFirst(site).filter { it.createdAtEpochSec >= since }, affinity))
            }
        takeTurns(Lane(input.hackerNews.flatten()), input.hasMore, sites, out)
    }

    /**
     * One story per source per round, Hacker News first. A source that has no more drops out: nothing repeats. A
     * maker's blog that has to wait ([MakerSpacing]) misses its turn.
     */
    private fun takeTurns(
        news: Lane,
        hasMore: Boolean,
        sites: List<Lane>,
        out: Listing,
    ) {
        val lanes = listOf(news) + sites

        fun othersHaveMore() = hasMore || lanes.any { !it.isMaker && out.peek(it) != null }

        fun waits(lane: Lane) =
            lane.isMaker && MakerSpacing.holds(out.stories.size, out.makersListed) && othersHaveMore()

        do {
            var took = false
            for (lane in lanes) {
                val more = out.peek(lane) != null
                if (!more && lane === news && hasMore) return
                if (more && !waits(lane)) {
                    out.take(lane)
                    took = true
                }
            }
        } while (took)
    }

    private fun learned(
        stories: List<Story>,
        affinity: ((Story) -> Double)?,
    ): List<Story> =
        if (affinity == null) {
            stories
        } else {
            stories.chunked(LEARNED_WINDOW).flatMap { window -> window.sortedByDescending(affinity) }
        }

    private fun newestFirst(stories: List<Story>): List<Story> =
        stories.sortedWith(compareByDescending<Story> { it.createdAtEpochSec }.thenBy { it.id })

    private class Lane(
        val stories: List<Story>,
    ) {
        var next = 0

        /** Whether this is the lane of one of the maker's blogs. */
        val isMaker = stories.firstOrNull()?.let { MakerSpacing.isMaker(it.sourceId) } == true
    }

    /** The list being built: one entry per article, and the Hacker News one where there is one. */
    private class Listing(
        hackerNews: List<Story>,
        private val address: (String) -> String,
    ) {
        val stories = mutableListOf<Story>()

        /** Counted by lane, also for one shown as the Hacker News entry: a later page must not move places. */
        var makersListed = 0
            private set
        private val ids = HashSet<String>()

        /** Article to the source whose entry is listed. */
        private val listed = HashMap<String, String>()
        private val news: Map<String, Story> = hackerNews.asReversed().associateBy(::article)

        /** The next story of [lane] that is not listed yet; passes over those that are. */
        fun peek(lane: Lane): Story? {
            while (lane.next < lane.stories.size && isListed(lane.stories[lane.next])) lane.next++
            return lane.stories.getOrNull(lane.next)
        }

        /** Lists what [peek] returned. */
        fun take(lane: Lane) {
            val story = lane.stories[lane.next++]
            if (lane.isMaker) makersListed++
            val key = article(story)
            val shown = if (story.isFeedStory) news[key] ?: story else story
            stories += shown
            ids += shown.id
            listed[key] = shown.sourceId
        }

        private fun isListed(story: Story): Boolean {
            val source = listed[article(story)]
            // Two Hacker News posts of one link are two discussions, as with Hacker News alone.
            return story.id in ids || (source != null && (story.isFeedStory || source != Source.HN_ID))
        }

        private fun article(story: Story): String = story.url?.let(address) ?: story.id
    }
}
