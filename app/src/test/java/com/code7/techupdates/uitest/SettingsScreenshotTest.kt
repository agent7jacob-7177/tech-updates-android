package com.code7.techupdates.uitest

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.settings.SettingsActions
import com.code7.techupdates.ui.settings.SettingsScreen
import com.code7.techupdates.ui.settings.SettingsUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings states other than the default one, which [ScreenshotTest] captures. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(
        name: String,
        theme: ThemeMode,
        state: SettingsUiState,
        act: () -> Unit = {},
    ) {
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                SettingsScreen(
                    state.copy(
                        isLoading = false,
                        themeMode = theme,
                        versionLabel = "v0.1.0 (1)",
                        sourceNames = listOf("Hacker News"),
                    ),
                    SettingsActions(),
                )
            }
        }
        compose.waitForIdle()
        act()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    /** As on the board: Compact, with dynamic colour on. */
    private fun compact(theme: ThemeMode) =
        capture("settings_compact", theme, SettingsUiState(density = Density.COMPACT, dynamicColor = true))

    private fun noDynamicColor(theme: ThemeMode) =
        capture("settings_no_dynamic_color", theme, SettingsUiState(dynamicColorSupported = false))

    /** After the top bar's "Contact us". */
    private fun contact(theme: ThemeMode) =
        capture("settings_contact", theme, SettingsUiState()) {
            compose.onNodeWithTag("settings-contact").performClick()
        }

    @Test fun contact_light() = contact(ThemeMode.LIGHT)

    @Test fun contact_dark() = contact(ThemeMode.DARK)

    @Test fun compact_light() = compact(ThemeMode.LIGHT)

    @Test fun compact_dark() = compact(ThemeMode.DARK)

    @Test fun noDynamicColor_light() = noDynamicColor(ThemeMode.LIGHT)

    @Test fun noDynamicColor_dark() = noDynamicColor(ThemeMode.DARK)

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
