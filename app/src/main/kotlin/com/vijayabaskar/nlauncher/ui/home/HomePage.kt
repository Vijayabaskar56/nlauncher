package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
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
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.GridPlacement
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.rect
import com.vijayabaskar.nlauncher.homegrid.tileKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalWidgetLanding
import com.vijayabaskar.nlauncher.ui.home.builtin.widgetLanding
import kotlin.math.roundToInt

private const val MediaCardKey = "media-card"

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
 * and span: app and folder tiles, widgets at their stored spans and, on page 0, the media card
 * across its own row. The placement rects are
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
    /** The widget or folder in the resize frame. */
    resizeKey: HomeItemKey?,
    onWidgetMenuRequested: (Int) -> Unit,
    onCycleWidgetFace: (Int) -> Unit = {},
    clockTapWaitsForDoubleTap: Boolean = false,
    onResize: (key: HomeItemKey, spanX: Int, spanY: Int) -> Boolean,
    modifier: Modifier = Modifier,
    resizing: Boolean = resizeKey != null,
    onResizeDone: () -> Unit = {},
    onResizeHidden: () -> Unit = {},
    onResizePreview: (key: HomeItemKey, spanX: Int, spanY: Int) -> Unit = { _, _, _ -> },
    editing: Boolean = false,
    editFraction: () -> Float = { 0f },
    selectedKey: HomeItemKey? = null,
    onSelectTile: (HomeItemKey) -> Unit = {},
    onRemoveTile: (HomeItemKey) -> Unit = {},
    dragState: HomeDragState? = null,
    reflow: HomeReflowState? = null,
    onTileBounds: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    onOpenFrom: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    itemMotions: HomeItemMotions? = null,
    folderMotion: FolderMotion? = null,
    widgetLabel: (appWidgetId: Int) -> String = { "" },
    isShowing: () -> Boolean = { true },
) {
    val columns = home.layout.columns
    val rows = home.layout.rows
    val showLabels = home.layout.showLabels
    val pitchX = (metrics.cellWidth + metrics.gap).dp
    val pitchY = (metrics.cellHeight + metrics.gap).dp
    val animationsDisabled = rememberAnimationsDisabled()
    val pinnedShortcuts = LocalHomeShortcuts.current.byId
    val pageTiles = remember(home.tiles, page) {
        home.tiles.orEmpty()
            .filter { tile -> tile.page == page }
            .sortedWith(compareBy<HomeTile>({ tile -> tile.y }, { tile -> tile.x }, { tile -> tile.appId ?: tile.folder?.id ?: "" }))
    }
    val pageWidgets = remember(home.widgets, page) {
        home.widgets
            .filter { widget -> widget.page == page && widget.x >= 0 && widget.y >= 0 }
            .sortedWith(compareBy<PlacedWidget>({ widget -> widget.y }, { widget -> widget.x }, { widget -> widget.appWidgetId }))
    }

    val entries = buildList {
        val mediaRow = HomeGrid.reservedRow(home)
        if (page == 0 && mediaRow != null) {
            add(
                HomePageItem(
                    key = MediaCardKey,
                    rect = CellRect(x = 0, y = mediaRow, spanX = columns, spanY = 1),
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
                    rect = tile.rect,
                ) {
                    HomeTileCell(
                        view = view,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount,
                        iconSize = metrics.iconSizeOf(tile).dp,
                        dockIconSize = metrics.iconSize.dp,
                        showLabels = showLabels,
                        onLaunch = onLaunch,
                        onOpenFolder = onOpenFolder,
                        gestureHandlers = tileGestureHandlers,
                        editing = editing,
                        selected = selectedKey == view.key,
                        onSelect = { onSelectTile(view.key) },
                        onRemove = { onRemoveTile(view.key) },
                        onBounds = { rect -> onTileBounds(view.key, rect) },
                        onOpenFrom = { rect -> onOpenFrom(view.key, rect) },
                        onLaunchMemberFrom = { app, rect ->
                            if (rect != null) onOpenFrom(HomeItemKey.App(app.id), rect)
                            onLaunch(app)
                        },
                        dragState = dragState,
                        folderMotion = folderMotion,
                        modifier = Modifier
                            .itemMotion(itemMotions, view.key)
                            .reflow(reflow, view.key, GridPlacement(page, tile.rect), pitchX, pitchY),
                    )
                },
            )
        }

        for (widget in pageWidgets) {
            add(
                HomePageItem(
                    key = homeWidgetKey(widget.appWidgetId),
                    rect = CellRect(x = widget.x, y = widget.y, spanX = widget.spanX, spanY = widget.spanY),
                ) {
                    val widgetKey = HomeItemKey.Widget(widget.appWidgetId)
                    val heldWidget by remember(dragState, widgetKey) { computedStateOf { dragState?.replica?.key == widgetKey } }
                    val coordinates = remember { ItemCoordinates() }
                    val widgetLanding = LocalWidgetLanding.current
                    // The long press answers before the drag does: a widget's drag waits for the first
                    // movement, and until then the widget itself rises. The replica takes over its size.
                    var pressed by remember { mutableStateOf(false) }
                    val lift = rememberV2LiftState()
                    LaunchedEffect(pressed, animationsDisabled) { lift.animateLifted(pressed, animationsDisabled) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // The place it rests in: its menu must not sit off a widget that has risen.
                            .onGloballyPositioned { layout -> onTileBounds(widgetKey, layout.boundsInWindow()) }
                            .itemMotion(itemMotions, widgetKey)
                            .reflow(
                                reflow,
                                widgetKey,
                                GridPlacement(page, CellRect(widget.x, widget.y, widget.spanX, widget.spanY)),
                                pitchX,
                                pitchY,
                            )
                            .widgetLanding(widgetLanding, widget.appWidgetId),
                    ) {
                        if (heldWidget && dragState?.isDragging == true) {
                            OriginPlaceholder(shape = LauncherTheme.shapes.widget, modifier = Modifier.matchParentSize())
                        }
                        WidgetCell(
                            widget = widget,
                            metrics = metrics,
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = if (heldWidget) 0f else 1f
                                    val scale = lift.scaleIn(this)
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .onGloballyPositioned { layout -> coordinates.value = layout },
                            onDragStart = { label, position ->
                                val place = coordinates.value?.itemPlace()
                                place != null && widgetGestureHandlers.onDragStart(
                                    DragReplica(
                                        key = widgetKey,
                                        label = label,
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
                            onSelect = if (editing) ({ onSelectTile(widgetKey) }) else null,
                            canStartDrag = widgetGestureHandlers.canStartDrag,
                            clock = { face, fitToPlate, tap ->
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    HomeClock(
                                        face = face,
                                        showNextAlarm = home.showNextAlarm,
                                        showBattery = home.showBattery,
                                        isShowing = isShowing,
                                        rowHeight = maxHeight,
                                        editFraction = editFraction,
                                        fitToPlate = fitToPlate,
                                        tap = tap,
                                    )
                                }
                            },
                            clockDefault = home.clockFace,
                            onCycleFace = { onCycleWidgetFace(widget.appWidgetId) },
                            clockTapWaitsForDoubleTap = clockTapWaitsForDoubleTap,
                            onHeld = { held ->
                                pressed = held
                                widgetGestureHandlers.onHeld(held)
                            },
                        )
                        EditChromeVisibility(
                            visible = editing && selectedKey == widgetKey && !heldWidget,
                            animationsDisabled = animationsDisabled,
                            modifier = Modifier.matchParentSize().outset(widget.frameOutset),
                        ) {
                            V2SelectedTileFrame(Modifier.matchParentSize())
                        }
                        EditChromeVisibility(
                            visible = editing && selectedKey != widgetKey && !heldWidget,
                            animationsDisabled = animationsDisabled,
                            modifier = Modifier.matchParentSize().outset(widget.frameOutset),
                        ) {
                            EditWidgetFrame(Modifier.matchParentSize())
                        }
                        val badgeShift = widget.removeBadgeShift()
                        val badge = widgetRemoveBadge(
                            width = metrics.widgetWidth(widget.spanX).dp,
                            height = metrics.widgetHeight(widget.spanY).dp,
                        )
                        EditChromeVisibility(
                            visible = editing && !heldWidget,
                            animationsDisabled = animationsDisabled,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = badge.offset + badgeShift.x, y = badge.offset + badgeShift.y),
                        ) {
                            V2RemoveBadge(
                                itemLabel = remember(widget.appWidgetId) { widgetLabel(widget.appWidgetId) },
                                onClick = { onRemoveTile(widgetKey) },
                                hitSize = badge.hitSize,
                            )
                        }
                    }
                },
            )
        }

        val resizingWidget = pageWidgets.firstOrNull { widget -> HomeItemKey.Widget(widget.appWidgetId) == resizeKey }
        val resizingFolder = pageTiles.firstOrNull { tile -> tile.folder != null && tileKey(tile) == resizeKey }
        val keyInFrame = resizeKey
        if (keyInFrame != null && (resizingWidget != null || resizingFolder != null)) {
            add(
                HomePageItem(
                    key = "resize:$keyInFrame",
                    rect = CellRect(x = 0, y = 0, spanX = columns, spanY = rows),
                ) {
                    val item = resizingWidget?.let { widget -> resizableWidget(widget, metrics, columns, rows) }
                        ?: resizingFolder?.let { tile -> resizableFolder(home, tile) }
                        ?: return@HomePageItem
                    ItemResizeOverlay(
                        item = item,
                        metrics = metrics,
                        onResize = { spanX, spanY -> onResize(keyInFrame, spanX, spanY) },
                        onPreview = { spanX, spanY -> onResizePreview(keyInFrame, spanX, spanY) },
                        onDone = onResizeDone,
                        visible = resizing,
                        onHidden = onResizeHidden,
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
            if (entries[index].key == MediaCardKey) {
                // The card keeps its own height, which may pass one cell row's.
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

