package com.code7.techupdates.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.AppLinks
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.ImagePrefs
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.nav_settings
import com.code7.techupdates.resources.settings_background_download
import com.code7.techupdates.resources.settings_blocked_close
import com.code7.techupdates.resources.settings_blocked_empty
import com.code7.techupdates.resources.settings_blocked_row
import com.code7.techupdates.resources.settings_blocked_row_summary_none
import com.code7.techupdates.resources.settings_cancel
import com.code7.techupdates.resources.settings_contact
import com.code7.techupdates.resources.settings_density_comfortable
import com.code7.techupdates.resources.settings_density_compact
import com.code7.techupdates.resources.settings_dynamic_color
import com.code7.techupdates.resources.settings_dynamic_color_unsupported
import com.code7.techupdates.resources.settings_images_note
import com.code7.techupdates.resources.settings_mobile_data
import com.code7.techupdates.resources.settings_privacy
import com.code7.techupdates.resources.settings_reset_confirm
import com.code7.techupdates.resources.settings_reset_done
import com.code7.techupdates.resources.settings_reset_message
import com.code7.techupdates.resources.settings_reset_row
import com.code7.techupdates.resources.settings_section_about
import com.code7.techupdates.resources.settings_section_appearance
import com.code7.techupdates.resources.settings_section_downloads
import com.code7.techupdates.resources.settings_section_for_you
import com.code7.techupdates.resources.settings_section_images
import com.code7.techupdates.resources.settings_source
import com.code7.techupdates.resources.settings_theme_dark
import com.code7.techupdates.resources.settings_theme_light
import com.code7.techupdates.resources.settings_theme_system_short
import com.code7.techupdates.resources.settings_unblock_description
import com.code7.techupdates.resources.settings_version_footer
import com.code7.techupdates.resources.sources_none_on
import com.code7.techupdates.ui.comments.FakeModeration
import com.code7.techupdates.ui.foryou.FakeLearnerData
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val appearance = FakeAppearance()
    private val learner = FakeLearnerData()
    private val background = FakeBackgroundFetch()
    private val images = FakeImages()
    private val moderation = FakeModeration()
    private val sources = FakeSourceSettings()
    private var sourcesOpened = 0

    private fun viewModel(dynamicColorSupported: Boolean) =
        SettingsViewModel(
            appearance,
            background,
            images,
            learner,
            moderation,
            dynamicColorSupported,
            versionLabel = "v1.2.3 (4)",
            sources = sources,
        )

    private fun launch(dynamicColorSupported: Boolean = true) {
        val viewModel = viewModel(dynamicColorSupported)
        compose.setContent {
            Code7Theme(dynamicColor = false) { SettingsRoute(viewModel, onOpenSources = { sourcesOpened++ }) }
        }
        compose.waitForIdle()
    }

    private fun dialogButton(label: StringResource) =
        compose.onNode(hasText(string(label)) and hasAnyAncestor(isDialog()))

    @Test
    fun topLevelScreen_hasNoBackArrow() {
        launch()
        compose.onNodeWithText(string(Res.string.nav_settings)).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(Res.string.icon_back)).assertDoesNotExist()
    }

    @Test
    fun sourcesRow_namesTheSourcesThatAreOn_andOpensThem() {
        launch()
        compose.onNodeWithTag("settings-sources").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Hacker News").assertIsDisplayed()

        runBlocking {
            sources.setEnabled("lwn", true)
            sources.setEnabled("nasa", true)
        }
        compose.awaitText("Hacker News, LWN, NASA")

        compose.onNodeWithTag("settings-sources").performClick()
        assertEquals(1, sourcesOpened)
    }

    @Test
    fun sourcesRow_saysWhenNoneIsOn() {
        runBlocking { sources.setEnabled("hn", false) }
        launch()
        compose.onNodeWithText(string(Res.string.sources_none_on)).assertIsDisplayed()
    }

    @Test
    fun themeSelection_persistsInStore() {
        launch()
        compose.onNodeWithText(string(Res.string.settings_theme_system_short)).assertIsSelected()
        compose.onNodeWithText(string(Res.string.settings_theme_dark)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(Res.string.settings_theme_dark)).assertIsSelected()
        assertEquals(ThemeMode.DARK, appearance.themeMode.value)
    }

    @Test
    fun storedTheme_isSelectedOnOpen() {
        appearance.themeMode.value = ThemeMode.LIGHT
        launch()
        compose.onNodeWithText(string(Res.string.settings_theme_light)).assertIsSelected()
        compose.onNodeWithText(string(Res.string.settings_version_footer, "v1.2.3 (4)")).assertExists()
    }

    @Test
    fun densitySelection_persistsInStore() {
        launch()
        compose.onNodeWithText(string(Res.string.settings_density_comfortable)).assertIsSelected()
        compose.onNodeWithText(string(Res.string.settings_density_compact)).assertIsNotSelected().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(Res.string.settings_density_compact)).assertIsSelected()
        compose.onNodeWithText(string(Res.string.settings_density_comfortable)).assertIsNotSelected()
        assertEquals(Density.COMPACT, appearance.density.value)
        // The other segmented control is untouched.
        compose.onNodeWithText(string(Res.string.settings_theme_system_short)).assertIsSelected()
        assertEquals(ThemeMode.SYSTEM, appearance.themeMode.value)
    }

    @Test
    fun storedDensity_isSelectedOnOpen() {
        appearance.density.value = Density.COMPACT
        launch()
        compose.onNodeWithText(string(Res.string.settings_density_compact)).assertIsSelected()
    }

    @Test
    fun choices_areTouchSizedTabs() {
        launch()
        listOf(
            Res.string.settings_theme_system_short,
            Res.string.settings_theme_light,
            Res.string.settings_theme_dark,
            Res.string.settings_density_comfortable,
            Res.string.settings_density_compact,
        ).forEach {
            compose
                .onNodeWithText(string(it))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun rows_areTouchSized() {
        launch()
        listOf(
            Res.string.settings_dynamic_color,
            Res.string.settings_reset_row,
            Res.string.settings_source,
            Res.string.settings_privacy,
        ).forEach { compose.onNodeWithText(string(it)).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun sectionLabels_areHeadingsReadAsWritten() {
        launch()
        listOf(
            Res.string.settings_section_appearance,
            Res.string.settings_section_images,
            Res.string.settings_section_downloads,
            Res.string.settings_section_for_you,
            Res.string.settings_contact,
            Res.string.settings_section_about,
        ).forEach { compose.onNode(hasText(string(it)) and isHeading()).assertExists() }
    }

    @Test
    fun dynamicColor_togglesTheStore() {
        launch()
        compose.onNodeWithText(string(Res.string.settings_dynamic_color)).assertIsOff().performClick()
        compose.onNodeWithText(string(Res.string.settings_dynamic_color)).assertIsOn()
        assertEquals(true, appearance.dynamicColor.value)
    }

    @Test
    fun backgroundDownload_switchesTheStore() {
        launch()
        val download = compose.onNodeWithText(string(Res.string.settings_background_download))
        val mobile = compose.onNodeWithText(string(Res.string.settings_mobile_data))
        download.performScrollTo().assertIsOn()
        mobile.performScrollTo().assertIsOff().performClick()
        mobile.assertIsOn()
        assertEquals(BackgroundFetchPrefs(enabled = true, onMobileData = true), background.backgroundFetch.value)
        download.performScrollTo().performClick()
        download.assertIsOff()
        // Mobile data only matters while background downloads are on.
        mobile.assertIsNotEnabled().assertIsOff()
        assertEquals(BackgroundFetchPrefs(enabled = false, onMobileData = true), background.backgroundFetch.value)
    }

    @Test
    fun images_defaultOn_andToggleTheStore() {
        launch()
        val show = compose.onNodeWithTag("settings-show-images")
        val wifi = compose.onNodeWithTag("settings-images-wifi-only")
        show.performScrollTo().assertIsOn().assertIsEnabled()
        wifi.performScrollTo().assertIsOn().assertIsEnabled()
        compose.onNodeWithText(string(Res.string.settings_images_note)).assertExists()
        wifi.performClick()
        wifi.assertIsOff()
        assertEquals(ImagePrefs(show = true, wifiOnly = false), images.images.value)
    }

    @Test
    fun wifiOnly_isDisabledWhileShowImagesIsOff() {
        launch()
        compose.onNodeWithTag("settings-show-images").performScrollTo().performClick()
        compose.onNodeWithTag("settings-show-images").assertIsOff()
        compose.onNodeWithTag("settings-images-wifi-only").assertIsNotEnabled()
        assertEquals(ImagePrefs(show = false, wifiOnly = true), images.images.value)
        compose.onNodeWithTag("settings-show-images").performClick()
        compose.onNodeWithTag("settings-images-wifi-only").assertIsEnabled().assertIsOn()
    }

    @Test
    fun dynamicColor_isDisabledWhenUnsupported() {
        launch(dynamicColorSupported = false)
        compose.onNodeWithText(string(Res.string.settings_dynamic_color)).assertIsNotEnabled().assertIsOff()
        compose.onNodeWithText(string(Res.string.settings_dynamic_color_unsupported)).assertIsDisplayed()
    }

    @Test
    fun aboutRows_openTheExistingLinks() {
        val opened = mutableListOf<String>()
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                SettingsScreen(SettingsUiState(isLoading = false), SettingsActions(onOpenLink = { opened += it }))
            }
        }
        compose.onNodeWithText(string(Res.string.settings_source)).performScrollTo().performClick()
        compose.onNodeWithText(string(Res.string.settings_privacy)).performScrollTo().performClick()
        assertEquals(listOf(AppLinks.SOURCE_REPO, AppLinks.PRIVACY_POLICY), opened)
    }

    @Test
    fun contactRows_showTheAddresses_andOpenThem() {
        val mails = mutableListOf<String>()
        val opened = mutableListOf<String>()
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                SettingsScreen(
                    SettingsUiState(isLoading = false),
                    SettingsActions(onSendMail = { mails += it }, onOpenLink = { opened += it }),
                )
            }
        }
        compose.onNodeWithText("support@agent7jacob.com", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("agent7jacob.com/support", useUnmergedTree = true).assertExists()
        compose
            .onNodeWithTag("settings-contact-email")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithTag("settings-contact-page")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(listOf("mailto:support@agent7jacob.com"), mails)
        assertEquals(listOf(AppLinks.SUPPORT_PAGE), opened)
    }

    @Test
    fun contactButton_bringsTheWholeSectionOnScreen() {
        launch()
        compose.onNodeWithTag("settings-contact-page").assertIsNotDisplayed()
        compose.onNodeWithTag("settings-contact").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNode(hasText(string(Res.string.settings_contact)) and isHeading()).assertIsDisplayed()
        compose.onNodeWithText("support@agent7jacob.com", useUnmergedTree = true).assertIsDisplayed()
        val bottom = compose.onRoot().getUnclippedBoundsInRoot().bottom
        val last = compose.onNodeWithTag("settings-contact-page").assertIsDisplayed()
        assertTrue(last.getUnclippedBoundsInRoot().bottom <= bottom)
    }

    @Test
    @Config(qualifiers = UiTestDevice.TABLET_PORTRAIT)
    fun contactButton_onUprightTablet() = contactButton_showsTheSection()

    @Test
    @Config(qualifiers = UiTestDevice.TABLET_LANDSCAPE)
    fun contactButton_onWideTablet() = contactButton_showsTheSection()

    private fun contactButton_showsTheSection() {
        launch()
        compose.onNodeWithTag("settings-contact").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("support@agent7jacob.com", useUnmergedTree = true).assertIsDisplayed()
        val bottom = compose.onRoot().getUnclippedBoundsInRoot().bottom
        val last = compose.onNodeWithTag("settings-contact-page").assertIsDisplayed()
        assertTrue(last.getUnclippedBoundsInRoot().bottom <= bottom)
    }

    @Test
    fun resetLearning_cancelKeepsModel() {
        launch()
        compose.onNodeWithText(string(Res.string.settings_reset_row)).performScrollTo().performClick()
        compose.onNodeWithText(string(Res.string.settings_reset_message)).assertIsDisplayed()
        dialogButton(Res.string.settings_cancel).performClick()
        compose.onNodeWithText(string(Res.string.settings_reset_message)).assertDoesNotExist()
        assertEquals(0, learner.resets)
    }

    @Test
    fun resetLearning_confirmResetsAndShowsSnackbar() {
        launch()
        compose.onNodeWithText(string(Res.string.settings_reset_row)).performScrollTo().performClick()
        dialogButton(Res.string.settings_reset_confirm).performClick()
        compose.awaitText(string(Res.string.settings_reset_done))
        assertEquals(1, learner.resets)
    }

    @Test
    fun blockedUsers_rowOpensTheList_andUnblockRemovesTheAuthor() {
        moderation.blocked.value = setOf("pg", "alice")
        launch()
        compose
            .onNodeWithText(
                string(Res.string.settings_blocked_row),
            ).performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithText("alice").assertIsDisplayed()
        compose.onNodeWithText("pg").assertIsDisplayed()
        compose.onNodeWithContentDescription(unblockLabel("alice")).assertHeightIsAtLeast(48.dp).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("alice").assertDoesNotExist()
        compose.onNodeWithText("pg").assertIsDisplayed()
        assertEquals(setOf("pg"), moderation.blocked.value)
        dialogButton(Res.string.settings_blocked_close).performClick()
        compose.onNodeWithText("pg").assertDoesNotExist()
    }

    @Test
    fun blockedUsers_emptyListSaysSo() {
        launch()
        compose
            .onNodeWithText(
                string(Res.string.settings_blocked_row_summary_none),
            ).performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.settings_blocked_row)).performScrollTo().performClick()
        compose.onNodeWithText(string(Res.string.settings_blocked_empty)).assertIsDisplayed()
    }

    private fun unblockLabel(author: String) =
        runBlocking { getString(Res.string.settings_unblock_description, author) }
}
