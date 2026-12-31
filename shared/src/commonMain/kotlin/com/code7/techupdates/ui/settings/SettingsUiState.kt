package com.code7.techupdates.ui.settings

import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.ThemeMode

/** Settings / About screen. [isLoading] is true until the stored settings have been read. */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    /** Dynamic colour needs Android 12+; below that the switch is shown disabled. */
    val dynamicColorSupported: Boolean = true,
    val density: Density = Density.COMFORTABLE,
    /** "Show images". */
    val showImages: Boolean = true,
    /** "Only on Wi-Fi"; only matters while [showImages] is on. */
    val imagesWifiOnly: Boolean = true,
    /** "Sounds". */
    val soundsOn: Boolean = true,
    /** "Vibration". */
    val vibrationOn: Boolean = true,
    /** "Download articles in the background". */
    val backgroundDownload: Boolean = true,
    /** "Also on mobile data"; only matters while [backgroundDownload] is on. */
    val downloadOnMobileData: Boolean = false,
    val confirmingReset: Boolean = false,
    val versionLabel: String = "",
    /** Authors blocked from comments (task 1116), sorted. */
    val blockedAuthors: List<String> = emptyList(),
    /** The "Blocked users" list is open. */
    val showingBlocked: Boolean = false,
    /** The sources that are on, by name, in the order of the Sources screen. */
    val sourceNames: List<String> = emptyList(),
    /** The topics that are shown, in the user's order. */
    val shownTopics: List<FeedTopic> = FeedTopic.Defaults,
)

/** One-off events (snackbars). */
sealed interface SettingsEvent {
    data object LearningReset : SettingsEvent
}

/** UI callbacks, defaulted for previews. */
data class SettingsActions(
    val onBack: () -> Unit = {},
    val onOpenSources: () -> Unit = {},
    val onOpenTopics: () -> Unit = {},
    val onSelectTheme: (ThemeMode) -> Unit = {},
    val onDynamicColorChange: (Boolean) -> Unit = {},
    val onSelectDensity: (Density) -> Unit = {},
    val onShowImagesChange: (Boolean) -> Unit = {},
    val onImagesWifiOnlyChange: (Boolean) -> Unit = {},
    val onSoundsChange: (Boolean) -> Unit = {},
    val onVibrationChange: (Boolean) -> Unit = {},
    val onBackgroundDownloadChange: (Boolean) -> Unit = {},
    val onMobileDataChange: (Boolean) -> Unit = {},
    val onRequestReset: () -> Unit = {},
    val onDismissReset: () -> Unit = {},
    val onConfirmReset: () -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
    val onSendMail: (String) -> Unit = {},
    val onOpenBlocked: () -> Unit = {},
    val onCloseBlocked: () -> Unit = {},
    val onUnblock: (String) -> Unit = {},
)
