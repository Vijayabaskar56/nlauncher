package com.vijayabaskar.nlauncher.ui.components

import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositing
import kotlin.math.roundToInt

/** The band under a page's pinned bar: from the page's top to the bar's bottom edge. */
val V2ProgressiveBlurTopBand: Dp = V2Spacing.pageTopPadding + V2Spacing.touchTarget

/** The band along a page's bottom edge. */
val V2ProgressiveBlurBottomBand: Dp = 36.dp

/** The strongest blur, reached near the outer edge of the top band. */
private val TopBlurRadius = 24.dp

/** The strongest blur, reached near the outer edge of the bottom band. */
private val BottomBlurRadius = 16.dp

/** The page ground over the very outer edge of a band, easing to clear at its inner edge. */
private const val TopGroundAlpha = 0.72f
private const val BottomGroundAlpha = 0.5f

/**
 * Where each step of a band is at full weight, from the inner edge (0) to the outer edge (1), and
 * how strong its blur is as a share of the band's strongest. Step 0 is the sharp content; between
 * two steps the weights cross linearly, so they always add up to exactly one.
 */
private val StepAt = floatArrayOf(0f, 0.16f, 0.32f, 0.49f, 0.66f, 0.84f)
private val StepBlur = floatArrayOf(0f, 0.05f, 0.16f, 0.34f, 0.62f, 1f)

/**
 * Blurs content that scrolls under a page's top or bottom edge, progressively: sharp at the band's
 * inner edge (under the bar's bottom edge, or above the bottom band), growing steadily blurrier
 * towards the outer edge, with the page ground easing in over it. On Android 12 and later each band
 * is a stack of blurred copies of the content, each kept to its own slice by a gradient applied
 * after the blur and added together, so nothing sharp shows through and there is no hard edge. On
 * older versions the band fades the content into the page ground instead.
 *
 * Nothing is recorded or blurred while both edges have no content hidden past them.
 *
 * [state] tells how much content is hidden at each edge, so the blur grows in once the content
 * actually reaches the edge. Put it before the scroll modifier.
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
    val topLayers = rememberBandLayers()
    val bottomLayers = rememberBandLayers()
    return this.drawWithCache {
        val topHeight = if (fadesTop) topBand.toPx().coerceAtMost(size.height / 2f) else 0f
        val bottomHeight = bottomBand.toPx().coerceAtMost(size.height / 2f)
        val top = BlurBand(topLayers, outerAtTop = true, topHeight, TopBlurRadius.toPx(), ground, TopGroundAlpha)
        val bottom = BlurBand(bottomLayers, outerAtTop = false, bottomHeight, BottomBlurRadius.toPx(), ground, BottomGroundAlpha)
        onDrawWithContent {
            val topStrength = if (topHeight > 0f) (state.hiddenAbovePx() / topHeight).coerceIn(0f, 1f) else 0f
            val bottomStrength = if (bottomHeight > 0f) (state.hiddenBelowPx() / bottomHeight).coerceIn(0f, 1f) else 0f
            if (topStrength <= 0f && bottomStrength <= 0f) {
                drawContent()
                return@onDrawWithContent
            }
            contentLayer.record { this@onDrawWithContent.drawContent() }
            val sharpTop = if (topStrength > 0f) topHeight else 0f
            val sharpBottom = if (bottomStrength > 0f) size.height - bottomHeight else size.height
            clipRect(top = sharpTop, bottom = sharpBottom) { drawLayer(contentLayer) }
            if (topStrength > 0f) top.draw(this, contentLayer, topStrength)
            if (bottomStrength > 0f) bottom.draw(this, contentLayer, bottomStrength)
        }
    }
}

/** One composite layer for a band and one layer per step inside it. */
private class BandLayers(val composite: GraphicsLayer, val steps: List<GraphicsLayer>)

@Composable
private fun rememberBandLayers(): BandLayers {
    val composite = rememberGraphicsLayer()
    val steps = List(StepAt.size) { rememberGraphicsLayer() }
    return remember(composite, steps) {
        composite.compositingStrategy = LayerCompositing.Offscreen
        composite.clip = true
        steps.forEach { it.blendMode = BlendMode.Plus }
        BandLayers(composite, steps)
    }
}

/**
 * A band along one edge, [height] tall. Each step records the content around the band, blurs it,
 * then masks it to its slice, and the steps are added into one offscreen composite drawn over the
 * band. [strength] scales the blur and the ground together, so the band grows in from sharp.
 */
@RequiresApi(Build.VERSION_CODES.S)
private class BlurBand(
    private val layers: BandLayers,
    private val outerAtTop: Boolean,
    private val height: Float,
    private val maxRadius: Float,
    ground: Color,
    groundAlpha: Float,
) {
    private val groundBrush = Brush.verticalGradient(
        *groundStops(ground, groundAlpha, outerAtTop),
        startY = 0f,
        endY = height,
    )
    private var effectsFor = -1f

    fun draw(scope: DrawScope, content: GraphicsLayer, strength: Float) = with(scope) {
        val width = size.width
        val bandTop = if (outerAtTop) 0f else size.height - height
        if (strength != effectsFor) {
            setEffects(strength)
            effectsFor = strength
        }
        layers.steps.forEachIndexed { index, step ->
            val margin = marginFor(index)
            val recordTop = if (outerAtTop) bandTop else bandTop - margin
            step.record(size = IntSize(width.roundToInt(), (height + margin).roundToInt())) {
                translate(top = -recordTop) { drawLayer(content) }
            }
        }
        layers.composite.record(size = IntSize(width.roundToInt(), height.roundToInt())) {
            layers.steps.forEachIndexed { index, step ->
                translate(top = if (outerAtTop) 0f else -marginFor(index)) { drawLayer(step) }
            }
        }
        translate(top = bandTop) {
            drawLayer(layers.composite)
            drawRect(brush = groundBrush, size = Size(width, height), alpha = strength)
        }
    }

    /** Extra content recorded past the inner edge, so a step's blur reads real rows there. */
    private fun marginFor(index: Int): Float = if (index == 0) 0f else maxRadius * StepBlur[index] * 2f

    private fun setEffects(strength: Float) {
        layers.steps.forEachIndexed { index, step ->
            val margin = marginFor(index)
            // The inner edge and the outer edge in this step's own coordinates.
            val innerY = if (outerAtTop) height else margin
            val outerY = if (outerAtTop) 0f else margin + height
            val mask = LinearGradient(
                0f, innerY, 0f, outerY,
                stepAlphas(index), stepPositions(index),
                Shader.TileMode.CLAMP,
            )
            val radius = maxRadius * StepBlur[index] * strength
            val source = if (radius >= 0.5f) {
                RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
            } else {
                RenderEffect.createOffsetEffect(0f, 0f)
            }
            val masked = RenderEffect.createBlendModeEffect(
                source,
                RenderEffect.createShaderEffect(mask),
                android.graphics.BlendMode.DST_IN,
            )
            step.renderEffect = masked.asComposeRenderEffect()
        }
    }
}

/** Positions from inner (0) to outer (1) where step [index]'s weight changes. */
private fun stepPositions(index: Int): FloatArray {
    val last = StepAt.lastIndex
    return when (index) {
        0 -> floatArrayOf(0f, StepAt[1], 1f)
        last -> floatArrayOf(0f, StepAt[last - 1], StepAt[last], 1f)
        else -> floatArrayOf(0f, StepAt[index - 1], StepAt[index], StepAt[index + 1], 1f)
    }
}

/** Step [index]'s weight at each of [stepPositions], as opaque or clear black. */
private fun stepAlphas(index: Int): IntArray {
    val on = android.graphics.Color.BLACK
    val off = android.graphics.Color.TRANSPARENT
    val last = StepAt.lastIndex
    return when (index) {
        0 -> intArrayOf(on, off, off)
        last -> intArrayOf(off, off, on, on)
        else -> intArrayOf(off, off, on, off, off)
    }
}

/** The page ground from the band's top to its bottom: clear at the inner edge, eased in outwards. */
private fun groundStops(ground: Color, alpha: Float, outerAtTop: Boolean): Array<Pair<Float, Color>> {
    val fromInner = listOf(0f to 0f, 0.35f to 0.12f, 0.6f to 0.36f, 0.82f to 0.7f, 1f to 1f)
    return fromInner
        .map { (u, a) -> (if (outerAtTop) 1f - u else u) to ground.copy(alpha = alpha * a) }
        .sortedBy { it.first }
        .toTypedArray()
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
        val topHeight = if (fadesTop) topBand.toPx().coerceAtMost(size.height / 2f) else 0f
        val topStrength = if (topHeight > 0f) (state.hiddenAbovePx() / topHeight).coerceIn(0f, 1f) else 0f
        if (topStrength > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 1f - topStrength),
                    1f to Color.Black,
                    startY = 0f,
                    endY = topHeight,
                ),
                size = Size(size.width, topHeight),
                blendMode = BlendMode.DstIn,
            )
        }
        val bottomHeight = bottomBand.toPx().coerceAtMost(size.height / 2f)
        val bottomStrength = if (bottomHeight > 0f) (state.hiddenBelowPx() / bottomHeight).coerceIn(0f, 1f) else 0f
        if (bottomStrength > 0f) {
            val top = size.height - bottomHeight
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black,
                    1f to Color.Black.copy(alpha = 1f - bottomStrength),
                    startY = top,
                    endY = size.height,
                ),
                topLeft = Offset(0f, top),
                size = Size(size.width, bottomHeight),
                blendMode = BlendMode.DstIn,
            )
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
