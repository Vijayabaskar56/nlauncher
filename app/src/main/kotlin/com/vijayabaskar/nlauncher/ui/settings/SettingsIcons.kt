package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private const val VIEWPORT_SIZE = 24f
private const val STROKE_WIDTH = 2f
private val IconSize = 24.dp

/**
 * Line icons drawn in code, because the build has no icon library. `Icon` tints them with the
 * content colour, so the black stroke here is only a placeholder.
 */
internal object SettingsIcons {
    val Back: ImageVector = strokeIcon("SettingsBack") {
        moveTo(19f, 12f)
        lineTo(5f, 12f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
    }

    val Chevron: ImageVector = strokeIcon("SettingsChevron") {
        moveTo(9f, 6f)
        lineTo(15f, 12f)
        lineTo(9f, 18f)
    }

    val Check: ImageVector = strokeIcon("SettingsCheck") {
        moveTo(5f, 12.5f)
        lineTo(10f, 17f)
        lineTo(19f, 7f)
    }
}

private fun strokeIcon(name: String, pathCommands: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = VIEWPORT_SIZE,
        viewportHeight = VIEWPORT_SIZE,
    ).path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = STROKE_WIDTH,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathCommands,
    ).build()
