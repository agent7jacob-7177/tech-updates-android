package com.code7.techupdates.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.SiteCheck
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.domain.SourceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private object Timing {
    const val MILLIS_PER_SECOND = 1000L
    const val STOP_TIMEOUT_MS = 5_000L
}

/** The open dialog: which added site, and whether it asks to rename or to remove it. */
private data class Dialog(
    val sourceId: String,
    val remove: Boolean,
)

/**
 * Sources: switching sites on and off, adding suggested ones, renaming, removing and checking followed ones, and
 * showing hidden ones again. [onAdded] runs after a suggested site was added. Without [siteCheck] there is no
 * "Check again".
 */
class SourcesViewModel(
    private val settings: SourceSettings,
    private val hiddenSites: HiddenSites,
    private val siteCheck: SiteCheck? = null,
    private val onAdded: () -> Unit = {},
    private val nowEpochSec: () -> Long = { currentTimeMillis() / Timing.MILLIS_PER_SECOND },
) : ViewModel() {
    private val dialog = MutableStateFlow<Dialog?>(null)
    private val checks = MutableStateFlow(emptyMap<String, RowCheck>())
    val canCheck: Boolean get() = siteCheck != null

    private val sites =
        combine(
            settings.followed,
            settings.suggested,
            settings.statuses,
            checks,
        ) { followed, suggested, statuses, now ->
            followed.map { SourceItem(it, statuses[it.id], now[it.id]) } to suggested
        }

    val uiState: StateFlow<SourcesUiState> =
        combine(sites, hiddenSites.hidden, dialog) { (items, suggested), hidden, open ->
            val target = items.firstOrNull { it.source.id == open?.sourceId }
            SourcesUiState(
                isLoading = false,
                items = items,
                suggested = suggested,
                hidden = hidden,
                renaming = target?.takeIf { open?.remove == false && it.source.kind == SourceKind.CUSTOM },
                removing = target.takeIf { open?.remove == true },
                nowEpochSec = nowEpochSec(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(Timing.STOP_TIMEOUT_MS), SourcesUiState())

    fun setEnabled(
        sourceId: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch { settings.setEnabled(sourceId, enabled) }
    }

    /** "Add" on a suggested site. */
    fun add(sourceId: String) {
        viewModelScope.launch {
            settings.restore(sourceId)
            onAdded()
        }
    }

    /** "Check again" in a site's menu; the answer is stored by the check. */
    fun checkAgain(sourceId: String) {
        val check = siteCheck ?: return
        if (checks.value[sourceId] == RowCheck.CHECKING) return
        checks.update { it + (sourceId to RowCheck.CHECKING) }
        viewModelScope.launch {
            when (check.recheck(sourceId)) {
                SiteCheckResult.READABLE -> checks.update { it + (sourceId to RowCheck.READABLE) }
                SiteCheckResult.UNKNOWN -> checks.update { it + (sourceId to RowCheck.UNKNOWN) }
                SiteCheckResult.REFUSED -> checks.update { it - sourceId }
            }
        }
    }

    fun requestRename(sourceId: String) {
        dialog.value = Dialog(sourceId, remove = false)
    }

    /** Saves the name in the open "Rename" dialog; a blank one changes nothing. */
    fun rename(name: String) {
        val open = dialog.value ?: return
        dialog.value = null
        viewModelScope.launch { settings.rename(open.sourceId, name) }
    }

    fun requestRemove(sourceId: String) {
        dialog.value = Dialog(sourceId, remove = true)
    }

    fun confirmRemove() {
        val open = dialog.value?.takeIf { it.remove } ?: return
        dialog.value = null
        viewModelScope.launch { settings.remove(open.sourceId) }
    }

    fun dismissDialog() {
        dialog.value = null
    }

    fun showSite(domain: String) {
        viewModelScope.launch { hiddenSites.show(domain) }
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    SourcesViewModel(
                        settings = container.sourceSettings,
                        hiddenSites = container.hiddenSites,
                        siteCheck = container.siteCheck,
                        onAdded = { container.backgroundScope.launch { container.feedStories.refresh() } },
                    )
                }
            }
    }
}
