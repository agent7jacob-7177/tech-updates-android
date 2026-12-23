package com.code7.techupdates.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.discussion.LocalPickedStory
import com.code7.techupdates.ui.discussion.PickedStory
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.FakeHeroImages
import com.code7.techupdates.uitest.HeroPictures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The list beside the discussion panel is as narrow as 360 dp. A ranked Comfortable row with a picture, a long title
 * and a long author must keep its parts apart there, picked or not.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRowNarrowListTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val heroes = FakeHeroImages(found = HeroPictures.URL)
    private val card =
        PreviewData.cards[0].let {
            it.copy(
                isSaved = false,
                story =
                    it.story.copy(
                        title = "A headline that is far too long to fit on just one line of a story row",
                        author = "a_user_with_a_very_long_name_indeed",
                        points = 1_592,
                        numComments = 1_204,
                    ),
            )
        }

    private fun show(
        widthDp: Int,
        picked: Boolean,
    ) {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(
                    LocalHeroImages provides HeroImages(heroes, allowed = true),
                    LocalPickedStory provides PickedStory(card.story.id.takeIf { picked }),
                ) {
                    Box(Modifier.width(widthDp.dp)) {
                        StoryRow(card, PreviewData.NOW, {}, {}, {}, rank = 10, testId = "row")
                    }
                }
            }
        }
        compose.awaitCondition {
            compose.onAllNodesWithTag("row-image", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    private fun overlaps(
        a: DpRect,
        b: DpRect,
    ) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun checkApart(
        widthDp: Int,
        picked: Boolean,
    ) {
        show(widthDp, picked)
        val picture = bounds("row-image")
        val title = compose.onNodeWithText(card.story.title, useUnmergedTree = true).getBoundsInRoot()
        val comments = bounds("row-comments")
        val bookmark = bounds("row-save")
        val points = compose.onNodeWithText("1592", substring = true, useUnmergedTree = true).getBoundsInRoot()
        val row = bounds("row")
        assertTrue("picture inside the row at $widthDp: $picture", picture.right <= row.right && picture.left >= 0.dp)
        assertTrue("title clear of the picture", !overlaps(title, picture))
        assertTrue("points clear of the comments", points.right <= comments.left)
        assertTrue("comments clear of the bookmark", comments.right <= bookmark.left)
        assertTrue("bookmark inside the row", bookmark.right <= row.right)
        assertTrue("meta line below the picture's text", comments.top >= title.top)
        // The author is the flexible part and ends at the bookmark at the latest.
        assertTrue("row keeps its width", row.width <= widthDp.dp)
    }

    @Test fun at360_apartAndInside() = checkApart(360, picked = false)

    @Test fun at360_picked_apartAndInside() = checkApart(360, picked = true)

    @Test fun at420_apartAndInside() = checkApart(420, picked = false)

    @Test fun at493_picked_apartAndInside() = checkApart(493, picked = true)
}
