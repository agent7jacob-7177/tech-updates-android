package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourceTest {
    @Test
    fun feedIds_areStableAndCarryTheSource() {
        // FNV-1a 64 reference values: these ids are stored, so they must not change.
        assertEquals("f:lwn:af63dc4c8601ec8c", feedStoryId("lwn", "a"))
        assertEquals("f:lwn:cbf29ce484222325", feedStoryId("lwn", ""))
        assertEquals("c-af63dc4c8601ec8c", customSourceId("a"))
        assertNotEquals(feedStoryId("lwn", "a"), feedStoryId("lwn", "b"))
        assertEquals("lwn", sourceIdOfStory(feedStoryId("lwn", "https://lwn.net/Articles/1/")))
        val custom = customSourceId("https://example.com/feed")
        assertEquals(custom, sourceIdOfStory(feedStoryId(custom, "x")))
        assertFailsWith<IllegalArgumentException> { feedStoryId("a:b", "x") }
    }

    @Test
    fun onlyDigitsAreHackerNewsIds() {
        assertTrue(isHackerNews("41234567"))
        assertFalse(isHackerNews(""))
        assertFalse(isHackerNews("12a"))
        assertFalse(isHackerNews(feedStoryId("nasa", "1")))
        assertEquals("hn", sourceIdOfStory("41234567"))
        assertNull(sourceIdOfStory("abc"))
        assertNull(sourceIdOfStory("f:lwn"))
        assertNull(sourceIdOfStory("f::123"))
    }

    @Test
    fun starterSet_isOffAndUsesHttps() {
        val starters = StarterSources.all
        assertEquals(listOf("verge", "lobsters", "lwn", "eff", "conversation", "nasa"), starters.map { it.id })
        assertTrue(starters.all { !it.enabled && it.kind == SourceKind.STARTER })
        assertTrue(starters.all { it.siteUrl.startsWith("https://") && it.feedUrl.startsWith("https://") })
        assertFalse(Source.HackerNews.enabled)
    }

    @Test
    fun mySites_needsAnotherSourceOn() {
        val atFirst = listOf(Source.HackerNews) + StarterSources.all
        assertFalse(atFirst.showsMySites())
        assertFalse((atFirst + Source.HackerNews.copy(enabled = true)).showsMySites())
        assertTrue((atFirst + StarterSources.all.first().copy(enabled = true)).showsMySites())
    }
}
