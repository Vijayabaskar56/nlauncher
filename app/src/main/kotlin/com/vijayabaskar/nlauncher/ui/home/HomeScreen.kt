package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import android.content.ComponentName
import android.os.SystemClock
import android.os.UserHandle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Spacer
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2PageDots
import com.vijayabaskar.nlauncher.ui.components.V2Scrim
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppSystemFlags
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.measureHomeMetrics
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.selectionIndication
import com.vijayabaskar.nlauncher.ui.uninstallAction
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.widgets.WidgetLog
import com.vijayabaskar.nlauncher.widgets.describeCells
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

private const val FolderDragOutPollMs = 16L
private const val EdgeDwellPollMs = 50L
private const val MaxPopupShortcuts = 3

private data class PageScrollRequest(val page: Int, val sequence: Int)

/** Plain holder for the open folder card's window bounds, read only from drag effects. */
private class FolderCardBounds {
    var value: Rect? = null
}

/** Where Home tiles get their icons: cached memory lookups, the last shown icon, and a load. */
class HomeIcons(
    val cached: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val lastShown: (InstalledApp) -> ImageBitmap?,
    val load: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
)

/**
 * The Home surface: a fixed grid on a pager over [HomeSettings.pageCount] pages, page 0's header
 * rows, the page indicator band, the dock and the always-visible Search button. The pager reads
 * the current page only for the indicator; pages are built from their page number.
 */
@Composable
fun HomeScreen(
    home: HomeSettings,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    initialPage: Int,
    resets: Int,
    resetToFirstPage: Boolean,
    openFolderId: String?,
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onPageSettled: (Int) -> Unit,
    onOpenFolder: (String?) -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    onOpenSearch: () -> Unit,
    onHomeChange: ((HomeSettings) -> HomeSettings) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    loadSystemFlags: suspend (InstalledApp) -> AppSystemFlags?,
    onAddWidget: (page: Int) -> Unit,
    onOpenSettings: (LauncherSettingsSection?) -> Unit,
    onDeleteWidget: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    onOpenWallpaper: () -> Unit = {},
    onOpenAllApps: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    shortcutsFor: (InstalledApp) -> List<AppShortcut> = { emptyList() },
    onLaunchShortcut: (AppShortcut) -> Unit = {},
    onSwipeUpFollow: ((Float) -> Unit)? = null,
    onSwipeUpRelease: ((Boolean) -> Unit)? = null,
    /** Bumped by each Home button press that found Home already showing; see [HomeGesture.HomeButton]. */
    homeButtonPresses: Int = 0,
    /** A sheet the activity draws over Home is open, such as the widget picker. */
    overlayOpen: Boolean = false,
    /** Short messages from the activity, such as "Added to Home", shown in the Undo pill's place. */
    notices: HomeNotices? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    val dragState = remember { HomeDragState() }
    val widgetHost = LocalWidgetHost.current
    val widgetPlaceholderLabel = stringResource(R.string.home_widget_placeholder)
    val resources = LocalResources.current
    val builtinSnapshots = remember { BuiltinWidgetSnapshots() }
    val pageCount = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
    var pendingPageIndex by remember { mutableStateOf<Int?>(null) }
    var pendingPageCommitted by remember { mutableStateOf(false) }
    val hasPendingPage = pendingPageIndex != null && pendingPageIndex == pageCount
    val pagerCount = pageCount + if (hasPendingPage) 1 else 0
    val currentPageCount = rememberUpdatedState(pagerCount)
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, pageCount - 1),
    ) { currentPageCount.value }
    val folderBounds = remember { FolderCardBounds() }
    val edgeBandWidthPx = with(density) { HomeMetrics.edgeFlipBandWidth.toPx() }
    val edgeRearmDistancePx = with(density) { HomeMetrics.edgeFlipRearmDistance.toPx() }
    val scrollSequence = remember { intArrayOf(0) }
    var pageScroll by remember { mutableStateOf<PageScrollRequest?>(null) }

    var menuPage by remember { mutableStateOf<Int?>(null) }
    var resizeWidgetId by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf(false) }
    var selectedKey by remember { mutableStateOf<HomeItemKey?>(null) }
    var tileMenuKey by remember { mutableStateOf<HomeItemKey?>(null) }
    var tileMenuLabel by remember { mutableStateOf("") }
    var widgetMenuId by remember { mutableStateOf<Int?>(null) }
    var widgetMenuLabel by remember { mutableStateOf("") }
    var widgetMenuVisible by remember { mutableStateOf(false) }
    var tileMenuVisible by remember { mutableStateOf(false) }
    var menuVisible by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf<Offset?>(null) }
    var renderedFolderId by remember { mutableStateOf<String?>(null) }
    val folderMotion = rememberFolderMotionState()
    // Home's one blurred layer: the folder, the Home menu and the three-dot menu each cover it
    // by how open they are, and the page column blurs by the strongest of them.
    val homeBackdrop = rememberV2BackdropState()
    val editMotion = rememberEditMotionState()
    val tileBounds = remember { HashMap<HomeItemKey, Rect>() }
    val rootOrigin = remember { mutableStateOf(Offset.Zero) }
    // Where the page dots' band starts, in this surface's pixels: the message pill sits over it.
    val indicatorTop = remember { mutableFloatStateOf(Float.NaN) }
    var editBarShown by remember { mutableStateOf(editing) }
    LaunchedEffect(editing, animationsDisabled) {
        if (editing) editBarShown = true
        editMotion.animateTo(editing, animationsDisabled)
        if (!editing) editBarShown = false
    }
    var overflowOpen by remember { mutableStateOf(false) }
    var overflowAnchor by remember { mutableStateOf<Rect?>(null) }
    val overflowActions = listOf(
        V2OverflowAction(stringResource(R.string.launcher_settings), V2Glyphs.Settings) { onOpenSettings(null) },
        V2OverflowAction(stringResource(R.string.launcher_title_all_apps), V2Glyphs.Grid, onOpenAllApps),
        V2OverflowAction(stringResource(R.string.home_edit_menu), V2Glyphs.Edit) {
            editing = true
            selectedKey = null
            tileMenuKey = null
        },
        V2OverflowAction(stringResource(R.string.home_edit_wallpaper), V2Glyphs.Gallery, onOpenWallpaper),
        V2OverflowAction(stringResource(R.string.hidden_apps_title), SettingRowGlyphs.Hidden) {
            onOpenSettings(LauncherSettingsSection.Apps)
        },
        V2OverflowAction(stringResource(R.string.launcher_tags), V2Glyphs.Tag, onOpenTags),
    )
    val dragSlop = LocalViewConfiguration.current.touchSlop
    val removals = remember { HomeRemovals() }
    var pendingUndo by remember { mutableStateOf<PendingUndo?>(null) }
    val undoSequence = remember { intArrayOf(0) }
    val latestHome by rememberUpdatedState(home)

    /** A widget's name: a built-in one's own, else what its provider calls it. */
    fun widgetLabel(appWidgetId: Int): String {
        val placed = latestHome.widgets.firstOrNull { widget -> widget.appWidgetId == appWidgetId }
        if (placed != null && placed.isBuiltin) return resources.getString(builtinWidgetLabel(placed.builtinKind))
        return widgetHost?.labelFor(appWidgetId) ?: widgetPlaceholderLabel
    }
    val currentOnHomeChange by rememberUpdatedState(onHomeChange)
    val currentOnDeleteWidget by rememberUpdatedState(onDeleteWidget)
    val folderDefaultLabel = stringResource(R.string.home_folder_default)
    LaunchedEffect(pendingUndo?.sequence) {
        val sequence = pendingUndo?.sequence ?: return@LaunchedEffect
        delay(UndoWindowMs)
        if (pendingUndo?.sequence == sequence) {
            val widget = pendingUndo?.widget
            pendingUndo = null
            widget?.let { placed -> currentOnDeleteWidget(placed.appWidgetId) }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            pendingUndo?.widget?.let { placed -> currentOnDeleteWidget(placed.appWidgetId) }
        }
    }
    // Read from gesture callbacks, so they see the live state without restarting their detectors.
    val interaction: () -> HomeInteraction = {
        HomeInteraction(itemHeld = dragState.isHeld, editing = editing, resizing = resizeWidgetId != null)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                resizeWidgetId = null
                widgetMenuVisible = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var folderCloseInstantly by remember { mutableStateOf(false) }
    var folderHiddenForDrag by remember { mutableStateOf(false) }
    val shownFolderId = openFolderId ?: dragState.folderDragId
    val resetSeen = remember { intArrayOf(resets) }
    val resetArrived = resetSeen[0] != resets
    if (resetArrived) resetSeen[0] = resets
    val resetsState = rememberUpdatedState(resets)
    val followState = rememberUpdatedState(onSwipeUpFollow)
    val releaseState = rememberUpdatedState(onSwipeUpRelease)
    var swipeStartReset by remember { mutableIntStateOf(-1) }
    val gestureFollow: ((Float) -> Unit)? = if (onSwipeUpFollow != null) {
        { progress ->
            if (swipeStartReset < 0) swipeStartReset = resetsState.value
            followState.value?.invoke(progress)
        }
    } else {
        null
    }
    val gestureRelease: ((Boolean) -> Unit)? = if (onSwipeUpRelease != null) {
        { commit ->
            val start = swipeStartReset
            swipeStartReset = -1
            val stale = start >= 0 && start != resetsState.value
            releaseState.value?.invoke(if (stale) false else commit)
        }
    } else {
        null
    }
    val closeFolderInstantly = folderCloseInstantly || (resetArrived && openFolderId == null)
    val resetHandled = remember { booleanArrayOf(false) }
    val currentResetToFirstPage by rememberUpdatedState(resetToFirstPage)
    val currentOnPageSettled by rememberUpdatedState(onPageSettled)
    val currentOpenFolderId = rememberUpdatedState(openFolderId)

    fun requestPageScroll(page: Int) {
        scrollSequence[0]++
        pageScroll = PageScrollRequest(page = page.coerceAtLeast(0), sequence = scrollSequence[0])
    }

    fun cancelDrag(scrollBack: Boolean = true) {
        val pending = pendingPageIndex
        val hadPendingPage = pending != null && pending == pageCount && !pendingPageCommitted
        val wasDragging = dragState.isDragging
        val source = dragState.sourceCell
        val layout = dragState.dropLayout
        val sourceCenter = if (
            source != null && layout.page == dragState.sourcePage &&
            layout.cellWidth > 0f && layout.cellHeight > 0f
        ) {
            Offset(
                layout.pageLeft + source.x * (layout.cellWidth + layout.gap) + layout.cellWidth / 2f,
                layout.pageTop + source.y * (layout.cellHeight + layout.gap) + layout.cellHeight / 2f,
            )
        } else {
            null
        }
        dragState.cancel()
        if (wasDragging) {
            val settleTarget = sourceCenter ?: folderBounds.value?.center
            if (settleTarget != null) {
                dragState.beginSettle(settleTarget, scope, animationsDisabled)
            } else {
                dragState.reset()
            }
        }
        if (!hadPendingPage) return
        pendingPageIndex = null
        pendingPageCommitted = false
        if (scrollBack) requestPageScroll(pending - 1)
    }

    LaunchedEffect(pageScroll) {
        val request = pageScroll ?: return@LaunchedEffect
        val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
        pagerState.animateScrollToPage(request.page.coerceIn(0, lastPage))
        dragState.edgeFlipEnded()
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page -> currentOnPageSettled(page) }
    }

    LaunchedEffect(pageCount) {
        if (pagerState.currentPage > pageCount - 1) pagerState.scrollToPage(pageCount - 1)
    }

    LaunchedEffect(pageCount, pendingPageIndex) {
        val pending = pendingPageIndex
        if (pending != null && pageCount > pending) {
            pendingPageIndex = null
            pendingPageCommitted = false
        }
    }

    LaunchedEffect(openFolderId) {
        if (openFolderId != null) {
            folderCloseInstantly = false
            folderHiddenForDrag = false
        }
    }

    LaunchedEffect(openFolderId, animationsDisabled) {
        if (openFolderId != null) {
            if (renderedFolderId != openFolderId) {
                renderedFolderId = openFolderId
                folderMotion.snapTo(0f)
            }
            if (animationsDisabled) {
                folderMotion.snapTo(1f)
            } else {
                folderMotion.animateTo(1f, V2Motion.folderOpenMs)
            }
        } else {
            if (renderedFolderId != null) {
                if (closeFolderInstantly || animationsDisabled) {
                    folderMotion.snapTo(0f)
                    if (dragState.folderDragId == null) renderedFolderId = null
                } else if (dragState.folderDragId == null) {
                    folderMotion.animateTo(0f, V2Motion.folderCloseMs)
                    renderedFolderId = null
                }
                // A member drag-out animates the card closed in the dwell effect instead of
                // vanishing it here; renderedFolderId clears when the drag ends.
            }
        }
    }

    LaunchedEffect(dragState.folderDragId) {
        if (dragState.folderDragId == null && openFolderId == null && renderedFolderId != null) {
            folderMotion.snapTo(0f)
            renderedFolderId = null
        }
    }

    LaunchedEffect(home.tiles, apps, hiddenApps, tileMenuKey) {
        val key = tileMenuKey ?: return@LaunchedEffect
        val exists = home.tiles.orEmpty().any { tile ->
            val k = when (tile.kind) {
                TileKind.App -> tile.appId?.let { HomeItemKey.App(it) }
                TileKind.Folder -> tile.folder?.let { HomeItemKey.Folder(it.id) }
            }
            k == key && homeTileView(tile, apps, hiddenApps) != null
        }
        if (!exists) {
            tileMenuKey = null
            tileMenuVisible = false
        }
    }

    LaunchedEffect(home.widgets, widgetMenuId) {
        val id = widgetMenuId ?: return@LaunchedEffect
        if (home.widgets.none { widget -> widget.appWidgetId == id }) {
            widgetMenuId = null
            widgetMenuVisible = false
        }
    }

    LaunchedEffect(resets) {
        if (!resetHandled[0]) {
            resetHandled[0] = true
            return@LaunchedEffect
        }
        val pending = pendingPageIndex
        val hadPendingPage = pending != null && pending == pageCount && !pendingPageCommitted
        dragState.reset()
        if (hadPendingPage) {
            pendingPageIndex = null
            pendingPageCommitted = false
        }
        menuPage = null
        menuAnchor = null
        menuVisible = false
        resizeWidgetId = null
        widgetMenuId = null
        widgetMenuVisible = false
        editing = false
        selectedKey = null
        tileMenuKey = null
        tileMenuVisible = false
        overflowOpen = false
        overflowAnchor = null
        pendingUndo?.widget?.let { placed -> currentOnDeleteWidget(placed.appWidgetId) }
        pendingUndo = null
        if (currentResetToFirstPage) {
            folderCloseInstantly = true
            requestPageScroll(0)
        } else if (hadPendingPage) {
            requestPageScroll(pending - 1)
        }
    }

    val dragSequence = remember { intArrayOf(0) }

    fun startDrag(
        key: HomeItemKey,
        label: String,
        bitmap: ImageBitmap?,
        windowPosition: Offset,
        page: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        fromFolderId: String? = null,
    ): Boolean {
        val originPage = when (key) {
            is HomeItemKey.App -> home.tiles.orEmpty()
                .firstOrNull { tile -> tile.kind == TileKind.App && tile.appId == key.appId }?.page
            is HomeItemKey.Folder -> home.tiles.orEmpty()
                .firstOrNull { tile -> tile.kind == TileKind.Folder && tile.folder?.id == key.folderId }?.page
            is HomeItemKey.Widget -> null
        }
        val sourceCell = if (fromFolderId == null && originPage != HomeTile.DOCK_PAGE) {
            itemOriginCell(home, key)
        } else {
            null
        }
        dragState.setPageScale(editCardScale(editMotion.fraction))
        val fingerCell = dragState.dropLayout.fingerCellAt(windowPosition.x, windowPosition.y)
        val grabOffset = if (sourceCell != null) {
            grabCellOffset(fingerCell, sourceCell.x, sourceCell.y)
        } else {
            GridCell(0, 0)
        }
        val started = dragState.start(
            replica = DragReplica(
                key = key,
                label = label,
                bitmap = bitmap,
                spanX = spanX,
                spanY = spanY,
                fromFolderId = fromFolderId,
            ),
            windowPosition = windowPosition,
            page = page,
            fromFolderId = fromFolderId,
            grabOffset = grabOffset,
            sourceCell = sourceCell,
            slopPx = dragSlop,
        )
        if (!started) return false
        val token = ++dragSequence[0]
        if (key is HomeItemKey.App) {
            val app = apps?.get(key.appId) ?: return true
            scope.launch {
                val flags = runCatching { loadSystemFlags(app) }.getOrNull()
                val action = flags?.let { systemFlags ->
                    uninstallAction(
                        isSystemApp = systemFlags.isSystemApp,
                        isUpdatedSystemApp = systemFlags.isUpdatedSystemApp,
                    )
                }
                if (dragSequence[0] == token && dragState.isDragging && dragState.replica?.key == key) {
                    dragState.barUninstall = action
                }
            }
        }
        return true
    }

    fun tileKey(tile: HomeTile): HomeItemKey? = when (tile.kind) {
        TileKind.App -> tile.appId?.let { id -> HomeItemKey.App(id) }
        TileKind.Folder -> tile.folder?.let { folder -> HomeItemKey.Folder(folder.id) }
    }

    fun labelFor(key: HomeItemKey): String = when (key) {
        is HomeItemKey.App -> apps?.get(key.appId)?.label.orEmpty()
        is HomeItemKey.Folder -> home.tiles.orEmpty().firstNotNullOfOrNull { tile ->
            tile.folder?.takeIf { folder -> folder.id == key.folderId }?.title
        } ?: folderDefaultLabel
        is HomeItemKey.Widget -> widgetLabel(key.appWidgetId)
    }

    /** Frees the widget id a closed Undo window was holding back. */
    fun flushUndo() {
        val pending = pendingUndo ?: return
        pendingUndo = null
        pending.widget?.let { widget -> currentOnDeleteWidget(widget.appWidgetId) }
    }

    fun commitRemoval(key: HomeItemKey) {
        val before = latestHome
        val tile = before.tiles.orEmpty().firstOrNull { tile -> tileKey(tile) == key }
        val widget = (key as? HomeItemKey.Widget)?.let { widgetKey ->
            before.widgets.firstOrNull { placed -> placed.appWidgetId == widgetKey.appWidgetId }
        }
        val label = labelFor(key)
        flushUndo()
        // Reconciling must not free the id while Undo can still bring the widget back.
        widget?.let { placed -> widgetHost?.hold(placed.appWidgetId) }
        currentOnHomeChange { current -> HomeGrid.removing(current, key) }
        // A removed widget keeps its id until Undo can no longer bring it back.
        pendingUndo = PendingUndo(label = label, tile = tile, widget = widget, sequence = ++undoSequence[0])
    }

    fun undoRemoval() {
        val pending = pendingUndo ?: return
        pendingUndo = null
        if (undoOutcome(latestHome, pending) == UndoOutcome.NoRoom) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            pending.widget?.let { widget -> currentOnDeleteWidget(widget.appWidgetId) }
            return
        }
        currentOnHomeChange { current ->
            when {
                pending.tile != null -> HomeGrid.restoringTile(current, pending.tile)
                pending.widget != null -> HomeGrid.restoringWidget(current, pending.widget)
                else -> current
            }
        }
    }

    /**
     * Takes [key] off Home. From a badge or menu the item springs smaller and fades first; a drop
     * on the Remove target commits at once, since its replica already vanished into the target.
     */
    fun removeKey(key: HomeItemKey, animate: Boolean = true) {
        if (key in removals) return
        val predicted = HomeGrid.removing(home, key)
        if (predicted == home) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            return
        }
        if (!animate || animationsDisabled) {
            commitRemoval(key)
            return
        }
        scope.launch {
            try {
                removals.animateOut(key)
            } finally {
                commitRemoval(key)
            }
        }
    }

    fun performBarAction(key: HomeItemKey, action: DragBarAction) {
        when (action) {
            DragBarAction.Remove -> removeKey(key, animate = false)
            DragBarAction.AppInfo -> {
                val appKey = key as? HomeItemKey.App ?: return
                apps?.get(appKey.appId)?.let(onAppInfo)
            }
            DragBarAction.Uninstall -> {
                val appKey = key as? HomeItemKey.App ?: return
                apps?.get(appKey.appId)?.let(onUninstall)
            }
        }
    }

    fun tileKeyAt(source: HomeSettings, page: Int, x: Int, y: Int): HomeItemKey? =
        source.tiles.orEmpty()
            .firstOrNull { tile -> tile.page == page && tile.x == x && tile.y == y }
            ?.let(::tileKey)

    fun actionsForTile(tile: HomeTile, key: HomeItemKey): HomeTileActions {
        val canDock = tile.page != HomeTile.DOCK_PAGE && HomeTileMoves.firstFreeDockSlot(home, key) != null
        val canMoveToPage = tile.page == HomeTile.DOCK_PAGE && HomeTileMoves.firstFreePageSpot(home, key) != null
        // A pinned shortcut is an app tile with no app behind it: no info page, nothing to uninstall.
        val appKey = (key as? HomeItemKey.App)?.takeUnless { appTile -> isShortcutTileId(appTile.appId) }
        return HomeTileActions(
            onRemove = { removeKey(key) },
            onAppInfo = if (appKey != null) ({ performBarAction(key, DragBarAction.AppInfo) }) else null,
            onUninstall = if (appKey != null) ({ performBarAction(key, DragBarAction.Uninstall) }) else null,
            onMoveToDock = if (canDock) {
                {
                    onHomeChange { current ->
                        HomeTileMoves.firstFreeDockSlot(current, key)?.let { slot ->
                            HomeGrid.moving(current, key, HomeTile.DOCK_PAGE, slot, 0)
                        } ?: current
                    }
                }
            } else null,
            onMoveToPage = if (canMoveToPage) {
                {
                    onHomeChange { current ->
                        HomeTileMoves.firstFreePageSpot(current, key)?.let { spot ->
                            HomeGrid.moving(current, key, spot.page, spot.rect.x, spot.rect.y)
                        } ?: current
                    }
                }
            } else null,
        )
    }

    fun removeFromFolder(folderId: String, appId: String) {
        val predicted = HomeGrid.removingFromFolder(home, folderId, appId)
        if (predicted == home) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
        } else {
            onHomeChange { current -> HomeGrid.removingFromFolder(current, folderId, appId) }
        }
    }

    fun actionsForFolderMember(folderId: String, key: HomeItemKey): HomeTileActions {
        val appId = (key as? HomeItemKey.App)?.appId ?: return HomeTileActions()
        val canDock = HomeTileMoves.firstFreeDockSlot(home, key) != null
        val canMoveToPage = HomeTileMoves.firstFreePageSpot(home, key) != null
        return HomeTileActions(
            onRemove = { removeFromFolder(folderId, appId) },
            onAppInfo = { apps?.get(appId)?.let(onAppInfo) },
            onUninstall = { apps?.get(appId)?.let(onUninstall) },
            onMoveToDock = if (canDock) {
                {
                    onHomeChange { current ->
                        HomeTileMoves.firstFreeDockSlot(current, key)?.let { slot ->
                            dropFromFolder(current, folderId, appId, DropTarget.Dock(slot), targetTileKey = null)
                        } ?: current
                    }
                }
            } else null,
            onMoveToPage = if (canMoveToPage) {
                {
                    onHomeChange { current ->
                        HomeTileMoves.firstFreePageSpot(current, key)?.let { spot ->
                            dropFromFolder(
                                home = current,
                                folderId = folderId,
                                appId = appId,
                                target = DropTarget.Cell(spot.page, spot.rect.x, spot.rect.y),
                                targetTileKey = null,
                            )
                        } ?: current
                    }
                }
            } else null,
        )
    }

    fun applyFolderDrop(dropped: DragReplica, folderId: String, target: DropTarget): Boolean {
        val appId = (dropped.key as? HomeItemKey.App)?.appId ?: return false
        if (target is DropTarget.Bar) {
            when (target.action) {
                DragBarAction.Remove -> removeFromFolder(folderId, appId)
                DragBarAction.AppInfo -> apps?.get(appId)?.let(onAppInfo)
                DragBarAction.Uninstall -> apps?.get(appId)?.let(onUninstall)
            }
            return false
        }
        if (target == DropTarget.None) return false
        // The page under an open card is not a drop surface: the card must have closed after the
        // dwell outside it before a member can land on the grid or the dock.
        if (currentOpenFolderId.value != null && !folderHiddenForDrag) return false
        val targetTileKey = (target as? DropTarget.Cell)?.let { cell ->
            tileKeyAt(home, cell.page, cell.x, cell.y)
        }
        val predicted = dropFromFolder(home, folderId, appId, target, targetTileKey)
        if (predicted == home) return false
        onHomeChange { current ->
            val currentTargetTileKey = (target as? DropTarget.Cell)?.let { cell ->
                tileKeyAt(current, cell.page, cell.x, cell.y)
            }
            HomeGrid.guardedDrop(current, dropFromFolder(current, folderId, appId, target, currentTargetTileKey))
        }
        return true
    }

    fun applyDrop(dropped: DragReplica, target: DropTarget): Boolean {
        val fromFolderId = dropped.fromFolderId
        if (fromFolderId != null) return applyFolderDrop(dropped, fromFolderId, target)
        val key = dropped.key
        if (isDropOnSource(home, key, target)) return false
        return when (target) {
            DropTarget.None -> false
            is DropTarget.Bar -> {
                performBarAction(key, target.action)
                false
            }
            is DropTarget.Dock -> {
                if (key is HomeItemKey.Widget) return false
                val predicted = HomeGrid.moving(home, key, HomeTile.DOCK_PAGE, target.slot, 0)
                if (predicted == home) {
                    false
                } else {
                    onHomeChange { current ->
                        HomeGrid.guardedDrop(current, HomeGrid.moving(current, key, HomeTile.DOCK_PAGE, target.slot, 0))
                    }
                    true
                }
            }
            is DropTarget.Cell -> {
                val targetKey = tileKeyAt(home, target.page, target.x, target.y)
                val droppingOnTile = (key is HomeItemKey.App || key is HomeItemKey.Folder) && targetKey != null
                val predicted = HomeGrid.guardedDrop(
                    home,
                    if (droppingOnTile) {
                        HomeGrid.droppingOnTile(home, key, targetKey)
                    } else {
                        HomeGrid.moving(home, key, target.page, target.x, target.y)
                    },
                )
                if (predicted == home) {
                    false
                } else {
                    onHomeChange { current ->
                        val currentTargetKey = tileKeyAt(current, target.page, target.x, target.y)
                        val dropped = if (
                            (key is HomeItemKey.App || key is HomeItemKey.Folder) &&
                            currentTargetKey != null
                        ) {
                            HomeGrid.droppingOnTile(current, key, currentTargetKey)
                        } else {
                            HomeGrid.moving(current, key, target.page, target.x, target.y)
                        }
                        HomeGrid.guardedDrop(current, dropped)
                    }
                    true
                }
            }
        }
    }

    fun startPageFlip(flip: EdgeFlip) {
        val current = dragState.page
        when (flip) {
            EdgeFlip.Previous -> {
                val target = current - 1
                if (target < 0) return
                val pending = pendingPageIndex
                if (pending != null && pending == current) {
                    pendingPageIndex = null
                    pendingPageCommitted = false
                }
                dragState.setPage(target)
                requestPageScroll(target)
            }
            EdgeFlip.Next -> {
                val lastCommitted = pageCount - 1
                if (current == lastCommitted) {
                    val pending = pendingPageIndex
                    if (pending != null && pending == pageCount) return
                    if (pageCount >= HomeSettings.MAX_PAGES) return
                    pendingPageIndex = pageCount
                    pendingPageCommitted = false
                    dragState.setPage(pageCount)
                    requestPageScroll(pageCount)
                } else if (current < lastCommitted) {
                    val target = current + 1
                    dragState.setPage(target)
                    requestPageScroll(target)
                }
            }
        }
    }

    fun handleDragMove(windowPosition: Offset) {
        val before = dragState.hover
        val flip = dragState.move(
            windowPosition = windowPosition,
            pageCount = pageCount,
            hasPendingPage = hasPendingPage,
            nowMs = SystemClock.uptimeMillis(),
        )
        val after = dragState.hover
        if (after == DropTarget.Bar(DragBarAction.Remove) && before != after) {
            haptics.performV2Haptic(V2HapticType.Threshold)
        }
        if (flip != null) startPageFlip(flip)
    }

    fun targetCenter(target: DropTarget, spanX: Int, spanY: Int): Offset? {
        val layout = dragState.dropLayout
        return when (target) {
            is DropTarget.Cell -> {
                if (layout.cellWidth <= 0f || layout.cellHeight <= 0f) return null
                val width = spanX * layout.cellWidth + (spanX - 1) * layout.gap
                val height = spanY * layout.cellHeight + (spanY - 1) * layout.gap
                Offset(
                    layout.pageLeft + target.x * (layout.cellWidth + layout.gap) + width / 2f,
                    layout.pageTop + target.y * (layout.cellHeight + layout.gap) + height / 2f,
                )
            }
            is DropTarget.Dock -> {
                if (layout.dockSlotWidth <= 0f) return null
                Offset(
                    layout.dockLeft + target.slot * layout.dockCellPitch + layout.dockSlotWidth / 2f,
                    layout.dockTop + layout.dockHeight / 2f,
                )
            }
            else -> null
        }
    }

    fun sourceCenter(): Offset? {
        val source = dragState.sourceCell ?: return null
        val layout = dragState.dropLayout
        if (layout.page != dragState.sourcePage) return null
        if (layout.cellWidth <= 0f || layout.cellHeight <= 0f) return null
        return Offset(
            layout.pageLeft + source.x * (layout.cellWidth + layout.gap) + layout.cellWidth / 2f,
            layout.pageTop + source.y * (layout.cellHeight + layout.gap) + layout.cellHeight / 2f,
        )
    }

    val finishDrag: () -> Unit = {
        val pending = pendingPageIndex
        val hadPendingPage = pending != null && pending == pageCount
        val replicaAtRelease = dragState.replica
        val releasedWithoutMoving = dragState.isDragging && !dragState.moved && pending == null
        if (releasedWithoutMoving && replicaAtRelease != null && replicaAtRelease.key !is HomeItemKey.Widget) {
            dragState.cancel()
            if (!editing) {
                tileMenuKey = replicaAtRelease.key
                tileMenuLabel = replicaAtRelease.label
                tileMenuVisible = true
            }
        } else {
            dragState.finishDrop { dropped, target ->
                val landedOnPending = hadPendingPage && target is DropTarget.Cell && target.page == pending
                val committed = applyDrop(dropped, target)
                if (hadPendingPage && landedOnPending && committed) {
                    pendingPageCommitted = true
                } else if (hadPendingPage) {
                    pendingPageIndex = null
                    pendingPageCommitted = false
                    requestPageScroll(pending - 1)
                }
                when {
                    target is DropTarget.Bar && target.action == DragBarAction.Remove -> {
                        val center = dragState.removeTargetCenter ?: Offset(
                            V2Spacing.screenWidth.value / 2f,
                            with(density) {
                                (HomeMetrics.topBand + V2Spacing.touchTarget / 2).toPx()
                            },
                        )
                        dragState.beginVanish(center, scope, animationsDisabled)
                    }
                    committed -> {
                        haptics.performV2Haptic(V2HapticType.Drop)
                        targetCenter(target, dropped.spanX, dropped.spanY)?.let { center ->
                            dragState.beginSettle(center, scope, animationsDisabled)
                        }
                    }
                    dropped.fromFolderId == null -> {
                        sourceCenter()?.let { center -> dragState.beginSettle(center, scope, animationsDisabled) }
                    }
                    else -> {
                        val center = folderBounds.value?.center
                        if (center != null) {
                            dragState.beginSettle(center, scope, animationsDisabled)
                        } else {
                            dragState.reset()
                        }
                    }
                }
            }
        }
    }

    val edgePageCount by rememberUpdatedState(pageCount)
    val edgeHasPendingPage by rememberUpdatedState(hasPendingPage)
    val currentStartPageFlip by rememberUpdatedState(::startPageFlip)
    LaunchedEffect(dragState.isDragging) {
        while (dragState.isDragging) {
            delay(EdgeDwellPollMs)
            if (!dragState.isDragging) break
            val flip = dragState.pollEdgeFlip(
                pageCount = edgePageCount,
                hasPendingPage = edgeHasPendingPage,
                nowMs = SystemClock.uptimeMillis(),
            )
            if (flip != null) currentStartPageFlip(flip)
        }
    }

    LaunchedEffect(dragState.isDragging, dragState.folderDragId, openFolderId) {
        val folderId = dragState.folderDragId ?: return@LaunchedEffect
        if (!dragState.isDragging || openFolderId != folderId) return@LaunchedEffect
        var outsideSinceMs = -1L
        while (true) {
            delay(FolderDragOutPollMs)
            if (!dragState.isDragging || dragState.folderDragId != folderId) break
            val bounds = folderBounds.value
            val outside = bounds != null && !bounds.contains(dragState.position)
            if (!outside) {
                outsideSinceMs = -1L
                continue
            }
            val now = SystemClock.uptimeMillis()
            if (outsideSinceMs < 0L) outsideSinceMs = now
            if (now - outsideSinceMs >= V2Motion.folderDragOutMs.toLong()) {
                if (animationsDisabled) {
                    folderCloseInstantly = true
                    folderHiddenForDrag = true
                    onOpenFolder(null)
                } else {
                    folderCloseInstantly = false
                    folderMotion.animateTo(0f, V2Motion.folderCloseMs)
                    folderHiddenForDrag = true
                    onOpenFolder(null)
                }
                break
            }
        }
    }

    dragState.tileAt = { targetPage, x, y -> tileKeyAt(home, targetPage, x, y) }

    val pagerRoom: () -> PagerRoom = {
        PagerRoom(back = pagerState.canScrollBackward, forward = pagerState.canScrollForward)
    }
    val handleGesture: (HomeGesture, Offset?) -> Unit = { gesture, anchor ->
        if (gestureActions[gesture] == GestureAction.WidgetPicker) {
            onAddWidget(pagerState.currentPage)
        } else if (gestureActions[gesture] == GestureAction.HomeMenu) {
            menuPage = pagerState.currentPage
            menuVisible = true
            val pageOrigin = Offset(
                dragState.dropLayout.pageLeft - with(density) { HomeMetrics.padH.toPx() },
                dragState.dropLayout.pageTop,
            )
            menuAnchor = anchor?.let { point -> point + pageOrigin - rootOrigin.value }
        } else {
            onGesture(gesture, anchor)
        }
    }
    val accessibilityActions = gestureAccessibilityActions(gestureActions, handleGesture)
    // Search, Settings, a folder or a menu over Home: Back must work at the screen edges again.
    val homeCovered = !backEnabled || overlayOpen || shownFolderId != null || menuVisible || tileMenuVisible ||
        widgetMenuVisible || overflowOpen
    // The Home button runs its gesture only when Home rests on page 0 with nothing open. Read here,
    // in the composition the press arrives in, before the reset that came with it clears menus.
    val homeAtRest = !editing && !menuVisible && !tileMenuVisible && !widgetMenuVisible && !overflowOpen && !overlayOpen &&
        resizeWidgetId == null && !dragState.isHeld && pagerState.currentPage == 0 && !pagerState.isScrollInProgress
    val homeIsFree = rememberUpdatedState(homeAtRest && !homeCovered)
    // One lambda for good: a new one in its static local would recompose every page.
    val clockMotionAllowed = remember { { homeIsFree.value } }
    val atRestWhenPressed = remember(homeButtonPresses) { homeAtRest }
    val handledHomeButton = remember { intArrayOf(homeButtonPresses) }
    LaunchedEffect(homeButtonPresses) {
        if (handledHomeButton[0] == homeButtonPresses) return@LaunchedEffect
        handledHomeButton[0] = homeButtonPresses
        if (atRestWhenPressed && HomeGesture.HomeButton in gestureActions) handleGesture(HomeGesture.HomeButton, null)
    }

    // Home's own back handlers step aside while Settings is above, so Back never clears an
    // invisible Home overlay behind Settings.
    BackHandler(enabled = backEnabled && openFolderId != null) { onOpenFolder(null) }
    BackHandler(enabled = backEnabled && menuVisible) { menuVisible = false }
    BackHandler(enabled = backEnabled && resizeWidgetId != null) { resizeWidgetId = null }
    BackHandler(enabled = backEnabled && widgetMenuVisible && widgetMenuId != null) { widgetMenuVisible = false }
    BackHandler(enabled = backEnabled && dragState.isDragging) { cancelDrag() }
    BackHandler(enabled = backEnabled && editing) {
        editing = false
        selectedKey = null
    }
    BackHandler(enabled = backEnabled && tileMenuVisible && tileMenuKey != null) { tileMenuVisible = false }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .onGloballyPositioned { coordinates ->
                rootOrigin.value = coordinates.positionInWindow()
                dragState.updateSurfaceWidth(
                    widthPx = coordinates.size.width.toFloat(),
                    bandWidthPx = edgeBandWidthPx,
                    rearmDistancePx = edgeRearmDistancePx,
                )
            },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val labelLineHeightDp = typography.iconLabel.lineHeight.value * density.fontScale
            val widthDp = maxWidth.value
            val heightDp = maxHeight.value
            val layout = home.layout
            val columns = layout.columns
            val rows = layout.rows
            val metricsAndDock = remember(widthDp, heightDp, layout, labelLineHeightDp) {
                val topPadDp = HomeMetrics.topBand.value
                val pillarDp = HomeMetrics.searchButton.value
                val bottomGapDp = HomeMetrics.bottomBand.value
                val indicatorDp = HomeMetrics.indicatorBand.value
                val labelGapDp = HomeMetrics.labelGap.value
                val dockPaddingDp = HomeMetrics.dockVerticalPadding.value
                fun compute(pageAreaHeight: Float) = measureHomeMetrics(
                    pageWidth = widthDp,
                    pageAreaHeight = pageAreaHeight.coerceAtLeast(0f),
                    columns = layout.columns,
                    rows = layout.rows,
                    iconScalePercent = layout.iconScalePercent,
                    showLabels = layout.showLabels,
                    labelLineHeight = labelLineHeightDp,
                )
                var cellMetrics = compute(heightDp - topPadDp - indicatorDp - pillarDp - bottomGapDp)
                var dockHeight = cellMetrics.iconSize + labelGapDp + labelLineHeightDp + dockPaddingDp * 2f
                repeat(3) {
                    dockHeight = cellMetrics.iconSize + labelGapDp + labelLineHeightDp + dockPaddingDp * 2f
                    cellMetrics = compute(heightDp - topPadDp - indicatorDp - dockHeight - bottomGapDp - pillarDp)
                }
                cellMetrics to dockHeight
            }
            val metrics = metricsAndDock.first
            val dockHeightDp = metricsAndDock.second
            val showLabels = home.layout.showLabels
            val dockTiles = home.tiles.orEmpty()
                .filter { tile -> tile.page == HomeTile.DOCK_PAGE && tile.x in 0 until columns }
                .sortedBy { tile -> tile.x }

            val currentHome by rememberUpdatedState(home)
            val currentMetrics by rememberUpdatedState(metrics)
            fun itemRectsOn(page: Int): List<PxRect> = with(density) {
                val source = currentHome
                val cells = source.tiles.orEmpty()
                    .filter { tile -> tile.page == page }
                    .map { tile -> CellBox(tile.x, tile.y, 1, 1) } +
                    source.widgets
                        .filter { widget -> widget.page == page }
                        .map { widget -> CellBox(widget.x, widget.y, widget.spanX, widget.spanY) }
                HomeGestureArbiter.itemRects(
                    cells = cells,
                    padH = HomeMetrics.padH.toPx(),
                    cellWidth = currentMetrics.cellWidth.dp.toPx(),
                    cellHeight = currentMetrics.cellHeight.dp.toPx(),
                    gap = currentMetrics.gap.dp.toPx(),
                )
            }

            SideEffect {
                dragState.updatePageMetrics(
                    cellWidth = with(density) { metrics.cellWidth.dp.toPx() },
                    cellHeight = with(density) { metrics.cellHeight.dp.toPx() },
                    gap = with(density) { metrics.gap.dp.toPx() },
                    columns = columns,
                    rows = rows,
                    headerRows = HomeGrid.headerRows(home),
                )
            }

            AnimatedVisibility(
                visible = true,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .backdropBlur { homeBackdrop.fraction }
                        .padding(top = HomeMetrics.topBand),
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coordinates ->
                                // Unscaled bounds: the drag maps them through the edit zoom itself.
                                val position = coordinates.positionInWindow()
                                dragState.updatePageFrame(
                                    left = position.x,
                                    top = position.y,
                                    width = coordinates.size.width.toFloat(),
                                    height = coordinates.size.height.toFloat(),
                                    padH = with(density) { HomeMetrics.padH.toPx() },
                                )
                            }
                            .graphicsLayer {
                                val scale = editCardScale(editMotion.fraction)
                                scaleX = scale
                                scaleY = scale
                            }
                            .editPageCard(LauncherTheme.homeInk.ink) { editMotion.fraction },
                    ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize(),
                        // One neighbour stays composed so a swipe's destination is ready before its
                        // animation starts; a drag keeps its source page through a pin instead.
                        beyondViewportPageCount = 1,
                        userScrollEnabled = HomeGestureArbiter.pageSwipeAllowed(interaction()),
                    ) { page ->
                        val tileHandlers = HomeTileGestureHandlers(
                            onDragStart = { key, label, bitmap, position ->
                                startDrag(key, label, bitmap, position, page)
                            },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            actionsFor = ::actionsForTile,
                        )
                        val widgetHandlers = HomeWidgetGestureHandlers(
                            onDragStart = { widget, label, position ->
                                startDrag(
                                    key = HomeItemKey.Widget(widget.appWidgetId),
                                    label = label,
                                    bitmap = widgetHost?.snapshot(widget.appWidgetId) ?: builtinSnapshots[widget.appWidgetId],
                                    windowPosition = position,
                                    page = page,
                                    spanX = widget.spanX,
                                    spanY = widget.spanY,
                                )
                            },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            canStartDrag = { !dragState.isHeld && resizeWidgetId == null },
                            onHeld = { held -> dragState.holdWidget(held) },
                        )
                        CompositionLocalProvider(
                            LocalBuiltinWidgetSnapshots provides builtinSnapshots,
                            LocalClockMotionAllowed provides clockMotionAllowed,
                        ) {
                            HomePage(
                                page = page,
                                home = home,
                                metrics = metrics,
                                apps = apps,
                                hiddenApps = hiddenApps,
                                icons = icons,
                                iconStyleKey = iconStyleKey,
                                badgeCount = badgeCount,
                                onLaunch = onLaunch,
                                onOpenFolder = { folder -> onOpenFolder(folder.id) },
                                tileGestureHandlers = tileHandlers,
                                widgetGestureHandlers = widgetHandlers,
                                resizeWidgetId = resizeWidgetId,
                                onWidgetMenuRequested = { appWidgetId ->
                                    if (!dragState.isDragging) {
                                        resizeWidgetId = null
                                        widgetMenuId = appWidgetId
                                        widgetMenuLabel = widgetLabel(appWidgetId)
                                        widgetMenuVisible = true
                                    }
                                },
                                onResizeCommit = { appWidgetId, spanX, spanY ->
                                    onHomeChange { current ->
                                        val widget = current.widgets.firstOrNull { it.appWidgetId == appWidgetId }
                                        if (widget != null && (widget.spanX != spanX || widget.spanY != spanY)) {
                                            HomeGrid.resizingWidget(current, appWidgetId, spanX, spanY)
                                        } else {
                                            current
                                        }
                                    }
                                    resizeWidgetId = null
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .homePageGestures(
                                        gestures = when {
                                            resizeWidgetId != null || editing -> emptyMap()
                                            // Bands kept from Back only while Home itself shows.
                                            homeCovered -> gestureActions - EdgeStartGestures
                                            else -> gestureActions
                                        },
                                        accessibilityActions = if (resizeWidgetId != null || editing) emptyList() else accessibilityActions,
                                        onGesture = handleGesture,
                                        onSwipeUpFollow = gestureFollow,
                                        onSwipeUpRelease = gestureRelease,
                                        isEmptySpace = { position ->
                                            HomeGestureArbiter.isEmptySpace(position.x, position.y, itemRectsOn(page))
                                        },
                                        allowed = { HomeGestureArbiter.pageGesturesAllowed(interaction()) },
                                        pagerRoom = pagerRoom,
                                        pxPerDp = density.density,
                                    ),
                                editing = editing,
                                editFraction = { editMotion.fraction },
                                selectedKey = selectedKey,
                                onSelectTile = { key -> selectedKey = key },
                                onRemoveTile = { key ->
                                    if (selectedKey == key) selectedKey = null
                                    removeKey(key)
                                },
                                dragState = dragState,
                                onTileBounds = { key, rect -> tileBounds[key] = rect },
                                removalProgress = removals::fraction,
                            )
                        }
                    }
                    }
                    if (editBarShown) {
                        HomeEditHeading(
                            text = stringResource(R.string.home_edit_heading),
                            fraction = { editMotion.fraction },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HomeMetrics.indicatorBand)
                            .onGloballyPositioned { coordinates ->
                                indicatorTop.floatValue = coordinates.positionInWindow().y - rootOrigin.value.y
                            },
                    ) {
                        HomePageIndicator(
                            pagerState = pagerState,
                            pageCount = pagerCount,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Dock(
                        tiles = dockTiles,
                        apps = apps,
                        hiddenApps = hiddenApps,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount,
                        metrics = metrics,
                        showLabels = showLabels,
                        columns = columns,
                        dockHeightDp = dockHeightDp,
                        modifier = Modifier
                            .graphicsLayer { alpha = editDockAlpha(editMotion.fraction) }
                            // Swipes that start on the dock count too; its taps stay the tiles'.
                            .homePageGestures(
                                // Edge swipes keep to the page, so the dock adds no back-gesture band.
                                gestures = if (resizeWidgetId != null || editing) emptyMap() else gestureActions - EdgeStartGestures,
                                accessibilityActions = emptyList(),
                                onGesture = handleGesture,
                                onSwipeUpFollow = gestureFollow,
                                onSwipeUpRelease = gestureRelease,
                                isEmptySpace = { false },
                                allowed = { HomeGestureArbiter.pageGesturesAllowed(interaction()) },
                                pagerRoom = pagerRoom,
                                pxPerDp = density.density,
                            ),
                        gestureHandlers = HomeTileGestureHandlers(
                            onDragStart = { key, label, bitmap, position ->
                                startDrag(
                                    key = key,
                                    label = label,
                                    bitmap = bitmap,
                                    windowPosition = position,
                                    page = pagerState.currentPage,
                                )
                            },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            actionsFor = ::actionsForTile,
                        ),
                        onDockBounds = { position ->
                            val rowWidthDp = (widthDp - HomeMetrics.padH.value * 2f).coerceAtLeast(0f)
                            val slotWidthDp = if (columns <= 4) {
                                HomeMetrics.dockSlotWidth.value
                            } else {
                                rowWidthDp / columns
                            }
                            val pitchDp = if (columns > 1) (rowWidthDp - slotWidthDp) / (columns - 1) else 0f
                            val pitchPx = with(density) { pitchDp.dp.toPx() }
                            val slotWidthPx = with(density) { slotWidthDp.dp.toPx() }
                            val dockHeightPx = with(density) { dockHeightDp.dp.toPx() }
                            dragState.updateDock(
                                left = position.x,
                                top = position.y,
                                cellPitch = pitchPx,
                                slots = columns,
                                dockHeight = dockHeightPx,
                                slotWidth = slotWidthPx,
                            )
                        },
                        onTap = { resizeWidgetId = null },
                        onLaunch = { app ->
                            resizeWidgetId = null
                            onLaunch(app)
                        },
                        onOpenFolder = { folder ->
                            resizeWidgetId = null
                            onOpenFolder(folder.id)
                        },
                        onTileBounds = { key, rect -> tileBounds[key] = rect },
                        dragState = dragState,
                        removalProgress = removals::fraction,
                    )
                    Spacer(Modifier.height(HomeMetrics.bottomBand))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (editBarShown) {
                            val editActions = listOf(
                                V2EditBarAction(stringResource(R.string.home_edit_widgets), V2Glyphs.Grid),
                                V2EditBarAction(stringResource(R.string.home_edit_wallpaper), V2Glyphs.Gallery),
                                V2EditBarAction(stringResource(R.string.home_edit_settings), V2Glyphs.Settings),
                            )
                            HomeEditDock(
                                actions = editActions,
                                onAction = { index ->
                                    when (index) {
                                        0 -> onAddWidget(pagerState.currentPage)
                                        1 -> onOpenWallpaper()
                                        2 -> {
                                            // Settings sits over Home; leave edit mode so no invisible
                                            // edit overlay stays behind it to swallow Back.
                                            editing = false
                                            selectedKey = null
                                            onOpenSettings(null)
                                        }
                                    }
                                },
                                onDone = {
                                    WidgetLog.info("edit done: ${home.widgets.describeCells()}")
                                    editing = false
                                    selectedKey = null
                                },
                                doneLabel = stringResource(R.string.home_edit_done),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val fraction = editMotion.fraction
                                        alpha = fraction
                                        translationY = (1f - fraction) * 12.dp.toPx()
                                    }
                                    .padding(horizontal = HomeMetrics.padH),
                            )
                        }
                        // Kept composed while edit mode fades in/out so the pill fades rather
                        // than popping out on the first frame of the edit bar.
                        if (!editing || editBarShown) {
                            V2AskPill(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = HomeMetrics.padH)
                                    .graphicsLayer { alpha = 1f - editMotion.fraction },
                                mode = V2AskPillMode.Resting,
                                markCentre = LauncherTheme.colors.text2,
                                placeholder = stringResource(R.string.home_search_placeholder),
                                onOverflowClick = if (!editing) ({ overflowOpen = true }) else null,
                                onOverflowAnchor = { anchor -> overflowAnchor = anchor },
                                onPillClick = if (!editing) {
                                    {
                                        resizeWidgetId = null
                                        onOpenSearch()
                                    }
                                } else {
                                    null
                                },
                                contentDescription = stringResource(R.string.home_open_search),
                            )
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalV2Backdrop provides homeBackdrop) {
                AnimatedVisibility(
                    visible = openFolderId != null,
                    enter = if (animationsDisabled) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(V2Motion.folderOpenMs, easing = V2Motion.folderEasing))
                    },
                    exit = if (closeFolderInstantly || animationsDisabled) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(V2Motion.folderCloseMs, easing = V2Motion.folderEasing))
                    },
                ) {
                    V2Scrim(
                        modifier = Modifier.bleedIntoSystemBars(),
                        onDismiss = { onOpenFolder(null) },
                    )
                }

                // Fall back to openFolderId until the open effect records renderedFolderId, so the
                // first composition that sees an open folder already has its contents and cannot close it.
                val folderRenderId = renderedFolderId ?: openFolderId
                val folderFound = folderRenderId?.let { id ->
                    home.tiles.orEmpty().firstNotNullOfOrNull { tile -> tile.folder?.takeIf { it.id == id } }
                }
                val folderMembers = if (folderFound == null) emptyList() else visibleFolderMembers(folderFound, apps, hiddenApps)
                val renderedFolder = when {
                    folderRenderId == null || folderFound == null -> null
                    apps != null && folderMembers.isEmpty() -> null
                    else -> folderFound
                }
                LaunchedEffect(renderedFolder, renderedFolderId, openFolderId) {
                    if (openFolderId != null && folderRenderId == openFolderId && renderedFolder == null) {
                        onOpenFolder(null)
                    }
                }
                if (renderedFolder != null) {
                    val hiddenForDrag = openFolderId == null && folderHiddenForDrag
                    V2BackdropCover { if (hiddenForDrag) 0f else folderMotion.fraction }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (hiddenForDrag) 0f else 1f },
                    ) {
                        FolderCard(
                            folder = renderedFolder,
                            apps = apps,
                            hiddenApps = hiddenApps,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount,
                            metrics = metrics,
                            showLabels = showLabels,
                            onLaunch = { app ->
                                folderCloseInstantly = true
                                onOpenFolder(null)
                                onLaunch(app)
                            },
                            onRename = { title ->
                                onHomeChange { current -> HomeGrid.renamingFolder(current, renderedFolder.id, title) }
                            },
                            onMemberDragStart = { key, label, bitmap, position ->
                                startDrag(
                                    key = key,
                                    label = label,
                                    bitmap = bitmap,
                                    windowPosition = position,
                                    page = pagerState.currentPage,
                                    fromFolderId = renderedFolder.id,
                                )
                            },
                            onMemberDragMove = ::handleDragMove,
                            onMemberDragEnd = finishDrag,
                            onMemberDragCancel = { cancelDrag() },
                            onCardBounds = { bounds -> folderBounds.value = bounds },
                            memberActionsFor = { _, key -> actionsForFolderMember(renderedFolder.id, key) },
                            motionProgress = { folderMotion.fraction },
                            originBounds = tileBounds[HomeItemKey.Folder(renderedFolder.id)],
                            backEnabled = backEnabled,
                            onDismiss = { onOpenFolder(null) },
                        )
                        if (hiddenForDrag) {
                            // The card stays composed to keep a drag-out pointer alive; this layer
                            // swallows new touches so the invisible card takes none.
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                event.changes.forEach { change -> change.consume() }
                                            }
                                        }
                                    },
                            )
                        }
                    }
                }

                fun boundsInRoot(key: HomeItemKey): Rect? = tileBounds[key]?.translate(-rootOrigin.value)

                val menuKey = tileMenuKey
                if (menuKey != null) {
                    val menuApp = (menuKey as? HomeItemKey.App)?.let { key -> apps?.get(key.appId) }
                    val menuShortcuts = menuApp?.let(shortcutsFor).orEmpty()
                    val appInfoLabel = stringResource(R.string.home_drag_app_info)
                    val removeLabel = stringResource(R.string.home_drag_remove)
                    val editLabel = stringResource(R.string.home_edit_menu)
                    HomeItemPopup(
                        title = tileMenuLabel,
                        itemBounds = boundsInRoot(menuKey),
                        actions = listOfNotNull(
                            menuApp?.let { app ->
                                HomePopupAction(appInfoLabel, V2Glyphs.Info) {
                                    tileMenuVisible = false
                                    onAppInfo(app)
                                }
                            },
                            HomePopupAction(editLabel, V2Glyphs.Edit) {
                                tileMenuVisible = false
                                editing = true
                                selectedKey = null
                            },
                            HomePopupAction(removeLabel, V2Glyphs.CircleMinus) {
                                tileMenuVisible = false
                                removeKey(menuKey)
                            },
                        ),
                        shortcuts = menuShortcuts.take(MaxPopupShortcuts).map { shortcut ->
                            HomePopupAction(shortcut.label, V2Glyphs.Send) {
                                tileMenuVisible = false
                                onLaunchShortcut(shortcut)
                            }
                        },
                        onDismiss = { tileMenuVisible = false },
                        visible = tileMenuVisible,
                        onHidden = { if (tileMenuKey == menuKey) tileMenuKey = null },
                    )
                }

                HomeDragOverlay(
                    state = dragState,
                    metrics = metrics,
                    showLabels = showLabels,
                )

                val undoMessage = pendingUndo?.takeUnless { dragState.isDragging }?.let { pending ->
                    stringResource(R.string.home_removed, pending.label)
                }
                val notice = notices?.current
                if (notice != null) {
                    LaunchedEffect(notice) {
                        delay(HomeNoticeMs)
                        notices.expire(notice)
                    }
                }
                // One slot: Undo, which can still be acted on, wins over a notice.
                HomeMessagePill(
                    message = undoMessage ?: notice?.text?.takeUnless { dragState.isDragging },
                    actionLabel = if (undoMessage != null) stringResource(R.string.home_undo) else null,
                    onAction = ::undoRemoval,
                    // Centred on the page dots, in edit mode and out of it: never on the clock, its
                    // date or the editing heading at the top, nor on the dock's search pill below. For
                    // its few seconds it overlaps the grid's last row and the dock's top edge a little.
                    // Until the dots are measured it waits at the bottom.
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                val top = indicatorTop.floatValue
                                val y = if (top.isNaN()) {
                                    constraints.maxHeight - placeable.height
                                } else {
                                    (top + HomeMetrics.indicatorBand.toPx() / 2f - placeable.height / 2f).roundToInt()
                                }
                                placeable.place(0, y.coerceAtLeast(0))
                            }
                        },
                )

                val currentMenuPage = menuPage
                if (currentMenuPage != null) {
                    val canRemovePage = currentMenuPage != 0 &&
                        home.tiles.orEmpty().none { tile -> tile.page == currentMenuPage } &&
                        home.widgets.none { widget -> widget.page == currentMenuPage }
                    HomeMenu(
                        page = currentMenuPage,
                        pageCount = pageCount,
                        canRemovePage = canRemovePage,
                        onAddWidget = {
                            menuVisible = false
                            onAddWidget(currentMenuPage)
                        },
                        onAddPage = {
                            menuVisible = false
                            onHomeChange { current -> HomeGrid.addingPage(current) }
                        },
                        onRemoveEmptyPage = {
                            menuVisible = false
                            onHomeChange { current -> HomeGrid.removingEmptyPage(current, currentMenuPage) }
                        },
                        onOpenSettings = {
                            menuVisible = false
                            onOpenSettings(null)
                        },
                        onEditHome = {
                            menuVisible = false
                            editing = true
                            selectedKey = null
                        },
                        onDismiss = { menuVisible = false },
                        anchor = menuAnchor,
                        visible = menuVisible,
                        onHidden = { if (menuPage == currentMenuPage) menuPage = null },
                    )
                }
                val widgetMenuWidget = widgetMenuId?.let { id ->
                    home.widgets.firstOrNull { widget -> widget.appWidgetId == id }
                }
                if (widgetMenuWidget != null) {
                    val widgetKey = HomeItemKey.Widget(widgetMenuWidget.appWidgetId)
                    HomeItemPopup(
                        title = widgetMenuLabel,
                        itemBounds = boundsInRoot(widgetKey),
                        actions = listOf(
                            HomePopupAction(stringResource(R.string.home_widget_resize), V2Glyphs.Resize) {
                                widgetMenuVisible = false
                                resizeWidgetId = widgetMenuWidget.appWidgetId
                            },
                            HomePopupAction(stringResource(R.string.home_drag_remove), V2Glyphs.CircleMinus) {
                                widgetMenuVisible = false
                                removeKey(widgetKey)
                            },
                        ),
                        onDismiss = { widgetMenuVisible = false },
                        visible = widgetMenuVisible,
                        onHidden = {
                            if (widgetMenuId == widgetMenuWidget.appWidgetId) widgetMenuId = null
                        },
                    )
                }
                V2OverflowMenuOverlay(
                    open = overflowOpen,
                    anchor = overflowAnchor,
                    actions = overflowActions,
                    onDismiss = { overflowOpen = false },
                    modifier = Modifier.bleedIntoSystemBars(),
                )
            }
        }
    }
}

/** Reads the pager's current page inside this small scope so HomeScreen never observes page changes. */
@Composable
private fun HomePageIndicator(
    pagerState: androidx.compose.foundation.pager.PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return
    val current = pagerState.currentPage
    // The dots row only wraps its dots; the band centres it instead of leaving it at the start.
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        V2PageDots(
            count = pageCount,
            activeIndex = current,
            modifier = Modifier.testTag("home_page_dots"),
            contentDescription = stringResource(R.string.home_page_of, current + 1, pageCount),
            activeColor = LauncherTheme.homeInk.ink,
            inactiveColor = LauncherTheme.homeInk.pageDotOff,
        )
    }
}

// ---- Previews ---------------------------------------------------------------------------------

private const val PreviewWidthDp = 411
private const val PreviewHeightDp = 819
private val PreviewWallpaper = Color(0xFF6B7280)

private val previewApps: Map<String, InstalledApp> = listOf(
    "Camera", "Chrome", "Maps", "Photos", "Messages", "Phone", "Clock", "Calculator",
    "Files", "Music", "Notes", "Contacts", "Browser", "Gallery", "Weather",
).associateWith { label ->
    val packageName = "com.example." + label.lowercase()
    InstalledApp(
        component = ComponentName(packageName, packageName + ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = label,
    )
}

private fun previewAppTile(page: Int, x: Int, y: Int, label: String): HomeTile {
    val app = previewApps.getValue(label)
    return HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = app.id)
}

private fun previewFolderTile(page: Int, x: Int, y: Int, id: String, title: String, members: List<String>): HomeTile =
    HomeTile(
        kind = TileKind.Folder,
        page = page,
        x = x,
        y = y,
        folder = HomeFolder(
            id = id,
            title = title,
            appIds = members.map { label -> previewApps.getValue(label).id },
        ),
    )

private fun previewHomeSettings(): HomeSettings = HomeSettings(
    pageCount = 2,
    layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = true),
    widgets = listOf(
        PlacedWidget(
            appWidgetId = 1,
            provider = "com.example.widget/.ClockWidget",
            heightDp = 240,
            page = 0,
            x = 0,
            y = 2,
            spanX = 2,
            spanY = 2,
        ),
    ),
    tiles = listOf(
        // Page 0 has two header rows reserved; tiles start at row 2.
        previewAppTile(0, 2, 2, "Chrome"),
        previewAppTile(0, 3, 2, "Photos"),
        previewAppTile(0, 2, 3, "Maps"),
        previewAppTile(0, 3, 3, "Messages"),
        previewFolderTile(0, 0, 4, "folder-tools", "Tools", listOf("Phone", "Clock", "Calculator", "Files")),
        previewAppTile(0, 2, 4, "Music"),
        previewAppTile(0, 3, 4, "Notes"),
        previewAppTile(HomeTile.DOCK_PAGE, 0, 0, "Contacts"),
        previewAppTile(HomeTile.DOCK_PAGE, 1, 0, "Browser"),
        previewAppTile(HomeTile.DOCK_PAGE, 2, 0, "Gallery"),
        previewAppTile(HomeTile.DOCK_PAGE, 3, 0, "Weather"),
        previewAppTile(1, 0, 0, "Camera"),
        previewAppTile(1, 1, 0, "Phone"),
    ),
)

private val previewHomeIcons = HomeIcons(
    cached = { _, _ -> null },
    lastShown = { null },
    load = { _, _ -> null },
)

@Composable
private fun HomePreview(mode: ThemeMode, openFolderId: String? = null) {
    val home = previewHomeSettings()
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Launcher) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PreviewWallpaper),
        ) {
            HomeScreen(
                home = home,
                apps = previewApps,
                hiddenApps = emptySet(),
                icons = previewHomeIcons,
                iconStyleKey = "preview",
                badgeCount = { app ->
                    when (app.label) {
                        "Messages" -> 3
                        "Calculator" -> 2
                        else -> 0
                    }
                },
                initialPage = 0,
                resets = 0,
                resetToFirstPage = false,
                openFolderId = openFolderId,
                gestureActions = home.gestureActionsForPreview(),
                onGesture = { _, _ -> },
                onPageSettled = {},
                onOpenFolder = {},
                onLaunch = {},
                onOpenSearch = {},
                onHomeChange = {},
                onAppInfo = {},
                onUninstall = {},
                loadSystemFlags = { null },
                onAddWidget = {},
                onOpenSettings = {},
                onDeleteWidget = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val EdgeStartGestures = setOf(HomeGesture.SwipeFromLeftEdge, HomeGesture.SwipeFromRightEdge)

private fun HomeSettings.gestureActionsForPreview(): Map<HomeGesture, GestureAction> =
    HomeGesture.entries
        .associateWith { gesture -> actionFor(gesture) }
        .filterValues { action -> action != GestureAction.None }

@Preview(name = "Home, dark", widthDp = PreviewWidthDp, heightDp = PreviewHeightDp)
@Composable
private fun HomeDarkPreview() = HomePreview(ThemeMode.Dark)

@Preview(name = "Home, light", widthDp = PreviewWidthDp, heightDp = PreviewHeightDp)
@Composable
private fun HomeLightPreview() = HomePreview(ThemeMode.Light)

@Preview(name = "Home, folder open, dark", widthDp = PreviewWidthDp, heightDp = PreviewHeightDp)
@Composable
private fun HomeFolderOpenPreview() = HomePreview(ThemeMode.Dark, openFolderId = "folder-tools")

@Preview(name = "Home, compact 360x640, dark", widthDp = 360, heightDp = 640)
@Composable
private fun HomeCompactPreview() = HomePreview(ThemeMode.Dark)
