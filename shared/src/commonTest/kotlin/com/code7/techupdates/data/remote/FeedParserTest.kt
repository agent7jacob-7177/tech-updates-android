package com.code7.techupdates.data.remote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val BASE = "https://example.org/blog/feed.xml"

private fun parse(
    xml: String,
    contentType: String? = null,
) = XmlFeedParser().parse(xml.encodeToByteArray(), contentType, BASE)

private fun rss(vararg items: String) =
    """<rss version="2.0" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:atom="http://www.w3.org/2005/Atom"
        xmlns:media="http://search.yahoo.com/mrss/"><channel><title>T</title>
        ${items.joinToString("") { "<item>$it</item>" }}</channel></rss>"""

private fun atom(vararg entries: String) =
    """<feed xmlns="http://www.w3.org/2005/Atom"><title>T</title>
        ${entries.joinToString("") { "<entry>$it</entry>" }}</feed>"""

private const val LINK = "<link>https://example.org/a</link>"

/** The only entry of an RSS feed with one item. */
private fun item(body: String) = assertNotNull(parse(rss(body))).entries.single()

/** 2026-12-25T13:00:00Z */
private const val NOON = 1798203600L

class FeedParserTest {
    /** The shape of the maker's blogs: a feed-level author and full text as escaped HTML. Made-up content. */
    @Test
    fun fullTextAtomBlog() {
        val xml =
            """<?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Made-up Blog: notes</title>
              <link href="https://example.org/blog/"/>
              <link rel="self" href="https://example.org/blog/feed.xml"/>
              <id>https://example.org/blog/</id>
              <updated>2026-12-25T13:00:00Z</updated>
              <author><name>A. Writer</name></author>
              <entry>
                <title>A made-up post (with brackets)</title>
                <link href="https://example.org/blog/made-up/"/>
                <id>https://example.org/blog/made-up/</id>
                <published>2026-12-25T13:00:00Z</published>
                <updated>2026-12-25T13:00:00Z</updated>
                <content type="html">&lt;p&gt;Placeholder text &amp;ldquo;quoted&amp;rdquo;.&lt;/p&gt;</content>
              </entry>
            </feed>"""
        val feed = assertNotNull(parse(xml))
        assertEquals("Made-up Blog: notes", feed.title)
        assertEquals(
            listOf(
                FeedEntry(
                    guid = "https://example.org/blog/made-up/",
                    title = "A made-up post (with brackets)",
                    link = "https://example.org/blog/made-up/",
                    author = "A. Writer",
                    publishedAtEpochSec = NOON,
                ),
            ),
            feed.entries,
        )
    }

    @Test
    fun theVerge() {
        val feed = assertNotNull(parse(StarterFeedFixtures.VERGE))
        assertEquals("The Verge", feed.title)
        assertEquals("https://www.theverge.com", feed.siteUrl)
        assertEquals(3, feed.entries.size)
        assertEquals(
            FeedEntry(
                guid = "https://www.theverge.com/?p=1060515",
                title = "I tried Adam Mosseri’s \$300 Negroni and unfortunately it’s very good",
                link = "https://www.theverge.com/tech/1060515/meta-instagram-adam-mosseri-negroni",
                author = "Allison Johnson",
                publishedAtEpochSec = NOON,
            ),
            feed.entries.first(),
        )
    }

    @Test
    fun lobsters() {
        val feed = assertNotNull(parse(StarterFeedFixtures.LOBSTERS))
        assertEquals("Lobsters", feed.title)
        assertEquals("https://lobste.rs/", feed.siteUrl)
        assertEquals(
            listOf("openwall.com via dzwdz", "by freddyb", "abhi.now by abhigyantrips"),
            feed.entries.map {
                it.author
            },
        )
        assertEquals("https://lobste.rs/s/4fbd1w", feed.entries.first().guid)
        assertEquals("https://www.openwall.com/lists/oss-security/2026/12/24/12", feed.entries.first().link)
    }

    @Test
    fun lwn() {
        val feed = assertNotNull(parse(StarterFeedFixtures.LWN))
        assertEquals("LWN.net", feed.title)
        assertEquals("[\$] The beginning of the 7.5 merge window", feed.entries.last().title)
        assertEquals(listOf("jzb", "daroc", "corbet"), feed.entries.map { it.author })
    }

    @Test
    fun eff() {
        val feed = assertNotNull(parse(StarterFeedFixtures.EFF))
        assertEquals("Deeplinks", feed.title)
        val first = feed.entries.first()
        assertEquals("Meeting the Moment: Standing Up to Online Intimidation", first.title)
        assertEquals("112651 at https://www.eff.org", first.guid)
        assertEquals("Katharine Trendacosta", first.author)
        assertEquals("🐱 No AI Overview, Just the Links, Please | EFFector 38.23", feed.entries.last().title)
    }

    @Test
    fun theConversation() {
        val feed = assertNotNull(parse(StarterFeedFixtures.CONVERSATION))
        assertEquals("Science + Tech – The Conversation", feed.title)
        assertEquals("https://theconversation.com", feed.siteUrl)
        assertEquals(3, feed.entries.size)
        val first = feed.entries.first()
        assertEquals("tag:theconversation.com,2011:article/296634", first.guid)
        assertEquals(
            "Jud Ready, Principal Research Engineer in Materials Science and Engineering, " +
                "Georgia Institute of Technology",
            first.author,
        )
        assertEquals(1797863540L, first.publishedAtEpochSec)
    }

    @Test
    fun nasa() {
        val feed = assertNotNull(parse(StarterFeedFixtures.NASA))
        assertEquals("NASA", feed.title)
        assertEquals("https://www.nasa.gov", feed.siteUrl)
        assertEquals(3, feed.entries.size)
        assertEquals("", feed.entries.first().author)
        assertEquals("NASA’s Hubble Telescope Spots Host Star Stripping Planet’s Atmosphere", feed.entries[1].title)
    }

    @Test
    fun rss10() {
        val feed =
            assertNotNull(
                parse(
                    """<?xml version="1.0"?>
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns="http://purl.org/rss/1.0/"
                        xmlns:dc="http://purl.org/dc/elements/1.1/">
                      <channel rdf:about="https://example.org/"><title>Old site</title><link>https://example.org/</link>
                        <items><rdf:Seq><rdf:li rdf:resource="https://example.org/1"/></rdf:Seq></items></channel>
                      <image rdf:about="https://example.org/i.png"><title>Logo</title></image>
                      <item rdf:about="https://example.org/1#about"><title>One</title><link>https://example.org/1</link>
                        <dc:date>2026-12-25T13:00:00Z</dc:date><dc:creator>Ann</dc:creator></item>
                    </rdf:RDF>""",
                ),
            )
        assertEquals("Old site", feed.title)
        assertEquals("https://example.org/", feed.siteUrl)
        assertEquals(
            listOf(FeedEntry("https://example.org/1#about", "One", "https://example.org/1", "Ann", NOON)),
            feed.entries,
        )
    }

    @Test
    fun cdataIsTakenAsWritten_thenItsEntitiesAreDecoded() {
        val entry = item("<title><![CDATA[<i>Why</i> a &lt; b &amp; c ]] d]]></title>$LINK")
        assertEquals("Why a < b & c ]] d", entry.title)
    }

    @Test
    fun entitiesInTitles() {
        fun title(raw: String) = item("<title>$raw</title>$LINK").title
        assertEquals("A — B C é…", title("A &mdash; B&nbsp;C &eacute;&hellip;"))
        assertEquals("It’s “new”", title("It&amp;#8217;s &amp;ldquo;new&amp;rdquo;"))
        assertEquals("It’s 😀", title("It&#146;s &#x1F600;"))
        assertEquals("The <div> element", title("The &lt;div&gt; element"))
        assertEquals("R&D &unknown; & co", title("R&D &unknown; & co"))
        assertEquals("a < b", title("a < b"))
    }

    @Test
    fun atomTitleTypes() {
        fun title(element: String) =
            assertNotNull(parse(atom("""$element<link href="https://example.org/a"/>"""))).entries.single().title
        assertEquals("Use &amp; <b>", title("<title>Use &amp;amp; &lt;b&gt;</title>"))
        assertEquals(
            "Bold & <i>",
            title("""<title type="html">&lt;b&gt;Bold&lt;/b&gt; &amp;amp; &amp;lt;i&amp;gt;</title>"""),
        )
        assertEquals(
            "Deep title",
            title(
                """<title type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml">Deep <em>title</em></div></title>""",
            ),
        )
    }

    @Test
    fun extensionElementsDoNotReplaceTheFeedsOwn() {
        val entry =
            item(
                """<media:title>Picture</media:title><title>Real</title>
                <atom:link href="https://example.org/self" rel="self"/>$LINK
                <media:group><title>Nested</title><link>https://example.org/n</link></media:group>""",
            )
        assertEquals("Real", entry.title)
        assertEquals("https://example.org/a", entry.link)
    }

    @Test
    fun missingGuid() {
        assertNull(item("<title>A</title>$LINK").guid)
        assertNull(item("<title>A</title><guid> </guid>$LINK").guid)
    }

    @Test
    fun guidIsTheLinkOnlyWhenItIsAPermalink() {
        assertEquals("https://example.org/g", item("<title>A</title><guid>https://example.org/g</guid>").link)
        val opaque = """<title>A</title><guid isPermaLink="false">https://example.org/g</guid>"""
        assertEquals(emptyList(), assertNotNull(parse(rss(opaque))).entries)
    }

    @Test
    fun onlyHttpsLinksAndTitledEntriesAreKept() {
        val feed =
            assertNotNull(
                parse(
                    rss(
                        "<title>http</title><link>http://example.org/a</link>",
                        "<title>http</title><link>http://example.org/a</link><guid>https://example.org/a</guid>",
                        "<title>script</title><link>javascript:alert(1)</link>",
                        "<title>no host</title><link>https://</link>",
                        "<title>nothing</title>",
                        "<title> </title>$LINK",
                        LINK,
                        "<title>kept</title><link> HTTPS://example.org/k </link>",
                    ),
                ),
            )
        assertEquals(listOf("kept" to "https://example.org/k"), feed.entries.map { it.title to it.link })
    }

    @Test
    fun relativeLinksResolveAgainstTheFeedAddressAndXmlBase() {
        fun link(href: String) = item("<title>A</title><link>$href</link>").link
        assertEquals("https://example.org/post", link("/post"))
        assertEquals("https://example.org/blog/post", link("post"))
        assertEquals("https://other.example/p", link("//other.example/p"))
        assertEquals("https://example.org/a%20b?x=1&y=2", link("/a b?x=1&amp;y=2"))
        val based =
            assertNotNull(
                parse(
                    """<feed xmlns="http://www.w3.org/2005/Atom" xml:base="https://base.example/n/">
                    <entry xml:base="sub/"><title>A</title><link href="p"/></entry></feed>""",
                ),
            )
        assertEquals("https://base.example/n/sub/p", based.entries.single().link)
    }

    @Test
    fun atomLinkIsTheHtmlAlternate() {
        val entry =
            assertNotNull(
                parse(
                    atom(
                        """<title>A</title><link rel="replies" href="https://example.org/c"/>
                        <link type="application/json" href="https://example.org/j"/>
                        <link rel="alternate" type="text/html" href="https://example.org/h"/>""",
                    ),
                ),
            ).entries.single()
        assertEquals("https://example.org/h", entry.link)
    }

    @Test
    fun prefixedAtomIsRead() {
        val feed =
            assertNotNull(
                parse(
                    """<a:feed xmlns:a="http://www.w3.org/2005/Atom"><a:title>P</a:title><a:entry><a:title>E</a:title>
                    <a:link href="https://example.org/e"/></a:entry></a:feed>""",
                ),
            )
        assertEquals("P" to "E", feed.title to feed.entries.single().title)
    }

    @Test
    fun authors() {
        fun author(element: String) = item("<title>A</title>$LINK$element").author
        assertEquals("Jane Doe", author("<author>jane@example.org (Jane Doe)</author>"))
        assertEquals("", author("<author>jane@example.org</author>"))
        assertEquals("Creator", author("<author>x@example.org (Other)</author><dc:creator>Creator</dc:creator>"))
        val feed =
            assertNotNull(
                parse(
                    atom(
                        """<title>A</title><link href="https://example.org/a"/>""",
                        """<title>B</title><link href="https://example.org/b"/><author><name>Own</name></author>""",
                    ).replace("</feed>", "<author><name>Whole feed</name></author></feed>"),
                ),
            )
        assertEquals(listOf("Whole feed", "Own"), feed.entries.map { it.author })
    }

    @Test
    fun dates() {
        fun date(text: String) = item("<title>A</title>$LINK<pubDate>$text</pubDate>").publishedAtEpochSec
        listOf(
            "Fri, 25 Dec 2026 13:00:00 GMT",
            "Fri, 25 Dec 2026 08:00:00 -0500",
            "Fri, 25 Dec 2026 08:00:00 EST",
            "25 December 2026 14:00 +01:00",
            "Friday, 25-Dec-26 13:00:00 GMT",
            "2026-12-25T13:00:00.250Z",
            "2026-12-25 14:00:00+01",
            "2026-12-25T13:00:00",
        ).forEach { assertEquals(NOON, date(it), it) }
        assertEquals(NOON - 13 * 3600, date("2026-12-25"))
    }

    @Test
    fun badDates_areNull_andTheEntryStays() {
        listOf(
            "",
            "yesterday",
            "Fri, 32 Dec 2026 13:00:00 GMT",
            "Fri, 25 Foo 2026 13:00:00 GMT",
            "2026-02-30T00:00:00Z",
            "2026-12-25T25:00:00Z",
            "2026-12-25T13:00:00+99:00",
            "Fri, 25 Dec 2026 13:00:00 XYZ",
            "1798203600",
        ).forEach { assertNull(item("<title>A</title>$LINK<pubDate>$it</pubDate>").publishedAtEpochSec, it) }
    }

    @Test
    fun updatedStandsInForABadOrMissingPublished() {
        val entry =
            """<title>A</title><link href="https://example.org/a"/><published>soon</published>
            <updated>2026-12-25T13:00:00Z</updated>"""
        assertEquals(NOON, assertNotNull(parse(atom(entry))).entries.single().publishedAtEpochSec)
    }

    @Test
    fun doctypeEntitiesAreNeverExpandedOrLoaded() {
        val feed =
            assertNotNull(
                parse(
                    """<?xml version="1.0"?><!DOCTYPE rss [<!ENTITY a "]> aaaa"><!ENTITY b "&a;&a;">
                    <!ENTITY x SYSTEM "file:///etc/passwd">]>""" + rss("<title>&b; &x;</title>$LINK"),
                ),
            )
        assertEquals("&b; &x;", feed.entries.single().title)
    }

    @Test
    fun nonFeeds_areNull() {
        listOf(
            "",
            "plain text",
            """{"version":"https://jsonfeed.org/version/1.1"}""",
            """<!DOCTYPE html><html><head><title>Blog</title></head><body><p>Hi<br></body></html>""",
            """<?xml version="1.0"?><urlset><url/></urlset>""",
            """<feed xmlns="urn:something-else"><entry/></feed>""",
            // Cut off before the end.
            StarterFeedFixtures.LWN.substringBefore("</channel>"),
            "<rss><channel>" + "<a>".repeat(100_000),
            "<rss><channel><item><title>A",
            "<rss",
            "<!-- never closed",
        ).forEach { assertNull(parse(it), it.take(60)) }
    }

    @Test
    fun emptyAndSelfClosedFeeds() {
        assertEquals(ParsedFeed("", null, emptyList()), parse("<rss version=\"2.0\"><channel/></rss>"))
        assertEquals(ParsedFeed("", null, emptyList()), parse("<rss/>"))
    }

    @Test
    fun attributesMayHoldAngleBracketsAndTagsMayBeSloppy() {
        val entry = item("""<enclosure alt="a > b" url='x'/><br bad='1' it's/><title>A</title>$LINK</p>""")
        assertEquals("A", entry.title)
    }

    @Test
    fun hugeFieldsAndTagsAreBounded() {
        val long = "a@".repeat(500_000)
        val entry = item("<enclosure $long/><title>$long</title><author>$long</author>$LINK")
        assertEquals(4096, entry.title.length)
        assertEquals("https://example.org/a", entry.link)
        assertEquals("T", parse(rss("<title><![CDATA[${"<i ".repeat(500_000)}]]></title>$LINK"))?.title)
    }

    /** Each of these once kept the parser busy for minutes. */
    @Test
    fun craftedFeedsAreReadInReasonableTime() {
        val author = "@.".repeat(2_000) + " a"
        assertEquals(author, item("<title>A</title>$LINK<author>$author</author>").author)
        val prefixes = (0 until 40_000).joinToString(" ") { "xmlns:a$it='u'" }
        val body = "<b xmlns:c='d'/>".repeat(100_000)
        assertEquals("T", parse("<rss $prefixes><channel>$body<title>T</title></channel></rss>")?.title)
    }

    @Test
    fun encodings() {
        val xml = rss("<title>Café “q” €</title>$LINK")

        fun title(
            bytes: ByteArray,
            contentType: String? = null,
        ) = assertNotNull(XmlFeedParser().parse(bytes, contentType, BASE)).entries.single().title

        fun latin(text: String) =
            ByteArray(text.length) { i ->
                when (val c = text[i]) {
                    '“' -> 0x93.toByte()
                    '”' -> 0x94.toByte()
                    '€' -> 0x80.toByte()
                    else -> c.code.toByte()
                }
            }

        fun utf16(bigEndian: Boolean): ByteArray {
            val text = "\uFEFF$xml"
            return ByteArray(text.length * 2) { i ->
                val high = (i % 2 == 0) == bigEndian
                (text[i / 2].code shr if (high) 8 else 0).toByte()
            }
        }

        val expected = "Café “q” €"
        assertEquals(expected, title(xml.encodeToByteArray()))
        assertEquals(expected, title("\uFEFF$xml".encodeToByteArray(), "text/xml; charset=iso-8859-1"))
        assertEquals(expected, title(latin("""<?xml version="1.0" encoding="ISO-8859-1"?>$xml""")))
        assertEquals(expected, title(latin(xml), "application/rss+xml; charset=\"windows-1252\""))
        assertEquals(expected, title(utf16(bigEndian = true)))
        assertEquals(expected, title(utf16(bigEndian = false)))
    }
}
