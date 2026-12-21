package com.hisabbook.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stroke width of the whole family on the 24 x 24 grid. */
internal const val ICON_STROKE = 1.75f

/** Stroke added to filled shapes so their corners are rounded like the line icons. */
internal const val ICON_FILL_STROKE = 1.0f

/** Colour is irrelevant: `Icon(tint = ...)` replaces it. Opaque black is the neutral source colour. */
private val Source = SolidColor(Color.Black)

internal class IconScope(private val builder: ImageVector.Builder) {
    fun stroke(d: String) {
        builder.addPath(
            pathData = addPathNodes(d),
            stroke = Source,
            strokeLineWidth = ICON_STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    fun fill(d: String) {
        builder.addPath(pathData = addPathNodes(d), fill = Source)
    }

    fun fillEvenOdd(d: String) {
        builder.addPath(pathData = addPathNodes(d), pathFillType = PathFillType.EvenOdd, fill = Source)
    }

    fun fillStroke(d: String) {
        builder.addPath(
            pathData = addPathNodes(d),
            fill = Source,
            stroke = Source,
            strokeLineWidth = ICON_FILL_STROKE,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    fun fillStrokeEvenOdd(d: String) {
        builder.addPath(
            pathData = addPathNodes(d),
            pathFillType = PathFillType.EvenOdd,
            fill = Source,
            stroke = Source,
            strokeLineWidth = ICON_FILL_STROKE,
            strokeLineJoin = StrokeJoin.Round
        )
    }
}

internal fun hisabIcon(name: String, autoMirror: Boolean, block: IconScope.() -> Unit): ImageVector {
    val builder = ImageVector.Builder(
        name = "HisabIcons.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    )
    IconScope(builder).block()
    return builder.build()
}
