package com.code7.techupdates.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.dropLeadingImage
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_points
import com.code7.techupdates.resources.reader_by_author
import com.code7.techupdates.resources.reader_continue_note
import com.code7.techupdates.resources.reader_continue_note_hn
import com.code7.techupdates.resources.reader_note_blocked
import com.code7.techupdates.resources.reader_note_failed
import com.code7.techupdates.resources.reader_note_rate_limited
import com.code7.techupdates.resources.reader_note_short
import com.code7.techupdates.resources.reader_open_in_browser
import com.code7.techupdates.resources.reader_reading_time
import com.code7.techupdates.resources.reader_retry
import com.code7.techupdates.resources.reader_untitled
import com.code7.techupdates.resources.story_row_points
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.theme.hot
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.metaStrong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Headline, byline, article text and the closing note. [modifier] goes on that closing note, whose
 * position drives the auto mark-as-read, and [endActions] too. [place] says how the page stands among the others.
 */
@Composable
internal fun ReaderArticle(
    story: ReaderStory,
    body: ReaderBody,
    nowEpochSec: Long,
    actions: ReaderActions,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    endActions: List<CustomAccessibilityAction> = emptyList(),
    place: PagePlace = PagePlace(),
) {
    var columnWidth by remember { mutableIntStateOf(0) }
    val hero = rememberReaderHero(story.originalUrl.takeIf { story.opensInReader }, scrollState, columnWidth)
    Column((if (place.risesIn) Modifier.riseIn(0) else Modifier).onSizeChanged { columnWidth = it.width }) {
        hero?.Picture(tagged = place.settled)
        Text(
            text = story.story.title.ifEmpty { stringResource(Res.string.reader_untitled) },
            style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier.semantics {
                    heading()
                    if (place.pageActions.isNotEmpty()) customActions = place.pageActions
                },
        )
        Spacer(Modifier.height(10.dp))
        Byline(story, nowEpochSec, (body as? ReaderBody.Ready)?.readingMinutes)
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
        when (body) {
            ReaderBody.Loading -> ArticleSkeleton()
            is ReaderBody.Ready -> ArticleContent(body, actions, hero?.takeIf { it.visible }?.url)
        }
        Spacer(Modifier.height(24.dp))
        EndNote(story, hasCopy = body.hasText, endActions, modifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Byline(
    reader: ReaderStory,
    nowEpochSec: Long,
    readingMinutes: Int?,
) {
    val colors = MaterialTheme.colorScheme
    val meta = MaterialTheme.typography.meta
    val story = reader.story
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // A feed has no points.
        if (!story.isFeedStory) {
            BylineText(
                text = stringResource(Res.string.story_row_points, story.points.toString()),
                description = pluralStringResource(Res.plurals.card_points, story.points, story.points),
                style = MaterialTheme.typography.metaStrong,
                color = if (reader.isHot) colors.hot else colors.onSurface,
            )
        }
        if (story.author.isNotEmpty()) {
            BylineText(story.author, stringResource(Res.string.reader_by_author, story.author), meta)
        }
        if (story.createdAtEpochSec > 0) {
            val age = timeAgo(story.createdAtEpochSec, nowEpochSec)
            BylineText(age.removeSuffix(" ago"), age, meta)
        }
        if (readingMinutes != null) {
            val label = pluralStringResource(Res.plurals.reader_reading_time, readingMinutes, readingMinutes)
            BylineText(label, label, meta)
        }
    }
}

@Composable
private fun BylineText(
    text: String,
    description: String,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(text, style = style, color = color, modifier = Modifier.semantics { contentDescription = description })
}

@Composable
private fun ArticleContent(
    body: ReaderBody.Ready,
    actions: ReaderActions,
    heroUrl: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (body.storyHtml != null) StoryText(body.storyHtml)
        if (body.note != null) NoteCard(body.note, actions)
        if (body.markdown != null) {
            // The hero shows the article's first picture: it is not drawn a second time.
            val markdown =
                remember(body.markdown, heroUrl) {
                    heroUrl?.let { dropLeadingImage(body.markdown, it) }
                        ?: body.markdown
                }
            ArticleMarkdown(markdown)
        }
    }
}

/** Why the article is short or missing, with what can be done about it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCard(
    note: ReaderNote,
    actions: ReaderActions,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(note.messageRes), style = MaterialTheme.typography.bodyMedium)
            if (note != ReaderNote.SHORT_PREVIEW) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = actions.onOpenInBrowser,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) { Text(stringResource(Res.string.reader_open_in_browser)) }
                    if (note != ReaderNote.BLOCKED) {
                        TextButton(onClick = actions.onRetry) { Text(stringResource(Res.string.reader_retry)) }
                    }
                }
            }
        }
    }
}

private val ReaderNote.messageRes: StringResource
    get() =
        when (this) {
            ReaderNote.SHORT_PREVIEW -> Res.string.reader_note_short
            ReaderNote.RATE_LIMITED -> Res.string.reader_note_rate_limited
            ReaderNote.BLOCKED -> Res.string.reader_note_blocked
            ReaderNote.FETCH_FAILED -> Res.string.reader_note_failed
        }

/** False only when a load finished with nothing to read. */
private val ReaderBody.hasText: Boolean
    get() = this !is ReaderBody.Ready || markdown != null || storyHtml != null

/**
 * The end of the article. Its position drives the auto mark-as-read. It carries [endActions] ("Mark
 * read and close"), where a TalkBack user arrives when done reading.
 */
@Composable
private fun EndNote(
    story: ReaderStory,
    hasCopy: Boolean,
    endActions: List<CustomAccessibilityAction>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { if (endActions.isNotEmpty()) customActions = endActions },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Nothing was fetched: the note card above already says so. The column stays, it marks the end.
        if (story.originalUrl != null && !hasCopy) return@Column
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(
                if (story.originalUrl != null) Res.string.reader_continue_note else Res.string.reader_continue_note_hn,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal object ReaderPreviewData {
    private const val NOW = 1_795_822_000L

    private val story =
        Story(
            id = "1",
            title = "Anthropic releases a new Claude model with longer context",
            url = "https://www.anthropic.com/news/claude",
            author = "pg",
            points = 512,
            numComments = 230,
            createdAtEpochSec = NOW - 3_600,
            storyText = null,
        )

    val article =
        ReaderUiState(
            storyId = "1",
            story = ReaderStory(story),
            body =
                ReaderBody.Ready(
                    markdown =
                        "The new model handles **much longer** documents, up to `1M` tokens of `context`.\n\n" +
                            "# What changed\n\n- Longer context\n- Faster answers with `stream=true`\n\n" +
                            "### Try it\n\n" +
                            "```python\nclient.messages.create(model=MODEL, max_tokens=1024, stream=True)\n```\n\n" +
                            "Read the [announcement](https://www.anthropic.com/news).",
                    readingMinutes = 4,
                ),
            isSaved = true,
            nowEpochSec = NOW,
        )

    val failed =
        ReaderUiState(
            storyId = "2",
            story =
                ReaderStory(
                    story.copy(
                        id = "2",
                        title = "Ask HN: How do you keep up with Rust compiler changes?",
                        url = "https://blog.rust-lang.org/",
                        storyText = "<p>I maintain a few crates &amp; keep missing <i>breaking</i> changes.</p>",
                    ),
                ),
            body =
                ReaderBody.Ready(
                    storyHtml = "<p>I maintain a few crates &amp; keep missing <i>breaking</i> changes.</p>",
                    note = ReaderNote.RATE_LIMITED,
                ),
            nowEpochSec = NOW,
        )
}
