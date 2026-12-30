package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * The whole motion language: what moves and what does not.
 *
 * A finger moved it: it settles from where the finger left it, at the finger's speed ([settle]). No
 * finger moved it: on the paths used all day it cuts; elsewhere it gets one short fade ([fast] or
 * [enter]). Nothing the user asked for waits for any of it, and nothing bounces.
 *
 * One thing breaks that rule on purpose: a folder grows out of its tile and goes back into it
 * ([expand]), so its apps are seen to be the ones that were on the tile.
 *
 * With system animations off, callers ask
 * [com.vijayabaskar.nlauncher.ui.components.animationsDisabled] and go straight to the end.
 */
object V2Motion {
    /** The one curve: starts fast, so the answer to a tap shows in its first frames. */
    val EaseOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** Leaving, press down and small state changes: a chip, a check, a tint. */
    const val fastMs = 100

    /** Arriving, when it was not a finger that brought it: a menu, a dialog, a message, an added item. */
    const val enterMs = 150

    /** What an arriving popup, dialog or added item grows from. */
    const val startScale = 0.95f

    /** How far a settings page travels. */
    val slide = 28.dp

    /** A fade of [fastMs]. */
    fun <T> fast(): TweenSpec<T> = tween(fastMs, easing = EaseOut)

    /** A fade of [enterMs]. */
    fun <T> enter(): TweenSpec<T> = tween(enterMs, easing = EaseOut)

    /**
     * Whatever travels or was let go of, with no bounce: nine tenths of the way in 100 ms. Pass it the
     * speed the finger had. For pixels, use a [visibilityThreshold] of 1.
     */
    fun settle(visibilityThreshold: Float = 0.001f): SpringSpec<Float> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = visibilityThreshold)

    /** [settle] for a position. */
    val settleOffset: SpringSpec<IntOffset> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset.VisibilityThreshold)

    /** [settle] for a size. */
    val settleSize: SpringSpec<IntSize> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = IntSize.VisibilityThreshold)

    /**
     * A tile that grows into what it holds, and back: nine tenths of the way in 200 ms. Slower than
     * [settle], because every icon in it travels and the eye has to follow them.
     */
    fun expand(): SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)

    // How much a thing under the finger changes. Not timing.

    /** How much a press takes off a control's longest side: 4 dp, so big and small ones move alike. */
    private val pressTravel = 4.dp

    /** Pressed scale of a control whose longest side is [longestSide]: 4 dp off it, between 0.95 and 0.98. */
    fun pressScaleFor(longestSide: Dp): Float = (1f - pressTravel / longestSide).coerceIn(0.95f, 0.98f)

    /** Pressed alpha, paired with [pressScaleFor] in the same graphics layer. */
    const val pressAlpha = 0.9f

    /** The most a lift grows an item: an app icon or a small tile. */
    const val dragLiftScale = 1.06f

    /** How much a lift adds to an item's longest side: 8 dp, so a full-width row stays inside its page margins. */
    private val dragLiftTravel = 8.dp

    /** Lifted scale of an item whose longest side is [longestSide]: 8 dp more, up to [dragLiftScale]. */
    fun dragLiftScaleFor(longestSide: Dp): Float = (1f + dragLiftTravel / longestSide).coerceAtMost(dragLiftScale)

    /** The shadow that separates a lifted item from the page behind. */
    val dragLiftElevation = 12.dp

    /** What a tile shrinks to as it goes into a remove target. */
    const val dragVanishScale = 0.65f

    /** How much a remove target grows while an item is over it. */
    const val dragHoverScale = 0.12f

    /** The slider dot under the finger: 1.6 times its size, so it shows around a fingertip. */
    const val sliderHeldScale = 1.6f

    /** The dots either side of it: 1.2. Between two dots both are 1.4, so neighbours never touch. */
    const val sliderNeighbourScale = 1.2f

    // How long a drag has to rest somewhere before it means it.

    /** At the screen's edge, before the page turns. */
    const val pageFlipDwellMs = 500

    /** Outside an open folder, before the item leaves it. */
    const val folderDragOutMs = 400
}
