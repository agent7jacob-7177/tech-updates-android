package com.code7.techupdates.ui

import com.code7.techupdates.data.local.AppearanceSettings
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The stored appearance options the whole UI depends on. */
data class Appearance(
    val themeMode: ThemeMode,
    val dynamicColor: Boolean,
    val density: Density,
)

/** [Appearance] from the Settings screen's options, re-emitted when any of them changes. */
fun AppearanceSettings.appearance(): Flow<Appearance> = combine(themeMode, dynamicColor, density, ::Appearance)
