package com.code7.techupdates.domain

/** Live Hacker News feeds (JS `FEEDS`: "top", "new", "week"). */
enum class FeedType { TOP, LATEST, WEEK }

/** An Algolia request: endpoint relative to the API base plus query parameters (in JS order). */
data class SearchRequest(
    val endpoint: String,
    val params: Map<String, String>,
)

/** What the feed screen asks for. [query] is the (already trimmed) user search text. */
data class FeedQuery(
    val feed: FeedType = FeedType.TOP,
    val topicId: String = "",
    val query: String = "",
    val page: Int = 0,
    /** The chosen topic when it is an own one; [topicId] is then its id. */
    val ownTopic: FeedTopic? = null,
) {
    init {
        require(ownTopic == null || (ownTopic.builtIn == null && ownTopic.id == topicId)) { "Not the own topic chosen" }
    }

    val topic: Topic? get() = Topic.byId(topicId)

    /** User query + topic search terms, as JS `[state.query, topic && topic.q].filter(Boolean).join(" ")`. */
    val combinedQuery: String get() = listOfNotNull(query, topic?.q).filter { it.isNotEmpty() }.joinToString(" ")

    /** Whether results must be re-sorted by points (JS `load`: week, or top with a search/topic). */
    val sortsByPoints: Boolean
        get() = feed == FeedType.WEEK || (feed == FeedType.TOP && (query.isNotEmpty() || topicId.isNotEmpty()))

    /**
     * Exact port of JS `buildUrl(page)`. An own topic (docs/TOPICS_PLAN.md, rule 5) asks for any of its keywords'
     * words in the title, so its results still have to pass [FeedTopic.matches].
     */
    fun buildRequest(nowEpochSec: Long): SearchRequest {
        val searched = query.lowercase().words().toSet()
        val topicWords =
            ownTopic
                ?.keywords
                .orEmpty()
                .flatMap { it.lowercase().words() }
                .flatMap { word -> listOf(word) + pluralEndings(word).map { word + it } }
                .distinct()
                .filterNot { it in searched }
        val q = (listOf(combinedQuery) + topicWords).filter { it.isNotEmpty() }.joinToString(" ")
        val params = linkedMapOf("hitsPerPage" to PAGE_SIZE.toString(), "page" to page.toString())
        val week = nowEpochSec - WEEK_SECONDS
        var endpoint = ENDPOINT_SEARCH
        when {
            feed == FeedType.TOP && q.isEmpty() && ownTopic == null -> {
                params["tags"] = "front_page"
            }

            feed == FeedType.LATEST -> {
                endpoint = ENDPOINT_SEARCH_BY_DATE
                params["tags"] = "story"
                params["numericFilters"] = "points>${minPoints(LATEST_MIN_POINTS)}"
            }

            else -> {
                // "This week", or Top with a search/topic: popular stories from the last 7 days
                val builtInMin = if (q.isNotEmpty()) QUERY_MIN_POINTS else WEEK_MIN_POINTS
                params["tags"] = "story"
                params["numericFilters"] = "created_at_i>$week,points>${minPoints(builtInMin)}"
            }
        }
        if (q.isNotEmpty()) params["query"] = q
        if (ownTopic != null) {
            params["optionalWords"] = topicWords.joinToString(" ")
            params["restrictSearchableAttributes"] = "title"
            params["typoTolerance"] = "false"
            params["queryType"] = "prefixNone"
        }
        return SearchRequest(endpoint, params)
    }

    private fun minPoints(builtIn: Int): Int = if (ownTopic == null) builtIn else OWN_TOPIC_MIN_POINTS

    /** Also "es" where a plural takes it ("crashes"); "s" stays, for names such as "OSs". The matcher accepts both. */
    private fun pluralEndings(word: String): List<String> =
        if (ES_ENDINGS.any(word::endsWith)) listOf("s", "es") else listOf("s")

    private fun String.words(): List<String> = KeywordMatch.collapseSpaces(this).split(' ').filter { it.isNotEmpty() }

    companion object {
        const val PAGE_SIZE = 30
        const val ENDPOINT_SEARCH = "search"
        const val ENDPOINT_SEARCH_BY_DATE = "search_by_date"
        const val WEEK_SECONDS = 7 * 86_400L
        const val LATEST_MIN_POINTS = 5
        const val QUERY_MIN_POINTS = 10
        const val WEEK_MIN_POINTS = 50
        const val OWN_TOPIC_MIN_POINTS = 2
        private val ES_ENDINGS = listOf("s", "x", "z", "ch", "sh")
    }
}
