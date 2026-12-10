package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.code7.techupdates.ui.theme.meta

/**
 * A site's icon. Until it loads, and when the site has none (or one we cannot decode), a tile with
 * the domain's first letter stands in, so source lines never start with a hole. A loaded icon sits
 * on a white tile: many icons are dark on transparent and vanish on a dark surface.
 */
@Composable
fun Favicon(
    url: String,
    domain: String,
    modifier: Modifier = Modifier,
) {
    var loaded by remember(url) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(FaviconSize)
                .clip(RoundedCornerShape(4.dp))
                .background(if (loaded) Color.White else colors.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) {
            // Sized in dp so it stays inside the tile at any font scale.
            val letterSize = with(LocalDensity.current) { LetterSize.toSp() }
            Text(
                text = faviconLetter(domain),
                style = MaterialTheme.typography.meta.copy(fontSize = letterSize, lineHeight = letterSize),
                color = colors.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { testTag = FaviconTags.LETTER },
            )
        }
        AsyncImage(
            model = url,
            contentDescription = null,
            onSuccess = { loaded = true },
            onError = { loaded = false },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** First letter or digit of the site's name, without a leading "www.". */
internal fun faviconLetter(domain: String): String =
    domain
        .removePrefix("www.")
        .firstOrNull { it.isLetterOrDigit() }
        ?.uppercase()
        .orEmpty()

internal object FaviconTags {
    const val LETTER = "favicon-letter"
}

private val FaviconSize = 15.dp
private val LetterSize = 9.dp
