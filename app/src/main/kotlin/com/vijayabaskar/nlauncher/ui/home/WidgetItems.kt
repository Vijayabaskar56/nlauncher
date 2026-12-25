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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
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
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetSizeDp
import kotlinx.coroutines.launch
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
    clock: @Composable () -> Unit = {},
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
            BuiltinWidget(widget, Modifier.fillMaxSize(), clock)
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

/**
 * The frame a widget is resized in: an outline in the wallpaper ink, with a handle on each edge its
 * provider lets move. A drag steps the outline a cell at a time, on a spring its handles ride along
 * with. Letting go asks [onResize] for the new size: the widget takes it, or, when something is in the
 * way, the outline springs back. The frame stays for the next edge until [onDone], which its button
 * and a tap outside call; once it is not [visible] it fades out and reports [onHidden]. It fills the
 * whole page cell area it is placed in.
 */
@Composable
internal fun WidgetResizeOverlay(
    widget: PlacedWidget,
    metrics: HomeCellMetrics,
    columns: Int,
    rows: Int,
    onResize: (spanX: Int, spanY: Int) -> Boolean,
    onDone: () -> Unit,
    visible: Boolean,
    onHidden: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = LocalWidgetHost.current
    val info = remember(host, widget.appWidgetId) { host?.infoFor(widget.appWidgetId) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val strideXDp = metrics.cellWidth + metrics.gap
    val strideYDp = metrics.cellHeight + metrics.gap
    val strideXPx = with(density) { strideXDp.dp.toPx() }
    val strideYPx = with(density) { strideYDp.dp.toPx() }
    var previewSpanX by remember(widget.appWidgetId) { mutableIntStateOf(widget.spanX) }
    var previewSpanY by remember(widget.appWidgetId) { mutableIntStateOf(widget.spanY) }
    // The drag in progress on each axis: how far it has gone, and the span it started from.
    val dragTotal = remember(widget.appWidgetId) { floatArrayOf(0f, 0f) }
    val dragFrom = remember(widget.appWidgetId) { intArrayOf(widget.spanX, widget.spanY) }
    val openedWith = remember(widget.appWidgetId) { widget.spanX to widget.spanY }

    val resizeMode = info?.resizeMode ?: AppWidgetProviderInfo.RESIZE_BOTH
    val providerInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info else null
    val builtinRanges = builtinSpanRanges(widget, columns, rows)
    val spanRangeX = builtinRanges?.first ?: ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeWidth ?: 0,
        maxResizePx = providerInfo?.maxResizeWidth ?: 0,
        gapDp = metrics.gap,
        strideDp = strideXDp,
        density = density.density,
        gridSpan = columns,
    )
    val spanRangeY = builtinRanges?.second ?: ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeHeight ?: 0,
        maxResizePx = providerInfo?.maxResizeHeight ?: 0,
        gapDp = metrics.gap,
        strideDp = strideYDp,
        density = density.density,
        gridSpan = rows,
    )
    // A built-in kind with one fixed span on an axis offers no handle there.
    val canResizeX = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0 && (builtinRanges == null || spanRangeX.first < spanRangeX.last)
    val canResizeY = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0 && (builtinRanges == null || spanRangeY.first < spanRangeY.last)
    val minSpanX = spanRangeX.first
    val maxSpanX = spanRangeX.last
    val minSpanY = spanRangeY.first
    val maxSpanY = spanRangeY.last

    val animationsDisabled = rememberAnimationsDisabled()
    val presence = remember(widget.appWidgetId) { Animatable(if (animationsDisabled) 1f else 0f) }
    LaunchedEffect(widget.appWidgetId, visible, animationsDisabled) {
        when {
            animationsDisabled -> presence.snapTo(if (visible) 1f else 0f)
            visible -> presence.animateTo(1f, V2Motion.enter())
            else -> presence.animateTo(0f, V2Motion.fast())
        }
        if (!visible) onHidden()
    }
    // Read while laying out only, so a step moves the outline without recomposing the frame.
    val outlineSpring: AnimationSpec<Float> = if (animationsDisabled) snap() else V2Motion.settle(visibilityThreshold = 0.1f)
    val outlineWidth = animateFloatAsState(metrics.widgetWidth(previewSpanX), outlineSpring, label = "resizeWidth")
    val outlineHeight = animateFloatAsState(metrics.widgetHeight(previewSpanY), outlineSpring, label = "resizeHeight")
    val outset = widget.frameOutset
    val done = {
        if (openedWith != widget.spanX to widget.spanY) haptics.performV2Haptic(V2HapticType.Drop)
        onDone()
    }
    val backToWidget = {
        previewSpanX = widget.spanX
        previewSpanY = widget.spanY
    }
    val letGo = {
        val changed = previewSpanX != widget.spanX || previewSpanY != widget.spanY
        if (changed && !onResize(previewSpanX, previewSpanY)) {
            haptics.performV2Haptic(V2HapticType.Reject)
            backToWidget()
        }
    }

    /** One step of [deltaX] or [deltaY] cells, for TalkBack's actions and the arrow keys. */
    fun step(deltaX: Int, deltaY: Int): Boolean {
        // From the size asked for last: the widget itself may not have been stored at it yet.
        val spanX = ResizeRules.spanFor(previewSpanX, deltaX.toFloat(), minSpanX, maxSpanX, columns - widget.x)
        val spanY = ResizeRules.spanFor(previewSpanY, deltaY.toFloat(), minSpanY, maxSpanY, rows - widget.y)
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
    val sizeLabel = stringResource(R.string.home_widget_size, widget.spanX, widget.spanY)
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
                    widgetTop = ((widget.y * strideYDp).dp - outset.y).toPx(),
                    widgetBottom = ((widget.y * strideYDp + outlineHeight.value).dp + outset.y).toPx(),
                    handleReach = (V2Spacing.touchTarget / 2).toPx(),
                    pillHeight = pill.height.toFloat(),
                    gap = HomeMetrics.labelGap.toPx(),
                    areaHeight = constraints.maxHeight.toFloat(),
                )
                val start = ResizeRules.donePillStart(
                    widgetStart = (widget.x * strideXDp).dp.toPx(),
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
                .offset(
                    x = (widget.x * strideXDp).dp,
                    y = (widget.y * strideYDp).dp,
                )
                .layout { measurable, _ ->
                    val outline = measurable.measure(
                        Constraints.fixed(outlineWidth.value.dp.roundToPx(), outlineHeight.value.dp.roundToPx()),
                    )
                    layout(outline.width, outline.height) { outline.place(0, 0) }
                }
                .testTag("home_resize_outline")
                .onKeyEvent { event ->
                    val (deltaX, deltaY) = when (event.key) {
                        Key.DirectionRight if canResizeX -> 1 to 0
                        Key.DirectionLeft if canResizeX -> -1 to 0
                        Key.DirectionDown if canResizeY -> 0 to 1
                        Key.DirectionUp if canResizeY -> 0 to -1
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
                        if (canResizeX) {
                            add(CustomAccessibilityAction(wider) { step(1, 0) })
                            add(CustomAccessibilityAction(narrower) { step(-1, 0) })
                        }
                        if (canResizeY) {
                            add(CustomAccessibilityAction(taller) { step(0, 1) })
                            add(CustomAccessibilityAction(shorter) { step(0, -1) })
                        }
                    }
                },
        ) {
            // A child of its own, under the handles: as this box's border it would be drawn over them.
            Box(Modifier.matchParentSize().outset(outset).border(HomeMetrics.selectedStroke, LauncherTheme.homeInk.ink, LauncherTheme.shapes.widget))
            if (canResizeX) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Horizontal,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = V2Spacing.touchTarget / 2 + outset.x)
                        .graphicsLayer {
                            scaleX = lerp(V2Motion.startScale, 1f, presence.value)
                            scaleY = scaleX
                        },
                    onDragStart = {
                        dragTotal[0] = 0f
                        dragFrom[0] = previewSpanX
                    },
                    onDrag = { deltaX, _ ->
                        dragTotal[0] += deltaX
                        val span = ResizeRules.spanFor(
                            startSpan = dragFrom[0],
                            deltaCells = dragTotal[0] / strideXPx,
                            minSpan = minSpanX,
                            maxSpan = maxSpanX,
                            gridSpan = columns - widget.x,
                        )
                        if (span != previewSpanX) {
                            previewSpanX = span
                            haptics.performV2Haptic(V2HapticType.Tick)
                        }
                    },
                    onDragEnd = letGo,
                    onDragCancel = backToWidget,
                )
            }
            if (canResizeY) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Vertical,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = V2Spacing.touchTarget / 2 + outset.y)
                        .graphicsLayer {
                            scaleX = lerp(V2Motion.startScale, 1f, presence.value)
                            scaleY = scaleX
                        },
                    onDragStart = {
                        dragTotal[1] = 0f
                        dragFrom[1] = previewSpanY
                    },
                    onDrag = { _, deltaY ->
                        dragTotal[1] += deltaY
                        val span = ResizeRules.spanFor(
                            startSpan = dragFrom[1],
                            deltaCells = dragTotal[1] / strideYPx,
                            minSpan = minSpanY,
                            maxSpan = maxSpanY,
                            gridSpan = rows - widget.y,
                        )
                        if (span != previewSpanY) {
                            previewSpanY = span
                            haptics.performV2Haptic(V2HapticType.Tick)
                        }
                    },
                    onDragEnd = letGo,
                    onDragCancel = backToWidget,
                )
            }
        }
    }
}

/** A rounded-rectangle outline with [shape]'s top-start corner, which the row shapes use all round. */
private class ShapeOutline(private val shape: CornerBasedShape, private val density: Density) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        val radius = shape.topStart.toPx(Size(view.width.toFloat(), view.height.toFloat()), density)
        outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}
