package com.code7.techupdates.ui.sources

import com.code7.techupdates.data.Discovery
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

data class AddSourceUiState(
    val lookup: Lookup = Lookup.Idle,
    /** No further website can be added. */
    val atLimit: Boolean = false,
    /** The clock of the preview's ages. */
    val nowEpochSec: Long = 0,
)

/** UI callbacks, defaulted for previews. */
data class AddSourceActions(
    val onBack: () -> Unit = {},
    val onFind: (String) -> Unit = {},
    val onAddressChanged: () -> Unit = {},
    val onAdd: () -> Unit = {},
)
