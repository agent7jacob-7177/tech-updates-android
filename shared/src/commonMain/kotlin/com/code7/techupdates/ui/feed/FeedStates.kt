package com.code7.techupdates.ui.feed

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Density
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_all_read_site_subtitle
import com.code7.techupdates.resources.feed_all_read_subtitle
import com.code7.techupdates.resources.feed_all_read_title
import com.code7.techupdates.resources.feed_empty_subtitle
import com.code7.techupdates.resources.feed_empty_title
import com.code7.techupdates.resources.feed_error_load_more
import com.code7.techupdates.resources.feed_load_more
import com.code7.techupdates.resources.feed_loading_latest
import com.code7.techupdates.resources.feed_no_stories_site_title
import com.code7.techupdates.resources.feed_no_stories_subtitle
import com.code7.techupdates.resources.feed_no_stories_title
import com.code7.techupdates.resources.feed_offline_banner
import com.code7.techupdates.resources.feed_open_sources
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.ic_cloud_off
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.theme.LocalDensityMode
import com.code7.techupdates.ui.theme.meta
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ListFooter(
    content: FeedContent.Stories,
    onLoadMore: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        when {
            content.isAppending -> {
                CircularProgressIndicator(Modifier.size(32.dp))
            }

            content.appendFailed -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(Res.string.feed_error_load_more),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onLoadMore) { Text(stringResource(Res.string.feed_retry)) }
                }
            }

            content.canLoadMore -> {
                // Infinite scroll: reaching the footer loads the next page; the button is a fallback.
                LaunchedEffect(content.cards.size, content.hiddenCount) { onLoadMore() }
                OutlinedButton(onClick = onLoadMore) { Text(stringResource(Res.string.feed_load_more)) }
            }
        }
    }
}

/** Flat row above saved stories. */
@Composable
internal fun OfflineBanner(since: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(Res.drawable.ic_cloud_off),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(Res.string.feed_offline_banner, since),
            style = MaterialTheme.typography.meta,
            color = colors.onSurface,
        )
    }
    HorizontalDivider(color = colors.outlineVariant)
}

/** Flat full-width row with a title, an explanation and an optional action. */
@Composable
internal fun FeedMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        if (actionLabel != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, colors.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant)
}

@Composable
internal fun ScrollableMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    // Scrollable so pull-to-refresh works on this state too.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).contentWidth()) {
        FeedMessage(title, message, actionLabel = actionLabel, onAction = onAction)
    }
}

/** Port of JS `renderSkeletons()`: placeholders shaped like `StoryRow`. */
@Composable
internal fun SkeletonList(status: String = stringResource(Res.string.feed_loading_latest)) {
    val pulse = skeletonPulse()
    AdaptiveContainer(Modifier.fillMaxSize()) { sideMargin ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = sideMargin)) {
            item(key = "status") {
                Box(Modifier.padding(top = 10.dp)) { CountLine(AnnotatedString(status)) }
            }
            items(Skeleton.COUNT) { SkeletonRow(Modifier.graphicsLayer { alpha = pulse.value }) }
        }
    }
}

@Composable
private fun skeletonPulse(): State<Float> {
    if (rememberReduceMotion()) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
}

@Composable
private fun SkeletonRow(modifier: Modifier = Modifier) {
    val compact = LocalDensityMode.current == Density.COMPACT
    val lines = if (compact) SkeletonLines - Skeleton.SecondTitleLine else SkeletonLines
    Column {
        Row(
            modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 7.dp else 11.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier.width(22.dp).padding(top = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SkeletonBlock(Modifier.size(width = 14.dp, height = 12.dp))
                SkeletonBlock(Modifier.size(width = 3.dp, height = 34.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { (fraction, height) -> SkeletonBlock(Modifier.fillMaxWidth(fraction).height(height.dp)) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier) {
    Spacer(modifier.background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)))
}

private object Skeleton {
    const val COUNT = 6
    val SecondTitleLine = 0.6f to 14
}

/** Width fraction and height (dp) of each skeleton line: source, two title lines, meta. */
private val SkeletonLines = listOf(0.4f to 11, 0.9f to 14, Skeleton.SecondTitleLine, 0.5f to 11)

/** The message of a list with no story: a site with none yet, everything read, or nothing that matches. */
@Composable
internal fun FeedEmpty(
    content: FeedContent.Stories,
    state: FeedUiState,
    onOpenSources: () -> Unit,
) {
    if (state.noStoriesYet) {
        val site = state.sites.firstOrNull { it.id == state.sourceId }?.name
        FeedMessage(
            title =
                if (site == null) {
                    stringResource(Res.string.feed_no_stories_title)
                } else {
                    stringResource(Res.string.feed_no_stories_site_title, site)
                },
            message = stringResource(Res.string.feed_no_stories_subtitle),
            actionLabel = stringResource(Res.string.feed_open_sources),
            onAction = onOpenSources,
        )
        return
    }
    val allRead = content.hiddenCount > 0
    val title = if (allRead) Res.string.feed_all_read_title else Res.string.feed_empty_title
    val message =
        when {
            allRead && state.sourceId.isNotEmpty() -> Res.string.feed_all_read_site_subtitle
            allRead -> Res.string.feed_all_read_subtitle
            else -> Res.string.feed_empty_subtitle
        }
    FeedMessage(title = stringResource(title), message = stringResource(message))
}
