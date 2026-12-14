package com.code7.techupdates.ui.comments

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.Discussion
import com.code7.techupdates.domain.Comment
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_block
import com.code7.techupdates.resources.comments_blocked
import com.code7.techupdates.resources.comments_collapse
import com.code7.techupdates.resources.comments_count
import com.code7.techupdates.resources.comments_deleted
import com.code7.techupdates.resources.comments_empty
import com.code7.techupdates.resources.comments_error_title
import com.code7.techupdates.resources.comments_expand
import com.code7.techupdates.resources.comments_hidden
import com.code7.techupdates.resources.comments_hide
import com.code7.techupdates.resources.comments_menu
import com.code7.techupdates.resources.comments_op
import com.code7.techupdates.resources.comments_open_on_hn
import com.code7.techupdates.resources.comments_open_story
import com.code7.techupdates.resources.comments_replies_hidden
import com.code7.techupdates.resources.comments_report
import com.code7.techupdates.resources.comments_report_email
import com.code7.techupdates.resources.comments_report_flag
import com.code7.techupdates.resources.comments_report_title
import com.code7.techupdates.resources.comments_retry
import com.code7.techupdates.resources.comments_share
import com.code7.techupdates.resources.comments_show
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.plural
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommentsScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val source = FakeDiscussions()
    private val moderation = FakeModeration()

    private fun comment(
        id: Long,
        text: String?,
        vararg replies: Comment,
    ) = Comment(id, if (text == null) null else "user$id", text, 500, replies.toList())

    // first -> reply -> nested; a deleted leaf (dropped); a deleted comment kept for its reply.
    private val thread =
        listOf(
            comment(1, "first comment", comment(2, "a reply", comment(3, "nested reply"))),
            comment(4, null),
            comment(5, null, comment(6, "orphaned reply")),
        )

    private fun countLine(total: Int) =
        runBlocking { getPluralString(Res.plurals.comments_count, total, total.toString()) }

    private fun succeed(comments: List<Comment>) {
        source.result = Result.success(Discussion(story("1", "Discussed story"), comments))
    }

    private val openedStories = mutableListOf<String>()

    private fun launch() {
        val viewModel = CommentsViewModel("1", source, moderation, nowMillis = { 2_000_000L })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CommentsRoute(onBack = {}, onOpenStory = { openedStories += it }, viewModel = viewModel)
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun nestedComments_render_andDeepRepliesExpand() {
        succeed(thread)
        launch()
        compose.onNodeWithText("Discussed story").assertIsDisplayed()
        compose.onNodeWithText("first comment").assertIsDisplayed()
        compose.onNodeWithText("a reply").assertIsDisplayed()
        // Replies below the first level start collapsed, as on the web.
        compose.onNodeWithText("nested reply").assertDoesNotExist()

        compose.onNodeWithText("a reply").performClick()
        compose.onNodeWithText("nested reply").assertIsDisplayed()
    }

    @Test
    fun tappingComment_collapsesSubtree_withReplyCount() {
        succeed(thread)
        launch()
        compose.onNodeWithText(plural(Res.plurals.comments_replies_hidden, 2)).assertDoesNotExist()

        compose.onNodeWithText("first comment").performClick()
        compose.onNodeWithText("a reply").assertDoesNotExist()
        compose.onNodeWithText(plural(Res.plurals.comments_replies_hidden, 2)).assertIsDisplayed()
        compose.onNodeWithText("orphaned reply").assertIsDisplayed()

        compose.onNodeWithText("first comment").performClick()
        compose.onNodeWithText("a reply").assertIsDisplayed()
    }

    @Test
    fun deletedComments_areSkippedUnlessTheyHaveReplies() {
        succeed(thread)
        launch()
        compose.onNodeWithText(countLine(4)).assertIsDisplayed()
        // Only comment 5, which has a reply, is shown as a "[deleted]" placeholder; leaf 4 is dropped.
        compose
            .onAllNodes(hasText(string(Res.string.comments_deleted), substring = true))
            .assertCountEquals(1)
        compose.onNodeWithText("orphaned reply").assertIsDisplayed()
    }

    @Test
    fun noComments_showsEmptyText() {
        succeed(listOf(comment(4, null)))
        launch()
        compose.onNodeWithText(string(Res.string.comments_empty)).assertIsDisplayed()
    }

    @Test
    fun error_retryLoadsThread() {
        source.result = Result.failure(IOException("offline"))
        launch()
        compose.onNodeWithText(string(Res.string.comments_error_title)).assertIsDisplayed()

        succeed(thread)
        compose.onNodeWithText(string(Res.string.comments_retry)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("first comment").assertIsDisplayed()
    }

    @Test
    fun opBadge_isShownOnlyOnTheStoryAuthorsComments() {
        // `story()` is by "pg".
        succeed(listOf(Comment(1, "pg", "by the author", 500, emptyList()), comment(2, "by someone else")))
        launch()
        compose.onNodeWithText("by someone else").assertIsDisplayed()
        compose.onAllNodesWithText(string(Res.string.comments_op), useUnmergedTree = true).assertCountEquals(1)
        // The row is clickable (it has a menu), so its text is merged: look at the badge itself.
        val op =
            compose
                .onNodeWithText(
                    string(Res.string.comments_op),
                    useUnmergedTree = true,
                ).fetchSemanticsNode()
                .boundsInRoot
        // The first "pg" is in the story header.
        val author = compose.onAllNodesWithText("pg", useUnmergedTree = true)[1].fetchSemanticsNode()
        assertEquals(author.boundsInRoot.center.y, op.center.y, 2f)
    }

    @Test
    fun foldLabel_followsTheState_andTheRowIsATouchTarget() {
        succeed(thread)
        launch()
        compose
            .onNodeWithText("first comment")
            .assert(hasClickLabel(Res.string.comments_collapse))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithText("first comment").assert(hasClickLabel(Res.string.comments_expand))
    }

    @Test
    fun topBar_sharesTheDiscussion() {
        succeed(thread)
        launch()
        compose
            .onNodeWithContentDescription(string(Res.string.comments_share))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        val chooser = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(
            "Discussed story\nhttps://news.ycombinator.com/item?id=1",
            send?.getStringExtra(Intent.EXTRA_TEXT),
        )
    }

    @Test
    fun header_opensTheStory() {
        succeed(thread)
        launch()
        compose
            .onNodeWithText("Discussed story")
            .assert(hasClickLabel(Res.string.comments_open_story))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(listOf("1"), openedStories)
    }

    @Test
    fun thread_endsWithTheLinkToHackerNews() {
        succeed(thread)
        launch()
        compose.onNodeWithText(string(Res.string.comments_open_on_hn)).performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals("https://news.ycombinator.com/item?id=1", intent.dataString)
    }

    private fun comment1Menu() =
        compose.onAllNodesWithContentDescription(string(Res.string.comments_menu))[0].performClick()

    private fun blockLabel(author: String) = runBlocking { getString(Res.string.comments_block, author) }

    @Test
    fun everyComment_hasAMenuButton_thatIsATouchTarget() {
        succeed(thread)
        launch()
        // Comments 1 and 2 are shown (3 is folded); comments 5 is deleted and 6 is the orphaned reply.
        compose.onAllNodesWithContentDescription(string(Res.string.comments_menu)).assertCountEquals(3)
        compose
            .onAllNodesWithContentDescription(string(Res.string.comments_menu))[0]
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun menu_offersReportHideAndBlockWithTheAuthor() {
        succeed(thread)
        launch()
        comment1Menu()
        compose.onNodeWithText(string(Res.string.comments_report)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.comments_hide)).assertIsDisplayed()
        compose.onNodeWithText(blockLabel("user1")).assertIsDisplayed()
    }

    @Test
    fun longPress_opensTheSameMenu() {
        succeed(thread)
        launch()
        compose.onNodeWithText("first comment").performTouchInput { longClick() }
        compose.onNodeWithText(string(Res.string.comments_hide)).assertIsDisplayed()
    }

    @Test
    fun hide_collapsesTheCommentToAPlaceholder_repliesStay_andShowBringsItBack() {
        succeed(thread)
        launch()
        comment1Menu()
        compose.onNodeWithText(string(Res.string.comments_hide)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("first comment").assertDoesNotExist()
        compose.onNodeWithText(string(Res.string.comments_hidden)).assertIsDisplayed()
        compose.onNodeWithText("a reply").assertIsDisplayed()
        assertEquals(setOf(1L), moderation.hidden.value)

        compose.onNodeWithText(string(Res.string.comments_show)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("first comment").assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.comments_hidden)).assertDoesNotExist()
        assertEquals(emptySet<Long>(), moderation.hidden.value)
    }

    @Test
    fun block_replacesTheAuthorsCommentsWithABlockedRow() {
        succeed(thread)
        launch()
        comment1Menu()
        compose.onNodeWithText(blockLabel("user1")).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("first comment").assertDoesNotExist()
        compose.onNodeWithText(string(Res.string.comments_blocked)).assertIsDisplayed()
        compose.onNodeWithText("a reply").assertIsDisplayed()
        assertEquals(setOf("user1"), moderation.blocked.value)
    }

    @Test
    fun report_asksFirst_thenEmailsSupport_andHidesTheComment() {
        succeed(thread)
        launch()
        comment1Menu()
        compose.onNodeWithText(string(Res.string.comments_report)).performClick()
        compose.onNodeWithText(string(Res.string.comments_report_title)).assertIsDisplayed()
        compose.onNodeWithText("first comment").assertIsDisplayed() // nothing hidden before choosing

        compose.onNodeWithText(string(Res.string.comments_report_email)).performClick()
        compose.waitForIdle()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        val uri = intent.data.toString()
        assertTrue(uri, uri.startsWith("mailto:support@agent7jacob.com?subject=Report%20comment%201&body="))
        assertTrue(uri, "https%3A%2F%2Fnews.ycombinator.com%2Fitem%3Fid%3D1" in uri)
        assertTrue(uri, "first%20comment" in uri)
        compose.onNodeWithText(string(Res.string.comments_report_title)).assertDoesNotExist()
        compose.onNodeWithText(string(Res.string.comments_hidden)).assertIsDisplayed()
        assertEquals(setOf(1L), moderation.hidden.value)
    }

    @Test
    fun report_flagOnHackerNews_opensTheItem_andHidesTheComment() {
        succeed(thread)
        launch()
        comment1Menu()
        compose.onNodeWithText(string(Res.string.comments_report)).performClick()
        compose.onNodeWithText(string(Res.string.comments_report_flag)).performClick()
        compose.waitForIdle()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals("https://news.ycombinator.com/item?id=1", intent.dataString)
        assertEquals(setOf(1L), moderation.hidden.value)
    }

    @Test
    fun deletedComments_haveNoMenu() {
        succeed(listOf(comment(5, null, comment(6, "orphaned reply"))))
        launch()
        compose.onAllNodesWithContentDescription(string(Res.string.comments_menu)).assertCountEquals(1)
    }

    private fun hasClickLabel(label: StringResource) =
        SemanticsMatcher("has click label ${string(label)}") {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == string(label)
        }
}
