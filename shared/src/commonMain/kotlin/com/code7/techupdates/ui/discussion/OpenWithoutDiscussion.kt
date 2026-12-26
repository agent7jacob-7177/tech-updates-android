package com.code7.techupdates.ui.discussion

import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isFeedStory

/**
 * A tap on a story that has no discussion to show, in every layout: a followed site's story opens in the reader
 * ([openReader]) or, when [opensInReader] is false, on its site ([openSite]). [panel] is cleared, so that no other
 * story's discussion stays up. Returns false for a Hacker News story, which the screen handles itself.
 */
internal fun Story.openWithoutDiscussion(
    opensInReader: Boolean,
    panel: DiscussionPanelHandle?,
    record: (Story, Boolean) -> Unit,
    openReader: (String) -> Unit,
    openSite: (String) -> Unit,
): Boolean {
    if (opensInReader && !isFeedStory) return false
    panel?.onClear?.invoke()
    record(this, opensInReader)
    if (opensInReader) openReader(id) else url?.let(openSite)
    return true
}
