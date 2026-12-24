package com.vijayabaskar.nlauncher.notes

import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.blockEnd
import com.vijayabaskar.nlauncher.notes.text.canDrop
import com.vijayabaskar.nlauncher.notes.text.gapAbove
import com.vijayabaskar.nlauncher.notes.text.gapBelow
import com.vijayabaskar.nlauncher.notes.text.levelAfterDrop
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlin.math.abs

/** A checkbox the field has drawn, for TalkBack. A finger's tap goes to the field below it. */
@Composable
internal fun CheckboxNode(label: String, done: Boolean, box: Rect, onTick: () -> Unit, modifier: Modifier = Modifier) {
    val name = label.ifBlank { stringResource(R.string.note_checkbox_empty) }
    Box(
        modifier
            .size(V2Spacing.touchTarget, with(LocalDensity.current) { (box.bottom - box.top).toDp() })
            .semantics {
                contentDescription = name
                role = Role.Checkbox
                toggleableState = ToggleableState(done)
                onClick {
                    onTick()
                    true
                }
            },
    )
}

/** An item on the move: how far down the page the finger is, and the gap it would drop into, if any. */
private data class ItemDrag(val y: Float, val gap: Int?)

/** The six dots beside the item the caret is in. They drag it, with what is nested in it, to another gap. */
@Composable
internal fun ItemHandle(
    doc: NoteDoc,
    line: Int,
    look: NoteLook,
    boxOf: (Int) -> Rect?,
    scrolled: () -> Int,
    scrollBy: (Int) -> Unit,
    height: () -> Int,
    onMove: (Int) -> Unit,
    onPlaced: (LayoutCoordinates) -> Unit,
) {
    val colors = LauncherTheme.colors
    val haptic = LocalHapticFeedback.current
    val box = boxOf(line) ?: return
    val label = stringResource(R.string.note_drag)
    val up = stringResource(R.string.action_move_up)
    val down = stringResource(R.string.action_move_down)
    // Its first row's middle, past the room over the line.
    val middle = box.top + (look.dp(2f) + look.lineHeight / 2).toInt()
    var drag by remember(doc, line) { mutableStateOf<ItemDrag?>(null) }

    fun edge(gap: Int): Int? = if (gap < doc.lines.size) boxOf(gap)?.top else boxOf(doc.lines.lastIndex)?.bottom

    /** The nearest gap to [y] on the page. Its own place counts, and means staying. */
    fun dragTo(y: Float) {
        val nearest = (0..doc.lines.size)
            .filter { gap -> doc.canDrop(line, gap) || gap == line || gap == doc.blockEnd(line) }
            .minByOrNull { gap -> edge(gap)?.let { edge -> abs(edge - y) } ?: Float.MAX_VALUE }
        val gap = nearest?.takeIf { doc.canDrop(line, it) }
        if (drag != null && gap != drag?.gap) haptic.performV2Haptic(V2HapticType.Tick)
        drag = ItemDrag(y, gap)
    }

    drag?.let { moving -> MovingItem(doc, line, look, moving, edge = moving.gap?.let(::edge), scrolled) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, middle - V2Spacing.touchTarget.roundToPx() / 2 - scrolled()) },
        contentAlignment = Alignment.TopEnd,
    ) {
        Box(
            modifier = Modifier
                .size(HandleWidth, V2Spacing.touchTarget)
                .onGloballyPositioned(onPlaced)
                .semantics {
                    contentDescription = label
                    customActions = listOfNotNull(
                        doc.gapAbove(line)?.let { gap -> CustomAccessibilityAction(up) { onMove(gap); true } },
                        doc.gapBelow(line)?.let { gap -> CustomAccessibilityAction(down) { onMove(gap); true } },
                    )
                }
                .pointerInput(doc, line) {
                    val top = (middle - size.height / 2).toFloat()
                    detectDragGestures(
                        onDragStart = { at ->
                            haptic.performV2Haptic(V2HapticType.Lift)
                            dragTo(top + at.y)
                        },
                        onDragCancel = { drag = null },
                        onDragEnd = {
                            haptic.performV2Haptic(V2HapticType.Drop)
                            val gap = drag?.gap
                            drag = null
                            if (gap != null) onMove(gap)
                        },
                        onDrag = { change, by ->
                            change.consume()
                            drag?.let { moving -> dragTo(moving.y + by.y) }
                        },
                    )
                },
            // In the page's margin, since the words of one line cannot make room.
            contentAlignment = Alignment.CenterEnd,
        ) {
            V2Icon(V2Glyphs.DragHandle, V2Spacing.pageGlyph, if (drag != null && colors.isDark) colors.dialMark else colors.text2)
        }
    }

    // Held near an edge, the page moves on under the finger.
    val reach = with(LocalDensity.current) { V2Spacing.touchTarget.toPx() }
    fun step(moving: ItemDrag): Int {
        val onScreen = moving.y - scrolled()
        return when {
            onScreen < reach -> (onScreen - reach) / SCROLL_SLOWNESS
            onScreen > height() - reach -> (onScreen - height() + reach) / SCROLL_SLOWNESS
            else -> 0f
        }.toInt()
    }
    val isNearEdge = drag?.let { step(it) != 0 } == true
    LaunchedEffect(isNearEdge) {
        while (isNearEdge) {
            withFrameNanos { }
            val moving = drag ?: break
            val before = scrolled()
            scrollBy(step(moving))
            // The page has no more to show that way.
            if (scrolled() == before) break
            dragTo(moving.y + scrolled() - before)
        }
    }
}

private const val SCROLL_SLOWNESS = 4
private val HandleWidth = 40.dp

/** The item under the finger, and a line in the gap it would drop into, as deep as it would sit there. */
@Composable
private fun MovingItem(doc: NoteDoc, line: Int, look: NoteLook, moving: ItemDrag, edge: Int?, scrolled: () -> Int) {
    val colors = LauncherTheme.colors
    val nested = doc.blockEnd(line) - line - 1
    Row(
        modifier = Modifier
            .offset { IntOffset(0, moving.y.toInt() - scrolled() - 24.dp.roundToPx()) }
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageMargin)
            .shadow(V2Spacing.popupMenuElevation, LauncherTheme.shapes.row)
            .background(colors.tile2, LauncherTheme.shapes.row)
            .height(V2Spacing.touchTarget)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        Text(
            text = doc.lines[line].text,
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (nested > 0) Text("+$nested", style = LauncherTheme.typography.data, color = colors.text2)
    }
    // Over the item, which would cover the place it is held at.
    if (edge != null && moving.gap != null) {
        val indent = with(LocalDensity.current) { (look.padSide + look.markIndent(doc.levelAfterDrop(line, moving.gap))).toDp() }
        Box(
            Modifier
                .offset { IntOffset(0, edge - scrolled() - 1.dp.roundToPx()) }
                .fillMaxWidth()
                .padding(start = indent, end = V2Spacing.pageMargin)
                .height(2.dp)
                .background(if (colors.isDark) colors.dialMark else colors.text),
        )
    }
}
