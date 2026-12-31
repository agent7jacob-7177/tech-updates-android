package com.code7.techupdates.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.code7.techupdates.data.TopicsText
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.domain.Topic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Persisted feed/topic selection (a seam for fakes in tests). */
interface FeedSettings {
    val selectedFeed: Flow<String>
    val selectedTopic: Flow<String>

    suspend fun setSelectedFeed(feed: String)

    suspend fun setSelectedTopic(topicId: String)
}

/** Appearance options from the Settings screen (a seam for fakes in tests). */
interface AppearanceSettings {
    val themeMode: Flow<ThemeMode>

    /** Material You colours from the wallpaper (Android 12+). */
    val dynamicColor: Flow<Boolean>

    /** How tightly story rows are packed. */
    val density: Flow<Density>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setDensity(density: Density)
}

/** The two background download switches, read together by the scheduler. */
data class BackgroundFetchPrefs(
    /** "Download articles in the background" (on by default). */
    val enabled: Boolean = SettingsStore.DEFAULT_BACKGROUND_DOWNLOAD,
    /** "Also on mobile data" (off by default: Wi-Fi and other unmetered networks only). */
    val onMobileData: Boolean = SettingsStore.DEFAULT_DOWNLOAD_ON_MOBILE_DATA,
)

/** Background download options from the Settings screen (a seam for fakes in tests). */
interface BackgroundFetchSettings {
    val backgroundFetch: Flow<BackgroundFetchPrefs>

    suspend fun setBackgroundDownload(enabled: Boolean)

    suspend fun setDownloadOnMobileData(enabled: Boolean)
}

/** The two picture switches, read together by [com.code7.techupdates.data.imagesAllowedFlow]. */
data class ImagePrefs(
    /** "Show images" (on by default). */
    val show: Boolean = SettingsStore.DEFAULT_SHOW_IMAGES,
    /** "Only on Wi-Fi" (on by default): no pictures on a metered network. */
    val wifiOnly: Boolean = SettingsStore.DEFAULT_IMAGES_WIFI_ONLY,
)

/** Picture options from the Settings screen (a seam for fakes in tests). */
interface ImageSettings {
    val images: Flow<ImagePrefs>

    suspend fun setShowImages(enabled: Boolean)

    suspend fun setImagesWifiOnly(enabled: Boolean)
}

/** The two switches of "Sound and touch", read together by the feedback player. */
data class FeedbackPrefs(
    val sounds: Boolean = SettingsStore.DEFAULT_SOUNDS,
    val vibration: Boolean = SettingsStore.DEFAULT_VIBRATION,
)

/** Sound and vibration options from the Settings screen (a seam for fakes in tests). */
interface FeedbackSettings {
    val feedback: Flow<FeedbackPrefs>

    suspend fun setSounds(enabled: Boolean)

    suspend fun setVibration(enabled: Boolean)
}

/** Whether the reader's hint about swiping has been shown (a seam for fakes in tests). */
interface SwipeHintSettings {
    val swipeHintSeen: Flow<Boolean>

    suspend fun setSwipeHintSeen()
}

/**
 * UI state restored across launches (JS `tu.feed`; the topic is persisted too so the app reopens
 * where it was left). Feed ids are the web app's tab ids.
 */
@Suppress("TooManyFunctions") // one setter per option
class SettingsStore(
    private val dataStore: DataStore<Preferences>,
) : FeedSettings,
    AppearanceSettings,
    BackgroundFetchSettings,
    ImageSettings,
    FeedbackSettings,
    SwipeHintSettings {
    /** Selected tab id; unknown or missing values fall back to [DEFAULT_FEED] (as JS does). */
    override val selectedFeed: Flow<String> =
        dataStore.data
            .map { prefs -> prefs[KEY_FEED]?.takeIf { it in FEEDS } ?: DEFAULT_FEED }
            .distinctUntilChanged()

    /** Selected topic id, built-in or own; "" (All) when it is unknown, hidden or deleted. */
    override val selectedTopic: Flow<String> =
        dataStore.data
            .map { prefs ->
                val topics = TopicsText.decode(prefs[TopicsText.KEY])
                prefs[KEY_TOPIC]?.takeIf { id -> topics.any { it.id == id && it.visible } } ?: ""
            }.distinctUntilChanged()

    override suspend fun setSelectedFeed(feed: String) {
        require(feed in FEEDS) { "Unknown feed: $feed" }
        dataStore.edit { it[KEY_FEED] = feed }
    }

    override suspend fun setSelectedTopic(topicId: String) {
        require(Topic.byId(topicId) != null || TopicsText.isOwnId(topicId)) { "Unknown topic: $topicId" }
        dataStore.edit { it[KEY_TOPIC] = topicId }
    }

    /** Unknown or missing values fall back to [ThemeMode.SYSTEM]. */
    override val themeMode: Flow<ThemeMode> =
        dataStore.data
            .map { prefs -> ThemeMode.fromId(prefs[KEY_THEME]) }
            .distinctUntilChanged()

    override val dynamicColor: Flow<Boolean> =
        dataStore.data
            .map { prefs -> prefs[KEY_DYNAMIC_COLOR] ?: DEFAULT_DYNAMIC_COLOR }
            .distinctUntilChanged()

    /** Unknown or missing values fall back to [Density.COMFORTABLE]. */
    override val density: Flow<Density> =
        dataStore.data
            .map { prefs -> Density.fromId(prefs[KEY_DENSITY]) }
            .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.id }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setDensity(density: Density) {
        dataStore.edit { it[KEY_DENSITY] = density.id }
    }

    override val backgroundFetch: Flow<BackgroundFetchPrefs> =
        dataStore.data
            .map { prefs ->
                BackgroundFetchPrefs(
                    enabled = prefs[KEY_BACKGROUND_DOWNLOAD] ?: DEFAULT_BACKGROUND_DOWNLOAD,
                    onMobileData = prefs[KEY_DOWNLOAD_ON_MOBILE_DATA] ?: DEFAULT_DOWNLOAD_ON_MOBILE_DATA,
                )
            }.distinctUntilChanged()

    override suspend fun setBackgroundDownload(enabled: Boolean) {
        dataStore.edit { it[KEY_BACKGROUND_DOWNLOAD] = enabled }
    }

    override suspend fun setDownloadOnMobileData(enabled: Boolean) {
        dataStore.edit { it[KEY_DOWNLOAD_ON_MOBILE_DATA] = enabled }
    }

    override val images: Flow<ImagePrefs> =
        dataStore.data
            .map { prefs ->
                ImagePrefs(
                    show = prefs[KEY_SHOW_IMAGES] ?: DEFAULT_SHOW_IMAGES,
                    wifiOnly = prefs[KEY_IMAGES_WIFI_ONLY] ?: DEFAULT_IMAGES_WIFI_ONLY,
                )
            }.distinctUntilChanged()

    override suspend fun setShowImages(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_IMAGES] = enabled }
    }

    override suspend fun setImagesWifiOnly(enabled: Boolean) {
        dataStore.edit { it[KEY_IMAGES_WIFI_ONLY] = enabled }
    }

    override val feedback: Flow<FeedbackPrefs> =
        dataStore.data
            .map { prefs ->
                FeedbackPrefs(
                    sounds = prefs[KEY_SOUNDS] ?: DEFAULT_SOUNDS,
                    vibration = prefs[KEY_VIBRATION] ?: DEFAULT_VIBRATION,
                )
            }.distinctUntilChanged()

    override suspend fun setSounds(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUNDS] = enabled }
    }

    override suspend fun setVibration(enabled: Boolean) {
        dataStore.edit { it[KEY_VIBRATION] = enabled }
    }

    override val swipeHintSeen: Flow<Boolean> =
        dataStore.data
            .map { prefs -> prefs[KEY_SWIPE_HINT_SEEN] ?: false }
            .distinctUntilChanged()

    override suspend fun setSwipeHintSeen() {
        dataStore.edit { it[KEY_SWIPE_HINT_SEEN] = true }
    }

    companion object {
        const val DEFAULT_SOUNDS = true
        const val DEFAULT_VIBRATION = true
        const val DEFAULT_SHOW_IMAGES = true
        const val DEFAULT_IMAGES_WIFI_ONLY = true
        const val DEFAULT_FEED = "top"
        const val DEFAULT_BACKGROUND_DOWNLOAD = true
        const val DEFAULT_DOWNLOAD_ON_MOBILE_DATA = false
        const val DEFAULT_DYNAMIC_COLOR = false

        /** JS tab ids (live feeds, "For you", the two library lists) and "sites", saved by older builds. */
        val FEEDS = listOf("top", "new", "week", "foryou", "later", "read", "sites")

        private val KEY_FEED = stringPreferencesKey("feed")
        private val KEY_TOPIC = TopicsText.SELECTED_KEY
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_DENSITY = stringPreferencesKey("density")
        private val KEY_SHOW_IMAGES = booleanPreferencesKey("show_images")
        private val KEY_IMAGES_WIFI_ONLY = booleanPreferencesKey("images_wifi_only")
        private val KEY_SOUNDS = booleanPreferencesKey("sounds")
        private val KEY_VIBRATION = booleanPreferencesKey("vibration")
        private val KEY_SWIPE_HINT_SEEN = booleanPreferencesKey("swipe_hint_seen")
        private val KEY_BACKGROUND_DOWNLOAD = booleanPreferencesKey("background_download")
        private val KEY_DOWNLOAD_ON_MOBILE_DATA = booleanPreferencesKey("download_on_mobile_data")
    }
}
