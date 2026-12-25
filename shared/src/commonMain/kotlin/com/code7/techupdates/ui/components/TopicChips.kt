package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.mysites_chip_all
import com.code7.techupdates.ui.feed.SourceChipUi
import com.code7.techupdates.ui.feed.tagRes
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.topicColor
import org.jetbrains.compose.resources.stringResource

/** Minimum touch target; the visible chip is centred in it. */
private val TouchSize = 48.dp
private val ChipShape = RoundedCornerShape(9.dp)
private val FadeWidth = 24.dp

/**
 * One scrolling row of topic filters; [selectedId] is a [Topic.id]. The chips are named
 * `<testPrefix>-topic-<name>` for UI automation.
 */
@Composable
fun TopicChips(
    selectedId: String,
    onSelect: (String) -> Unit,
    testPrefix: String = "news",
) {
    val listState = rememberLazyListState()
    ChipRow(listState) {
        items(Topic.entries, key = { it.name }) { topic ->
            Chip(
                label = stringResource(topic.tagRes),
                isSelected = topic.id == selectedId,
                onClick = { onSelect(topic.id) },
                dot = if (topic == Topic.ALL) null else MaterialTheme.colorScheme.topicColor(topic),
                modifier = Modifier.testTag("$testPrefix-topic-${topic.name.lowercase()}"),
            )
        }
    }
}

/** The chips of "My sites": "All" (the id ""), then one per source; named `news-source-<id>` / `news-source-all`. */
@Composable
internal fun SourceChips(
    sources: List<SourceChipUi>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val all = SourceChipUi("", stringResource(Res.string.mysites_chip_all))
    ChipRow(listState) {
        items(listOf(all) + sources, key = { it.id }) { source ->
            Chip(
                label = source.name,
                isSelected = source.id == selectedId,
                onClick = { onSelect(source.id) },
                modifier = Modifier.testTag("news-source-${source.id.ifEmpty { "all" }}"),
            )
        }
    }
}

@Composable
private fun ChipRow(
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
