package com.code7.techupdates.data

import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.cappedName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val PAGE = "https://example.org/blog/index.html"

private fun link(
    href: String,
    type: String = "application/rss+xml",
    rel: String = "alternate",
) = """<link rel="$rel" type="$type" href="$href">"""

class FeedDiscoveryRulesTest {
    @Test
    fun anAddressWithoutASchemeIsReadAsHttps() {
        assertEquals("https://example.org/", websiteAddress("  Example.ORG "))
        assertEquals("https://example.org/", websiteAddress("//example.org"))
        assertEquals("https://example.org/Blog?feed=rss2", websiteAddress("HTTPS://example.org/Blog?feed=rss2#top"))
        assertEquals("https://example.org:8443/a", websiteAddress("example.org:8443/a"))
    }

    @Test
    fun otherSchemesAreRefused() {
        listOf(
            "http://example.org",
            "HTTP://example.org",
            "file:///etc/passwd",
            "file://example.org/a",
            "javascript:alert(1)",
            "JavaScript://example.org/%0aalert(1)",
            "data:text/html,<b>",
            "ftp://example.org",
            "feed://example.org/rss",
            "mailto:a@example.org",
            "http:example.org",
        ).forEach { assertNull(websiteAddress(it), it) }
    }

    @Test
    fun localAndNumericAddressesAreRefused() {
        listOf(
            "localhost",
            "https://localhost:8080/feed",
            "www.localhost",
            "a.localhost",
            "printer.local",
            "nas.lan",
            "router.home.arpa",
            "db.internal.",
            "intranet",
            "127.0.0.1",
            "10.0.0.1",
            "192.168.1.1/feed",
            "169.254.169.254/latest/meta-data",
            "0.0.0.0",
            "8.8.8.8",
            "127.1",
            "2130706433",
            "0x7f000001",
            "0177.0.0.1",
            "[::1]",
            "https://[fe80::1]/",
            "https://[::ffff:127.0.0.1]/",
            "https://example.org@127.0.0.1/",
            "https://user:secret@example.org/",
            "https://%6c%6f%63%61%6c%68%6f%73%74/",
            "https://example.org\\@localhost/",
        ).forEach { assertNull(websiteAddress(it), it) }
    }

    @Test
    fun whatIsNoAddressIsRefused() {
        listOf("", "   ", "not an address", "https://", "/feed", "example.org/a\u0000", "a.org/" + "x".repeat(3000))
            .forEach { assertNull(websiteAddress(it), it) }
    }

    @Test
    fun advertisedFeedsAreResolvedAndOnlyPublicHttpsOnesKept() {
        val html =
            "<html><head>" +
                link("/comments/feed") +
                link("rss.xml?a=1&amp;b=2") +
                link("https://feeds.example.net/atom", "application/atom+xml", rel = "Alternate home") +
                link("http://example.org/insecure") +
                link("javascript:alert(1)") +
                link("file:///etc/passwd") +
                link("https://127.0.0.1/feed") +
                link("https://localhost/feed") +
                link("/page", "text/html") +
                link("/style", rel = "stylesheet") +
                "<!-- ${link("/commented-out")} --><script>'${link("/in-a-script")}'</script></head></html>"
        assertEquals(
            listOf(
                "https://example.org/blog/rss.xml?a=1&b=2",
                "https://feeds.example.net/atom",
                "https://example.org/comments/feed",
            ),
            advertisedFeeds(html, PAGE),
        )
    }

    @Test
    fun aBaseTagMovesRelativeLinksAndFiveFeedsAreEnough() {
        val html = """<base href="https://cdn.example.org/x/">""" + (1..20).joinToString("") { link("f$it") }
        assertEquals((1..5).map { "https://cdn.example.org/x/f$it" }, advertisedFeeds(html, PAGE))
    }

    @Test
    fun largeAndBrokenPagesAreReadInReasonableTime() {
        val junk =
            "<link " + "a ".repeat(200_000) + ">" +
                "<link x=y>".repeat(100_000) +
                "<".repeat(300_000) +
                "<linkage>".repeat(50_000)
        assertEquals(listOf("https://example.org/f"), advertisedFeeds(junk + link("/f"), PAGE))
        assertEquals(emptyList(), advertisedFeeds("<!--".repeat(500_000) + link("/f"), PAGE))
        assertEquals(emptyList(), advertisedFeeds("<script>".repeat(200_000) + link("/f"), PAGE))
        assertEquals(emptyList(), advertisedFeeds("<link href=\"" + "a".repeat(2_000_000), PAGE))
        assertEquals(emptyList(), advertisedFeeds(link("a".repeat(100_000)).repeat(20), PAGE))
        assertNull(websiteAddress("a.".repeat(1_000_000)))
    }

    @Test
    fun namesAreCleanedAndCapped() {
        assertEquals("News", sourceName(" \u202ENews\u0007 ", "example.org"))
        assertEquals("example.org", sourceName("\u200B", "example.org"))
        assertEquals(Source.MAX_NAME_CHARS, sourceName("n".repeat(500), "x").length)
        // The pair at the edge goes as a whole.
        assertEquals("n".repeat(59), cappedName("n".repeat(59) + "\uD83D\uDE00"))
    }
}
