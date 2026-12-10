package com.code7.techupdates.ui.reader

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.theme.Contrast
import com.code7.techupdates.ui.theme.DarkColors
import com.code7.techupdates.ui.theme.LightColors
import com.code7.techupdates.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderStylesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun headings_areCapped() {
        // The heading styles use the app font, a Compose resource loaded in composition.
        lateinit var headings: List<TextStyle>
        compose.setContent { headings = listOf(ArticleHeadings.large, ArticleHeadings.small) }
        compose.waitForIdle()
        val (large, small) = headings
        assertEquals(17.sp, large.fontSize)
        assertEquals(15.5.sp, small.fontSize)
        headings.forEach {
            assertEquals(FontWeight.Bold, it.fontWeight)
        }
    }

    @Test
    fun readerText_isReadable() {
        listOf(LightColors, DarkColors).forEach {
            listOf(
                it.readerBody to it.background,
                it.inlineCode to it.surfaceContainer,
                it.primary to it.surfaceContainer,
                it.onSurfaceVariant to it.surfaceContainerLow,
                it.onPrimary to it.primary,
            ).forEach { (text, background) ->
                assertTrue("$text on $background", contrast(text, background) >= Contrast.MIN_TEXT)
            }
        }
    }

    @Test
    fun storyBlocks_splitsParagraphs() {
        assertEquals(
            listOf(StoryBlock.Html("One <i>two</i>"), StoryBlock.Html("Three")),
            storyBlocks("One <i>two</i><p>Three</p>"),
        )
        assertEquals(emptyList<StoryBlock>(), storyBlocks(" <p></p>"))
    }

    @Test
    fun storyBlocks_splitsCodeAndKeepsItsWhitespace() {
        val blocks = storyBlocks("Run:<p><pre><code>if a &lt; b:\n    go()\n</code></pre>\n<p>Done")
        assertEquals(
            listOf(
                StoryBlock.Html("Run:"),
                StoryBlock.Code("if a < b:\n    go()"),
                StoryBlock.Html("Done"),
            ),
            blocks,
        )
    }
}
