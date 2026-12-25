package com.code7.techupdates.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.AddSourceResult
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.SourceDiscovery
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.addressKey
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.websiteAddress
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private object AddTiming {
    const val MILLIS_PER_SECOND = 1000L
    const val STOP_TIMEOUT_MS = 5_000L
}

/** "Add a website": find the feed, show what it holds, add it once the user says so. */
class AddSourceViewModel(
    private val discovery: SourceDiscovery,
    private val settings: SourceSettings,
    private val feedStories: FeedStories,
    /** Outlives the screen: the first fetch of an added site goes on after it has closed. */
    private val background: CoroutineScope,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / AddTiming.MILLIS_PER_SECOND },
) : ViewModel() {
    private val lookup = MutableStateFlow<Lookup>(Lookup.Idle)
    private var search: Job? = null

    val uiState: StateFlow<AddSourceUiState> =
        combine(lookup, settings.sources) { current, sources ->
            val added = sources.count { it.kind == SourceKind.CUSTOM }
            AddSourceUiState(current, added >= SourceSettings.MAX_CUSTOM, nowEpochSec())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(AddTiming.STOP_TIMEOUT_MS), AddSourceUiState())

    fun find(input: String) {
        if (input.isBlank() || lookup.value is Lookup.Adding) return
        search?.cancel()
        lookup.value = Lookup.Searching
        search =
            viewModelScope.launch {
                val sources = settings.sources.first()
                val typed = websiteAddress(input)?.let { sources.matching(it) }
                lookup.value = typed?.let(Lookup::AlreadyThere) ?: answer(discovery.discover(input), sources)
            }
    }

    /** The field was edited: the answer on screen is about another address. */
    fun addressChanged() {
        if (lookup.value is Lookup.Adding || lookup.value == Lookup.Added) return
        search?.cancel()
        lookup.value = Lookup.Idle
    }

    fun add() {
        val found = (lookup.value as? Lookup.Answer)?.discovery as? Discovery.Found ?: return
        lookup.value = Lookup.Adding(found)
        viewModelScope.launch {
            when (settings.add(found.source)) {
                AddSourceResult.ADDED -> {
                    background.launch { feedStories.refresh() }
                    lookup.value = Lookup.Added
                }

                AddSourceResult.ALREADY_ADDED -> {
                    val there = settings.sources.first().matching(found.source.feedUrl)
                    lookup.value = Lookup.AlreadyThere(there ?: found.source)
                }

                // The state says so.
                AddSourceResult.LIMIT_REACHED -> {
                    lookup.value = Lookup.Idle
                }
            }
        }
    }

    private fun answer(
        result: Discovery,
        sources: List<Source>,
    ): Lookup {
        val found = (result as? Discovery.Found)?.source
        val there = found?.let { sources.matching(it.feedUrl) ?: sources.matching(it.siteUrl) }
        return there?.let(Lookup::AlreadyThere) ?: Lookup.Answer(result)
    }

    /** The source whose site or feed is at [url]. */
    private fun List<Source>.matching(url: String): Source? {
        val key = addressKey(url)
        return firstOrNull { addressKey(it.feedUrl) == key || addressKey(it.siteUrl) == key }
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    AddSourceViewModel(
                        container.sourceDiscovery,
                        container.sourceSettings,
                        container.feedStories,
                        container.backgroundScope,
                    )
                }
            }
    }
}
