package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import kotlin.math.roundToInt

/** How far edit mode zooms the page out into its card. */
internal const val EditCardScale = 0.88f

private val EditCardRadius = 28.dp
internal val EditCardOutset = 8.dp
private const val EditCardStrokeAlpha = 0.3f
private const val EditCardFillAlpha = 0.05f
private val DockPadding = 6.dp

/** How far the editing heading rises as it fades in. */
private val HeadingRise = 4.dp

/** The page scale at edit-mode progress [fraction]. */
internal fun editCardScale(fraction: Float): Float = 1f - (1f - EditCardScale) * fraction.coerceIn(0f, 1f)

/**
 * Edit mode's page card: a faint rounded outline and fill behind the zoomed-out page, faded in
 * by [fraction], so the shrink reads as the page lifting into a card rather than its content
 * drifting toward the middle. Drawn inside the page's own scaled layer.
 */
internal fun Modifier.editPageCard(ink: Color, fraction: () -> Float): Modifier = drawBehind {
    val f = fraction().coerceIn(0f, 1f)
    if (f <= 0f) return@drawBehind
    val radius = CornerRadius(EditCardRadius.toPx() / EditCardScale)
    // Wider than the page by a little, so its edge never runs through the first row or the date.
    val outset = EditCardOutset.toPx() / EditCardScale
    val topLeft = Offset(-outset, -outset)
    val cardSize = Size(size.width + outset * 2, size.height + outset * 2)
    drawRoundRect(color = ink.copy(alpha = EditCardFillAlpha * f), topLeft = topLeft, size = cardSize, cornerRadius = radius)
    drawRoundRect(
        color = ink.copy(alpha = EditCardStrokeAlpha * f),
        topLeft = topLeft,
        size = cardSize,
        cornerRadius = radius,
        style = Stroke(width = V2Spacing.hairline.toPx() / EditCardScale),
    )
}

/**
 * "Editing Home · drag to move", in the margin the zoomed-out card leaves above itself, lined up
 * with the card's grid and faded in by [fraction]. It sits outside the card so the clock inside
 * keeps its date line, and it shows on every page. [modifier] should fill the page's unscaled box.
 */
@Composable
internal fun HomeEditHeading(text: String, fraction: () -> Float, modifier: Modifier = Modifier) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    Box(modifier = modifier) {
        Text(
            text = text,
            // Medium like the clock's date line, so the thin mono strokes keep the ink's contrast.
            style = LauncherTheme.typography.section.copy(fontWeight = FontWeight.Medium, shadow = ink.halo.toShadow(density)),
            color = ink.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val inset = (constraints.maxWidth * (1f - EditCardScale) / 2f + HomeMetrics.padH.toPx() * EditCardScale).roundToInt()
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (constraints.maxWidth - inset * 2).coerceAtLeast(0)))
                    val margin = constraints.maxHeight * (1f - EditCardScale) / 2f
                    val top = ((margin - placeable.height) / 2f).roundToInt().coerceAtLeast(0)
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(inset, top) }
                }
                .graphicsLayer {
                    val f = fraction().coerceIn(0f, 1f)
                    alpha = f
                    translationY = (1f - f) * HeadingRise.toPx()
                },
        )
    }
}

/**
 * The edit-mode dock: a glass pill with equal-width actions, each an icon over a one-line
 * caption, and Done at its natural width. Actions share what Done leaves, so no label is clipped
 * by a rounded end and Done never collapses to an ellipsis.
 */
@Composable
internal fun HomeEditDock(
    actions: List<V2EditBarAction>,
    onAction: (Int) -> Unit,
    onDone: () -> Unit,
    doneLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    // Opaque, like the Undo pill: its captions must read on any wallpaper.
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(horizontal = DockPadding),
        solid = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = V2Spacing.editBarHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            actions.forEachIndexed { index, action ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = V2Spacing.touchTarget)
                        .v2PressScale()
                        .clickable(
                            interactionSource = null,
                            indication = V2FocusRing(LauncherTheme.shapes.chip),
                            role = Role.Button,
                            onClick = { onAction(index) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(V2Spacing.editBarIconGap, Alignment.CenterVertically),
                ) {
                    V2Icon(action.icon, V2Spacing.editBarIcon, colors.text)
                    Text(
                        text = action.label,
                        style = LauncherTheme.typography.caption,
                        color = colors.text2,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            V2ActionButton(label = doneLabel, onClick = onDone, modifier = Modifier.padding(start = 4.dp))
        }
    }
}
