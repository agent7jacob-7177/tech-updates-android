package com.code7.techupdates.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Density
import com.code7.techupdates.ui.components.Motion
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.tag

private val Frame = RoundedCornerShape(10.dp)
private val Bar = RoundedCornerShape(3.dp)

internal object DensityRows {
    const val TAG = "density_preview"
    const val ROWS = 3
    const val BAR_ALPHA = 0.6f
    const val SHORT_BAR = 0.55f
    val ComfortablePadding = 12.dp
    val CompactPadding = 6.dp
}

/** Decorative: three skeleton rows that tighten or loosen when [density] changes. */
@Composable
internal fun DensityPreview(
    density: Density,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val rowPadding by animateDpAsState(
        targetValue = if (density == Density.COMPACT) DensityRows.CompactPadding else DensityRows.ComfortablePadding,
        animationSpec = if (reduceMotion) snap() else tween(Motion.GROW_MILLIS, easing = Motion.RiseEasing),
        label = "densityPreview",
    )
    Column(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { testTag = DensityRows.TAG }
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Frame),
    ) {
        repeat(DensityRows.ROWS) { index ->
            if (index > 0) CardDivider()
            SkeletonRow(number = "0${index + 1}", verticalPadding = rowPadding)
        }
    }
}

@Composable
private fun SkeletonRow(
    number: String,
    verticalPadding: Dp,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.tag,
            color = colors.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 22.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val bar = Modifier.background(colors.onSurfaceVariant.copy(alpha = DensityRows.BAR_ALPHA), Bar)
            Spacer(Modifier.fillMaxWidth().height(6.dp).then(bar))
            Spacer(Modifier.fillMaxWidth(DensityRows.SHORT_BAR).height(4.dp).then(bar))
        }
    }
}

@Preview
@Composable
private fun DensityPreviewPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Density.entries.forEach { DensityPreview(it) }
            }
        }
    }
}
