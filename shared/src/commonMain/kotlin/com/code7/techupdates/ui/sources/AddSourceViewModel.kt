package com.code7.techupdates.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.AddSourceResult
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.SiteCheck
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.data.SourceDiscovery
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.addressKey
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.websiteAddress
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.storiesOpenInReader
import com.code7.techupdates.ui.feed.RequestReport
import com.code7.techupdates.ui.feedback.FeedbackEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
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

/**
 * "Add a website": find the feed, show what it holds and whether its stories open in the app, add it once the
 * user says so.
 */
class AddSourceViewModel(
    private val discovery: SourceDiscovery,
    private val settings: SourceSettings,
    private val feedStories: FeedStories,
    private val siteCheck: SiteCheck,
    /** Outlives the screen: the first fetch and the check of an added site go on after it has closed. */
    private val background: CoroutineScope,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / AddTiming.MILLIS_PER_SECOND },
) : ViewModel() {
    private val lookup = MutableStateFlow<Lookup>(Lookup.Idle)
    private var search: Job? = null
    private val check = MutableStateFlow<CheckState?>(null)
    private val report = RequestReport(viewModelScope)

    /** That a "Try again" failed, for the screen to play. */
    val requestFeedback: Flow<FeedbackEvent> = report.feedback

    /** The running or finished check of the site on screen; null once it was handed to the added site. */
    private var checking: Deferred<SiteCheckResult>? = null

    val uiState: StateFlow<AddSourceUiState> =
        combine(lookup, settings.sources, check) { current, sources, checked ->
            val added = sources.count { it.kind == SourceKind.CUSTOM }
            AddSourceUiState(current, added >= SourceSettings.MAX_CUSTOM, nowEpochSec(), checked)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(AddTiming.STOP_TIMEOUT_MS), AddSourceUiState())

    fun find(input: String) {
        if (input.isBlank() || lookup.value is Lookup.Adding) return
        search?.cancel()
        dropCheck()
        lookup.value = Lookup.Searching
        search =
            viewModelScope.launch {
                val followed = settings.followed.first()
                val typed = websiteAddress(input)?.let { followed.matching(it) }
                val answered =
                    typed?.let(Lookup::AlreadyThere)
                        ?: answer(discovery.discover(input), followed, settings.suggested.first())
                // Before the preview shows, so that "Add" always finds the check to hand over.
                ((answered as? Lookup.Answer)?.discovery as? Discovery.Found)?.let(::startCheck)
                lookup.value = answered
            }
    }

    /** "Try again" under an answer without a preview: [find], and report if it fails again. */
    fun retry(input: String) {
        find(input)
        val job = search ?: return
        report.watch(listOf(job)) {
            val discovery = (lookup.value as? Lookup.Answer)?.discovery
            FeedbackEvent.FAILED.takeIf { discovery != null && discovery !is Discovery.Found }
        }
    }

    /** The field was edited: the answer on screen is about another address. */
    fun addressChanged() {
        if (lookup.value is Lookup.Adding || lookup.value == Lookup.Added) return
        search?.cancel()
        dropCheck()
        lookup.value = Lookup.Idle
    }

    fun add() {
        val found = (lookup.value as? Lookup.Answer)?.discovery as? Discovery.Found ?: return
        lookup.value = Lookup.Adding(found)
        viewModelScope.launch {
            when (settings.follow(found.source)) {
                AddSourceResult.ADDED -> {
                    storeCheck(found.source.id)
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

    /** The two newest stories are asked for while the preview is already on screen. */
    private fun startCheck(found: Discovery.Found) {
        // The Verge and The Conversation open on their own site whatever the reader would say.
        if (!found.source.storiesOpenInReader) return
        check.value = CheckState.Running
        val urls = found.latest.mapNotNull { it.url }
        val asked = background.async { siteCheck.check(urls) }
        checking = asked
        viewModelScope.launch {
            val result = asked.await()
            if (checking === asked) check.value = CheckState.Done(result)
        }
    }

    /** Stores the answer for the added site, also when it arrives after the screen has closed. */
    private fun storeCheck(sourceId: String) {
        val asked = checking ?: return
        checking = null
        background.launch {
            when (asked.await()) {
                SiteCheckResult.READABLE -> settings.setReadsInApp(sourceId, true)

                SiteCheckResult.REFUSED -> settings.setReadsInApp(sourceId, false)

                // "Not checked" is what an added site is.
                SiteCheckResult.UNKNOWN -> Unit
            }
        }
    }

    private fun dropCheck() {
        checking?.cancel()
        checking = null
        check.value = null
    }

    override fun onCleared() {
        // Left without adding: nobody waits for the answer. After "Add" there is nothing here to cancel.
        if (lookup.value !is Lookup.Adding) checking?.cancel()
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
                        container.siteCheck,
                        container.backgroundScope,
                    )
                }
            }
    }
}

/** Adds a website, or brings back a suggested source whose address was typed. */
private suspend fun SourceSettings.follow(source: Source): AddSourceResult {
    if (source.kind == SourceKind.CUSTOM) return add(source)
    restore(source.id)
    return AddSourceResult.ADDED
}

private fun answer(
    result: Discovery,
    followed: List<Source>,
    suggested: List<Source>,
): Lookup {
    val found = result as? Discovery.Found ?: return Lookup.Answer(result)
    val there = followed.matching(found.source)
    // A suggested source is offered as itself, with its own name and feed, not added a second time.
    return there?.let(Lookup::AlreadyThere)
        ?: Lookup.Answer(suggested.matching(found.source)?.let { found.copy(source = it) } ?: found)
}

private fun List<Source>.matching(source: Source): Source? = matching(source.feedUrl) ?: matching(source.siteUrl)

/** The source whose site or feed is at [url]. */
private fun List<Source>.matching(url: String): Source? {
    val key = addressKey(url)
    return firstOrNull { addressKey(it.feedUrl) == key || addressKey(it.siteUrl) == key }
}
