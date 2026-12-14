package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.settings_blocked_close
import com.code7.techupdates.resources.settings_blocked_empty
import com.code7.techupdates.resources.settings_blocked_row
import com.code7.techupdates.resources.settings_blocked_row_summary
import com.code7.techupdates.resources.settings_blocked_row_summary_none
import com.code7.techupdates.resources.settings_blocked_title
import com.code7.techupdates.resources.settings_section_comments
import com.code7.techupdates.resources.settings_unblock
import com.code7.techupdates.resources.settings_unblock_description
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CommentsSection(
    blockedCount: Int,
    onOpenBlocked: () -> Unit,
) {
    SectionLabel(stringResource(Res.string.settings_section_comments))
    SettingsCard(CardIndex.COMMENTS) {
        SettingsRow(
            title = stringResource(Res.string.settings_blocked_row),
            summary =
                if (blockedCount == 0) {
                    stringResource(Res.string.settings_blocked_row_summary_none)
                } else {
                    pluralStringResource(Res.plurals.settings_blocked_row_summary, blockedCount, blockedCount)
                },
            modifier = Modifier.testTag("settings-blocked").clickable(role = Role.Button, onClick = onOpenBlocked),
        ) {
            RowIcon(rememberVectorPainter(ChevronIcon))
        }
    }
}

/** The blocked authors, each with "Unblock". */
@Composable
internal fun BlockedUsersDialog(
    authors: List<String>,
    actions: SettingsActions,
) {
    AlertDialog(
        onDismissRequest = actions.onCloseBlocked,
        title = { Text(stringResource(Res.string.settings_blocked_title)) },
        text = {
            if (authors.isEmpty()) {
                Text(stringResource(Res.string.settings_blocked_empty))
            } else {
                LazyColumn {
                    items(authors, key = { it }) { author -> BlockedUserRow(author, actions.onUnblock) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onCloseBlocked) { Text(stringResource(Res.string.settings_blocked_close)) }
        },
    )
}

@Composable
private fun BlockedUserRow(
    author: String,
    onUnblock: (String) -> Unit,
) {
    val description = stringResource(Res.string.settings_unblock_description, author)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            author,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onUnblock(author) },
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings-unblock-$author")
                    .semantics { contentDescription = description },
        ) {
            Text(stringResource(Res.string.settings_unblock))
        }
    }
}
