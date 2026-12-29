package com.vijayabaskar.nlauncher.ui.components

import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlin.math.roundToInt

/** The band under a page's pinned bar: from the page's top to the bar's bottom edge. */
val V2ProgressiveBlurTopBand: Dp = V2Spacing.pageTopPadding + V2Spacing.touchTarget

/** The band along a page's bottom edge. */
val V2ProgressiveBlurBottomBand: Dp = 36.dp

/** The strongest blur at the outer edge of a band. */
private val BandBlurRadius = 22.dp

/** How many blurred layers a band stacks, from the softest to the strongest. */
private const val BandBlurSteps = 4

/** How much of the page ground tints the outer edge of a band. */
private const val GroundEdgeAlpha = 0.65f

/** The mask keeps most of its strength until [MaskSoftStop], then fades out at the band's inner edge. */
private const val MaskStrongStop = 0.35f
private const val MaskSoftStop = 0.7f
private const val MaskStrongShare = 0.85f
private const val MaskSoftShare = 0.5f

/**
 * Blurs content that scrolls under a page's top or bottom edge and fades it softly into the page
 * ground, with no hard cut or hairline. On Android 12 and later the band is drawn as a few stacked
 * layers of increasing blur radius, each masked by a vertical gradient, so the blur gets stronger
 * towards the outer edge while only the band itself is blurred. On older versions the same band
 * fades the content into the page ground instead.
 *
 * [state] tells how much content is hidden at each edge, so the effect only grows in once the
 * content actually reaches the edge. Put it before the scroll modifier.
 */
@Composable
fun Modifier.v2ProgressiveBlurEdges(
    state: ScrollableState,
    ground: Color = LauncherTheme.colors.bg,
    fadesTop: Boolean = true,
    topBand: Dp = V2ProgressiveBlurTopBand,
    bottomBand: Dp = V2ProgressiveBlurBottomBand,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return v2FadingEdges(state, fadesTop, topBand, bottomBand)
    }
    val contentLayer = rememberGraphicsLayer()
    val topLayers = rememberBlurBandLayers()
    val bottomLayers = rememberBlurBandLayers()
    val density = LocalDensity.current
    val effects = remember(density) {
        (1..BandBlurSteps).map { step ->
            val radius = with(density) { (BandBlurRadius * step / BandBlurSteps).toPx() }
            BlurEffect(radius, radius, TileMode.Clamp)
        }
    }
    SideEffect {
        (topLayers + bottomLayers).forEachIndexed { index, layer ->
            layer.renderEffect = effects[index % BandBlurSteps]
            layer.clip = true
        }
    }
    return this.drawWithContent {
        contentLayer.record { this@drawWithContent.drawContent() }
        drawLayer(contentLayer)
        val topHeight = topBand.toPx().coerceAtMost(size.height / 2f)
        if (fadesTop && topHeight > 0f) {
            val strength = (state.hiddenAbovePx() / topHeight).coerceIn(0f, 1f)
            if (strength > 0f) {
                drawProgressiveBand(contentLayer, topLayers, 0f, topHeight, strength, fromTop = true, ground = ground)
            }
        }
        val bottomHeight = bottomBand.toPx().coerceAtMost(size.height / 2f)
        if (bottomHeight > 0f) {
            val strength = (state.hiddenBelowPx() / bottomHeight).coerceIn(0f, 1f)
            if (strength > 0f) {
                drawProgressiveBand(
                    contentLayer = contentLayer,
                    layers = bottomLayers,
                    bandTop = size.height - bottomHeight,
                    bandHeight = bottomHeight,
                    strength = strength,
                    fromTop = false,
                    ground = ground,
                )
            }
        }
    }
}

@Composable
private fun rememberBlurBandLayers(): List<GraphicsLayer> {
    val first = rememberGraphicsLayer()
    val second = rememberGraphicsLayer()
    val third = rememberGraphicsLayer()
    val fourth = rememberGraphicsLayer()
    return remember(first, second, third, fourth) { listOf(first, second, third, fourth) }
}

/**
 * Draws the band over the content: the softest blur first and the strongest on top, both masked
 * from the outer edge inwards, then a light ground fade so the band meets the page with no line.
 */
private fun DrawScope.drawProgressiveBand(
    contentLayer: GraphicsLayer,
    layers: List<GraphicsLayer>,
    bandTop: Float,
    bandHeight: Float,
    strength: Float,
    fromTop: Boolean,
    ground: Color,
) {
    val width = size.width
    val mask = if (fromTop) {
        arrayOf(
            0f to Color.Black.copy(alpha = strength),
            MaskStrongStop to Color.Black.copy(alpha = strength * MaskStrongShare),
            MaskSoftStop to Color.Black.copy(alpha = strength * MaskSoftShare),
            1f to Color.Black.copy(alpha = 0f),
        )
    } else {
        arrayOf(
            0f to Color.Black.copy(alpha = 0f),
            (1f - MaskSoftStop) to Color.Black.copy(alpha = strength * MaskSoftShare),
            (1f - MaskStrongStop) to Color.Black.copy(alpha = strength * MaskStrongShare),
            1f to Color.Black.copy(alpha = strength),
        )
    }
    for (layer in layers) {
        layer.record(size = IntSize(width.roundToInt(), bandHeight.roundToInt())) {
            translate(top = -bandTop) { drawLayer(contentLayer) }
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, bandTop, width, bandTop + bandHeight), Paint())
        }
        translate(top = bandTop) {
            drawLayer(layer)
            drawRect(
                brush = Brush.verticalGradient(*mask, startY = 0f, endY = bandHeight),
                size = Size(width, bandHeight),
                blendMode = BlendMode.DstIn,
            )
        }
        drawIntoCanvas { it.restore() }
    }
    val fade = if (fromTop) {
        arrayOf(0f to ground.copy(alpha = GroundEdgeAlpha * strength), 1f to ground.copy(alpha = 0f))
    } else {
        arrayOf(0f to ground.copy(alpha = 0f), 1f to ground.copy(alpha = GroundEdgeAlpha * strength))
    }
    drawRect(
        brush = Brush.verticalGradient(*fade, startY = bandTop, endY = bandTop + bandHeight),
        topLeft = Offset(0f, bandTop),
        size = Size(width, bandHeight),
    )
}

/** The gradient fade used before Android 12, where a blur ring is not available. */
private fun Modifier.v2FadingEdges(
    state: ScrollableState,
    fadesTop: Boolean,
    topBand: Dp,
    bottomBand: Dp,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val topHeight = topBand.toPx().coerceAtMost(size.height / 2f)
        if (fadesTop && topHeight > 0f) {
            val strength = (state.hiddenAbovePx() / topHeight).coerceIn(0f, 1f)
            if (strength > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 1f - strength),
                        1f to Color.Black,
                        startY = 0f,
                        endY = topHeight,
                    ),
                    size = Size(size.width, topHeight),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
        val bottomHeight = bottomBand.toPx().coerceAtMost(size.height / 2f)
        if (bottomHeight > 0f) {
            val strength = (state.hiddenBelowPx() / bottomHeight).coerceIn(0f, 1f)
            if (strength > 0f) {
                val top = size.height - bottomHeight
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - strength),
                        startY = top,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, bottomHeight),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }

/** How much content is scrolled off the top, or "plenty" where the state cannot say. */
private fun ScrollableState.hiddenAbovePx(): Float = when {
    !canScrollBackward -> 0f
    this is ScrollState -> value.toFloat()
    this is LazyListState && firstVisibleItemIndex == 0 -> firstVisibleItemScrollOffset.toFloat()
    else -> Float.MAX_VALUE
}

/** How much content is still below the bottom edge, or "plenty" where the state cannot say. */
private fun ScrollableState.hiddenBelowPx(): Float {
    if (!canScrollForward) return 0f
    if (this is ScrollState) return (maxValue - value).toFloat()
    if (this !is LazyListState) return Float.MAX_VALUE
    val last = layoutInfo.visibleItemsInfo.lastOrNull() ?: return Float.MAX_VALUE
    if (last.index < layoutInfo.totalItemsCount - 1) return Float.MAX_VALUE
    return (last.offset + last.size - layoutInfo.viewportEndOffset + layoutInfo.afterContentPadding).toFloat()
}
