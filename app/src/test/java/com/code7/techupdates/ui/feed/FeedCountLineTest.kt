package com.code7.techupdates.ui.feed

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
class FeedCountLineTest {
    @get:Rule
    val compose = createComposeRule()

    private fun stories(vararg points: Int) =
        FeedContent.Stories(
            cards = points.mapIndexed { i, p -> story("$i", points = p).toCard(saved = false) },
            hiddenCount = 0,
            showFeatured = false,
            canLoadMore = false,
            isAppending = false,
            appendFailed = false,
            offlineSinceEpochSec = null,
            nowEpochSec = 2_000L,
        )

    private fun show(state: FeedUiState) =
        compose.setContent { Code7Theme(dynamicColor = false) { FeedCountLine(state) } }

    private fun assertLine(
        expected: String,
        state: FeedUiState,
    ) {
        show(state)
        compose.onNodeWithText(expected).assertExists()
    }

    private fun assertNoLine(state: FeedUiState) {
        show(state)
        compose.onAllNodes(hasText("result", substring = true)).fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    @Test
    fun top_withSearch() =
        assertLine(
            "2 results · last 7 days · sorted by points",
            FeedUiState(query = "linux", content = stories(20, 10)),
        )

    @Test
    fun top_withTopic_oneResult() =
        assertLine(
            "1 result · last 7 days · sorted by points",
            FeedUiState(topicId = "Security", content = stories(20)),
        )

    @Test
    fun nothingYet_butMorePages_hasNoLine() =
        assertNoLine(FeedUiState(topicId = "own-00000000", content = stories().copy(canLoadMore = true)))

    @Test
    fun week_withSearch() =
        assertLine(
            "2 results · last 7 days · sorted by points",
            FeedUiState(tab = FeedTab.WEEK, query = "linux", content = stories(20, 10)),
        )

    @Test
    fun latest_isNewestFirst_withoutATimeWindow() =
        assertLine(
            "2 results · newest first",
            FeedUiState(tab = FeedTab.LATEST, query = "linux", content = stories(10, 20)),
        )

    @Test
    fun noSearchOrTopic_showsNothing() = assertNoLine(FeedUiState(tab = FeedTab.WEEK, content = stories(20, 10)))

    @Test
    fun loading_showsNothing() = assertNoLine(FeedUiState(query = "linux"))

    @Test
    fun morePages_areCountedAsPlus() =
        assertLine(
            "2+ results · last 7 days · sorted by points",
            FeedUiState(query = "linux", content = stories(20, 10).copy(canLoadMore = true)),
        )

    @Test
    fun appendedPages_outOfOrder_areNotCalledSorted() =
        assertLine(
            "3 results · last 7 days",
            FeedUiState(query = "linux", content = stories(20, 10, 15)),
        )

    @Test
    fun hiddenReadStories_areNotCounted() =
        assertLine(
            "2 unread results · last 7 days · sorted by points",
            FeedUiState(query = "linux", content = stories(20, 10).copy(hiddenCount = 3)),
        )

    @Test
    fun offlineStories_claimNoTimeWindow() =
        assertLine(
            "2 results · sorted by points",
            FeedUiState(query = "linux", content = stories(20, 10).copy(offlineSinceEpochSec = 500L)),
        )

    @Test
    fun number_isEmphasised() {
        show(FeedUiState(query = "linux", content = stories(20, 10)))
        val text =
            compose
                .onNodeWithText("2 results", substring = true)
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .single()
        val span = text.spanStyles.single()
        assertEquals(0 to 1, span.start to span.end)
        assertEquals(FontWeight.Bold, span.item.fontWeight)
    }
}
