package com.vijayabaskar.nlauncher.ui.components

import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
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

/** How far the top band eases to clear at its inner edge, under the bar or its pinned item's gap. */
private val TopBandFade = 12.dp

/** A share of the page ground that tints the outer edge of a band, hiding dark smears. */
private const val TopGroundAlpha = 0.95f
private const val BottomGroundAlpha = 0.65f

/**
 * Blurs content that scrolls under a page's top or bottom edge and fades it softly into the page
 * ground, with no hard cut or hairline. On Android 12 and later each edge is one blurred layer of
 * the band, masked by a vertical alpha gradient: fully covering the content under the bar, then
 * easing to clear at the bar's bottom edge (or the pinned item's top) while the ground fades in
 * again towards the outer edge. On older versions the same band fades the content into the page
 * ground instead.
 *
 * Nothing is recorded or blurred while both edges have no content hidden past them.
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
    val topLayer = rememberGraphicsLayer()
    val bottomLayer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val blurRadius = with(density) { BandBlurRadius.toPx() }
    val effect = remember(blurRadius) { BlurEffect(blurRadius, blurRadius, TileMode.Clamp) }
    SideEffect {
        topLayer.renderEffect = effect
        topLayer.clip = true
        bottomLayer.renderEffect = effect
        bottomLayer.clip = true
    }
    return this.drawWithCache {
        val topHeight = if (fadesTop) topBand.toPx().coerceAtMost(size.height / 2f) else 0f
        val bottomHeight = bottomBand.toPx().coerceAtMost(size.height / 2f)
        val topFade = TopBandFade.toPx()
        val topMask = if (topHeight > 0f) topMaskBrush(topHeight, topFade) else null
        val bottomMask = if (bottomHeight > 0f) bottomMaskBrush(bottomHeight) else null
        val topGround = if (topHeight > 0f) topGroundBrush(topHeight, topFade, ground) else null
        val bottomGround = if (bottomHeight > 0f) bottomGroundBrush(bottomHeight, ground) else null
        onDrawWithContent {
            val topStrength = if (topHeight > 0f) (state.hiddenAbovePx() / topHeight).coerceIn(0f, 1f) else 0f
            val bottomStrength = if (bottomHeight > 0f) (state.hiddenBelowPx() / bottomHeight).coerceIn(0f, 1f) else 0f
            if (topStrength <= 0f && bottomStrength <= 0f) {
                drawContent()
                return@onDrawWithContent
            }
            contentLayer.record { this@onDrawWithContent.drawContent() }
            drawLayer(contentLayer)
            if (topStrength > 0f) {
                drawBand(
                    contentLayer = contentLayer,
                    bandLayer = topLayer,
                    mask = topMask!!,
                    ground = topGround!!,
                    bandTop = 0f,
                    bandHeight = topHeight,
                    strength = topStrength,
                )
            }
            if (bottomStrength > 0f) {
                drawBand(
                    contentLayer = contentLayer,
                    bandLayer = bottomLayer,
                    mask = bottomMask!!,
                    ground = bottomGround!!,
                    bandTop = size.height - bottomHeight,
                    bandHeight = bottomHeight,
                    strength = bottomStrength,
                )
            }
        }
    }
}

/**
 * Draws one band over the content: its blurred copy masked by [mask], which is opaque at the outer
 * edge and fades to clear at the inner edge, then [ground] faded in over the outer edge.
 */
private fun DrawScope.drawBand(
    contentLayer: GraphicsLayer,
    bandLayer: GraphicsLayer,
    mask: Brush,
    ground: Brush,
    bandTop: Float,
    bandHeight: Float,
    strength: Float,
) {
    val width = size.width
    bandLayer.record(size = IntSize(width.roundToInt(), bandHeight.roundToInt())) {
        translate(top = -bandTop) { drawLayer(contentLayer) }
        drawRect(
            brush = mask,
            size = Size(width, bandHeight),
            alpha = strength,
            blendMode = BlendMode.DstIn,
        )
    }
    translate(top = bandTop) {
        drawLayer(bandLayer)
        drawRect(brush = ground, size = Size(width, bandHeight), alpha = strength)
    }
}

/** Alpha stops from the top band's outer edge (0) to its inner edge (1): solid, then eased to clear. */
private fun topMaskBrush(height: Float, fade: Float): Brush {
    val fadeHeight = fade.coerceAtMost(height)
    val hold = ((height - fadeHeight) / height).coerceIn(0f, 1f)
    val stops = mutableListOf(0f to Color.Black)
    if (hold > 0f) stops += hold to Color.Black
    val span = 1f - hold
    if (span > 0f) {
        stops += (hold + span * 0.25f) to Color.Black.copy(alpha = 0.84f)
        stops += (hold + span * 0.5f) to Color.Black.copy(alpha = 0.5f)
        stops += (hold + span * 0.75f) to Color.Black.copy(alpha = 0.16f)
        stops += 1f to Color.Black.copy(alpha = 0f)
    }
    return Brush.verticalGradient(*stops.toTypedArray(), startY = 0f, endY = height)
}

/** Alpha stops from the bottom band's inner edge (0) to its outer edge (1). */
private fun bottomMaskBrush(height: Float): Brush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0f),
    0.15f to Color.Black.copy(alpha = 0.68f),
    0.3f to Color.Black.copy(alpha = 0.94f),
    0.65f to Color.Black.copy(alpha = 1f),
    1f to Color.Black,
    startY = 0f,
    endY = height,
)

/** The page ground fading from the top band's outer edge into clear at its inner edge. */
private fun topGroundBrush(height: Float, fade: Float, ground: Color): Brush {
    val fadeHeight = fade.coerceAtMost(height)
    val hold = ((height - fadeHeight) / height).coerceIn(0f, 1f)
    val stops = mutableListOf(0f to ground.copy(alpha = TopGroundAlpha))
    if (hold > 0f) {
        stops += (hold * 0.6f) to ground.copy(alpha = TopGroundAlpha * 0.86f)
        stops += hold to ground.copy(alpha = 0.62f)
    }
    val span = 1f - hold
    if (span > 0f) {
        stops += (hold + span * 0.25f) to ground.copy(alpha = 0.45f)
        stops += (hold + span * 0.5f) to ground.copy(alpha = 0.28f)
        stops += (hold + span * 0.75f) to ground.copy(alpha = 0.11f)
        stops += 1f to ground.copy(alpha = 0f)
    }
    return Brush.verticalGradient(*stops.toTypedArray(), startY = 0f, endY = height)
}

/** The page ground fading in towards the bottom band's outer edge. */
private fun bottomGroundBrush(height: Float, ground: Color): Brush = Brush.verticalGradient(
    0f to ground.copy(alpha = 0f),
    0.5f to ground.copy(alpha = BottomGroundAlpha * 0.5f),
    1f to ground.copy(alpha = BottomGroundAlpha),
    startY = 0f,
    endY = height,
)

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
