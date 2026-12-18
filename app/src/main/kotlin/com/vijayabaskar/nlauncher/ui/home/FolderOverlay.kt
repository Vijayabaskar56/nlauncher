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
import androidx.compose.foundation.layout.PaddingValues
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
import com.vijayabaskar.nlauncher.theme.LauncherMotion
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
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
            .background(colors.scrimGlass)
            .clickable(interactionSource = null, indication = null, onClick = onDismiss),
    )
}

/**
 * The open folder card: a glass card anchored near the bottom, at most 380 dp wide and scrolling
 * past 60% of the height. It holds the renameable serif title with the edit glyph, the app count,
 * a four-column grid of the folder's installed apps and the rename action chip.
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
    val typography = LauncherTheme.typography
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, bottom = 100.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val cardWidth = minOf(380.dp, maxWidth)
        val cardMaxHeight = maxHeight * FOLDER_MAX_HEIGHT_FRACTION
        V2GlassCard(
            modifier = Modifier
                .then(sharedModifier)
                .onGloballyPositioned { coordinates -> onCardBounds(coordinates.boundsInWindow()) }
                .width(cardWidth)
                .heightIn(max = cardMaxHeight),
            shape = LauncherTheme.shapes.widget,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isEditing) {
                        BasicTextField(
                            value = draft,
                            onValueChange = { value -> draft = value },
                            singleLine = true,
                            textStyle = typography.folderTitle.copy(color = colors.text),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitRename() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = doneLabel,
                            style = typography.button,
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
                                .padding(horizontal = 8.dp),
                        )
                    } else {
                        val title = folder.title?.takeIf { it.isNotBlank() } ?: folderDefault
                        val startEditing = {
                            draft = folder.title.orEmpty()
                            isEditing = true
                        }
                        Row(
                            modifier = Modifier
                                .clip(LauncherTheme.shapes.chip)
                                .clickable(
                                    interactionSource = null,
                                    indication = selectionIndication(),
                                    role = Role.Button,
                                    onClickLabel = renameLabel,
                                    onClick = startEditing,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = title,
                                style = typography.folderTitle,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            V2Icon(V2Glyphs.Edit, 18.dp, colors.text2)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.home_folder_count, members.size),
                            style = typography.section,
                            color = colors.text2,
                            maxLines = 1,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (row in members.chunked(FOLDER_COLUMNS)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            for (column in 0 until FOLDER_COLUMNS) {
                                val app = row.getOrNull(column)
                                if (app == null) {
                                    Spacer(modifier = Modifier.width(V2Spacing.appCircle + 8.dp))
                                } else {
                                    Box(modifier = Modifier.width(V2Spacing.appCircle + 8.dp)) {
                                        FolderMemberTile(
                                            app = app,
                                            icons = icons,
                                            iconStyleKey = iconStyleKey,
                                            badgeCount = badgeCount,
                                            onLaunch = onLaunch,
                                            gestureHandlers = memberGestureHandlers,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    V2Chip(
                        label = stringResource(R.string.home_folder_rename_short),
                        onClick = {
                            draft = folder.title.orEmpty()
                            isEditing = true
                        },
                    )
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
        iconSize = V2Spacing.appCircle,
        showLabels = true,
        onLaunch = onLaunch,
        onOpenFolder = {},
        gestureHandlers = gestureHandlers,
        circleSurface = V2AppCircleSurface.OnGlass,
    )
}
