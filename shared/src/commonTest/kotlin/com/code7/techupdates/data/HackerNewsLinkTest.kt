package com.code7.techupdates.data

import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.reader.ReaderUiState
import com.code7.techupdates.ui.reader.hnLink
import kotlin.test.Test
import kotlin.test.assertEquals

class HackerNewsLinkTest {
    @Test
    fun onlyHackerNewsStoriesHaveAHackerNewsLink() {
        val feedId = "f:lwn:0123456789abcdef"

        assertEquals("https://news.ycombinator.com/item?id=42", hnLink("42"))
        assertEquals("", hnLink(feedId))
        assertEquals("", CommentsUiState(feedId).hnUrl)
        assertEquals("", ReaderUiState(feedId).browserUrl)
    }
}
