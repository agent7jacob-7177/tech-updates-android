package com.code7.techupdates.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.metaStrong

/** Each segment is a full touch target; the visible track is inset from it. */
private val TouchHeight = 48.dp
private val TrackInset = 5.dp
private val ThumbInset = 3.dp
private val TrackShape = RoundedCornerShape(12.dp)
private val ThumbShape = RoundedCornerShape(9.dp)

/** From this many tabs on, labels that do not fit get smaller, and then go to two rows. */
private const val CROWDED = 3
private val CrowdedFontSize = 12.5.sp
private val SegmentPadding = 6.dp
private val CrowdedPadding = 3.dp

/**
 * Equal-width tabs with a sliding thumb; [badges] are optional counts shown after the labels and
 * [testIds] optional UI automation ids, both by tab index. When three or more labels do not fit side by side
 * (a narrow window, a large font) they are set smaller and, if still too wide, two to a row, so that none is
 * cut off.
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
    val normal = MaterialTheme.typography.labelLarge
    val track: @Composable (Int, Boolean, Modifier) -> Unit = { columns, small, trackModifier ->
        Track(columns, items.size, selected, trackModifier) { index, segment ->
            Segment(
                label = items[index],
                style = if (small) normal.copy(fontSize = CrowdedFontSize) else normal,
                padding = if (small) CrowdedPadding else SegmentPadding,
                badge = badges.getOrNull(index),
                isSelected = index == selected,
                onClick = { onSelect(index) },
                modifier = segment.semantics { testIds.getOrNull(index)?.let { testTag = it } },
            )
        }
    }
    if (items.size < CROWDED) {
        track(items.size, false, modifier)
        return
    }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val segment = (maxWidth - ThumbInset * 2) / items.size
        val density = LocalDensity.current

        fun fits(
            style: TextStyle,
            padding: Dp,
        ): Boolean {
            val room = with(density) { (segment - padding * 2).toPx() }
            return items.all { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= room }
        }
        when {
            fits(normal, SegmentPadding) -> track(items.size, false, Modifier)
            fits(normal.copy(fontSize = CrowdedFontSize), CrowdedPadding) -> track(items.size, true, Modifier)
            else -> track(2, true, Modifier)
        }
    }
}

/** The track, the thumb and [count] segments, [columns] to a row. */
@Composable
private fun Track(
    columns: Int,
    count: Int,
    selected: Int,
    modifier: Modifier,
    segment: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val rows = (count + columns - 1) / columns
    Box(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(vertical = TrackInset)
                .background(colors.surfaceContainer, TrackShape),
        )
        // Over the rows rather than inside the track, so that each row's thumb is centred on its labels.
        Box(Modifier.fillMaxSize().padding(horizontal = ThumbInset)) {
            if (selected in 0 until count) Thumb(selected % columns, selected / columns, columns, rows)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = ThumbInset).selectableGroup()) {
            List(count) { it }.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().heightIn(min = TouchHeight)) {
                    row.forEach { index -> segment(index, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Thumb(
    column: Int,
    row: Int,
    columns: Int,
    rows: Int,
) {
    val reduceMotion = rememberReduceMotion()
    val spec: AnimationSpec<Float> =
        if (reduceMotion) snap() else tween(Motion.THUMB_MILLIS, easing = Motion.ThumbEasing)
    val x by animateFloatAsState(targetValue = column.toFloat(), animationSpec = spec, label = "thumb")
    val y by animateFloatAsState(targetValue = row.toFloat(), animationSpec = spec, label = "thumbRow")
    val colors = MaterialTheme.colorScheme
    Spacer(
        Modifier
            .fillMaxWidth(1f / columns)
            .fillMaxHeight(1f / rows)
            .graphicsLayer {
                translationX = x * size.width
                translationY = y * size.height
            }.padding(vertical = TrackInset + ThumbInset)
            .shadow(1.dp, ThumbShape)
            .background(colors.surfaceContainerLow, ThumbShape)
            .border(1.dp, colors.outlineVariant, ThumbShape),
    )
}

@Composable
private fun Segment(
    label: String,
    style: TextStyle,
    padding: Dp,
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
                .padding(horizontal = padding, vertical = TrackInset + ThumbInset),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = style,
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
