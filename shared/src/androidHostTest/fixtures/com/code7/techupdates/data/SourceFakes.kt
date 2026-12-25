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
import kotlinx.coroutines.flow.MutableStateFlow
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

    override suspend fun setEnabled(
        sourceId: String,
        enabled: Boolean,
    ) = sources.update { list -> list.map { if (it.id == sourceId) it.copy(enabled = enabled) else it } }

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

    override suspend fun remove(sourceId: String) = sources.update { list -> list.filterNot { it.isCustom(sourceId) } }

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

class FakeHiddenSites(
    initial: List<String> = emptyList(),
) : HiddenSites {
    override val hidden = MutableStateFlow(initial)

    override suspend fun hide(domain: String) = hidden.update { listOf(domain) + (it - domain) }

    override suspend fun show(domain: String) = hidden.update { it - domain }
}
