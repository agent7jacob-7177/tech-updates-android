package com.code7.techupdates.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Scale

/** The small picture at the right of a Comfortable story row (task 2109). */
internal object RowPictureSpec {
    val Width = 76.dp
    val Height = 54.dp
    val Corners = 9.dp
    val Border = 1.dp

    /** Between the picture and the text. */
    val Gap = 12.dp

    /** From here on the text needs the room: the picture is dropped. */
    const val MAX_FONT_SCALE = 1.5f
}

/** What the right of a row holds. */
@Immutable
internal sealed interface RowPicture {
    /** No picture: the text uses the full width. */
    data object Absent : RowPicture

    /** A lookup or download is running: the space stays free so the title does not move when it arrives. */
    data object Reserved : RowPicture

    class Ready(
        val painter: Painter,
    ) : RowPicture
}

/**
 * The picture of the story at [articleUrl] for a list row, or [RowPicture.Absent] when [enabled] is false
 * (Compact, large font) or there is none. No lookup is made while [enabled] is false, and the lookup stops when the
 * row leaves the composition. The picture is decoded at the size it is shown, or the minimum usable size.
 */
@Composable
internal fun rememberRowPicture(
    articleUrl: String?,
    enabled: Boolean,
): RowPicture {
    val state = rememberHeroImage(articleUrl.takeIf { enabled })
    return when {
        !enabled -> RowPicture.Absent
        state is HeroImageState.Found -> rememberDownloadedPicture(state.url)
        state == HeroImageState.Loading -> RowPicture.Reserved
        else -> RowPicture.Absent
    }
}

@Composable
private fun rememberDownloadedPicture(url: String): RowPicture {
    val density = LocalDensity.current
    val request =
        ImageRequest
            .Builder(LocalPlatformContext.current)
            .data(url)
            .size(
                // Never below the minimum usable size: the check below sees the decoded picture, and on a 2x
                // screen a normal photo decoded at 152 px wide would look too small.
                with(density) { RowPictureSpec.Width.roundToPx() }.coerceAtLeast(HeroImageSize.MIN_WIDTH_PX),
                with(density) { RowPictureSpec.Height.roundToPx() }.coerceAtLeast(HeroImageSize.MIN_HEIGHT_PX),
            ).scale(Scale.FILL)
            .build()
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    return when (val current = state) {
        is AsyncImagePainter.State.Error -> {
            RowPicture.Absent
        }

        is AsyncImagePainter.State.Success -> {
            if (HeroImageSize.isUsable(current.result.image.width, current.result.image.height)) {
                RowPicture.Ready(painter)
            } else {
                RowPicture.Absent
            }
        }

        else -> {
            RowPicture.Reserved
        }
    }
}

/** The picture and its gap, or just the free space while it is on its way. Nothing for [RowPicture.Absent]. */
@Composable
internal fun RowPictureSlot(
    picture: RowPicture,
    testId: String?,
) {
    if (picture is RowPicture.Absent) return
    Spacer(Modifier.size(RowPictureSpec.Gap, RowPictureSpec.Height))
    val shape = RoundedCornerShape(RowPictureSpec.Corners)
    if (picture is RowPicture.Ready) {
        // Decorative and not clickable: a tap opens the story like the rest of the row.
        Image(
            painter = picture.painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(RowPictureSpec.Width, RowPictureSpec.Height)
                    .clip(shape)
                    .border(RowPictureSpec.Border, MaterialTheme.colorScheme.outlineVariant, shape)
                    .clearAndSetSemantics { if (testId != null) testTag = "$testId-image" },
        )
    } else {
        Spacer(Modifier.size(RowPictureSpec.Width, RowPictureSpec.Height))
    }
}
