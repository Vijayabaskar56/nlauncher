package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.ui.components.v2FolderGrid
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
        /** It holds more apps than its tile shows. */
        val hasMore: Boolean,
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
        val members = if (apps == null) null else visibleFolderMembers(folder, apps, hiddenApps)
        if (members != null && members.isEmpty()) return null
        val count = members?.size ?: folder.appIds.size
        val shown = folderPreviewCount(count, tile.isLargeFolder)
        HomeTileView.Folder(
            tile = tile,
            folder = folder,
            previewMembers = members?.take(shown) ?: List(shown) { null },
            memberApps = members.orEmpty(),
            hasMore = count > shown,
        )
    }
}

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
 * One app or folder tile: a glass app circle (or folder tile) at [iconSize], optional label,
 * notification badge, tap and long-press drag. In edit mode it also draws its remove badge and
 * selected frame. The cell fills whatever bounds the page layout gives it: one cell, or a large
 * folder's four. [onCard] tiles sit in an open folder's card instead of on the wallpaper, and
 * [cardPlace] brings them there from the folder's tile, which leaves its icon to them for as long as
 * [folderMotion] says so.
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
    // A large folder's members launch straight from their tile slot; null keeps the whole tile
    // opening the folder instead. `rect` is that slot's window bounds.
    onLaunchMemberFrom: ((InstalledApp, Rect?) -> Unit)? = null,
    dragState: HomeDragState? = null,
    folderMotion: FolderMotion? = null,
    cardPlace: FolderCardPlace? = null,
    dockIconSize: Dp = iconSize,
) {
    val app = (view as? HomeTileView.App)?.app
    val pinnedShortcut = (view as? HomeTileView.App)?.shortcut
    val homeShortcuts = LocalHomeShortcuts.current
    val folder = (view as? HomeTileView.Folder)?.folder
    val landing = LocalHomeLanding.current
    val label = view.label()
    val enabled = view !is HomeTileView.App || app != null || pinnedShortcut != null
    val launchClick: (Rect?) -> Unit = when (view) {
        is HomeTileView.App -> { icon ->
            app?.let(onLaunch) ?: pinnedShortcut?.let { shortcut -> homeShortcuts.launch(shortcut, icon) }
        }
        is HomeTileView.Folder -> { { onOpenFolder(view.folder) } }
    }
    val coordinates = remember { ItemCoordinates() }
    val iconCoordinates = remember { ItemCoordinates() }
    val circleAtRest = remember { ItemCoordinates() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val clickAction: () -> Unit = {
        if (editing) {
            onSelect?.invoke()
        } else {
            val icon = iconCoordinates.value?.takeIf { coordinates -> coordinates.isAttached }?.let { coordinates -> coordinates.itemPlace().bounds }
            if (icon != null) onOpenFrom(icon)
            launchClick(icon)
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

    val startDrag: (Offset) -> Boolean = { windowPosition ->
        val place = coordinates.value?.itemPlace()
        place != null && gestureHandlers.onDragStart(
            DragReplica(
                key = view.key,
                label = label,
                place = place,
                spanX = view.tile.spanX,
                spanY = view.tile.spanY,
                dockScale = dockIconSize / iconSize,
            ) { replicaOnCard, lift ->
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
    }
    val folderView = view as? HomeTileView.Folder
    val launchMember = onLaunchMemberFrom
    val folderSemanticsLabel = if (folderView != null) {
        val count = folderView.memberApps.size.takeIf { it > 0 } ?: folderView.folder.appIds.size
        pluralStringResource(R.plurals.home_folder_semantics, count, label, count)
    } else {
        label
    }
    // Direct slot launches need each slot's own 48 dp target; dense grids keep the whole tile as
    // one folder target.
    val directFolderSlots = folderView != null && launchMember != null && folderView.tile.isLargeFolder &&
        !onCard && !editing && v2FolderGrid(folderSize(true), iconSize).canUseSlotTargets
    // A large folder's icons are each their own tap target; tapping the plate between them opens
    // the folder through the tile's own interaction layer.
    val folderSlotModifiers: List<Modifier> = if (directFolderSlots) {
        val count = folderView.previewMembers.size
        val modifiers = arrayOfNulls<Modifier>(count)
        for (index in 0 until count) {
            val member = folderView.previewMembers[index] ?: continue
            key(index) {
                val memberKey = HomeItemKey.App(member.id)
                modifiers[index] = Modifier
                    .graphicsLayer {
                        val scale = landing?.iconScale(memberKey) ?: 1f
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(
                        folderMemberSlotInteraction(
                            app = member,
                            dragKey = view.key,
                            cellCoordinates = coordinates,
                            onLaunchMemberFrom = launchMember,
                            onDragStart = startDrag,
                            onDrag = gestureHandlers.onDragMove,
                            onDragEnd = gestureHandlers.onDragEnd,
                            onDragCancel = gestureHandlers.onDragCancel,
                        ),
                    )
            }
        }
        modifiers.map { it ?: Modifier }
    } else {
        emptyList()
    }
    val slotModifier: (Int) -> Modifier = { index -> folderSlotModifiers.getOrElse(index) { Modifier } }

    // The tap layer fills the whole cell, so the icon shows the focus it takes.
    val interactions = remember { MutableInteractionSource() }
    val interactionModifier = tileInteraction(
        coordinates = coordinates,
        interactions = interactions,
        dragKey = view.key,
        enabled = enabled,
        onClick = clickAction,
        onDragStart = startDrag,
        onDrag = gestureHandlers.onDragMove,
        onDragEnd = gestureHandlers.onDragEnd,
        onDragCancel = gestureHandlers.onDragCancel,
        onBounds = onBounds,
    )

    val animationsDisabled = rememberAnimationsDisabled()
    // With per-slot buttons inside it, the folder is an accessible container so its node and the
    // slots nest instead of two overlapping sibling buttons.
    val folderContainerSemantics = if (enabled && directFolderSlots) {
        Modifier.semantics {
            contentDescription = folderSemanticsLabel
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
    val tileSemantics = if (enabled) {
        if (directFolderSlots) {
            Modifier.clearAndSetSemantics {}
        } else {
            Modifier.clearAndSetSemantics {
                if (folderSemanticsLabel.isNotEmpty()) contentDescription = folderSemanticsLabel
                role = Role.Button
                onClick {
                    clickAction()
                    true
                }
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
            }
        }
    } else {
        Modifier
    }

    // Until its copy has landed the drag overlay draws this tile; the cell keeps only a dotted
    // outline while the finger is down, so there is never a second copy at the origin. Derived, so
    // a lift recomposes the lifted tile and not every tile on Home.
    val held by remember(dragState, view.key) { computedStateOf { dragState?.replica?.key == view.key } }
    // This tile would take the held app in: a folder's plate grows behind it.
    val taking by remember(dragState, view.key) {
        computedStateOf { (dragState?.outcome as? DropOutcome.Accepted)?.joins == view.key }
    }
    val folderIntent = animateFloatAsState(
        targetValue = if (taking) 1f else 0f,
        animationSpec = if (animationsDisabled) snap() else V2Motion.fast(),
        label = "folderIntent",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .v2PressScale(enabled = enabled)
            .then(folderContainerSemantics),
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
            modifier = Modifier.graphicsLayer { alpha = if (held || dragState?.litKey?.invoke() == view.key) 0f else 1f },
            slotModifier = slotModifier,
            slotTargets = directFolderSlots,
            iconModifier = Modifier
                .then(
                    if (cardPlace != null) {
                        // Outside the layer, so it is where the circle rests and not where it is drawn.
                        Modifier
                            .onPlaced { circle -> circleAtRest.value = circle }
                            .graphicsLayer {
                                with(cardPlace.motion) { leaveSlot(cardPlace.index, cardPlace.count, circleAtRest.value, rtl) }
                            }
                    } else {
                        Modifier
                    },
                )
                .onPlaced { icon ->
                    iconCoordinates.value = icon
                    if (folder != null) folderMotion?.onTilePlaced(folder.id, icon)
                }
                .then(
                    if (folder != null && folderMotion != null) {
                        Modifier.graphicsLayer { alpha = if (folderMotion.standsFor(folder.id)) 0f else 1f }
                    } else {
                        Modifier
                    },
                )
                .folderPlate(if (folder != null) view.iconShape() else homeFolderShape()) { folderIntent.value }
                .indication(interactions, V2FocusRing(view.iconShape()))
                .graphicsLayer {
                    val scale = landing?.iconScale(view.key) ?: 1f
                    scaleX = scale
                    scaleY = scale
                },
            labelModifier = if (cardPlace != null) {
                Modifier.graphicsLayer {
                    with(cardPlace.motion) { labelUnderCircle(cardPlace.index, cardPlace.count, circleAtRest.value, rtl) }
                }
            } else {
                Modifier
            },
        ) {
            // The lifted copy has no edit chrome, so the chrome fades back in once it has landed.
            EditChromeVisibility(visible = editing && selected && !held, animationsDisabled) {
                V2SelectedTileFrame(modifier = Modifier.size(iconSize), shape = view.iconShape())
            }
            val badge = tileRemoveBadge(isCircle = view is HomeTileView.App, shapeSize = iconSize)
            EditChromeVisibility(
                visible = editing && onRemove != null && !held,
                animationsDisabled = animationsDisabled,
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

/** The name under the tile; empty until its app is known. */
@Composable
internal fun HomeTileView.label(): String = when (this) {
    is HomeTileView.App -> app?.label ?: shortcut?.label.orEmpty()
    is HomeTileView.Folder -> folder.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.home_folder_default)
}

@Composable
private fun HomeTileView.iconShape(): Shape = if (this is HomeTileView.Folder) homeFolderShape(tile.isLargeFolder) else CircleShape

/**
 * What a tile looks like: its circle or folder, its badge and its label. The page, the dock, an open
 * folder ([onCard]) and the drag overlay all draw this one face, so lifting a tile only raises it.
 * The previews in Settings draw it too.
 * [lift] casts the held item's shadow under the icon; [iconModifier] draws behind the icon alone and
 * [chrome] sits on it in edit mode.
 */
@Composable
internal fun HomeTileFace(
    view: HomeTileView,
    label: String,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    iconSize: Dp,
    showLabels: Boolean,
    onCard: Boolean,
    modifier: Modifier = Modifier,
    slotModifier: (Int) -> Modifier = { Modifier },
    slotTargets: Boolean = false,
    iconModifier: Modifier = Modifier,
    labelModifier: Modifier = Modifier,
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
                        // The icon brings its own plate, in the shape the user chose.
                        surface = V2AppCircleSurface.None,
                        size = iconSize,
                        iconSize = iconSize,
                        icon = { _ ->
                            val shortcut = view.shortcut
                            if (shortcut != null) {
                                ShortcutTileIcon(
                                    shortcut = shortcut,
                                    shortcuts = homeShortcuts,
                                    size = iconSize,
                                    placeholder = { IconPlate(size = iconSize, onCard = onCard) },
                                )
                            } else {
                                AppIcon(
                                    app = view.app,
                                    icons = if (onCard) icons.onCard else icons,
                                    iconStyleKey = iconStyleKey,
                                    size = iconSize,
                                    onCard = onCard,
                                )
                            }
                        },
                    )
                    is HomeTileView.Folder -> V2FolderTile(
                        apps = view.previewMembers.map { member ->
                            { _ ->
                                FolderPreviewSlotContent(
                                    member = member,
                                    icons = icons.onCard,
                                    iconStyleKey = iconStyleKey,
                                    size = v2FolderGrid(folderSize(view.tile.isLargeFolder), iconSize).cell,
                                )
                            }
                        },
                        size = folderSize(view.tile.isLargeFolder),
                        showMore = view.hasMore,
                        tileSize = iconSize,
                        shape = iconShape,
                        slotModifier = slotModifier,
                        slotTargets = slotTargets,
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
                modifier = labelModifier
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
    onCard: Boolean,
) {
    if (app == null) {
        IconPlate(size = size, onCard = onCard)
        return
    }
    AsyncIcon(
        key = app.id to iconStyleKey,
        size = size,
        load = { sizePx -> icons.load(app, sizePx) },
        cached = { sizePx -> icons.cached(app, sizePx) },
        lastShown = { icons.lastShown(app) },
        placeholder = { IconPlate(size = size, onCard = onCard) },
    )
}

@Composable
private fun FolderPreviewSlotContent(
    member: InstalledApp?,
    icons: HomeIcons,
    iconStyleKey: Any,
    size: Dp,
) {
    // The slot's plate shows until the icon, which has its own, covers it.
    if (member == null) return
    AsyncIcon(
        key = "folder:" + member.id to iconStyleKey,
        size = size,
        modifier = Modifier.requiredSize(size),
        load = { sizePx -> icons.load(member, sizePx) },
        cached = { sizePx -> icons.cached(member, sizePx) },
        lastShown = { icons.lastShown(member) },
    )
}

/** The bare plate of an app whose icon is still on its way. */
@Composable
private fun IconPlate(size: Dp, onCard: Boolean) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(LauncherTheme.shapes.chip)
            .background(if (onCard) LauncherTheme.colors.tile2 else LauncherTheme.colors.tile),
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

/**
 * The long-press drag on one tile or one slot of it. [gestureCoordinates] converts the local touch
 * position into window pixels; a large folder's slot has its own, while the drag it starts still
 * belongs to the folder's whole cell.
 */
@Composable
private fun rememberTileDragModifier(
    dragKey: Any,
    gestureCoordinates: ItemCoordinates,
    enabled: Boolean,
    onDragStart: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    if (!enabled) return Modifier
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val haptic = LocalHapticFeedback.current
    val pinnableContainer = LocalPinnableContainer.current
    return Modifier.pointerInput(dragKey) {
        val owner = DragGestureOwner()
        var pinned: PinnableContainer.PinnedHandle? = null
        fun releasePin() {
            pinned?.release()
            pinned = null
        }
        detectDragGesturesAfterLongPress(
            onDragStart = { local ->
                // Through the layout: edit mode zooms the page, and local is unzoomed.
                val window = gestureCoordinates.value?.localToWindow(local) ?: local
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
                    currentOnDrag(gestureCoordinates.value?.localToWindow(change.position) ?: change.position)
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
    val currentOnBounds by rememberUpdatedState(onBounds)
    val dragModifier = rememberTileDragModifier(
        dragKey = dragKey,
        gestureCoordinates = coordinates,
        enabled = enabled,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        onDragCancel = onDragCancel,
    )
    val clickModifier = Modifier.clickable(
        interactionSource = interactions,
        // The shrink answers a press; the icon draws the keyboard's focus ring.
        indication = null,
        role = Role.Button,
        onClick = { currentOnClick() },
    )
    // The drag is innermost, so it takes the release of a held tile before the click can: a long
    // press let go without moving would otherwise also open the app.
    return clickModifier
        .onGloballyPositioned { layout ->
            coordinates.value = layout
            currentOnBounds(layout.boundsInWindow())
        }
        .then(dragModifier)
}

/**
 * One member of a large folder's tile: its own tap target and accessibility node. A tap launches
 * the member from the slot's window bounds; a long press still drags the folder itself.
 */
@Composable
private fun folderMemberSlotInteraction(
    app: InstalledApp,
    dragKey: Any,
    cellCoordinates: ItemCoordinates,
    onLaunchMemberFrom: (InstalledApp, Rect?) -> Unit,
    onDragStart: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val slotCoordinates = remember { ItemCoordinates() }
    val currentOnLaunch by rememberUpdatedState(onLaunchMemberFrom)
    val currentApp by rememberUpdatedState(app)
    val launch: () -> Unit = {
        val rect = slotCoordinates.value?.takeIf { it.isAttached }?.itemPlace()?.bounds
            ?: cellCoordinates.value?.takeIf { it.isAttached }?.itemPlace()?.bounds
        currentOnLaunch(currentApp, rect)
    }
    val dragModifier = rememberTileDragModifier(
        dragKey = dragKey,
        gestureCoordinates = slotCoordinates,
        enabled = true,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        onDragCancel = onDragCancel,
    )
    val label = app.label
    return Modifier
        .onGloballyPositioned { layout -> slotCoordinates.value = layout }
        .clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClick = launch,
        )
        .then(dragModifier)
        .clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
            onClick {
                launch()
                true
            }
        }
}

