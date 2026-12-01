package com.code7.techupdates.ui.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.code7.techupdates.R
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.SwipeAction
import com.code7.techupdates.ui.components.SwipeActions
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.theme.readAction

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
            onOpen = { actions.onOpen(card.story) },
            onOpenComments = { actions.onOpenComments(card.story) },
            onToggleLater = { actions.onToggleLater(card.story) },
            modifier = Modifier.riseIn(index),
        )
    }
}

@Composable
private fun markReadAction() =
    SwipeAction(
        label = stringResource(R.string.library_mark_read),
        icon = R.drawable.ic_check,
        // Same teal as "Mark read" in the feed.
        container = MaterialTheme.colorScheme.readAction,
        content = Color.White,
    )

@Composable
private fun removeAction() =
    SwipeAction(
        label = stringResource(R.string.library_remove),
        icon = R.drawable.ic_delete,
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
        title = { Text(stringResource(R.string.library_clear_title)) },
        text = { Text(pluralStringResource(R.plurals.library_clear_message, count, count)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.library_clear_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_cancel)) } },
    )
}
