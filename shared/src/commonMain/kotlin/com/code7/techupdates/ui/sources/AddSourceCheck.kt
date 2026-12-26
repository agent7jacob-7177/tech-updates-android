package com.code7.techupdates.ui.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.add_source_checking
import com.code7.techupdates.resources.add_source_readable
import com.code7.techupdates.resources.add_source_readable_title
import com.code7.techupdates.resources.add_source_refused
import com.code7.techupdates.resources.add_source_refused_title
import com.code7.techupdates.resources.add_source_unchecked
import com.code7.techupdates.resources.add_source_unchecked_title
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_warning
import com.code7.techupdates.ui.theme.hot
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private object Tint {
    const val ALPHA = 0.13f
}

/** Mockups 6 and 7: whether the found site's stories open in the app. */
@Composable
internal fun CheckVerdict(
    check: CheckState,
    source: Source,
) {
    val colors = MaterialTheme.colorScheme
    val result = (check as? CheckState.Done)?.result
    val (tint, title, text) = verdict(result, source)
    Row(
        Modifier
            .fillMaxWidth()
            .background(tint.copy(alpha = Tint.ALPHA), ButtonShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("add-source-check")
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (result == null) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            val icon = if (result == SiteCheckResult.READABLE) Res.drawable.ic_check else Res.drawable.ic_warning
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tint)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            text?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

private data class Verdict(
    val tint: Color,
    val title: String,
    val text: String?,
)

/** [result] null: still checking. */
@Composable
private fun verdict(
    result: SiteCheckResult?,
    source: Source,
): Verdict {
    val colors = MaterialTheme.colorScheme
    val domain = domainOf(source.siteUrl)
    return when (result) {
        SiteCheckResult.READABLE -> {
            Verdict(
                colors.tertiary,
                stringResource(Res.string.add_source_readable_title),
                stringResource(Res.string.add_source_readable),
            )
        }

        SiteCheckResult.REFUSED -> {
            Verdict(
                colors.hot,
                stringResource(Res.string.add_source_refused_title),
                stringResource(Res.string.add_source_refused, source.name, domain),
            )
        }

        SiteCheckResult.UNKNOWN -> {
            Verdict(
                colors.onSurfaceVariant,
                stringResource(Res.string.add_source_unchecked_title),
                stringResource(Res.string.add_source_unchecked, domain),
            )
        }

        null -> {
            Verdict(colors.onSurfaceVariant, stringResource(Res.string.add_source_checking), null)
        }
    }
}
