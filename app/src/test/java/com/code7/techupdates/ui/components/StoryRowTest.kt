package com.code7.techupdates.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.Density
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_comments
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.card_remove_later
import com.code7.techupdates.resources.story_row_open
import com.code7.techupdates.resources.story_row_points
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.LightColors
import com.code7.techupdates.ui.theme.LocalDensityMode
import com.code7.techupdates.ui.theme.hot
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.plural
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRowTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val base = PreviewData.cards[1]
    private val longTitle = "A headline that is far too long to fit on just one line of a phone-sized story row"

    private fun card(
        points: Int = 87,
        title: String = base.story.title,
    ) = base.copy(story = base.story.copy(points = points, title = title))

    private fun show(
        card: StoryCardUi,
        rank: Int? = null,
        density: Density = Density.COMFORTABLE,
    ) = compose.setContent {
        Code7Theme(darkTheme = false) {
            CompositionLocalProvider(LocalDensityMode provides density) {
                StoryRow(
                    card = card,
                    nowEpochSec = PreviewData.NOW,
                    onOpen = { events += "open" },
                    onOpenComments = { events += "comments" },
                    onToggleLater = { events += "later" },
                    rank = rank,
                )
            }
        }
    }

    private fun text(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.runOnUiThread {
            fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        }
        return results.single()
    }

    private fun pointsColor(points: Int): Color {
        show(card(points))
        return text(string(Res.string.story_row_points, "$points"))
            .textLayout()
            .layoutInput.style.color
    }

    @Test
    fun rank_isShownAsTwoDigits() {
        show(base, rank = 7)
        text("07").assertIsDisplayed()
    }

    @Test
    fun rank_isHiddenByDefault() {
        show(base)
        val bare =
            SemanticsMatcher("is only digits") { node ->
                node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.any { it.text.matches(Regex("0\\d")) }
            }
        compose.onNode(bare, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun points_belowTheThreshold_useTheTextColour() = assertEquals(LightColors.onSurface, pointsColor(299))

    @Test
    fun points_atTheThreshold_useTheHotColour() = assertEquals(LightColors.hot, pointsColor(300))

    @Test
    fun comfortable_titleTakesThreeLines() {
        show(card(title = longTitle.repeat(2)))
        assertEquals(3, text(longTitle.repeat(2)).textLayout().lineCount)
    }

    @Test
    fun compact_titleTakesOneLine_andKeepsSourceAndMeta() {
        show(card(title = longTitle), rank = 1, density = Density.COMPACT)
        assertEquals(1, text(longTitle).textLayout().lineCount)
        text(base.domain).assertIsDisplayed()
        text(string(Res.string.story_row_points, "87")).assertIsDisplayed()
    }

    @Test
    fun row_opensTheStory_andDescribesIt() {
        show(base)
        val story = base.story
        val description = "${story.title} · ${base.domain} · 87 points · 1 comments"
        val row = compose.onNode(hasContentDescription(description) and hasClickAction())
        assertEquals(
            string(Res.string.story_row_open),
            row.fetchSemanticsNode().config[SemanticsActions.OnClick].label,
        )
        compose.onNodeWithText(story.title).performClick()
        assertEquals(listOf("open"), events)
    }

    @Test
    fun comments_areAFullTouchTargetInsideTheRow() {
        show(base)
        val comments = compose.onNodeWithContentDescription(plural(Res.plurals.card_comments, 1))
        comments.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val row = compose.onNodeWithText(base.story.title).getBoundsInRoot()
        assertTrue(comments.getBoundsInRoot().bottom <= row.bottom)
        comments.performClick()
        assertEquals(listOf("comments"), events)
    }

    @Test
    fun bookmark_togglesWithoutOpening() {
        show(base)
        compose
            .onNodeWithContentDescription(string(Res.string.card_read_later))
            .assertIsOff()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(listOf("later"), events)
    }

    @Test
    fun savedBookmark_isOn() {
        show(base.copy(isSaved = true))
        compose.onNodeWithContentDescription(string(Res.string.card_remove_later)).assertIsOn()
    }
}
