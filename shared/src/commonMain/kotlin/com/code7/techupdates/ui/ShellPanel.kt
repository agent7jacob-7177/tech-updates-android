package com.code7.techupdates.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.ui.common.BackHandler
import com.code7.techupdates.ui.common.LocalWindowWidth
import com.code7.techupdates.ui.discussion.DiscussionPanelHandle
import com.code7.techupdates.ui.discussion.DiscussionPanelHost
import com.code7.techupdates.ui.discussion.DiscussionPicksViewModel
import com.code7.techupdates.ui.discussion.LocalPickedStory
import com.code7.techupdates.ui.discussion.PickedStory
import com.code7.techupdates.ui.discussion.discussionPanelWidth
import kotlinx.coroutines.flow.MutableStateFlow

/** What the shell tells the list screens: a switch to For you, and the story the reader marked read. */
internal data class ListShellState(
    val enteringForYou: Boolean,
    val onForYouEntered: () -> Unit,
    val readFromReader: ReadReceipt?,
    val readShown: () -> Unit,
)

/** The screens with the discussion panel beside them at Expanded size. */
private val PanelRoutes = listOf(Routes.NEWS, Routes.FOR_YOU, Routes.LIBRARY)

private val NoPicks = MutableStateFlow<Map<String, String>>(emptyMap())

/**
 * What the list screens know of the panel: [shown] while it is there (Expanded window, a screen of [PanelRoutes]),
 * the story each of them has [picks], and [onPick]. States, so that only the screens that read them recompose.
 */
internal class PanelBridge(
    val shown: State<Boolean>,
    val picks: State<Map<String, String>>,
    val onPick: (route: String, storyId: String) -> Unit,
) {
    /** The handle for the screen of [route], or null where a story opens a screen as on a phone. */
    fun handleFor(route: String): DiscussionPanelHandle? =
        if (shown.value) DiscussionPanelHandle(picks.value[route]) { onPick(route, it) } else null
}

/** The shell's view of the panel for the open screen. [owner] holds the models; null before the graph is set. */
internal class ShellPanel(
    val bridge: PanelBridge,
    val shown: Boolean,
    val pickedId: String?,
    val owner: ViewModelStoreOwner?,
    val close: () -> Unit,
)

/**
 * The panel state of the shell: the picks (a model in the News entry, like the sidebar's), whether the panel is [showPanel]
 * and for the open screen, and what is picked there.
 */
@Composable
internal fun rememberShellPanel(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry?,
    openRoute: String?,
    showPanel: Boolean,
): ShellPanel {
    val newsEntry = remember(backStackEntry) { backStackEntry?.let { navController.newsEntryOrNull() } }
    val model = newsEntry?.let { viewModel<DiscussionPicksViewModel>(it, factory = DiscussionPicksViewModel.Factory) }
    val picks = (model?.picks ?: NoPicks).collectAsStateWithLifecycle()
    val route = openRoute?.takeIf { it in PanelRoutes }
    val shown = showPanel && route != null && model != null
    val shownState = rememberUpdatedState(shown)
    val bridge = remember(model) { PanelBridge(shownState, picks) { r, id -> model?.pick(r, id) } }
    return ShellPanel(
        bridge = bridge,
        shown = shown,
        pickedId = if (shown) picks.value[route] else null,
        owner = newsEntry,
        close = { if (route != null) model?.close(route) },
    )
}

/** The panel at the right of the row, after the content so that its Back handler is the first to get Back. */
@Composable
internal fun RowScope.DiscussionPanelSlot(
    panel: ShellPanel,
    onOpenArticle: (storyId: String) -> Unit,
) {
    val owner = panel.owner
    if (!panel.shown || owner == null) return
    BackHandler(enabled = panel.pickedId != null, onBack = panel.close)
    DiscussionPanelHost(
        storyId = panel.pickedId,
        owner = owner,
        onClose = panel.close,
        onOpenArticle = onOpenArticle,
        modifier = Modifier.width(discussionPanelWidth(LocalWindowWidth.current)),
    )
}

/** [content] with the rows of the list marking the story picked in [panel] (none, without a panel). */
@Composable
internal fun WithPickedStory(
    panel: DiscussionPanelHandle?,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPickedStory provides panel?.let { PickedStory(it.pickedStoryId) }) { content() }
}
