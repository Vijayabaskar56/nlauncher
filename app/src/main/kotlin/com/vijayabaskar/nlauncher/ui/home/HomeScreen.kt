package com.vijayabaskar.nlauncher.ui.home

import android.content.ComponentName
import android.os.SystemClock
import android.os.UserHandle
import android.view.ViewConfiguration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2Scrim
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.ui.components.v2MessageWindowMs
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetShapes
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeReflow
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.holds
import com.vijayabaskar.nlauncher.homegrid.measureHomeFrame
import com.vijayabaskar.nlauncher.homegrid.shows
import com.vijayabaskar.nlauncher.homegrid.tileKey
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.ActionGlyphs
import com.vijayabaskar.nlauncher.ui.ResultAction
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.WhatIsThisHomeDialog
import com.vijayabaskar.nlauncher.ui.restingSystemBars
import com.vijayabaskar.nlauncher.ui.takesEveryTouch
import com.vijayabaskar.nlauncher.ui.uninstallAction
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgetSnapshots
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalWidgetLanding
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetLandingEffect
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.home.builtin.openCalendarAt
import com.vijayabaskar.nlauncher.ui.home.builtin.plateShape
import com.vijayabaskar.nlauncher.widgets.WidgetLog
import com.vijayabaskar.nlauncher.widgets.describeCells
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.layout
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

private const val FolderDragOutPollMs = 16L
private const val EdgeDwellPollMs = 50L
private const val MaxPopupShortcuts = 4
private const val NoPage = -1

/** How far a neighbour page slides in behind the current page's edge while an item is dragged. */
private fun neighbourPeekShift(
    scale: Float,
    peek: Float,
    pageWidth: Float,
    cardOutset: Float,
    contentInset: Float,
    gap: Float,
): Float {
    if (peek <= 0f || pageWidth <= 0f) return 0f
    val inset = (1f - scale) / 2f * pageWidth
    val full = 2f * inset - cardOutset + contentInset * scale - gap
    return (peek * full).coerceAtLeast(0f)
}

private data class PageScrollRequest(val page: Int, val sequence: Int)

/** The open folder whose member the long-press popup is for, and the member's place in the window. */
private class FolderMemberMenu(val folderId: String, val bounds: Rect)

/**
 * The item popup as it was opened: what it offers stays put while it closes, even when the action it
 * closes on changes Home. [member] is set for an app in the open folder, and [face] draws the held
 * tile again above the dim.
 */
private class TileMenu(
    val key: HomeItemKey,
    val label: String,
    val member: FolderMemberMenu?,
    val uninstall: ResultAction?,
    val offersEdit: Boolean,
    val offersResize: Boolean,
    val face: (@Composable (onCard: Boolean, V2LiftState) -> Unit)?,
) {
    /**
     * Whether [face] stands in for the tile, which the page then leaves out: until the popup is gone
     * after a tap outside, but not once a choice acts on the tile.
     */
    var lit by mutableStateOf(face != null)
}

/** Whether the tile [key] can take another size: a folder on a page can, one in the dock is a slot. */
private fun HomeSettings.canResize(key: HomeItemKey): Boolean = tiles.orEmpty().any { tile ->
    tile.kind == TileKind.Folder && tile.page != HomeTile.DOCK_PAGE && tileKey(tile) == key
}

/** Plain holder for the open folder card's window bounds, read only from drag effects. */
private class FolderCardBounds {
    var value: Rect? = null
}

/**
 * Where Home tiles get their icons: cached memory lookups, the last shown icon, and a load.
 * [onCard] is the same for icons in a folder, whose plates are a shade apart from its card.
 */
class HomeIcons(
    val cached: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val lastShown: (InstalledApp) -> ImageBitmap?,
    val load: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    onCard: HomeIcons? = null,
) {
    val onCard: HomeIcons = onCard ?: this
}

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
    /** Opens an app; `icon` is where its tapped icon is in the window. */
    onLaunch: (InstalledApp, icon: Rect?) -> Unit,
    /** Opens an app from an open folder's card; the folder's tile is where Home lands. */
    onLaunchFromFolder: ((InstalledApp, icon: Rect?, folderId: String) -> Unit)? = null,
    onOpenSearch: () -> Unit,
    onHomeChange: ((HomeSettings) -> HomeSettings) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onAddWidget: (page: Int) -> Unit,
    onOpenSettings: (LauncherSettingsSection?) -> Unit,
    onDeleteWidget: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    onOpenWallpaper: () -> Unit = {},
    onOpenAllApps: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    shortcutsFor: (InstalledApp) -> List<AppShortcut> = { emptyList() },
    /** Opens a pinned shortcut; `icon` is where its tapped tile is in the window. */
    onLaunchShortcut: (AppShortcut, icon: Rect?) -> Unit = { _, _ -> },
    onSwipeUpFollow: ((Float) -> Unit)? = null,
    onSwipeUpRelease: ((commit: Boolean, speed: Float) -> Unit)? = null,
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
    // Down to the last pixel: until the pager has settled it takes the next tap for itself.
    val pageSettle = remember(animationsDisabled) {
        if (animationsDisabled) snap() else V2Motion.settle(visibilityThreshold = 1f)
    }
    val folderBounds = remember { FolderCardBounds() }
    val edgeBandWidthPx = with(density) { HomeMetrics.edgeFlipBandWidth.toPx() }
    val edgeRearmDistancePx = with(density) { HomeMetrics.edgeFlipRearmDistance.toPx() }
    val scrollSequence = remember { intArrayOf(0) }
    var pageScroll by remember { mutableStateOf<PageScrollRequest?>(null) }

    var menuPage by remember { mutableStateOf<Int?>(null) }
    // The widget or folder in the resize frame, kept while the frame fades out, and whether it is being resized.
    var resizeKey by remember { mutableStateOf<HomeItemKey?>(null) }
    var resizing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var selectedKey by remember { mutableStateOf<HomeItemKey?>(null) }
    var tileMenu by remember { mutableStateOf<TileMenu?>(null) }
    var widgetMenuId by remember { mutableStateOf<Int?>(null) }
    var widgetMenuLabel by remember { mutableStateOf("") }
    var widgetMenuVisible by remember { mutableStateOf(false) }
    var widgetSettingsId by remember { mutableStateOf<Int?>(null) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val context = LocalContext.current
    var tileMenuVisible by remember { mutableStateOf(false) }
    var menuVisible by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf<Offset?>(null) }
    val folderMotion = remember { FolderMotion(openFolderId) }
    // Home's one blurred layer: the folder, the Home menu and the three-dot menu each cover it
    // by how open they are, and the page column blurs by the strongest of them.
    val homeBackdrop = rememberV2BackdropState()
    val editMotion = rememberEditMotionState()
    val landing = LocalHomeLanding.current
    HomeLandingEffect(landing)
    val dragCardMotion = remember { EditMotionState() }
    val reflow = remember { HomeReflowState() }
    val cardFraction: () -> Float = { maxOf(editMotion.fraction, dragCardMotion.fraction) }
    val tileBounds = remember { HashMap<HomeItemKey, Rect>() }
    // Where each icon was when it was last tapped: what its app grows out of.
    val openedFrom = remember { HashMap<HomeItemKey, Rect>() }
    LaunchedEffect(home) {
        tileBounds.keys.retainAll { key -> home.shows(key) }
        openedFrom.keys.retainAll { key -> home.shows(key) }
    }
    val rememberOpenedFrom: (HomeItemKey, Rect) -> Unit = remember { { key, icon -> openedFrom[key] = icon } }
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    val launchApp: (InstalledApp) -> Unit = remember {
        { app -> currentOnLaunch(app, openedFrom[HomeItemKey.App(app.id)]) }
    }
    val rootOrigin = remember { mutableStateOf(Offset.Zero) }
    // Where a folder's card was when a tap on it closed it. A closing card takes no touches, so the
    // second tap of a double tap would open whatever was behind it: this spot takes none until it is over.
    var tappedCard by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(tappedCard) {
        if (tappedCard == null) return@LaunchedEffect
        delay(ViewConfiguration.getDoubleTapTimeout().toLong())
        tappedCard = null
    }
    fun closeTappedFolder() {
        tappedCard = folderBounds.value?.translate(-rootOrigin.value)
        onOpenFolder(null)
    }
    // Where the page dots' band starts, in this surface's pixels: the message pill sits over it.
    val indicatorTop = remember { mutableFloatStateOf(Float.NaN) }
    var editBarShown by remember { mutableStateOf(editing) }
    LaunchedEffect(editing, animationsDisabled) {
        if (editing) editBarShown = true
        editMotion.animateTo(editing, animationsDisabled)
        if (!editing) editBarShown = false
    }
    val dragCardHeld = dragState.isDragging && dragState.folderDragId == null
    LaunchedEffect(dragCardHeld, animationsDisabled) {
        dragCardMotion.animateTo(dragCardHeld, animationsDisabled)
    }
    var overflowOpen by remember { mutableStateOf(false) }
    var overflowAnchor by remember { mutableStateOf<Rect?>(null) }
    val overflowActions = listOf(
        V2OverflowAction(stringResource(R.string.launcher_settings), V2Glyphs.Settings) { onOpenSettings(null) },
        V2OverflowAction(stringResource(R.string.launcher_title_all_apps), V2Glyphs.Grid, onOpenAllApps),
        V2OverflowAction(stringResource(R.string.home_edit_menu), V2Glyphs.Edit) {
            editing = true
            selectedKey = null
            tileMenu = null
        },
        V2OverflowAction(stringResource(R.string.home_edit_wallpaper), V2Glyphs.Gallery, onOpenWallpaper),
        V2OverflowAction(stringResource(R.string.hidden_apps_title), SettingRowGlyphs.Hidden) {
            onOpenSettings(LauncherSettingsSection.Apps)
        },
        V2OverflowAction(stringResource(R.string.launcher_tags), V2Glyphs.Tag, onOpenTags),
    )
    val dragSlop = LocalViewConfiguration.current.touchSlop
    val itemMotions = remember { HomeItemMotions() }
    LaunchedEffect(home, itemMotions.expected) {
        // In the screen's scope: the next change to Home must not cut the arrival short.
        if (itemMotions.expected?.let(home::shows) == true) scope.launch { itemMotions.arrive(!animationsDisabled) }
    }
    val ownNotices = remember { HomeNotices() }
    val shownNotices = notices ?: ownNotices
    var pendingUndo by remember { mutableStateOf<PendingUndo?>(null) }
    val undoSequence = remember { intArrayOf(0) }
    val latestHome by rememberUpdatedState(home)
    // Read by the clock alone, so opening Search over Home recomposes no page.
    val showing = rememberUpdatedState(backEnabled)
    val isShowing = remember { { showing.value } }

    /** A widget's name: a built-in one's own, else what its provider calls it. */
    fun widgetLabel(appWidgetId: Int): String {
        val placed = latestHome.widgets.firstOrNull { widget -> widget.appWidgetId == appWidgetId }
        if (placed != null && placed.isBuiltin) return resources.getString(builtinWidgetLabel(placed.builtinKind))
        return widgetHost?.labelFor(appWidgetId) ?: widgetPlaceholderLabel
    }
    val currentOnHomeChange by rememberUpdatedState(onHomeChange)
    val currentOnDeleteWidget by rememberUpdatedState(onDeleteWidget)
    val folderDefaultLabel = stringResource(R.string.home_folder_default)
    val homeShortcuts = LocalHomeShortcuts.current

    /**
     * Closes the Undo window. The removal itself was written on the tap, so a widget's id is freed
     * only once Home no longer keeps the widget and Undo cannot bring it back.
     */
    fun flushUndo() {
        val pending = pendingUndo ?: return
        pendingUndo = null
        pending.widget?.let { widget -> currentOnDeleteWidget(widget.appWidgetId) }
    }
    val undoWindowMs by rememberUpdatedState(v2MessageWindowMs(hasAction = true))
    LaunchedEffect(pendingUndo?.sequence) {
        val sequence = pendingUndo?.sequence ?: return@LaunchedEffect
        delay(undoWindowMs)
        if (pendingUndo?.sequence == sequence) flushUndo()
    }
    DisposableEffect(Unit) {
        onDispose { flushUndo() }
    }
    // Read from gesture callbacks, so they see the live state without restarting their detectors.
    val interaction: () -> HomeInteraction = {
        HomeInteraction(itemHeld = dragState.isHeld, editing = editing, resizing = resizing)
    }
    val currentOpenFolderId = rememberUpdatedState(openFolderId)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, landing) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                landing?.cut()
                resizing = false
                widgetMenuVisible = false
                widgetSettingsId = null
                // Frames stop with Home, so the rest of a close would play when it comes back.
                if (currentOpenFolderId.value == null) folderMotion.cut()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var folderHiddenForDrag by remember { mutableStateOf(false) }
    val shownFolderId = openFolderId ?: dragState.folderDragId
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
    val gestureRelease: ((Boolean, Float) -> Unit)? = if (onSwipeUpRelease != null) {
        { commit, speed ->
            val start = swipeStartReset
            swipeStartReset = -1
            val stale = start >= 0 && start != resetsState.value
            releaseState.value?.invoke(if (stale) false else commit, speed)
        }
    } else {
        null
    }
    val resetHandled = remember { booleanArrayOf(false) }
    val currentResetToFirstPage by rememberUpdatedState(resetToFirstPage)
    val currentOnPageSettled by rememberUpdatedState(onPageSettled)

    fun requestPageScroll(page: Int) {
        scrollSequence[0]++
        pageScroll = PageScrollRequest(page = page.coerceAtLeast(0), sequence = scrollSequence[0])
    }

    /**
     * Puts the item of a refused or cancelled drag back where it was lifted from, on the page it
     * came from. A folder member goes back to its place in the card, or into the folder's tile once
     * the card has closed under the drag.
     */
    fun settleHome(held: DragReplica) {
        val folderId = held.fromFolderId
        if (folderId == null) {
            if (dragState.sourceCell != null && dragState.page != dragState.sourcePage) {
                requestPageScroll(dragState.sourcePage)
            }
            dragState.beginSettleHome(scope, animationsDisabled)
        } else if (currentOpenFolderId.value == folderId && !folderHiddenForDrag) {
            dragState.beginSettleHome(scope, animationsDisabled)
        } else {
            if (dragState.page != dragState.sourcePage) requestPageScroll(dragState.sourcePage)
            held.folderCenter?.let { center ->
                dragState.beginVanish(center, scope, animationsDisabled, intoBar = false)
            } ?: dragState.reset()
        }
    }

    fun cancelDrag() {
        val pending = pendingPageIndex
        val hadPendingPage = pending != null && pending == pageCount && !pendingPageCommitted
        val held = dragState.replica.takeIf { dragState.isDragging }
        dragState.cancel()
        dragState.setPageRestScale(editCardScale(if (editing) 1f else 0f))
        if (hadPendingPage) {
            pendingPageIndex = null
            pendingPageCommitted = false
            requestPageScroll(pending - 1)
        }
        held?.let(::settleHome)
    }

    // A page change Home makes itself settles like a swipe that was let go of.
    LaunchedEffect(pageScroll) {
        val request = pageScroll ?: return@LaunchedEffect
        val target = request.page.coerceIn(0, (pagerState.pageCount - 1).coerceAtLeast(0))
        if (animationsDisabled) pagerState.scrollToPage(target) else pagerState.animateScrollToPage(target, animationSpec = pageSettle)
        dragState.edgeFlipEnded()
    }

    WidgetLandingEffect(
        landing = LocalWidgetLanding.current,
        widgets = home.widgets,
        settledPage = { pagerState.settledPage },
        onShowPage = ::requestPageScroll,
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page -> currentOnPageSettled(page) }
    }

    // The page "Add page" asked for, shown once the write has made it.
    val addedPage = remember { intArrayOf(NoPage) }
    LaunchedEffect(pageCount) {
        if (pagerState.currentPage > pageCount - 1) pagerState.scrollToPage(pageCount - 1)
        val added = addedPage[0]
        if (added in 0 until pageCount) {
            addedPage[0] = NoPage
            requestPageScroll(added)
        }
    }

    LaunchedEffect(pageCount, pendingPageIndex) {
        val pending = pendingPageIndex
        if (pending != null && pageCount > pending) {
            pendingPageIndex = null
            pendingPageCommitted = false
        }
    }

    LaunchedEffect(openFolderId) {
        if (openFolderId != null) folderHiddenForDrag = false
        // In the screen's scope: a folder turned round half way takes over from the spring still
        // running, and with it its speed, where an effect of its own would stop that one first.
        scope.launch {
            if (openFolderId != null) folderMotion.open(openFolderId, !animationsDisabled) else folderMotion.close(!animationsDisabled)
        }
    }

    LaunchedEffect(home.tiles, apps, hiddenApps, tileMenu, openFolderId) {
        val key = tileMenu?.key ?: return@LaunchedEffect
        val member = tileMenu?.member
        val exists = home.tiles.orEmpty().any { tile ->
            if (member != null) {
                val folder = tile.folder?.takeIf { folder -> folder.id == member.folderId && folder.id == openFolderId }
                folder != null && visibleFolderMembers(folder, apps, hiddenApps).any { app -> HomeItemKey.App(app.id) == key }
            } else {
                tileKey(tile) == key && homeTileView(tile, apps, hiddenApps) != null
            }
        }
        // Closes as it does for a tap outside; the key goes once it is hidden.
        if (!exists) {
            tileMenuVisible = false
            tileMenu?.lit = false
        }
    }

    LaunchedEffect(home.widgets, widgetMenuId) {
        val id = widgetMenuId ?: return@LaunchedEffect
        if (home.widgets.none { widget -> widget.appWidgetId == id }) {
            widgetMenuId = null
            widgetMenuVisible = false
        }
    }

    LaunchedEffect(home.widgets, home.tiles, resizeKey) {
        val exists = when (val key = resizeKey ?: return@LaunchedEffect) {
            is HomeItemKey.Widget -> home.widgets.any { widget -> widget.appWidgetId == key.appWidgetId }
            else -> home.canResize(key)
        }
        // An item that went away takes its frame with it; Home must not stay in resize without one.
        if (!exists) {
            resizeKey = null
            resizing = false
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
        resizing = false
        widgetMenuId = null
        widgetMenuVisible = false
        widgetSettingsId = null
        editing = false
        selectedKey = null
        tileMenu = null
        tileMenuVisible = false
        overflowOpen = false
        overflowAnchor = null
        flushUndo()
        val page = when {
            currentResetToFirstPage -> 0
            hadPendingPage -> pending - 1
            else -> return@LaunchedEffect
        }
        // The folder's tile goes with its page, and its card has nowhere to close into.
        if (page != pagerState.currentPage) folderMotion.cut()
        // A cut: a page on the move would take the next tap for itself.
        pageScroll = null
        pagerState.requestScrollToPage(page)
    }

    /** What the system lets the user do with [app]: uninstall it, only its updates, or neither. */
    fun uninstallActionFor(app: InstalledApp): ResultAction? =
        uninstallAction(isSystemApp = app.isSystemApp, isUpdatedSystemApp = app.isUpdatedSystemApp)

    fun startDrag(replica: DragReplica, windowPosition: Offset, page: Int): Boolean {
        val key = replica.key
        val originPage = home.tiles.orEmpty().firstOrNull { tile -> tileKey(tile) == key }?.page
        val sourceCell = if (replica.fromFolderId == null && originPage != HomeTile.DOCK_PAGE) {
            itemOriginCell(home, key)
        } else {
            null
        }
        dragState.setPageLayoutScale(editCardScale(cardFraction()))
        dragState.setPageRestScale(editCardScale(if (replica.fromFolderId == null || editing) 1f else 0f))
        val started = dragState.start(
            replica = replica,
            windowPosition = windowPosition,
            page = page,
            sourceCell = sourceCell,
            slopPx = dragSlop,
        )
        if (!started) return false
        dragState.barUninstall = (key as? HomeItemKey.App)?.let { tile -> apps?.get(tile.appId) }?.let(::uninstallActionFor)
        return true
    }

    fun labelFor(key: HomeItemKey): String = when (key) {
        is HomeItemKey.App -> (apps?.get(key.appId)?.label ?: homeShortcuts.byId?.get(key.appId)?.label).orEmpty()
        is HomeItemKey.Folder -> home.tiles.orEmpty().firstNotNullOfOrNull { tile ->
            tile.folder?.takeIf { folder -> folder.id == key.folderId }?.title
        } ?: folderDefaultLabel
        is HomeItemKey.Widget -> widgetLabel(key.appWidgetId)
    }

    /**
     * Opens the popup for a tile, or for a folder's [member]. Home dims around the tile's [face],
     * except in edit mode, where the tile wears its own frame.
     */
    fun openTileMenu(
        key: HomeItemKey,
        label: String,
        member: FolderMemberMenu? = null,
        face: (@Composable (onCard: Boolean, V2LiftState) -> Unit)? = null,
    ) {
        val app = (key as? HomeItemKey.App)?.let { tile -> apps?.get(tile.appId) }
        tileMenu = TileMenu(
            key = key,
            label = label,
            member = member,
            uninstall = app?.let(::uninstallActionFor),
            offersEdit = member == null && !editing,
            offersResize = member == null && latestHome.canResize(key),
            face = face.takeUnless { editing },
        )
        tileMenuVisible = true
    }

    /** Closes the tile popup for a choice made in it, or for a tile that went away. */
    fun endTileMenu() {
        tileMenuVisible = false
        tileMenu?.lit = false
    }

    fun openWidgetMenu(appWidgetId: Int) {
        if (dragState.isDragging) return
        resizing = false
        widgetMenuId = appWidgetId
        widgetMenuLabel = widgetLabel(appWidgetId)
        widgetMenuVisible = true
    }

    /** A tap on an item in edit mode: frames it and offers what a long press on it would. */
    fun selectItem(key: HomeItemKey) {
        selectedKey = key
        resizing = false
        if (key is HomeItemKey.Widget) openWidgetMenu(key.appWidgetId) else openTileMenu(key, labelFor(key))
    }

    fun undoRemoval() {
        val pending = pendingUndo ?: return
        val key = pending.key ?: return
        pendingUndo = null
        if (undoOutcome(latestHome, pending) == UndoOutcome.NoRoom) {
            haptics.performV2Haptic(V2HapticType.Reject)
            shownNotices.show(resources.getString(R.string.action_add_to_home_no_room))
            pending.widget?.let { widget -> currentOnDeleteWidget(widget.appWidgetId) }
            return
        }
        haptics.performV2Haptic(V2HapticType.Drop)
        val dissolved = pending.member?.folder?.let(::tileKey)?.takeUnless(latestHome::holds)
        if (dissolved != null && pending.restoredTo(latestHome).holds(dissolved)) {
            // The member comes back inside a closed folder: the folder is what is seen to return.
            itemMotions.expect(dissolved)
        } else if (itemMotions.isLeaving(key) || !latestHome.shows(key)) {
            // A new built-in widget may have taken this one's id meanwhile: that one stays as it is.
            itemMotions.expect(key)
        }
        currentOnHomeChange(pending::restoredTo)
    }

    /** Takes [key] off Home at once and offers Undo: the pill is what says the item went. */
    fun startRemoval(key: HomeItemKey, removal: PendingUndo) {
        pendingUndo = removal
        itemMotions.leave(key, scope)
        currentOnHomeChange(removal::removedFrom)
    }

    /** Takes the tile or widget [key] off Home, with Undo. */
    fun removeKey(key: HomeItemKey) {
        if (itemMotions.isLeaving(key)) return
        val before = latestHome
        if (!before.holds(key)) {
            haptics.performV2Haptic(V2HapticType.Reject)
            return
        }
        if (selectedKey == key) selectedKey = null
        flushUndo()
        val removal = PendingUndo(
            label = labelFor(key),
            tile = before.tiles.orEmpty().firstOrNull { tile -> tileKey(tile) == key },
            widget = before.widgets.firstOrNull { placed -> HomeItemKey.Widget(placed.appWidgetId) == key },
            sequence = ++undoSequence[0],
        )
        // Reconciling must not free the id while Undo can still bring the widget back.
        removal.widget?.let { placed -> widgetHost?.hold(placed.appWidgetId) }
        startRemoval(key, removal)
    }

    fun performBarAction(key: HomeItemKey, action: DragBarAction) {
        when (action) {
            DragBarAction.Remove -> removeKey(key)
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

    fun actionsForTile(tile: HomeTile, key: HomeItemKey): HomeTileActions {
        val canDock = tile.page != HomeTile.DOCK_PAGE && HomeTileMoves.firstFreeDockSlot(home, key) != null
        val canMoveToPage = tile.page == HomeTile.DOCK_PAGE && HomeTileMoves.firstFreePageSpot(home, key) != null
        // A pinned shortcut is an app tile with no app behind it: no info page, nothing to uninstall.
        val appKey = (key as? HomeItemKey.App)?.takeUnless { appTile -> isShortcutTileId(appTile.appId) }
        return HomeTileActions(
            onRemove = { removeKey(key) },
            onAppInfo = if (appKey != null) ({ performBarAction(key, DragBarAction.AppInfo) }) else null,
            onUninstall = appKey?.let { tileKey -> apps?.get(tileKey.appId) }?.takeIf { app -> uninstallActionFor(app) != null }
                ?.let { app -> { onUninstall(app) } },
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

    /** Takes a member out of its folder and off Home, with the Undo every removal has. */
    fun removeFromFolder(folderId: String, appId: String) {
        val key = HomeItemKey.App(appId)
        if (itemMotions.isLeaving(key)) return
        val folder = latestHome.tiles.orEmpty().firstOrNull { tile -> tile.folder?.id == folderId }
        if (folder == null || appId !in folder.folder?.appIds.orEmpty()) {
            haptics.performV2Haptic(V2HapticType.Reject)
            return
        }
        flushUndo()
        val removal = PendingUndo(
            label = labelFor(key),
            tile = null,
            widget = null,
            sequence = ++undoSequence[0],
            member = RemovedMember(folder, appId),
        )
        startRemoval(key, removal)
    }

    fun actionsForFolderMember(folderId: String, key: HomeItemKey): HomeTileActions {
        val appId = (key as? HomeItemKey.App)?.appId ?: return HomeTileActions()
        val canDock = HomeTileMoves.firstFreeDockSlot(home, key) != null
        val canMoveToPage = HomeTileMoves.firstFreePageSpot(home, key) != null
        return HomeTileActions(
            onRemove = { removeFromFolder(folderId, appId) },
            onAppInfo = { apps?.get(appId)?.let(onAppInfo) },
            onUninstall = apps?.get(appId)?.takeIf { app -> uninstallActionFor(app) != null }?.let { app -> { onUninstall(app) } },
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

    fun isDrawn(tile: HomeTile): Boolean = homeTileView(tile, apps, hiddenApps, homeShortcuts.byId) != null

    val basePlacements = remember(home) { homePlacements(home) }
    val keepDropPreview = remember { booleanArrayOf(false) }
    LaunchedEffect(home, animationsDisabled) {
        reflow.setBase(basePlacements, scope, animationsDisabled)
    }
    LaunchedEffect(dragState, home, animationsDisabled) {
        snapshotFlow {
            if (!dragState.isDragging) {
                null
            } else {
                dragState.replica?.let { replica -> dragState.hover to dragState.outcome }
            }
        }.collect { state ->
            val held = dragState.replica
            if (state == null || held == null) {
                if (keepDropPreview[0]) {
                    keepDropPreview[0] = false
                } else {
                    reflow.clear(basePlacements, scope, animationsDisabled)
                }
                return@collect
            }
            val (target, outcome) = state
            val placements = if (outcome is DropOutcome.Accepted && target is DropTarget.Cell) {
                dropPreviewPlacements(home, held.key, held.fromFolderId, target, newFolderId = "preview", drawn = ::isDrawn)
                    ?.filterKeys { key -> key != held.key }
                    ?: emptyMap()
            } else {
                emptyMap()
            }
            reflow.show(placements, basePlacements, scope, animationsDisabled)
        }
    }
    LaunchedEffect(dragState, animationsDisabled) {
        // Follow the page card while a drag and its settle are in flight: the replica matches the
        // page it rides on as the card returns to full size.
        snapshotFlow {
            if (dragState.isDragging || dragState.replica != null) editCardScale(cardFraction()) else null
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { scale ->
                dragState.setPageLayoutScale(scale)
                if (dragState.isDragging) dragState.refreshTarget()
            }
    }

    /** What dropping [held] on [target] would do to the Home that shows now. */
    fun judgeDrop(held: DragReplica, target: DropTarget): DropOutcome {
        // The page under an open card is not a drop surface: the card must have closed after the
        // dwell outside it before a member can land on the grid or the dock.
        val cardOpen = held.fromFolderId != null && currentOpenFolderId.value != null && !folderHiddenForDrag
        return if (cardOpen) DropOutcome.PutBack else dropOutcome(home, held.key, held.fromFolderId, target, ::isDrawn)
    }
    dragState.judge = ::judgeDrop
    dragState.litKey = { tileMenu?.takeIf { menu -> menu.lit }?.key }

    // Watched here rather than on each move: a page flip or a closing folder changes the target too.
    val currentHaptics by rememberUpdatedState(haptics)
    LaunchedEffect(dragState) {
        snapshotFlow { dragState.hover.takeIf { it is DropTarget.Bar || dragState.outcome is DropOutcome.Accepted } }
            .filterNotNull()
            .collect { target ->
                currentHaptics.performV2Haptic(if (target is DropTarget.Bar) V2HapticType.Threshold else V2HapticType.Tick)
            }
    }

    /** Writes an accepted drop. A folder it makes is announced first, so it can fade in over its plate. */
    fun commitDrop(dropped: DragReplica, target: DropTarget, joins: HomeItemKey?) {
        val newFolderId = UUID.randomUUID().toString()
        if (joins is HomeItemKey.App) {
            itemMotions.expect(HomeItemKey.Folder(newFolderId))
        }
        onHomeChange { current -> homeAfterDrop(current, dropped.key, dropped.fromFolderId, target, newFolderId, ::isDrawn) }
    }

    fun performDropBarAction(dropped: DragReplica, action: DragBarAction) {
        val appId = (dropped.key as? HomeItemKey.App)?.appId
        if (action == DragBarAction.Remove && dropped.fromFolderId != null && appId != null) {
            removeFromFolder(dropped.fromFolderId, appId)
        } else {
            performBarAction(dropped.key, action)
        }
    }

    fun startPageFlip(flip: EdgeFlip) {
        val current = dragState.page
        fun flipTo(page: Int) {
            haptics.performV2Haptic(V2HapticType.Threshold)
            dragState.setPage(page)
            requestPageScroll(page)
        }
        when (flip) {
            EdgeFlip.Previous -> {
                val target = current - 1
                if (target < 0) return
                val pending = pendingPageIndex
                if (pending != null && pending == current) {
                    pendingPageIndex = null
                    pendingPageCommitted = false
                }
                flipTo(target)
            }
            EdgeFlip.Next -> {
                val lastCommitted = pageCount - 1
                if (current == lastCommitted) {
                    val pending = pendingPageIndex
                    if (pending != null && pending == pageCount) return
                    if (pageCount >= HomeSettings.MAX_PAGES) return
                    pendingPageIndex = pageCount
                    pendingPageCommitted = false
                    flipTo(pageCount)
                } else if (current < lastCommitted) {
                    flipTo(current + 1)
                }
            }
        }
    }

    fun handleDragMove(windowPosition: Offset) {
        // Edit mode or the drag's page card may still be moving when the drag starts.
        dragState.setPageLayoutScale(editCardScale(cardFraction()))
        val flip = dragState.move(
            windowPosition = windowPosition,
            pageCount = pageCount,
            hasPendingPage = hasPendingPage,
            nowMs = SystemClock.uptimeMillis(),
        )
        if (flip != null) startPageFlip(flip)
    }

    fun targetCenter(target: DropTarget, spanX: Int, spanY: Int): Offset? =
        dragState.targetCenter(target, spanX, spanY, editCardScale(if (editing) 1f else 0f))

    val finishDrag: () -> Unit = {
        val pending = pendingPageIndex
        val hadPendingPage = pending != null && pending == pageCount
        val replicaAtRelease = dragState.replica
        val releasedWithoutMoving = dragState.isDragging && !dragState.moved && pending == null
        if (releasedWithoutMoving && replicaAtRelease != null && replicaAtRelease.key !is HomeItemKey.Widget) {
            cancelDrag()
            if (editing) selectedKey = replicaAtRelease.key
            openTileMenu(
                key = replicaAtRelease.key,
                label = replicaAtRelease.label,
                member = replicaAtRelease.fromFolderId?.let { folderId ->
                    // At rest, not as shrunk by the press: the lit copy needs the cell's full height.
                    FolderMemberMenu(folderId, replicaAtRelease.place.copy(scale = 1f).bounds)
                },
                face = replicaAtRelease.face,
            )
        } else {
            val before = latestHome
            val landed: suspend () -> Unit = { snapshotFlow { latestHome }.first { now -> now != before } }
            dragState.finishDrop { dropped, target ->
                // The page card starts back to its resting zoom as the copy lands.
                dragState.setPageRestScale(editCardScale(if (editing) 1f else 0f))
                val landedOnPending = hadPendingPage && target is DropTarget.Cell && target.page == pending
                val outcome = judgeDrop(dropped, target)
                if (outcome is DropOutcome.Accepted && target is DropTarget.Cell) keepDropPreview[0] = true
                if (outcome is DropOutcome.Accepted) commitDrop(dropped, target, outcome.joins)
                if (target is DropTarget.Bar) performDropBarAction(dropped, target.action)
                if (landedOnPending && outcome is DropOutcome.Accepted) {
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
                        dragState.beginVanish(center, scope, animationsDisabled, landed = landed)
                    }
                    outcome is DropOutcome.Accepted -> {
                        haptics.performV2Haptic(V2HapticType.Drop)
                        targetCenter(target, dropped.spanX, dropped.spanY)?.let { center ->
                            if (outcome.joins != null) {
                                dragState.beginVanish(center, scope, animationsDisabled, intoBar = false, landed = landed)
                            } else {
                                dragState.beginSettle(center, scope, animationsDisabled, onPage = target is DropTarget.Cell, landed = landed)
                            }
                        }
                    }
                    else -> {
                        // App info and Uninstall already answered when the finger reached them.
                        if (outcome == DropOutcome.PutBack) {
                            haptics.performV2Haptic(V2HapticType.Drop)
                        } else if (target !is DropTarget.Bar) {
                            haptics.performV2Haptic(V2HapticType.Reject)
                        }
                        settleHome(dropped)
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
                folderHiddenForDrag = true
                onOpenFolder(null)
                // The page under the card takes drops from now on, even if the finger stays still.
                dragState.refreshTarget()
                break
            }
        }
    }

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
        widgetMenuVisible || widgetSettingsId != null || overflowOpen
    // The Home button runs its gesture only when Home rests on page 0 with nothing open. Read here,
    // in the composition the press arrives in, before the reset that came with it clears menus.
    val nothingOpen = !editing && !menuVisible && !tileMenuVisible && !widgetMenuVisible && !overflowOpen && !overlayOpen &&
        !resizing && !dragState.isHeld
    // The pager is only read where it is asked, never by this composition: every swipe would redo it.
    fun restsOnFirstPage(): Boolean = pagerState.currentPage == 0 && !pagerState.isScrollInProgress
    val atRestWhenPressed = remember(homeButtonPresses) {
        nothingOpen && Snapshot.withoutReadObservation { restsOnFirstPage() }
    }
    val handledHomeButton = remember { intArrayOf(homeButtonPresses) }
    LaunchedEffect(homeButtonPresses) {
        if (handledHomeButton[0] == homeButtonPresses) return@LaunchedEffect
        handledHomeButton[0] = homeButtonPresses
        if (atRestWhenPressed && HomeGesture.HomeButton in gestureActions) handleGesture(HomeGesture.HomeButton, null)
    }

    // Home's own back handlers step aside while Settings is above, so Back never clears an
    // invisible Home overlay behind Settings. The last one enabled wins, so edit mode comes first:
    // the popups, the resize frame and a drag all open over it and close before it does.
    BackHandler(enabled = backEnabled && editing) {
        editing = false
        selectedKey = null
    }
    FolderBackHandler(
        motion = folderMotion,
        enabled = backEnabled && openFolderId != null,
        openFolderId = { currentOpenFolderId.value },
        onBack = { onOpenFolder(null) },
    )
    BackHandler(enabled = backEnabled && menuVisible) { menuVisible = false }
    BackHandler(enabled = backEnabled && resizing) { resizing = false }
    BackHandler(enabled = backEnabled && widgetMenuVisible && widgetMenuId != null) { widgetMenuVisible = false }
    BackHandler(enabled = backEnabled && dragState.isDragging) { cancelDrag() }
    BackHandler(enabled = backEnabled && tileMenuVisible && tileMenu != null) { tileMenuVisible = false }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = landing?.homeScale() ?: 1f
                scaleX = scale
                scaleY = scale
            }
            .windowInsetsPadding(restingSystemBars())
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
            val frame = remember(widthDp, heightDp, layout, labelLineHeightDp) {
                measureHomeFrame(widthDp, heightDp, layout, labelLineHeightDp)
            }
            val metrics = frame.cells
            val dockHeightDp = frame.dockHeight
            val showLabels = home.layout.showLabels
            val dockTiles = remember(home.tiles, columns) {
                home.tiles.orEmpty()
                    .filter { tile -> tile.page == HomeTile.DOCK_PAGE && tile.x in 0 until columns }
                    .sortedBy { tile -> tile.x }
            }

            val currentHome by rememberUpdatedState(home)
            val currentMetrics by rememberUpdatedState(metrics)
            /** What covers [page] for [gesture]. A clock is empty space to a double tap: it has no taps of its own. */
            fun itemRectsOn(page: Int, gesture: HomeGesture): List<PxRect> = with(density) {
                val source = currentHome
                val cells = source.tiles.orEmpty()
                    .filter { tile -> tile.page == page }
                    .map { tile -> CellBox(tile.x, tile.y, tile.spanX, tile.spanY) } +
                    source.widgets
                        .filter { widget -> widget.page == page }
                        .filterNot { widget -> gesture == HomeGesture.DoubleTap && widget.builtinKind == BuiltinWidgetKind.Clock }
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
                    reservedRow = HomeGrid.reservedRow(home),
                )
            }
            val pageWidthPx = with(density) { widthDp.dp.toPx() }
            val cardOutsetPx = with(density) { EditCardOutset.toPx() }
            val peekContentInsetPx = with(density) { HomeMetrics.padH.toPx() + 28.dp.toPx() }
            val peekGapPx = with(density) { 2.dp.toPx() }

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
                                // Unscaled bounds: the drag maps them through the page card zoom itself.
                                val position = coordinates.positionInWindow()
                                dragState.updatePageFrame(
                                    left = position.x,
                                    top = position.y,
                                    width = coordinates.size.width.toFloat(),
                                    height = coordinates.size.height.toFloat(),
                                    padH = with(density) { HomeMetrics.padH.toPx() },
                                )
                            },
                    ) {
                    // The page card behind the current page: its outline, fill and zoom. The pages
                    // themselves scale in their own layers so a neighbour can peek past the card's edge.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val scale = editCardScale(cardFraction())
                                scaleX = scale
                                scaleY = scale
                            }
                            .editPageCard(LauncherTheme.homeInk.ink) { cardFraction() },
                    )
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize(),
                        // One neighbour stays composed so a swipe's destination is ready before its
                        // animation starts; a drag keeps its source page through a pin instead.
                        beyondViewportPageCount = 1,
                        flingBehavior = PagerDefaults.flingBehavior(pagerState, snapAnimationSpec = pageSettle),
                        userScrollEnabled = HomeGestureArbiter.pageSwipeAllowed(interaction()),
                    ) { page ->
                        val tileHandlers = HomeTileGestureHandlers(
                            onDragStart = { replica, position -> startDrag(replica, position, page) },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            actionsFor = ::actionsForTile,
                        )
                        val widgetHandlers = HomeWidgetGestureHandlers(
                            onDragStart = { replica, position ->
                                val bitmap = (replica.key as? HomeItemKey.Widget)?.let { key ->
                                    widgetHost?.snapshot(key.appWidgetId) ?: builtinSnapshots[key.appWidgetId]
                                }
                                startDrag(replica.copy(bitmap = bitmap), position, page)
                            },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            canStartDrag = { !dragState.isHeld && !resizing },
                            onHeld = { held -> dragState.holdWidget(held) },
                        )
                        CompositionLocalProvider(
                            LocalBuiltinWidgetSnapshots provides builtinSnapshots,
                        ) {
                            HomePage(
                                widgetLabel = ::widgetLabel,
                                isShowing = isShowing,
                                page = page,
                                home = home,
                                metrics = metrics,
                                apps = apps,
                                hiddenApps = hiddenApps,
                                icons = icons,
                                iconStyleKey = iconStyleKey,
                                badgeCount = badgeCount,
                                onLaunch = launchApp,
                                onOpenFolder = { folder -> onOpenFolder(folder.id) },
                                tileGestureHandlers = tileHandlers,
                                widgetGestureHandlers = widgetHandlers,
                                resizeKey = resizeKey,
                                onWidgetMenuRequested = { appWidgetId ->
                                    if (editing) selectItem(HomeItemKey.Widget(appWidgetId)) else openWidgetMenu(appWidgetId)
                                },
                                onCycleWidgetFace = { appWidgetId ->
                                    onHomeChange { current -> HomeGrid.cyclingWidgetFace(current, appWidgetId) }
                                },
                                clockTapWaitsForDoubleTap = gestureActions[HomeGesture.DoubleTap].let { action ->
                                    action != null && action != GestureAction.None
                                },
                                onResize = { key, spanX, spanY ->
                                    val before = latestHome
                                    val after = HomeReflow.resize(before, key, spanX, spanY)
                                    // The grid hands Home back unchanged when the size does not fit.
                                    val fits = after != null && after.spanOf(key) != before.spanOf(key)
                                    if (fits) {
                                        val placements = resizePreviewPlacements(before, key, spanX, spanY)
                                            ?.filterKeys { itemKey -> itemKey != key }
                                            ?: emptyMap()
                                        reflow.show(placements, homePlacements(before), scope, animationsDisabled)
                                        onHomeChange { current -> HomeReflow.resize(current, key, spanX, spanY) ?: current }
                                    }
                                    fits
                                },
                                onResizePreview = { key, spanX, spanY ->
                                    val before = latestHome
                                    val placements = resizePreviewPlacements(before, key, spanX, spanY)
                                        ?.filterKeys { itemKey -> itemKey != key }
                                        ?: emptyMap()
                                    reflow.show(placements, homePlacements(before), scope, animationsDisabled)
                                },
                                resizing = resizing,
                                onResizeDone = { resizing = false },
                                onResizeHidden = { resizeKey = null },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val scale = editCardScale(cardFraction())
                                        scaleX = scale
                                        scaleY = scale
                                        val peek = dragCardMotion.fraction
                                        if (peek > 0f) {
                                            val shift = neighbourPeekShift(
                                                scale = scale,
                                                peek = peek,
                                                pageWidth = pageWidthPx,
                                                cardOutset = cardOutsetPx,
                                                contentInset = peekContentInsetPx,
                                                gap = peekGapPx,
                                            )
                                            val position = page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                            translationX = -position * shift
                                        }
                                    }
                                    .drawWithContent {
                                        val peek = dragCardMotion.fraction
                                        val scale = editCardScale(cardFraction())
                                        val position = page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                        if (peek > 0f && position != 0f) {
                                            val width = size.width
                                            val shift = neighbourPeekShift(
                                                scale = scale,
                                                peek = peek,
                                                pageWidth = width,
                                                cardOutset = cardOutsetPx,
                                                contentInset = peekContentInsetPx,
                                                gap = peekGapPx,
                                            )
                                            val translation = -position * shift
                                            val inset = (1f - scale) / 2f * width
                                            val parentX = position * width
                                            fun localForScreen(screenX: Float): Float =
                                                width / 2f + (screenX - parentX - width / 2f - translation) / scale
                                            if (position > 0f) {
                                                val left = localForScreen(width - inset + cardOutsetPx).coerceIn(0f, width)
                                                clipRect(left = left, top = 0f, right = width, bottom = size.height) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            } else {
                                                val right = localForScreen(inset - cardOutsetPx).coerceIn(0f, width)
                                                clipRect(left = 0f, top = 0f, right = right, bottom = size.height) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            }
                                        } else {
                                            drawContent()
                                        }
                                    }
                                    .endsNoteWriting()
                                    .homePageGestures(
                                        gestures = when {
                                            resizing || editing -> emptyMap()
                                            // Bands kept from Back only while Home itself shows.
                                            homeCovered -> gestureActions - EdgeStartGestures
                                            else -> gestureActions
                                        },
                                        accessibilityActions = if (resizing || editing) emptyList() else accessibilityActions,
                                        onGesture = handleGesture,
                                        onSwipeUpFollow = gestureFollow,
                                        onSwipeUpRelease = gestureRelease,
                                        isEmptySpace = { gesture, position ->
                                            HomeGestureArbiter.isEmptySpace(position.x, position.y, itemRectsOn(page, gesture))
                                        },
                                        allowed = { HomeGestureArbiter.pageGesturesAllowed(interaction()) },
                                        pagerRoom = pagerRoom,
                                        pxPerDp = density.density,
                                    ),
                                editing = editing,
                                editFraction = { editMotion.fraction },
                                selectedKey = selectedKey,
                                onSelectTile = ::selectItem,
                                onRemoveTile = { key -> removeKey(key) },
                                dragState = dragState,
                                reflow = reflow,
                                onTileBounds = { key, rect -> tileBounds[key] = rect },
                                onOpenFrom = rememberOpenedFrom,
                                itemMotions = itemMotions,
                                folderMotion = folderMotion,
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
                        editing = editing,
                        selectedKey = selectedKey,
                        onSelectTile = ::selectItem,
                        onRemoveTile = { key -> removeKey(key) },
                        modifier = Modifier
                            .endsNoteWriting()
                            // Swipes that start on the dock count too; its taps stay the tiles'.
                            .homePageGestures(
                                // Edge swipes keep to the page, so the dock adds no back-gesture band.
                                gestures = if (resizing || editing) emptyMap() else gestureActions - EdgeStartGestures,
                                accessibilityActions = emptyList(),
                                onGesture = handleGesture,
                                onSwipeUpFollow = gestureFollow,
                                onSwipeUpRelease = gestureRelease,
                                isEmptySpace = { _, _ -> false },
                                allowed = { HomeGestureArbiter.pageGesturesAllowed(interaction()) },
                                pagerRoom = pagerRoom,
                                pxPerDp = density.density,
                            ),
                        gestureHandlers = HomeTileGestureHandlers(
                            onDragStart = { replica, position -> startDrag(replica, position, pagerState.currentPage) },
                            onDragMove = ::handleDragMove,
                            onDragEnd = finishDrag,
                            onDragCancel = { cancelDrag() },
                            actionsFor = ::actionsForTile,
                        ),
                        onDockBounds = { position ->
                            val rowWidthDp = (widthDp - HomeMetrics.padH.value * 2f).coerceAtLeast(0f)
                            val slotWidthDp = dockSlotWidth(rowWidthDp.dp, columns).value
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
                        onTap = { resizing = false },
                        onLaunch = { app ->
                            resizing = false
                            launchApp(app)
                        },
                        onOpenFolder = { folder ->
                            resizing = false
                            onOpenFolder(folder.id)
                        },
                        onTileBounds = { key, rect -> tileBounds[key] = rect },
                        onOpenFrom = rememberOpenedFrom,
                        dragState = dragState,
                        itemMotions = itemMotions,
                        folderMotion = folderMotion,
                    )
                    Spacer(Modifier.height(HomeMetrics.bottomBand))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (editBarShown) {
                            val editActions = listOf(
                                V2EditBarAction(stringResource(R.string.home_edit_widgets), V2Glyphs.Widgets),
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
                                placeholder = stringResource(R.string.home_search_placeholder),
                                onOverflowClick = if (!editing) ({ overflowOpen = true }) else null,
                                onOverflowAnchor = { anchor -> overflowAnchor = anchor },
                                onPillClick = if (!editing) {
                                    {
                                        resizing = false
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

            CompositionLocalProvider(LocalV2Backdrop provides homeBackdrop) {
                // Closed, a card stays until it is back in its tile, and one a member was dragged out of
                // stays unseen after that, to keep the drag's pointer alive.
                val folderRenderId = openFolderId ?: dragState.folderDragId ?: folderMotion.folderId
                val folderTile = folderRenderId?.let { id -> home.tiles.orEmpty().firstOrNull { tile -> tile.folder?.id == id } }
                val folderFound = folderTile?.folder
                val folderMembers = if (folderFound == null) emptyList() else visibleFolderMembers(folderFound, apps, hiddenApps)
                val renderedFolder = when {
                    folderRenderId == null || folderFound == null -> null
                    apps != null && folderMembers.isEmpty() -> null
                    else -> folderFound
                }
                LaunchedEffect(renderedFolder, openFolderId) {
                    if (openFolderId != null && renderedFolder == null) onOpenFolder(null)
                }
                tappedCard?.let { card ->
                    val size = with(LocalDensity.current) { DpSize(card.width.toDp(), card.height.toDp()) }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(card.left.roundToInt(), card.top.roundToInt()) }
                            .size(size)
                            .takesEveryTouch(),
                    )
                }
                if (folderTile != null && renderedFolder != null) {
                    val isOpen = openFolderId != null
                    val dragHoldsCard = !isOpen && dragState.folderDragId != null
                    val large = folderTile.isLargeFolder
                    val tileShape = homeFolderShape(large)
                    val tileSize = (if (folderTile.page == HomeTile.DOCK_PAGE) metrics.iconSize else metrics.iconSizeOf(folderTile)).dp
                    val cardMotion = remember(folderMotion, renderedFolder.id, large, tileSize, tileShape) {
                        FolderCardMotion(folderMotion, renderedFolder.id, FolderTileLook(large, tileSize, tileShape))
                    }
                    val shown = { if (cardMotion.isDrawn) cardMotion.fraction else 0f }
                    // The page lights up under a Back swipe, and only comes into focus once it is let go of.
                    V2BackdropCover(presence = shown)
                    V2BackdropCover(dims = false) { if (cardMotion.isDrawn) cardMotion.presence else 0f }
                    V2Scrim(
                        modifier = Modifier.bleedIntoSystemBars(),
                        onDismiss = if (isOpen) ({ onOpenFolder(null) }) else null,
                        alpha = shown,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onPlaced { surface -> cardMotion.surface = surface }
                            .then(if (isOpen || dragHoldsCard) Modifier else Modifier.drawnOnly())
                            .onPlaced { layer -> cardMotion.layer = layer },
                    ) {
                        FolderCard(
                            motion = cardMotion,
                            folder = renderedFolder,
                            apps = apps,
                            hiddenApps = hiddenApps,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount,
                            metrics = metrics,
                            showLabels = showLabels,
                            onLaunch = { app ->
                                closeTappedFolder()
                                // The app opens over the card, so nothing is left to close.
                                folderMotion.cut()
                                val fromFolder = onLaunchFromFolder
                                if (fromFolder != null) {
                                    fromFolder(app, openedFrom[HomeItemKey.App(app.id)], renderedFolder.id)
                                } else {
                                    launchApp(app)
                                }
                            },
                            onOpenFrom = rememberOpenedFrom,
                            onRename = { title ->
                                onHomeChange { current -> HomeGrid.renamingFolder(current, renderedFolder.id, title) }
                            },
                            onMemberDragStart = { replica, position ->
                                val member = replica.copy(
                                    fromFolderId = renderedFolder.id,
                                    folderCenter = tileBounds[HomeItemKey.Folder(renderedFolder.id)]?.center,
                                )
                                startDrag(member, position, pagerState.currentPage)
                            },
                            onMemberDragMove = ::handleDragMove,
                            onMemberDragEnd = finishDrag,
                            onMemberDragCancel = { cancelDrag() },
                            dragState = dragState,
                            itemMotions = itemMotions,
                            onCardBounds = { bounds -> folderBounds.value = bounds },
                            memberActionsFor = { _, key -> actionsForFolderMember(renderedFolder.id, key) },
                            open = isOpen,
                            backEnabled = backEnabled,
                            onDismiss = ::closeTappedFolder,
                            onPulledClosed = { onOpenFolder(null) },
                        )
                        if (dragHoldsCard) {
                            // The card stays composed to keep a drag-out pointer alive; this layer
                            // swallows new touches so the closed card takes none.
                            Box(modifier = Modifier.matchParentSize().takesEveryTouch())
                        }
                    }
                }

                fun boundsInRoot(key: HomeItemKey): Rect? = tileBounds[key]?.translate(-rootOrigin.value)

                val shownMenu = tileMenu
                if (shownMenu != null) {
                    val menuKey = shownMenu.key
                    val menuApp = (menuKey as? HomeItemKey.App)?.let { key -> apps?.get(key.appId) }
                    val menuShortcuts = menuApp?.let(shortcutsFor).orEmpty()
                    val appInfoLabel = stringResource(R.string.home_drag_app_info)
                    val removeLabel = stringResource(R.string.home_drag_remove)
                    val resizeLabel = stringResource(R.string.home_widget_resize)
                    val editLabel = stringResource(R.string.home_edit_menu)
                    val removeMemberLabel = stringResource(R.string.home_folder_remove_member)
                    val uninstallLabel = stringResource(
                        if (shownMenu.uninstall == ResultAction.UninstallUpdates) {
                            R.string.home_drag_uninstall_updates
                        } else {
                            R.string.home_drag_uninstall
                        },
                    )
                    val member = shownMenu.member
                    HomeItemPopup(
                        title = shownMenu.label,
                        itemBounds = member?.bounds?.translate(-rootOrigin.value) ?: boundsInRoot(menuKey),
                        actions = listOfNotNull(
                            menuApp?.let { app ->
                                HomePopupAction(appInfoLabel, V2Glyphs.Info) {
                                    endTileMenu()
                                    onAppInfo(app)
                                }
                            },
                            HomePopupAction(resizeLabel, V2Glyphs.Resize) {
                                endTileMenu()
                                resizeKey = menuKey
                                resizing = true
                            }.takeIf { shownMenu.offersResize },
                            HomePopupAction(editLabel, V2Glyphs.Edit) {
                                endTileMenu()
                                editing = true
                                selectedKey = null
                            }.takeIf { shownMenu.offersEdit },
                            HomePopupAction(if (member != null) removeMemberLabel else removeLabel, V2Glyphs.CircleMinus) {
                                endTileMenu()
                                if (member != null && menuKey is HomeItemKey.App) {
                                    removeFromFolder(member.folderId, menuKey.appId)
                                } else {
                                    removeKey(menuKey)
                                }
                            },
                            menuApp?.takeIf { shownMenu.uninstall != null }?.let { app ->
                                HomePopupAction(uninstallLabel, ActionGlyphs.Uninstall, destructive = true) {
                                    endTileMenu()
                                    onUninstall(app)
                                }
                            },
                            HomePopupAction(stringResource(R.string.what_is_this), V2Glyphs.Help) {
                                val title = shownMenu.label
                                val body = resources.getString(
                                    if (menuKey is HomeItemKey.Folder) R.string.what_is_home_folder else R.string.what_is_home_app,
                                    title,
                                )
                                endTileMenu()
                                infoDialog = title to body
                            },
                        ),
                        shortcuts = menuShortcuts.take(MaxPopupShortcuts).map { shortcut ->
                            HomePopupAction(
                                label = shortcut.label,
                                glyph = V2Glyphs.Shortcut,
                                icon = { size ->
                                    ShortcutTileIcon(
                                        shortcut = shortcut,
                                        shortcuts = homeShortcuts,
                                        size = size,
                                        placeholder = { V2Icon(V2Glyphs.Shortcut, size, colors.text2) },
                                    )
                                },
                            ) {
                                endTileMenu()
                                onLaunchShortcut(shortcut, member?.bounds ?: tileBounds[menuKey])
                            }
                        },
                        spotlight = shownMenu.face?.let { face ->
                            ItemSpotlight.Face {
                                // Until the lifted copy has settled it is the one that shows.
                                val shows = { shownMenu.lit && dragState.replica?.key != menuKey }
                                Box(Modifier.graphicsLayer { alpha = if (shows()) 1f else 0f }) {
                                    face(member != null, rememberV2LiftState())
                                }
                            }
                        },
                        onDismiss = { tileMenuVisible = false },
                        visible = tileMenuVisible,
                        onHidden = { if (tileMenu === shownMenu) tileMenu = null },
                    )
                }

                HomeDragOverlay(
                    state = dragState,
                    onCard = openFolderId != null && !folderHiddenForDrag,
                )

                val undoMessage = pendingUndo?.takeUnless { dragState.isDragging }?.let { pending ->
                    stringResource(R.string.home_removed, pending.label)
                }
                val notice = shownNotices.current
                val noticeShows = notice != null && pendingUndo == null && !dragState.isDragging
                val noticeMs by rememberUpdatedState(v2MessageWindowMs(hasAction = false))
                // Its time starts once it can be read, not while Undo or a drag has the pill.
                LaunchedEffect(notice, noticeShows) {
                    if (notice == null || !noticeShows) return@LaunchedEffect
                    delay(noticeMs)
                    shownNotices.expire(notice)
                }
                // One slot: Undo, which can still be acted on, wins over a notice.
                HomeMessagePill(
                    message = undoMessage ?: notice?.text?.takeUnless { dragState.isDragging },
                    actionLabel = if (undoMessage != null) stringResource(R.string.home_undo) else null,
                    onAction = ::undoRemoval,
                    // Centred on the page dots: never on the clock, its date or the editing heading at
                    // the top, nor on the dock's search pill below. For its few seconds it overlaps the
                    // grid's last row and the dock's top edge a little. In edit mode it rises clear of
                    // the dock, whose remove badges stand on that edge. Until the dots are measured it
                    // waits at the bottom.
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                val top = indicatorTop.floatValue
                                val y = if (top.isNaN()) {
                                    constraints.maxHeight - placeable.height
                                } else {
                                    val onDots = top + (HomeMetrics.indicatorBand.toPx() - placeable.height) / 2f
                                    val aboveDots = top - placeable.height
                                    lerp(onDots, aboveDots, editMotion.fraction).roundToInt()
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
                            if (pageCount < HomeSettings.MAX_PAGES) addedPage[0] = pageCount
                            onHomeChange { current -> HomeGrid.addingPage(current) }
                        },
                        onRemoveEmptyPage = {
                            menuVisible = false
                            pageScroll = null
                            pagerState.requestScrollToPage(currentMenuPage - 1)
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
                    val builtinKind = widgetMenuWidget.builtinKind
                    val openAction = when (builtinKind) {
                        BuiltinWidgetKind.Music -> NotificationState.nowPlaying.value?.let { playing ->
                            HomePopupAction(stringResource(R.string.media_open_player), V2Glyphs.ArrowUpRight) {
                                widgetMenuVisible = false
                                openPlayer(context, playing)
                            }
                        }
                        BuiltinWidgetKind.Calendar -> HomePopupAction(stringResource(R.string.builtin_calendar_open), V2Glyphs.Calendar) {
                            widgetMenuVisible = false
                            openCalendarAt(context, Instant.now())
                        }
                        else -> null
                    }
                    val settingsAction = if (widgetMenuWidget.isBuiltin && builtinKind != null) {
                        HomePopupAction(stringResource(R.string.home_widget_settings), V2Glyphs.Settings) {
                            widgetMenuVisible = false
                            widgetSettingsId = widgetMenuWidget.appWidgetId
                        }
                    } else {
                        null
                    }
                    val storedShape = BuiltinWidgetShapes.sanitized(
                        widgetMenuWidget.shape,
                        widgetMenuWidget.spanX,
                        widgetMenuWidget.spanY,
                    )
                    val resolvedShape = BuiltinWidgetShapes.resolved(
                        builtinKind,
                        widgetMenuWidget.shape,
                        widgetMenuWidget.spanX,
                        widgetMenuWidget.spanY,
                    )
                    val cutShape = if (builtinKind != null && !(builtinKind == BuiltinWidgetKind.Clock && storedShape == WidgetShape.Auto)) {
                        resolvedShape.plateShape()
                    } else {
                        LauncherTheme.shapes.widget
                    }
                    HomeItemPopup(
                        title = widgetMenuLabel,
                        itemBounds = boundsInRoot(widgetKey),
                        actions = listOfNotNull(
                            openAction,
                            HomePopupAction(stringResource(R.string.home_widget_resize), V2Glyphs.Resize) {
                                widgetMenuVisible = false
                                resizeKey = widgetKey
                                resizing = true
                            },
                            settingsAction,
                            HomePopupAction(stringResource(R.string.home_drag_remove), V2Glyphs.CircleMinus) {
                                widgetMenuVisible = false
                                removeKey(widgetKey)
                            },
                            HomePopupAction(stringResource(R.string.what_is_this), V2Glyphs.Help) {
                                val title = widgetMenuLabel
                                val body = resources.getString(R.string.what_is_home_widget, title)
                                widgetMenuVisible = false
                                infoDialog = title to body
                            },
                        ),
                        spotlight = if (editing) null else ItemSpotlight.Cut(cutShape),
                        onDismiss = { widgetMenuVisible = false },
                        visible = widgetMenuVisible,
                        onHidden = {
                            if (widgetMenuId == widgetMenuWidget.appWidgetId) widgetMenuId = null
                        },
                    )
                }
                val widgetSettingsWidget = widgetSettingsId?.let { id ->
                    home.widgets.firstOrNull { widget -> widget.appWidgetId == id }
                }
                if (widgetSettingsWidget != null) {
                    val settingsId = widgetSettingsWidget.appWidgetId
                    WidgetSettingsSheet(
                        widget = widgetSettingsWidget,
                        clockFace = home.clockFace,
                        onShape = { shape ->
                            onHomeChange { current -> HomeGrid.changingWidgetShape(current, settingsId, shape) }
                        },
                        onFace = { face ->
                            onHomeChange { current -> HomeGrid.changingWidgetFace(current, settingsId, face) }
                        },
                        onDismiss = { widgetSettingsId = null },
                    )
                }
                V2OverflowMenuOverlay(
                    open = overflowOpen,
                    anchor = overflowAnchor,
                    actions = overflowActions,
                    onDismiss = { overflowOpen = false },
                    modifier = Modifier.bleedIntoSystemBars(),
                )
                infoDialog?.let { (title, body) ->
                    WhatIsThisHomeDialog(
                        title = title,
                        body = body,
                        onDismiss = { infoDialog = null },
                    )
                }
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
    // The dots row only wraps its dots; the band centres it instead of leaving it at the start.
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        HomePageDots(
            count = pageCount,
            position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            label = stringResource(R.string.home_page_of, pagerState.currentPage + 1, pageCount),
            shown = rememberShownWhileMoving { pagerState.isScrollInProgress },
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
        // The clock and the media card take page 0's first two rows, so tiles start at row 2.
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
).normalized(emptyList())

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
                onLaunch = { _, _ -> },
                onOpenSearch = {},
                onHomeChange = {},
                onAppInfo = {},
                onUninstall = {},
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
