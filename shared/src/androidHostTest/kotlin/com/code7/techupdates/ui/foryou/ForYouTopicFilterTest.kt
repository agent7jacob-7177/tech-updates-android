package com.code7.techupdates.ui.foryou

import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForYouTopicFilterTest {
    private val robots = FeedTopic("own-0000000a", null, "Robots", listOf("robot"), visible = true)
    private val story = Story("1", "Two Robots dance", null, "a", 1, 0, 0, storyText = null)

    @Test
    fun filtersByTheSearchAndTheTopicGiven() {
        assertTrue(story.matches("DANCE", robots))
        assertTrue(story.matches("", null))
        assertFalse(story.matches("sing", robots))
        assertFalse(story.matches("", robots.copy(keywords = listOf("car"))))
    }
}
