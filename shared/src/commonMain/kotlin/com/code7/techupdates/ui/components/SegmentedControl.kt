package com.code7.techupdates.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.metaStrong

/** Each segment is a full touch target; the visible track is inset from it. */
private val TouchHeight = 48.dp
private val TrackInset = 5.dp
private val ThumbInset = 3.dp
private val TrackShape = RoundedCornerShape(12.dp)
private val ThumbShape = RoundedCornerShape(9.dp)

/**
 * Equal-width tabs with a sliding thumb; [badges] are optional counts shown after the labels and
 * [testIds] optional UI automation ids, both by tab index.
 */
@Composable
fun SegmentedControl(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: List<String?> = emptyList(),
    testIds: List<String> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(vertical = TrackInset)
                .background(colors.surfaceContainer, TrackShape)
                .padding(ThumbInset),
        ) {
            if (selected in items.indices) Thumb(selected, items.size)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchHeight)
                .padding(horizontal = ThumbInset)
                .selectableGroup(),
        ) {
            items.forEachIndexed { index, label ->
                Segment(
                    label = label,
                    badge = badges.getOrNull(index),
                    isSelected = index == selected,
                    onClick = { onSelect(index) },
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { testIds.getOrNull(index)?.let { testTag = it } },
                )
            }
        }
    }
}

@Composable
private fun Thumb(
    selected: Int,
    count: Int,
) {
    val reduceMotion = rememberReduceMotion()
    val position by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = if (reduceMotion) snap() else tween(Motion.THUMB_MILLIS, easing = Motion.ThumbEasing),
        label = "thumb",
    )
    val colors = MaterialTheme.colorScheme
    Spacer(
        Modifier
            .fillMaxWidth(1f / count)
            .fillMaxHeight()
            .graphicsLayer { translationX = position * size.width }
            .shadow(1.dp, ThumbShape)
            .background(colors.surfaceContainerLow, ThumbShape)
            .border(1.dp, colors.outlineVariant, ThumbShape),
    )
}

@Composable
private fun Segment(
    label: String,
    badge: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .heightIn(min = TouchHeight)
                .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 6.dp, vertical = TrackInset + ThumbInset),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (badge != null) {
            Spacer(Modifier.width(4.dp))
            Text(badge, style = MaterialTheme.typography.metaStrong, color = colors.primary, maxLines = 1)
        }
    }
}

@Preview
@Composable
private fun SegmentedControlPreview() {
    Code7Theme {
        Surface {
            Column(Modifier.padding(16.dp)) {
                SegmentedControl(listOf("Top", "Latest", "This week"), selected = 0, onSelect = {})
                SegmentedControl(
                    items = listOf("Read later", "Read"),
                    selected = 1,
                    onSelect = {},
                    badges = listOf("5", "12"),
                )
            }
        }
    }
}
