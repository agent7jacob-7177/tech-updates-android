package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_edit
import com.code7.techupdates.resources.topics_edit
import com.code7.techupdates.resources.topics_edit_label
import com.code7.techupdates.ui.common.StayAtStart
import com.code7.techupdates.ui.feed.tagLabel
import com.code7.techupdates.ui.feed.tagRes
import com.code7.techupdates.ui.feed.testName
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.topicColor
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Minimum touch target; the visible chip is centred in it. */
private val TouchSize = 48.dp
private val ChipCorner = 9.dp
private val ChipShape = RoundedCornerShape(ChipCorner)
private val FadeWidth = 24.dp

/**
 * One scrolling row of topic filters: "All", the shown ones of [topics] in the user's order, then "Edit".
 * [selectedId] is a [FeedTopic.id], "" for "All". The chips are named `<testPrefix>-topic-<name>` (an own topic's
 * name is its id) and `<testPrefix>-topics-edit` for UI automation. While [topics] is null (being read) only
 * "All" is there, so that the row keeps its height and nothing in it moves.
 */
@Composable
fun TopicChips(
    selectedId: String,
    onSelect: (String) -> Unit,
    testPrefix: String = "news",
    topics: List<FeedTopic>? = FeedTopic.Defaults,
    onEdit: () -> Unit = {},
    /** A first chip that is not a topic, such as News' "Sites" filter. */
    leading: (@Composable () -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    // The "Sites" chip comes once the sources are read, after the first frame.
    StayAtStart(listState, leading != null)
    val shown = topics.orEmpty().filter { it.visible }
    // -1 for "All", which is just before them.
    val place = shown.indexOfFirst { it.id == selectedId }
    KeepChosenInSight(
        listState,
        choice = if (topics == null) null else "$selectedId $place",
        index = place + if (leading == null) 1 else 2,
        margin = FadeWidth,
    )
    val feedback = LocalTouchFeedback.current
    ChipRow(listState) {
        if (leading != null) item(key = "leading") { leading() }
        item(key = "all") {
            Chip(
                label = stringResource(Topic.ALL.tagRes),
                isSelected = selectedId == Topic.ALL.id,
                onClick = {
                    if (selectedId != Topic.ALL.id) feedback.play(FeedbackEvent.SELECT)
                    onSelect(Topic.ALL.id)
                },
                modifier = Modifier.testTag("$testPrefix-topic-all"),
            )
        }
        items(shown, key = { it.id }) { topic ->
            Chip(
                label = topic.tagLabel(),
                isSelected = topic.id == selectedId,
                onClick = {
                    if (topic.id != selectedId) feedback.play(FeedbackEvent.SELECT)
                    onSelect(topic.id)
                },
                dot = MaterialTheme.colorScheme.topicColor(topic),
                modifier = Modifier.testTag("$testPrefix-topic-${topic.testName}"),
            )
        }
        if (topics != null) {
            item(key = "edit") { EditChip(onEdit, Modifier.testTag("$testPrefix-topics-edit")) }
        }
    }
}

/** The dashed chip at the end of the row: opens the Topics screen. */
@Composable
private fun EditChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier =
            modifier
                .heightIn(min = TouchSize)
                .clip(ChipShape)
                .clickable(
                    onClickLabel = stringResource(Res.string.topics_edit_label),
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .widthIn(min = TouchSize)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(ChipCorner.toPx()),
                            style = Stroke(width = stroke, pathEffect = dash),
                        )
                    }.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(Res.drawable.ic_edit),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(Res.string.topics_edit),
                style = MaterialTheme.typography.labelMedium,
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun ChipRow(
    listState: LazyListState,
    content: LazyListScope.() -> Unit,
) {
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .selectableGroup()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Fades out the cut-off chip while there is more to scroll to.
                    if (listState.canScrollForward) {
                        drawRect(
                            brush =
                                Brush.horizontalGradient(
                                    listOf(Color.Black, Color.Transparent),
                                    startX = size.width - FadeWidth.toPx(),
                                    endX = size.width,
                                ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        content = content,
    )
}

@Composable
private fun Chip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .heightIn(min = TouchSize)
                .clip(ChipShape)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .widthIn(min = TouchSize)
                    .background(if (isSelected) colors.onSurface else Color.Transparent, ChipShape)
                    .border(1.dp, if (isSelected) colors.onSurface else colors.outlineVariant, ChipShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dot != null) Spacer(Modifier.size(7.dp).background(dot, CircleShape))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) colors.surface else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Preview
@Composable
private fun TopicChipsPreview() {
    Code7Theme { Surface { TopicChips(selectedId = "AI", onSelect = {}) } }
}
