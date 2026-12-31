package com.code7.techupdates.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.data.TopicPreviewResult
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.topics_preview_checking
import com.code7.techupdates.resources.topics_preview_failed
import com.code7.techupdates.resources.topics_preview_little_text
import com.code7.techupdates.resources.topics_preview_little_title
import com.code7.techupdates.resources.topics_preview_newest
import com.code7.techupdates.resources.topics_preview_none_yet
import com.code7.techupdates.resources.topics_preview_points
import com.code7.techupdates.resources.topics_preview_popular
import com.code7.techupdates.resources.topics_preview_sites
import com.code7.techupdates.resources.topics_preview_sites_more
import com.code7.techupdates.resources.topics_preview_week
import com.code7.techupdates.resources.topics_preview_week_more
import com.code7.techupdates.ui.theme.hot
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.okText
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/** How many stories the keywords found this week, the first of them, and a warning when they are few. */
@Composable
internal fun TopicPreviewSection(preview: TopicCheck) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (preview) {
            TopicCheck.None -> {}

            TopicCheck.Checking -> {
                Note(stringResource(Res.string.topics_preview_checking))
            }

            is TopicCheck.Answered -> {
                Answer(preview)
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("topic-preview-note"),
    )
}

@Composable
private fun Answer(answer: TopicCheck.Answered) {
    val found = answer.result as? TopicPreviewResult.Found
    if (found == null) {
        Note(stringResource(Res.string.topics_preview_failed))
        return
    }
    if (found.more && found.count == 0) {
        // "0+" would say nothing.
        Note(stringResource(Res.string.topics_preview_none_yet))
        return
    }
    CountOfStories(found, answer.isLittle)
    if (found.top.isNotEmpty()) TopStories(found)
    if (answer.isLittle) LittleWarning()
}

@Composable
private fun CountOfStories(
    found: TopicPreviewResult.Found,
    little: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val text =
        if (found.more) {
            val res = if (found.fromSites) Res.string.topics_preview_sites_more else Res.string.topics_preview_week_more
            stringResource(res, found.count)
        } else {
            val res = if (found.fromSites) Res.plurals.topics_preview_sites else Res.plurals.topics_preview_week
            pluralStringResource(res, found.count, found.count)
        }
    val color = if (little) colors.hot else colors.okText
    Row(
        Modifier.testTag("topic-preview-count"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusIcon(if (little) WarningIcon else vectorResource(Res.drawable.ic_check), color)
        Text(text, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

@Composable
private fun StatusIcon(
    icon: ImageVector,
    color: Color,
) {
    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
}

@Composable
private fun TopStories(found: TopicPreviewResult.Found) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val heading = if (found.fromSites) Res.string.topics_preview_newest else Res.string.topics_preview_popular
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(16.dp)
            .testTag("topic-preview-stories"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(heading), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        found.top.forEach { story ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(story.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                // A site's story has no points.
                if (!found.fromSites) {
                    Text(
                        stringResource(Res.string.topics_preview_points, story.points),
                        style = MaterialTheme.typography.meta,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LittleWarning() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.hot.copy(alpha = TINT))
            .padding(14.dp)
            .testTag("topic-preview-little"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusIcon(WarningIcon, colors.hot)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(Res.string.topics_preview_little_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(Res.string.topics_preview_little_text),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

private const val TINT = 0.12f
