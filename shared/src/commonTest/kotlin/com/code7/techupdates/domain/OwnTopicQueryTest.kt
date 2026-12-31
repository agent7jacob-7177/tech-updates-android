package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OwnTopicQueryTest {
    private val now = 1_000_000L
    private val week = now - 7 * 86_400L
    private val topic =
        FeedTopic("own-0000000a", null, "Robotics", listOf("Robot", "robot arm"), visible = true)

    private fun request(
        feed: FeedType,
        query: String = "",
    ) = FeedQuery(feed, topic.id, query, ownTopic = topic).buildRequest(now)

    private fun params(
        query: String,
        optional: String,
        filters: String,
    ) = mapOf(
        "hitsPerPage" to "30",
        "page" to "0",
        "tags" to "story",
        "numericFilters" to filters,
        "query" to query,
        "optionalWords" to optional,
        "restrictSearchableAttributes" to "title",
        "typoTolerance" to "false",
        "queryType" to "prefixNone",
    )

    @Test
    fun withoutSearchText() {
        val words = "robot robots arm arms"
        val popular = params(words, words, "created_at_i>$week,points>2")
        assertEquals(SearchRequest("search", popular), request(FeedType.TOP))
        assertEquals(SearchRequest("search", popular), request(FeedType.WEEK))
        assertEquals(
            SearchRequest("search_by_date", params(words, words, "points>2")),
            request(FeedType.LATEST),
        )
    }

    @Test
    fun withSearchTextOnlyTheTopicsWordsAreOptional() {
        assertEquals(
            params("boston robot robots arm arms", "robot robots arm arms", "created_at_i>$week,points>2"),
            request(FeedType.TOP, "boston").params,
        )
        // A searched word stays required.
        assertEquals(
            params("Robot robots arm arms", "robots arm arms", "created_at_i>$week,points>2"),
            request(FeedType.TOP, "Robot").params,
        )
    }

    @Test
    fun wordsWhosePluralTakesEsAreAskedWithEs() {
        val words = listOf("bus", "box", "quiz", "crash", "patch", "path")
        val own = topic.copy(keywords = words)
        val asked = FeedQuery(topicId = own.id, ownTopic = own).buildRequest(now).params["optionalWords"]
        assertEquals(
            "bus buss buses box boxs boxes quiz quizs quizes crash crashs crashes patch patchs patches path paths",
            asked,
        )
    }

    @Test
    fun theTopicMustBeTheChosenOne() {
        assertFailsWith<IllegalArgumentException> { FeedQuery(topicId = "AI", ownTopic = topic) }
    }
}
