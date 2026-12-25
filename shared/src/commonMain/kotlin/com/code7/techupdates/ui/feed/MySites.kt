package com.code7.techupdates.ui.feed

import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.opensOnSite
import com.code7.techupdates.domain.showsMySites
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What "My sites" knows: the sources that are on, their stories and how the last refresh went. */
internal data class MySitesState(
    /** The sources that are on; null until they are read. */
    val on: List<Source>? = null,
    /** Null until they are read. */
    val stories: List<Story>? = null,
    val statuses: Map<String, SourceStatus> = emptyMap(),
    /** The picked chip; "" is "All". */
    val picked: String = "",
    /** A pull to refresh is running. */
    val refreshing: Boolean = false,
    /** A refresh has finished, so an empty list is really empty. */
    val refreshed: Boolean = false,
    /** No source that was tried answered. */
    val failed: Boolean = false,
    val refreshedAt: Long? = null,
    val now: Long = 0,
) {
    val shown: Boolean get() = on?.showsMySites() == true

    val chips: List<SourceChipUi> get() = on.orEmpty().map { SourceChipUi(it.id, it.name) }

    /** [picked], or "All" once its source is off. */
    val sourceId: String get() = picked.takeIf { id -> on.orEmpty().any { it.id == id } }.orEmpty()

    /** Also without a refresh that failed now: every source that is on failed the last time it was tried. */
    private val offline: Boolean
        get() = failed || (!on.isNullOrEmpty() && on.all { statuses[it.id]?.failing == true })

    fun content(
        query: String,
        later: Set<String>,
        read: Set<String>,
    ): FeedContent {
        val all = stories
        return when {
            all == null || (all.isEmpty() && !refreshed) -> FeedContent.Loading
            all.isEmpty() && offline -> FeedContent.Error
            else -> list(all, query, later, read)
        }
    }

    private fun list(
        all: List<Story>,
        query: String,
        later: Set<String>,
        read: Set<String>,
    ): FeedContent.Stories {
        val source = sourceId
        val matching =
            all.filter {
                (source.isEmpty() || it.sourceId == source) && it.title.contains(query, ignoreCase = true)
            }
        val visible = matching.filter { it.id !in read }
        val sources = on.orEmpty().associateBy { it.id }
        val savedAt = statuses.values.mapNotNull { it.lastSuccessAtEpochSec }.maxOrNull() ?: refreshedAt
        return FeedContent.Stories(
            cards = visible.map { it.toSiteCard(sources[it.sourceId], it.id in later) },
            hiddenCount = matching.size - visible.size,
            showFeatured = false,
            canLoadMore = false,
            isAppending = false,
            appendFailed = false,
            offlineSinceEpochSec = savedAt.takeIf { offline },
            nowEpochSec = now,
        )
    }

    private fun Story.toSiteCard(
        source: Source?,
        saved: Boolean,
    ): StoryCardUi {
        val card = toCard(saved)
        if (!opensOnSite || source == null) return card
        return card.copy(domain = domainOf(source.siteUrl).ifEmpty { card.domain }, sourceName = source.name)
    }
}

/** The "My sites" part of [FeedViewModel]. Without [feeds] and [settings] the tab never shows. */
internal class MySites(
    private val scope: CoroutineScope,
    private val feeds: FeedStories?,
    private val settings: SourceSettings?,
    private val nowEpochSec: () -> Long,
) {
    private val mutable = MutableStateFlow(MySitesState(on = emptyList<Source>().takeIf { settings == null }))
    private var job: Job? = null

    val state: StateFlow<MySitesState> = mutable.asStateFlow()

    init {
        if (feeds != null && settings != null) {
            scope.launch {
                settings.sources.collect { all -> mutable.update { it.copy(on = all.filter(Source::enabled)) } }
            }
            scope.launch { settings.statuses.collect { map -> mutable.update { it.copy(statuses = map) } } }
            scope.launch {
                feeds.stories.collect { list -> mutable.update { it.copy(stories = list, now = nowEpochSec()) } }
            }
        }
    }

    fun pick(sourceId: String) = mutable.update { it.copy(picked = sourceId) }

    /**
     * Fetches the sources that are due, or all of them with [force] (pull to refresh, Retry). After a failure it
     * is forced too: opening the tab again must not wait half an hour for a connection that is back.
     */
    fun refresh(force: Boolean = false) {
        val source = feeds ?: return
        if (job?.isActive == true && !force) return
        job?.cancel()
        mutable.update {
            // With nothing to show, Retry goes back to the first-load state.
            it.copy(refreshing = force, refreshed = it.refreshed && !(force && it.stories.isNullOrEmpty()))
        }
        job =
            scope.launch {
                val result = source.refresh(force || mutable.value.failed)
                // Read again: the collected list may not have caught up, and an empty state must not flash.
                val stories = source.stories.first()
                val now = nowEpochSec()
                mutable.update {
                    it.copy(
                        stories = stories,
                        refreshing = false,
                        refreshed = true,
                        failed = result.isFailure,
                        refreshedAt = if (result.isSuccess) now else it.refreshedAt,
                        now = now,
                    )
                }
            }
    }
}
