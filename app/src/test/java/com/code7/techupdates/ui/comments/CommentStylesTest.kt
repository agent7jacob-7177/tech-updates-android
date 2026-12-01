package com.code7.techupdates.ui.comments

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Contrast
import com.code7.techupdates.ui.theme.DarkColors
import com.code7.techupdates.ui.theme.LightColors
import com.code7.techupdates.ui.theme.commentRail
import com.code7.techupdates.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentStylesTest {
    private val levels = 1..6

    private fun assertReadable(
        text: Color,
        background: Color,
    ) {
        val ratio = contrast(text, background)
        assertTrue("$text on $background is $ratio:1", ratio >= Contrast.MIN_TEXT)
    }

    @Test
    fun text_isReadable() {
        listOf(LightColors, DarkColors).forEach { colors ->
            levels.forEach {
                assertReadable(colors.commentRailText(it), colors.background)
                assertReadable(colors.commentRailText(it, on = colors.foldChip(it)), colors.foldChip(it))
            }
            assertReadable(colors.commentBody, colors.background)
            assertReadable(colors.onSurfaceVariant, colors.background)
            assertReadable(colors.onSurfaceVariant, colors.surfaceContainer)
        }
    }

    @Test
    fun darkRails_areUsedAsTheyAre() =
        levels.forEach { assertEquals(DarkColors.commentRail(it), DarkColors.commentRailText(it)) }

    @Test
    fun indent_growsPerLevel_andStopsAtLevelSix() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 6, 6), listOf(0, 1, 2, 3, 4, 5, 6, 40).map(::visualLevel))
        assertEquals(14.dp, commentIndent(1) - commentIndent(0))
        assertEquals(14.dp, commentIndent(5) - commentIndent(4))
        assertEquals(commentIndent(5), commentIndent(6))
        assertEquals(commentIndent(5), commentIndent(40))
    }

    @Test
    fun originalPoster_isTheStoryAuthor() {
        assertTrue(isOriginalPoster("pg", "pg"))
        assertFalse(isOriginalPoster("dang", "pg"))
        assertFalse(isOriginalPoster("pg", null))
        assertFalse(isOriginalPoster(null, null))
        assertFalse(isOriginalPoster("", ""))
    }
}
