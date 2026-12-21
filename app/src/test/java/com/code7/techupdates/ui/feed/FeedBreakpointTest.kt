package com.code7.techupdates.ui.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_inspector_placeholder
import com.code7.techupdates.resources.feed_sidebar_placeholder
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiFixtures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedBreakpointTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun renderAtWidth(width: Dp) {
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                Box(Modifier.size(width = width, height = 800.dp)) {
                    FeedScreen(UiFixtures.feed, FeedActions())
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun compactWidth_keepsPhoneLayoutWithoutSideSlots() {
        renderAtWidth(393.dp)
        compose.onNodeWithTag("three-zone-sidebar").assertDoesNotExist()
        compose.onNodeWithTag("three-zone-inspector").assertDoesNotExist()
        compose.onNodeWithText("code7/updates").assertIsDisplayed()
        compose.onNodeWithText("Anthropic releases a new Claude model with longer context").assertIsDisplayed()
    }

    @Test
    fun mediumWidth_justBelowExpandedBreakpoint_keepsSingleColumn() {
        renderAtWidth(839.dp)
        compose.onNodeWithTag("three-zone-sidebar").assertDoesNotExist()
        compose.onNodeWithTag("three-zone-inspector").assertDoesNotExist()
        compose.onNodeWithText("Anthropic releases a new Claude model with longer context").assertIsDisplayed()
    }

    @Test
    fun expandedBreakpoint_rendersThreeZoneScaffoldWithExpectedWidths() {
        renderAtWidth(840.dp)
        compose.onNodeWithTag("three-zone-sidebar").assertIsDisplayed().assertWidthIsEqualTo(280.dp)
        compose.onNodeWithTag("three-zone-content").assertIsDisplayed()
        compose.onNodeWithTag("three-zone-inspector").assertIsDisplayed().assertWidthIsEqualTo(420.dp)
    }

    @Test
    fun expandedWidth_rendersSidebarFeedAndInspectorInOrder() {
        renderAtWidth(1280.dp)
        val sidebar = compose.onNodeWithTag("three-zone-sidebar").assertIsDisplayed().assertWidthIsEqualTo(280.dp)
        val content = compose.onNodeWithTag("three-zone-content").assertIsDisplayed()
        val inspector = compose.onNodeWithTag("three-zone-inspector").assertIsDisplayed().assertWidthIsEqualTo(420.dp)

        compose.onNodeWithText(string(Res.string.feed_sidebar_placeholder)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.feed_inspector_placeholder)).assertIsDisplayed()
        compose.onNodeWithText("Anthropic releases a new Claude model with longer context").assertIsDisplayed()

        val sidebarLeft = sidebar.fetchSemanticsNode().positionInRoot.x
        val contentLeft = content.fetchSemanticsNode().positionInRoot.x
        val inspectorLeft = inspector.fetchSemanticsNode().positionInRoot.x
        assertTrue(sidebarLeft < contentLeft)
        assertTrue(contentLeft < inspectorLeft)
    }
}
