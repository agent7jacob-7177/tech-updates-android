package com.code7.techupdates.uitest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.topics.TopicsActions
import com.code7.techupdates.ui.topics.TopicsScreen
import com.code7.techupdates.ui.topics.TopicsUiState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun own(
    index: Int,
    name: String,
    vararg keywords: String,
) = FeedTopic("own-0000000$index", null, name, keywords.toList(), visible = true, addedIndex = index)

private fun builtIn(
    topic: Topic,
    visible: Boolean = true,
) = FeedTopic.builtIn(topic, visible)

private val Linux = own(0, "Linux", "linux", "ubuntu", "kernel")

/** Mockup 2 (`?only=1`). */
private val InUse =
    TopicsUiState(
        isLoading = false,
        topics =
            listOf(
                Linux,
                builtIn(Topic.AI),
                builtIn(Topic.SECURITY),
                builtIn(Topic.PROGRAMMING),
                own(1, "Robotics", "robot", "robotics", "humanoid"),
                builtIn(Topic.HARDWARE),
                builtIn(Topic.SPACE),
                builtIn(Topic.ML, visible = false),
                builtIn(Topic.STARTUPS, visible = false),
            ),
    )

private val Full =
    TopicsUiState(isLoading = false, topics = List(12) { own(it, "Topic ${it + 1}", "word ${it + 1}") })

private val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))

private const val ENLARGED = 1.5f

abstract class TopicsScreenshotBase(
    private val prefix: String,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    protected fun show(
        theme: ThemeMode,
        state: TopicsUiState,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                    TopicsScreen(state, TopicsActions())
                }
            }
        }
        compose.waitForIdle()
    }

    protected fun path(
        name: String,
        theme: ThemeMode,
    ) = "src/test/screenshots/${prefix}topics${name}_${theme.id}.png"

    protected fun capture(
        name: String,
        theme: ThemeMode,
        state: TopicsUiState = InUse,
        fontScale: Float = 1f,
    ) {
        show(theme, state, fontScale)
        val root = if (state.deleting != null) compose.onNode(isDialog()) else compose.onRoot()
        root.captureRoboImage(filePath = path(name, theme), roborazziOptions = OPTIONS)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsScreenshotTest : TopicsScreenshotBase("") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK)

    /** Mockup 3 (`?only=2`): the menu of an own topic, over the screen. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun menu(theme: ThemeMode) {
        show(theme, InUse)
        compose.onNodeWithTag("topic-menu-${Linux.id}").performClick()
        compose.waitForIdle()
        captureScreenRoboImage(filePath = path("_menu", theme), roborazziOptions = OPTIONS)
    }

    @Test fun menu_light() = menu(ThemeMode.LIGHT)

    @Test fun menu_dark() = menu(ThemeMode.DARK)

    @Test fun delete_light() = capture("_delete", ThemeMode.LIGHT, InUse.copy(deleting = Linux))

    @Test fun delete_dark() = capture("_delete", ThemeMode.DARK, InUse.copy(deleting = Linux))

    @Test fun largeFont_light() = capture("_large_font", ThemeMode.LIGHT, fontScale = ENLARGED)

    @Test fun largeFont_dark() = capture("_large_font", ThemeMode.DARK, fontScale = ENLARGED)
}

/** A foldable's cover screen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = "en-rUS-w474dp-h524dp-xhdpi-keyshidden-nonav")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsCoverScreenshotTest : TopicsScreenshotBase("cover_") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK)
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsTabletPortraitScreenshotTest : TopicsScreenshotBase("tablet_portrait_") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK)

    @Test fun full_dark() = capture("_full", ThemeMode.DARK, Full)
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsTabletLandscapeScreenshotTest : TopicsScreenshotBase("tablet_landscape_") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK)
}
