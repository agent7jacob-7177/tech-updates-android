package com.code7.techupdates.uitest

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.CommentReport
import com.code7.techupdates.domain.CommentThread
import com.code7.techupdates.domain.ReportDraft
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.comments.CommentItem
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsContent
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsScreen
import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.settings.SettingsActions
import com.code7.techupdates.ui.settings.SettingsScreen
import com.code7.techupdates.ui.settings.SettingsUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Comment moderation (task 1116): the comment menu, the report dialog, hidden / blocked rows, blocked users. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModerationScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun path(
        name: String,
        theme: ThemeMode,
    ) = "src/test/screenshots/${name}_${theme.id}.png"

    private fun capture(
        name: String,
        theme: ThemeMode,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        compose.setContent { Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false, content = content) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(filePath = path(name, theme), roborazziOptions = OPTIONS)
    }

    /** Popups and dialogs live in their own windows, so these capture the whole screen. */
    private fun captureScreen(
        name: String,
        theme: ThemeMode,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        compose.setContent { Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false, content = content) }
        compose.waitForIdle()
        captureScreenRoboImage(filePath = path(name, theme), roborazziOptions = OPTIONS)
    }

    private fun menu(theme: ThemeMode) =
        captureScreen("comments_menu", theme) {
            Surface(Modifier.fillMaxSize()) {
                Column {
                    CommentsPreviewData.rows.take(2).forEachIndexed { index, node ->
                        CommentItem(
                            node = node,
                            collapsed = false,
                            nowEpochSec = CommentsPreviewData.NOW,
                            onToggle = {},
                            storyAuthor = CommentsPreviewData.story.author,
                            initialMenuOpen = index == 0,
                        )
                    }
                }
            }
        }

    private fun reportDialog(theme: ThemeMode) {
        val draft =
            ReportDraft(
                storyId = CommentsPreviewData.story.id,
                commentId = 1,
                author = "barbaudue710",
                excerpt = CommentReport.excerptOf("WebRTC is <i>wild</i>."),
            )
        captureScreen("comments_report_dialog", theme) {
            CommentsScreen(CommentsPreviewData.ready.copy(reporting = draft), CommentsActions())
        }
    }

    /** Comment 1 hidden (its replies stay), comment 6 by a blocked author, comment 5 unaffected. */
    private fun placeholders(theme: ThemeMode) {
        val thread = CommentThread.of(CommentsPreviewData.comments, hidden = setOf(1L), blocked = setOf("scanr"))
        val content = CommentsContent.Ready(thread.visible(emptySet()), emptySet(), thread.total)
        val state = CommentsPreviewData.ready.copy(content = content)
        capture("comments_hidden_blocked", theme) { CommentsScreen(state, CommentsActions()) }
    }

    private fun blockedUsers(theme: ThemeMode) =
        captureScreen("settings_blocked_users", theme) {
            SettingsScreen(
                SettingsUiState(
                    isLoading = false,
                    themeMode = theme,
                    versionLabel = "v0.1.0 (1)",
                    blockedAuthors = listOf("alice", "barbaudue710", "scanr"),
                    showingBlocked = true,
                ),
                SettingsActions(),
            )
        }

    @Test fun menu_light() = menu(ThemeMode.LIGHT)

    @Test fun menu_dark() = menu(ThemeMode.DARK)

    @Test fun reportDialog_light() = reportDialog(ThemeMode.LIGHT)

    @Test fun reportDialog_dark() = reportDialog(ThemeMode.DARK)

    @Test fun placeholders_light() = placeholders(ThemeMode.LIGHT)

    @Test fun placeholders_dark() = placeholders(ThemeMode.DARK)

    @Test fun blockedUsers_light() = blockedUsers(ThemeMode.LIGHT)

    @Test fun blockedUsers_dark() = blockedUsers(ThemeMode.DARK)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
