package com.code7.techupdates.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.domain.SourceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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

/** Sources: switching them on and off, renaming and removing added sites, and showing hidden ones again. */
class SourcesViewModel(
    private val settings: SourceSettings,
    private val hiddenSites: HiddenSites,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / Timing.MILLIS_PER_SECOND },
) : ViewModel() {
    private val dialog = MutableStateFlow<Dialog?>(null)

    val uiState: StateFlow<SourcesUiState> =
        combine(settings.sources, settings.statuses, hiddenSites.hidden, dialog) { sources, statuses, hidden, open ->
            val items = sources.map { SourceItem(it, statuses[it.id]) }
            val target = items.firstOrNull { it.source.id == open?.sourceId && it.source.kind == SourceKind.CUSTOM }
            SourcesUiState(
                isLoading = false,
                items = items,
                hidden = hidden,
                renaming = target.takeIf { open?.remove == false },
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
                    SourcesViewModel(container.sourceSettings, container.hiddenSites)
                }
            }
    }
}
