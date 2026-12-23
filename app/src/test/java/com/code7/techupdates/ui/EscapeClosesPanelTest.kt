package com.code7.techupdates.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.discussion.closeOnEscape
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Escape closes the discussion panel when a story is picked, from anywhere inside the window's focus. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EscapeClosesPanelTest {
    @get:Rule
    val compose = createComposeRule()

    private var closed = 0
    private var enabled = false

    private fun render() {
        compose.setContent {
            Row(Modifier.closeOnEscape(enabled) { closed++ }) {
                Box(
                    Modifier
                        .size(48.dp)
                        .focusable()
                        .testTag("list"),
                )
                Box(Modifier.size(48.dp).focusable().testTag("panel"))
            }
        }
        // The first Tab brings the keyboard focus in, as for a keyboard user.
        compose.onRoot().performKeyInput { pressKey(Key.Tab) }
    }

    @Test
    fun escape_closesWhileAStoryIsPicked() {
        enabled = true
        render()
        compose.onRoot().performKeyInput { pressKey(Key.Escape) }
        assertEquals(1, closed)
    }

    @Test
    fun escape_isLeftAloneWithoutAPickedStory() {
        enabled = false
        render()
        compose.onRoot().performKeyInput { pressKey(Key.Escape) }
        assertEquals(0, closed)
    }

    @Test
    fun otherKeys_doNotClose() {
        enabled = true
        render()
        compose.onRoot().performKeyInput { pressKey(Key.Enter) }
        compose.onNodeWithTag("panel").performKeyInput { pressKey(Key.A) }
        assertEquals(0, closed)
    }
}
