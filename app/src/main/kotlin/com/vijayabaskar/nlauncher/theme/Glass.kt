package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val GlassHairline = 1.dp

/**
 * A v2 glass surface: v2-glass fill with a 1 px v2-glass-line inner edge. [solid] draws the
 * flat page tile instead for a sheet over the app's own content.
 */
@Composable
fun Modifier.glass(shape: Shape, solid: Boolean = false): Modifier {
    val colors = LauncherTheme.colors
    val fill = if (solid) colors.tile else colors.glass
    val edge = if (solid) colors.line else colors.glassLine
    return this
        .background(fill, shape)
        .border(GlassHairline, edge, shape)
}
