package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.sources_names_separator
import com.code7.techupdates.resources.sources_none_on
import com.code7.techupdates.resources.sources_section_news
import com.code7.techupdates.resources.sources_title
import com.code7.techupdates.resources.topics_names_more
import com.code7.techupdates.resources.topics_names_separator
import com.code7.techupdates.resources.topics_none_shown
import com.code7.techupdates.resources.topics_title
import com.code7.techupdates.ui.topics.topicName
import org.jetbrains.compose.resources.stringResource

/** How many topics the line under "Topics" names. */
private const val NAMED = 4

/**
 * The ways to the Sources and Topics screens; the lines under them name the sources that are on and the topics that
 * are shown.
 */
@Composable
internal fun NewsSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    SectionLabel(stringResource(Res.string.sources_section_news))
    SettingsCard(CardIndex.SOURCES) {
        LinkRow(
            title = stringResource(Res.string.sources_title),
            summary =
                state.sourceNames
                    .joinToString(stringResource(Res.string.sources_names_separator))
                    .ifEmpty { stringResource(Res.string.sources_none_on) },
            tag = "settings-sources",
            onClick = actions.onOpenSources,
        )
        CardDivider()
        LinkRow(
            title = stringResource(Res.string.topics_title),
            summary = topicsSummary(state.shownTopics),
            tag = "settings-topics",
            onClick = actions.onOpenTopics,
        )
    }
}

@Composable
private fun topicsSummary(shown: List<FeedTopic>): String {
    val names = shown.take(NAMED).map { topicName(it) }
    val named = names.joinToString(stringResource(Res.string.topics_names_separator))
    return when {
        shown.isEmpty() -> stringResource(Res.string.topics_none_shown)
        shown.size > NAMED -> stringResource(Res.string.topics_names_more, named, shown.size - NAMED)
        else -> named
    }
}

@Composable
private fun LinkRow(
    title: String,
    summary: String,
    tag: String,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        summary = summary,
        modifier = Modifier.testTag(tag).clickable(role = Role.Button, onClick = onClick),
    ) {
        RowIcon(rememberVectorPainter(ChevronIcon))
    }
}
