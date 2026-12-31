package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedTopicTest {
    private val robots = FeedTopic("own-0000000a", null, "Robotics", listOf("robot"), visible = true)
    private val ai = FeedTopic.builtIn(Topic.AI, visible = true)

    private fun story(title: String) = Story("1", title, null, "a", 1, 0, 0, storyText = null)

    @Test
    fun theTagIsTheFirstShownTopicInTheUsersOrder() {
        val title = "An AI robot"
        assertEquals(ai, tagTopic(title, listOf(ai, robots)))
        assertEquals(robots, tagTopic(title, listOf(robots, ai)))
        assertEquals(ai, tagTopic(title, listOf(robots.copy(visible = false), ai)))
        assertNull(tagTopic(title, listOf(robots.copy(visible = false), ai.copy(visible = false))))
        assertNull(tagTopic("Gardening", listOf(ai, robots)))
        assertEquals("Robotics", robots.tag)
        assertEquals("ML", FeedTopic.builtIn(Topic.ML, visible = true).tag)
    }

    @Test
    fun theDefaultsTagAsBefore() {
        val titles = listOf("OpenAI chip", "A Rust compiler", "NASA raises funding", "Gardening")
        titles.forEach { assertEquals(topicOf(it), tagTopic(it, FeedTopic.Defaults)?.tag.orEmpty()) }
    }

    @Test
    fun siteHeadlinesAreFilteredByTheTopicGiven() {
        assertTrue(FeedMix.matches(story("Robots arrive"), "arrive", robots))
        assertFalse(FeedMix.matches(story("Robots arrive"), "leave", robots))
        assertFalse(FeedMix.matches(story("Robotics arrive"), "", robots))
        assertTrue(FeedMix.matches(story("Robotics arrive"), "", null as FeedTopic?))
        assertFalse(FeedMix.matches(story("Robots arrive"), "", ai))
    }

    @Test
    fun keywordsAreTrimmedAndNotRepeated() {
        assertEquals(listOf("Robot", "robot arm"), cleanKeywords(listOf(" Robot ", "robot", "", "robot   arm")))
    }
}
