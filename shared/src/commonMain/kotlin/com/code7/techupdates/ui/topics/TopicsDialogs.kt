package com.code7.techupdates.ui.topics

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_cancel
import com.code7.techupdates.resources.topics_delete
import com.code7.techupdates.resources.topics_delete_message
import com.code7.techupdates.resources.topics_delete_title
import com.code7.techupdates.resources.topics_reset
import com.code7.techupdates.resources.topics_reset_message
import com.code7.techupdates.resources.topics_reset_title
import com.code7.techupdates.ui.feed.rowLabel
import com.code7.techupdates.ui.theme.hot
import org.jetbrains.compose.resources.stringResource

/** A question before something that cannot be undone, with the look of the dialogs of Sources. */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("topics-confirm")) {
                Text(confirm, color = MaterialTheme.colorScheme.hot)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("topics-cancel")) {
                Text(stringResource(Res.string.topics_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
internal fun TopicsDialogs(
    state: TopicsUiState,
    actions: TopicsActions,
    onConfirmReset: () -> Unit,
) {
    state.deleting?.let { topic ->
        ConfirmDialog(
            title = stringResource(Res.string.topics_delete_title, topic.rowLabel()),
            message = stringResource(Res.string.topics_delete_message),
            confirm = stringResource(Res.string.topics_delete),
            onConfirm = actions.onConfirmDelete,
            onDismiss = actions.onDismissDialog,
        )
    }
    if (state.confirmingReset) {
        ConfirmDialog(
            title = stringResource(Res.string.topics_reset_title),
            message = stringResource(Res.string.topics_reset_message),
            confirm = stringResource(Res.string.topics_reset),
            onConfirm = onConfirmReset,
            onDismiss = actions.onDismissDialog,
        )
    }
}
