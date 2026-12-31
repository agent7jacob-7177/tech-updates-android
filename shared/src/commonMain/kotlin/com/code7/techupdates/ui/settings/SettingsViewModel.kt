package com.code7.techupdates.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.CommentModeration
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.local.AppearanceSettings
import com.code7.techupdates.data.local.BackgroundFetchSettings
import com.code7.techupdates.data.local.FeedbackSettings
import com.code7.techupdates.data.local.ImageSettings
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.theme.DynamicColor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings / About: theme, dynamic colour, density, sounds and vibration, background downloads, and resetting
 * the "For you" learner (JS `Learner.reset`). The background job follows the stored switches
 * (`syncBackgroundFetch`).
 *
 * One function per settings action and one constructor seam per kind of setting, hence the suppressions.
 */
@Suppress("TooManyFunctions", "LongParameterList")
class SettingsViewModel(
    private val settings: AppearanceSettings,
    private val background: BackgroundFetchSettings,
    private val images: ImageSettings,
    private val learner: LearnerStore,
    private val moderation: CommentModeration,
    private val dynamicColorSupported: Boolean,
    private val versionLabel: String,
    sources: SourceSettings,
    private val feedback: FeedbackSettings,
    topics: TopicSettings,
) : ViewModel() {
    private val confirmingReset = MutableStateFlow(false)
    private val showingBlocked = MutableStateFlow(false)
    private val events = Channel<SettingsEvent>(Channel.BUFFERED)

    val uiEvents: Flow<SettingsEvent> = events.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> =
        combine(
            combine(
                settings.themeMode,
                settings.dynamicColor,
                settings.density,
                background.backgroundFetch,
                confirmingReset,
            ) { theme, dynamic, density, fetch, confirming ->
                SettingsUiState(
                    isLoading = false,
                    themeMode = theme,
                    dynamicColor = dynamic,
                    dynamicColorSupported = dynamicColorSupported,
                    density = density,
                    backgroundDownload = fetch.enabled,
                    downloadOnMobileData = fetch.onMobileData,
                    confirmingReset = confirming,
                    versionLabel = versionLabel,
                )
            },
            moderation.blockedAuthors,
            showingBlocked,
            images.images,
            sources.sources,
        ) { base, blocked, showing, pictures, all ->
            base.copy(
                sourceNames = all.filter { it.enabled }.map { it.name },
                blockedAuthors = blocked,
                showingBlocked = showing,
                showImages = pictures.show,
                imagesWifiOnly = pictures.wifiOnly,
            )
        }.combine(feedback.feedback) { base, touch ->
            base.copy(soundsOn = touch.sounds, vibrationOn = touch.vibration)
        }.combine(topics.topics) { base, all ->
            base.copy(shownTopics = all.filter { it.visible })
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            SettingsUiState(dynamicColorSupported = dynamicColorSupported, versionLabel = versionLabel),
        )

    fun selectTheme(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        if (!dynamicColorSupported) return
        viewModelScope.launch { settings.setDynamicColor(enabled) }
    }

    fun selectDensity(density: Density) {
        viewModelScope.launch { settings.setDensity(density) }
    }

    fun setShowImages(enabled: Boolean) {
        viewModelScope.launch { images.setShowImages(enabled) }
    }

    fun setImagesWifiOnly(enabled: Boolean) {
        viewModelScope.launch { images.setImagesWifiOnly(enabled) }
    }

    fun setSounds(enabled: Boolean) {
        viewModelScope.launch { feedback.setSounds(enabled) }
    }

    fun setVibration(enabled: Boolean) {
        viewModelScope.launch { feedback.setVibration(enabled) }
    }

    fun setBackgroundDownload(enabled: Boolean) {
        viewModelScope.launch { background.setBackgroundDownload(enabled) }
    }

    fun setDownloadOnMobileData(enabled: Boolean) {
        viewModelScope.launch { background.setDownloadOnMobileData(enabled) }
    }

    /** "Reset For-you learning": asks for confirmation first. */
    fun requestReset() {
        confirmingReset.value = true
    }

    fun dismissReset() {
        confirmingReset.value = false
    }

    fun confirmReset() {
        confirmingReset.value = false
        viewModelScope.launch {
            learner.reset()
            events.send(SettingsEvent.LearningReset)
        }
    }

    /** "Blocked users": opens the list. */
    fun openBlocked() {
        showingBlocked.value = true
    }

    fun closeBlocked() {
        showingBlocked.value = false
    }

    fun unblock(author: String) {
        viewModelScope.launch { moderation.unblock(author) }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    SettingsViewModel(
                        settings = container.settings,
                        background = container.settings,
                        images = container.settings,
                        learner = container.learnerStore,
                        moderation = container.commentModeration,
                        dynamicColorSupported = DynamicColor.supported,
                        versionLabel = container.versionLabel,
                        sources = container.sourceSettings,
                        feedback = container.settings,
                        topics = container.topicSettings,
                    )
                }
            }
    }
}
