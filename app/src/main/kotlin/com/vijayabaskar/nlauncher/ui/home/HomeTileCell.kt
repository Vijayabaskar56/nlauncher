package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherMotion
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.selectionIndication

/** What a stored tile looks like once the live app list and hidden set are applied. */
internal sealed interface HomeTileView {
    val tile: HomeTile
    val key: HomeItemKey

    class App(override val tile: HomeTile, val app: InstalledApp?) : HomeTileView {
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
): HomeTileView? = when (tile.kind) {
    TileKind.App -> {
        val appId = tile.appId?.takeIf { it.isNotBlank() } ?: return null
        if (appId in hiddenApps) return null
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
    val onDragStart: (HomeItemKey, String, ImageBitmap?, Offset) -> Boolean,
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
 * One 1x1 app or folder tile: icon (or folder preview) at [iconSize], optional label with the
 * wall label shadow, notification badge, tap and long-press drag. The cell fills whatever bounds
 * the page layout gives it.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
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
    sharedTransition: SharedTransitionScope? = null,
    sharedVisibilityScope: AnimatedVisibilityScope? = null,
    folderMotionMs: Int = LauncherMotion.folderOpenMs,
) {
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val folderDefault = stringResource(R.string.home_folder_default)
    val app = (view as? HomeTileView.App)?.app
    val folder = (view as? HomeTileView.Folder)?.folder
    val label = when (view) {
        is HomeTileView.App -> app?.label.orEmpty()
        is HomeTileView.Folder -> view.folder.title?.takeIf { it.isNotBlank() } ?: folderDefault
    }
    val enabled = view !is HomeTileView.App || app != null
    val onClick: () -> Unit = when (view) {
        is HomeTileView.App -> { { app?.let(onLaunch) } }
        is HomeTileView.Folder -> { { onOpenFolder(view.folder) } }
    }
    val iconSizePx = with(density) { iconSize.roundToPx() }
    val currentLabel by rememberUpdatedState(label)
    val coordinates = remember { TileCoordinates() }
    val tileActions = gestureHandlers.actionsFor(view.tile, view.key)
    val removeLabel = stringResource(R.string.home_drag_remove)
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

    val sharedModifier: Modifier = if (
        view is HomeTileView.Folder && sharedTransition != null && sharedVisibilityScope != null
    ) {
        with(sharedTransition) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState("folder:${view.folder.id}"),
                animatedVisibilityScope = sharedVisibilityScope,
                boundsTransform = { _, _ ->
                    tween(durationMillis = folderMotionMs, easing = LauncherMotion.easing)
                },
            )
        }
    } else {
        Modifier
    }

    val interactionModifier = tileInteraction(
        coordinates = coordinates,
        dragKey = view.key,
        enabled = enabled,
        onClick = onClick,
        onDragStart = { windowPosition ->
            val bitmap = app?.let { icons.cached(it, iconSizePx) ?: icons.lastShown(it) }
            gestureHandlers.onDragStart(view.key, currentLabel, bitmap, windowPosition)
        },
        onDrag = gestureHandlers.onDragMove,
        onDragEnd = gestureHandlers.onDragEnd,
        onDragCancel = gestureHandlers.onDragCancel,
    )

    Box(
        modifier = modifier
            .then(sharedModifier)
            .fillMaxSize()
            .then(interactionModifier)
            .semantics(mergeDescendants = true) {
                if (label.isNotEmpty()) contentDescription = label
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                when (view) {
                    is HomeTileView.App -> AppIcon(
                        app = view.app,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        size = iconSize,
                        placeholderModifier = Modifier.align(Alignment.Center),
                    )
                    is HomeTileView.Folder -> FolderPreview(
                        members = view.previewMembers,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        size = iconSize,
                    )
                }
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
                Text(
                    text = label,
                    style = LauncherTheme.typography.iconLabel.copy(
                        shadow = colors.iconLabelShadow.toShadow(density),
                    ),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                )
            }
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
private fun FolderPreview(
    members: List<InstalledApp?>,
    icons: HomeIcons,
    iconStyleKey: Any,
    size: Dp,
) {
    val colors = LauncherTheme.colors
    val previewPadding = HomeMetrics.labelGap
    val previewGap = HomeMetrics.labelGap * 0.5f
    val mini = (size - previewPadding * 2f - previewGap) / 2f

    Box(
        modifier = Modifier
            .size(size)
            .clip(LauncherTheme.shapes.panel)
            .glass(LauncherTheme.shapes.panel)
            .padding(previewPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(previewGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(previewGap)) {
                    for (column in 0 until 2) {
                        val member = members.getOrNull(row * 2 + column)
                        FolderPreviewSlot(
                            member = member,
                            hasSlot = row * 2 + column < members.size,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            size = mini,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewSlot(
    member: InstalledApp?,
    hasSlot: Boolean,
    icons: HomeIcons,
    iconStyleKey: Any,
    size: Dp,
) {
    if (!hasSlot) {
        Spacer(modifier = Modifier.size(size))
        return
    }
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
            .background(LauncherTheme.colors.selection),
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

/** Mutable holder for the tile's latest layout coordinates, read only from the drag callbacks. */
private class TileCoordinates {
    var value: LayoutCoordinates? = null
}

@Composable
private fun tileInteraction(
    coordinates: TileCoordinates,
    dragKey: Any,
    enabled: Boolean,
    onClick: () -> Unit,
    onDragStart: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    if (!enabled) return Modifier
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val haptic = LocalHapticFeedback.current
    val pinnableContainer = LocalPinnableContainer.current
    val dragModifier = Modifier
        .onGloballyPositioned { coordinates.value = it }
        .pointerInput(dragKey) {
            val owner = DragGestureOwner()
            var pinned: PinnableContainer.PinnedHandle? = null
            fun releasePin() {
                pinned?.release()
                pinned = null
            }
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    val origin = coordinates.value?.positionInWindow() ?: Offset.Zero
                    val handle = pinnableContainer?.pin()
                    if (owner.onDragStart(currentOnDragStart(origin + local))) {
                        pinned = handle
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else {
                        handle?.release()
                    }
                },
                onDrag = { change, _ ->
                    if (owner.ownsDrag) {
                        change.consume()
                        val origin = coordinates.value?.positionInWindow() ?: Offset.Zero
                        currentOnDrag(origin + change.position)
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
        interactionSource = null,
        indication = selectionIndication(),
        role = Role.Button,
        onClick = { currentOnClick() },
    )
    return dragModifier.then(clickModifier)
}
