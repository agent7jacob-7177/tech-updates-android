package com.code7.techupdates.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.newStore() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("settings.preferences_pb") }

    @Test
    fun defaults() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsStore(newStore())
            assertEquals("top", settings.selectedFeed.first())
            assertEquals("", settings.selectedTopic.first())
            assertEquals(ThemeMode.SYSTEM, settings.themeMode.first())
            assertFalse(settings.dynamicColor.first())
            assertEquals(Density.COMFORTABLE, settings.density.first())
            assertEquals(BackgroundFetchPrefs(enabled = true, onMobileData = false), settings.backgroundFetch.first())
            assertEquals(ImagePrefs(show = true, wifiOnly = true), settings.images.first())
            assertEquals(FeedbackPrefs(sounds = true, vibration = true), settings.feedback.first())
            assertFalse(settings.swipeHintSeen.first())
        }

    @Test
    fun persistsFeedbackAndTheSwipeHint() =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            val settings = SettingsStore(store)
            settings.setSounds(false)
            assertEquals(FeedbackPrefs(sounds = false, vibration = true), settings.feedback.first())
            settings.setVibration(false)
            settings.setSwipeHintSeen()
            // A second store on the same data reads what the first wrote.
            assertEquals(FeedbackPrefs(sounds = false, vibration = false), SettingsStore(store).feedback.first())
            assertTrue(SettingsStore(store).swipeHintSeen.first())
        }

    @Test
    fun persistsImages() =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            val settings = SettingsStore(store)
            settings.setImagesWifiOnly(false)
            assertEquals(ImagePrefs(show = true, wifiOnly = false), settings.images.first())
            settings.setShowImages(false)
            assertEquals(ImagePrefs(show = false, wifiOnly = false), settings.images.first())
            // A second store on the same data reads what the first wrote.
            assertEquals(ImagePrefs(show = false, wifiOnly = false), SettingsStore(store).images.first())
            settings.setShowImages(true)
            settings.setImagesWifiOnly(true)
            assertEquals(ImagePrefs(), settings.images.first())
        }

    @Test
    fun persistsBackgroundFetch() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsStore(newStore())
            settings.setDownloadOnMobileData(true)
            assertEquals(BackgroundFetchPrefs(enabled = true, onMobileData = true), settings.backgroundFetch.first())
            settings.setBackgroundDownload(false)
            assertEquals(BackgroundFetchPrefs(enabled = false, onMobileData = true), settings.backgroundFetch.first())
            settings.setBackgroundDownload(true)
            settings.setDownloadOnMobileData(false)
            assertEquals(BackgroundFetchPrefs(), settings.backgroundFetch.first())
        }

    @Test
    fun persistsAppearance() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsStore(newStore())
            settings.setThemeMode(ThemeMode.DARK)
            settings.setDynamicColor(true)
            assertEquals(ThemeMode.DARK, settings.themeMode.first())
            assertTrue(settings.dynamicColor.first())
            settings.setDynamicColor(false)
            assertFalse(settings.dynamicColor.first())
        }

    @Test
    fun persistsDensity() =
        runTest(UnconfinedTestDispatcher()) {
            val ds = newStore()
            val settings = SettingsStore(ds)
            Density.entries.reversed().forEach { density ->
                settings.setDensity(density)
                assertEquals(density, settings.density.first())
                assertEquals(density.id, ds.data.first()[stringPreferencesKey("density")])
            }
        }

    @Test
    fun unknownDensity_fallsBackToComfortable() =
        runTest(UnconfinedTestDispatcher()) {
            val ds = newStore()
            ds.edit { it[stringPreferencesKey("density")] = "cosy" }
            assertEquals(Density.COMFORTABLE, SettingsStore(ds).density.first())
        }

    @Test
    fun unknownTheme_fallsBackToSystem() =
        runTest(UnconfinedTestDispatcher()) {
            val ds = newStore()
            ds.edit { it[stringPreferencesKey("theme")] = "sepia" }
            assertEquals(ThemeMode.SYSTEM, SettingsStore(ds).themeMode.first())
        }

    @Test
    fun persistsSelection() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsStore(newStore())
            settings.setSelectedFeed("foryou")
            settings.setSelectedTopic("AI")
            assertEquals("foryou", settings.selectedFeed.first())
            assertEquals("AI", settings.selectedTopic.first())
        }

    @Test
    fun persistsMySites() =
        runTest(UnconfinedTestDispatcher()) {
            val settings = SettingsStore(newStore())
            settings.setSelectedFeed("sites")
            assertEquals("sites", settings.selectedFeed.first())
        }

    @Test
    fun unknownStoredValues_fallBack() =
        runTest(UnconfinedTestDispatcher()) {
            val ds = newStore()
            ds.edit {
                it[stringPreferencesKey("feed")] = "bogus"
                it[stringPreferencesKey("topic")] = "nope"
            }
            val settings = SettingsStore(ds)
            assertEquals("top", settings.selectedFeed.first())
            assertEquals("", settings.selectedTopic.first())
        }

    @Test(expected = IllegalArgumentException::class)
    fun setSelectedFeed_rejectsUnknown() =
        runTest(UnconfinedTestDispatcher()) {
            SettingsStore(newStore()).setSelectedFeed("bogus")
        }
}
