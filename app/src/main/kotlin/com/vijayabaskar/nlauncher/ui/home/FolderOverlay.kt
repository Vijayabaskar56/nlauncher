package com.vijayabaskar.nlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.uikit.R as KitR
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2FolderMoreMark
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2PullDismissState
import com.vijayabaskar.nlauncher.ui.components.v2PullToDismiss
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.components.v2ModalFocus

/** As many as a large folder's tile has, so opening one only spreads its rows. */
private const val FOLDER_COLUMNS = 3

/**
 * The open folder card: a solid card anchored near the bottom, scrolling past 60% of the height. It
 * holds the title, which its pencil renames, the app count and a grid of the folder's installed apps.
 *
 * [motion] draws it growing out of the folder's tile and back into it, app by app, while it is laid
 * out at rest all along.
 *
 * With [onDismiss], a close button sits in the header. A pull down started anywhere on the card (its
 * grid hands over once scrolled to the top) follows the finger, and past its distance calls
 * [onPulledClosed] and leaves the card where the finger let go, to close from there. A name being
 * typed is kept however the card goes away, as soon as it is no longer [open].
 */
@Composable
internal fun FolderCard(
    folder: HomeFolder,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    metrics: HomeCellMetrics,
    showLabels: Boolean,
    onLaunch: (InstalledApp) -> Unit,
    onRename: (String?) -> Unit,
    onMemberDragStart: (DragReplica, windowPosition: Offset) -> Boolean,
    onMemberDragMove: (Offset) -> Unit,
    onMemberDragEnd: () -> Unit,
    onMemberDragCancel: () -> Unit,
    onCardBounds: (Rect?) -> Unit,
    motion: FolderCardMotion,
    dragState: HomeDragState,
    itemMotions: HomeItemMotions? = null,
    memberActionsFor: (HomeTile, HomeItemKey) -> HomeTileActions = { _, _ -> HomeTileActions() },
    modifier: Modifier = Modifier,
    onOpenFrom: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    open: Boolean = true,
    backEnabled: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    onPulledClosed: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val folderDefault = stringResource(R.string.home_folder_default)
    val renameLabel = stringResource(R.string.home_folder_rename)
    val doneLabel = stringResource(R.string.home_folder_done)
    val animationsDisabled = rememberAnimationsDisabled()
    val closeLabel = stringResource(KitR.string.v2_close)
    val pull = remember(folder.id) { V2PullDismissState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isEditing by rememberSaveable(folder.id) { mutableStateOf(false) }
    var draft by rememberSaveable(folder.id) { mutableStateOf(folder.title.orEmpty()) }

    fun commitRename() {
        if (!isEditing) return
        val trimmed = draft.trim()
        onRename(trimmed.ifEmpty { null })
        isEditing = false
        focusManager.clearFocus()
    }

    BackHandler(enabled = backEnabled && isEditing) { commitRename() }

    // Only Done and Back may clear a name: an empty field on the way out is more likely a name half retyped.
    val keepName by rememberUpdatedState { if (draft.isNotBlank()) commitRename() else isEditing = false }
    LaunchedEffect(open) {
        // Opened again before a pulled card had closed: it comes back to its place.
        if (open) pull.settle(scope, animationsDisabled) else keepName()
    }
    DisposableEffect(folder.id) {
        onDispose {
            keepName()
            onCardBounds(null)
        }
    }

    LaunchedEffect(isEditing) {
        if (isEditing) focusRequester.requestFocus()
    }

    val memberGestureHandlers = HomeTileGestureHandlers(
        onDragStart = onMemberDragStart,
        onDragMove = onMemberDragMove,
        onDragEnd = onMemberDragEnd,
        onDragCancel = onMemberDragCancel,
        actionsFor = memberActionsFor,
    )

    val members = visibleFolderMembers(folder, apps, hiddenApps)
    BoxWithConstraints(modifier = modifier.fillMaxSize().imePadding()) {
        val cardWidth = minOf(HomeMetrics.folderCardWidth, maxWidth - V2Spacing.pageMargin * 2)
        val cardMaxHeight = maxHeight * HomeMetrics.folderMaxHeightFraction
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = HomeMetrics.folderBottomInset),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .onGloballyPositioned { coordinates -> onCardBounds(coordinates.boundsInWindow()) }
                    .onSizeChanged { size -> pull.extentPx = size.height.toFloat() }
                    .then(
                        if (onDismiss != null) {
                            Modifier.v2PullToDismiss(state = pull, enabled = open && !isEditing, onDismiss = onPulledClosed)
                        } else {
                            Modifier
                        },
                    ),
            ) {
            Box(
                modifier = Modifier
                    .testTag("folder_card")
                    .v2ModalFocus(open = open, onlyFromKeys = true)
                    .graphicsLayer {
                        with(motion) { arriveWithoutTile() }
                        translationY = pull.offsetPx
                    }
                    .onPlaced { card -> motion.card = card }
                    .folderCardPlate(motion, LauncherTheme.shapes.widget)
                    .width(cardWidth)
                    .heightIn(max = cardMaxHeight),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        // Inside the scroll, whose edge would otherwise cut the apps on their way in.
                        .padding(
                            start = HomeMetrics.folderCardPadding,
                            top = HomeMetrics.folderCardPadding,
                            end = HomeMetrics.folderCardPadding,
                            bottom = HomeMetrics.folderCardBottomPadding,
                        ),
                    verticalArrangement = Arrangement.spacedBy(HomeMetrics.folderGap),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = HomeMetrics.folderTitleMinHeight)
                            .graphicsLayer { alpha = motion.detail },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HomeMetrics.folderHeadGap),
                    ) {
                        if (isEditing) {
                            BasicTextField(
                                value = draft,
                                onValueChange = { value -> draft = value },
                                singleLine = true,
                                textStyle = typography.folderTitle.copy(color = colors.text),
                                cursorBrush = SolidColor(colors.text),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { commitRename() }),
                                decorationBox = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (draft.isEmpty()) {
                                            Text(
                                                text = renameLabel,
                                                style = typography.folderTitle,
                                                color = colors.text2,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                                    .semantics { contentDescription = renameLabel },
                            )
                            Spacer(modifier = Modifier.width(HomeMetrics.folderChipGap))
                            V2ActionButton(label = doneLabel, onClick = ::commitRename, compact = true)
                        } else {
                            val title = folder.title?.takeIf { it.isNotBlank() } ?: folderDefault
                            val startEditing = {
                                draft = folder.title.orEmpty()
                                isEditing = true
                            }
                            Row(
                                modifier = Modifier
                                    .heightIn(min = V2Spacing.touchTarget)
                                    .v2PressScale()
                                    .clickable(
                                        interactionSource = null,
                                        indication = V2FocusRing(LauncherTheme.shapes.chip),
                                        role = Role.Button,
                                        onClickLabel = renameLabel,
                                        onClick = startEditing,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(HomeMetrics.folderHeadGap),
                            ) {
                                Text(
                                    text = title,
                                    style = typography.folderTitle,
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                V2Icon(V2Glyphs.Edit, V2Spacing.markSize, colors.text2)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = pluralStringResource(R.plurals.home_folder_count, members.size, members.size),
                                style = typography.section,
                                color = colors.text2,
                                maxLines = 1,
                            )
                            if (onDismiss != null) {
                                V2IconButton(V2Glyphs.Close, closeLabel, onDismiss, glyphSize = V2Spacing.markSize)
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(HomeMetrics.folderGap)) {
                        for ((rowIndex, row) in members.chunked(FOLDER_COLUMNS).withIndex()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                for (column in 0 until FOLDER_COLUMNS) {
                                    val app = row.getOrNull(column)
                                    if (app == null) {
                                        Spacer(modifier = Modifier.width(V2Spacing.appCircle + V2Spacing.stackGap))
                                    } else {
                                        val index = rowIndex * FOLDER_COLUMNS + column
                                        Box(modifier = Modifier.width(V2Spacing.appCircle + V2Spacing.stackGap)) {
                                            FolderMemberTile(
                                                place = remember(motion, index, members.size) { FolderCardPlace(motion, index, members.size) },
                                                app = app,
                                                icons = icons,
                                                iconStyleKey = iconStyleKey,
                                                badgeCount = badgeCount,
                                                onLaunch = onLaunch,
                                                onOpenFrom = { rect -> onOpenFrom(HomeItemKey.App(app.id), rect) },
                                                gestureHandlers = memberGestureHandlers,
                                                dragState = dragState,
                                                modifier = Modifier.itemMotion(itemMotions, HomeItemKey.App(app.id)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (motion.look.large && members.size > folderPreviewCount(members.size, large = true)) {
                    LeavingMoreMark(motion)
                }
            }
            }
        }
    }
}

/** The tile's "more" mark, which the card has no place for: it goes as the apps behind it come out. */
@Composable
private fun LeavingMoreMark(motion: FolderCardMotion) {
    val grid = motion.look.grid
    val slot = grid.slotCentre(grid.slots - 1)
    Box(
        modifier = Modifier
            .offset(x = slot.x - grid.cell / 2, y = slot.y - grid.cell / 2)
            .size(grid.cell)
            .graphicsLayer { alpha = if (motion.plate() == null) 0f else 1f - motion.fraction },
        contentAlignment = Alignment.Center,
    ) {
        V2FolderMoreMark()
    }
}

@Composable
private fun FolderMemberTile(
    place: FolderCardPlace,
    app: InstalledApp,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    onLaunch: (InstalledApp) -> Unit,
    onOpenFrom: (Rect) -> Unit,
    gestureHandlers: HomeTileGestureHandlers,
    dragState: HomeDragState,
    modifier: Modifier = Modifier,
) {
    val tile = remember(app.id) {
        HomeTile(
            kind = TileKind.App,
            page = HomeTile.DOCK_PAGE,
            x = 0,
            y = 0,
            appId = app.id,
        )
    }
    HomeTileCell(
        view = HomeTileView.App(tile = tile, app = app),
        icons = icons,
        iconStyleKey = iconStyleKey,
        badgeCount = badgeCount,
        iconSize = V2Spacing.appCircle,
        showLabels = true,
        onLaunch = onLaunch,
        onOpenFolder = {},
        gestureHandlers = gestureHandlers,
        modifier = modifier,
        onOpenFrom = onOpenFrom,
        onCard = true,
        dragState = dragState,
        cardPlace = place,
    )
}
