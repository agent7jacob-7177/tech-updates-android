package com.code7.techupdates.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_back
import com.code7.techupdates.resources.ic_share
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.reader_progress
import com.code7.techupdates.resources.reader_share
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.ReadingMaxWidth
import com.code7.techupdates.ui.components.Favicon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// The Material default. A 52dp bar clipped the 52dp-tall buttons to 42dp for the accessibility checks on API 35.
private val BarHeight = 64.dp
private val ProgressHeight = 3.dp

// Touch targets for the top-bar buttons: 48dp wide, 52dp tall, sized on the button (not the Icon),
// so the 24dp glyph and the TopAppBar layout don't move. Why 52dp tall: on API 35 the Accessibility
// Test Framework clips these nodes 5px short at the bottom (Compose reports 48dp, ATF measures 46dp;
// probed in CI on 2026-11-28). The 4dp of headroom keeps them at >= 48dp there; API 26/30 are unaffected.
private val TouchTarget = DpSize(width = 48.dp, height = 52.dp)

/** Back (with [pageActions] for TalkBack), the story's site, share, and how far the article has been read. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderTopBar(
    state: ReaderUiState,
    actions: ReaderActions,
    progress: () -> Float,
    pageActions: List<CustomAccessibilityAction> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Column {
        AdaptiveContainer(max = ReadingMaxWidth) { sideMargin ->
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(left = sideMargin, right = sideMargin)),
                title = { state.story?.let { Source(it) } },
                navigationIcon = {
                    val closeActions =
                        markReadAndCloseActions(state.isRead || state.story == null, actions.onMarkReadAndClose) +
                            pageActions
                    IconButton(
                        onClick = actions.onBack,
                        modifier =
                            Modifier.size(TouchTarget).semantics {
                                testTag = "reader-back"
                                if (closeActions.isNotEmpty()) {
                                    customActions =
                                        closeActions
                                }
                            },
                    ) {
                        Icon(
                            painterResource(Res.drawable.ic_back),
                            stringResource(Res.string.icon_back),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (state.story != null) {
                        IconButton(
                            onClick = actions.onShare,
                            modifier = Modifier.size(TouchTarget).testTag("reader-share"),
                        ) {
                            Icon(
                                painterResource(Res.drawable.ic_share),
                                stringResource(Res.string.reader_share),
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                expandedHeight = BarHeight,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        }
        if (state.story != null && state.body is ReaderBody.Ready) {
            ReadingProgressBar(progress)
        } else {
            // Keeps its place, so the text does not jump when the bar appears.
            Spacer(Modifier.height(ProgressHeight))
        }
    }
}

@Composable
private fun Source(story: ReaderStory) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Favicon(url = story.faviconUrl, domain = story.faviconDomain)
        Text(
            text = story.siteName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun ReadingProgressBar(progress: () -> Float) {
    val label = stringResource(Res.string.reader_progress)
    LinearProgressIndicator(
        progress = progress,
        modifier = Modifier.fillMaxWidth().height(ProgressHeight).semantics { contentDescription = label },
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        strokeCap = StrokeCap.Butt,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
