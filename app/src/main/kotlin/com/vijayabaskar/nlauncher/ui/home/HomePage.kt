package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import kotlin.math.roundToInt

/** Callbacks the widget cells use to join the shared home drag. */
internal class HomeWidgetGestureHandlers(
    /** The replica comes without a picture of the widget, which only the widget host can take. */
    val onDragStart: (DragReplica, windowPosition: Offset) -> Boolean,
    val onDragMove: (Offset) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val canStartDrag: () -> Boolean = { true },
    val onHeld: (Boolean) -> Unit = {},
)

/**
 * One page of the home grid: a single custom [Layout] that places its children by cell `(x, y)`
 * and span. Page 0's header rows hold the clock and the media card, placed across the grid width;
 * the rest are app and folder tiles and widgets at their stored spans. The placement rects are
 * read only in the measure/place block, never to size or draw a child itself.
 */
@Composable
internal fun HomePage(
    page: Int,
    home: HomeSettings,
    metrics: HomeCellMetrics,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    onLaunch: (InstalledApp) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    tileGestureHandlers: HomeTileGestureHandlers,
    widgetGestureHandlers: HomeWidgetGestureHandlers,
    resizeWidgetId: Int?,
    onWidgetMenuRequested: (Int) -> Unit,
    onResizeCommit: (Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    editFraction: () -> Float = { 0f },
    selectedKey: HomeItemKey? = null,
    onSelectTile: (HomeItemKey) -> Unit = {},
    onRemoveTile: (HomeItemKey) -> Unit = {},
    dragState: HomeDragState? = null,
    onTileBounds: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    removalProgress: (HomeItemKey) -> Float = { 0f },
) {
    val columns = home.layout.columns
    val rows = home.layout.rows
    val showLabels = home.layout.showLabels
    val iconSize = metrics.iconSize.dp
    val animationsDisabled = rememberAnimationsDisabled()
    val pinnedShortcuts = LocalHomeShortcuts.current.byId

    val entries = buildList {
        if (page == 0) {
            var headerRow = 0
            if (home.showClock) {
                val row = headerRow++
                add(
                    HomePageItem(
                        key = "header:clock",
                        rect = CellRect(x = 0, y = row, spanX = columns, spanY = 1),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HomeClock(
                                face = home.clockFace,
                                showNextAlarm = home.showNextAlarm,
                                rowHeight = metrics.cellHeight.dp,
                                editFraction = editFraction,
                            )
                        }
                    },
                )
            }
            if (home.showMedia) {
                val row = headerRow++
                add(
                    HomePageItem(
                        key = "header:media",
                        rect = CellRect(x = 0, y = row, spanX = columns, spanY = 1),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            NowPlayingCard()
                        }
                    },
                )
            }
        }

        val pageTiles = home.tiles.orEmpty()
            .filter { tile -> tile.page == page }
            .sortedWith(compareBy<HomeTile>({ tile -> tile.y }, { tile -> tile.x }, { tile -> tile.appId ?: tile.folder?.id ?: "" }))
        for (tile in pageTiles) {
            if (tile.x !in 0 until columns || tile.y !in 0 until rows) continue
            val view = homeTileView(tile, apps, hiddenApps, pinnedShortcuts) ?: continue
            val key = when (view) {
                is HomeTileView.App -> "tile:app:${view.tile.appId}"
                is HomeTileView.Folder -> "tile:folder:${view.folder.id}"
            }
            add(
                HomePageItem(
                    key = key,
                    rect = CellRect(x = tile.x, y = tile.y),
                ) {
                    MakeRoomForDrag(
                        dragState = dragState,
                        tileKey = view.key,
                        page = page,
                        tileX = tile.x,
                        tileY = tile.y,
                        cellPitchX = (metrics.cellWidth + metrics.gap).dp,
                        cellPitchY = (metrics.cellHeight + metrics.gap).dp,
                    ) {
                        HomeTileCell(
                            view = view,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount,
                            iconSize = iconSize,
                            showLabels = showLabels,
                            onLaunch = onLaunch,
                            onOpenFolder = onOpenFolder,
                            gestureHandlers = tileGestureHandlers,
                            editing = editing,
                            selected = selectedKey == view.key,
                            onSelect = { onSelectTile(view.key) },
                            onRemove = { onRemoveTile(view.key) },
                            onBounds = { rect -> onTileBounds(view.key, rect) },
                            dragState = dragState,
                            modifier = Modifier.removalLayer { removalProgress(view.key) },
                        )
                    }
                },
            )
        }

        val pageWidgets = home.widgets
            .filter { widget -> widget.page == page && widget.x >= 0 && widget.y >= 0 }
            .sortedWith(compareBy<PlacedWidget>({ widget -> widget.y }, { widget -> widget.x }, { widget -> widget.appWidgetId }))
        for (widget in pageWidgets) {
            add(
                HomePageItem(
                    key = homeWidgetKey(widget.appWidgetId),
                    rect = CellRect(x = widget.x, y = widget.y, spanX = widget.spanX, spanY = widget.spanY),
                ) {
                    val widgetKey = HomeItemKey.Widget(widget.appWidgetId)
                    val heldWidget = dragState != null && dragState.replica?.key == widgetKey
                    val hiddenForDrag = heldWidget && (dragState.isDragging || dragState.settling)
                    val coordinates = remember { ItemCoordinates() }
                    // The long press answers before the drag does: a widget's drag waits for the first
                    // movement, and until then the widget itself rises. The replica takes over its size.
                    var pressed by remember { mutableStateOf(false) }
                    val lift = rememberV2LiftState()
                    LaunchedEffect(pressed, animationsDisabled) { lift.animateLifted(pressed, animationsDisabled) }
                    Box(modifier = Modifier.fillMaxSize().removalLayer { removalProgress(widgetKey) }) {
                        if (heldWidget && dragState.isDragging) {
                            OriginPlaceholder(shape = LauncherTheme.shapes.widget, modifier = Modifier.matchParentSize())
                        }
                        WidgetCell(
                            widget = widget,
                            metrics = metrics,
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = if (hiddenForDrag) 0f else 1f
                                    scaleX = lift.scale
                                    scaleY = lift.scale
                                }
                                .onGloballyPositioned { layout ->
                                    coordinates.value = layout
                                    onTileBounds(widgetKey, layout.boundsInWindow())
                                },
                            onDragStart = { label, position ->
                                val place = coordinates.value?.itemPlace()
                                place != null && widgetGestureHandlers.onDragStart(
                                    DragReplica(
                                        key = widgetKey,
                                        label = label,
                                        bitmap = null,
                                        place = place,
                                        spanX = widget.spanX,
                                        spanY = widget.spanY,
                                    ),
                                    position,
                                )
                            },
                            onDragMove = widgetGestureHandlers.onDragMove,
                            onDragEnd = widgetGestureHandlers.onDragEnd,
                            onDragCancel = widgetGestureHandlers.onDragCancel,
                            onMenuRequested = { onWidgetMenuRequested(widget.appWidgetId) },
                            canStartDrag = widgetGestureHandlers.canStartDrag,
                            onHeld = { held ->
                                pressed = held
                                widgetGestureHandlers.onHeld(held)
                            },
                        )
                        val enter = if (animationsDisabled) {
                            EnterTransition.None
                        } else {
                            fadeIn(tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing)) +
                                scaleIn(
                                    initialScale = 0.8f,
                                    animationSpec = tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing),
                                )
                        }
                        val exit = if (animationsDisabled) {
                            ExitTransition.None
                        } else {
                            fadeOut(tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
                        }
                        AnimatedVisibility(
                            visible = editing && selectedKey == widgetKey,
                            enter = enter,
                            exit = exit,
                            modifier = Modifier.matchParentSize(),
                        ) {
                            V2SelectedTileFrame(Modifier.matchParentSize())
                        }
                        AnimatedVisibility(
                            visible = editing && selectedKey != widgetKey,
                            enter = enter,
                            exit = exit,
                            modifier = Modifier.matchParentSize(),
                        ) {
                            EditWidgetFrame(Modifier.matchParentSize())
                        }
                        val badge = widgetRemoveBadge(
                            width = metrics.widgetWidth(widget.spanX).dp,
                            height = metrics.widgetHeight(widget.spanY).dp,
                        )
                        AnimatedVisibility(
                            visible = editing,
                            enter = enter,
                            exit = exit,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = badge.offset, y = badge.offset),
                        ) {
                            V2RemoveBadge(onClick = { onRemoveTile(widgetKey) }, hitSize = badge.hitSize)
                        }
                    }
                },
            )
        }

        val resizingWidget = resizeWidgetId?.let { id -> pageWidgets.firstOrNull { widget -> widget.appWidgetId == id } }
        if (resizingWidget != null) {
            add(
                HomePageItem(
                    key = "resize:${resizingWidget.appWidgetId}",
                    rect = CellRect(x = 0, y = 0, spanX = columns, spanY = rows),
                ) {
                    WidgetResizeOverlay(
                        widget = resizingWidget,
                        metrics = metrics,
                        columns = columns,
                        rows = rows,
                        onCommit = { spanX, spanY -> onResizeCommit(resizingWidget.appWidgetId, spanX, spanY) },
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        }
    }

    val placements = entries.map { item -> item.rect }
    Layout(
        content = {
            for (item in entries) {
                key(item.key) { item.content() }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val padHPx = HomeMetrics.padH.toPx()
        val cellWidthPx = metrics.cellWidth.dp.toPx()
        val cellHeightPx = metrics.cellHeight.dp.toPx()
        val gapPx = metrics.gap.dp.toPx()
        val placeables = measurables.mapIndexed { index, measurable ->
            val rect = placements[index]
            val itemWidth = metrics.widgetWidth(rect.spanX).dp.toPx().roundToInt()
            val childWidth = itemWidth.coerceAtMost(constraints.maxWidth)
            if (entries[index].key.startsWith("header:")) {
                // The clock with its date line is taller than one cell row; header rows keep
                // their content's own height so the lowest dots are not clipped.
                measurable.measure(Constraints(minWidth = childWidth, maxWidth = childWidth))
            } else {
                val itemHeight = metrics.widgetHeight(rect.spanY).dp.toPx().roundToInt()
                // The pager passes a fixed-size page, so constrainWidth would clamp up to the page's
                // minimum size and every tile would fill the page; clamp only against the maximum.
                val childHeight = itemHeight.coerceAtMost(constraints.maxHeight)
                measurable.measure(Constraints.fixed(width = childWidth, height = childHeight))
            }
        }
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val rect = placements[index]
                val x = padHPx + rect.x * (cellWidthPx + gapPx)
                val y = rect.y * (cellHeightPx + gapPx)
                placeable.placeRelative(x.roundToInt(), y.roundToInt())
            }
        }
    }
}

/**
 * Sprang offset for a tile that makes room when the drag hovers its cell: it slides over to the
 * dragged item's source cell and springs back when the drag leaves. The offset target is read in
 * composition only when the hovered target changes; the animation itself is read in layout.
 */
@Composable
private fun MakeRoomForDrag(
    dragState: HomeDragState?,
    tileKey: HomeItemKey,
    page: Int,
    tileX: Int,
    tileY: Int,
    cellPitchX: androidx.compose.ui.unit.Dp,
    cellPitchY: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val target = if (
        dragState != null &&
        dragState.displacedKey == tileKey &&
        dragState.sourcePage == page &&
        dragState.sourceCell != null
    ) {
        val source = dragState.sourceCell!!
        with(density) {
            Offset(
                ((source.x - tileX) * cellPitchX.toPx()),
                ((source.y - tileY) * cellPitchY.toPx()),
            )
        }
    } else {
        Offset.Zero
    }
    val anim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val disabled = rememberAnimationsDisabled()
    LaunchedEffect(target, disabled) {
        if (disabled) {
            anim.snapTo(target)
        } else {
            anim.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = V2Motion.dragSettleDamping, stiffness = Spring.StiffnessMedium),
            )
        }
    }
    Box(
        modifier = Modifier.offset {
            val value = anim.value
            IntOffset(value.x.roundToInt(), value.y.roundToInt())
        },
    ) {
        content()
    }
}
