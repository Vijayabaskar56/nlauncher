package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Spacing

private const val VIEWPORT = 24f

/** The kit's glyph weight (`V2Glyphs`), so the two sets read as one beside each other. */
private const val STROKE_WIDTH = 1.5f

private val GlyphViewportSize = V2Spacing.appIcon

/**
 * Line glyphs for the palette. The build has no Material icons dependency, so the few glyphs the
 * screen needs are drawn here. Their stroke colour is a placeholder: callers tint them through
 * `Icon(tint = …)` with a theme colour.
 */
internal object LauncherGlyphs {
    val Search: ImageVector = glyph("search") {
        moveTo(10.5f, 4f)
        arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, 13f)
        arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, -13f)
        moveTo(15.5f, 15.5f)
        lineTo(20f, 20f)
    }

    val Clear: ImageVector = glyph("clear") {
        moveTo(7f, 7f)
        lineTo(17f, 17f)
        moveTo(17f, 7f)
        lineTo(7f, 17f)
    }

    val Settings: ImageVector = glyph("settings") {
        moveTo(4f, 7f)
        lineTo(20f, 7f)
        moveTo(4f, 17f)
        lineTo(20f, 17f)
        moveTo(9f, 4.5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
        moveTo(15f, 14.5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
    }

    val Return: ImageVector = glyph("return") {
        moveTo(19f, 5f)
        lineTo(19f, 12f)
        lineTo(6f, 12f)
        moveTo(10f, 8f)
        lineTo(6f, 12f)
        lineTo(10f, 16f)
    }

    val Check: ImageVector = glyph("check") {
        moveTo(5f, 12.5f)
        lineTo(10f, 17.5f)
        lineTo(19f, 7f)
    }
}

/** A 24-unit line glyph in the palette's stroke. Other files draw their own glyphs with it. */
internal fun glyph(name: String, pathBuilder: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = GlyphViewportSize,
        defaultHeight = GlyphViewportSize,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
    )
        .path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder,
        )
        .build()
