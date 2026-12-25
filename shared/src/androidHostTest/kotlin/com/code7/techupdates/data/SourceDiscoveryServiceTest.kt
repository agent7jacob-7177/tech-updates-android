package com.code7.techupdates.data

import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.customSourceId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val HOME = "https://example.org/"
private const val FEED = "https://example.org/feed"

private fun answer(
    url: String,
    body: String,
) = FeedResponse.Fetched(url, body.encodeToByteArray(), "text/xml", FeedValidators())

private fun rss(
    vararg items: String,
    title: String = "Example",
    link: String = "",
) = "<rss version='2.0'><channel><title>$title</title>$link" +
    items.joinToString("") { "<item>$it</item>" } + "</channel></rss>"

private fun item(
    n: Int,
    link: String = "https://example.org/$n",
) = "<title>Story $n</title><link>$link</link><pubDate>Fri, 25 Dec 2026 0$n:00:00 GMT</pubDate>"

private fun page(vararg feeds: String) =
    "<html><head>" +
        feeds.joinToString("") { "<link rel='alternate' type='application/rss+xml' href='$it'>" } +
        "</head><body></body></html>"

class SourceDiscoveryServiceTest {
    private val fetcher = FakeFeedFetcher()
    private var now = 1_000L
    private val service = SourceDiscoveryService(fetcher, nowEpochSec = { now }, dispatcher = Dispatchers.Unconfined)

    private fun serve(
        url: String,
        body: String,
        finalUrl: String = url,
    ) {
        fetcher.responses[url] = answer(finalUrl, body)
    }

    private fun discover(input: String = "example.org") = runBlocking { service.discover(input) }

    private fun found(input: String = "example.org") = discover(input) as Discovery.Found

    private val asked get() = fetcher.requests.map { it.first }

    @Test
    fun theAddressItselfIsAFeed() {
        serve(FEED, rss(item(1), item(3), item(2), item(4)))
        val result = found("example.org/feed")
        assertEquals(listOf(FEED), asked)
        assertEquals(FEED, result.source.feedUrl)
        assertEquals(customSourceId(FEED), result.source.id)
        assertEquals(SourceKind.CUSTOM, result.source.kind)
        assertEquals("https://example.org", result.source.siteUrl)
        assertEquals("Example", result.source.name)
        assertEquals(4, result.storyCount)
        assertEquals(listOf("Story 4", "Story 3", "Story 2"), result.latest.map { it.title })
    }

    @Test
    fun aFeedAddressKeepsTheSiteItNames() {
        serve(FEED, rss(item(1), link = "<link>https://example.net/blog</link>"))
        assertEquals("https://example.net/blog", found(FEED).source.siteUrl)
    }

    @Test
    fun aPageNamesItsFeed() {
        serve(HOME, page("/news.xml"))
        serve("https://example.org/news.xml", rss(item(1), link = "<link>https://elsewhere.example/</link>"))
        val source = found().source
        assertEquals("https://example.org/news.xml", source.feedUrl)
        // A feed found on a page cannot claim to be another site.
        assertEquals("https://example.org", source.siteUrl)
        assertEquals(listOf(HOME, "https://example.org/news.xml"), asked)
    }

    @Test
    fun theUsualAddressesAreTriedInOrder() {
        serve(HOME, "<html></html>")
        assertEquals(Discovery.NoFeed("example.org"), discover())
        val paths = listOf("feed", "rss", "feed.xml", "rss.xml", "atom.xml", "index.xml", "feed.atom")
        assertEquals(listOf(HOME) + paths.map { HOME + it }, asked)
    }

    @Test
    fun eachUsualAddressCanBeTheOne() {
        listOf("feed", "rss", "feed.xml", "rss.xml", "atom.xml", "index.xml", "feed.atom").forEach { path ->
            fetcher.responses.clear()
            serve(HOME, "<html></html>")
            serve(HOME + path, rss(item(1)))
            assertEquals(HOME + path, found().source.feedUrl)
        }
    }

    @Test
    fun aBrokenAdvertisedFeedLeadsOnToTheUsualAddresses() {
        serve(HOME, page("/gone.xml"))
        serve("https://example.org/rss", rss(item(1)))
        assertEquals("https://example.org/rss", found().source.feedUrl)
    }

    @Test
    fun theUsualAddressesAreOnTheHostTheRedirectLedTo() {
        serve(HOME, "<html></html>", finalUrl = "https://blog.example.org/home")
        serve("https://blog.example.org/feed", rss(item(1)))
        assertEquals("https://blog.example.org/feed", found().source.feedUrl)
    }

    @Test
    fun anErrorPageStillLeadsToTheUsualAddresses() {
        serve(FEED, rss(item(1)))
        assertEquals(FEED, found().source.feedUrl)
        fetcher.responses.clear()
        assertEquals(Discovery.Failed(FeedFailure.HTTP_STATUS), discover())
    }

    @Test
    fun noAnswerAtAllEndsTheSearch() {
        listOf(FeedFailure.NETWORK, FeedFailure.TIMEOUT, FeedFailure.NOT_HTTPS, FeedFailure.NOT_PUBLIC).forEach {
            fetcher.requests.clear()
            fetcher.responses[HOME] = FeedResponse.Failed(it)
            assertEquals(Discovery.Failed(it), discover())
            assertEquals(listOf(HOME), asked)
        }
    }

    @Test
    fun aFeedWithNothingToListIsNotOffered() {
        val unusable = Discovery.NoFeed("example.org", unusableFeed = true)
        serve(FEED, rss())
        assertEquals(unusable, discover(FEED))
        serve(FEED, rss(item(1, link = "http://example.org/1"), "<title>No link</title>"))
        assertEquals(unusable, discover(FEED))
        serve(HOME, page("/feed"))
        assertEquals(unusable, discover())
    }

    @Test
    fun anEmptyAdvertisedFeedLeadsOnToAFullOne() {
        serve(HOME, page("/empty.xml"))
        serve("https://example.org/empty.xml", rss())
        serve(FEED, rss(item(1)))
        assertEquals(FEED, found().source.feedUrl)
    }

    @Test
    fun hostileInputIsNeverAskedFor() {
        listOf(
            "http://example.org",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "localhost",
            "https://127.0.0.1/feed",
            "192.168.0.1",
            "[::1]",
        ).forEach { assertEquals(it, Discovery.InvalidAddress, discover(it)) }
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun aPageCannotSendTheSearchToALocalOrInsecureAddress() {
        serve(HOME, page("https://192.168.0.1/feed", "http://example.org/feed", "file:///feed", "javascript:x"))
        discover()
        assertEquals(emptyList<String>(), asked.filterNot { it.startsWith(HOME) })
    }

    @Test
    fun aSiteThatAsksToWaitIsNotAskedAgainUntilThen() {
        fetcher.responses[HOME] = FeedResponse.RateLimited(60)
        assertEquals(Discovery.RateLimited(60), discover())
        now += 10
        assertEquals(Discovery.RateLimited(50), discover())
        assertEquals(1, asked.size)
        now += 50
        discover()
        assertEquals(2, asked.size)
    }

    @Test
    fun aLimitOnOneOfTheUsualAddressesEndsTheSearch() {
        serve(HOME, "<html></html>")
        fetcher.responses[FEED] = FeedResponse.RateLimited(null)
        assertEquals(Discovery.RateLimited(null), discover())
        assertEquals(listOf(HOME, FEED), asked)
    }

    @Test
    fun aTitleIsCappedAndAnUntitledFeedIsNamedAfterItsSite() {
        serve(FEED, rss(item(1), title = "n".repeat(200)))
        assertEquals("n".repeat(60), found(FEED).source.name)
        serve(FEED, rss(item(1), title = ""))
        assertEquals("example.org", found(FEED).source.name)
    }

    @Test
    fun anEntryWithoutADateHasNoAge() {
        serve(FEED, rss("<title>A</title><link>https://example.org/a</link>"))
        assertEquals(0L, found(FEED).latest.single().createdAtEpochSec)
        assertNull(found(FEED).latest.single().storyText)
    }
}
