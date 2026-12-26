package com.code7.techupdates.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_more
import com.code7.techupdates.resources.ic_warning
import com.code7.techupdates.resources.sources_about_conversation
import com.code7.techupdates.resources.sources_about_eff
import com.code7.techupdates.resources.sources_about_lobsters
import com.code7.techupdates.resources.sources_about_lwn
import com.code7.techupdates.resources.sources_about_maker_news
import com.code7.techupdates.resources.sources_about_maker_notes
import com.code7.techupdates.resources.sources_about_nasa
import com.code7.techupdates.resources.sources_about_verge
import com.code7.techupdates.resources.sources_failing_never
import com.code7.techupdates.resources.sources_failing_since
import com.code7.techupdates.resources.sources_hn_alone
import com.code7.techupdates.resources.sources_hn_off
import com.code7.techupdates.resources.sources_hn_on
import com.code7.techupdates.resources.sources_options
import com.code7.techupdates.resources.sources_remove
import com.code7.techupdates.resources.sources_rename
import com.code7.techupdates.ui.components.Favicon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val IconSize = 26.dp

/** What the starter sites are about, by source id. */
private val StarterDescriptions =
    mapOf(
        "jacobbennyjohn" to Res.string.sources_about_maker_notes,
        "agent7" to Res.string.sources_about_maker_news,
        "verge" to Res.string.sources_about_verge,
        "lobsters" to Res.string.sources_about_lobsters,
        "lwn" to Res.string.sources_about_lwn,
        "eff" to Res.string.sources_about_eff,
        "conversation" to Res.string.sources_about_conversation,
        "nasa" to Res.string.sources_about_nasa,
    )

/** The site's icon (the icon service; the first letter of [name] until it loads). */
@Composable
internal fun SiteIcon(
    domain: String,
    name: String,
) {
    Favicon("https://icons.duckduckgo.com/ip3/$domain.ico", name, Modifier.size(IconSize))
}

private fun SourceItem.isFailing() = source.enabled && status?.failing == true

/** The line under a source's name; a failing one is in the error colour, after a warning icon. */
@Composable
private fun StatusLine(
    item: SourceItem,
    nowEpochSec: Long,
    hasMySites: Boolean,
) {
    val failing = item.isFailing()
    val color = MaterialTheme.colorScheme.run { if (failing) error else onSurfaceVariant }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (failing) {
            Icon(
                painterResource(Res.drawable.ic_warning),
                contentDescription = null,
                tint = color,
                modifier = Modifier.padding(top = 2.dp).size(13.dp).testTag("source-warning-${item.source.id}"),
            )
        }
        Text(description(item, nowEpochSec, hasMySites), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** The text of [StatusLine]. */
@Composable
private fun description(
    item: SourceItem,
    nowEpochSec: Long,
    hasMySites: Boolean,
): String {
    val source = item.source
    val status = item.status
    return when {
        source.kind == SourceKind.HN && !source.enabled -> {
            stringResource(Res.string.sources_hn_off)
        }

        item.isFailing() && status != null -> {
            val worked = status.lastSuccessAtEpochSec
            if (worked == null) {
                stringResource(Res.string.sources_failing_never)
            } else {
                stringResource(Res.string.sources_failing_since, timeAgo(worked, nowEpochSec))
            }
        }

        source.kind == SourceKind.HN -> {
            stringResource(if (hasMySites) Res.string.sources_hn_on else Res.string.sources_hn_alone)
        }

        else -> {
            StarterDescriptions[source.id]?.let { stringResource(it) } ?: domainOf(source.siteUrl)
        }
    }
}

/**
 * Icon, name, description and switch; the whole row is one toggle. An added site also has its menu,
 * which is a button of its own.
 */
@Composable
internal fun SourceRow(
    item: SourceItem,
    nowEpochSec: Long,
    actions: SourcesActions,
    hasMySites: Boolean,
) {
    val source = item.source
    Row(
        Modifier
            .testTag("source-${source.id}")
            .toggleable(
                value = source.enabled,
                role = Role.Switch,
                onValueChange = { actions.onToggle(source.id, it) },
            ).fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(domainOf(source.siteUrl), source.name)
        Column(Modifier.weight(1f)) {
            Text(source.name, style = MaterialTheme.typography.titleSmall)
            StatusLine(item, nowEpochSec, hasMySites)
        }
        if (source.kind == SourceKind.CUSTOM) SiteMenu(source.id, source.name, actions)
        Switch(checked = source.enabled, onCheckedChange = null)
    }
}

@Composable
private fun SiteMenu(
    sourceId: String,
    name: String,
    actions: SourcesActions,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp).testTag("source-menu-$sourceId")) {
            Icon(
                painterResource(Res.drawable.ic_more),
                stringResource(Res.string.sources_options, name),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.sources_rename)) },
                onClick = {
                    open = false
                    actions.onRequestRename(sourceId)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.sources_remove)) },
                onClick = {
                    open = false
                    actions.onRequestRemove(sourceId)
                },
            )
        }
    }
}
