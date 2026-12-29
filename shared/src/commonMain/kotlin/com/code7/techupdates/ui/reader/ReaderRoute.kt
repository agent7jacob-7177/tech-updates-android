package com.code7.techupdates.ui.reader

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_finished
import com.code7.techupdates.resources.reader_marked_read
import com.code7.techupdates.resources.reader_removed_later
import com.code7.techupdates.resources.reader_saved_later
import com.code7.techupdates.resources.reader_share_chooser
import com.code7.techupdates.resources.reader_undo
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** What the shell does for the reader. */
class ReaderNavigation(
    val onBack: () -> Unit,
    val onOpenComments: (storyId: String) -> Unit,
    /** The reader closes itself, with the receipt of a story it marked read as it went. */
    val onClose: (ReadReceipt?) -> Unit = { onBack() },
    /** The article of this story rests on screen: the opened one, then each one swiped to. */
    val onArticle: (storyId: String) -> Unit = {},
)

/** How the view models of the reader are made (a seam for fakes in tests). */
internal class ReaderModels(
    val page: (storyId: String) -> ViewModelProvider.Factory = ReaderViewModel::factoryFor,
    val pages: (order: List<String>, opened: String) -> ViewModelProvider.Factory = ReaderPagesViewModel::factoryFor,
) {
    @Composable
    fun page(storyId: String): ReaderViewModel = viewModel(key = "reader-$storyId", factory = page.invoke(storyId))
}

/** The reader of [storyId]. With an [order] around it, it swipes between the stories in there. */
@Composable
internal fun ReaderRoute(
    storyId: String,
    order: List<String>,
    navigation: ReaderNavigation,
    models: ReaderModels = remember { ReaderModels() },
) {
    if (order.size > 1 && storyId in order) {
        ReaderPagerRoute(storyId, order, navigation, models)
    } else {
        // Only a reader that was opened from a list has an order; a web link has none.
        ReaderRoute(navigation, models.page(storyId), fromList = storyId in order)
    }
}

/** The reader of the one story of [viewModel]. */
@Composable
internal fun ReaderRoute(
    navigation: ReaderNavigation,
    viewModel: ReaderViewModel,
    fromList: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    ReaderEventsEffect(viewModel, snackbarHostState, rememberCoroutineScope(), navigation.onClose)
    val article by rememberUpdatedState(navigation.onArticle)
    val sounds = rememberReaderSounds()
    LaunchedEffect(viewModel) {
        if (fromList) sounds.onArticle(viewModel.storyId)
        viewModel.onSettled()
        article(viewModel.storyId)
    }
    LaunchedEffect(viewModel, state.hasNoText) { if (state.hasNoText) sounds.onNoText(viewModel.storyId) }
    ReaderScreen(state, rememberReaderActions(viewModel, state, navigation), snackbarHostState)
}

/**
 * Closes the reader when [viewModel] asks for it and shows its events as snackbars. Undo goes back to [viewModel], the
 * one the snackbar was shown for; it runs in [scope], which outlives a page that is swiped away.
 */
@Composable
internal fun ReaderEventsEffect(
    viewModel: ReaderViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onClose: (ReadReceipt?) -> Unit,
) {
    val close by rememberUpdatedState(onClose)
    val feedback by rememberUpdatedState(LocalTouchFeedback.current)
    LaunchedEffect(viewModel) {
        viewModel.closeEvents.collect {
            if (it.receipt != null) feedback.play(FeedbackEvent.READ)
            close(it.receipt)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.retryFailures.collect { feedback.play(FeedbackEvent.FAILED) }
    }
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            feedback.play(event.feedback)
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val result =
                    snackbarHostState.showSnackbar(
                        message = getString(event.messageRes),
                        actionLabel = getString(Res.string.reader_undo),
                        duration = SnackbarDuration.Short,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    val saved = viewModel.undo(event).await()
                    feedback.play(saved?.let(::laterFeedback) ?: FeedbackEvent.SELECT)
                }
            }
        }
    }
}

/** What the user can do with the story of [viewModel], whose state is [state]. */
@Composable
internal fun rememberReaderActions(
    viewModel: ReaderViewModel,
    state: ReaderUiState,
    navigation: ReaderNavigation,
): ReaderActions {
    val shareChooser = stringResource(Res.string.reader_share_chooser)
    val platform = rememberPlatformActions()
    val currentState = rememberUpdatedState(state)
    val currentNavigation = rememberUpdatedState(navigation)
    return remember(viewModel) {
        val current by currentState
        val shell by currentNavigation
        ReaderActions(
            onBack = { shell.onBack() },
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
            onOpenComments = { shell.onOpenComments(current.storyId) },
            onRetry = viewModel::retry,
            onReachedEnd = viewModel::onReachedEnd,
            onMarkReadAndClose = viewModel::markReadAndClose,
            onClose = { shell.onBack() },
        )
    }
}

private fun laterFeedback(saved: Boolean) = if (saved) FeedbackEvent.SAVED else FeedbackEvent.UNSAVED

private val ReaderEvent.feedback: FeedbackEvent
    get() =
        when (this) {
            is ReaderEvent.LaterToggled -> laterFeedback(saved)
            is ReaderEvent.MarkedRead -> FeedbackEvent.READ
        }

private val ReaderEvent.messageRes: StringResource
    get() =
        when (this) {
            is ReaderEvent.LaterToggled -> if (saved) Res.string.reader_saved_later else Res.string.reader_removed_later
            is ReaderEvent.MarkedRead -> if (auto) Res.string.reader_finished else Res.string.reader_marked_read
        }
