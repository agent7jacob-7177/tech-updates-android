package com.code7.techupdates.ui.comments

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.ReportDraft
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_block
import com.code7.techupdates.resources.comments_hide
import com.code7.techupdates.resources.comments_menu
import com.code7.techupdates.resources.comments_report
import com.code7.techupdates.resources.comments_report_email
import com.code7.techupdates.resources.comments_report_flag
import com.code7.techupdates.resources.comments_report_message
import com.code7.techupdates.resources.comments_report_title
import com.code7.techupdates.resources.ic_more
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val MenuButtonSize = 48.dp

/** The comment's "⋮" button with its menu: Report, Hide, and Block <author> (App Store guideline 1.2). */
@Composable
internal fun CommentMenuButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    author: String?,
    onReport: () -> Unit,
    onHide: () -> Unit,
    onBlock: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        IconButton(
            onClick = { onExpandedChange(true) },
            modifier = Modifier.size(MenuButtonSize).testTag("comment-menu-button"),
        ) {
            Icon(
                painterResource(Res.drawable.ic_more),
                stringResource(Res.string.comments_menu),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            CommentMenuItems(
                author = author,
                onReport = {
                    onExpandedChange(false)
                    onReport()
                },
                onHide = {
                    onExpandedChange(false)
                    onHide()
                },
                onBlock = {
                    onExpandedChange(false)
                    onBlock(it)
                },
            )
        }
    }
}

/** The menu entries; "Block" is left out for a comment without an author. */
@Composable
internal fun ColumnScope.CommentMenuItems(
    author: String?,
    onReport: () -> Unit,
    onHide: () -> Unit,
    onBlock: (String) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(Res.string.comments_report)) },
        onClick = onReport,
        modifier = Modifier.testTag("comment-menu-report"),
    )
    DropdownMenuItem(
        text = { Text(stringResource(Res.string.comments_hide)) },
        onClick = onHide,
        modifier = Modifier.testTag("comment-menu-hide"),
    )
    if (author != null) {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.comments_block, author)) },
            onClick = { onBlock(author) },
            modifier = Modifier.testTag("comment-menu-block"),
        )
    }
}

/** "Report comment": e-mail a report to support, or flag the comment on Hacker News. */
@Composable
internal fun ReportDialog(
    draft: ReportDraft,
    onEmail: (ReportDraft) -> Unit,
    onFlag: (ReportDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.comments_report_title)) },
        text = { Text(stringResource(Res.string.comments_report_message)) },
        confirmButton = {
            TextButton(onClick = { onEmail(draft) }, modifier = Modifier.testTag("report-email")) {
                Text(stringResource(Res.string.comments_report_email))
            }
        },
        dismissButton = {
            TextButton(onClick = { onFlag(draft) }, modifier = Modifier.testTag("report-flag")) {
                Text(stringResource(Res.string.comments_report_flag))
            }
        },
    )
}
