package com.code7.techupdates.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.code7.techupdates.domain.Density

/** The story row density chosen in Settings (not the screen's pixel density). */
val LocalDensityMode = staticCompositionLocalOf { Density.COMFORTABLE }
