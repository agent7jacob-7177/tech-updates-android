package com.code7.techupdates.ui.comments

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_hidden
import com.code7.techupdates.resources.comments_show
import com.code7.techupdates.ui.theme.metaStrong
import org.jetbrains.compose.resources.stringResource

/** A comment the user hid: one line with "Show". */
@Composable
internal fun HiddenRow(onShow: () -> Unit) {
    PlaceholderRow(stringResource(Res.string.comments_hidden)) {
        TextButton(onClick = onShow, modifier = Modifier.heightIn(min = MenuButtonSize).testTag("comment-show")) {
            Text(stringResource(Res.string.comments_show))
        }
    }
}

/** A hidden or blocked comment, folded into one line. */
@Composable
internal fun PlaceholderRow(
    text: String,
    action: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.heightIn(min = MenuButtonSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.metaStrong,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

/**
 * What a comment row does when touched: a tap folds its replies ([foldLabel] is its accessibility label, null when
 * there is nothing to fold) and a long press opens its menu ([menuLabel], null when there is no menu).
 */
internal fun Modifier.commentClicks(
    foldLabel: String?,
    menuLabel: String?,
    onFold: () -> Unit,
    onMenu: () -> Unit,
): Modifier =
    if (foldLabel == null && menuLabel == null) {
        this
    } else {
        combinedClickable(
            onClickLabel = foldLabel,
            role = if (foldLabel != null) Role.Button else null,
            onLongClickLabel = menuLabel,
            onLongClick = if (menuLabel != null) onMenu else null,
            onClick = { if (foldLabel != null) onFold() },
        )
    }
