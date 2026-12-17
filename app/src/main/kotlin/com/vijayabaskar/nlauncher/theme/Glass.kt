package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val GlassHairline = 1.dp

/**
 * A frosted surface for things that float: the search pill, the dock bar, folders, sheets and
 * menus. It is the glass colour with a hairline edge; blur comes from behind the window (the
 * wallpaper blur setting), not from this modifier. Pass [solid] where nothing behind is blurred
 * and text on it must stay readable over any wallpaper.
 */
@Composable
fun Modifier.glass(shape: Shape, solid: Boolean = false): Modifier {
    val colors = LauncherTheme.colors
    return this
        .background(if (solid) colors.glassSolid else colors.glass, shape)
        .border(GlassHairline, colors.separator, shape)
}
