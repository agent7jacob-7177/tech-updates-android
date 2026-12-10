package com.code7.techupdates.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

/** Settings > Accessibility > Motion > Reduce Motion. */
@Composable
internal actual fun rememberSystemReduceMotion(): Boolean = remember { UIAccessibilityIsReduceMotionEnabled() }
