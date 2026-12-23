package com.code7.techupdates.ui.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.code7.techupdates.ui.theme.Code7Theme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The search field when the text comes back late from the view model, as it does on a busy phone. */
@RunWith(RobolectricTestRunner::class)
class FeedSearchFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private var text by mutableStateOf("")
    private val reported = mutableListOf<String>()

    private fun show() =
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                FeedTopBar(
                    searching = true,
                    searchText = text,
                    onSearchTextChange = { reported += it },
                    onOpenSearch = {},
                    onCloseSearch = {},
                )
            }
        }

    private fun field() = compose.onNodeWithTag("news-search-field")

    private fun comeBack(value: String) {
        text = value
        compose.waitForIdle()
    }

    @Test
    fun lettersTypedWhileTheTextLags_areKept() {
        show()
        "Ask HN".forEach { field().performTextInput(it.toString()) }
        assertEquals("Ask HN", reported.last())
        // The first letters come back only now.
        comeBack("A")
        comeBack("Ask")
        field().performTextInput("!")
        assertEquals("Ask HN!", reported.last())
        comeBack("Ask HN!")
        field().assertTextEquals("Ask HN!")
    }

    @Test
    fun clear_emptiesTheFieldAtOnce() {
        show()
        field().performTextInput("rust")
        comeBack("rust")
        compose.onNodeWithTag("news-search-clear").performClick()
        assertEquals("", reported.last())
        field().performTextInput("go")
        assertEquals("go", reported.last())
    }

    @Test
    fun aSearchChangedFromOutside_replacesTheText() {
        show()
        field().performTextInput("rust")
        comeBack("rust")
        comeBack("linux")
        field().assertTextEquals("linux")
    }
}
