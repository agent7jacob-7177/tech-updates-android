package com.code7.techupdates.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.code7.techupdates.data.HeroImageLookup
import com.code7.techupdates.data.HeroImageSource
import kotlinx.coroutines.CancellationException

/**
 * The preview-picture lookup and whether pictures may load right now ("Show images" and "Only on Wi-Fi",
 * see `AppContainer.imagesAllowed`). `App` provides it once; screens ask with [rememberHeroImage].
 */
@Immutable
data class HeroImages(
    val source: HeroImageSource,
    val allowed: Boolean,
)

/** Null (the default) means no pictures and no lookups: previews and tests that do not provide it. */
val LocalHeroImages: ProvidableCompositionLocal<HeroImages?> = compositionLocalOf { null }

/** Where an article's preview picture stands. */
sealed interface HeroImageState {
    /** The lookup is running. */
    data object Loading : HeroImageState

    /** No picture: not allowed, no URL, nothing provided, or the page has none. */
    data object None : HeroImageState

    data class Found(
        val url: String,
    ) : HeroImageState
}

/**
 * The preview picture of the article at [articleUrl]: what is remembered first, then the lookup. The
 * lookup stops when the caller leaves the composition. Turning pictures off gives [HeroImageState.None] at
 * once, turning them on starts the lookup, and a new URL never shows the previous story's picture.
 */
@Composable
fun rememberHeroImage(articleUrl: String?): HeroImageState {
    val heroes = LocalHeroImages.current
    val source = heroes?.source
    val allowed = heroes?.allowed == true && articleUrl != null
    var state by remember(source, articleUrl, allowed) { mutableStateOf<HeroImageState>(HeroImageState.Loading) }
    LaunchedEffect(source, articleUrl, allowed) {
        if (source != null && articleUrl != null && allowed) state = lookUp(source, articleUrl)
    }
    return if (allowed) state else HeroImageState.None
}

private suspend fun lookUp(
    source: HeroImageSource,
    articleUrl: String,
): HeroImageState =
    try {
        val url =
            when (val known = source.cached(articleUrl)) {
                is HeroImageLookup.Found -> known.url
                HeroImageLookup.None -> null
                HeroImageLookup.Unknown -> source.find(articleUrl)
            }
        if (url == null) HeroImageState.None else HeroImageState.Found(url)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        HeroImageState.None
    }
