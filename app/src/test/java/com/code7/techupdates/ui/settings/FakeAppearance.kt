package com.code7.techupdates.ui.settings

import com.code7.techupdates.data.local.AppearanceSettings
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.BackgroundFetchSettings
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
