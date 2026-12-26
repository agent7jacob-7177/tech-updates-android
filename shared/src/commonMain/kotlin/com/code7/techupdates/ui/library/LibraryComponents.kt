package com.code7.techupdates.ui.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_delete
import com.code7.techupdates.resources.library_cancel
import com.code7.techupdates.resources.library_clear_confirm
import com.code7.techupdates.resources.library_clear_message
import com.code7.techupdates.resources.library_clear_title
import com.code7.techupdates.resources.library_mark_read
import com.code7.techupdates.resources.library_remove
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.SwipeAction
import com.code7.techupdates.ui.components.SwipeActions
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.theme.readAction
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Swipe left to remove; in "Read later", swipe right to mark as read. */
@Composable
internal fun SwipeableCard(
    card: StoryCardUi,
    index: Int,
    nowEpochSec: Long,
    canMarkRead: Boolean,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    SwipeActions(
        onSwipeStart = { actions.onMarkRead(card.story) },
        onSwipeEnd = { actions.onRemove(card.story) },
        startAction = if (canMarkRead) markReadAction() else null,
        endAction = removeAction(),
        modifier = modifier,
    ) {
        StoryRow(
            card = card,
            nowEpochSec = nowEpochSec,
            onOpen = { actions.onOpen(card.story, card.opensInReader) },
            onOpenComments = { actions.onOpenComments(card.story) },
            onToggleLater = { actions.onToggleLater(card.story) },
            modifier = Modifier.riseIn(index),
            // "Read later" rows can be marked read; "Read" rows cannot.
            testId = "${if (canMarkRead) "later" else "read"}-item-$index",
        )
    }
}

@Composable
private fun markReadAction() =
    SwipeAction(
        label = stringResource(Res.string.library_mark_read),
        icon = Res.drawable.ic_check,
        // Same teal as "Mark read" in the feed.
        container = MaterialTheme.colorScheme.readAction,
        content = Color.White,
    )

@Composable
private fun removeAction() =
    SwipeAction(
        label = stringResource(Res.string.library_remove),
        icon = Res.drawable.ic_delete,
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
    )

@Composable
internal fun ClearHistoryDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.library_clear_title)) },
        text = { Text(pluralStringResource(Res.plurals.library_clear_message, count, count)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.library_clear_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.library_cancel)) } },
    )
}
