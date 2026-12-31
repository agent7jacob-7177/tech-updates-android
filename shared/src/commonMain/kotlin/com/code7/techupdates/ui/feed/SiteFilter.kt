package com.code7.techupdates.ui.feed

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_sites_all
import com.code7.techupdates.resources.feed_sites_chip
import com.code7.techupdates.resources.feed_sites_open
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_chevron_down
import com.code7.techupdates.ui.components.Favicon
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val TouchSize = 48.dp
private val ChipShape = RoundedCornerShape(9.dp)
private val ChipTextWidth = 160.dp

/** The chip row: the "Sites" filter, then the topics, which the sidebar holds in the Expanded layout. */
@Composable
internal fun FeedFilters(
    state: FeedUiState,
    actions: FeedActions,
    expanded: Boolean,
) {
    val siteFilter: (@Composable () -> Unit)? =
        if (state.showSiteFilter) {
            { SiteFilterChip(state.sites, state.sourceId, actions.onSelectSource) }
        } else {
            null
        }
    if (!expanded) {
        TopicChips(
            state.topicId,
            actions.onSelectTopic,
            topics = state.topics,
            onEdit = actions.onEditTopics,
            leading = siteFilter,
        )
    } else if (siteFilter != null) {
        Box(Modifier.padding(horizontal = 16.dp)) { siteFilter() }
    }
}

/**
 * The first chip of News: "Sites", or the name of the site the lists are narrowed to. It opens a sheet with the
 * sources that are on. Drawn from two of them on ([FeedUiState.showSiteFilter]).
 */
@Composable
internal fun SiteFilterChip(
    sites: List<SiteUi>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val label = sites.firstOrNull { it.id == selectedId }?.name ?: stringResource(Res.string.feed_sites_chip)
    Box(
        modifier =
            modifier
                .heightIn(min = TouchSize)
                .clip(ChipShape)
                .testTag("news-sites")
                .selectable(selected = selectedId.isNotEmpty(), role = Role.DropdownList) { open = true },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .border(1.dp, colors.primary, ChipShape)
                .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = ChipTextWidth),
            )
            Icon(
                painterResource(Res.drawable.ic_chevron_down),
                contentDescription = stringResource(Res.string.feed_sites_open),
                tint = colors.primary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
    if (open) {
        SiteSheet(
            sites = sites,
            selectedId = selectedId,
            onDismiss = { open = false },
            onSelect = {
                open = false
                onSelect(it)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteSheet(
    sites: List<SiteUi>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        SiteList(sites, selectedId, onSelect)
    }
}

/** What the sheet holds: "All sites", then one row per site. */
@Composable
internal fun SiteList(
    sites: List<SiteUi>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val feedback = LocalTouchFeedback.current
    val choose = { id: String ->
        if (id != selectedId) feedback.play(FeedbackEvent.SELECT)
        onSelect(id)
    }
    Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(bottom = 16.dp)) {
        Text(
            stringResource(Res.string.feed_sites_chip),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
        )
        SiteRow(stringResource(Res.string.feed_sites_all), null, selectedId.isEmpty(), "all") { choose("") }
        sites.forEach { site ->
            SiteRow(site.name, site, site.id == selectedId, site.id) { choose(site.id) }
        }
    }
}

@Composable
private fun SiteRow(
    label: String,
    site: SiteUi?,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .testTag("news-source-$tag")
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (site != null) Favicon("https://icons.duckduckgo.com/ip3/${site.domain}.ico", site.domain)
        }
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(
                painterResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
