package com.code7.techupdates.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.add_source_anyway
import com.code7.techupdates.resources.add_source_confirm
import com.code7.techupdates.resources.add_source_find
import com.code7.techupdates.resources.add_source_found
import com.code7.techupdates.resources.add_source_latest
import com.code7.techupdates.resources.add_source_searching
import com.code7.techupdates.resources.add_source_summary
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.ui.settings.CardDivider
import com.code7.techupdates.ui.settings.SettingsCard
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val ButtonShape = RoundedCornerShape(14.dp)

@Composable
internal fun LookupContent(
    state: AddSourceUiState,
    canFind: Boolean,
    onFind: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
) {
    when (val lookup = state.lookup) {
        Lookup.Idle -> {
            WideButton(stringResource(Res.string.add_source_find), "add-source-find", canFind, onFind)
        }

        Lookup.Searching -> {
            Searching()
        }

        is Lookup.Answer -> {
            when (val result = lookup.discovery) {
                is Discovery.Found -> Preview(result, state, adding = false, onAdd)
                is Discovery.NoFeed -> NoFeed(result, onRetry)
                else -> Problem(result, onRetry)
            }
        }

        is Lookup.Adding -> {
            Preview(lookup.found, state, adding = true, onAdd)
        }

        is Lookup.AlreadyThere -> {
            AlreadyThere(lookup.source)
        }

        Lookup.Added -> {
            Unit
        }
    }
}

@Composable
private fun Searching() {
    Row(
        Modifier.testTag("add-source-searching").semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(stringResource(Res.string.add_source_searching), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WideButton(
    text: String,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag(tag),
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Mockup 3: what the site publishes, before anything is added. */
@Composable
private fun Preview(
    found: Discovery.Found,
    state: AddSourceUiState,
    adding: Boolean,
    onAdd: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = found.source
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(16.dp), tint = colors.tertiary)
        Text(
            stringResource(Res.string.add_source_found),
            style = MaterialTheme.typography.titleSmall,
            color = colors.tertiary,
        )
    }
    SettingsCard(index = 0) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val domain = domainOf(source.siteUrl)
            SiteIcon(domain, source.name)
            Column {
                Text(source.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    pluralStringResource(Res.plurals.add_source_summary, found.storyCount, domain, found.storyCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        CardDivider()
        Text(
            stringResource(Res.string.add_source_latest),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
        )
        found.latest.forEach { PreviewStory(it, state.nowEpochSec) }
    }
    state.check?.let { CheckVerdict(it, source) }
    val refused = state.check == CheckState.Done(SiteCheckResult.REFUSED)
    val confirm =
        if (refused) {
            stringResource(Res.string.add_source_anyway)
        } else {
            stringResource(Res.string.add_source_confirm, source.name)
        }
    WideButton(confirm, "add-source-confirm", !adding, onAdd)
}

@Composable
private fun PreviewStory(
    story: Story,
    nowEpochSec: Long,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            story.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (story.createdAtEpochSec > 0) {
            Text(
                timeAgo(story.createdAtEpochSec, nowEpochSec).removeSuffix(" ago"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
