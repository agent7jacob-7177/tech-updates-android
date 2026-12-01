package com.code7.techupdates.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SegmentedControlTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var selected by mutableIntStateOf(0)
    private val labels = listOf("Top", "Latest", "This week")

    private fun show(badges: List<String?> = emptyList()) =
        compose.setContent {
            Code7Theme { SegmentedControl(labels, selected, onSelect = { selected = it }, badges = badges) }
        }

    @Test
    fun segments_areTabsWithASelectedState() {
        show()
        labels.forEachIndexed { index, label ->
            compose
                .onNodeWithText(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, index == 0))
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun tap_movesTheSelection() {
        show()
        compose.onNodeWithText("This week").performClick()
        compose.waitForIdle()
        assertEquals(2, selected)
        compose.onNodeWithText("This week").assertIsSelected()
        compose.onNodeWithText("Top").assertIsNotSelected()
    }

    @Test
    fun badges_belongToTheirSegment() {
        show(badges = listOf(null, "12"))
        compose.onNodeWithText("Latest").assert(hasText("12"))
        compose.onNodeWithText("Top").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
    }
}
