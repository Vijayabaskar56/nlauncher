package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.focusable
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.rect
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgets
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinSpanRanges
import com.vijayabaskar.nlauncher.ui.home.clock.ClockFaceTap
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetSizeDp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The key of a widget's item on Home. */
fun homeWidgetKey(appWidgetId: Int): String = "home:widget:$appWidgetId"

/** What a widget's long press and drag report to Home. */
internal class WidgetPressCallbacks(
    val canStart: () -> Boolean,
    /** The press armed (true) or the lift ended without a drag still running (false). */
    val onHeld: (Boolean) -> Unit,
    val onMenu: () -> Unit,
    val onDragStart: (windowPosition: Offset) -> Boolean,
    val onDragMove: (windowPosition: Offset) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
)

/** Mutable holder for a node's latest layout coordinates, read only from gesture callbacks. */
private class WidgetCoordinates {
    var value: LayoutCoordinates? = null
}

/**
 * The long press on a widget, read in the [PointerEventPass.Initial] pass of the wrapper around
 * its view. Compose hands an [AndroidView] its touches only after the pager and the page's
 * gestures have seen them, so a check inside the widget's own view would always lose a vertical
 * move to swipe-up and a sideways one to the pager. Here the press is seen first: until the
 * long-press timeout nothing is taken, so the widget's taps and lists and the page's swipes work
 * as usual; once armed every event is consumed, which cancels the widget's own touch and keeps
 * the pager and Home gestures out until the finger lifts. See [WidgetPressTracker].
 */
@Composable
internal fun Modifier.widgetPressGestures(callbacks: WidgetPressCallbacks): Modifier {
    val current by rememberUpdatedState(callbacks)
    val coordinates = remember { WidgetCoordinates() }
    return this
        .onGloballyPositioned { layout -> coordinates.value = layout }
        .pointerInput(Unit) {
            val slop = viewConfiguration.touchSlop
            val timeout = viewConfiguration.longPressTimeoutMillis
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val tracker = WidgetPressTracker(slop)
                tracker.onDown(down.position.x, down.position.y)
                // Through the layout, not origin + local: edit mode zooms the page, and a local
                // offset is in the unzoomed space, so adding it would overshoot the finger.
                fun window(local: Offset): Offset = coordinates.value?.localToWindow(local) ?: local
                var lifted = false
                try {
                    val beforeTimeout = withTimeoutOrNull(timeout) {
                        while (tracker.isWaiting) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            tracker.onMove(change.position.x, change.position.y)
                        }
                    }
                    if (beforeTimeout != null) return@awaitEachGesture
                    if (!tracker.onLongPress(current.canStart())) return@awaitEachGesture
                    lifted = true
                    current.onHeld(true)
                    while (tracker.isHeld) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val step = if (change.pressed) {
                            tracker.onMove(change.position.x, change.position.y)
                        } else {
                            tracker.onUp()
                        }
                        if (step.consumes) change.consume()
                        when (step) {
                            WidgetPressStep.StartDrag -> {
                                val owned = current.onDragStart(window(change.position))
                                tracker.onDragStarted(owned)
                            }
                            WidgetPressStep.DragMove -> current.onDragMove(window(change.position))
                            WidgetPressStep.OpenMenu -> {
                                lifted = false
                                current.onHeld(false)
                                current.onMenu()
                            }
                            WidgetPressStep.EndDrag -> {
                                lifted = false
                                current.onHeld(false)
                                current.onDragEnd()
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    // A lost pointer, a cancelled gesture or a detached node ends the press here.
                    when (tracker.onCancel()) {
                        WidgetPressStep.CancelDrag -> current.onDragCancel()
                        else -> Unit
                    }
                    if (lifted) current.onHeld(false)
                }
            }
        }
}

/**
 * One placed widget at its span size on the grid. At runtime the span rect wraps the host's
 * [android.appwidget.AppWidgetHostView]; a preview with no widget host draws a plate at the same
 * span instead. Both take their long press and drag from [widgetPressGestures]. With [onSelect] set,
 * as in edit mode, the whole widget is one button: a tap selects it and never reaches its content.
 * [clock] draws a clock widget, whose looks are Home's settings.
 */
@Composable
internal fun WidgetCell(
    widget: PlacedWidget,
    metrics: HomeCellMetrics,
    onDragStart: (label: String, windowPosition: Offset) -> Boolean,
    onDragMove: (windowPosition: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMenuRequested: () -> Unit,
    modifier: Modifier = Modifier,
    canStartDrag: () -> Boolean = { true },
    onHeld: (Boolean) -> Unit = {},
    onSelect: (() -> Unit)? = null,
    clock: @Composable (ClockFace, Boolean, ClockFaceTap?) -> Unit = { _, _, _ -> },
    clockDefault: ClockFace = ClockFace.DotDigital,
    onCycleFace: () -> Unit = {},
    clockTapWaitsForDoubleTap: Boolean = false,
) {
    val host = LocalWidgetHost.current
    val placeholderLabel = stringResource(R.string.home_widget_placeholder)
    val builtinLabel = stringResource(builtinWidgetLabel(widget.builtinKind))
    val label = remember(host, widget.appWidgetId, placeholderLabel, builtinLabel) {
        if (widget.isBuiltin) builtinLabel else host?.labelFor(widget.appWidgetId) ?: placeholderLabel
    }
    val haptics = LocalHapticFeedback.current
    // A built-in widget has no view for the host to capture, so it records its own drawing and
    // hands a bitmap to the drag when a long press arms it.
    val snapshots = LocalBuiltinWidgetSnapshots.current
    val drawing = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val pinnableContainer = LocalPinnableContainer.current
    val pinned = remember { PinnedDragHandle() }
    // While the pad is being written on, a long press belongs to its words: it places the caret and selects.
    val writtenOn = LocalBuiltinWidgets.current?.notes?.takeIf { widget.builtinKind == BuiltinWidgetKind.Notes }
    val pressGestures = Modifier.widgetPressGestures(
        WidgetPressCallbacks(
            canStart = { canStartDrag() && writtenOn?.isWriting != true },
            onHeld = { held ->
                if (held) haptics.performV2Haptic(V2HapticType.Lift)
                // A layer not drawn yet has no size and cannot be read; the lift then shows the name.
                if (held && widget.isBuiltin && snapshots != null && drawing.size.width > 0 && drawing.size.height > 0) {
                    scope.launch { snapshots.put(widget.appWidgetId, drawing.toImageBitmap()) }
                }
                onHeld(held)
            },
            onMenu = onMenuRequested,
            onDragStart = { position ->
                val handle = pinnableContainer?.pin()
                val owned = onDragStart(label, position)
                if (owned) pinned.replace(handle) else handle?.release()
                owned
            },
            onDragMove = onDragMove,
            onDragEnd = {
                try {
                    onDragEnd()
                } finally {
                    pinned.release()
                }
            },
            onDragCancel = {
                try {
                    onDragCancel()
                } finally {
                    pinned.release()
                }
            },
        ),
    )
    if (widget.isBuiltin) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(if (writtenOn != null) Modifier.aboveKeyboard { writtenOn.isWriting }.marksNotePad(writtenOn) else Modifier)
                .then(pressGestures)
                // Named like a hosted widget's view, which carries its provider's label. The clock
                // already says the time and date as one phrase.
                .then(
                    if (onSelect == null && widget.builtinKind != BuiltinWidgetKind.Clock) {
                        Modifier.semantics { contentDescription = label }
                    } else {
                        Modifier
                    },
                )
                .drawWithContent {
                    drawing.record { this@drawWithContent.drawContent() }
                    drawLayer(drawing)
                },
        ) {
            BuiltinWidget(
                widget = widget,
                modifier = Modifier.fillMaxSize(),
                clock = clock,
                clockDefault = clockDefault,
                onCycleFace = onCycleFace,
                clockTapWaitsForDoubleTap = clockTapWaitsForDoubleTap,
            )
            if (onSelect != null) WidgetSelectLayer(label, onSelect)
        }
        return
    }
    if (host == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(pressGestures)
                .clip(LauncherTheme.shapes.widget)
                .background(LauncherTheme.colors.tile)
                .then(if (onSelect == null) Modifier.semantics { contentDescription = placeholderLabel } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = placeholderLabel,
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (onSelect != null) WidgetSelectLayer(placeholderLabel, onSelect)
        }
        return
    }
    val density = LocalDensity.current
    val shape = LauncherTheme.shapes.widget
    val appWidgetId = widget.appWidgetId

    var retryAttempt by remember(host, appWidgetId) { mutableIntStateOf(0) }
    var missing by remember(host, appWidgetId) { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize().then(pressGestures)) {
        key(host, appWidgetId, retryAttempt) {
            AndroidView(
                factory = { context ->
                    WidgetFrameLayout(context).apply {
                        host.viewFor(appWidgetId)?.let { widgetView ->
                            addView(widgetView, MATCH_PARENT, MATCH_PARENT)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        with(density) {
                            host.reportSize(
                                appWidgetId,
                                WidgetSizeDp(
                                    widthDp = size.width.toDp().value.roundToInt(),
                                    heightDp = size.height.toDp().value.roundToInt(),
                                ),
                            )
                        }
                    },
                update = { frame ->
                    if (frame.childCount == 0) {
                        host.viewFor(appWidgetId)?.let { widgetView -> frame.addView(widgetView, MATCH_PARENT, MATCH_PARENT) }
                    }
                    missing = frame.childCount == 0
                    frame.outlineProvider = ShapeOutline(shape, density)
                    frame.clipToOutline = true
                },
            )
        }
        if (missing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(LauncherTheme.colors.tile)
                    .v2NamedButton(
                        label = placeholderLabel,
                        onClickAction = {
                            missing = false
                            retryAttempt++
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = placeholderLabel,
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (onSelect != null) WidgetSelectLayer(label, onSelect)
    }
}

/**
 * Covers a widget while Home is edited. It sits inside the cell's own press gestures, so a long press
 * still lifts the widget.
 */
@Composable
private fun WidgetSelectLayer(label: String, onSelect: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = null,
                indication = V2FocusRing(LauncherTheme.shapes.widget),
                role = Role.Button,
                onClick = onSelect,
            )
            .semantics { contentDescription = label },
    )
}

/** Holds the pinned source page of a widget drag across gesture callbacks. */
private class PinnedDragHandle {
    private var handle: PinnableContainer.PinnedHandle? = null

    fun replace(next: PinnableContainer.PinnedHandle?) {
        handle?.release()
        handle = next
    }

    fun release() {
        handle?.release()
        handle = null
    }
}

/** Holds an [android.appwidget.AppWidgetHostView] clipped to the widget shape. */
private class WidgetFrameLayout(context: Context) : FrameLayout(context)

/** What the resize frame needs to know about the item in it. */
@Immutable
internal class ResizableItem(
    /** The cells the item covers now. */
    val rect: CellRect,
    /** The spans each axis can take from here; an axis with one has no handle. */
    val spansX: IntRange,
    val spansY: IntRange,
    val canResizeX: Boolean,
    val canResizeY: Boolean,
    /** Both axes step together, by one handle on the corner. */
    val square: Boolean = false,
    /** How far the item is drawn past its cells. */
    val outset: DpOffset = DpOffset.Zero,
    /** The cells it would cover at a size. */
    val placeAt: (spanX: Int, spanY: Int) -> CellRect,
)

/** [widget] in the resize frame: its handles and limits are what its provider, or its built-in kind, allows. */
@Composable
internal fun resizableWidget(widget: PlacedWidget, metrics: HomeCellMetrics, columns: Int, rows: Int): ResizableItem {
    val host = LocalWidgetHost.current
    val info = remember(host, widget.appWidgetId) { host?.infoFor(widget.appWidgetId) }
    val density = LocalDensity.current
    val resizeMode = info?.resizeMode ?: AppWidgetProviderInfo.RESIZE_BOTH
    val providerInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info else null
    val builtinRanges = builtinSpanRanges(widget, columns, rows)
    val spanRangeX = builtinRanges?.first ?: ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeWidth ?: 0,
        maxResizePx = providerInfo?.maxResizeWidth ?: 0,
        gapDp = metrics.gap,
        strideDp = metrics.cellWidth + metrics.gap,
        density = density.density,
        gridSpan = columns,
    )
    val spanRangeY = builtinRanges?.second ?: ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeHeight ?: 0,
        maxResizePx = providerInfo?.maxResizeHeight ?: 0,
        gapDp = metrics.gap,
        strideDp = metrics.cellHeight + metrics.gap,
        density = density.density,
        gridSpan = rows,
    )
    return ResizableItem(
        rect = CellRect(widget.x, widget.y, widget.spanX, widget.spanY),
        spansX = ResizeRules.spansWithin(spanRangeX, columns - widget.x),
        spansY = ResizeRules.spansWithin(spanRangeY, rows - widget.y),
        // A built-in kind with one fixed span on an axis offers no handle there.
        canResizeX = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0 && (builtinRanges == null || spanRangeX.first < spanRangeX.last),
        canResizeY = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0 && (builtinRanges == null || spanRangeY.first < spanRangeY.last),
        outset = widget.frameOutset,
        placeAt = { spanX, spanY -> CellRect(widget.x, widget.y, spanX, spanY) },
    )
}

/**
 * A folder's [tile] in the resize frame: one cell, or two each way. It grows over the free cells
 * [HomeGrid.folderRect] finds; with none, the frame still follows the finger and springs back.
 */
internal fun resizableFolder(home: HomeSettings, tile: HomeTile): ResizableItem {
    val folderId = checkNotNull(tile.folder).id
    val spans = 1..HomeTile.LARGE_FOLDER_SPAN
    return ResizableItem(
        rect = tile.rect,
        spansX = spans,
        spansY = spans,
        canResizeX = true,
        canResizeY = true,
        square = true,
        placeAt = { span, _ ->
            HomeGrid.folderRect(home, folderId, span) ?: CellRect(
                x = tile.x.coerceAtMost(home.layout.columns - span),
                y = tile.y.coerceAtMost(home.layout.rows - span),
                spanX = span,
                spanY = span,
            )
        },
    )
}

/**
 * The frame a widget or folder is resized in: an outline in the wallpaper ink, with a handle on each
 * edge that can move, or on the corner of a [ResizableItem.square] one. A drag steps the outline a cell
 * at a time, on a spring its handles ride along with. Letting go asks [onResize] for the new size: the
 * item takes it, or, when something is in the way, the outline springs back. The frame stays for the
 * next edge until [onDone], which its button and a tap outside call; once it is not [visible] it fades
 * out and reports [onHidden]. It fills the whole page cell area it is placed in, and is composed anew
 * for each item.
 */
@Composable
internal fun ItemResizeOverlay(
    item: ResizableItem,
    metrics: HomeCellMetrics,
    onResize: (spanX: Int, spanY: Int) -> Boolean,
    onDone: () -> Unit,
    onPreview: (spanX: Int, spanY: Int) -> Unit = { _, _ -> },
    visible: Boolean,
    onHidden: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val rect = item.rect
    val strideXDp = metrics.cellWidth + metrics.gap
    val strideYDp = metrics.cellHeight + metrics.gap
    val strideXPx = with(density) { strideXDp.dp.toPx() }
    val strideYPx = with(density) { strideYDp.dp.toPx() }
    var previewSpanX by remember { mutableIntStateOf(rect.spanX) }
    var previewSpanY by remember { mutableIntStateOf(rect.spanY) }
    // The drag in progress on each axis: how far it has gone, and the span it started from.
    val dragTotal = remember { floatArrayOf(0f, 0f) }
    val dragFrom = remember { intArrayOf(rect.spanX, rect.spanY) }
    val openedWith = remember { rect.spanX to rect.spanY }

    val animationsDisabled = rememberAnimationsDisabled()
    val presence = remember { Animatable(if (animationsDisabled) 1f else 0f) }
    LaunchedEffect(visible, animationsDisabled) {
        when {
            animationsDisabled -> presence.snapTo(if (visible) 1f else 0f)
            visible -> presence.animateTo(1f, V2Motion.enter())
            else -> presence.animateTo(0f, V2Motion.fast())
        }
        if (!visible) onHidden()
    }
    // Read while laying out only, so a step moves the outline without recomposing the frame.
    val outlineSpring: AnimationSpec<Float> = if (animationsDisabled) snap() else V2Motion.settle(visibilityThreshold = 0.1f)
    val outlineAt = item.placeAt(previewSpanX, previewSpanY)
    val outlineX = animateFloatAsState(outlineAt.x * strideXDp, outlineSpring, label = "resizeX")
    val outlineY = animateFloatAsState(outlineAt.y * strideYDp, outlineSpring, label = "resizeY")
    val outlineWidth = animateFloatAsState(metrics.widgetWidth(previewSpanX), outlineSpring, label = "resizeWidth")
    val outlineHeight = animateFloatAsState(metrics.widgetHeight(previewSpanY), outlineSpring, label = "resizeHeight")
    val outset = item.outset
    val done = {
        if (openedWith != rect.spanX to rect.spanY) haptics.performV2Haptic(V2HapticType.Drop)
        onDone()
    }
    val backToItem = {
        previewSpanX = rect.spanX
        previewSpanY = rect.spanY
        onPreview(rect.spanX, rect.spanY)
    }
    val letGo = {
        val changed = previewSpanX != rect.spanX || previewSpanY != rect.spanY
        if (changed && !onResize(previewSpanX, previewSpanY)) {
            haptics.performV2Haptic(V2HapticType.Reject)
            backToItem()
        }
    }

    /** The spans [deltaX] and [deltaY] cells away from [fromX] and [fromY]; a square item goes by the longer way. */
    fun spansFrom(fromX: Int, fromY: Int, deltaX: Float, deltaY: Float): Pair<Int, Int> {
        val both = if (abs(deltaX) > abs(deltaY)) deltaX else deltaY
        return ResizeRules.spanFor(fromX, if (item.square) both else deltaX, item.spansX) to
            ResizeRules.spanFor(fromY, if (item.square) both else deltaY, item.spansY)
    }

    fun startDrag() {
        dragTotal.fill(0f)
        dragFrom[0] = previewSpanX
        dragFrom[1] = previewSpanY
    }

    /** Follows the finger by [deltaX] and [deltaY] pixels; a handle for one axis leaves the other at 0. */
    fun drag(deltaX: Float, deltaY: Float) {
        dragTotal[0] += deltaX
        dragTotal[1] += deltaY
        val (spanX, spanY) = spansFrom(dragFrom[0], dragFrom[1], dragTotal[0] / strideXPx, dragTotal[1] / strideYPx)
        if (spanX == previewSpanX && spanY == previewSpanY) return
        previewSpanX = spanX
        previewSpanY = spanY
        onPreview(spanX, spanY)
        haptics.performV2Haptic(V2HapticType.Tick)
    }

    /** One step of [deltaX] or [deltaY] cells, for TalkBack's actions and the arrow keys. */
    fun step(deltaX: Int, deltaY: Int): Boolean {
        // From the size asked for last: the item itself may not have been stored at it yet.
        val (spanX, spanY) = spansFrom(previewSpanX, previewSpanY, deltaX.toFloat(), deltaY.toFloat())
        if (spanX == previewSpanX && spanY == previewSpanY || !onResize(spanX, spanY)) {
            haptics.performV2Haptic(V2HapticType.Reject)
            return false
        }
        previewSpanX = spanX
        previewSpanY = spanY
        haptics.performV2Haptic(V2HapticType.Tick)
        return true
    }
    val resizeLabel = stringResource(R.string.home_widget_resize)
    val sizeLabel = stringResource(R.string.home_widget_size, rect.spanX, rect.spanY)
    val doneLabel = stringResource(R.string.home_widget_resize_done)
    val wider = stringResource(R.string.home_widget_wider)
    val narrower = stringResource(R.string.home_widget_narrower)
    val taller = stringResource(R.string.home_widget_taller)
    val shorter = stringResource(R.string.home_widget_shorter)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (visible) Modifier else Modifier.drawnOnly())
            .graphicsLayer { alpha = presence.value },
    ) {
        // A long press outside ends it too: it must not reach the page's Home menu gesture.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    interactionSource = null,
                    indication = null,
                    enabled = visible,
                    onClickLabel = doneLabel,
                    onLongClick = done,
                    onClick = done,
                )
                .semantics { contentDescription = doneLabel },
        )
        V2ActionButton(
            label = doneLabel,
            onClick = { if (visible) done() },
            modifier = Modifier.layout { measurable, constraints ->
                val pill = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val top = ResizeRules.donePillTop(
                    widgetTop = (outlineY.value.dp - outset.y).toPx(),
                    widgetBottom = ((outlineY.value + outlineHeight.value).dp + outset.y).toPx(),
                    handleReach = (V2Spacing.touchTarget / 2).toPx(),
                    pillHeight = pill.height.toFloat(),
                    gap = HomeMetrics.labelGap.toPx(),
                    areaHeight = constraints.maxHeight.toFloat(),
                )
                val start = ResizeRules.donePillStart(
                    widgetStart = outlineX.value.dp.toPx(),
                    pillWidth = pill.width.toFloat(),
                    areaWidth = constraints.maxWidth.toFloat(),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    pill.placeRelative(start.roundToInt(), top.roundToInt())
                }
            },
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(outlineX.value.dp.roundToPx(), outlineY.value.dp.roundToPx()) }
                .layout { measurable, _ ->
                    val outline = measurable.measure(
                        Constraints.fixed(outlineWidth.value.dp.roundToPx(), outlineHeight.value.dp.roundToPx()),
                    )
                    layout(outline.width, outline.height) { outline.place(0, 0) }
                }
                .testTag("home_resize_outline")
                .onKeyEvent { event ->
                    val (deltaX, deltaY) = when (event.key) {
                        Key.DirectionRight if item.canResizeX -> 1 to 0
                        Key.DirectionLeft if item.canResizeX -> -1 to 0
                        Key.DirectionDown if item.canResizeY -> 0 to 1
                        Key.DirectionUp if item.canResizeY -> 0 to -1
                        else -> return@onKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) step(deltaX, deltaY)
                    true
                }
                .focusable()
                .semantics {
                    contentDescription = resizeLabel
                    stateDescription = sizeLabel
                    customActions = buildList {
                        if (item.canResizeX) {
                            add(CustomAccessibilityAction(wider) { step(1, 0) })
                            add(CustomAccessibilityAction(narrower) { step(-1, 0) })
                        }
                        // A square item has the one pair: taller would do what wider does.
                        if (item.canResizeY && !item.square) {
                            add(CustomAccessibilityAction(taller) { step(0, 1) })
                            add(CustomAccessibilityAction(shorter) { step(0, -1) })
                        }
                    }
                },
        ) {
            // A child of its own, under the handles: as this box's border it would be drawn over them.
            Box(Modifier.matchParentSize().outset(outset).border(HomeMetrics.selectedStroke, LauncherTheme.homeInk.ink, LauncherTheme.shapes.widget))
            val arriving = Modifier.graphicsLayer {
                scaleX = lerp(V2Motion.startScale, 1f, presence.value)
                scaleY = scaleX
            }
            val reach = V2Spacing.touchTarget / 2
            if (item.square) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Free,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = reach - CornerHandleInset, y = reach - CornerHandleInset)
                        .then(arriving),
                    onDragStart = ::startDrag,
                    onDrag = ::drag,
                    onDragEnd = letGo,
                    onDragCancel = backToItem,
                )
                return@Box
            }
            if (item.canResizeX) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Horizontal,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = reach + outset.x)
                        .then(arriving),
                    onDragStart = ::startDrag,
                    onDrag = { deltaX, _ -> drag(deltaX, 0f) },
                    onDragEnd = letGo,
                    onDragCancel = backToItem,
                )
            }
            if (item.canResizeY) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Vertical,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = reach + outset.y)
                        .then(arriving),
                    onDragStart = ::startDrag,
                    onDrag = { _, deltaY -> drag(0f, deltaY) },
                    onDragEnd = letGo,
                    onDragCancel = backToItem,
                )
            }
        }
    }
}

/** How far in from the frame's square corner the corner handle sits, so it rides the rounded line. */
private val CornerHandleInset = 8.dp

/** A rounded-rectangle outline with [shape]'s top-start corner, which the row shapes use all round. */
private class ShapeOutline(private val shape: CornerBasedShape, private val density: Density) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        val radius = shape.topStart.toPx(Size(view.width.toFloat(), view.height.toFloat()), density)
        outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}
