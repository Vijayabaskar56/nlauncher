package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val GlassHairline = 1.dp

/** Kept for existing callers; v2 draws every glass surface from v2-glass and v2-glass-line. */
enum class GlassLevel { Lite, Regular, Strong }

/**
 * True while what is behind the launcher window is blurred (the wallpaper blur setting, on
 * Android 12 and later with cross-window blur allowed).
 */
val LocalBackdropBlurred = compositionLocalOf { false }

/**
 * A v2 glass surface: v2-glass fill with a 1 px v2-glass-line inner edge. [solid] draws the
 * flat page tile instead for a sheet over the app's own content.
 */
@Composable
fun Modifier.glass(shape: Shape, level: GlassLevel = GlassLevel.Regular, solid: Boolean = false): Modifier {
    val colors = LauncherTheme.colors
    val fill = if (solid) colors.tile else glassFill(colors, level, blurred = LocalBackdropBlurred.current)
    val edge = if (solid) colors.line else colors.glassLine
    return this
        .background(fill, shape)
        .border(GlassHairline, edge, shape)
}

/** The v2 glass fill, independent of the old level once the blur is gone. */
internal fun glassFill(colors: LauncherColors, level: GlassLevel, blurred: Boolean): Color = colors.glass
