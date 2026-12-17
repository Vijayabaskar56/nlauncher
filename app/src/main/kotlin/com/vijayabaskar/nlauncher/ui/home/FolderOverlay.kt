package com.vijayabaskar.nlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherMotion
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.selectionIndication

private const val FOLDER_MAX_HEIGHT_FRACTION = 0.6f
private const val FOLDER_COLUMNS = 4

/** The dimmed backdrop behind an open folder. Tapping it closes the folder. */
@Composable
internal fun FolderScrim(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background.copy(alpha = HOME_SCRIM_ALPHA))
            .clickable(interactionSource = null, indication = null, onClick = onDismiss),
    )
}

/**
 * The open folder card: a panel centred over the scrim, at most [HomeMetrics.folderCardMaxWidth] wide and
 * scrolling past 60% of the height. It holds the renameable title row and a four-column grid of
 * the folder's installed, unhidden apps.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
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
    onMemberDragStart: (HomeItemKey, String, ImageBitmap?, Offset) -> Boolean,
    onMemberDragMove: (Offset) -> Unit,
    onMemberDragEnd: () -> Unit,
    onMemberDragCancel: () -> Unit,
    onCardBounds: (Rect?) -> Unit,
    memberActionsFor: (HomeTile, HomeItemKey) -> HomeTileActions = { _, _ -> HomeTileActions() },
    modifier: Modifier = Modifier,
    sharedTransition: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    folderMotionMs: Int = LauncherMotion.folderOpenMs,
) {
    val colors = LauncherTheme.colors
    val folderDefault = stringResource(R.string.home_folder_default)
    val renameLabel = stringResource(R.string.home_folder_rename)
    val doneLabel = stringResource(R.string.home_folder_done)
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isEditing by remember(folder.id) { mutableStateOf(false) }
    var draft by remember(folder.id) { mutableStateOf(folder.title.orEmpty()) }

    fun commitRename() {
        if (!isEditing) return
        val trimmed = draft.trim()
        onRename(trimmed.ifEmpty { null })
        isEditing = false
        focusManager.clearFocus()
    }

    BackHandler(enabled = isEditing) { commitRename() }

    DisposableEffect(folder.id) {
        onDispose { onCardBounds(null) }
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
    val sharedModifier: Modifier = if (sharedTransition != null && animatedVisibilityScope != null) {
        with(sharedTransition) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState("folder:${folder.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ ->
                    tween(durationMillis = folderMotionMs, easing = LauncherMotion.easing)
                },
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val cardWidth = minOf(HomeMetrics.folderCardMaxWidth, maxWidth - HomeMetrics.padH - HomeMetrics.padH)
        val cardMaxHeight = maxHeight * FOLDER_MAX_HEIGHT_FRACTION
        Column(
            modifier = Modifier
                .then(sharedModifier)
                .onGloballyPositioned { coordinates -> onCardBounds(coordinates.boundsInWindow()) }
                .width(cardWidth)
                .heightIn(max = cardMaxHeight)
                .clip(LauncherTheme.shapes.panel)
                .glass(LauncherTheme.shapes.panel, solid = true)
                .verticalScroll(rememberScrollState())
                .padding(HomeMetrics.padH),
            verticalArrangement = Arrangement.spacedBy(HomeMetrics.gap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isEditing) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { value -> draft = value },
                        singleLine = true,
                        textStyle = LauncherTheme.typography.cardHeader.copy(color = colors.text),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commitRename() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                    )
                    Spacer(modifier = Modifier.width(HomeMetrics.labelGap))
                    Text(
                        text = doneLabel,
                        style = LauncherTheme.typography.title,
                        color = colors.accent,
                        maxLines = 1,
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .clip(LauncherTheme.shapes.chip)
                            .clickable(
                                interactionSource = null,
                                indication = selectionIndication(),
                                role = Role.Button,
                                onClick = { commitRename() },
                            )
                            .padding(horizontal = HomeMetrics.labelGap),
                    )
                } else {
                    val title = folder.title?.takeIf { it.isNotBlank() } ?: folderDefault
                    Text(
                        text = title,
                        style = LauncherTheme.typography.cardHeader,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = MinTouchTarget)
                            .clip(LauncherTheme.shapes.chip)
                            .clickable(
                                interactionSource = null,
                                indication = selectionIndication(),
                                role = Role.Button,
                                onClickLabel = renameLabel,
                                onClick = {
                                    draft = folder.title.orEmpty()
                                    isEditing = true
                                },
                            )
                            .padding(horizontal = HomeMetrics.labelGap),
                    )
                }
            }
            val slotHeight = (metrics.iconSize + metrics.labelBlock).dp
            Column(verticalArrangement = Arrangement.spacedBy(HomeMetrics.gap)) {
                for (row in members.chunked(FOLDER_COLUMNS)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(HomeMetrics.gap),
                    ) {
                        for (column in 0 until FOLDER_COLUMNS) {
                            val app = row.getOrNull(column)
                            if (app == null) {
                                Spacer(modifier = Modifier.weight(1f).height(slotHeight))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(slotHeight),
                                ) {
                                    FolderMemberTile(
                                        app = app,
                                        icons = icons,
                                        iconStyleKey = iconStyleKey,
                                        badgeCount = badgeCount,
                                        iconSize = metrics.iconSize,
                                        showLabels = showLabels,
                                        onLaunch = onLaunch,
                                        gestureHandlers = memberGestureHandlers,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderMemberTile(
    app: InstalledApp,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    iconSize: Float,
    showLabels: Boolean,
    onLaunch: (InstalledApp) -> Unit,
    gestureHandlers: HomeTileGestureHandlers,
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
        iconSize = iconSize.dp,
        showLabels = showLabels,
        onLaunch = onLaunch,
        onOpenFolder = {},
        gestureHandlers = gestureHandlers,
    )
}
