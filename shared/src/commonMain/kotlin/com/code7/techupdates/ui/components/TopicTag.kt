package com.code7.techupdates.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.ui.feed.tagRes
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.tag
import com.code7.techupdates.ui.theme.topicColor
import com.code7.techupdates.ui.theme.topicTextColor
import org.jetbrains.compose.resources.stringResource

private val TagShape = RoundedCornerShape(5.dp)

/** Outlined topic label; the text is the topic's colour, darkened when needed to stay readable. */
@Composable
fun TopicTag(topic: Topic) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = stringResource(topic.tagRes),
        style = MaterialTheme.typography.tag,
        color = colors.topicTextColor(topic),
        maxLines = 1,
        modifier =
            Modifier
                .border(1.dp, colors.topicColor(topic), TagShape)
                .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Preview
@Composable
private fun TopicTagPreview() {
    Code7Theme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Topic.entries.drop(1).forEach { TopicTag(it) }
            }
        }
    }
}
