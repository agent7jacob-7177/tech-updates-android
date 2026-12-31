package com.code7.techupdates.ui.settings

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.FeedbackPrefs
import com.code7.techupdates.data.local.ImagePrefs
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.comments.FakeModeration
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.topics.inMemoryTopics
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class CountingLearner(
    delegate: LearnerStore = FakeLearner(),
) : LearnerStore by delegate {
    var resets = 0

    override suspend fun reset() {
        resets++
    }
}

class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val appearance = FakeAppearance()
    private val learner = CountingLearner()
    private val background = FakeBackgroundFetch()
    private val images = FakeImages()
    private val touch = FakeFeedback()
    private val moderation = FakeModeration()
    private val topics = inMemoryTopics()
    private val sources = FakeSourceSettings()

    private fun viewModel(dynamicSupported: Boolean = true) =
        SettingsViewModel(
            appearance,
            background,
            images,
            learner,
            moderation,
            dynamicSupported,
            versionLabel = "v1.2.3 (4)",
            sources = sources,
            feedback = touch,
            topics = topics,
        )

    private suspend fun ReceiveTurbine<SettingsUiState>.awaitUntil(
        predicate: (SettingsUiState) -> Boolean,
    ): SettingsUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    @Test
    fun initial_isLoadingThenShowsStoredSettings() =
        runTest {
            appearance.themeMode.value = ThemeMode.DARK
            appearance.dynamicColor.value = true
            val vm = viewModel()
            assertTrue(vm.uiState.value.isLoading)
            assertFalse(vm.uiState.value.dynamicColor)
            assertEquals("v1.2.3 (4)", vm.uiState.value.versionLabel)
            vm.uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertEquals(ThemeMode.DARK, state.themeMode)
                assertTrue(state.dynamicColor)
                assertTrue(state.dynamicColorSupported)
                assertFalse(state.confirmingReset)
                assertEquals("v1.2.3 (4)", state.versionLabel)
            }
        }

    @Test
    fun selectTheme_persistsAndUpdatesState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.selectTheme(ThemeMode.LIGHT)
                assertEquals(ThemeMode.LIGHT, awaitUntil { it.themeMode == ThemeMode.LIGHT }.themeMode)
                assertEquals(ThemeMode.LIGHT, appearance.themeMode.value)
                vm.selectTheme(ThemeMode.SYSTEM)
                awaitUntil { it.themeMode == ThemeMode.SYSTEM }
            }
        }

    @Test
    fun setDynamicColor_persistsAndUpdatesState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading && !it.dynamicColor }
                vm.setDynamicColor(true)
                awaitUntil { it.dynamicColor }
                assertTrue(appearance.dynamicColor.value)
                vm.setDynamicColor(false)
                awaitUntil { !it.dynamicColor }
                assertFalse(appearance.dynamicColor.value)
            }
        }

    @Test
    fun setDynamicColor_ignoredWhenUnsupported() =
        runTest {
            val vm = viewModel(dynamicSupported = false)
            vm.uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertFalse(state.dynamicColorSupported)
                vm.setDynamicColor(true)
                expectNoEvents()
                assertFalse(appearance.dynamicColor.value)
            }
        }

    @Test
    fun density_startsComfortable() =
        runTest {
            val vm = viewModel()
            assertEquals(Density.COMFORTABLE, vm.uiState.value.density)
            vm.uiState.test { assertEquals(Density.COMFORTABLE, awaitUntil { !it.isLoading }.density) }
        }

    @Test
    fun density_showsStoredValue() =
        runTest {
            appearance.density.value = Density.COMPACT
            viewModel().uiState.test { assertEquals(Density.COMPACT, awaitUntil { !it.isLoading }.density) }
        }

    @Test
    fun selectDensity_persistsAndUpdatesState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.selectDensity(Density.COMPACT)
                assertEquals(Density.COMPACT, awaitItem().density)
                assertEquals(Density.COMPACT, appearance.density.value)
                vm.selectDensity(Density.COMFORTABLE)
                assertEquals(Density.COMFORTABLE, awaitItem().density)
                assertEquals(Density.COMFORTABLE, appearance.density.value)
            }
        }

    @Test
    fun images_defaultToShownOnWifiOnly() =
        runTest {
            viewModel().uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertTrue(state.showImages)
                assertTrue(state.imagesWifiOnly)
            }
        }

    @Test
    fun images_showStoredValues() =
        runTest {
            images.images.value = ImagePrefs(show = false, wifiOnly = false)
            viewModel().uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertFalse(state.showImages)
                assertFalse(state.imagesWifiOnly)
            }
        }

    @Test
    fun imageSetters_persistAndUpdateState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.setImagesWifiOnly(false)
                awaitUntil { !it.imagesWifiOnly }
                assertEquals(ImagePrefs(show = true, wifiOnly = false), images.images.value)
                vm.setShowImages(false)
                awaitUntil { !it.showImages }
                assertEquals(ImagePrefs(show = false, wifiOnly = false), images.images.value)
            }
        }

    @Test
    fun soundAndVibration_showStoredValues() =
        runTest {
            touch.feedback.value = FeedbackPrefs(sounds = false, vibration = false)
            viewModel().uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertFalse(state.soundsOn)
                assertFalse(state.vibrationOn)
            }
        }

    @Test
    fun soundAndVibrationSetters_persistAndUpdateState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                val first = awaitUntil { !it.isLoading }
                assertTrue(first.soundsOn)
                assertTrue(first.vibrationOn)
                vm.setSounds(false)
                awaitUntil { !it.soundsOn }
                assertEquals(FeedbackPrefs(sounds = false, vibration = true), touch.feedback.value)
                vm.setVibration(false)
                awaitUntil { !it.vibrationOn }
                assertEquals(FeedbackPrefs(sounds = false, vibration = false), touch.feedback.value)
                vm.setSounds(true)
                awaitUntil { it.soundsOn }
                assertEquals(FeedbackPrefs(sounds = true, vibration = false), touch.feedback.value)
            }
        }

    @Test
    fun backgroundDownload_defaultsOnWithoutMobileData() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertTrue(state.backgroundDownload)
                assertFalse(state.downloadOnMobileData)
            }
        }

    @Test
    fun backgroundDownload_showsStoredValues() =
        runTest {
            background.backgroundFetch.value = BackgroundFetchPrefs(enabled = false, onMobileData = true)
            viewModel().uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertFalse(state.backgroundDownload)
                assertTrue(state.downloadOnMobileData)
            }
        }

    @Test
    fun setBackgroundDownload_persistsAndUpdatesState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.setBackgroundDownload(false)
                awaitUntil { !it.backgroundDownload }
                assertEquals(
                    BackgroundFetchPrefs(enabled = false, onMobileData = false),
                    background.backgroundFetch.value,
                )
                vm.setBackgroundDownload(true)
                awaitUntil { it.backgroundDownload }
                assertTrue(background.backgroundFetch.value.enabled)
            }
        }

    @Test
    fun setDownloadOnMobileData_persistsAndUpdatesState() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.setDownloadOnMobileData(true)
                awaitUntil { it.downloadOnMobileData }
                assertEquals(
                    BackgroundFetchPrefs(enabled = true, onMobileData = true),
                    background.backgroundFetch.value,
                )
                vm.setDownloadOnMobileData(false)
                awaitUntil { !it.downloadOnMobileData }
                assertFalse(background.backgroundFetch.value.onMobileData)
            }
        }

    @Test
    fun requestReset_thenDismiss_doesNotReset() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.requestReset()
                assertTrue(awaitItem().confirmingReset)
                vm.dismissReset()
                assertFalse(awaitItem().confirmingReset)
                assertEquals(0, learner.resets)
            }
        }

    @Test
    fun confirmReset_resetsLearnerAndSendsEvent() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.uiEvents.test {
                    vm.requestReset()
                    vm.confirmReset()
                    assertEquals(SettingsEvent.LearningReset, awaitItem())
                }
                assertFalse(awaitUntil { !it.confirmingReset }.confirmingReset)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(1, learner.resets)
        }

    @Test
    fun blockedAuthors_areListed_andUnblockRemovesThem() =
        runTest {
            moderation.blocked.value = setOf("pg", "alice")
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(
                    listOf("alice", "pg"),
                    awaitUntil { !it.isLoading && it.blockedAuthors.size == 2 }.blockedAuthors,
                )
                vm.unblock("alice")
                assertEquals(listOf("pg"), awaitUntil { it.blockedAuthors.size == 1 }.blockedAuthors)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(setOf("pg"), moderation.blocked.value)
        }

    @Test
    fun blockedList_opensAndCloses() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { !it.isLoading }
                vm.openBlocked()
                assertTrue(awaitItem().showingBlocked)
                vm.closeBlocked()
                assertFalse(awaitItem().showingBlocked)
            }
        }
}
