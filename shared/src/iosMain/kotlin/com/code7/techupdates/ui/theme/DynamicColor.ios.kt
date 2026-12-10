package com.code7.techupdates.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

/** iOS has no wallpaper colours: Settings hides the switch and the app keeps its own palette. */
actual object DynamicColor {
    actual val offered: Boolean get() = false

    actual val supported: Boolean get() = false
}

@Composable
internal actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) DarkColors else LightColors
