package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import kotlinx.coroutines.launch

/** The smallest size a tappable control may have, per the Android accessibility guidelines. */
internal val MinTouchTarget = 48.dp
internal val SeparatorThickness = 1.dp
internal val GlyphSize = 20.dp

@Composable
internal fun Separator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SeparatorThickness)
            .background(LauncherTheme.colors.separator),
    )
}

/**
 * An icon that draws from memory when it can and loads off the main thread when it cannot.
 *
 * [cached] is read on every composition, so an icon already in memory is in the first frame,
 * however fast the list scrolls. On a miss it loads, and until the load lands it keeps whatever
 * it showed before, then [lastShown]: a style change or an app update swaps icons in place instead
 * of blanking them. Only an icon never drawn before draws [placeholder], or an empty square of
 * [size] when none is given.
 */
@Composable
internal fun AsyncIcon(
    key: Any?,
    size: Dp,
    load: suspend (sizePx: Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    cached: (sizePx: Int) -> ImageBitmap? = { null },
    lastShown: () -> ImageBitmap? = { null },
    placeholder: (@Composable () -> Unit)? = null,
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val hit = cached(sizePx)
    var loaded by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(key, sizePx) {
        // A hit is recorded too, so the next miss keeps this icon rather than an older one.
        loaded = cached(sizePx) ?: load(sizePx)
    }
    val shown = hit ?: loaded ?: lastShown()

    Box(modifier = modifier.size(size)) {
        // Every caller names the icon in a label beside it or in its own semantics.
        if (shown != null) {
            Image(bitmap = shown, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            placeholder?.invoke()
        }
    }
}

/**
 * Fills the pressed or focused control with [color] instead of Material's ripple, the way a
 * command palette marks the row under the finger. Clip the control before `clickable` to give the
 * fill its shape.
 */
internal data class FillIndication(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FillIndicationNode(interactionSource, color)
}

private class FillIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
) : Modifier.Node(), DrawModifierNode {
    private var isActive = false

    override fun onAttach() {
        coroutineScope.launch {
            val active = mutableSetOf<Interaction>()
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> active += interaction
                    is PressInteraction.Release -> active -= interaction.press
                    is PressInteraction.Cancel -> active -= interaction.press
                    is FocusInteraction.Focus -> active += interaction
                    is FocusInteraction.Unfocus -> active -= interaction.focus
                }
                val nowActive = active.isNotEmpty()
                if (nowActive != isActive) {
                    isActive = nowActive
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        if (isActive) drawRect(color)
        drawContent()
    }
}

@Composable
internal fun selectionIndication(): FillIndication = FillIndication(LauncherTheme.colors.selection)

/** A 48dp round button holding one glyph. */
@Composable
internal fun GlyphButton(
    glyph: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LauncherTheme.colors.textSecondary,
) {
    Box(
        modifier = modifier
            .size(MinTouchTarget)
            .clip(LauncherTheme.shapes.chip)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(GlyphSize),
        )
    }
}
