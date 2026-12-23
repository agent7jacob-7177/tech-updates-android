package com.code7.techupdates.ui.discussion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_share
import com.code7.techupdates.resources.comments_title
import com.code7.techupdates.resources.ic_chat
import com.code7.techupdates.resources.ic_close
import com.code7.techupdates.resources.ic_open_external
import com.code7.techupdates.resources.ic_share
import com.code7.techupdates.resources.panel_close
import com.code7.techupdates.resources.panel_empty_hint
import com.code7.techupdates.resources.panel_empty_title
import com.code7.techupdates.resources.panel_open_article
import com.code7.techupdates.resources.panel_open_post
import com.code7.techupdates.resources.reader_untitled
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsContent
import com.code7.techupdates.ui.comments.CommentsList
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.comments.CommentsViewModel
import com.code7.techupdates.ui.comments.MetaLine
import com.code7.techupdates.ui.comments.SourceLine
import com.code7.techupdates.ui.comments.StoryHeaderSkeleton
import com.code7.techupdates.ui.comments.rememberCommentsActions
import com.code7.techupdates.ui.feed.toCard
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val TouchTarget = DpSize(width = 48.dp, height = 48.dp)

/**
 * The discussion of [storyId] in the panel beside the list, or the empty panel while it is null. It is
 * [CommentsViewModel] and the thread of the full-screen discussion; the model is kept in [owner]'s store, one per
 * story, so folded threads survive the reader and a change of story never shows the old thread. [onOpenArticle] gets
 * the story to open in the reader; [onClose] empties the panel.
 */
@Composable
fun DiscussionPanelHost(
    storyId: String?,
    owner: ViewModelStoreOwner,
    onClose: () -> Unit,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    layout: PanelLayout = PanelLayout.Side,
) {
    if (storyId == null) {
        DiscussionPanel(null, CommentsActions(), onClose, modifier, layout)
        return
    }
    key(storyId) {
        val model =
            viewModel<CommentsViewModel>(
                owner,
                key = "discussion-$storyId",
                factory = CommentsViewModel.factoryFor(storyId),
            )
        LaunchedEffect(model) { model.refreshIfStale() }
        val state by model.uiState.collectAsStateWithLifecycle()
        val actions = rememberCommentsActions(model, onBack = onClose, onOpenStory = onOpenArticle)
        DiscussionPanel(state, actions, onClose, modifier, layout)
    }
}

/**
 * The panel: a divider at its left edge, then the header (title, site, numbers, the button to the article, share,
 * close) over the thread, or the empty state when [state] is null. [actions] are the discussion's; `onOpenStory`
 * opens the article. As the [PanelLayout.Sheet] at the bottom of a tall window it has a divider at its top edge and
 * a compact header (see [SheetHeader]); there it is never empty.
 */
@Composable
fun DiscussionPanel(
    state: CommentsUiState?,
    actions: CommentsActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    layout: PanelLayout = PanelLayout.Side,
) {
    if (layout == PanelLayout.Sheet) {
        if (state != null) DiscussionSheet(state, actions, onClose, modifier)
        return
    }
    Row(modifier.fillMaxHeight().background(MaterialTheme.colorScheme.background).testTag("discussion-panel")) {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (state == null) {
            EmptyPanel(Modifier.weight(1f))
        } else {
            key(state.storyId) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End),
                        ),
                ) {
                    PanelHeader(state, actions, onClose)
                    CommentsList(state, actions, showStoryHeader = false)
                }
            }
        }
    }
}

@Composable
private fun EmptyPanel(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().testTag("discussion-empty"), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painterResource(Res.drawable.ic_chat),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
            Text(
                stringResource(Res.string.panel_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.panel_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PanelHeader(
    state: CommentsUiState,
    actions: CommentsActions,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)
            .testTag("discussion-header"),
    ) {
        val story = state.story
        if (story == null) {
            UnknownStoryHeader(loading = state.content == CommentsContent.Loading, actions, onClose)
        } else {
            StoryTitleRow(story, state.nowEpochSec, actions, onClose)
        }
        OpenArticleButton(
            actions,
            state.story,
            Modifier.padding(top = 12.dp, end = 12.dp).fillMaxWidth(),
        )
    }
}

/**
 * The button to the article, in the panel's header and the sheet's: "Read article", or "Read post" for a story that
 * has no link (Ask HN, Tell HN), where the post itself is what the reader shows.
 */
@Composable
internal fun OpenArticleButton(
    actions: CommentsActions,
    story: Story?,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = actions.onOpenStory,
        shape = RoundedCornerShape(13.dp),
        modifier = modifier.heightIn(min = 48.dp).testTag("discussion-open-article"),
    ) {
        Icon(
            painterResource(Res.drawable.ic_open_external),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        val label =
            if (story != null &&
                story.url.isNullOrBlank()
            ) {
                Res.string.panel_open_post
            } else {
                Res.string.panel_open_article
            }
        Text(stringResource(label), maxLines = 1)
    }
}

/** While the story itself is not known (not in the feed cache and the thread has not come yet). */
@Composable
private fun UnknownStoryHeader(
    loading: Boolean,
    actions: CommentsActions,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (loading) {
                StoryHeaderSkeleton()
            } else {
                Text(
                    stringResource(Res.string.comments_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        PanelButtons(actions, onClose)
    }
}

@Composable
private fun StoryTitleRow(
    story: Story,
    nowEpochSec: Long,
    actions: CommentsActions,
    onClose: () -> Unit,
) {
    val card = remember(story) { story.toCard(saved = false) }
    val title = story.title.ifEmpty { stringResource(Res.string.reader_untitled) }
    val age = story.createdAtEpochSec.takeIf { it > 0 }?.let { timeAgo(it, nowEpochSec) }
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(top = 12.dp)) {
            SourceLine(card)
            Spacer(Modifier.size(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = PanelTitle.MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }.testTag("discussion-title"),
            )
        }
        PanelButtons(actions, onClose)
    }
    Spacer(Modifier.size(6.dp))
    Box(Modifier.padding(end = 12.dp)) { MetaLine(card, age) }
}

@Composable
internal fun PanelButtons(
    actions: CommentsActions,
    onClose: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row {
        IconButton(onClick = actions.onShare, modifier = Modifier.size(TouchTarget).testTag("discussion-share")) {
            Icon(
                painterResource(Res.drawable.ic_share),
                stringResource(Res.string.comments_share),
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(TouchTarget).testTag("discussion-close")) {
            Icon(
                painterResource(Res.drawable.ic_close),
                stringResource(Res.string.panel_close),
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private object PanelTitle {
    const val MAX_LINES = 3
}

@Preview(name = "Light", showBackground = true, widthDp = 420, heightDp = 700)
@Preview(name = "Dark", showBackground = true, widthDp = 420, heightDp = 700, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun DiscussionPanelPreview() {
    Code7Theme(dynamicColor = false) { DiscussionPanel(CommentsPreviewData.ready, CommentsActions(), {}) }
}

@Preview(name = "Empty light", showBackground = true, widthDp = 420, heightDp = 700)
@Composable
private fun DiscussionPanelEmptyPreview() {
    Code7Theme(dynamicColor = false) { DiscussionPanel(null, CommentsActions(), {}) }
}
