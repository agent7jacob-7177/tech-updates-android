package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val SITE = "c-1"
private const val ONE = "https://example.com/1"
private const val TWO = "https://example.com/2"
private val Article = List(10) { "A made-up paragraph about a wooden bicycle and its maker." }.joinToString("\n\n")

class ReaderSiteCheckTest {
    private val pages = mutableMapOf<String, suspend () -> String>()
    private val asked = mutableListOf<String>()
    private val source =
        Source(SITE, "Example", "https://example.com", "https://example.com/feed", SourceKind.CUSTOM, enabled = true)
    private val settings = FakeSourceSettings(listOf(Source.HackerNews, source))
    private var stored = listOf(ONE, TWO)
    private var now = 0L

    private val check =
        ReaderSiteCheck(
            page = { url ->
                asked += url
                pages.getValue(url)()
            },
            settings = settings,
            storedUrls = { stored },
            nowMillis = { now },
        )

    private fun gives(
        url: String,
        answer: suspend () -> String,
    ) {
        pages[url] = answer
    }

    private fun fails(
        url: String,
        failure: ReaderFailure,
        status: Int? = null,
        retryAfterMillis: Long? = null,
    ) = gives(url) { throw ReaderException(failure, status, retryAfterMillis = retryAfterMillis) }

    private fun refuses(url: String) = fails(url, ReaderFailure.SERVER, status = 403)

    private fun reads() =
        settings.sources.value
            .first { it.id == SITE }
            .readsInApp

    @Test
    fun oneArticleIsEnoughAndOnlyTheTwoNewestAreAsked() =
        runTest {
            gives(ONE) { awaitCancellation() }
            gives(TWO) { Article }
            assertEquals(SiteCheckResult.READABLE, check.check(listOf(ONE, TWO, "https://example.com/3")))
            assertEquals(listOf(ONE, TWO), asked)
            assertEquals(0, currentTime)
        }

    @Test
    fun bothAreAskedAtOnce() =
        runTest {
            listOf(ONE, TWO).forEach {
                gives(it) {
                    delay(15_000)
                    "Nothing."
                }
            }
            assertEquals(SiteCheckResult.REFUSED, check.check(listOf(ONE, TWO)))
            assertEquals(15_000, currentTime)
        }

    @Test
    fun refusedNeedsEveryStoryToBeRefused() =
        runTest {
            refuses(ONE)
            fails(TWO, ReaderFailure.BLOCKED, status = 451)
            assertEquals(SiteCheckResult.REFUSED, check.check(listOf(ONE, TWO)))
            assertEquals(SiteCheckResult.REFUSED, check.check(listOf(ONE)))
            fails(TWO, ReaderFailure.NETWORK)
            assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE, TWO)))
        }

    @Test
    fun noAnswerIsUnknown() =
        runTest {
            listOf(ReaderFailure.NETWORK, ReaderFailure.TIMEOUT, ReaderFailure.SERVER).forEach {
                fails(ONE, it)
                assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE)))
            }
            gives(ONE) { error("anything else") }
            assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE)))
            assertEquals(SiteCheckResult.UNKNOWN, check.check(emptyList()))
        }

    @Test
    fun theWholeCheckEndsAfterTwentySeconds() =
        runTest {
            refuses(ONE)
            gives(TWO) { awaitCancellation() }
            assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE, TWO)))
            assertEquals(20_000, currentTime)
        }

    @Test
    fun after429TheServiceIsLeftAloneForAsLongAsItAsked() =
        runTest {
            fails(ONE, ReaderFailure.RATE_LIMITED, status = 429, retryAfterMillis = 5_000)
            assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE)))
            gives(ONE) { Article }
            now = 4_999
            assertEquals(SiteCheckResult.UNKNOWN, check.check(listOf(ONE)))
            assertEquals(1, asked.size)
            now = 5_000
            assertEquals(SiteCheckResult.READABLE, check.check(listOf(ONE)))
        }

    @Test
    fun checkAgainStoresAnAnswerAndKeepsTheOldOneWithout() =
        runTest {
            refuses(ONE)
            refuses(TWO)
            assertEquals(SiteCheckResult.REFUSED, check.recheck(SITE))
            assertEquals(false, reads())

            fails(ONE, ReaderFailure.NETWORK)
            assertEquals(SiteCheckResult.UNKNOWN, check.recheck(SITE))
            assertEquals(false, reads())

            gives(ONE) { Article }
            assertEquals(SiteCheckResult.READABLE, check.recheck(SITE))
            assertEquals(true, reads())
        }

    @Test
    fun nothingIsAskedForHackerNewsAnUnknownSourceOrAnOwnSiteStory() =
        runTest {
            assertEquals(SiteCheckResult.UNKNOWN, check.recheck(Source.HN_ID))
            assertEquals(SiteCheckResult.UNKNOWN, check.recheck("c-gone"))
            stored = listOf("https://www.theverge.com/a", "https://theconversation.com/a")
            assertEquals(SiteCheckResult.UNKNOWN, check.recheck(SITE))
            assertEquals(emptyList<String>(), asked)
            assertNull(reads())
        }
}
