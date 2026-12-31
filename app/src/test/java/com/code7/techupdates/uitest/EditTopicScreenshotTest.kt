package com.code7.techupdates.uitest

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.TopicPreviewResult
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.topics.EditTopicActions
import com.code7.techupdates.ui.topics.EditTopicScreen
import com.code7.techupdates.ui.topics.EditTopicUiState
import com.code7.techupdates.ui.topics.NameError
import com.code7.techupdates.ui.topics.TopicCheck
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun made(
    title: String,
    points: Int,
) = Story(title, title, "https://www.example.com/$points", "pg", points, 3, 1_000L, null)

private fun answered(
    count: Int,
    vararg top: Pair<String, Int>,
) = TopicCheck.Answered(
    TopicPreviewResult.Found(count, more = false, top = top.map { made(it.first, it.second) }, fromSites = false),
)

/** Mockup 4 (`?only=3`), with made-up stories. */
private val Found =
    EditTopicUiState(
        name = "Linux",
        keywords = listOf("linux", "ubuntu", "kernel"),
        preview =
            answered(
                57,
                "A made-up kernel patch halves the boot time of old laptops" to 410,
                "Ubuntu on a toaster: a weekend project" to 220,
                "Why this example distribution dropped its installer" to 130,
            ),
    )

/** Mockup 5 (`?only=4`). */
private val Few =
    EditTopicUiState(
        name = "Kubernetes",
        keywords = listOf("kubernetes", "k8s"),
        preview = answered(1, "An example cluster that schedules one pod very carefully" to 3),
    )

private val Failed = Found.copy(preview = TopicCheck.Answered(TopicPreviewResult.Failed))

private val Taken = Found.copy(name = "ML", nameError = NameError.TAKEN)

private val Editing = Found.copy(isNew = false)

private val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))

abstract class EditTopicScreenshotBase(
    private val prefix: String,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    protected fun capture(
        name: String,
        theme: ThemeMode,
        state: EditTopicUiState,
    ) {
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                EditTopicScreen(state, EditTopicActions())
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${prefix}edit_topic_${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditTopicScreenshotTest : EditTopicScreenshotBase("") {
    @Test fun found_light() = capture("found", ThemeMode.LIGHT, Found)

    @Test fun found_dark() = capture("found", ThemeMode.DARK, Found)

    @Test fun few_light() = capture("few", ThemeMode.LIGHT, Few)

    @Test fun few_dark() = capture("few", ThemeMode.DARK, Few)

    @Test fun failed_light() = capture("failed", ThemeMode.LIGHT, Failed)

    @Test fun failed_dark() = capture("failed", ThemeMode.DARK, Failed)

    @Test fun taken_light() = capture("taken", ThemeMode.LIGHT, Taken)

    @Test fun taken_dark() = capture("taken", ThemeMode.DARK, Taken)

    @Test fun edit_light() = capture("edit", ThemeMode.LIGHT, Editing)

    @Test fun edit_dark() = capture("edit", ThemeMode.DARK, Editing)
}

/** As much of a phone as is left above an open keyboard. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = "en-rUS-w393dp-h480dp-xhdpi-keyshidden-nonav")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditTopicKeyboardScreenshotTest : EditTopicScreenshotBase("keyboard_") {
    @Test fun found_light() = capture("found", ThemeMode.LIGHT, Found)

    @Test fun found_dark() = capture("found", ThemeMode.DARK, Found)
}

/** A foldable's cover screen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = "en-rUS-w474dp-h524dp-xhdpi-keyshidden-nonav")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditTopicCoverScreenshotTest : EditTopicScreenshotBase("cover_") {
    @Test fun found_light() = capture("found", ThemeMode.LIGHT, Found)

    @Test fun found_dark() = capture("found", ThemeMode.DARK, Found)
}
