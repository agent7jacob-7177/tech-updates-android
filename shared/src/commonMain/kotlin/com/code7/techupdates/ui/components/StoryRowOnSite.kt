package com.code7.techupdates.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_open_external
import com.code7.techupdates.resources.mysites_opens_on_site
import com.code7.techupdates.resources.mysites_row_description
import com.code7.techupdates.resources.story_row_description
import com.code7.techupdates.resources.story_row_site_description
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.theme.meta
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What a screen reader says for the row: a feed story has a source's name and no numbers. */
@Composable
internal fun rowDescription(card: StoryCardUi): String {
    val story = card.story
    val site = card.sourceName ?: card.domain
    return if (!card.opensInReader) {
        stringResource(Res.string.mysites_row_description, story.title, site)
    } else if (story.isFeedStory) {
        stringResource(Res.string.story_row_site_description, story.title, site)
    } else {
        stringResource(
            Res.string.story_row_description,
            story.title,
            card.domain,
            story.points.toString(),
            story.numComments.toString(),
        )
    }
}

/** On the meta line of a story that opens on its site, where a Hacker News story has its points and comments. */
@Composable
internal fun OpensOnSite() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painterResource(Res.drawable.ic_open_external),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Text(
            stringResource(Res.string.mysites_opens_on_site),
            style = MaterialTheme.typography.meta,
            color = color,
            maxLines = 1,
        )
    }
}
