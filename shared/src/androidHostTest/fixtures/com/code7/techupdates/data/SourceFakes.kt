package com.code7.techupdates.data

import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.FeedParser
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators
import com.code7.techupdates.data.remote.ParsedFeed
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** Answers per URL; anything else is HTTP 404. */
class FakeFeedFetcher(
    val responses: MutableMap<String, FeedResponse> = mutableMapOf(),
) : FeedFetcher {
    val requests = mutableListOf<Pair<String, FeedValidators>>()

    override suspend fun fetch(
        url: String,
        validators: FeedValidators,
    ): FeedResponse {
        requests += url to validators
        return responses[url] ?: FeedResponse.Failed(FeedFailure.HTTP_STATUS, 404)
    }
}

/** Parses by the body's text: a body listed in [feeds] is that feed, anything else is not a feed. */
class FakeFeedParser(
    val feeds: MutableMap<String, ParsedFeed> = mutableMapOf(),
) : FeedParser {
    override fun parse(
        body: ByteArray,
        contentType: String?,
        baseUrl: String,
    ): ParsedFeed? = feeds[body.decodeToString()]
}

class FakeSourceSettings(
    initial: List<Source> = listOf(Source.HackerNews) + StarterSources.all,
) : SourceSettings {
    override val sources = MutableStateFlow(initial)
    override val statuses = MutableStateFlow(emptyMap<String, SourceStatus>())

    /** Ids of the bundled sources that are not followed. */
    private val unfollowed =
        MutableStateFlow(initial.filter { it.kind == SourceKind.STARTER && !it.enabled }.map { it.id }.toSet())

    override val followed = combine(sources, unfollowed) { list, out -> list.filterNot { it.id in out } }
    override val suggested = combine(sources, unfollowed) { list, out -> list.filter { it.id in out } }

    override suspend fun setEnabled(
        sourceId: String,
        enabled: Boolean,
    ) {
        if (enabled) unfollowed.update { it - sourceId }
        change(sourceId) { it.copy(enabled = enabled && sourceId !in unfollowed.value) }
    }

    override suspend fun restore(sourceId: String) {
        if (sourceId in unfollowed.value) setEnabled(sourceId, true)
    }

    override suspend fun setReadsInApp(
        sourceId: String,
        readsInApp: Boolean?,
    ) = change(sourceId) { it.copy(readsInApp = readsInApp) }

    private fun change(
        sourceId: String,
        block: (Source) -> Source,
    ) = sources.update { list -> list.map { if (it.id == sourceId) block(it) else it } }

    override suspend fun add(source: Source): AddSourceResult {
        val list = sources.value
        return when {
            list.any { it.id == source.id || it.feedUrl == source.feedUrl } -> AddSourceResult.ALREADY_ADDED
            list.count { it.kind == SourceKind.CUSTOM } >= SourceSettings.MAX_CUSTOM -> AddSourceResult.LIMIT_REACHED
            else -> AddSourceResult.ADDED.also { sources.value = list + source.copy(enabled = true) }
        }
    }

    override suspend fun rename(
        sourceId: String,
        name: String,
    ) = sources.update { list ->
        list.map { if (it.isCustom(sourceId) && name.isNotBlank()) it.copy(name = name) else it }
    }

    override suspend fun remove(sourceId: String) {
        sources.update { list -> list.filterNot { it.isCustom(sourceId) } }
        if (sources.value.any { it.id == sourceId }) {
            unfollowed.update { it + sourceId }
            change(sourceId) { it.copy(enabled = false) }
        }
    }

    private fun Source.isCustom(sourceId: String) = id == sourceId && kind == SourceKind.CUSTOM
}

class FakeFeedStories(
    initial: List<Story> = emptyList(),
) : FeedStories {
    override val stories = MutableStateFlow(initial)
    var refreshResult = Result.success(Unit)

    /** The `force` of every refresh. */
    val refreshes = mutableListOf<Boolean>()

    override suspend fun refresh(force: Boolean): Result<Unit> {
        refreshes += force
        return refreshResult
    }

    override suspend fun story(id: String): Story? = stories.value.firstOrNull { it.id == id && it.sourceId != "hn" }
}

class FakeSourceDiscovery(
    var result: Discovery = Discovery.InvalidAddress,
) : SourceDiscovery {
    val inputs = mutableListOf<String>()

    override suspend fun discover(input: String): Discovery {
        inputs += input
        return result
    }
}

/** Answers every check with [result], once [answer] is completed if there is one. */
class FakeSiteCheck(
    var result: SiteCheckResult = SiteCheckResult.READABLE,
    var answer: CompletableDeferred<Unit>? = null,
) : SiteCheck {
    /** The story addresses of every check. */
    val checks = mutableListOf<List<String>>()
    var cancelled = 0

    override suspend fun check(storyUrls: List<String>): SiteCheckResult {
        checks += storyUrls
        try {
            answer?.await()
        } catch (e: CancellationException) {
            cancelled++
            throw e
        }
        return result
    }

    override suspend fun recheck(sourceId: String): SiteCheckResult = result
}

class FakeHiddenSites(
    initial: List<String> = emptyList(),
) : HiddenSites {
    override val hidden = MutableStateFlow(initial)

    override suspend fun hide(domain: String) = hidden.update { listOf(domain) + (it - domain) }

    override suspend fun show(domain: String) = hidden.update { it - domain }
}
