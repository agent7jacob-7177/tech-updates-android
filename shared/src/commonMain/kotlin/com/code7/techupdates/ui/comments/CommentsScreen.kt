package com.code7.techupdates.ui.comments

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.safeUrl
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_count
import com.code7.techupdates.resources.comments_share
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.rememberCustomTabsUriHandler
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CommentsRoute(
    onBack: () -> Unit,
    onOpenStory: (String) -> Unit,
    viewModel: CommentsViewModel = viewModel(factory = CommentsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = rememberCommentsActions(viewModel, onBack, onOpenStory)
    CommentsScreen(state, actions)
}

/**
 * The actions of [viewModel]'s discussion; the full screen and the panel of wide windows share them. [onOpenStory]
 * gets the id of the story whose header or article button was tapped.
 */
@Composable
internal fun rememberCommentsActions(
    viewModel: CommentsViewModel,
    onBack: () -> Unit,
    onOpenStory: (String) -> Unit,
): CommentsActions {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val platform = rememberPlatformActions()
    val shareChooser = stringResource(Res.string.comments_share)
    val current by rememberUpdatedState(state)
    val back by rememberUpdatedState(onBack)
    val openStory by rememberUpdatedState(onOpenStory)
    return remember(viewModel) {
        CommentsActions(
            onBack = { back() },
            onShare = {
                val title = current.story?.title.orEmpty()
                platform.shareText(
                    subject = title,
                    text = listOf(title, current.hnUrl).filter { it.isNotEmpty() }.joinToString("\n"),
                    chooserTitle = shareChooser,
                )
            },
            onOpenStory = { openStory(current.storyId) },
            onOpenOnHn = { platform.openInBrowser(current.hnUrl) },
            onRetry = viewModel::retry,
            onToggle = viewModel::toggle,
            onReport = viewModel::report,
            onHide = viewModel::hide,
            onBlock = viewModel::block,
            onShowHidden = viewModel::show,
            onDismissReport = viewModel::dismissReport,
            onEmailReport = { draft ->
                platform.openMail(draft.mailto)
                viewModel.finishReport()
            },
            onFlagReport = { draft ->
                platform.openInBrowser(draft.hnUrl)
                viewModel.finishReport()
            },
        )
    }
}

/** Story header plus the flattened thread in one lazy list, so big threads stay smooth. */
@Composable
fun CommentsScreen(
    state: CommentsUiState,
    actions: CommentsActions,
) {
    Scaffold(
        topBar = { CommentsTopBar(actions) },
    ) { padding ->
        AdaptiveContainer(Modifier.fillMaxSize().padding(padding)) { sideMargin ->
            CommentsList(state, actions, showStoryHeader = true, sideMargin = sideMargin)
        }
    }
}

/**
 * The thread of [state], with the story header above it when [showStoryHeader], in one lazy list, plus the report
 * dialog. The screen and the panel of wide windows (which has its own header) both show it.
 */
@Composable
internal fun CommentsList(
    state: CommentsUiState,
    actions: CommentsActions,
    showStoryHeader: Boolean,
    modifier: Modifier = Modifier,
    sideMargin: Dp = 0.dp,
) {
    val ready = state.content as? CommentsContent.Ready
    // Only the comments of the first load rise into place: unfolded replies should appear at once.
    val rising = remember(ready != null) { ready?.rows.orEmpty().mapTo(HashSet()) { it.id } }
    CompositionLocalProvider(LocalUriHandler provides rememberCustomTabsUriHandler()) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = sideMargin,
                    end = sideMargin,
                    bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
        ) {
            if (showStoryHeader) headerItem(state, actions)
            threadItems(state, actions, rising)
        }
    }
    state.reporting?.let { ReportDialog(it, actions.onEmailReport, actions.onFlagReport, actions.onDismissReport) }
}

private fun LazyListScope.headerItem(
    state: CommentsUiState,
    actions: CommentsActions,
) {
    val story = state.story
    if (story != null) {
        item(key = "header") { StoryHeader(story, state.nowEpochSec, actions.onOpenStory, state.topics) }
    } else if (state.content == CommentsContent.Loading) {
        item(key = "header") { StoryHeaderSkeleton() }
    }
}

private fun LazyListScope.threadItems(
    state: CommentsUiState,
    actions: CommentsActions,
    rising: Set<Long>,
) {
    when (val content = state.content) {
        CommentsContent.Loading -> {
            item(key = "loading") { Column { CommentsSkeleton() } }
        }

        CommentsContent.Empty -> {
            item(key = "empty") { Column { CommentsEmpty(actions) } }
        }

        CommentsContent.Error -> {
            item(key = "error") { Column { CommentsError(actions) } }
        }

        is CommentsContent.Ready -> {
            item(key = "summary") {
                Column {
                    // The story's total, as in the header and the lists; the thread itself leaves out deleted comments.
                    CommentCount(maxOf(content.total, state.story?.numComments ?: 0))
                    ThreadDivider()
                }
            }
            itemsIndexed(
                items = content.rows,
                key = { _, node -> node.id },
                contentType = { _, _ -> "comment" },
            ) { index, node ->
                CommentItem(
                    node = node,
                    collapsed = node.id in content.collapsed,
                    nowEpochSec = state.nowEpochSec,
                    onToggle = actions.onToggle,
                    onReport = actions.onReport,
                    onHide = actions.onHide,
                    onBlock = actions.onBlock,
                    onShow = actions.onShowHidden,
                    modifier =
                        (if (node.id in rising) Modifier.riseIn(index) else Modifier).testTag("comment-item-$index"),
                    storyAuthor = state.story?.author,
                )
            }
            item(key = "end") { ThreadEnd(actions) }
        }
    }
}

@Composable
private fun CommentCount(total: Int) {
    val number = total.toString()
    val text = pluralStringResource(Res.plurals.comments_count, total, number)
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    CountLine(
        buildAnnotatedString {
            append(text)
            val start = text.indexOf(number)
            addStyle(strong, start, start + number.length)
        },
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun CommentsScreenPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsPreviewData.ready, CommentsActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun CommentsLoadingPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsUiState("1", story = CommentsPreviewData.story), CommentsActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun CommentsErrorPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsUiState("1", content = CommentsContent.Error), CommentsActions())
    }
}
