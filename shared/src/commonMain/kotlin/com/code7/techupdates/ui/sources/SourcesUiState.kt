package com.code7.techupdates.ui.sources

import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source

/** What "Check again" is doing or said. A refusal needs none: the source itself then opens on its site. */
enum class RowCheck { CHECKING, READABLE, UNKNOWN }

/** One followed source with how its last refreshes went; [status] is null if it was never fetched. */
data class SourceItem(
    val source: Source,
    val status: SourceStatus? = null,
    val check: RowCheck? = null,
)

/** The Sources screen. [isLoading] is true until the stored sources have been read. */
data class SourcesUiState(
    val isLoading: Boolean = true,
    /** "Your sites": the followed ones, in the order of [com.code7.techupdates.data.SourceSettings.followed]. */
    val items: List<SourceItem> = emptyList(),
    /** "Suggested sites": the bundled ones that are not followed. */
    val suggested: List<Source> = emptyList(),
    /** Domains hidden from the Hacker News lists, newest first. */
    val hidden: List<String> = emptyList(),
    /** The added site whose "Rename" dialog is open. */
    val renaming: SourceItem? = null,
    /** The site whose "Remove" dialog is open. */
    val removing: SourceItem? = null,
    /** The clock of the "last worked" ages. */
    val nowEpochSec: Long = 0,
)

/**
 * UI callbacks, defaulted for previews. [onAddWebsite] is null while there is no "Add a website" screen, and
 * [onCheckAgain] while there is no site check; their button and menu item are then not shown.
 */
data class SourcesActions(
    val onBack: () -> Unit = {},
    val onToggle: (String, Boolean) -> Unit = { _, _ -> },
    val onAddWebsite: (() -> Unit)? = null,
    val onAdd: (String) -> Unit = {},
    val onCheckAgain: ((String) -> Unit)? = null,
    val onRequestRename: (String) -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onRequestRemove: (String) -> Unit = {},
    val onConfirmRemove: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onShowSite: (String) -> Unit = {},
)
