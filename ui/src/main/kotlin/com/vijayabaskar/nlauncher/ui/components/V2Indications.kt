package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalContext
import com.vijayabaskar.nlauncher.theme.LocalLauncherTokens
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The press of a row, or of anything as wide as its container: fills the control at once on press
 * or keyboard focus and fades out over [V2Motion.pressFillOutMs]; with animations off it holds that
 * long and goes at once. `NLauncherTheme` provides it as `LocalIndication`, so a plain `clickable`
 * already has it.
 *
 * It fills the control's bounds, so clip a free-standing row to its shape before `clickable`. The
 * default [color] is the theme's `tile2`; pass `tile3` for a row lying on `tile2`. Never pair it
 * with [v2PressScale]: a thing that stands alone shrinks instead, with [V2FocusRing].
 */
data class V2FillIndication(private val color: Color = Color.Unspecified) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FillIndicationNode(interactionSource, color)
}

private class FillIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var isActive = false

    /** The fill on its way out. Made on a release, so a control nobody touches never pays for it. */
    private var leaving: Animatable<Float, AnimationVector1D>? = null

    override fun onAttach() {
        coroutineScope.launch {
            val active = mutableSetOf<Interaction>()
            var fadeOut: Job? = null
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> active += interaction
                    is PressInteraction.Release -> active -= interaction.press
                    is PressInteraction.Cancel -> active -= interaction.press
                    is FocusInteraction.Focus -> active += interaction
                    is FocusInteraction.Unfocus -> active -= interaction.focus
                }
                val nowActive = active.isNotEmpty()
                if (nowActive == isActive) return@collect
                isActive = nowActive
                fadeOut?.cancel()
                val fade = if (nowActive) null else Animatable(1f)
                leaving = fade
                if (fade != null) {
                    val isInstant = animationsDisabledNow(currentValueOf(LocalContext))
                    fadeOut = launch {
                        if (isInstant) {
                            // In a scrolling list a quick tap presses and lets go within one frame,
                            // so a fill that left with the finger would never be drawn.
                            delay(V2Motion.pressFillOutMs.toLong())
                            fade.snapTo(0f)
                        } else {
                            fade.animateTo(0f, tween(V2Motion.pressFillOutMs, easing = V2Motion.pressEasing))
                        }
                    }
                }
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        isActive = false
        leaving = null
    }

    override fun ContentDrawScope.draw() {
        val level = if (isActive) 1f else leaving?.value ?: 0f
        if (level > 0f) {
            drawRect(color.takeOrElse { currentValueOf(LocalLauncherTokens).colors.tile2 }, alpha = level)
        }
        drawContent()
    }
}

/**
 * The indication of a thing that stands alone and answers a press by moving ([v2PressScale], a
 * sliding pill, a thumb): it draws nothing on press, and a [V2Spacing.focusRing] ring in `text`
 * while the control has keyboard focus.
 *
 * Use it bare for a pill, or as `V2FocusRing(shape)` to follow another shape. The ring sits just
 * inside the control's bounds, so a clip never cuts it.
 */
data object V2FocusRing : IndicationNodeFactory {
    /** The ring around [shape] instead of a pill. */
    operator fun invoke(shape: Shape): IndicationNodeFactory = ShapedFocusRing(shape)

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusRingNode(interactionSource, shape = null)
}

private data class ShapedFocusRing(private val shape: Shape) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusRingNode(interactionSource, shape)
}

private class FocusRingNode(
    private val interactionSource: InteractionSource,
    /** Null follows the theme's pill. */
    private val shape: Shape?,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var isFocused = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                val nowFocused = when (interaction) {
                    is FocusInteraction.Focus -> true
                    is FocusInteraction.Unfocus -> false
                    else -> return@collect
                }
                if (nowFocused == isFocused) return@collect
                isFocused = nowFocused
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        isFocused = false
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!isFocused) return
        val tokens = currentValueOf(LocalLauncherTokens)
        val width = V2Spacing.focusRing.toPx()
        val ringSize = Size((size.width - width).coerceAtLeast(0f), (size.height - width).coerceAtLeast(0f))
        val outline = (shape ?: tokens.shapes.pill).createOutline(ringSize, layoutDirection, this)
        translate(width / 2f, width / 2f) {
            drawOutline(outline, tokens.colors.text, style = Stroke(width))
        }
    }
}
