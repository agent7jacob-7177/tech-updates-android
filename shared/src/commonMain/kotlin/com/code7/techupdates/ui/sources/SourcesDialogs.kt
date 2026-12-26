package com.code7.techupdates.ui.sources

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.cappedName
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.sources_cancel
import com.code7.techupdates.resources.sources_remove
import com.code7.techupdates.resources.sources_remove_message_added
import com.code7.techupdates.resources.sources_remove_message_bundled
import com.code7.techupdates.resources.sources_remove_message_hn
import com.code7.techupdates.resources.sources_remove_title
import com.code7.techupdates.resources.sources_rename_confirm
import com.code7.techupdates.resources.sources_rename_label
import com.code7.techupdates.resources.sources_rename_title
import com.code7.techupdates.ui.theme.hot
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RenameDialog(
    item: SourceItem,
    actions: SourcesActions,
) {
    var name by rememberSaveable(item.source.id) { mutableStateOf(item.source.name) }
    AlertDialog(
        onDismissRequest = actions.onDismissDialog,
        title = { Text(stringResource(Res.string.sources_rename_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = cappedName(it) },
                label = { Text(stringResource(Res.string.sources_rename_label)) },
                singleLine = true,
                modifier = Modifier.testTag("source-name"),
            )
        },
        confirmButton = {
            TextButton(onClick = { actions.onRename(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(Res.string.sources_rename_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissDialog) { Text(stringResource(Res.string.sources_cancel)) }
        },
    )
}

@Composable
internal fun RemoveDialog(
    item: SourceItem,
    actions: SourcesActions,
) {
    val message =
        when (item.source.kind) {
            SourceKind.HN -> Res.string.sources_remove_message_hn
            SourceKind.STARTER -> Res.string.sources_remove_message_bundled
            SourceKind.CUSTOM -> Res.string.sources_remove_message_added
        }
    AlertDialog(
        onDismissRequest = actions.onDismissDialog,
        title = { Text(stringResource(Res.string.sources_remove_title, item.source.name)) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmRemove) {
                Text(stringResource(Res.string.sources_remove), color = MaterialTheme.colorScheme.hot)
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissDialog) {
                Text(stringResource(Res.string.sources_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
