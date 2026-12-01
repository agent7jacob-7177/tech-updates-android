package com.code7.techupdates.uitest

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.Comment
import com.code7.techupdates.domain.CommentThread
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsContent
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsScreen
import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The discussion's deep thread, loading, error and empty states (`ScreenshotTest` has the usual thread). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommentsScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(
        name: String,
        theme: ThemeMode,
        state: CommentsUiState,
    ) {
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                CommentsScreen(state, CommentsActions())
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    private fun deep(theme: ThemeMode) {
        val nested =
            (DEEPEST downTo 1).fold(emptyList<Comment>()) { children, level ->
                val text = "Level $level of the thread, with enough text to wrap onto a second line."
                listOf(Comment(level.toLong(), "user$level", text, CommentsPreviewData.NOW - level * 60L, children))
            }
        val last = Comment(0, "last", "A new thread.", CommentsPreviewData.NOW, emptyList())
        val thread = CommentThread.of(nested + last)
        val story = CommentsPreviewData.story.copy(numComments = thread.total)
        val content = CommentsContent.Ready(thread.visible(emptySet()), emptySet(), thread.total)
        capture("comments_deep", theme, CommentsPreviewData.ready.copy(story = story, content = content))
    }

    private fun loading(theme: ThemeMode) = capture("comments_loading", theme, CommentsUiState("1"))

    private fun error(theme: ThemeMode) =
        capture("comments_error", theme, CommentsPreviewData.ready.copy(content = CommentsContent.Error))

    private fun empty(theme: ThemeMode) =
        capture(
            "comments_empty",
            theme,
            CommentsPreviewData.ready.copy(
                story = CommentsPreviewData.story.copy(numComments = 0),
                content = CommentsContent.Empty,
            ),
        )

    @Test fun commentsDeep_light() = deep(ThemeMode.LIGHT)

    @Test fun commentsDeep_dark() = deep(ThemeMode.DARK)

    @Test fun commentsLoading_light() = loading(ThemeMode.LIGHT)

    @Test fun commentsLoading_dark() = loading(ThemeMode.DARK)

    @Test fun commentsError_light() = error(ThemeMode.LIGHT)

    @Test fun commentsError_dark() = error(ThemeMode.DARK)

    @Test fun commentsEmpty_light() = empty(ThemeMode.LIGHT)

    @Test fun commentsEmpty_dark() = empty(ThemeMode.DARK)

    private companion object {
        const val DEEPEST = 8

        /** Up to 0.001% of pixels (about a dozen) may differ, to absorb anti-aliasing differences between CPUs. */
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
