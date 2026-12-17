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

/** How much body a glass surface has over blur. */
enum class GlassLevel { Lite, Regular, Strong }

/**
 * True while what is behind the launcher window is blurred (the wallpaper blur setting, on
 * Android 12 and later with cross-window blur allowed). Glass only shows its lighter levels then.
 */
val LocalBackdropBlurred = compositionLocalOf { false }

/**
 * A glass surface for things that float: the search pill, the action bar, widget tiles, folders,
 * sheets and menus. It is the glass colour of [level] with a hairline edge. Blur comes from behind
 * the window, not from this modifier, so where nothing behind is blurred, and always when [solid]
 * (a sheet over the app's own content), it draws strong glass instead: the opaque twin that keeps
 * text on it readable over any wallpaper.
 */
@Composable
fun Modifier.glass(shape: Shape, level: GlassLevel = GlassLevel.Regular, solid: Boolean = false): Modifier {
    val colors = LauncherTheme.colors
    val fill = glassFill(colors, level, blurred = LocalBackdropBlurred.current && !solid)
    return this
        .background(fill, shape)
        .border(GlassHairline, colors.separator, shape)
}

/** The fill [Modifier.glass] draws for [level], given whether blur sits behind it. */
internal fun glassFill(colors: LauncherColors, level: GlassLevel, blurred: Boolean): Color = when {
    !blurred -> colors.glassStrong
    level == GlassLevel.Lite -> colors.glassLite
    level == GlassLevel.Strong -> colors.glassStrong
    else -> colors.glass
}
