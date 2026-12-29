package com.code7.techupdates.ui.settings

import com.code7.techupdates.data.local.AppearanceSettings
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.BackgroundFetchSettings
import com.code7.techupdates.data.local.FeedbackPrefs
import com.code7.techupdates.data.local.FeedbackSettings
import com.code7.techupdates.data.local.ImagePrefs
import com.code7.techupdates.data.local.ImageSettings
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAppearance(
    theme: ThemeMode = ThemeMode.SYSTEM,
    dynamic: Boolean = false,
    density: Density = Density.COMFORTABLE,
) : AppearanceSettings {
    override val themeMode = MutableStateFlow(theme)
    override val dynamicColor = MutableStateFlow(dynamic)
    override val density = MutableStateFlow(density)

    override suspend fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dynamicColor.value = enabled
    }

    override suspend fun setDensity(density: Density) {
        this.density.value = density
    }
}

class FakeBackgroundFetch(
    prefs: BackgroundFetchPrefs = BackgroundFetchPrefs(),
) : BackgroundFetchSettings {
    override val backgroundFetch = MutableStateFlow(prefs)

    override suspend fun setBackgroundDownload(enabled: Boolean) {
        backgroundFetch.value = backgroundFetch.value.copy(enabled = enabled)
    }

    override suspend fun setDownloadOnMobileData(enabled: Boolean) {
        backgroundFetch.value = backgroundFetch.value.copy(onMobileData = enabled)
    }
}

class FakeFeedback(
    prefs: FeedbackPrefs = FeedbackPrefs(),
) : FeedbackSettings {
    override val feedback = MutableStateFlow(prefs)

    override suspend fun setSounds(enabled: Boolean) {
        feedback.value = feedback.value.copy(sounds = enabled)
    }

    override suspend fun setVibration(enabled: Boolean) {
        feedback.value = feedback.value.copy(vibration = enabled)
    }
}

class FakeImages(
    prefs: ImagePrefs = ImagePrefs(),
) : ImageSettings {
    override val images = MutableStateFlow(prefs)

    override suspend fun setShowImages(enabled: Boolean) {
        images.value = images.value.copy(show = enabled)
    }

    override suspend fun setImagesWifiOnly(enabled: Boolean) {
        images.value = images.value.copy(wifiOnly = enabled)
    }
}
