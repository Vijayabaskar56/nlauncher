package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.v2Glyph
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import kotlinx.coroutines.flow.first

/** How near the page's edge a held row starts to scroll it, about a row and a half. */
private val EdgeScrollBand = 80.dp

/** The page's speed with the finger right at its edge, per second. */
private val EdgeScrollMaxSpeed = 900.dp

/** Test tag of a row's drag handle, which a screen reader does not stop on. */
internal const val REORDER_HANDLE_TAG = "reorderHandle"

/** Stands in for the rows while a list has none, so the message comes and goes like a row. */
private data object EmptyRow

/**
 * A card of rows that open and close as [items] come and go. With [onMove] a row's
 * [ListRowScope.Handle] drags it into another place: [onMove] is called once, when it is let go
 * somewhere new. A screen reader gets "Move up" and "Move down" on the row instead, so put
 * [ListRowScope.rowModifier] on the row itself.
 *
 * [emptyText] shows while there are no items. [footer] is a last row that stays put, such as "Add
 * engine". While [enabled] is false the order cannot be changed. [isCard] false leaves the ground
 * out, for items that are whole cards themselves.
 */
@Composable
internal fun <T : Any> SettingsRowList(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    onMove: ((item: T, move: ListMove) -> Unit)? = null,
    emptyText: String? = null,
    enabled: Boolean = true,
    isCard: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    row: @Composable ListRowScope.(T) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { RowListState(scope) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val hairline = if (isCard) with(density) { V2Spacing.hairline.roundToPx() } else 0
    state.animationsDisabled = rememberAnimationsDisabled()
    state.gapPx = hairline.toFloat()
    state.edgeBandPx = with(density) { EdgeScrollBand.toPx() }
    state.edgeScrollMaxPx = with(density) { EdgeScrollMaxSpeed.toPx() }
    state.haptic = { type -> haptics.performV2Haptic(type) }

    // A row on its way out still draws the item it had.
    val lastItems = remember { HashMap<Any, T>() }
    items.forEach { item -> lastItems[key(item)] = item }
    val rows = state.rowsFor(if (items.isEmpty() && emptyText != null) listOf(EmptyRow) else items.map(key))
    lastItems.keys.retainAll(rows.mapTo(HashSet()) { shown -> shown.key })

    val store: (T, ListMove?) -> Unit = { item, move -> if (move != null) onMove?.invoke(item, move) }
    val latestStore by rememberUpdatedState(store)

    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.group
    val ground = if (!isCard) {
        Modifier
    } else {
        Modifier
            .graphicsLayer {
                this.shape = shape
                clip = !state.hasRaisedRow
            }
            .background(colors.tile, shape)
    }
    Layout(
        modifier = modifier
            // A held row reaches past the card, over the one below it.
            .zIndex(if (state.hasRaisedRow) 1f else 0f)
            .fillMaxWidth()
            .then(ground)
            .nestedScroll(NoNestedScroll, state.pageScroll),
        content = {
            rows.forEach { listRow ->
                key(listRow.key) {
                    ListRowSlot(state, listRow) {
                        val item = lastItems[listRow.key]
                        if (item == null) {
                            if (isCard) V2Message(emptyText.orEmpty()) else SettingsCard { V2Message(emptyText.orEmpty()) }
                        } else {
                            val rowScope = ListRowScope(
                                state = state,
                                row = listRow,
                                isReorderable = onMove != null,
                                isEnabled = enabled,
                                onMoved = { move -> latestStore(item, move) },
                            )
                            rowScope.row(item)
                        }
                    }
                }
            }
            if (footer != null) Box(Modifier.drawBehind { drawCut(colors.bg) }) { footer() }
        },
    ) { measurables, constraints ->
        val rowConstraints = constraints.copy(minHeight = 0)
        val placeables = measurables.map { measurable -> measurable.measure(rowConstraints) }
        val tops = IntArray(placeables.size)
        var bottom = 0
        placeables.forEachIndexed { index, placeable ->
            // The cut above a row closes with it, and there is none above the first.
            tops[index] = bottom + minOf(hairline, bottom, placeable.height)
            bottom = tops[index] + placeable.height
            rows.getOrNull(index)?.height = placeable.height.toFloat()
        }
        layout(constraints.maxWidth, bottom) {
            placeables.forEachIndexed { index, placeable ->
                val listRow = rows.getOrNull(index)
                if (listRow == null) {
                    placeable.place(x = 0, y = tops[index])
                    return@forEachIndexed
                }
                state.place(listRow, index, tops[index].toFloat())
                placeable.placeWithLayer(x = 0, y = tops[index], zIndex = if (state.isRaised(listRow)) 1f else 0f) {
                    translationY = state.offsetOf(listRow)
                }
            }
        }
    }
}

/** What a row of a [SettingsRowList] is given to be moved by. */
@Stable
internal class ListRowScope(
    private val state: RowListState,
    private val row: ListRow,
    private val isReorderable: Boolean,
    private val isEnabled: Boolean,
    private val onMoved: (ListMove?) -> Unit,
) {
    /** The screen reader's moves. They go on the row's own node, which holds its switch or click. */
    val rowModifier: Modifier
        @Composable get() {
            if (!isReorderable) return Modifier.fillMaxWidth()
            val up = moveAction(stringResource(R.string.settings_list_move_up), by = -1)
            val down = moveAction(stringResource(R.string.settings_list_move_down), by = 1)
            return Modifier.fillMaxWidth().semantics(mergeDescendants = true) { customActions = listOfNotNull(up, down) }
        }

    private fun moveAction(label: String, by: Int): CustomAccessibilityAction? {
        if (!isEnabled || !state.canMove(row, by)) return null
        return CustomAccessibilityAction(label) {
            onMoved(state.move(row, by))
            true
        }
    }

    /** The six dots that drag the row. Put it last in the row's `action`. */
    @Composable
    fun Handle() {
        if (!isReorderable) return
        Box(
            modifier = Modifier
                .rowEndControl()
                .size(V2Spacing.touchTarget)
                .testTag(REORDER_HANDLE_TAG)
                .then(if (isEnabled) Modifier.dragsRow(state, row, onMoved) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(DragHandleGlyph, V2Spacing.leadingGlyph, LauncherTheme.colors.text2)
        }
    }
}

/**
 * Lines a 48 dp control's glyph up with the chevrons and checks of other rows: the target reaches
 * into the row's end padding, where there is nothing else to touch.
 */
internal fun Modifier.rowEndControl(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val overhang = ((V2Spacing.touchTarget - V2Spacing.leadingGlyph) / 2).roundToPx()
    layout((placeable.width - overhang).coerceAtLeast(0), placeable.height) { placeable.placeRelative(0, 0) }
}

@Composable
private fun Modifier.dragsRow(state: RowListState, row: ListRow, onMoved: (ListMove?) -> Unit): Modifier {
    val latestOnMoved by rememberUpdatedState(onMoved)
    val insets = WindowInsets.safeDrawing
    val window = LocalWindowInfo.current
    val coordinates = remember { HandleCoordinates() }
    return this
        .onPlaced { placed -> coordinates.placed = placed }
        .pointerInput(state, row) {
            // The handle moves with its row, and grows with it, so only the window says how far a finger went.
            fun windowY(position: Offset): Float = coordinates.placed?.takeIf { it.isAttached }?.localToWindow(position)?.y ?: 0f
            awaitEachGesture {
                val down = awaitFirstDown()
                // Or the row behind would open or switch on a tap that missed the drag.
                down.consume()
                var pastSlop = 0f
                val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    change.consume()
                    pastSlop = overSlop
                } ?: return@awaitEachGesture
                state.viewportTop = insets.getTop(this).toFloat()
                state.viewportBottom = (window.containerSize.height - insets.getBottom(this)).toFloat()
                val startY = windowY(start.position)
                if (!state.lift(row, startY - pastSlop)) return@awaitEachGesture
                val velocity = VelocityTracker()
                var isFinished = false
                try {
                    state.dragTo(startY)
                    isFinished = verticalDrag(start.id) { change ->
                        change.consume()
                        val y = windowY(change.position)
                        velocity.addPosition(change.uptimeMillis, Offset(0f, y))
                        state.dragTo(y)
                    }
                } finally {
                    // A call, a rotation or the page closing takes the finger away without a release.
                    if (isFinished) latestOnMoved(state.drop(velocity.calculateVelocity().y)) else state.cancel()
                }
            }
        }
}

/** Where the handle is, for the gesture; nothing is drawn from it. */
private class HandleCoordinates(var placed: LayoutCoordinates? = null)

private object NoNestedScroll : NestedScrollConnection

/** The cut above a row, where the page's ground shows through the card. It moves with the row. */
private fun DrawScope.drawCut(color: Color, alpha: Float = 1f) {
    val height = V2Spacing.hairline.roundToPx().toFloat()
    drawRect(color, topLeft = Offset(0f, -height), size = Size(size.width, height), alpha = alpha)
}

/** One row's ground, lift, and coming and going. */
@Composable
private fun ListRowSlot(state: RowListState, row: ListRow, content: @Composable () -> Unit) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.group
    // The shadow that sets a held row apart does not show on a dark page.
    val held = if (colors.isDark) colors.tile2 else colors.tile
    val lift = rememberV2LiftState()
    val animationsDisabled = state.animationsDisabled
    val isLeaving = !row.presence.targetState
    LaunchedEffect(row, row.isHeld) {
        if (row.isHeld) return@LaunchedEffect
        snapshotFlow { lift.fraction == 0f && row.shift == 0f }.first { isDown -> isDown }
        state.settled(row)
    }
    LaunchedEffect(row, isLeaving) {
        if (!isLeaving) return@LaunchedEffect
        snapshotFlow { row.presence.isIdle && !row.presence.currentState }.first { isGone -> isGone }
        state.forget(row)
    }
    Box(
        Modifier
            .v2Lift(row.isHeld, shape, lift)
            .drawBehind {
                val raised = lift.fraction.coerceIn(0f, 1f)
                drawCut(colors.bg, alpha = 1f - raised)
                if (raised > 0f) drawOutline(shape.createOutline(size, layoutDirection, this), lerp(colors.tile, held, raised))
            },
    ) {
        AnimatedVisibility(
            visibleState = row.presence,
            enter = if (animationsDisabled) EnterTransition.None else RowEnter,
            exit = if (animationsDisabled) ExitTransition.None else RowExit,
        ) {
            Box(if (isLeaving) Modifier.outOfReach() else Modifier) { content() }
        }
    }
}

/** A row on its way out is only a picture: no finger and no screen reader finds it. */
private fun Modifier.outOfReach(): Modifier = this
    .clearAndSetSemantics {}
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { change -> change.consume() }
        }
    }

/** [V2Motion.itemPlacementSpring] for a height: the neighbours close the gap as the row leaves. */
private val RowHeightSpring: SpringSpec<IntSize> = V2Motion.itemPlacementSpring.run {
    spring(dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = IntSize.VisibilityThreshold)
}

private val RowEnter: EnterTransition =
    expandVertically(RowHeightSpring, expandFrom = Alignment.Top) +
        fadeIn(tween(V2Motion.addMs, easing = V2Motion.EaseOut)) +
        scaleIn(tween(V2Motion.addMs, easing = V2Motion.EaseOut), initialScale = V2Motion.addInitialScale)

private val RowExit: ExitTransition =
    shrinkVertically(RowHeightSpring, shrinkTowards = Alignment.Top) +
        fadeOut(tween(V2Motion.removeMs, easing = V2Motion.EaseOut)) +
        scaleOut(tween(V2Motion.removeMs, easing = V2Motion.EaseOut), targetScale = V2Motion.removeListScale)

/** Six dots, the matrix's own way to say "grip here". */
private val DragHandleGlyph = v2Glyph("drag-handle") {
    for (x in listOf(9f, 15f)) {
        for (y in listOf(6f, 12f, 18f)) {
            moveTo(x - DOT_REACH, y)
            arcToRelative(DOT_REACH, DOT_REACH, 0f, true, true, DOT_REACH * 2, 0f)
            arcToRelative(DOT_REACH, DOT_REACH, 0f, true, true, -DOT_REACH * 2, 0f)
        }
    }
}
private const val DOT_REACH = 0.4f
