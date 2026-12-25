package com.code7.techupdates.ui.sources

import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source

/** One source with how its last refreshes went; [status] is null if it was never fetched. */
data class SourceItem(
    val source: Source,
    val status: SourceStatus? = null,
)

/** The Sources screen. [isLoading] is true until the stored sources have been read. */
data class SourcesUiState(
    val isLoading: Boolean = true,
    /** Hacker News, then the starter set, then the added sites, as [com.code7.techupdates.data.SourceSettings]. */
    val items: List<SourceItem> = emptyList(),
    /** Domains hidden from the Hacker News lists, newest first. */
    val hidden: List<String> = emptyList(),
    /** The added site whose "Rename" dialog is open. */
    val renaming: SourceItem? = null,
    /** The added site whose "Remove" dialog is open. */
    val removing: SourceItem? = null,
    /** The clock of the "last worked" ages. */
    val nowEpochSec: Long = 0,
)

/** UI callbacks, defaulted for previews. [onAddWebsite] is null while there is no "Add a website" screen. */
data class SourcesActions(
    val onBack: () -> Unit = {},
    val onToggle: (String, Boolean) -> Unit = { _, _ -> },
    val onAddWebsite: (() -> Unit)? = null,
    val onRequestRename: (String) -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onRequestRemove: (String) -> Unit = {},
    val onConfirmRemove: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onShowSite: (String) -> Unit = {},
)
