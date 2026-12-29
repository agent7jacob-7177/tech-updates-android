package com.code7.techupdates.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.code
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.compose.LocalImageWidth
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import com.mikepenz.markdown.compose.elements.MarkdownListItems
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.compose.elements.listDepth
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageWidth
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownExtendedSpans
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState
import org.intellij.markdown.MarkdownElementTypes

/** Parses [markdown] off the main thread, or takes it from [LocalParsedArticles]. */
@Composable
private fun rememberParsed(markdown: String): State {
    val articles = LocalParsedArticles.current
    val kept = remember(articles, markdown) { articles?.get(markdown) }
    if (kept != null) return kept
    val parsed by rememberMarkdownState(markdown).state.collectAsState()
    (parsed as? State.Success)?.takeIf { it.content == markdown }?.let { SideEffect { articles?.add(markdown, it) } }
    return parsed
}

/** The article's own text (Markdown). */
@Composable
internal fun ArticleMarkdown(markdown: String) {
    val colors = MaterialTheme.colorScheme
    val content = remember(markdown) { guardLongTags(markdown) }
    CompositionLocalProvider(LocalImageWidth provides ImageWidth.IMAGE_WIDTH) {
        Markdown(
            state = rememberParsed(content),
            colors =
                markdownColor(
                    text = colors.readerBody,
                    codeBackground = colors.surfaceContainer,
                    inlineCodeBackground = colors.surfaceContainer,
                    dividerColor = colors.outlineVariant,
                    tableBackground = colors.surfaceContainer,
                ),
            typography = articleTypography(),
            padding = markdownPadding(block = 5.dp, list = 0.dp, listItemTop = 0.dp, listItemBottom = 3.dp),
            annotator = codeAnnotator(),
            extendedSpans = markdownExtendedSpans { rememberCodeChips() },
            components = articleComponents(),
            imageTransformer = Coil3ImageTransformerImpl,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun articleTypography(): MarkdownTypography {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val body = typography.bodyLarge.copy(lineHeightStyle = WholeLines)
    val large = ArticleHeadings.large.copy(color = colors.onSurface)
    val small = ArticleHeadings.small.copy(color = colors.onSurface)
    return markdownTypography(
        h1 = large,
        h2 = large,
        h3 = small,
        h4 = small,
        h5 = small,
        h6 = small,
        text = body,
        paragraph = body,
        quote = body.copy(color = colors.onSurfaceVariant),
        ordered = body,
        bullet = body,
        list = body,
        code = typography.code,
        inlineCode = typography.code.copy(color = colors.inlineCode),
        textLink = linkStyles(),
        table = typography.bodyMedium,
    )
}

/** Inline code padded with no-break spaces: plain ones would leave half a chip behind when a line breaks. */
@Composable
private fun codeAnnotator(): MarkdownAnnotator {
    val style = codeSpan()
    return remember(style) {
        markdownAnnotator { content, node ->
            val isCode = node.type == MarkdownElementTypes.CODE_SPAN
            if (isCode) {
                val text = content.substring(node.startOffset, node.endOffset).trim('`').trim()
                withStyle(style) { append("$NBSP$text$NBSP") }
            }
            isCode
        }
    }
}

@Composable
private fun articleComponents(): MarkdownComponents =
    remember {
        markdownComponents(
            unorderedList = {
                val style = it.typography.bullet
                MarkdownListItems(it.content, it.node, it.listDepth) { _, _, _ ->
                    BulletSquare(style.fontSize * style.lineHeight.value)
                }
            },
            codeFence = {
                MarkdownCodeFence(it.content, it.node, it.typography.code) { text, _, _ -> CodeBox(text) }
            },
            table = {
                Box(Modifier.keepsSidewaysDrags()) {
                    MarkdownTable(it.content, it.node, style = it.typography.table)
                }
            },
            codeBlock = {
                MarkdownCodeBlock(it.content, it.node, it.typography.code) { text, _, _ -> CodeBox(text) }
            },
        )
    }

/** A small primary square, centred on the first line of the list item. */
@Composable
private fun BulletSquare(lineHeight: TextUnit) {
    val height = with(LocalDensity.current) { lineHeight.toDp() }
    Box(Modifier.width(18.dp).height(height).padding(start = 3.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
    }
}
