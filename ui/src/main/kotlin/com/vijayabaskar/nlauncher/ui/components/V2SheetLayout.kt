package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** How far contents fade into the ground where they scroll under the header or the buttons. */
private val EdgeFade = 20.dp

/**
 * What every sheet is made of: a centred header and, when there is something to save, a row of buttons,
 * both of which stay put while [content] scrolls between them. Contents are cards
 * ([V2SettingsGroupCard]), a page margin in from the sides and a card gap apart.
 *
 * [scroll] is for contents that scroll themselves, such as a lazy list: pass its state, and give it the
 * page margin. Without it the contents scroll here. [pinned] stays put under the header, for a search
 * field or chips that say what the list shows; it brings its own margin, so chips can run off the edge.
 */
@Composable
fun V2SheetLayout(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    buttons: (@Composable () -> Unit)? = null,
    scroll: ScrollableState? = null,
    pinned: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        V2SheetHeader(title = title, subtitle = subtitle, icon = icon, action = action)
        if (pinned != null) Box(Modifier.padding(bottom = V2Spacing.pageMargin)) { pinned() }
        val ownScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .v2ScrollEdges(scroll ?: ownScroll, LauncherTheme.colors.bg)
                .then(
                    if (scroll != null) {
                        Modifier
                    } else {
                        Modifier
                            .verticalScroll(ownScroll)
                            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin)
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.cardGap),
            content = content,
        )
        if (buttons != null) {
            V2ButtonRow(
                modifier = Modifier.padding(
                    start = V2Spacing.pageMargin,
                    top = V2Spacing.stackGap,
                    end = V2Spacing.pageMargin,
                    bottom = V2Spacing.pageMargin,
                ),
                content = buttons,
            )
        }
    }
}

/** Fades contents into [ground] at the edges they scroll past. Read as it draws, so a scroll never recomposes. */
private fun Modifier.v2ScrollEdges(scroll: ScrollableState, ground: Color): Modifier = clipToBounds().drawWithContent {
    drawContent()
    val fade = EdgeFade.toPx().coerceAtMost(size.height / 2f)
    val clear = ground.copy(alpha = 0f)
    if (scroll.canScrollBackward) {
        drawRect(Brush.verticalGradient(listOf(ground, clear), startY = 0f, endY = fade), size = Size(size.width, fade))
    }
    if (scroll.canScrollForward) {
        val top = size.height - fade
        drawRect(
            brush = Brush.verticalGradient(listOf(clear, ground), startY = top, endY = size.height),
            topLeft = Offset(0f, top),
            size = Size(size.width, fade),
        )
    }
}

/**
 * The buttons that end a sheet or dialog: equally wide, the main one last. When a label is too long for
 * its share they stack instead, the main one on top.
 */
@Composable
fun V2ButtonRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(modifier = modifier.fillMaxWidth(), content = content) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.maxWidth, 0) {}
        val gap = V2Spacing.stackGap.roundToPx()
        val share = (constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size
        val sideBySide = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }
        val width = if (sideBySide) share else constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        if (sideBySide) {
            val height = placeables.maxOf { it.height }
            layout(constraints.maxWidth, height) {
                placeables.forEachIndexed { index, it -> it.placeRelative(index * (share + gap), (height - it.height) / 2) }
            }
        } else {
            layout(constraints.maxWidth, placeables.sumOf { it.height } + gap * (placeables.size - 1)) {
                var y = 0
                placeables.asReversed().forEach {
                    it.placeRelative(0, y)
                    y += it.height + gap
                }
            }
        }
    }
}

/** A row of [V2RoundAction]s, equally spaced: what a sheet's thing is most often opened for. */
@Composable
fun V2RoundActions(actions: List<V2RoundAction>, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        actions.forEach { action ->
            V2AppCircle(
                modifier = Modifier.weight(1f),
                label = action.label,
                size = V2Spacing.sheetIcon,
                onClick = action.onClick,
                icon = { tint -> V2Icon(action.glyph, V2Spacing.pageGlyph, tint) },
            )
        }
    }
}

/** One round button of [V2RoundActions], with its label under it. */
class V2RoundAction(val label: String, val glyph: ImageVector, val onClick: () -> Unit)
