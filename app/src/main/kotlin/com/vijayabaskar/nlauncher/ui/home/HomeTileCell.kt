package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.ui.components.folderTileShrink
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** What a stored tile looks like once the live app list and hidden set are applied. */
internal sealed interface HomeTileView {
    val tile: HomeTile
    val key: HomeItemKey

    /** An app tile; a pinned shortcut is one too, with [shortcut] set and no [app]. */
    class App(override val tile: HomeTile, val app: InstalledApp?, val shortcut: AppShortcut? = null) : HomeTileView {
        override val key: HomeItemKey = HomeItemKey.App(tile.appId.orEmpty())
    }

    class Folder(
        override val tile: HomeTile,
        val folder: HomeFolder,
        val previewMembers: List<InstalledApp?>,
        val memberApps: List<InstalledApp>,
    ) : HomeTileView {
        override val key: HomeItemKey = HomeItemKey.Folder(folder.id)
    }
}

/**
 * The tile the page draws for [tile], or null when it should not be drawn at all. While [apps]
 * is null nothing is known yet, so app tiles stay as placeholders rather than disappearing and a
 * folder keeps its preview slots; once loaded, hidden and uninstalled apps are filtered out.
 */
internal fun homeTileView(
    tile: HomeTile,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    shortcuts: Map<String, AppShortcut>? = null,
): HomeTileView? = when (tile.kind) {
    TileKind.App -> {
        val appId = tile.appId?.takeIf { it.isNotBlank() } ?: return null
        if (appId in hiddenApps) return null
        if (isShortcutTileId(appId)) {
            // Kept while unread or gone (a locked profile, a lost Home role), like an uninstalled app.
            val shortcut = shortcuts?.get(appId)
            if (shortcuts != null && shortcut == null) return null
            return HomeTileView.App(tile, app = null, shortcut = shortcut)
        }
        val app = apps?.get(appId)
        if (apps != null && app == null) return null
        HomeTileView.App(tile, app)
    }
    TileKind.Folder -> {
        val folder = tile.folder ?: return null
        if (apps == null) {
            HomeTileView.Folder(tile, folder, folder.appIds.take(PREVIEW_MEMBER_LIMIT).map { null }, emptyList())
        } else {
            val members = visibleFolderMembers(folder, apps, hiddenApps)
            if (members.isEmpty()) return null
            HomeTileView.Folder(tile, folder, members.take(PREVIEW_MEMBER_LIMIT), members)
        }
    }
}

internal const val PREVIEW_MEMBER_LIMIT = 4

/** The folder's apps that are installed and not hidden, in the folder's order. */
internal fun visibleFolderMembers(
    folder: HomeFolder,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
): List<InstalledApp> {
    val appMap = apps ?: return emptyList()
    return folder.appIds.filter { id -> id !in hiddenApps }.mapNotNull { id -> appMap[id] }
}

/** Callbacks one tile needs to join the shared home drag. */
internal class HomeTileGestureHandlers(
    val onDragStart: (DragReplica, windowPosition: Offset) -> Boolean,
    val onDragMove: (Offset) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    /** The accessibility actions the tile offers, matching the drop bar and move rules. */
    val actionsFor: (HomeTile, HomeItemKey) -> HomeTileActions = { _, _ -> HomeTileActions() },
)

/** The accessibility paths a Home tile offers to do what its drag would do. */
internal class HomeTileActions(
    val onRemove: (() -> Unit)? = null,
    val onAppInfo: (() -> Unit)? = null,
    val onUninstall: (() -> Unit)? = null,
    val onMoveToDock: (() -> Unit)? = null,
    val onMoveToPage: (() -> Unit)? = null,
)

/**
 * One 1x1 app or folder tile: a glass app circle (or folder tile) at [iconSize], optional label,
 * notification badge, tap and long-press drag. In edit mode it also draws its remove badge and
 * selected frame. The cell fills whatever bounds the page layout gives it. [onCard] tiles sit in an
 * open folder's card instead of on the wallpaper.
 */
@Composable
internal fun HomeTileCell(
    view: HomeTileView,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    iconSize: Dp,
    showLabels: Boolean,
    onLaunch: (InstalledApp) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    gestureHandlers: HomeTileGestureHandlers,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    selected: Boolean = false,
    onSelect: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onCard: Boolean = false,
    onBounds: (Rect) -> Unit = {},
    // Where the icon is in the window, told just before a tap opens what it stands for.
    onOpenFrom: (Rect) -> Unit = {},
    dragState: HomeDragState? = null,
) {
    val folderDefault = stringResource(R.string.home_folder_default)
    val app = (view as? HomeTileView.App)?.app
    val pinnedShortcut = (view as? HomeTileView.App)?.shortcut
    val homeShortcuts = LocalHomeShortcuts.current
    val folder = (view as? HomeTileView.Folder)?.folder
    val label = when (view) {
        is HomeTileView.App -> app?.label ?: pinnedShortcut?.label.orEmpty()
        is HomeTileView.Folder -> view.folder.title?.takeIf { it.isNotBlank() } ?: folderDefault
    }
    val enabled = view !is HomeTileView.App || app != null || pinnedShortcut != null
    val launchClick: () -> Unit = when (view) {
        is HomeTileView.App -> { { app?.let(onLaunch) ?: pinnedShortcut?.let(homeShortcuts.launch) } }
        is HomeTileView.Folder -> { { onOpenFolder(view.folder) } }
    }
    val coordinates = remember { ItemCoordinates() }
    val iconCoordinates = remember { ItemCoordinates() }
    val clickAction: () -> Unit = {
        if (editing) {
            onSelect?.invoke()
        } else {
            iconCoordinates.value?.takeIf { icon -> icon.isAttached }?.let { icon -> onOpenFrom(icon.itemPlace().bounds) }
            launchClick()
        }
    }
    val tileActions = gestureHandlers.actionsFor(view.tile, view.key)
    val removeLabel = stringResource(if (onCard) R.string.home_folder_remove_member else R.string.home_drag_remove)
    val appInfoLabel = stringResource(R.string.home_drag_app_info)
    val uninstallLabel = stringResource(R.string.home_drag_uninstall)
    val moveDockLabel = stringResource(R.string.home_tile_move_to_dock)
    val movePageLabel = stringResource(R.string.home_tile_move_to_page)
    val accessibilityActions = listOfNotNull(
        tileActions.onRemove?.let { action ->
            CustomAccessibilityAction(removeLabel) {
                action()
                true
            }
        },
        tileActions.onAppInfo?.let { action ->
            CustomAccessibilityAction(appInfoLabel) {
                action()
                true
            }
        },
        tileActions.onUninstall?.let { action ->
            CustomAccessibilityAction(uninstallLabel) {
                action()
                true
            }
        },
        tileActions.onMoveToDock?.let { action ->
            CustomAccessibilityAction(moveDockLabel) {
                action()
                true
            }
        },
        tileActions.onMoveToPage?.let { action ->
            CustomAccessibilityAction(movePageLabel) {
                action()
                true
            }
        },
    )

    // The tap layer fills the whole cell, so the icon shows the focus it takes.
    val interactions = remember { MutableInteractionSource() }
    val interactionModifier = tileInteraction(
        coordinates = coordinates,
        interactions = interactions,
        dragKey = view.key,
        enabled = enabled,
        onClick = clickAction,
        onDragStart = { windowPosition ->
            val place = coordinates.value?.itemPlace()
            place != null && gestureHandlers.onDragStart(
                DragReplica(key = view.key, label = label, place = place) { replicaOnCard, lift ->
                    HomeTileFace(
                        view = view,
                        label = label,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount,
                        iconSize = iconSize,
                        showLabels = showLabels,
                        onCard = replicaOnCard,
                        lift = lift,
                    )
                },
                windowPosition,
            )
        },
        onDrag = gestureHandlers.onDragMove,
        onDragEnd = gestureHandlers.onDragEnd,
        onDragCancel = gestureHandlers.onDragCancel,
        onBounds = onBounds,
    )

    val animationsDisabled = rememberAnimationsDisabled()
    val editEnter = if (animationsDisabled) {
        EnterTransition.None
    } else {
        fadeIn(tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing)) +
            scaleIn(initialScale = 0.8f, animationSpec = tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
    }
    val editExit = if (animationsDisabled) {
        ExitTransition.None
    } else {
        fadeOut(tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
    }
    val tileSemantics = if (enabled) {
        Modifier.clearAndSetSemantics {
            if (label.isNotEmpty()) contentDescription = label
            role = Role.Button
            onClick {
                clickAction()
                true
            }
            if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
        }
    } else {
        Modifier
    }

    // Until its copy has landed the drag overlay draws this tile; the cell keeps only a dotted
    // outline while the finger is down, so there is never a second copy at the origin. Derived, so
    // a lift recomposes the lifted tile and not every tile on Home.
    val held by remember(dragState, view.key) { derivedStateOf { dragState?.replica?.key == view.key } }
    // This tile would take the held app in: a folder's plate grows behind it.
    val taking by remember(dragState, view.key) {
        derivedStateOf { (dragState?.outcome as? DropOutcome.Accepted)?.joins == view.key }
    }
    val folderIntent = animateFloatAsState(
        targetValue = if (taking) 1f else 0f,
        animationSpec = when {
            animationsDisabled -> snap()
            taking -> tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing)
            else -> tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut)
        },
        label = "folderIntent",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .v2PressScale(enabled = enabled),
        contentAlignment = Alignment.Center,
    ) {
        // The tile's own tap and drag live on a leaf layer behind the visuals so the remove badge
        // in edit mode can stay a separate named button without splitting the tile's a11y node.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(interactionModifier)
                .then(tileSemantics),
        )
        if (held && dragState?.isDragging == true) {
            // Same column as the tile below, so the dotted ring sits exactly where the icon was.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OriginPlaceholder(
                    shape = view.iconShape(),
                    modifier = Modifier.size(iconSize),
                    ink = if (onCard) LauncherTheme.colors.text else LauncherTheme.homeInk.ink,
                )
                if (showLabels) {
                    Spacer(modifier = Modifier.height(HomeMetrics.labelGap))
                    Text(
                        text = label,
                        style = LauncherTheme.typography.iconLabel,
                        maxLines = 1,
                        modifier = Modifier
                            .graphicsLayer { alpha = 0f }
                            .clearAndSetSemantics {},
                    )
                }
            }
        }
        HomeTileFace(
            view = view,
            label = label,
            icons = icons,
            iconStyleKey = iconStyleKey,
            badgeCount = badgeCount,
            iconSize = iconSize,
            showLabels = showLabels,
            onCard = onCard,
            modifier = Modifier.graphicsLayer { alpha = if (held) 0f else 1f },
            iconModifier = Modifier
                .onPlaced { icon -> iconCoordinates.value = icon }
                .folderPlate { folderIntent.value }
                .indication(interactions, V2FocusRing(view.iconShape())),
        ) {
            // The lifted copy has no edit chrome, so the chrome fades back in once it has landed.
            EditChromeVisibility(
                visible = editing && selected && !held,
                enter = editEnter,
                exit = editExit,
            ) {
                V2SelectedTileFrame(modifier = Modifier.size(iconSize), shape = view.iconShape())
            }
            val badge = tileRemoveBadge(isCircle = view is HomeTileView.App, shapeSize = iconSize)
            EditChromeVisibility(
                visible = editing && onRemove != null && !held,
                enter = editEnter,
                exit = editExit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    // offset follows the layout direction, so this mirrors itself in RTL.
                    .offset(x = badge.offset, y = badge.offset),
            ) {
                V2RemoveBadge(itemLabel = label, onClick = { onRemove?.invoke() }, hitSize = badge.hitSize)
            }
        }
    }
}

@Composable
private fun HomeTileView.iconShape(): Shape = if (this is HomeTileView.Folder) homeFolderShape() else CircleShape

/**
 * What a tile looks like: its circle or folder, its badge and its label. The page, the dock, an open
 * folder ([onCard]) and the drag overlay all draw this one face, so lifting a tile only raises it.
 * [lift] casts the held item's shadow under the icon; [iconModifier] draws behind the icon alone and
 * [chrome] sits on it in edit mode.
 */
@Composable
private fun HomeTileFace(
    view: HomeTileView,
    label: String,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    iconSize: Dp,
    showLabels: Boolean,
    onCard: Boolean,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    lift: V2LiftState? = null,
    chrome: @Composable BoxScope.() -> Unit = {},
) {
    val ink = LauncherTheme.homeInk
    val typography = LauncherTheme.typography
    val density = LocalDensity.current
    val homeShortcuts = LocalHomeShortcuts.current
    val iconShape = view.iconShape()
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(modifier = iconModifier, contentAlignment = Alignment.Center) {
            Box(modifier = if (lift != null) Modifier.liftShadow(lift, iconShape) else Modifier) {
                when (view) {
                    is HomeTileView.App -> V2AppCircle(
                        surface = if (onCard) V2AppCircleSurface.OnGlass else V2AppCircleSurface.Glass,
                        size = iconSize,
                        iconSize = HomeMetrics.appGlyph,
                        icon = { _ ->
                            val shortcut = view.shortcut
                            if (shortcut != null) {
                                ShortcutTileIcon(
                                    shortcut = shortcut,
                                    shortcuts = homeShortcuts,
                                    size = HomeMetrics.appGlyph,
                                    placeholder = { IconPlate(size = HomeMetrics.appGlyph) },
                                )
                            } else {
                                AppIcon(
                                    app = view.app,
                                    icons = icons,
                                    iconStyleKey = iconStyleKey,
                                    size = HomeMetrics.appGlyph,
                                    placeholderModifier = Modifier.align(Alignment.Center),
                                )
                            }
                        },
                    )
                    is HomeTileView.Folder -> V2FolderTile(
                        apps = view.previewMembers.map { member ->
                            { _ ->
                                FolderPreviewSlotContent(
                                    member = member,
                                    icons = icons,
                                    iconStyleKey = iconStyleKey,
                                    size = HomeMetrics.folderMiniGlyph * folderTileShrink(iconSize),
                                )
                            }
                        },
                        size = V2FolderSize.OneByOne,
                        showMore = view.memberApps.size > view.previewMembers.size ||
                            view.previewMembers.any { member -> member == null },
                        tileSize = iconSize,
                        shape = iconShape,
                    )
                }
            }
            chrome()
            when (view) {
                is HomeTileView.App -> view.app?.let { installed ->
                    TileAppBadge(
                        app = installed,
                        badgeCount = badgeCount,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
                is HomeTileView.Folder -> TileFolderBadge(
                    members = view.memberApps,
                    badgeCount = badgeCount,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        if (showLabels) {
            Spacer(modifier = Modifier.height(HomeMetrics.labelGap))
            // Over the wallpaper a label takes the wallpaper's ink and halo; inside an open
            // folder it sits on the card and takes the card's ink.
            Text(
                text = label,
                style = if (onCard) typography.iconLabel else typography.iconLabel.copy(shadow = ink.halo.toShadow(density)),
                color = if (onCard) LauncherTheme.colors.text2 else ink.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun AppIcon(
    app: InstalledApp?,
    icons: HomeIcons,
    iconStyleKey: Any,
    size: Dp,
    placeholderModifier: Modifier = Modifier,
) {
    if (app == null) {
        IconPlate(size = size, modifier = placeholderModifier)
        return
    }
    AsyncIcon(
        key = app.id to iconStyleKey,
        size = size,
        load = { sizePx -> icons.load(app, sizePx) },
        cached = { sizePx -> icons.cached(app, sizePx) },
        lastShown = { icons.lastShown(app) },
        placeholder = { IconPlate(size = size) },
    )
}

@Composable
private fun FolderPreviewSlotContent(
    member: InstalledApp?,
    icons: HomeIcons,
    iconStyleKey: Any,
    size: Dp,
) {
    if (member == null) {
        IconPlate(size = size)
        return
    }
    AsyncIcon(
        key = "folder:" + member.id to iconStyleKey,
        size = size,
        load = { sizePx -> icons.load(member, sizePx) },
        cached = { sizePx -> icons.cached(member, sizePx) },
        lastShown = { icons.lastShown(member) },
        placeholder = { IconPlate(size = size) },
    )
}

@Composable
private fun IconPlate(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(LauncherTheme.shapes.chip)
            .background(LauncherTheme.colors.tile2),
    )
}

@Composable
private fun TileAppBadge(app: InstalledApp, badgeCount: (InstalledApp) -> Int, modifier: Modifier = Modifier) {
    IconBadge(count = badgeCount(app), modifier = modifier)
}

@Composable
private fun TileFolderBadge(
    members: List<InstalledApp>,
    badgeCount: (InstalledApp) -> Int,
    modifier: Modifier = Modifier,
) {
    val total = members.sumOf { app -> badgeCount(app) }
    IconBadge(count = total, modifier = modifier)
}

/** Mutable holder for an item's latest layout coordinates, read only from the drag callbacks. */
internal class ItemCoordinates {
    var value: LayoutCoordinates? = null
}

@Composable
private fun tileInteraction(
    coordinates: ItemCoordinates,
    interactions: MutableInteractionSource,
    dragKey: Any,
    enabled: Boolean,
    onClick: () -> Unit,
    onDragStart: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onBounds: (Rect) -> Unit,
): Modifier {
    if (!enabled) return Modifier
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val haptic = LocalHapticFeedback.current
    val currentOnBounds by rememberUpdatedState(onBounds)
    val pinnableContainer = LocalPinnableContainer.current
    val dragModifier = Modifier
        .onGloballyPositioned { layout ->
            coordinates.value = layout
            currentOnBounds(layout.boundsInWindow())
        }
        .pointerInput(dragKey) {
            val owner = DragGestureOwner()
            var pinned: PinnableContainer.PinnedHandle? = null
            fun releasePin() {
                pinned?.release()
                pinned = null
            }
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    // Through the layout: edit mode zooms the page, and local is unzoomed.
                    val window = coordinates.value?.localToWindow(local) ?: local
                    val handle = pinnableContainer?.pin()
                    if (owner.onDragStart(currentOnDragStart(window))) {
                        pinned = handle
                        haptic.performV2Haptic(V2HapticType.Lift)
                    } else {
                        handle?.release()
                    }
                },
                onDrag = { change, _ ->
                    if (owner.ownsDrag) {
                        change.consume()
                        currentOnDrag(coordinates.value?.localToWindow(change.position) ?: change.position)
                    }
                },
                onDragEnd = {
                    val owned = owner.onDragEnd()
                    try {
                        if (owned) currentOnDragEnd()
                    } finally {
                        releasePin()
                    }
                },
                onDragCancel = {
                    val owned = owner.onDragCancel()
                    try {
                        if (owned) currentOnDragCancel()
                    } finally {
                        releasePin()
                    }
                },
            )
        }
    val clickModifier = Modifier.clickable(
        interactionSource = interactions,
        // The shrink answers a press; the icon draws the keyboard's focus ring.
        indication = null,
        role = Role.Button,
        onClick = { currentOnClick() },
    )
    // The drag is innermost, so it takes the release of a held tile before the click can: a long
    // press let go without moving would otherwise also open the app.
    return clickModifier.then(dragModifier)
}

/**
 * Calls the top-level [AnimatedVisibility] from a scope that has no Column/Row receiver, so the
 * edit chrome does not resolve Compose's ColumnScope/RowScope extension by accident.
 */
@Composable
private fun EditChromeVisibility(
    visible: Boolean,
    enter: EnterTransition,
    exit: ExitTransition,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible = visible, enter = enter, exit = exit, modifier = modifier) {
        content()
    }
}
