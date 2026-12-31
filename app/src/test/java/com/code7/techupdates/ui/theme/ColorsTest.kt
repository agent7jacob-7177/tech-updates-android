package com.code7.techupdates.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorsTest {
    private val schemes = listOf(LightColors to RailsLight, DarkColors to RailsDark)

    private fun assertReadable(
        label: String,
        text: Color,
        background: Color,
    ) {
        val ratio = contrast(text, background)
        assertTrue("$label is $ratio:1", ratio >= Contrast.MIN_TEXT)
    }

    @Test
    fun topicColor_mapsTopicsToRails() {
        schemes.forEach { (scheme, rails) ->
            assertEquals(rails[0], scheme.topicColor(Topic.AI))
            assertEquals(rails[1], scheme.topicColor(Topic.PROGRAMMING))
            assertEquals(rails[2], scheme.topicColor(Topic.HARDWARE))
            assertEquals(rails[3], scheme.topicColor(Topic.SECURITY))
            assertEquals(rails[4], scheme.topicColor(Topic.ML))
            assertEquals(rails[5], scheme.topicColor(Topic.SPACE))
            assertEquals(scheme.hot, scheme.topicColor(Topic.STARTUPS))
            assertEquals(scheme.primary, scheme.topicColor(Topic.ALL))
        }
    }

    @Test
    fun topicTextColor_isReadable_andKeepsColoursThatAlreadyAre() {
        schemes.forEach { (scheme, _) ->
            Topic.entries.forEach { assertReadable("$it", scheme.topicTextColor(it), scheme.surface) }
        }
        Topic.entries.forEach { assertEquals(DarkColors.topicColor(it), DarkColors.topicTextColor(it)) }
    }

    @Test
    fun ownTopics_takeTurnsWithTwoColours_andTheirTagsAreReadable() {
        val own = (0..2).map { FeedTopic("own-0000000$it", null, "T$it", listOf("t"), true, addedIndex = it) }
        val expected =
            listOf(
                LightColors to listOf(Color(0xFF9333EA), Color(0xFFBE185D)),
                DarkColors to listOf(Color(0xFFC084FC), Color(0xFFF472B6)),
            )
        expected.forEach { (scheme, colours) ->
            assertEquals(colours + colours.first(), own.map { scheme.topicColor(it) })
            own.forEach { assertReadable(it.label, scheme.topicTextColor(it), scheme.surface) }
        }
    }

    @Test
    fun textRoles_areReadable() {
        schemes.forEach { (scheme, _) ->
            with(scheme) {
                listOf(surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh).forEach {
                    assertReadable("onSurface", onSurface, it)
                    assertReadable("onSurfaceVariant", onSurfaceVariant, it)
                    assertReadable("primary", primary, it)
                }
                assertReadable("hot", hot, surface)
                assertReadable("error", error, surface)
            }
            pairs(scheme).forEach { (name, text, background) -> assertReadable(name, text, background) }
        }
    }

    @Test
    fun swipeActions_areTheSameInBothThemes() {
        assertEquals(LightColors.saveAction, DarkColors.saveAction)
        assertEquals(LightColors.readAction, DarkColors.readAction)
    }

    private fun pairs(scheme: ColorScheme) =
        with(scheme) {
            listOf(
                Triple("onPrimary", onPrimary, primary),
                Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
                Triple("onSecondary", onSecondary, secondary),
                Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
                Triple("onTertiary", onTertiary, tertiary),
                Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
                Triple("onError", onError, error),
                Triple("onErrorContainer", onErrorContainer, errorContainer),
                Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
                Triple("inversePrimary", inversePrimary, inverseSurface),
                Triple("onPrimaryFixed", onPrimaryFixed, primaryFixed),
                Triple("onPrimaryFixedVariant", onPrimaryFixedVariant, primaryFixed),
                Triple("onSecondaryFixed", onSecondaryFixed, secondaryFixed),
                Triple("onSecondaryFixedVariant", onSecondaryFixedVariant, secondaryFixed),
                Triple("onTertiaryFixed", onTertiaryFixed, tertiaryFixed),
                Triple("onTertiaryFixedVariant", onTertiaryFixedVariant, tertiaryFixed),
                Triple("saveAction", onSwipeAction, saveAction),
                Triple("readAction", onSwipeAction, readAction),
            )
        }
}
