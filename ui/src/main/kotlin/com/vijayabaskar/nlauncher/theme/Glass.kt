package com.vijayabaskar.nlauncher.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

internal val GlassHairline = 1.dp

/**
 * How much of [LauncherColors.scrim] a fully covered layer takes, on top of the overlay's own
 * scrim. Together they read as one even dark tint (in dark mode about 70% under the glass scrim,
 * 88% under a page's), so a white field under a menu blurs to a dark grey instead of a mid-grey
 * smear.
 */
private const val BackdropDimShare = 0.6f

/** Below this radius in pixels a blur is not drawn at all, so a settled layer costs nothing. */
private const val MinBlurRadiusPx = 0.5f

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

/**
 * The overlays open over one surface: sheets, dialogs, menus and folders add how present they are (0
 * closed, 1 fully open) while composed, and the surface blurs itself by the largest of them.
 * Read [fraction] only in a draw lambda, so an overlay animating in never recomposes the surface.
 */
@Stable
class V2BackdropState {
    private class Cover(val dims: Boolean, val presence: () -> Float)

    private val covers = mutableStateListOf<Cover>()

    /** How strongly the surface is covered, 0 to 1: the most present overlay wins. */
    val fraction: Float get() = strongest { true }

    /** [fraction] of the overlays that leave the dimming to the surface. */
    internal val dimFraction: Float get() = strongest { cover -> cover.dims }

    private inline fun strongest(counts: (Cover) -> Boolean): Float {
        var strongest = 0f
        for (cover in covers) if (counts(cover)) strongest = maxOf(strongest, cover.presence().coerceIn(0f, 1f))
        return strongest
    }

    /**
     * Whether an overlay is showing over the surface at all. Read it outside composition (in a
     * gesture's enabled check); an overlay that has finished closing no longer counts.
     */
    val isCovered: Boolean get() = covers.any { cover -> cover.presence() > 0f }

    /** Adds an overlay and returns what takes it away again. */
    internal fun add(dims: Boolean, presence: () -> Float): () -> Unit {
        val cover = Cover(dims, presence)
        covers.add(cover)
        return { covers.remove(cover) }
    }
}

/**
 * The backdrop overlays composed here should blur, or null where nothing should: inside a
 * [V2BackdropLayer] it is null, so an overlay never blurs the layer that contains it.
 */
val LocalV2Backdrop = compositionLocalOf<V2BackdropState?> { null }

@Composable
fun rememberV2BackdropState(): V2BackdropState = remember { V2BackdropState() }

/**
 * Covers the nearest [LocalV2Backdrop] by [presence] while this is composed. With [dims] false it is
 * only blurred, for an overlay with a dim of its own.
 */
@Composable
fun V2BackdropCover(dims: Boolean = true, presence: () -> Float) {
    val backdrop = LocalV2Backdrop.current ?: return
    val currentPresence by rememberUpdatedState(presence)
    DisposableEffect(backdrop, dims) {
        val remove = backdrop.add(dims) { currentPresence() }
        onDispose { remove() }
    }
}

/**
 * Draws [content] as a surface that blurs while [state] is covered. Overlays composed inside the
 * layer see no backdrop, so only overlays beside it, drawn on top, blur it.
 */
@Composable
fun V2BackdropLayer(
    state: V2BackdropState?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dim = LauncherTheme.colors.scrim
    Box(
        modifier = modifier
            .drawWithContent {
                drawContent()
                val fraction = state?.dimFraction ?: 0f
                if (fraction > 0f) drawRect(dim, alpha = dim.alpha * BackdropDimShare * fraction.coerceAtMost(1f))
            }
            .backdropBlur { state?.fraction ?: 0f },
    ) {
        val scope = this
        CompositionLocalProvider(LocalV2Backdrop provides null) { scope.content() }
    }
}

/**
 * Blurs this whole layer by [fraction] of [radiusDp] with a RenderEffect, once for the
 * layer rather than per child. Android 12 and later only; earlier versions keep the scrim the
 * overlay draws, which is the fallback. [fraction] is read in the draw phase.
 */
fun Modifier.backdropBlur(radiusDp: Int = V2Blur.backdrop, fraction: () -> Float): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return graphicsLayer {
        val radius = radiusDp.dp.toPx() * fraction().coerceIn(0f, 1f)
        renderEffect = if (radius > MinBlurRadiusPx) BlurEffect(radius, radius, TileMode.Clamp) else null
    }
}
