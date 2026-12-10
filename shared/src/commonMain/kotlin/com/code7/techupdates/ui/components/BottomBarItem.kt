package com.code7.techupdates.ui.components

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** A top-level destination in [AppBottomBar]. */
data class BottomBarItem(
    val route: String,
    val label: StringResource,
    val icon: DrawableResource,
)
