package com.code7.techupdates.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_delete
import com.code7.techupdates.resources.ic_more
import com.code7.techupdates.resources.topics_delete
import com.code7.techupdates.resources.topics_edit
import com.code7.techupdates.resources.topics_move_down
import com.code7.techupdates.resources.topics_move_up
import com.code7.techupdates.resources.topics_names_separator
import com.code7.techupdates.resources.topics_options
import com.code7.techupdates.ui.feed.rowLabel
import com.code7.techupdates.ui.theme.topicColor
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** How strong the dot of a hidden topic is. */
private const val DIMMED = 0.45f

/** What a row can do; a move is null at that end of the list. */
internal data class TopicRowActions(
    val onToggle: (visible: Boolean) -> Unit,
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * Handle, dot, name, keywords (own topics), menu and switch. The row is one switch for accessibility, with the moves
 * as its custom actions; the handle is for touch only ([dragHandles]).
 */
@Composable
internal fun TopicRow(
    topic: FeedTopic,
    actions: TopicRowActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val name = topic.rowLabel()
    val moveUp = stringResource(Res.string.topics_move_up)
    val moveDown = stringResource(Res.string.topics_move_down)
    Row(
        modifier
            .testTag("topic-${topic.id}")
            .semantics {
                customActions =
                    listOfNotNull(
                        actions.onMoveUp?.let { action(moveUp, it) },
                        actions.onMoveDown?.let { action(moveDown, it) },
                    )
            }.toggleable(value = topic.visible, role = Role.Switch, onValueChange = actions.onToggle)
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(HandleWidth).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Icon(
                HandleIcon,
                contentDescription = null,
                tint = colors.outline,
                modifier = Modifier.size(20.dp).testTag("topic-handle-${topic.id}"),
            )
        }
        val dot = colors.topicColor(topic)
        Spacer(
            Modifier
                .size(9.dp)
                .background(if (topic.visible) dot else dot.copy(alpha = DIMMED), CircleShape),
        )
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 9.dp, bottom = 9.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                color = if (topic.visible) colors.onSurface else colors.onSurfaceVariant,
            )
            if (topic.builtIn == null) {
                Text(
                    topic.keywords.joinToString(stringResource(Res.string.topics_names_separator)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        TopicMenu(topic, name, actions)
        Switch(checked = topic.visible, onCheckedChange = null)
    }
}

private fun action(
    label: String,
    run: () -> Unit,
) = CustomAccessibilityAction(label) {
    run()
    true
}

@Composable
private fun TopicMenu(
    topic: FeedTopic,
    name: String,
    actions: TopicRowActions,
) {
    var open by remember { mutableStateOf(false) }

    fun choose(action: () -> Unit) {
        open = false
        action()
    }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp).testTag("topic-menu-${topic.id}")) {
            Icon(
                painterResource(Res.drawable.ic_more),
                stringResource(Res.string.topics_options, name),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val own = topic.builtIn == null
            if (own) {
                MenuItem(stringResource(Res.string.topics_edit), rememberVectorPainter(PencilIcon), "topic-edit") {
                    choose(actions.onEdit)
                }
            }
            MenuItem(
                stringResource(Res.string.topics_move_up),
                rememberVectorPainter(UpIcon),
                "topic-up",
                enabled = actions.onMoveUp != null,
            ) { choose { actions.onMoveUp?.invoke() } }
            MenuItem(
                stringResource(Res.string.topics_move_down),
                rememberVectorPainter(DownIcon),
                "topic-down",
                enabled = actions.onMoveDown != null,
            ) { choose { actions.onMoveDown?.invoke() } }
            if (own) {
                MenuItem(
                    stringResource(Res.string.topics_delete),
                    painterResource(Res.drawable.ic_delete),
                    "topic-delete",
                    destructive = true,
                ) { choose(actions.onDelete) }
            }
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    icon: Painter,
    tag: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val error = MaterialTheme.colorScheme.error
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        onClick = onClick,
        enabled = enabled,
        colors =
            if (destructive) {
                MenuDefaults.itemColors(textColor = error, leadingIconColor = error)
            } else {
                MenuDefaults.itemColors()
            },
        modifier = Modifier.testTag(tag),
    )
}
