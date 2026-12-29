package com.code7.techupdates.ui.reader

import androidx.compose.runtime.staticCompositionLocalOf
import com.mikepenz.markdown.model.State

/**
 * Articles that were parsed in this reader, so that a page that is swiped back to has its text at once instead of a
 * moment later. Keeps the last few.
 */
internal class ParsedArticles {
    private val states = LinkedHashMap<String, State.Success>()

    operator fun get(markdown: String): State.Success? = states[markdown]

    fun add(
        markdown: String,
        parsed: State.Success,
    ) {
        states.remove(markdown)
        states[markdown] = parsed
        if (states.size > MAX_ARTICLES) states.remove(states.keys.first())
    }

    private companion object {
        const val MAX_ARTICLES = 6
    }
}

/** Set around the pages of a reader; null where there is only one. */
internal val LocalParsedArticles = staticCompositionLocalOf<ParsedArticles?> { null }
