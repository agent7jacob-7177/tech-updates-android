package com.code7.techupdates.ui.topics

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.TopicLimits
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_add
import com.code7.techupdates.resources.topics_limit
import com.code7.techupdates.resources.topics_reset
import com.code7.techupdates.resources.topics_section_yours
import com.code7.techupdates.resources.topics_title
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.components.DashedButton
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.settings.CardDivider
import com.code7.techupdates.ui.settings.SectionLabel
import com.code7.techupdates.ui.settings.SettingsCard
import com.code7.techupdates.ui.sources.SourcesTopBar
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.stringResource

/** [onAddTopic] and [onEditTopic] open "Add / edit a topic". */
@Composable
fun TopicsRoute(
    onBack: () -> Unit,
    onAddTopic: () -> Unit,
    onEditTopic: (id: String) -> Unit,
    viewModel: TopicsViewModel = viewModel(factory = TopicsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onBack, onAddTopic, onEditTopic) {
            TopicsActions(
                onBack = onBack,
                onSetVisible = viewModel::setVisible,
                onMove = viewModel::move,
                onAdd = onAddTopic,
                onEdit = onEditTopic,
                onRequestDelete = viewModel::requestDelete,
                onConfirmDelete = viewModel::confirmDelete,
                onRequestReset = viewModel::requestReset,
                onConfirmReset = viewModel::confirmReset,
                onDismissDialog = viewModel::dismissDialog,
            )
        }
    TopicsScreen(state, actions)
}

@Composable
fun TopicsScreen(
    state: TopicsUiState,
    actions: TopicsActions,
) {
    val feedback = LocalTouchFeedback.current
    val scroll = rememberScrollState()
    Scaffold(
        topBar = {
            SourcesTopBar(actions.onBack, Res.string.topics_title) {
                TextButton(onClick = actions.onRequestReset, modifier = Modifier.testTag("topics-reset")) {
                    Text(stringResource(Res.string.topics_reset))
                }
            }
        },
    ) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scroll)
                    .testTag("topics-list"),
            ) {
                Column(
                    Modifier
                        .contentWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalBottomEdge.current),
                ) {
                    if (!state.isLoading) TopicsContent(state, actions, scroll)
                }
            }
        }
    }
    TopicsDialogs(state, actions) {
        feedback.play(FeedbackEvent.SELECT)
        actions.onConfirmReset()
    }
}

@Composable
private fun TopicsContent(
    state: TopicsUiState,
    actions: TopicsActions,
    scroll: ScrollState,
) {
    SectionLabel(stringResource(Res.string.topics_section_yours))
    TopicList(state.topics, actions, scroll)
    DashedButton(stringResource(Res.string.topics_add), "topics-add", actions.onAdd, enabled = !state.isFull)
    if (state.isFull) {
        Text(
            stringResource(Res.string.topics_limit, TopicLimits.MAX_OWN_TOPICS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp).testTag("topics-limit"),
        )
    }
}

/** A drop that the store has not answered yet: its [order] is shown while the stored one is still [before]. */
private data class Dropped(
    val before: List<String>,
    val order: List<String>,
)

/** The card of rows, which the handles reorder. One write to the store when a row is dropped. */
@Composable
private fun TopicList(
    topics: List<FeedTopic>,
    actions: TopicsActions,
    scroll: ScrollState,
) {
    val feedback by rememberUpdatedState(LocalTouchFeedback.current)
    val reorder = remember(scroll) { ReorderState(scroll) { feedback.play(FeedbackEvent.TICK) } }
    var dropped by remember { mutableStateOf<Dropped?>(null) }
    val stored = topics.map { it.id }
    // So that going back to an earlier order later does not bring the drop back.
    LaunchedEffect(stored) { if (dropped?.before != stored) dropped = null }
    val pending = dropped?.takeIf { it.before == stored }
    val shown = pending?.let { drop -> drop.order.mapNotNull { id -> topics.firstOrNull { it.id == id } } } ?: topics
    val ids = shown.map { it.id }
    SideEffect { reorder.setRows(ids) }
    AutoScroll(reorder, scroll)
    Column(
        Modifier
            .dragHandles(reorder) { drop ->
                dropped = Dropped(stored, drop.order)
                actions.onMove(drop.id, drop.toIndex)
            }.testTag("topics-card"),
    ) {
        SettingsCard(index = 0) {
            shown.forEachIndexed { index, topic ->
                key(topic.id) {
                    val dragged = reorder.draggedId == topic.id
                    Column(
                        Modifier
                            .onSizeChanged { reorder.setHeight(topic.id, it.height) }
                            .zIndex(if (dragged) 1f else 0f)
                            .graphicsLayer { translationY = reorder.offsetOf(topic.id) }
                            .background(
                                if (dragged) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            ),
                    ) {
                        if (index > 0) CardDivider()
                        TopicRow(topic, rowActions(topic, index, shown.lastIndex, actions))
                    }
                }
            }
        }
    }
}

@Composable
private fun rowActions(
    topic: FeedTopic,
    index: Int,
    last: Int,
    actions: TopicsActions,
): TopicRowActions {
    val feedback = LocalTouchFeedback.current

    fun select(run: () -> Unit) {
        feedback.play(FeedbackEvent.SELECT)
        run()
    }

    fun moveTo(to: Int): (() -> Unit)? = if (to in 0..last) ({ select { actions.onMove(topic.id, to) } }) else null
    return TopicRowActions(
        onToggle = { select { actions.onSetVisible(topic.id, it) } },
        onMoveUp = moveTo(index - 1),
        onMoveDown = moveTo(index + 1),
        onEdit = { actions.onEdit(topic.id) },
        onDelete = { actions.onRequestDelete(topic.id) },
    )
}

private val PreviewState =
    TopicsUiState(
        isLoading = false,
        topics =
            listOf(FeedTopic("own-00000000", null, "Linux", listOf("linux", "kernel"), visible = true)) +
                FeedTopic.Defaults,
    )

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun TopicsScreenPreview() {
    Code7Theme(dynamicColor = false) { TopicsScreen(PreviewState, TopicsActions()) }
}
