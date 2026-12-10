package com.code7.techupdates.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

/** Material You colours from the wallpaper: Android 12+ only. */
expect object DynamicColor {
    val supported: Boolean
}

/** The wallpaper-based scheme; only called when [DynamicColor.supported]. */
@Composable
internal expect fun dynamicColorScheme(darkTheme: Boolean): ColorScheme
