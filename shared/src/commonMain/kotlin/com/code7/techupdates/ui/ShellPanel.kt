package com.code7.techupdates.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.ui.common.BackHandler
import com.code7.techupdates.ui.common.LocalWindowHeight
import com.code7.techupdates.ui.common.LocalWindowWidth
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.discussion.DiscussionPanelHandle
import com.code7.techupdates.ui.discussion.DiscussionPanelHost
import com.code7.techupdates.ui.discussion.DiscussionPicksViewModel
import com.code7.techupdates.ui.discussion.DiscussionSheetSpec
import com.code7.techupdates.ui.discussion.LocalPickedStory
import com.code7.techupdates.ui.discussion.PanelLayout
import com.code7.techupdates.ui.discussion.PickedStory
import com.code7.techupdates.ui.discussion.discussionPanelWidth
import com.code7.techupdates.ui.reader.ListOrder
import com.code7.techupdates.ui.reader.LocalListOrder
import com.code7.techupdates.ui.reader.ReadingOrders
import kotlinx.coroutines.flow.MutableStateFlow

/** What the shell tells the list screens: a switch to For you, the story the reader marked read, and [orders]. */
internal data class ListShellState(
    val enteringForYou: Boolean,
    val onForYouEntered: () -> Unit,
    val readFromReader: ReadReceipt?,
    val readShown: () -> Unit,
    val orders: ReadingOrders,
)

/** The screens with the discussion panel beside them at Expanded size, or the sheet below them at Tall size. */
private val PanelRoutes = listOf(Routes.NEWS, Routes.FOR_YOU, Routes.LIBRARY)

private val NoPicks = MutableStateFlow<Map<String, String>>(emptyMap())

/**
 * What the list screens know of the panel: [shown] while it is there (Expanded window, a screen of [PanelRoutes]),
 * the story each of them has [picks], and [onPick]. States, so that only the screens that read them recompose.
 */
internal class PanelBridge(
    val shown: State<Boolean>,
    val picks: State<Map<String, String>>,
    val docked: State<Boolean>,
    val onPick: (route: String, storyId: String) -> Unit,
    val onClear: (route: String) -> Unit,
) {
    /** The handle for the screen of [route], or null where a story opens a screen as on a phone. */
    fun handleFor(route: String): DiscussionPanelHandle? =
        if (shown.value) {
            DiscussionPanelHandle(picks.value[route], { onPick(route, it) }, docked.value) { onClear(route) }
        } else {
            null
        }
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
 * The panel state of the shell: the picks (a model in the News entry, like the sidebar's), whether the discussion is
 * [showPanel] (beside the list, or in the sheet below it when [docked]) for the open screen, and what is picked there.
 */
@Composable
internal fun rememberShellPanel(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry?,
    openRoute: String?,
    showPanel: Boolean,
    docked: Boolean = false,
): ShellPanel {
    val newsEntry = remember(backStackEntry) { backStackEntry?.let { navController.newsEntryOrNull() } }
    val model = newsEntry?.let { viewModel<DiscussionPicksViewModel>(it, factory = DiscussionPicksViewModel.Factory) }
    val picks = (model?.picks ?: NoPicks).collectAsStateWithLifecycle()
    val route = openRoute?.takeIf { it in PanelRoutes }
    val shown = showPanel && route != null && model != null
    val shownState = rememberUpdatedState(shown)
    val dockedState = rememberUpdatedState(docked)
    val bridge =
        remember(model) {
            PanelBridge(shownState, picks, dockedState, { r, id -> model?.pick(r, id) }, { model?.close(it) })
        }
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

/**
 * [content], the list of [route], with its rows marking the story picked in [panel] (none, without a panel) and
 * their order kept in [orders].
 */
@Composable
internal fun WithPickedStory(
    panel: DiscussionPanelHandle?,
    orders: ReadingOrders,
    route: String,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalPickedStory provides panel?.let { PickedStory(it.pickedStoryId, it.docked) },
        LocalListOrder provides remember(orders, route) { ListOrder(orders, route) },
    ) { content() }
}

/**
 * The discussion sheet at the bottom of a Tall window, over its whole width, 45 % of its height, below the list
 * (which ends at its top edge). It opens and closes with an animation unless the system asks for reduced motion;
 * it is there from the first frame when the window turns or the reader closes with a story picked.
 */
@Composable
internal fun DiscussionSheetSlot(
    panel: ShellPanel,
    onOpenArticle: (storyId: String) -> Unit,
) {
    val owner = panel.owner
    if (!panel.shown || owner == null) return
    BackHandler(enabled = panel.pickedId != null, onBack = panel.close)
    // The story stays in the sheet while it slides out.
    var lastId by remember { mutableStateOf(panel.pickedId) }
    SideEffect { if (panel.pickedId != null) lastId = panel.pickedId }
    val open = remember { MutableTransitionState(panel.pickedId != null) }
    open.targetState = panel.pickedId != null
    val storyId = panel.pickedId ?: lastId ?: return
    val reduceMotion = rememberReduceMotion()
    AnimatedVisibility(
        visibleState = open,
        enter =
            if (reduceMotion) {
                EnterTransition.None
            } else {
                expandVertically(
                    tween(DiscussionSheetSpec.ANIMATION_MILLIS),
                )
            },
        exit =
            if (reduceMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(
                    tween(DiscussionSheetSpec.ANIMATION_MILLIS),
                )
            },
    ) {
        DiscussionPanelHost(
            storyId = storyId,
            owner = owner,
            onClose = panel.close,
            onOpenArticle = onOpenArticle,
            layout = PanelLayout.Sheet,
            modifier = Modifier.fillMaxWidth().height(LocalWindowHeight.current * DiscussionSheetSpec.HEIGHT_SHARE),
        )
    }
}
