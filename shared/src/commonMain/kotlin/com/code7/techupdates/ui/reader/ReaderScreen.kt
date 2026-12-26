package com.code7.techupdates.ui.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_finished
import com.code7.techupdates.resources.reader_marked_read
import com.code7.techupdates.resources.reader_open_on_hn
import com.code7.techupdates.resources.reader_removed_later
import com.code7.techupdates.resources.reader_retry
import com.code7.techupdates.resources.reader_saved_later
import com.code7.techupdates.resources.reader_share_chooser
import com.code7.techupdates.resources.reader_site_story_gone
import com.code7.techupdates.resources.reader_story_error_subtitle
import com.code7.techupdates.resources.reader_story_error_title
import com.code7.techupdates.resources.reader_undo
import com.code7.techupdates.ui.common.MessageState
import com.code7.techupdates.ui.common.ReadingMaxWidth
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.common.rememberCustomTabsUriHandler
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
fun ReaderRoute(
    onBack: () -> Unit,
    onOpenComments: (String) -> Unit,
    onClose: (ReadReceipt?) -> Unit = { onBack() },
    viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareChooser = stringResource(Res.string.reader_share_chooser)
    val platform = rememberPlatformActions()
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(state)
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(viewModel) {
        viewModel.closeEvents.collect { close(it.receipt) }
    }
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val result =
                    snackbarHostState.showSnackbar(
                        message = getString(event.messageRes),
                        actionLabel = getString(Res.string.reader_undo),
                        duration = SnackbarDuration.Short,
                    )
                if (result == SnackbarResult.ActionPerformed) viewModel.undo(event)
            }
        }
    }
    val actions =
        remember(viewModel) {
            ReaderActions(
                onBack = onBack,
                onToggleLater = viewModel::toggleLater,
                onShare = {
                    val title =
                        current.story
                            ?.story
                            ?.title
                            .orEmpty()
                    platform.shareText(
                        subject = title,
                        text = listOf(title, current.browserUrl).filter { it.isNotEmpty() }.joinToString("\n"),
                        chooserTitle = shareChooser,
                    )
                },
                onOpenInBrowser = { platform.openInBrowser(current.browserUrl) },
                onContinueOnSite = {
                    viewModel.onContinueOnSite()
                    platform.openInBrowser(current.browserUrl)
                },
                onOpenComments = { onOpenComments(current.storyId) },
                onRetry = viewModel::retry,
                onReachedEnd = viewModel::onReachedEnd,
                onMarkReadAndClose = viewModel::markReadAndClose,
                onClose = onBack,
            )
        }
    ReaderScreen(state, actions, snackbarHostState)
}

private val ReaderEvent.messageRes: StringResource
    get() =
        when (this) {
            is ReaderEvent.LaterToggled -> if (saved) Res.string.reader_saved_later else Res.string.reader_removed_later
            is ReaderEvent.MarkedRead -> if (auto) Res.string.reader_finished else Res.string.reader_marked_read
        }

/**
 * [endPull] is how far the article is pulled up past its end (a parameter for screenshot tests).
 * [topPull] is how far it is pulled down past its top.
 */
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    actions: ReaderActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    endPull: EndPullState = remember { EndPullState() },
    topPull: TopPullState = remember { TopPullState() },
) {
    val scrollState = rememberScrollState()
    val progress by remember { derivedStateOf { readingProgress(scrollState.value, scrollState.maxValue) } }
    var viewportBottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var endTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val onReachedEnd by rememberUpdatedState(actions.onReachedEnd)
    LaunchedEffect(scrollState) {
        // Like the JS scroll listener: re-check on every scroll while the end block is on screen.
        snapshotFlow { scrollState.value to (endTop < viewportBottom) }
            .collect { (_, endVisible) -> if (endVisible) onReachedEnd() }
    }
    Scaffold(
        topBar = { ReaderTopBar(state, actions, progress = { progress }) },
        bottomBar = {
            if (!state.storyFailed) {
                // The end block counts as visible once it clears the dock.
                ReaderDock(
                    state,
                    actions,
                    Modifier.onGloballyPositioned { viewportBottom = it.positionInRoot().y },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        CompositionLocalProvider(LocalUriHandler provides rememberCustomTabsUriHandler()) {
            ReaderContent(
                state,
                actions,
                padding,
                scrollState,
                endPull,
                topPull,
                onEndPositioned = { endTop = it },
            )
        }
    }
}

/** The scrolling article, pulled by [endPull] and [topPull], with the pull's affordances. */
@Composable
private fun ReaderContent(
    state: ReaderUiState,
    actions: ReaderActions,
    padding: PaddingValues,
    scrollState: ScrollState,
    endPull: EndPullState,
    topPull: TopPullState,
    onEndPositioned: (Float) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val endThresholdPx = with(LocalDensity.current) { EndPull.Threshold.toPx() }
    val topThresholdPx = with(LocalDensity.current) { TopPull.Threshold.toPx() }
    // The accessibility twin of the top pull: TalkBack users close the article from the actions menu.
    val closeActions = closeActions(actions.onClose)
    Box(
        Modifier
            .fillMaxSize()
            .endPull(
                state = endPull,
                scrollState = scrollState,
                enabled = state.story != null && state.body.canBeFinished,
                onRelease = actions.onMarkReadAndClose,
            ).topPull(
                state = topPull,
                scrollState = scrollState,
                enabled = state.story != null && state.body is ReaderBody.Ready,
                onRelease = actions.onClose,
            ).semantics { customActions = closeActions },
    ) {
        ArticleScrollColumn(
            state,
            actions,
            padding,
            scrollState,
            endPull,
            topPull,
            endThresholdPx,
            topThresholdPx,
            direction,
            onEndPositioned,
        )
        EndPullIndicator(
            state = endPull,
            isRead = state.isRead,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = padding.calculateBottomPadding() + 4.dp),
        )
        TopPullIndicator(
            state = topPull,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = padding.calculateTopPadding() + 4.dp),
        )
    }
}

/** The scrollable article column, shifted by both pull gestures. */
@Composable
private fun ArticleScrollColumn(
    state: ReaderUiState,
    actions: ReaderActions,
    padding: PaddingValues,
    scrollState: ScrollState,
    endPull: EndPullState,
    topPull: TopPullState,
    endThresholdPx: Float,
    topThresholdPx: Float,
    direction: androidx.compose.ui.unit.LayoutDirection,
    onEndPositioned: (Float) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY =
                    -endPull.contentShift(endThresholdPx) + topPull.contentShift(topThresholdPx)
            }.testTag("reader-content")
            .padding(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
            ).verticalScroll(scrollState)
            .contentWidth(ReadingMaxWidth)
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .padding(bottom = padding.calculateBottomPadding()),
    ) {
        when {
            state.storyFailed -> {
                StoryError(state.isSiteStory, actions)
            }

            state.story == null -> {
                HeaderSkeleton()
                ArticleSkeleton()
            }

            else -> {
                ReaderArticle(
                    story = state.story,
                    body = state.body,
                    nowEpochSec = state.nowEpochSec,
                    actions = actions,
                    scrollState = scrollState,
                    endActions = markReadAndCloseActions(state.isRead, actions.onMarkReadAndClose),
                    modifier = Modifier.onGloballyPositioned { onEndPositioned(it.positionInRoot().y) },
                )
            }
        }
    }
}

@Composable
private fun StoryError(
    isSiteStory: Boolean,
    actions: ReaderActions,
) {
    val message = if (isSiteStory) Res.string.reader_site_story_gone else Res.string.reader_story_error_subtitle
    MessageState(
        title = stringResource(Res.string.reader_story_error_title),
        message = stringResource(message),
        actionLabel = stringResource(Res.string.reader_retry),
        onAction = actions.onRetry,
    )
    // A site's story that is gone has no address left to open.
    if (isSiteStory) return
    OutlinedButton(onClick = actions.onOpenInBrowser, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.reader_open_on_hn))
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun ReaderScreenPreview() {
    Code7Theme(dynamicColor = false) {
        ReaderScreen(ReaderPreviewData.article, ReaderActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun ReaderFetchFailedPreview() {
    Code7Theme(dynamicColor = false) {
        ReaderScreen(ReaderPreviewData.failed, ReaderActions())
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun ReaderStoryErrorPreview() {
    Code7Theme(dynamicColor = false) {
        ReaderScreen(ReaderUiState(storyId = "1", storyFailed = true), ReaderActions())
    }
}
