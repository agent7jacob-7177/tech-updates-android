package com.code7.techupdates

import com.code7.techupdates.data.remote.StarterFeedFixtures
import com.prof18.rssparser.RssParser
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.fail

// Temporary (task 2484): what RSS-Parser makes of our inputs on Kotlin/Native. Fails to print the report.
class RssParserSpikeTest {
    private fun item(body: String) =
        """<rss version="2.0"><channel><title>T</title><item>$body</item></channel></rss>"""

    @Test
    fun report(): Unit =
        runBlocking {
            val cases =
                listOf(
                    "verge" to StarterFeedFixtures.Verge,
                    "lobsters" to StarterFeedFixtures.Lobsters,
                    "lwn" to StarterFeedFixtures.Lwn,
                    "eff" to StarterFeedFixtures.Eff,
                    "conversation" to StarterFeedFixtures.Conversation,
                    "nasa" to StarterFeedFixtures.Nasa,
                    "rdf" to
                        """<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns="http://purl.org/rss/1.0/" xmlns:dc="http://purl.org/dc/elements/1.1/"><channel rdf:about="https://e.org/"><title>R</title></channel><item rdf:about="https://e.org/about"><title>One</title><link>https://e.org/1</link><dc:date>2026-12-01T10:00:00Z</dc:date><dc:creator>Ann</dc:creator></item></rdf:RDF>""",
                    "namedEntity" to item("<title>A &mdash; B&nbsp;C</title><link>https://e.org/1</link>"),
                    "doubleEncoded" to item("<title>It&amp;#8217;s &lt;div&gt;</title><link>https://e.org/1</link>"),
                    "mediaTitle" to
                        item("<title>Real</title><link>https://e.org/1</link><media:title>Picture</media:title>"),
                    "dtd" to
                        """<!DOCTYPE rss [<!ENTITY x "expanded">]>""" + item("<title>&x;</title><link>https://e.org/1</link>"),
                    "relativeAtom" to
                        """<feed xmlns="http://www.w3.org/2005/Atom"><title>A</title><entry><title>E</title><link rel="replies" href="https://e.org/c"/><link href="/post"/><id>1</id></entry></feed>""",
                    "prefixedAtom" to
                        """<a:feed xmlns:a="http://www.w3.org/2005/Atom"><a:title>A</a:title><a:entry><a:title>E</a:title><a:link href="https://e.org/p"/></a:entry></a:feed>""",
                    "html" to "<!DOCTYPE html><html><head><title>x</title></head><body><p>hi</body></html>",
                )
            val report = StringBuilder()
            for ((name, xml) in cases) {
                    val result =
                        runCatching { RssParser().parse(xml) }.fold(
                            { c ->
                                "title=${c.title} n=${c.items.size} " +
                                    c.items.take(3).joinToString(" ") {
                                        "[t=${it.title} | l=${it.link} | g=${it.guid} | a=${it.author} | d=${it.pubDate}]"
                                    }
                            },
                            { "THREW ${it::class.simpleName}: ${it.message}" },
                        )
                report.appendLine("SPIKE $name: $result")
            }
            println(report)
            fail(report.toString())
        }
}
