package com.code7.techupdates.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** A top-level destination in [AppBottomBar]. */
data class BottomBarItem(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
)
