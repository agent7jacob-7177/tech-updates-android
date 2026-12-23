package com.code7.techupdates.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.card_remove_later
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val RowTouchSize = 48.dp

/**
 * Makes the content at least [RowTouchSize] in both directions without taking that space in the row: it
 * overflows sideways, upwards, and down into the row's [bottomInset] (never into the next row). The row
 * is made at most [maxHeight] taller by it.
 */
internal fun Modifier.touchTarget(
    bottomInset: Dp,
    maxHeight: Dp = Dp.Infinity,
) = layout { measurable, _ ->
    val inset = bottomInset.roundToPx()
    val width = measurable.maxIntrinsicWidth(Constraints.Infinity)
    val height =
        minOf(measurable.maxIntrinsicHeight(Constraints.Infinity) - inset, maxHeight.roundToPx().coerceAtLeast(0))
    val min = RowTouchSize.roundToPx()
    val placeable = measurable.measure(Constraints(minWidth = min, minHeight = min))
    layout(width, height) {
        placeable.place((width - placeable.width) / 2, height + inset - placeable.height)
    }
}

@Composable
internal fun BookmarkToggle(
    isSaved: Boolean,
    onToggle: () -> Unit,
    iconTop: Dp,
    testId: String?,
) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(RowTouchSize)
                .toggleable(
                    value = isSaved,
                    interactionSource = interactions,
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                ).semantics { if (testId != null) testTag = testId },
        contentAlignment = Alignment.TopCenter,
    ) {
        Icon(
            painter = painterResource(if (isSaved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark),
            contentDescription =
                stringResource(if (isSaved) Res.string.card_remove_later else Res.string.card_read_later),
            tint = with(MaterialTheme.colorScheme) { if (isSaved) primary else outline },
            modifier = Modifier.padding(top = iconTop).size(18.dp),
        )
    }
}

/**
 * Comfortable: the bookmark at the end of the metadata line, with a 48dp touch target that does not make the
 * line taller and, like the comments button's, stays inside the row (never reaches the next row's).
 */
@Composable
internal fun BookmarkOnMetaLine(
    isSaved: Boolean,
    onToggle: () -> Unit,
    bottomInset: Dp,
    testId: String?,
) {
    val interactions = remember { MutableInteractionSource() }
    // The icon is centred on the line the target is reported on.
    val iconBottom = BookmarkLine.ReportedHeight / 2 + bottomInset - BookmarkLine.IconSize / 2
    Box(
        modifier =
            Modifier
                .touchTarget(bottomInset, maxHeight = BookmarkLine.ReportedHeight)
                .clip(RoundedCornerShape(RowTouchSize / 2))
                .toggleable(
                    value = isSaved,
                    interactionSource = interactions,
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                ).semantics { if (testId != null) testTag = testId },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Icon(
            painter = painterResource(if (isSaved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark),
            contentDescription =
                stringResource(if (isSaved) Res.string.card_remove_later else Res.string.card_read_later),
            tint = with(MaterialTheme.colorScheme) { if (isSaved) primary else outline },
            modifier = Modifier.padding(bottom = iconBottom).size(BookmarkLine.IconSize),
        )
    }
}

private object BookmarkLine {
    val IconSize = 18.dp

    /** At most the height of the metadata text, so the bookmark never makes the line taller. */
    val ReportedHeight = 12.dp
}
