package com.code7.techupdates.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_open_on_hn
import com.code7.techupdates.resources.reader_retry
import com.code7.techupdates.resources.reader_site_story_gone
import com.code7.techupdates.resources.reader_story_error_subtitle
import com.code7.techupdates.resources.reader_story_error_title
import com.code7.techupdates.ui.common.MessageState
import com.code7.techupdates.ui.common.ReadingMaxWidth
import com.code7.techupdates.ui.common.contentWidth
import org.jetbrains.compose.resources.stringResource

/**
 * One article, scrolling, with the pulls past its end and its top and their affordances. [dockTop] is where the dock
 * starts, in root coordinates: the end block counts as visible once it clears it.
 */
@Composable
internal fun ReaderPage(
    state: ReaderUiState,
    actions: ReaderActions,
    page: ReaderPageState,
    padding: PaddingValues,
    dockTop: () -> Float,
    place: PagePlace = PagePlace(),
) {
    ReachedEndEffect(page, dockTop, place.settled, actions.onReachedEnd)
    val endThresholdPx = with(LocalDensity.current) { EndPull.Threshold.toPx() }
    val topThresholdPx = with(LocalDensity.current) { TopPull.Threshold.toPx() }
    // The accessibility twin of the top pull: TalkBack users close the article from the actions menu.
    val closeActions = closeActions(actions.onClose) + place.pageActions
    Box(
        Modifier
            .fillMaxSize()
            .endPull(
                state = page.endPull,
                scrollState = page.scroll,
                enabled = state.story != null && state.body.canBeFinished,
                onRelease = actions.onMarkReadAndClose,
            ).topPull(
                state = page.topPull,
                scrollState = page.scroll,
                enabled = state.story != null && state.body is ReaderBody.Ready,
                onRelease = actions.onClose,
            ).semantics { customActions = closeActions },
    ) {
        ArticleScrollColumn(
            state,
            actions,
            page,
            padding,
            contentShift = {
                page.topPull.contentShift(topThresholdPx) - page.endPull.contentShift(endThresholdPx)
            },
            place,
        )
        EndPullIndicator(
            state = page.endPull,
            isRead = state.isRead,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = padding.calculateBottomPadding() + 4.dp),
        )
        TopPullIndicator(
            state = page.topPull,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = padding.calculateTopPadding() + 4.dp),
        )
    }
}

/** Like the JS scroll listener: re-check on every scroll while the end block of the [settled] page is on screen. */
@Composable
private fun ReachedEndEffect(
    page: ReaderPageState,
    dockTop: () -> Float,
    settled: Boolean,
    onReachedEnd: () -> Unit,
) {
    val reachedEnd by rememberUpdatedState(onReachedEnd)
    val currentDockTop by rememberUpdatedState(dockTop)
    LaunchedEffect(page, settled) {
        if (!settled) return@LaunchedEffect
        snapshotFlow { page.scroll.value to (page.endTop < currentDockTop()) }
            .collect { (_, endVisible) -> if (endVisible) reachedEnd() }
    }
}

/** The scrollable article column, shifted by both pull gestures. */
@Composable
private fun ArticleScrollColumn(
    state: ReaderUiState,
    actions: ReaderActions,
    page: ReaderPageState,
    padding: PaddingValues,
    contentShift: () -> Float,
    place: PagePlace,
) {
    val direction = LocalLayoutDirection.current
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = contentShift() }
            .then(if (place.settled) Modifier.testTag("reader-content") else Modifier)
            .padding(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
            ).verticalScroll(page.scroll)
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
                    scrollState = page.scroll,
                    endActions =
                        markReadAndCloseActions(state.isRead, actions.onMarkReadAndClose) + place.pageActions,
                    place = place,
                    modifier = Modifier.onGloballyPositioned { page.endTop = it.positionInRoot().y },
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
