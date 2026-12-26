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
        assertTrue(Source.HackerNews.enabled)
    }

    @Test
    fun makersBlogs_areOnAndOpenInTheReader() {
        val makers = StarterSources.makers
        assertEquals(listOf("Jacob Benny John", "Agent 7"), makers.map { it.name })
        assertTrue(makers.all { it.enabled && it.kind == SourceKind.STARTER && it.storiesOpenInReader })
        assertTrue(makers.all { it.feedUrl == it.siteUrl + "/blog/feed.xml" })
    }

    @Test
    fun mySites_needsAnotherSourceOn() {
        val atFirst = listOf(Source.HackerNews) + StarterSources.all
        assertFalse(atFirst.showsMySites())
        assertFalse((atFirst + Source.HackerNews.copy(enabled = true)).showsMySites())
        assertTrue((atFirst + StarterSources.all.first().copy(enabled = true)).showsMySites())
    }

    @Test
    fun hackerNewsOn_onlyWhileItIsSwitchedOn() {
        assertTrue(listOf(Source.HackerNews).hackerNewsOn)
        assertFalse(listOf(Source.HackerNews.copy(enabled = false)).hackerNewsOn)
        assertFalse(emptyList<Source>().hackerNewsOn)
    }

    private fun storyOf(
        sourceId: String,
        url: String = "https://example.com/a",
    ) = Story(sourceId, "T", url, "", 0, 0, 0, null, sourceId)

    private fun sourceOf(
        id: String,
        readsInApp: Boolean?,
        siteUrl: String = "https://example.com",
    ) = Source(id, id, siteUrl, "", SourceKind.CUSTOM, true, readsInApp)

    @Test
    fun opensInReader_alwaysForHackerNews() {
        val verge = storyOf(Source.HN_ID, "https://www.theverge.com/a")
        assertTrue(verge.opensInReader(Source.HackerNews.copy(readsInApp = false)))
        assertTrue(verge.opensInReader(null))
    }

    @Test
    fun opensInReader_neverForTheVerge() {
        assertFalse(storyOf("verge").opensInReader(sourceOf("verge", readsInApp = true)))
        assertFalse(storyOf("verge").opensInReader(null))
        // The same site added by the user under another feed address.
        assertFalse(storyOf("c-1", "https://www.theverge.com/a").opensInReader(sourceOf("c-1", null)))
        assertFalse(storyOf("c-1").opensInReader(sourceOf("c-1", null, "https://theverge.com")))
    }

    @Test
    fun opensInReader_neverForTheConversation() {
        assertFalse(storyOf("conversation").opensInReader(sourceOf("conversation", readsInApp = true)))
        assertFalse(storyOf("conversation").opensInReader(null))
        // An edition the user added by hand, on the domain or a subdomain.
        for (url in listOf("https://theconversation.com/uk/a", "https://cdn.theconversation.com/a")) {
            assertFalse(storyOf("c-1", url).opensInReader(sourceOf("c-1", readsInApp = true)))
            assertFalse(storyOf("c-1").opensInReader(sourceOf("c-1", null, url)))
            assertFalse(sourceOf("c-1", true, url).storiesOpenInReader)
        }
    }

    @Test
    fun opensInReader_forADomainThatOnlyLooksAlike() {
        for (url in listOf("https://nottheconversation.com/a", "https://theconversation.com.example.org/a")) {
            assertTrue(storyOf("c-1", url).opensInReader(sourceOf("c-1", null, url)))
        }
    }

    @Test
    fun opensInReader_forAHackerNewsStoryLinkingToTheConversation() {
        assertTrue(storyOf(Source.HN_ID, "https://theconversation.com/a").opensInReader(Source.HackerNews))
    }

    @Test
    fun opensInReader_unlessTheSiteFailedItsCheck() {
        assertFalse(storyOf("c-1").opensInReader(sourceOf("c-1", readsInApp = false)))
        assertTrue(storyOf("c-1").opensInReader(sourceOf("c-1", readsInApp = true)))
        assertTrue(storyOf("c-1").opensInReader(sourceOf("c-1", readsInApp = null)))
        assertTrue(storyOf("c-gone").opensInReader(null))
    }

    @Test
    fun storiesOpenInReader_followsTheSameRuleForASource() {
        assertTrue(Source.HackerNews.storiesOpenInReader)
        assertFalse(StarterSources.all.single { it.id == Source.VERGE_ID }.storiesOpenInReader)
        assertFalse(StarterSources.all.single { it.id == Source.CONVERSATION_ID }.storiesOpenInReader)
        assertTrue(sourceOf("c-1", null).storiesOpenInReader)
        assertFalse(sourceOf("c-1", false).storiesOpenInReader)
    }
}
