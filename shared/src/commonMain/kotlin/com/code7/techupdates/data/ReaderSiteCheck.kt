package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.storiesOpenInReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [SiteCheck] over the reader service: [page] is its whole answer for an address ([ReaderException] on failure),
 * [storedUrls] a source's stored story addresses, newest first.
 */
class ReaderSiteCheck(
    private val page: suspend (url: String) -> String,
    private val settings: SourceSettings,
    private val storedUrls: suspend (sourceId: String) -> List<String>,
    private val nowMillis: () -> Long = ::currentTimeMillis,
) : SiteCheck {
    /** After a 429 the service is not asked before this time. */
    private var waitUntilMillis = 0L

    override suspend fun check(storyUrls: List<String>): SiteCheckResult {
        val urls = storyUrls.filterNot(::isTheVerge).distinct().take(STORIES)
        if (urls.isEmpty() || nowMillis() < waitUntilMillis) return SiteCheckResult.UNKNOWN
        return withTimeoutOrNull(TIMEOUT_MILLIS) { ask(urls) } ?: SiteCheckResult.UNKNOWN
    }

    override suspend fun recheck(sourceId: String): SiteCheckResult {
        val source = settings.sources.first().firstOrNull { it.id == sourceId }
        // What was stored must not stop the question; only the rule for The Verge does.
        val asks = source != null && source.id != Source.HN_ID && source.copy(readsInApp = null).storiesOpenInReader
        val result = if (asks) check(storedUrls(sourceId)) else SiteCheckResult.UNKNOWN
        if (result != SiteCheckResult.UNKNOWN) {
            settings.setReadsInApp(sourceId, result == SiteCheckResult.READABLE)
        }
        return result
    }

    /** Both at once; the first article ends it. Refused only when every story asked for was. */
    private suspend fun ask(urls: List<String>): SiteCheckResult {
        val answers = mutableListOf<PageAnswer>()
        val article =
            channelFlow { urls.forEach { launch { send(answer(it)) } } }
                .onEach { answers += it }
                .firstOrNull { it == PageAnswer.TEXT }
        return when {
            article != null -> SiteCheckResult.READABLE
            answers.all { it == PageAnswer.NO_TEXT } -> SiteCheckResult.REFUSED
            else -> SiteCheckResult.UNKNOWN
        }
    }

    private suspend fun answer(url: String): PageAnswer =
        try {
            ReaderPage.read(page(url))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ReaderException) {
            failed(e)
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            PageAnswer.NO_ANSWER
        }

    private fun failed(e: ReaderException): PageAnswer {
        if (e.failure == ReaderFailure.RATE_LIMITED) {
            val wait = (e.retryAfterMillis ?: DEFAULT_WAIT_MILLIS).coerceAtMost(MAX_WAIT_MILLIS)
            waitUntilMillis = nowMillis() + wait
        }
        // The service answers 403 for a site it may not fetch ("domain blocked"), 451 for a legal block.
        val refused = e.failure == ReaderFailure.BLOCKED || e.status == HTTP_FORBIDDEN
        return if (refused) PageAnswer.NO_TEXT else PageAnswer.NO_ANSWER
    }

    private fun isTheVerge(url: String): Boolean {
        val domain = domainOf(url)
        return domain == "theverge.com" || domain.endsWith(".theverge.com")
    }

    companion object {
        const val STORIES = 2
        const val TIMEOUT_MILLIS = 20_000L
        private const val HTTP_FORBIDDEN = 403
        private const val DEFAULT_WAIT_MILLIS = 60_000L
        private const val MAX_WAIT_MILLIS = 60 * 60_000L
    }
}
