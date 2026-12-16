package com.vijayabaskar.nlauncher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.SeparatorThickness
import com.vijayabaskar.nlauncher.ui.selectionIndication
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetSizeDp
import kotlin.math.roundToInt

/** The key of a widget's item on Home. */
fun homeWidgetKey(appWidgetId: Int): String = "home:widget:$appWidgetId"

/**
 * One placed widget at its span size on the grid. At runtime the span rect wraps the host's
 * [android.appwidget.AppWidgetHostView] in a [WidgetFrameLayout] that turns a long press into a
 * move or a resize request; a preview with no widget host draws a plate at the same span instead.
 */
@Composable
internal fun WidgetCell(
    widget: PlacedWidget,
    metrics: HomeCellMetrics,
    onDragStart: (label: String, windowPosition: Offset) -> Boolean,
    onDragMove: (windowPosition: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onResizeRequested: () -> Unit,
    modifier: Modifier = Modifier,
    canStartDrag: () -> Boolean = { true },
) {
    val host = LocalWidgetHost.current
    val placeholderLabel = stringResource(R.string.home_widget_placeholder)
    if (host == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(LauncherTheme.shapes.row)
                .background(LauncherTheme.colors.backgroundSecondary),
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
        return
    }
    val density = LocalDensity.current
    val shape = LauncherTheme.shapes.row
    val appWidgetId = widget.appWidgetId
    val label = remember(host, appWidgetId, placeholderLabel) {
        host.labelFor(appWidgetId) ?: placeholderLabel
    }
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentOnResizeRequested by rememberUpdatedState(onResizeRequested)
    val currentCanStartDrag by rememberUpdatedState(canStartDrag)
    val pinnableContainer = LocalPinnableContainer.current
    val pinned = remember { PinnedDragHandle() }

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
            frame.outlineProvider = ShapeOutline(shape, density)
            frame.clipToOutline = true
            frame.listener = WidgetTouchListener(
                onDragStart = { x, y ->
                    val handle = pinnableContainer?.pin()
                    val owned = currentOnDragStart(label, Offset(x, y))
                    if (owned) pinned.replace(handle) else handle?.release()
                    owned
                },
                onDragMove = { x, y -> currentOnDragMove(Offset(x, y)) },
                onDragEnd = {
                    try {
                        currentOnDragEnd()
                    } finally {
                        pinned.release()
                    }
                },
                onDragCancel = {
                    try {
                        currentOnDragCancel()
                    } finally {
                        pinned.release()
                    }
                },
                onResizeRequested = { currentOnResizeRequested() },
                canStartDrag = { currentCanStartDrag() },
            )
        },
    )
}

/** Holds the pinned source page of a widget drag across Android view callbacks. */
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

/** The events [WidgetFrameLayout] reports once its own long-press timer has fired. */
private class WidgetTouchListener(
    val onDragStart: (Float, Float) -> Boolean,
    val onDragMove: (Float, Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val onResizeRequested: () -> Unit,
    val canStartDrag: () -> Boolean,
)

/**
 * Wraps an [android.appwidget.AppWidgetHostView] so a long press can start a home drag without
 * stealing the widget's own touches first: DOWN is left for the widget's children, a runnable at
 * the platform long-press timeout arms the press, and a move past touch slop or a lift cancels
 * it. When no child handles the touch this view keeps the stream in [onTouchEvent], so a static
 * widget still gets its long press and its UP. Once armed, the first move is intercepted and
 * reported as the drag start only if the gesture owns the shared drag; lifting with no move asks
 * for the resize frame. A widget that handles its own touches keeps them until that point.
 */
private class WidgetFrameLayout(context: Context) : FrameLayout(context) {
    var listener: WidgetTouchListener? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val windowLocation = IntArray(2)
    private var downX = 0f
    private var downY = 0f
    private var waitingForLongPress = false
    private var longPressed = false
    private var dragging = false
    private var ownsDrag = false

    private val longPressRunnable = Runnable {
        if (!waitingForLongPress) return@Runnable
        if (listener?.canStartDrag?.invoke() == false) {
            cancelPress()
            return@Runnable
        }
        longPressed = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                waitingForLongPress = true
                longPressed = false
                dragging = false
                ownsDrag = false
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, longPressTimeout)
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!longPressed) {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (dx * dx + dy * dy > touchSlop * touchSlop) cancelPress()
                    return false
                }
                if (!dragging) {
                    getLocationInWindow(windowLocation)
                    val owned = listener?.onDragStart(ev.x + windowLocation[0], ev.y + windowLocation[1]) == true
                    if (!owned) {
                        reset()
                        return false
                    }
                    dragging = true
                    ownsDrag = true
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                waitingForLongPress = false
                if (longPressed && !dragging) {
                    // Handled here: after intercepting, the view group does not also receive this UP.
                    listener?.onResizeRequested()
                    reset()
                    return true
                }
                if (!dragging) reset()
                return false
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelPress()
                if (dragging && ownsDrag) listener?.onDragCancel()
                reset()
                return false
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Returning true keeps the stream here when no child consumes the DOWN, so the
                // long-press timer can be cancelled by the matching UP and static widgets drag.
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!longPressed) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (dx * dx + dy * dy > touchSlop * touchSlop) cancelPress()
                    return true
                }
                if (!dragging) {
                    getLocationInWindow(windowLocation)
                    val owned = listener?.onDragStart(event.x + windowLocation[0], event.y + windowLocation[1]) == true
                    if (!owned) {
                        reset()
                        return true
                    }
                    dragging = true
                    ownsDrag = true
                }
                if (ownsDrag) {
                    getLocationInWindow(windowLocation)
                    listener?.onDragMove(event.x + windowLocation[0], event.y + windowLocation[1])
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (dragging && ownsDrag) {
                    getLocationInWindow(windowLocation)
                    listener?.onDragEnd()
                } else if (longPressed && !dragging) {
                    listener?.onResizeRequested()
                }
                reset()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging && ownsDrag) listener?.onDragCancel()
                reset()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (dragging && ownsDrag) listener?.onDragCancel()
        reset()
    }

    private fun cancelPress() {
        removeCallbacks(longPressRunnable)
        waitingForLongPress = false
    }

    private fun reset() {
        removeCallbacks(longPressRunnable)
        waitingForLongPress = false
        longPressed = false
        dragging = false
        ownsDrag = false
    }
}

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
    val canResizeX = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
    val canResizeY = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
    val providerInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info else null
    val spanRangeX = ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeWidth ?: 0,
        maxResizePx = providerInfo?.maxResizeWidth ?: 0,
        gapDp = metrics.gap,
        strideDp = strideXDp,
        density = density.density,
        gridSpan = columns,
    )
    val spanRangeY = ResizeSpanRules.spanRange(
        minResizePx = providerInfo?.minResizeHeight ?: 0,
        maxResizePx = providerInfo?.maxResizeHeight ?: 0,
        gapDp = metrics.gap,
        strideDp = strideYDp,
        density = density.density,
        gridSpan = rows,
    )
    val minSpanX = spanRangeX.first
    val maxSpanX = spanRangeX.last
    val minSpanY = spanRangeY.first
    val maxSpanY = spanRangeY.last

    val finishResize: () -> Unit = { onCommit(previewSpanX, previewSpanY) }

    Box(modifier = modifier.fillMaxSize()) {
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
                .border(SeparatorThickness, colors.accent, LauncherTheme.shapes.row),
            contentAlignment = Alignment.TopStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(HomeMetrics.labelGap)
                    .heightIn(min = MinTouchTarget)
                    .clip(LauncherTheme.shapes.chip)
                    .background(colors.backgroundSecondary)
                    .clickable(
                        interactionSource = null,
                        indication = selectionIndication(),
                        role = Role.Button,
                        onClick = finishResize,
                    )
                    .padding(horizontal = HomeMetrics.padH),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_widget_resize_done),
                    style = LauncherTheme.typography.title,
                    color = colors.accent,
                    maxLines = 1,
                )
            }
        }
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
                ResizeHandle(
                    modifier = Modifier.align(Alignment.CenterEnd),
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
                    onDragEnd = { onCommit(previewSpanX, previewSpanY) },
                    onDragCancel = {
                        previewSpanX = widget.spanX
                        previewSpanY = widget.spanY
                    },
                )
            }
            if (canResizeY) {
                ResizeHandle(
                    modifier = Modifier.align(Alignment.BottomCenter),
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
                    onDragEnd = { onCommit(previewSpanX, previewSpanY) },
                    onDragCancel = {
                        previewSpanX = widget.spanX
                        previewSpanY = widget.spanY
                    },
                )
            }
        }
    }
}

@Composable
private fun ResizeHandle(
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    Box(
        modifier = modifier
            .size(MinTouchTarget)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragCancel() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(HomeMetrics.gap)
                .clip(LauncherTheme.shapes.chip)
                .background(colors.accent),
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
