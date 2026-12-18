package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints

/**
 * Grows a full-size layer past Home's system-bar padding, so a dim drawn behind a menu or folder
 * also covers the status bar and gesture area instead of stopping at a hard edge.
 */
@Composable
internal fun Modifier.bleedIntoSystemBars(): Modifier {
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val start = insets.getLeft(density, direction)
    val top = insets.getTop(density)
    val end = insets.getRight(density, direction)
    val bottom = insets.getBottom(density)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(
            Constraints.fixed(constraints.maxWidth + start + end, constraints.maxHeight + top + bottom),
        )
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-start, -top) }
    }
}
