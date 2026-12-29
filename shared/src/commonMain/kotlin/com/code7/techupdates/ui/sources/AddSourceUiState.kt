package com.code7.techupdates.ui.sources

import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.domain.Source

/** What became of the address in the field. */
sealed interface Lookup {
    data object Idle : Lookup

    data object Searching : Lookup

    /** The answer of the search: the preview, or why there is none. */
    data class Answer(
        val discovery: Discovery,
    ) : Lookup

    data class AlreadyThere(
        val source: Source,
    ) : Lookup

    /** The site is being added. */
    data class Adding(
        val found: Discovery.Found,
    ) : Lookup

    /** Added: the screen closes. */
    data object Added : Lookup
}

/** Whether the found site's stories load in the app; shown under the preview. */
sealed interface CheckState {
    data object Running : CheckState

    data class Done(
        val result: SiteCheckResult,
    ) : CheckState
}

data class AddSourceUiState(
    val lookup: Lookup = Lookup.Idle,
    /** No further website can be added. */
    val atLimit: Boolean = false,
    /** The clock of the preview's ages. */
    val nowEpochSec: Long = 0,
    /** Null while there is no found site, and for one that is not checked (The Verge, The Conversation). */
    val check: CheckState? = null,
)

/** UI callbacks, defaulted for previews. */
data class AddSourceActions(
    val onBack: () -> Unit = {},
    val onFind: (String) -> Unit = {},
    val onAddressChanged: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onRetry: (String) -> Unit = {},
)
