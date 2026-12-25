package com.code7.techupdates.data

import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.remote.FeedEntry
import com.code7.techupdates.data.remote.FeedLimits
import com.code7.techupdates.data.remote.feedUserAgent
import com.code7.techupdates.data.remote.retryAfterSeconds
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedRulesTest {
    private val now = 1_800_000_000L

    private fun entry(
        key: String,
        date: Long? = null,
        guid: String? = key,
    ) = FeedEntry(guid, key, "https://example.com/$key", "", date)

    private fun items(
        entries: List<FeedEntry>,
        stored: List<FeedItemEntity> = emptyList(),
        at: Long = now,
    ) = feedItems("lwn", entries, stored, at)

    private fun List<FeedItemEntity>.titles() = map { it.title }

    @Test
    fun keepsThe50NewestByDate_whateverTheFeedOrder() {
        val oldestFirst = (1..60).map { entry("$it", now - 1000 + it) }

        val kept = items(oldestFirst)

        assertEquals((60 downTo 11).map { "$it" }, kept.titles())
        assertEquals(FeedLimits.MAX_STORIES_PER_SITE, kept.size)
    }

    @Test
    fun aFutureDateBecomesTheTimeFirstSeen_andStaysAfterThatDateHasPassed() {
        val feed = listOf(entry("future", now + 500), entry("past", now - 500))
        val first = items(feed)
        assertEquals(listOf(now, now - 500), first.map { it.publishedAt })

        assertEquals(first, items(feed, first, at = now + 100))
        assertEquals(first, items(feed, first, at = now + 10_000))
    }

    @Test
    fun aDateMovedEarlierIsTaken_aLaterOneIsNot() {
        val stored = items(listOf(entry("a", now - 100)))

        assertEquals(now - 200, items(listOf(entry("a", now - 200)), stored).single().publishedAt)
        assertEquals(now - 100, items(listOf(entry("a", now - 50)), stored).single().publishedAt)
    }

    @Test
    fun aSiteWithoutDates_startsADayOldInFeedOrder() {
        val first = items(listOf(entry("a"), entry("b"), entry("c")))

        assertEquals(listOf("a", "b", "c"), first.titles())
        assertEquals((0..2).map { now - FeedLimits.UNDATED_AGE_SEC - it }, first.map { it.publishedAt })
    }

    @Test
    fun undatedEntries_keepTheTimeFirstSeen_andOnlyOnesOnTopCountAsNew() {
        val first = items(listOf(entry("a"), entry("b")))
        val later = now + 3600

        val second = items(listOf(entry("new"), entry("a"), entry("b"), entry("below")), first, later)

        assertEquals(listOf("new", "a", "b", "below"), second.titles())
        assertEquals(later, second[0].publishedAt)
        assertEquals(first, second.subList(1, 3))
        assertEquals(first[1].publishedAt - 1, second[3].publishedAt)
    }

    @Test
    fun aLongSiteWithoutDates_doesNotBringItsOlderEntriesBackAsNew() {
        val feed = (1..80).map { entry("$it") }
        val first = items(feed)

        assertEquals(first, items(feed, first, now + 3600))
    }

    @Test
    fun idsComeFromTheGuidElseTheLink_andRepeatsAreDropped() {
        val kept =
            items(
                listOf(
                    entry("a", guid = "g"),
                    entry("b", guid = "g"),
                    entry("c", guid = " "),
                    entry("d", guid = null),
                ),
            )

        assertEquals(listOf("a", "c", "d"), kept.titles())
        assertEquals(3, kept.map { it.storyId }.toSet().size)
    }

    @Test
    fun theSameAddressIgnoresSchemeFragmentWwwCaseOfTheHostAndATrailingSlash() {
        val key = addressKey("https://example.com/a/b")
        for (same in listOf(
            "http://example.com/a/b",
            "https://www.EXAMPLE.com/a/b/",
            "https://example.com:443/a/b#comments",
        )) {
            assertEquals(key, addressKey(same), same)
        }
        for (other in listOf(
            "https://example.com/a/B",
            "https://example.com/a/b?x=1",
            "https://blog.example.com/a/b",
        )) {
            assertFalse(key == addressKey(other), other)
        }
        assertEquals("example.com?q=a/", addressKey("https://example.com/?q=a/"))
    }

    @Test
    fun hidingOneSiteLeavesOtherSitesAlone() {
        val hidden = listOf("a.example")
        assertTrue(isOnHiddenSite("https://a.example/x", hidden))
        assertTrue(isOnHiddenSite("https://blog.a.example/x", hidden))
        assertFalse(isOnHiddenSite("https://b.example/x", hidden))
        assertFalse(isOnHiddenSite("https://nota.example/x", hidden))
    }

    @Test
    fun aHiddenSiteTakesItsSubdomainsButNotLookAlikes() {
        val hidden = listOf("example.com")

        assertTrue(isOnHiddenSite("https://www.example.com/a", hidden))
        assertTrue(isOnHiddenSite("https://blog.example.com/a", hidden))
        assertFalse(isOnHiddenSite("https://notexample.com/a", hidden))
        assertFalse(isOnHiddenSite(null, hidden))
    }

    private fun story(
        id: String,
        url: String?,
        at: Long,
        sourceId: String = Source.HN_ID,
    ) = Story(id, id, url, "", 0, 0, at, null, sourceId)

    @Test
    fun mergeIsNewestFirst_oneEntryPerAddress_hackerNewsWins_andOnlyItIsFiltered() {
        val hn =
            listOf(
                story("1", "https://example.com/same", 10),
                story("2", "https://hidden.example/a", 50),
                story("3", null, 30),
            )
        val feeds =
            listOf(
                story("f:lwn:a", "http://www.example.com/same/#x", 99, "lwn"),
                story("f:lwn:b", "https://hidden.example/b", 40, "lwn"),
                story("f:lwn:c", "https://example.com/two", 20, "lwn"),
                story("f:eff:c", "https://example.com/two", 60, "eff"),
            )

        val merged = mergeStories(hn, feeds, listOf("hidden.example"))

        assertEquals(listOf("f:lwn:b", "3", "f:lwn:c", "1"), merged.map { it.id })
    }

    @Test
    fun largeFeedsAndAddressesAreQuick() {
        val entries = (1..30_000).map { entry("$it") }
        assertEquals(FeedLimits.MAX_STORIES_PER_SITE, items(entries, items(entries)).size)

        for (filler in listOf("a", "/", "?", "#", ".", ":", "@", "%20", "://")) {
            val long = "https://example.com/" + filler.repeat(200_000) + "x"
            addressKey(long)
            isOnHiddenSite(long, listOf("example.com"))
            addressKey("https://" + filler.repeat(200_000))
        }
        val stories = (1..5_000).map { story("$it", "https://example.com/$it", it.toLong()) }
        assertEquals(5_000, mergeStories(stories, stories, listOf("other.example")).size)
    }

    @Test
    fun retryAfterIsSecondsOrADate_neverMoreThanADay() {
        // 2027-01-15T08:00:00Z
        assertEquals(120, retryAfterSeconds("120", now))
        assertEquals(90, retryAfterSeconds("Fri, 15 Jan 2027 08:01:30 GMT", now))
        assertEquals(0, retryAfterSeconds("Fri, 15 Jan 2027 07:00:00 GMT", now))
        assertEquals(FeedLimits.MAX_RETRY_AFTER_SEC, retryAfterSeconds("86401", now))
        assertEquals(FeedLimits.MAX_RETRY_AFTER_SEC, retryAfterSeconds("9223372036854775807", now))
        assertEquals(FeedLimits.MAX_RETRY_AFTER_SEC, retryAfterSeconds("99999999999999999999999", now))
        assertEquals(FeedLimits.MAX_RETRY_AFTER_SEC, retryAfterSeconds("Fri, 15 Jan 9999 08:00:00 GMT", now))
        assertNull(retryAfterSeconds("later", now))
        assertNull(retryAfterSeconds("-5", now))
        assertNull(retryAfterSeconds("", now))
        for (filler in listOf("1 ", "a", " ", "-")) assertNull(retryAfterSeconds(filler.repeat(200_000) + "x", now))
        assertEquals(FeedLimits.MAX_RETRY_AFTER_SEC, retryAfterSeconds("9".repeat(200_000), now))
    }

    @Test
    fun userAgentNamesTheAppItsVersionAndTheSupportPage() {
        assertEquals("Code7TechUpdates/0.1.4 (+https://agent7jacob.com/support/)", feedUserAgent("v0.1.4 (9)"))
        assertEquals("Code7TechUpdates (+https://agent7jacob.com/support/)", feedUserAgent(""))
    }
}
