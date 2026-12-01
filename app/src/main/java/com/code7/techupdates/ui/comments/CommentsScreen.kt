package com.code7.techupdates.ui.comments

import android.content.res.Configuration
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.R
import com.code7.techupdates.domain.safeUrl
import com.code7.techupdates.ui.common.openInBrowser
import com.code7.techupdates.ui.common.rememberCustomTabsUriHandler
import com.code7.techupdates.ui.common.shareText
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.theme.Code7Theme

@Composable
fun CommentsRoute(
    onBack: () -> Unit,
    viewModel: CommentsViewModel = viewModel(factory = CommentsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val current by rememberUpdatedState(state)
    val actions =
        remember(viewModel) {
            CommentsActions(
                onBack = onBack,
                onShare = {
                    val title = current.story?.title.orEmpty()
                    context.shareText(
                        subject = title,
                        text = listOf(title, current.hnUrl).filter { it.isNotEmpty() }.joinToString("\n"),
                        chooserTitle = resources.getString(R.string.comments_share),
                    )
                },
                onOpenStory = { context.openInBrowser(safeUrl(current.story?.url) ?: current.hnUrl) },
                onOpenOnHn = { context.openInBrowser(current.hnUrl) },
                onRetry = viewModel::retry,
                onToggle = viewModel::toggle,
            )
        }
    CommentsScreen(state, actions)
}

/** Story header plus the flattened thread in one lazy list, so big threads stay smooth. */
@Composable
fun CommentsScreen(
    state: CommentsUiState,
    actions: CommentsActions,
) {
    val ready = state.content as? CommentsContent.Ready
    // Only the comments of the first load rise into place: unfolded replies should appear at once.
    val rising = remember(ready != null) { ready?.rows.orEmpty().mapTo(HashSet()) { it.id } }
    Scaffold(
        topBar = { CommentsTopBar(actions) },
    ) { padding ->
        CompositionLocalProvider(LocalUriHandler provides rememberCustomTabsUriHandler()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding =
                    PaddingValues(
                        bottom =
                            16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
            ) {
                headerItem(state, actions)
                threadItems(state, actions, rising)
            }
        }
    }
}

private fun LazyListScope.headerItem(
    state: CommentsUiState,
    actions: CommentsActions,
) {
    val story = state.story
    if (story != null) {
        item(key = "header") { StoryHeader(story, state.nowEpochSec, actions.onOpenStory) }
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
                    CommentCount(content.total)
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
                    modifier = if (node.id in rising) Modifier.riseIn(index) else Modifier,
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
    val text = pluralStringResource(R.plurals.comments_count, total, number)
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
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CommentsScreenPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsPreviewData.ready, CommentsActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CommentsLoadingPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsUiState("1", story = CommentsPreviewData.story), CommentsActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CommentsErrorPreview() {
    Code7Theme(dynamicColor = false) {
        CommentsScreen(CommentsUiState("1", content = CommentsContent.Error), CommentsActions())
    }
}
