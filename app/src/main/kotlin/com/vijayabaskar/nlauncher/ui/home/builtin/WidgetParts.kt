package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import kotlin.math.floor
import kotlin.math.hypot

/**
 * What a widget shows instead of its content: a glyph, a title, a hint and, when the widget needs
 * something from the user, one action. One row when the widget is short, a stack when it is tall;
 * the hint gives way first when room runs out.
 */
@Composable
internal fun WidgetMessage(
    glyph: ImageVector,
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier) {
        val width = maxWidth
        val compact = maxHeight < CompactHeight
        val padding = if (compact) CompactPlatePadding else PlatePadding
        BuiltinPlate(padding = PaddingValues(padding)) {
            if (compact) {
                Row(modifier = Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                    // Narrow and short: the action alone carries it, the glyph steps aside.
                    val showGlyph = width >= 220.dp || actionLabel == null
                    if (showGlyph) {
                        WidgetGlyph(glyph)
                        Spacer(Modifier.width(12.dp))
                    }
                    MessageText(title, hint.takeIf { width >= 200.dp }, Modifier.weight(1f))
                    if (actionLabel != null && onAction != null) {
                        Spacer(Modifier.width(8.dp))
                        V2ActionButton(label = actionLabel, onClick = onAction, compact = true)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopStart)) {
                    WidgetGlyph(glyph)
                    Spacer(Modifier.weight(1f))
                    MessageText(title, hint, Modifier.fillMaxWidth())
                    if (actionLabel != null && onAction != null) {
                        Spacer(Modifier.height(12.dp))
                        V2ActionButton(label = actionLabel, onClick = onAction, compact = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageText(title: String, hint: String?, modifier: Modifier) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = LauncherTheme.typography.titleStrong,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (hint != null) {
            Text(
                text = hint,
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Dots across a disc: eleven to a side, the rim and the label lit, the groove and spindle dark. */
private const val DiscDots = 11

/**
 * A record drawn in dots, for a track with no artwork. Lit dots in the text ink, the rest in the
 * unlit-dot token, on the nested plate.
 */
@Composable
internal fun DotDisc(modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val lit = colors.text
    val off = colors.dotOff
    val ground = colors.tile2
    Canvas(modifier = modifier) {
        drawRect(ground)
        val pitch = size.minDimension / DiscDots
        val radius = pitch * 0.32f
        val center = (DiscDots - 1) / 2f
        for (row in 0 until DiscDots) {
            for (column in 0 until DiscDots) {
                val distance = hypot(column - center, row - center) / center
                val color = when {
                    distance > 1.05f -> Color.Transparent
                    distance > 0.82f -> lit
                    distance > 0.42f -> off
                    distance > 0.15f -> lit
                    else -> off
                }
                if (color == Color.Transparent) continue
                val x = (size.width - pitch * DiscDots) / 2 + pitch * (column + 0.5f)
                val y = (size.height - pitch * DiscDots) / 2 + pitch * (row + 0.5f)
                drawCircle(color, radius, Offset(x, y))
            }
        }
    }
}

/** The gap from one progress dot to the next. */
private val ProgressPitch = 6.dp
private val ProgressDot = 1.6.dp

/** A row of dots lit from the start up to [fraction], the way Nothing's widgets draw a level. */
@Composable
internal fun DotProgress(fraction: Float, modifier: Modifier = Modifier) {
    val lit = LauncherTheme.colors.text
    val off = LauncherTheme.colors.text3.copy(alpha = 0.45f)
    Box(modifier = modifier.height(ProgressPitch)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(ProgressPitch)) {
            val pitch = ProgressPitch.toPx()
            val count = floor(size.width / pitch).toInt().coerceAtLeast(1)
            val litCount = (fraction.coerceIn(0f, 1f) * count).toInt()
            val radius = ProgressDot.toPx()
            val start = (size.width - pitch * count) / 2 + pitch / 2
            for (index in 0 until count) {
                drawCircle(if (index < litCount) lit else off, radius, Offset(start + pitch * index, size.height / 2))
            }
        }
    }
}
