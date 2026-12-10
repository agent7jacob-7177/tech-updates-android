package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable

/** Calls [onBack] on the system back action (Android back button/gesture, iOS edge swipe) while [enabled]. */
@Composable
expect fun BackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
)
