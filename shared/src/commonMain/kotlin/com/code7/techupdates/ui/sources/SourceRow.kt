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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.storiesOpenInReader
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_more
import com.code7.techupdates.resources.ic_open_external
import com.code7.techupdates.resources.ic_warning
import com.code7.techupdates.resources.sources_about_conversation
import com.code7.techupdates.resources.sources_about_eff
import com.code7.techupdates.resources.sources_about_hn
import com.code7.techupdates.resources.sources_about_lobsters
import com.code7.techupdates.resources.sources_about_lwn
import com.code7.techupdates.resources.sources_about_maker_news
import com.code7.techupdates.resources.sources_about_maker_notes
import com.code7.techupdates.resources.sources_about_nasa
import com.code7.techupdates.resources.sources_about_verge
import com.code7.techupdates.resources.sources_add_description
import com.code7.techupdates.resources.sources_add_site
import com.code7.techupdates.resources.sources_check_again
import com.code7.techupdates.resources.sources_check_readable
import com.code7.techupdates.resources.sources_check_unknown
import com.code7.techupdates.resources.sources_checking
import com.code7.techupdates.resources.sources_failing_never
import com.code7.techupdates.resources.sources_failing_since
import com.code7.techupdates.resources.sources_opens_outside
import com.code7.techupdates.resources.sources_options
import com.code7.techupdates.resources.sources_remove
import com.code7.techupdates.resources.sources_rename
import com.code7.techupdates.ui.components.Favicon
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val IconSize = 26.dp

/** What the bundled sites are about, by source id. */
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

/** A line under a site's name, after [icon] if it has one. */
@Composable
private fun Line(
    text: String,
    icon: DrawableResource? = null,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconTag: String = "",
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.padding(top = 2.dp).size(13.dp).testTag(iconTag),
            )
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun OpensOutsideLine(sourceId: String) {
    Line(
        stringResource(Res.string.sources_opens_outside),
        Res.drawable.ic_open_external,
        iconTag = "source-outside-$sourceId",
    )
}

/**
 * The line under a followed site's name. In this order: what "Check again" says, that it stopped updating (in the
 * error colour), that its stories open on its site, and what or where it is.
 */
@Composable
private fun StatusLine(
    item: SourceItem,
    nowEpochSec: Long,
) {
    val source = item.source
    val check = item.check
    val status = item.status
    when {
        check != null -> {
            Line(stringResource(check.text()))
        }

        item.isFailing() && status != null -> {
            val worked = status.lastSuccessAtEpochSec
            Line(
                if (worked == null) {
                    stringResource(Res.string.sources_failing_never)
                } else {
                    stringResource(Res.string.sources_failing_since, timeAgo(worked, nowEpochSec))
                },
                Res.drawable.ic_warning,
                MaterialTheme.colorScheme.error,
                "source-warning-${source.id}",
            )
        }

        !source.storiesOpenInReader -> {
            OpensOutsideLine(source.id)
        }

        source.kind == SourceKind.HN -> {
            Line(stringResource(Res.string.sources_about_hn))
        }

        else -> {
            // Only the maker's blogs keep their description once followed; any other site shows its address.
            val maker = StarterSources.makers.any { it.id == source.id }
            val about = StarterDescriptions[source.id].takeIf { maker }
            Line(about?.let { stringResource(it) } ?: domainOf(source.siteUrl))
        }
    }
}

private fun RowCheck.text(): StringResource =
    when (this) {
        RowCheck.CHECKING -> Res.string.sources_checking
        RowCheck.READABLE -> Res.string.sources_check_readable
        RowCheck.UNKNOWN -> Res.string.sources_check_unknown
    }

/** Icon, name, line, menu and switch; the whole row is one toggle, the menu a button of its own. */
@Composable
internal fun SourceRow(
    item: SourceItem,
    nowEpochSec: Long,
    actions: SourcesActions,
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
            StatusLine(item, nowEpochSec)
        }
        SiteMenu(source, actions)
        Switch(checked = source.enabled, onCheckedChange = null)
    }
}

/** A bundled site the user does not follow, with "Add". */
@Composable
internal fun SuggestedRow(
    source: Source,
    onAdd: (String) -> Unit,
) {
    val description = stringResource(Res.string.sources_add_description, source.name)
    Row(
        Modifier
            .testTag("source-${source.id}")
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(domainOf(source.siteUrl), source.name)
        Column(Modifier.weight(1f)) {
            Text(source.name, style = MaterialTheme.typography.titleSmall)
            val about =
                if (source.kind == SourceKind.HN) Res.string.sources_about_hn else StarterDescriptions[source.id]
            Line(about?.let { stringResource(it) } ?: domainOf(source.siteUrl))
            if (!source.storiesOpenInReader) OpensOutsideLine(source.id)
        }
        TextButton(
            onClick = { onAdd(source.id) },
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .testTag("source-add-${source.id}")
                    .semantics { contentDescription = description },
        ) {
            Text(stringResource(Res.string.sources_add_site))
        }
    }
}

@Composable
private fun SiteMenu(
    source: Source,
    actions: SourcesActions,
) {
    var open by remember { mutableStateOf(false) }
    // Hacker News is not checked, nor a site that opens on its own site whatever a check would say.
    val check =
        actions.onCheckAgain.takeIf {
            source.kind != SourceKind.HN && source.copy(readsInApp = null).storiesOpenInReader
        }

    fun choose(action: (String) -> Unit) {
        open = false
        action(source.id)
    }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp).testTag("source-menu-${source.id}")) {
            Icon(
                painterResource(Res.drawable.ic_more),
                stringResource(Res.string.sources_options, source.name),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (source.kind == SourceKind.CUSTOM) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.sources_rename)) },
                    onClick = { choose(actions.onRequestRename) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.sources_remove)) },
                onClick = { choose(actions.onRequestRemove) },
            )
            if (check != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.sources_check_again)) },
                    onClick = { choose(check) },
                )
            }
        }
    }
}
