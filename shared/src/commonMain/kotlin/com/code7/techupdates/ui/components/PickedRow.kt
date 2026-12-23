package com.code7.techupdates.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private object PickedBar {
    val Width = 3.dp
}

/** The 3 dp bar of [color] at the start edge of the row picked for the discussion panel. */
internal fun Modifier.pickedIndicator(color: Color): Modifier =
    drawBehind { drawRect(color, size = Size(PickedBar.Width.toPx(), size.height)) }
