package com.code7.techupdates.ui.topics

import android.os.Looper
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_add_anyway
import com.code7.techupdates.resources.topics_add_named
import com.code7.techupdates.resources.topics_add_unnamed
import com.code7.techupdates.resources.topics_error_name_taken
import com.code7.techupdates.resources.topics_preview_none_yet
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditTopicScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val preview = FakeTopicPreview()
    private val model = EditTopicViewModel(inMemoryTopics(), preview)
    private val done = mutableListOf<String?>()

    private fun show() {
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                EditTopicRoute(onBack = {}, onDone = { done += it }, viewModel = model)
            }
        }
    }

    private val field get() = compose.onNodeWithTag("topic-keyword-input")

    private val keywords get() = model.uiState.value.keywords

    private val input get() = model.uiState.value.input

    private fun type(text: String) {
        field.performTextInput(text)
        compose.waitForIdle()
    }

    @Test
    fun enter_addsTheKeyword_andTheFieldTakesTheNext() {
        show()
        type("linux")
        field.performImeAction()
        type("kernel")
        field.performImeAction()
        compose.waitForIdle()

        assertEquals(listOf("linux", "kernel"), keywords)
        assertEquals("", input)
        compose.onNodeWithTag("topic-keyword-kernel").assertExists()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun aHardwareEnter_addsTheKeyword() {
        show()
        type("linux")

        field.performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()

        assertEquals(listOf("linux"), keywords)
    }

    @Test
    fun aComma_andAPaste_addKeywords() {
        show()
        type("linux")
        type(",")
        type("ubuntu, kernel, gnome")

        assertEquals(listOf("linux", "ubuntu", "kernel", "gnome"), keywords)
        assertEquals("", input)
    }

    @Test
    fun leavingTheField_addsTheKeyword() {
        show()
        type("linux")

        compose.onNodeWithTag("topic-name").performClick()
        compose.waitForIdle()

        assertEquals(listOf("linux"), keywords)
    }

    /** A soft keyboard changes the text, which in an "empty" field is only the guard character. */
    @Test
    fun backspaceInTheEmptyField_removesTheLastKeyword() {
        show()
        type("linux, kernel,")

        field.performTextReplacement("")
        compose.waitForIdle()

        assertEquals(listOf("linux"), keywords)
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun aHardwareBackspace_deletesLettersFirst_thenKeywords() {
        show()
        type("linux, kernel,")
        type("ab")
        field.performKeyInput {
            pressKey(Key.Backspace)
            pressKey(Key.Backspace)
        }
        compose.waitForIdle()
        assertEquals(listOf("linux", "kernel"), keywords)
        assertEquals("", input)

        field.performKeyInput { pressKey(Key.Backspace) }
        compose.waitForIdle()

        assertEquals(listOf("linux"), keywords)
    }

    @Test
    fun aTapOnAChip_removesIt() {
        show()
        type("linux, kernel,")

        compose.onNodeWithTag("topic-keyword-linux").performClick()
        compose.waitForIdle()

        assertEquals(listOf("kernel"), keywords)
    }

    @Test
    fun theButton_namesTheTopic_andSaysAnywayUnderTheWarning() {
        show()
        val button = compose.onNodeWithTag("topic-save")
        button.assertTextEquals(string(Res.string.topics_add_unnamed))
        compose.onNodeWithTag("topic-name").performTextInput("Linux")
        button.assertTextEquals(string(Res.string.topics_add_named, "Linux"))

        preview.result = found(1)
        type("linux")
        // The view model's delay runs on the main looper, not on Compose's clock.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(EditTopicViewModel.PREVIEW_DEBOUNCE_MS))
        compose.waitForIdle()

        compose.onNodeWithTag("topic-preview-little").assertExists()
        button.assertTextEquals(string(Res.string.topics_add_anyway))
    }

    @Test
    fun moreHitsThanWereChecked_areSaidAsAtLeast_andNoneYetAsSuch() {
        preview.result = found(57, more = true)
        show()
        type("linux")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        compose.waitForIdle()
        compose.onNodeWithText("57+ stories this week on Hacker News").assertExists()

        preview.result = found(0, more = true)
        type("x")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        compose.waitForIdle()
        compose.onNodeWithTag("topic-preview-count").assertDoesNotExist()
        compose.onNodeWithTag("topic-preview-note").assertTextEquals(string(Res.string.topics_preview_none_yet))
    }

    @Test
    fun aTakenName_isSaidAtTheName_andSaveClosesOnce() {
        show()
        compose.onNodeWithTag("topic-name").performTextInput("ML")
        type("tensor")

        compose.onNodeWithTag("topic-save").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("topic-name-error").assertTextContains(string(Res.string.topics_error_name_taken))
        assertEquals(emptyList<String?>(), done)

        compose.onNodeWithTag("topic-name").performTextReplacement("Tensors")
        compose.onNodeWithTag("topic-save").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(listOf<String?>("own-00000000"), done)
    }
}
