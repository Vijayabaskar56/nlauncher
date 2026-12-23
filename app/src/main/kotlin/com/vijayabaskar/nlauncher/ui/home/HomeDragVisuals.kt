package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing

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
    Box(modifier = modifier.dotMatrix(shape, LauncherTheme.homeInk.ink))
}

/** The faint dotted outline a held item leaves at the cell it came from. */
@Composable
internal fun OriginPlaceholder(
    shape: Shape,
    modifier: Modifier = Modifier,
    ink: Color = LauncherTheme.homeInk.ink,
) {
    Box(modifier = modifier.dottedOutline(shape, ink.copy(alpha = PlaceholderAlpha)))
}

/**
 * The folder a drop here would make or fill, as a plate behind the icon that fades in and grows past
 * it with [shown]. It has a folder tile's own fill and edge, so the new folder takes over from it.
 */
@Composable
internal fun Modifier.folderPlate(shown: () -> Float): Modifier {
    val shape = homeFolderShape()
    val fill = LauncherTheme.colors.glass
    val edge = LauncherTheme.colors.glassLine
    return drawBehind {
        val fraction = shown()
        if (fraction <= 0f) return@drawBehind
        val outline = shape.createOutline(size, layoutDirection, this)
        scale(1f + V2Motion.dragHoverScale * fraction) {
            drawOutline(outline, fill, alpha = fraction)
            drawOutline(outline, edge, alpha = fraction, style = Stroke(V2Spacing.hairline.toPx()))
        }
    }
}

// A widget's cells hold over a thousand dots, so they are one draw call, worked out once per size.
private fun Modifier.dotMatrix(shape: Shape, ink: Color): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val pitch = DotPitch.toPx()
    val dotSize = DotRadius.toPx() * 2f
    val columns = (size.width / pitch).toInt().coerceAtLeast(1)
    val rows = (size.height / pitch).toInt().coerceAtLeast(1)
    // Centre the matrix so its margins match on every side.
    val startX = (size.width - (columns - 1) * pitch) / 2f
    val startY = (size.height - (rows - 1) * pitch) / 2f
    val dots = mutableListOf<Offset>()
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val dot = Offset(startX + column * pitch, startY + row * pitch)
            // A dot in a rounded corner would stand outside the fill.
            if (outline is Outline.Rounded && dot !in outline.roundRect) continue
            dots += dot
        }
    }
    onDrawBehind {
        drawOutline(outline, ink, alpha = DropFillAlpha)
        drawPoints(dots, PointMode.Points, ink, dotSize, StrokeCap.Round, alpha = DropDotAlpha)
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
