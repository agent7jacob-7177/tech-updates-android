package com.code7.techupdates.ui.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.tooling.preview.Preview
import com.code7.techupdates.ui.common.rememberCustomTabsUriHandler
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode

/**
 * The reader of one story. [endPull] is how far the article is pulled up past its end (a parameter for screenshot
 * tests). [topPull] is how far it is pulled down past its top.
 */
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    actions: ReaderActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    endPull: EndPullState = remember { EndPullState() },
    topPull: TopPullState = remember { TopPullState() },
) {
    val page = rememberReaderPageState(endPull, topPull)
    ReaderScaffold(
        state = state,
        actions = actions,
        progress = { page.progress },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding, dockTop -> ReaderPage(state, actions, page, padding, dockTop) }
}

/**
 * The top bar and the dock of the story in [state] around the [content], which gets the room they leave and where the
 * dock starts, in root coordinates.
 */
@Composable
internal fun ReaderScaffold(
    state: ReaderUiState,
    actions: ReaderActions,
    progress: () -> Float,
    snackbarHost: @Composable () -> Unit,
    pageActions: List<CustomAccessibilityAction> = emptyList(),
    content: @Composable (PaddingValues, dockTop: () -> Float) -> Unit,
) {
    var dockTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    // Out here, because a story that cannot be loaded has no dock.
    val dockEntrance = rememberDockEntrance()
    Scaffold(
        topBar = { ReaderTopBar(state, actions, progress, pageActions) },
        bottomBar = {
            if (!state.storyFailed) {
                ReaderDock(
                    state,
                    actions,
                    Modifier.onGloballyPositioned { dockTop = it.positionInRoot().y },
                    dockEntrance,
                )
            }
        },
        snackbarHost = snackbarHost,
    ) { padding ->
        CompositionLocalProvider(LocalUriHandler provides rememberCustomTabsUriHandler()) {
            content(padding) { dockTop }
        }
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
