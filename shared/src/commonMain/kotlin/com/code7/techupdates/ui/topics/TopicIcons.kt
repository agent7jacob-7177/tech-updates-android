package com.code7.techupdates.ui.topics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun stroked(
    name: String,
    path: PathBuilder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = path,
        ).build()

internal val HandleIcon =
    stroked("Handle") {
        moveTo(5f, 9f)
        horizontalLineToRelative(14f)
        moveTo(5f, 15f)
        horizontalLineToRelative(14f)
    }

internal val PencilIcon =
    stroked("Pencil") {
        moveTo(4f, 20f)
        lineToRelative(1f, -4f)
        lineTo(16f, 5f)
        lineToRelative(3f, 3f)
        lineTo(8f, 19f)
        close()
        moveTo(14f, 7f)
        lineToRelative(3f, 3f)
    }

internal val UpIcon =
    stroked("Up") {
        moveTo(6f, 15f)
        lineToRelative(6f, -6f)
        lineToRelative(6f, 6f)
    }

internal val DownIcon =
    stroked("Down") {
        moveTo(6f, 9f)
        lineToRelative(6f, 6f)
        lineToRelative(6f, -6f)
    }
