package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** The round plate behind a [V2IconButton]'s glyph. */
enum class V2IconPlate {
    /** Only the glyph: a back arrow, a button inside the search pill, a dismiss X. */
    None,

    /** Solid `tile`, on a page's ground. */
    Tile,

    /** A hairline ring: a stepper's minus and plus. */
    Outline,

    /** Glass with its hairline, over the wallpaper. */
    Glass,

    /** The faint plate for a button lying on a card, glass or solid. */
    OnGlass,

    /** The filled, loudest one: play. */
    Inverse,

    /** The screen's one red thing. */
    Accent,
}

/**
 * A round icon button read as [label], in a 48 dp target whatever its [plateSize]. Plate and glyph
 * shrink together on a press. When [glyph] changes (play to pause) the old one leaves before the
 * new one grows in, so the two are never both readable; change [label] with it.
 *
 * [tint] is the plate's own ink unless given. [dot] marks a button whose setting is not at rest,
 * such as a filter that hides something; say so in [label] too.
 */
@Composable
fun V2IconButton(
    glyph: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    plate: V2IconPlate = V2IconPlate.None,
    plateSize: Dp = V2Spacing.leadingPlate,
    glyphSize: Dp = V2Spacing.leadingGlyph,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
    dot: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val enabledFraction = rememberV2RareFraction(enabled)
    val dotFraction = rememberV2RareFraction(dot)
    val fill = when (plate) {
        V2IconPlate.None, V2IconPlate.Outline -> Color.Transparent
        V2IconPlate.Tile -> colors.tile
        V2IconPlate.Glass -> colors.glass
        V2IconPlate.OnGlass -> colors.glass2
        V2IconPlate.Inverse -> colors.inverse
        V2IconPlate.Accent -> colors.accent
    }
    val edge = when (plate) {
        V2IconPlate.Outline -> colors.line
        V2IconPlate.Glass -> colors.glassLine
        else -> Color.Unspecified
    }
    // A loud plate gives its colour up when disabled, and its ink is then unreadable on what is left.
    val isLoud = plate == V2IconPlate.Inverse || plate == V2IconPlate.Accent
    val ink = tint.takeOrElse {
        when (plate) {
            V2IconPlate.Inverse -> colors.onInverse
            V2IconPlate.Accent -> colors.onAccent
            else -> colors.text
        }
    }
    val disabledInk = v2DisabledInk(if (isLoud) colors.text else ink, 0f)
    fun currentInk(): Color = lerp(disabledInk, ink, enabledFraction.value)

    var plateModifier = Modifier.size(plateSize)
    if (plate != V2IconPlate.None) {
        plateModifier = plateModifier.clip(shape).drawBehind {
            drawRect(if (isLoud) lerp(colors.tile2, fill, enabledFraction.value) else fill)
        }
        if (edge != Color.Unspecified) plateModifier = plateModifier.border(V2Spacing.hairline, edge, shape)
    }
    Box(
        modifier = modifier
            .size(maxOf(V2Spacing.touchTarget, plateSize))
            .v2PressScale(enabled = enabled)
            .v2NamedButton(label, onClick, enabled = enabled),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = plateModifier.drawWithContent {
                drawContent()
                val shown = dotFraction.value
                if (shown > 0f) {
                    drawCircle(
                        color = currentInk(),
                        radius = IconDotSize.toPx() / 2f,
                        center = center + Offset(IconDotOffset.toPx(), IconDotOffset.toPx()),
                        alpha = shown,
                    )
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            V2SwappingGlyph(glyph = glyph, size = glyphSize, tint = ::currentInk)
        }
    }
}

/** The state dot, under the glyph's lower end corner. */
private val IconDotSize = 6.dp
private val IconDotOffset = 7.dp

/**
 * State for [V2SwappingGlyph]: one glyph at a time, and how present it is. A swap takes the glyph
 * on show out from where it is and brings the wanted one in, so a second change part way, or a
 * change straight back, carries on instead of jumping.
 */
@Stable
internal class V2GlyphSwapState(initial: ImageVector) {
    private val shownGlyph = mutableStateOf(initial)
    private val progress = Animatable(1f)

    /** The glyph being drawn, which follows the wanted one half way through a swap. */
    val shown: ImageVector get() = shownGlyph.value

    /** 0f gone, 1f in place; read only in draw lambdas or tests. */
    val presence: Float get() = progress.value

    /** Size of the glyph at its current [presence]; read only in draw lambdas or tests. */
    val scale: Float get() = V2Motion.glyphSwapScale + (1f - V2Motion.glyphSwapScale) * progress.value

    suspend fun show(glyph: ImageVector, animationsDisabled: Boolean) {
        if (animationsDisabled) {
            shownGlyph.value = glyph
            progress.snapTo(1f)
            return
        }
        if (shownGlyph.value != glyph) {
            progress.animateTo(0f, tween(V2Motion.glyphSwapOutMs, easing = V2Motion.EaseOut))
            shownGlyph.value = glyph
        }
        if (progress.value < 1f) progress.animateTo(1f, tween(V2Motion.glyphSwapInMs, easing = V2Motion.EaseOut))
    }
}

/**
 * A glyph that swaps in place when [glyph] changes, drawn without a layer: its fade, size and
 * [tint] are all read as it draws.
 */
@Composable
internal fun V2SwappingGlyph(
    glyph: ImageVector,
    size: Dp,
    tint: () -> Color,
    modifier: Modifier = Modifier,
    state: V2GlyphSwapState = remember { V2GlyphSwapState(glyph) },
) {
    val animationsDisabled = rememberAnimationsDisabled()
    LaunchedEffect(state, glyph, animationsDisabled) { state.show(glyph, animationsDisabled) }
    val painter = rememberVectorPainter(state.shown)
    Box(
        modifier.size(size).drawBehind {
            val presence = state.presence
            if (presence <= 0f) return@drawBehind
            scale(state.scale) {
                with(painter) { draw(this@drawBehind.size, alpha = presence, colorFilter = ColorFilter.tint(tint())) }
            }
        },
    )
}
