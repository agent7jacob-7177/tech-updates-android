package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable

@Composable
actual fun BackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) = androidx.activity.compose.BackHandler(enabled, onBack)
