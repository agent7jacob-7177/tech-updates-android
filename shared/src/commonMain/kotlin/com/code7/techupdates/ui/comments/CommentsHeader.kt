package com.code7.techupdates.ui.comments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_comments
import com.code7.techupdates.resources.card_points
import com.code7.techupdates.resources.comments_description_separator
import com.code7.techupdates.resources.comments_open_story
import com.code7.techupdates.resources.ic_chat
import com.code7.techupdates.resources.reader_by_author
import com.code7.techupdates.resources.reader_untitled
import com.code7.techupdates.resources.story_row_points
import com.code7.techupdates.ui.components.Favicon
import com.code7.techupdates.ui.components.TopicTag
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.feed.toCard
import com.code7.techupdates.ui.theme.hot
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.metaStrong
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private object Title {
    const val MAX_LINES = 3
}

/** The discussed story; tapping it opens the story. */
@Composable
internal fun StoryHeader(
    story: Story,
    nowEpochSec: Long,
    onOpen: () -> Unit,
    topics: List<FeedTopic> = FeedTopic.Defaults,
) {
    val card = remember(story, topics) { story.toCard(saved = false, topics = topics) }
    val title = story.title.ifEmpty { stringResource(Res.string.reader_untitled) }
    val age = story.createdAtEpochSec.takeIf { it > 0 }?.let { timeAgo(it, nowEpochSec) }
    val description = headerDescription(card, title, age)
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = description
                testTag = "comments-header"
                heading()
            }.clickable(onClickLabel = stringResource(Res.string.comments_open_story), onClick = onOpen)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
    ) {
        SourceLine(card)
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = Title.MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        MetaLine(card, age)
    }
}

@Composable
private fun headerDescription(
    card: StoryCardUi,
    title: String,
    age: String?,
): String {
    val story = card.story
    return listOfNotNull(
        title,
        card.domain,
        pluralStringResource(Res.plurals.card_points, story.points, story.points),
        pluralStringResource(Res.plurals.card_comments, story.numComments, story.numComments),
        age,
        story.author.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.reader_by_author, it) },
    ).joinToString(stringResource(Res.string.comments_description_separator))
}

@Composable
internal fun SourceLine(card: StoryCardUi) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Favicon(url = card.faviconUrl, domain = card.domain)
        Text(
            text = card.domain,
            style = MaterialTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (card.topic != null) TopicTag(card.topic)
    }
}

@Composable
internal fun MetaLine(
    card: StoryCardUi,
    age: String?,
) {
    val colors = MaterialTheme.colorScheme
    val meta = MaterialTheme.typography.meta
    val story = card.story
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(Res.string.story_row_points, story.points.toString()),
            style = MaterialTheme.typography.metaStrong,
            color = if (card.isHot) colors.hot else colors.onSurface,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(
                painterResource(Res.drawable.ic_chat),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Text(story.numComments.toString(), style = meta, color = colors.onSurfaceVariant, maxLines = 1)
        }
        if (age != null) {
            Text(age.removeSuffix(" ago"), style = meta, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Text(
            text = story.author,
            style = meta,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
