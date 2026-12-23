package com.code7.techupdates.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Scale
import com.code7.techupdates.ui.common.ReadingMaxWidth
import com.code7.techupdates.ui.components.HeroImageState
import com.code7.techupdates.ui.components.rememberHeroImage
import com.code7.techupdates.ui.components.rememberReduceMotion
import kotlin.math.roundToInt

/** The article page's picture (task 2108): geometry and limits in one place. */
internal object ReaderHeroSpec {
    const val TAG = "reader-hero"

    /** The shape sites make their share pictures in (1200x630), so text on them is not cut off. */
    const val ASPECT = 1200f / 630f

    /** Wide columns stop here, so the title stays on screen in landscape. */
    val MaxHeight = 300.dp
    val GapBelow = 16.dp
    val WideCorners = 16.dp

    /** The article column's own padding, which the picture cancels. */
    val ColumnSidePadding = 20.dp
    val ColumnTopPadding = 18.dp

    /** Smaller pictures (logos, tracking pixels) count as none. */
    const val MIN_WIDTH_PX = 200
    const val MIN_HEIGHT_PX = 100
    const val FADE_MILLIS = 150
}

/** A picture that has loaded for the article page. [visible] is false until it may be shown. */
@Stable
internal class ReaderHero(
    val url: String,
    private val painter: Painter,
    private val alpha: () -> Float,
    val visible: Boolean,
    private val wide: Boolean,
) {
    /** The picture, edge to edge in the reading column, and the gap below it. Draws nothing unless [visible]. */
    @Composable
    fun Picture() {
        if (!visible) return
        val corners = if (wide) ReaderHeroSpec.WideCorners else 0.dp
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .cancelColumnPadding()
                    .graphicsLayer { alpha = alpha() }
                    .clip(RoundedCornerShape(corners))
                    .clearAndSetSemantics { testTag = ReaderHeroSpec.TAG },
        )
        Spacer(Modifier.height(ReaderHeroSpec.GapBelow))
    }
}

private fun Density.heroHeightPx(widthPx: Int): Int =
    minOf((widthPx / ReaderHeroSpec.ASPECT).roundToInt(), ReaderHeroSpec.MaxHeight.roundToPx())

/** Fills the column and its padding, as the first thing in it, taking up only the height below the padding. */
private fun Modifier.cancelColumnPadding(): Modifier =
    layout { measurable, constraints ->
        val side = ReaderHeroSpec.ColumnSidePadding.roundToPx()
        val top = ReaderHeroSpec.ColumnTopPadding.roundToPx()
        val width = constraints.maxWidth + 2 * side
        val height = heroHeightPx(width)
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(constraints.maxWidth, height - top) { placeable.place(-side, -top) }
    }

/**
 * The preview picture of [articleUrl] for the top of the article, or null while there is none to show
 * (not allowed, still being looked up, none found). [columnWidthPx] is the width of the padded column, the
 * picture is decoded at its display size. Once loaded it is shown only if the reader is still at the top
 * of the page, so that the text never moves under them; it then fades in unless animations are off.
 */
@Composable
internal fun rememberReaderHero(
    articleUrl: String?,
    scrollState: ScrollState,
    columnWidthPx: Int,
): ReaderHero? {
    val found = rememberHeroImage(articleUrl) as? HeroImageState.Found
    if (found == null || columnWidthPx <= 0) return null
    val density = LocalDensity.current
    val widthPx = columnWidthPx + with(density) { 2 * ReaderHeroSpec.ColumnSidePadding.roundToPx() }
    val heightPx = with(density) { heroHeightPx(widthPx) }
    val request =
        ImageRequest
            .Builder(LocalPlatformContext.current)
            .data(found.url)
            .size(widthPx, heightPx)
            .scale(Scale.FILL)
            .build()
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    val loaded =
        (state as? AsyncImagePainter.State.Success)?.result?.image?.let {
            it.width >= ReaderHeroSpec.MIN_WIDTH_PX && it.height >= ReaderHeroSpec.MIN_HEIGHT_PX
        } == true
    // Decided once, when the picture is ready: late arrivals are not inserted above a reader who moved on.
    // Saveable, so turning the device keeps the picture of a reader who has scrolled past it.
    var accepted by rememberSaveable(found.url) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(found.url, loaded) {
        if (loaded && accepted == null) accepted = scrollState.value == 0
    }
    val visible = loaded && accepted == true
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (rememberReduceMotion()) snap() else tween(ReaderHeroSpec.FADE_MILLIS),
        label = "reader-hero-alpha",
    )
    val wide = with(density) { widthPx >= ReadingMaxWidth.roundToPx() }
    return ReaderHero(found.url, painter, { alpha }, visible, wide)
}
