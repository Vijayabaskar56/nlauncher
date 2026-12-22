package com.vijayabaskar.nlauncher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.selectionIndication
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinSpanRanges
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetHost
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
    val pressGestures = Modifier.widgetPressGestures(
        WidgetPressCallbacks(
            canStart = canStartDrag,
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
                .then(pressGestures)
                // Named like a hosted widget's view, which carries its provider's label.
                .then(if (onSelect == null) Modifier.semantics { contentDescription = label } else Modifier)
                .drawWithContent {
                    drawing.record { this@drawWithContent.drawContent() }
                    drawLayer(drawing)
                },
        ) {
            BuiltinWidget(widget, Modifier.fillMaxSize())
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
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onSelect)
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
 * The resize frame a long-press release on a widget shows: an accent outline whose handles sit
 * on the provider's resizable axes. Dragging moves the outline; releasing commits the new span
 * once through [onCommit]. It fills the whole page cell area it is placed in.
 */
@Composable
internal fun WidgetResizeOverlay(
    widget: PlacedWidget,
    metrics: HomeCellMetrics,
    columns: Int,
    rows: Int,
    onCommit: (spanX: Int, spanY: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = LocalWidgetHost.current
    val info = remember(host, widget.appWidgetId) { host?.infoFor(widget.appWidgetId) }
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val strideXDp = metrics.cellWidth + metrics.gap
    val strideYDp = metrics.cellHeight + metrics.gap
    val strideXPx = with(density) { strideXDp.dp.toPx() }
    val strideYPx = with(density) { strideYDp.dp.toPx() }
    var previewSpanX by remember(widget.appWidgetId) { mutableIntStateOf(widget.spanX) }
    var previewSpanY by remember(widget.appWidgetId) { mutableIntStateOf(widget.spanY) }
    val dragTotal = remember(widget.appWidgetId) { floatArrayOf(0f, 0f) }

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
    val scope = rememberCoroutineScope()
    val presence = remember(widget.appWidgetId) { Animatable(if (animationsDisabled) 1f else 0f) }
    LaunchedEffect(widget.appWidgetId, animationsDisabled) {
        if (animationsDisabled) {
            presence.snapTo(1f)
        } else {
            presence.animateTo(1f, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    val closing = remember(widget.appWidgetId) { booleanArrayOf(false) }
    val finishResize: () -> Unit = {
        if (!closing[0]) {
            closing[0] = true
            val spanX = previewSpanX
            val spanY = previewSpanY
            if (animationsDisabled) {
                onCommit(spanX, spanY)
            } else {
                scope.launch {
                    presence.animateTo(0f, tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
                    onCommit(spanX, spanY)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = presence.value },
    ) {
        // Taps and long presses outside the Done button end the resize frame and commit the
        // outline's span; a long press there must not reach the page's Home menu gesture.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    interactionSource = null,
                    indication = null,
                    onLongClick = finishResize,
                    onClick = finishResize,
                ),
        )
        Box(
            modifier = Modifier
                .offset(
                    x = (widget.x * strideXDp).dp,
                    y = (widget.y * strideYDp).dp,
                )
                .size(
                    width = metrics.widgetWidth(previewSpanX).dp,
                    height = metrics.widgetHeight(previewSpanY).dp,
                )
                .border(HomeMetrics.selectedStroke, LauncherTheme.homeInk.ink, LauncherTheme.shapes.widget),
        )
        ResizeDonePill(
            onClick = finishResize,
            modifier = Modifier.layout { measurable, constraints ->
                val pill = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val top = ResizeRules.donePillTop(
                    widgetTop = (widget.y * strideYDp).dp.toPx(),
                    widgetBottom = (widget.y * strideYDp + metrics.widgetHeight(previewSpanY)).dp.toPx(),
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
                .size(
                    width = metrics.widgetWidth(widget.spanX).dp,
                    height = metrics.widgetHeight(widget.spanY).dp,
                ),
        ) {
            if (canResizeX) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Horizontal,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = V2Spacing.touchTarget / 2)
                        .graphicsLayer {
                            val p = presence.value
                            scaleX = 0.8f + 0.2f * p
                            scaleY = 0.8f + 0.2f * p
                        },
                    onDragStart = { dragTotal[0] = 0f },
                    onDrag = { deltaX, _ ->
                        dragTotal[0] += deltaX
                        previewSpanX = ResizeRules.spanFor(
                            startSpan = widget.spanX,
                            deltaCells = dragTotal[0] / strideXPx,
                            minSpan = minSpanX,
                            maxSpan = maxSpanX,
                            gridSpan = columns,
                        )
                    },
                    onDragEnd = { finishResize() },
                    onDragCancel = {
                        previewSpanX = widget.spanX
                        previewSpanY = widget.spanY
                    },
                )
            }
            if (canResizeY) {
                V2ResizeHandle(
                    axis = ResizeHandleAxis.Vertical,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = V2Spacing.touchTarget / 2)
                        .graphicsLayer {
                            val p = presence.value
                            scaleX = 0.8f + 0.2f * p
                            scaleY = 0.8f + 0.2f * p
                        },
                    onDragStart = { dragTotal[1] = 0f },
                    onDrag = { _, deltaY ->
                        dragTotal[1] += deltaY
                        previewSpanY = ResizeRules.spanFor(
                            startSpan = widget.spanY,
                            deltaCells = dragTotal[1] / strideYPx,
                            minSpan = minSpanY,
                            maxSpan = maxSpanY,
                            gridSpan = rows,
                        )
                    },
                    onDragEnd = { finishResize() },
                    onDragCancel = {
                        previewSpanX = widget.spanX
                        previewSpanY = widget.spanY
                    },
                )
            }
        }
    }
}

/**
 * The resize frame's Done button: an inverse pill ringed in the page colour, so one of its two
 * tones stands out on any wallpaper, light or dark.
 */
@Composable
private fun ResizeDonePill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = modifier
            .heightIn(min = MinTouchTarget)
            .clip(shape)
            .background(colors.inverse)
            .border(HomeMetrics.resizeHandleStroke, colors.bg, shape)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = HomeMetrics.padH),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.home_widget_resize_done),
            style = LauncherTheme.typography.title,
            color = colors.onInverse,
            maxLines = 1,
        )
    }
}

/** A rounded-rectangle outline with [shape]'s top-start corner, which the row shapes use all round. */
private class ShapeOutline(private val shape: CornerBasedShape, private val density: Density) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        val radius = shape.topStart.toPx(Size(view.width.toFloat(), view.height.toFloat()), density)
        outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}
