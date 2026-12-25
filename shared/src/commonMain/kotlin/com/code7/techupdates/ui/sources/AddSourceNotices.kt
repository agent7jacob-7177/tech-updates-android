package com.code7.techupdates.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.add_source_already_hn
import com.code7.techupdates.resources.add_source_already_starter
import com.code7.techupdates.resources.add_source_already_title
import com.code7.techupdates.resources.add_source_already_yours
import com.code7.techupdates.resources.add_source_failed_network
import com.code7.techupdates.resources.add_source_failed_not_https
import com.code7.techupdates.resources.add_source_failed_not_public
import com.code7.techupdates.resources.add_source_failed_status
import com.code7.techupdates.resources.add_source_failed_timeout
import com.code7.techupdates.resources.add_source_failed_title
import com.code7.techupdates.resources.add_source_failed_too_large
import com.code7.techupdates.resources.add_source_invalid
import com.code7.techupdates.resources.add_source_invalid_title
import com.code7.techupdates.resources.add_source_no_feed
import com.code7.techupdates.resources.add_source_no_feed_title
import com.code7.techupdates.resources.add_source_try_address
import com.code7.techupdates.resources.add_source_try_again
import com.code7.techupdates.resources.add_source_try_heading
import com.code7.techupdates.resources.add_source_try_search
import com.code7.techupdates.resources.add_source_unusable
import com.code7.techupdates.resources.add_source_unusable_title
import com.code7.techupdates.resources.add_source_wait
import com.code7.techupdates.resources.add_source_wait_title
import com.code7.techupdates.resources.ic_warning
import com.code7.techupdates.ui.settings.CardDivider
import com.code7.techupdates.ui.settings.SettingsCard
import com.code7.techupdates.ui.theme.hot
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A card that says why there is nothing to add. */
@Composable
internal fun Notice(
    title: String,
    text: String,
    content: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    SettingsCard(index = 0) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).testTag("add-source-notice").semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_warning), null, Modifier.size(22.dp), tint = colors.hot)
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        content()
    }
}

@Composable
internal fun TryAgain(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = ButtonShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("add-source-retry"),
    ) {
        Text(
            stringResource(Res.string.add_source_try_again),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Mockup 4. */
@Composable
internal fun NoFeed(
    result: Discovery.NoFeed,
    onRetry: () -> Unit,
) {
    val unusable = result.unusableFeed
    val title = if (unusable) Res.string.add_source_unusable_title else Res.string.add_source_no_feed_title
    val text = if (unusable) Res.string.add_source_unusable else Res.string.add_source_no_feed
    Notice(stringResource(title, result.host), stringResource(text)) {
        CardDivider()
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.add_source_try_heading), style = MaterialTheme.typography.titleSmall)
            listOf(Res.string.add_source_try_address, Res.string.add_source_try_search).forEachIndexed { index, tip ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.widthIn(min = 10.dp),
                    )
                    Text(stringResource(tip), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    TryAgain(onRetry)
}

/** The answers without a preview other than "no feed". */
@Composable
internal fun Problem(
    result: Discovery,
    onRetry: () -> Unit,
) {
    val (title, text) =
        when (result) {
            is Discovery.Failed -> Res.string.add_source_failed_title to failureText(result.reason)
            is Discovery.RateLimited -> Res.string.add_source_wait_title to Res.string.add_source_wait
            else -> Res.string.add_source_invalid_title to Res.string.add_source_invalid
        }
    Notice(stringResource(title), stringResource(text))
    // An address that cannot be used stays unusable.
    if (result != Discovery.InvalidAddress) TryAgain(onRetry)
}

private fun failureText(reason: FeedFailure) =
    when (reason) {
        FeedFailure.NETWORK -> Res.string.add_source_failed_network
        FeedFailure.TIMEOUT -> Res.string.add_source_failed_timeout
        FeedFailure.HTTP_STATUS -> Res.string.add_source_failed_status
        FeedFailure.TOO_LARGE -> Res.string.add_source_failed_too_large
        FeedFailure.NOT_HTTPS -> Res.string.add_source_failed_not_https
        FeedFailure.NOT_PUBLIC -> Res.string.add_source_failed_not_public
    }

@Composable
internal fun AlreadyThere(source: Source) {
    Notice(
        stringResource(Res.string.add_source_already_title),
        when (source.kind) {
            SourceKind.HN -> stringResource(Res.string.add_source_already_hn)
            SourceKind.STARTER -> stringResource(Res.string.add_source_already_starter, source.name)
            SourceKind.CUSTOM -> stringResource(Res.string.add_source_already_yours, source.name)
        },
    )
}
