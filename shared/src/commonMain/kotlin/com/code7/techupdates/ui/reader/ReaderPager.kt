package com.code7.techupdates.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_next_article
import com.code7.techupdates.resources.reader_previous_article
import com.code7.techupdates.resources.reader_swipe_hint
import com.code7.techupdates.resources.reader_swipe_hint_rtl
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private object PagerSpec {
    /** Closer to its place than this part of its width, a page that does not move is there. */
    const val AT_REST = 0.001f
}

/** What the pages of one reader share. */
private class PagerParts(
    currentNavigation: State<ReaderNavigation>,
    val models: ReaderModels,
    val pages: ReaderPagesViewModel,
    val snackbars: SnackbarHostState,
    val scope: CoroutineScope,
    val sounds: ReaderSounds,
) {
    val navigation by currentNavigation

    /** The pages that are composed, by story. */
    val shown = mutableStateMapOf<String, ReaderPageState>()
}

/**
 * The reader of [opened] that swipes between the stories of [order], in one scaffold whose top bar, progress and dock
 * belong to the settled page.
 */
@Composable
internal fun ReaderPagerRoute(
    opened: String,
    order: List<String>,
    navigation: ReaderNavigation,
    models: ReaderModels,
) {
    val pages = viewModel<ReaderPagesViewModel>(key = "reader-pages", factory = models.pages(order, opened))
    val scope = rememberCoroutineScope()
    val snackbars = remember { SnackbarHostState() }
    val currentNavigation = rememberUpdatedState(navigation)
    val sounds = rememberReaderSounds()
    val parts = remember(pages, sounds) { PagerParts(currentNavigation, models, pages, snackbars, scope, sounds) }
    val pager = rememberPagerState(initialPage = order.indexOf(opened)) { order.size }
    val settled by rememberSettledPage(pager)
    val storyId = order[settled]
    val model = models.page(storyId)
    // Keyed: the state of the page before must not pass for this one's, not even for a frame.
    val state by key(storyId) { model.uiState.collectAsStateWithLifecycle() }
    SettledPageEffect(parts, model, state)
    LaunchedEffect(pager) { snapshotFlow { pager.isScrollInProgress }.collect { if (it) pages.onSwipe() } }

    val pageActions = pageActions(pager, settled, scope)
    val showHint by pages.showHint.collectAsStateWithLifecycle()
    ReaderScaffold(
        state = state,
        actions = rememberReaderActions(model, state, navigation),
        progress = { parts.shown[storyId]?.progress ?: 0f },
        snackbarHost = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SnackbarHost(snackbars)
                if (showHint) SwipeHint()
            }
        },
        pageActions = pageActions,
    ) { padding, dockTop ->
        CompositionLocalProvider(LocalParsedArticles provides remember { ParsedArticles() }) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize().testTag("reader-pager"),
                beyondViewportPageCount = 0,
                key = { order[it] },
            ) { index ->
                val place = PagePlace(index == settled, risesIn = order[index] == opened, pageActions)
                PagerPage(parts, order[index], place, padding, dockTop)
            }
        }
        ArticleAnnouncement(state.story?.story?.title, swiped = storyId != opened)
    }
}

/**
 * The page that rests on screen: [PagerState.settledPage], once it is in its place. A finger that stops a page
 * half way does not settle it.
 */
@Composable
private fun rememberSettledPage(pager: PagerState): State<Int> {
    val settled = remember(pager) { mutableIntStateOf(pager.currentPage) }
    LaunchedEffect(pager) {
        // A rotation during a swipe leaves the pager between two pages.
        if (abs(pager.currentPageOffsetFraction) >= PagerSpec.AT_REST) pager.scrollToPage(pager.currentPage)
        snapshotFlow { pager.settledPage.takeIf { abs(pager.currentPageOffsetFraction) < PagerSpec.AT_REST } }
            .filterNotNull()
            .collect { settled.intValue = it }
    }
    return settled
}

/** The one place that knows when another page has settled, and what the settled page shows. */
@Composable
private fun SettledPageEffect(
    parts: PagerParts,
    model: ReaderViewModel,
    state: ReaderUiState,
) {
    LaunchedEffect(model) {
        parts.sounds.onArticle(model.storyId)
        parts.pages.onSettled(model.storyId, model)
        parts.navigation.onArticle(model.storyId)
    }
    LaunchedEffect(model, state.body) { parts.pages.onBody(state.body) }
    LaunchedEffect(model, state.hasNoText) { if (state.hasNoText) parts.sounds.onNoText(model.storyId) }
}

/** One article. It is composed when it is dragged in; only [SettledPageEffect] opens it. */
@Composable
private fun PagerPage(
    parts: PagerParts,
    storyId: String,
    place: PagePlace,
    padding: PaddingValues,
    dockTop: () -> Float,
) {
    val model = parts.models.page(storyId)
    val state by model.uiState.collectAsStateWithLifecycle()
    val loadedAhead by parts.pages.loadedAhead.collectAsStateWithLifecycle()
    LaunchedEffect(model, loadedAhead == storyId) { model.prepare() }
    ReaderEventsEffect(model, parts.snackbars, parts.scope, parts.navigation.onClose)
    val page = rememberReaderPageState()
    DisposableEffect(page) {
        parts.shown[storyId] = page
        onDispose { if (parts.shown[storyId] === page) parts.shown.remove(storyId) }
    }
    ReaderPage(state, rememberReaderActions(model, state, parts.navigation), page, padding, dockTop, place)
}

/** "Next article" and "Previous article" from page [settled], where there is one. */
@Composable
private fun pageActions(
    pager: PagerState,
    settled: Int,
    scope: CoroutineScope,
): List<CustomAccessibilityAction> {
    val reduceMotion = rememberReduceMotion()
    val next = stringResource(Res.string.reader_next_article)
    val previous = stringResource(Res.string.reader_previous_article)
    return remember(pager, settled, reduceMotion, next, previous) {
        fun goTo(
            label: String,
            page: Int,
        ) = CustomAccessibilityAction(label) {
            scope.launch { if (reduceMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
            true
        }
        buildList {
            if (settled < pager.pageCount - 1) add(goTo(next, settled + 1))
            if (settled > 0) add(goTo(previous, settled - 1))
        }
    }
}

/** Tells a screen reader the title of the article that was [swiped] to. Not the first one's: that has the focus. */
@Composable
private fun ArticleAnnouncement(
    title: String?,
    swiped: Boolean,
) {
    var known by remember { mutableStateOf(title) }
    var announce by remember { mutableStateOf(swiped) }
    // A live region speaks when its text changes, so it stays while the next story is looked up.
    LaunchedEffect(title, swiped) {
        if (swiped) announce = true
        if (title != null) known = title
    }
    val text = known ?: return
    Box(
        Modifier.size(1.dp).semantics {
            contentDescription = text
            if (announce) liveRegion = LiveRegionMode.Polite
        },
    )
}

/** "Swipe left for the next article", above the dock. Lets touches through: a swipe may start on it. */
@Composable
internal fun SwipeHint(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Text(
        stringResource(if (mirrored) Res.string.reader_swipe_hint_rtl else Res.string.reader_swipe_hint),
        style = MaterialTheme.typography.labelLarge,
        color = colors.onSurface,
        modifier =
            modifier
                .background(colors.surfaceContainer, CircleShape)
                .border(1.dp, colors.outlineVariant, CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .testTag("reader-swipe-hint"),
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SwipeHintPreview() {
    Code7Theme(dynamicColor = false) { SwipeHint() }
}
