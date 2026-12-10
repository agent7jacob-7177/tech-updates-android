package com.code7.techupdates.ui.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.RichText
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_deleted
import com.code7.techupdates.ui.reader.CodeBox
import com.code7.techupdates.ui.reader.WholeLines
import com.code7.techupdates.ui.reader.codeSpan
import com.code7.techupdates.ui.reader.linkStyles
import com.code7.techupdates.ui.reader.rememberCodeChips
import com.mikepenz.markdown.compose.extendedspans.drawBehind
import org.jetbrains.compose.resources.stringResource

private val QuoteShape = RoundedCornerShape(8.dp)

/** The text of a comment, or the placeholder of a deleted one when [html] is null. */
@Composable
internal fun CommentBody(html: String?) {
    val colors = MaterialTheme.colorScheme
    if (html == null) {
        Text(
            stringResource(Res.string.comments_deleted),
            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
            color = colors.onSurfaceVariant,
        )
        return
    }
    val blocks = remember(html) { commentBlocks(html) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach {
            when (it) {
                is CommentBlock.Paragraph -> {
                    CommentText(it.text, colors.commentBody)
                }

                is CommentBlock.Quote -> {
                    CommentText(
                        text = it.text,
                        color = colors.onSurfaceVariant,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainer, QuoteShape)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }

                is CommentBlock.Code -> {
                    CodeBox(it.text)
                }
            }
        }
    }
}

@Composable
private fun CommentText(
    text: RichText,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val links = linkStyles()
    val code = codeSpan()
    val chips = rememberCodeChips()
    val annotated = remember(text, links, code, chips) { chips.extend(text.toAnnotatedString(links, code)) }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = WholeLines),
        color = color,
        onTextLayout = { chips.onTextLayout(it) },
        modifier = modifier.drawBehind(chips),
    )
}
