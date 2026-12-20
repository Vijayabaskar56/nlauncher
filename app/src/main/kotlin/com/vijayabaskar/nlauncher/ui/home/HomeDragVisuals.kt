package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/** How far a held tile or widget grows: a touch, so it reads as picked up, not zoomed. */
internal const val HomeLiftScale = 1.05f

/** The held item's shadow at full lift; soft enough to stay off the wallpaper's way. */
internal val HomeLiftElevation = 6.dp

private val DotPitch = 7.dp
private val DotRadius = 1.1.dp
private val DottedStroke = 1.5.dp
private val DottedGap = 5.dp
private const val DropFillAlpha = 0.06f
private const val DropDotAlpha = 0.38f
private const val PlaceholderAlpha = 0.32f

/**
 * Where a dragged item will land: a rounded rect of the target cells, lit as a faint
 * monochrome dot matrix, so it reads as a preview of the drop rather than a selection ring.
 */
@Composable
internal fun DropCellPreview(shape: Shape, modifier: Modifier = Modifier) {
    val ink = LauncherTheme.homeInk.ink
    Box(modifier = modifier.dotMatrix(shape, ink.copy(alpha = DropFillAlpha), ink.copy(alpha = DropDotAlpha)))
}

/** The faint dotted outline a held item leaves at the cell it came from. */
@Composable
internal fun OriginPlaceholder(shape: Shape, modifier: Modifier = Modifier) {
    val ink = LauncherTheme.homeInk.ink.copy(alpha = PlaceholderAlpha)
    Box(modifier = modifier.dottedOutline(shape, ink))
}

private fun Modifier.dotMatrix(shape: Shape, fill: Color, dot: Color): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(outline, fill)
    val pitch = DotPitch.toPx()
    val radius = DotRadius.toPx()
    val columns = (size.width / pitch).toInt().coerceAtLeast(1)
    val rows = (size.height / pitch).toInt().coerceAtLeast(1)
    // Centre the matrix so its margins match on every side.
    val startX = (size.width - (columns - 1) * pitch) / 2f
    val startY = (size.height - (rows - 1) * pitch) / 2f
    clipPath(outline.asPath()) {
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                drawCircle(dot, radius, Offset(startX + column * pitch, startY + row * pitch))
            }
        }
    }
}

private fun Modifier.dottedOutline(shape: Shape, color: Color): Modifier = drawBehind {
    val stroke = DottedStroke.toPx()
    val inset = stroke / 2f
    val outline = shape.createOutline(
        Size(size.width - stroke, size.height - stroke),
        layoutDirection,
        this,
    )
    translate(left = inset, top = inset) {
        drawOutline(
            outline = outline,
            color = color,
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round,
                // A near-zero dash with round caps draws a row of dots.
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, DottedGap.toPx())),
            ),
        )
    }
}

private fun Outline.asPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(rect) }
}
