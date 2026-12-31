package com.code7.techupdates.ui.discussion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_title
import com.code7.techupdates.resources.reader_untitled
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsContent
import com.code7.techupdates.ui.comments.CommentsList
import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.comments.MetaLine
import com.code7.techupdates.ui.comments.SourceLine
import com.code7.techupdates.ui.comments.StoryHeaderSkeleton
import com.code7.techupdates.ui.feed.toCard
import org.jetbrains.compose.resources.stringResource

private object SheetHeaderSpec {
    const val TITLE_MAX_LINES = 2

    /** The share of the meta row for the site; the numbers get the rest. */
    const val SOURCE_SHARE = 0.4f
}

/**
 * The sheet: the same thread, actions and view model as the panel, under a header that is compact because the sheet
 * is low: site and numbers on one line, the title on at most two, and the article button, share and close at its
 * right, which together take well under a third of the sheet.
 */
@Composable
internal fun DiscussionSheet(
    state: CommentsUiState,
    actions: CommentsActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(MaterialTheme.colorScheme.background).testTag("discussion-sheet")) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        key(state.storyId) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // The thread draws to the window's edge; its list keeps the gesture bar clear itself.
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                SheetHeader(state, actions, onClose)
                CommentsList(state, actions, showStoryHeader = false)
            }
        }
    }
}

@Composable
private fun SheetHeader(
    state: CommentsUiState,
    actions: CommentsActions,
    onClose: () -> Unit,
) {
    val story = state.story
    Row(
        Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                end = 4.dp,
                top = 8.dp,
                bottom = 8.dp,
            ).testTag("discussion-header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp).padding(end = 16.dp)) {
            if (story == null) {
                if (state.content == CommentsContent.Loading) {
                    StoryHeaderSkeleton()
                } else {
                    Text(
                        stringResource(Res.string.comments_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            } else {
                val card = remember(story, state.topics) { story.toCard(saved = false, topics = state.topics) }
                val age = story.createdAtEpochSec.takeIf { it > 0 }?.let { timeAgo(it, state.nowEpochSec) }
                val title = story.title.ifEmpty { stringResource(Res.string.reader_untitled) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.weight(SheetHeaderSpec.SOURCE_SHARE)) { SourceLine(card) }
                    Box(Modifier.weight(1f - SheetHeaderSpec.SOURCE_SHARE)) { MetaLine(card, age) }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = SheetHeaderSpec.TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp).semantics { heading() }.testTag("discussion-title"),
                )
            }
        }
        OpenArticleButton(actions, story)
        PanelButtons(actions, onClose)
    }
}
