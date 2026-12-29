package com.code7.techupdates.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.code7.techupdates.AppGraph
import com.code7.techupdates.ui.components.HeroImages
import com.code7.techupdates.ui.components.LocalHeroImages
import com.code7.techupdates.ui.feedback.ProvideTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.DynamicColor
import com.code7.techupdates.ui.theme.LocalDensityMode

/**
 * The whole app inside the platform window: theme, row density and navigation ([AppRoot]).
 * [deepLinkStoryId] is a story to open from a web reader link; [onDeepLinkHandled] clears it.
 * [startRoute] is a screen to open at launch (see [AppRoot]).
 */
@Composable
fun App(
    appearance: Appearance,
    darkTheme: Boolean,
    deepLinkStoryId: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    startRoute: String? = null,
) {
    val container = AppGraph.container
    val allowed by remember(container) { container.imagesAllowed }.collectAsStateWithLifecycle(initialValue = false)
    val heroImages = remember(container, allowed) { HeroImages(container.heroImages, allowed) }
    Code7Theme(
        darkTheme = darkTheme,
        dynamicColor = appearance.dynamicColor && DynamicColor.supported,
    ) {
        CompositionLocalProvider(
            LocalDensityMode provides appearance.density,
            LocalHeroImages provides heroImages,
        ) {
            ProvideTouchFeedback {
                AppRoot(
                    deepLinkStoryId = deepLinkStoryId,
                    onDeepLinkHandled = onDeepLinkHandled,
                    startRoute = startRoute,
                )
            }
        }
    }
}

/** [App] with the stored appearance from [AppGraph]; shows nothing until it is loaded (the iOS entry point). */
@Composable
fun App(
    deepLinkStoryId: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    startRoute: String? = null,
) {
    val settings = AppGraph.container.settings
    val appearance by remember(settings) { settings.appearance() }.collectAsStateWithLifecycle(initialValue = null)
    val current = appearance ?: return
    App(
        appearance = current,
        darkTheme = current.themeMode.isDark(isSystemInDarkTheme()),
        deepLinkStoryId = deepLinkStoryId,
        onDeepLinkHandled = onDeepLinkHandled,
        startRoute = startRoute,
    )
}
