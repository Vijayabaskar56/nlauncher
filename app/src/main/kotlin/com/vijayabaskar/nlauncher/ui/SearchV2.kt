package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropLayer
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2SurfaceSpecs
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import com.vijayabaskar.nlauncher.ui.components.v2ListEnter
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val ListMargin = V2Spacing.searchMargin
private val StatusInsetDefault = V2Spacing.statusBarHeight

/**
 * The shared shell of every v2 Search screen: the dimmed backdrop, a bottom-anchored stack of
 * content above the ask pill, the pilled search field itself, an optional overlay for the A-Z
 * rail, and optional keyboard and bottom-bar slots for screenshot fixtures.
 */
@Composable
internal fun SearchSurfaceV2(
    modifier: Modifier = Modifier,
    query: String,
    mode: V2AskPillMode,
    placeholder: String,
    actionLabel: String?,
    onQueryChange: ((String) -> Unit)?,
    onEnter: () -> Unit = {},
    onGo: (() -> Unit)? = null,
    overflowActions: List<V2OverflowAction> = emptyList(),
    fieldModifier: Modifier = Modifier,
    enterContentDescription: String? = null,
    topInset: Dp = StatusInsetDefault,
    bottomMargin: Dp = 0.dp,
    bottomPadding: Dp = V2Spacing.searchPillGap,
    railWidth: Dp = 0.dp,
    horizontalInset: Dp = 0.dp,
    autoScrollKey: Any? = null,
    scrollToBottom: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
    keyboard: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    rail: (@Composable () -> Unit)? = null,
    /** Drawn right above the pill, outside the scrolling list, such as the quick-action pills; it spans the full width. */
    aboveField: (@Composable () -> Unit)? = null,
    /** Replaces [content] with a list that scrolls itself, such as a lazy list of matches. */
    lazyContent: (@Composable BoxScope.() -> Unit)? = null,
    /** Glyph buttons on the pill before ⋯ while nothing is typed; see [V2AskPill]. */
    pillActions: (@Composable (Color) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    var overflowOpen by remember { mutableStateOf(false) }
    var overflowAnchor by remember { mutableStateOf<Rect?>(null) }
    if (autoScrollKey != null && lazyContent == null) {
        // A new query or view jumps to its anchor once; after that a height change (rows or icons
        // loading) moves the list back only while it still rests there, so it never yanks a list
        // the user has scrolled.
        LaunchedEffect(autoScrollKey, scrollToBottom) {
            var anchor = if (scrollToBottom) scrollState.maxValue else 0
            scrollState.scrollTo(anchor)
            snapshotFlow { scrollState.maxValue }.collectLatest { max ->
                val target = if (scrollToBottom) max else 0
                val resting = !scrollState.isScrollInProgress && shouldKeepScrollAnchor(scrollState.value, anchor)
                if (resting && scrollState.value != target) scrollState.scrollTo(target)
                anchor = target
            }
        }
    }
    val backdrop = LocalV2Backdrop.current ?: rememberV2BackdropState()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.searchVeil),
    ) {
        V2BackdropLayer(state = backdrop, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalInset, end = horizontalInset, top = topInset, bottom = bottomMargin),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val viewportHeight = maxHeight
                    if (lazyContent != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = ListMargin, end = ListMargin + railWidth),
                        ) {
                            lazyContent()
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .heightIn(min = viewportHeight),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = ListMargin, end = ListMargin + railWidth),
                            ) {
                                content()
                            }
                        }
                    }
                    if (rail != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = ListMargin),
                        ) {
                            rail()
                        }
                    }
                }
                if (aboveField != null) aboveField()
                Spacer(Modifier.height(V2Spacing.searchPillGap))
                V2AskPill(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ListMargin),
                    mode = mode,
                    query = query,
                    placeholder = placeholder,
                    actionLabel = actionLabel,
                    onEnterClick = onEnter,
                    onOverflowClick = { overflowOpen = true },
                    onOverflowAnchor = { anchor -> overflowAnchor = anchor },
                    onQueryChange = onQueryChange,
                    onGo = onGo,
                    fieldModifier = fieldModifier,
                    enterContentDescription = enterContentDescription,
                    compact = true,
                    trailingActions = pillActions,
                )
                Spacer(Modifier.height(bottomPadding))
            }
            if (keyboard != null) {
                Box(modifier = Modifier.align(Alignment.BottomCenter)) { keyboard() }
            }
            if (bottomBar != null) {
                bottomBar()
            }
        }
        CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
            V2OverflowMenuOverlay(
                open = overflowOpen,
                anchor = overflowAnchor,
                actions = overflowActions,
                onDismiss = { overflowOpen = false },
            )
        }
    }
}

/** A v2 "All apps" surface: title, count, tag chips, a scrollable lettered list and the resting pill. */
@Composable
internal fun AllAppsSurfaceV2(
    title: String,
    countLabel: String,
    placeholder: String,
    topInset: Dp = StatusInsetDefault,
    bottomMargin: Dp = 0.dp,
    query: String = "",
    onQueryChange: ((String) -> Unit)? = null,
    fieldModifier: Modifier = Modifier,
    overflowActions: List<V2OverflowAction> = emptyList(),
    onPillClick: (() -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    horizontalInset: Dp = 0.dp,
    scrollState: ScrollState = rememberScrollState(),
    chips: @Composable () -> Unit,
    rail: @Composable () -> Unit,
    lazyContent: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    var overflowOpen by remember { mutableStateOf(false) }
    var overflowAnchor by remember { mutableStateOf<Rect?>(null) }
    val backdrop = LocalV2Backdrop.current ?: rememberV2BackdropState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.searchVeil),
    ) {
        V2BackdropLayer(state = backdrop, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalInset, end = horizontalInset, top = topInset, bottom = bottomMargin),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = ListMargin, end = ListMargin, top = V2Spacing.stackGap),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = V2Spacing.pageTitleCompactLineHeight)
                            .padding(horizontal = V2Spacing.stackGap),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        V2PageTitle(
                            title = title,
                            compact = true,
                            modifier = Modifier.weight(1f).align(Alignment.Bottom),
                        )
                        Spacer(Modifier.width(V2Spacing.stackGap))
                        Text(
                            text = countLabel.uppercase(),
                            style = typography.section,
                            color = colors.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = V2Spacing.sectionMetaMaxWidth)
                                .align(Alignment.Bottom)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Spacer(Modifier.height(V2Spacing.cardGap))
                    chips()
                    Spacer(Modifier.height(V2Spacing.stackGap))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = ListMargin),
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val viewportHeight = maxHeight
                        if (lazyContent != null) {
                            lazyContent()
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = V2Spacing.alphabetRailWidth)
                                    .verticalScroll(scrollState)
                                    .heightIn(min = viewportHeight),
                            ) {
                                content()
                            }
                        }
                        Box(modifier = Modifier.align(Alignment.CenterEnd)) { rail() }
                    }
                }
                Spacer(Modifier.height(V2Spacing.searchPillGap))
                V2AskPill(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ListMargin),
                    mode = V2AskPillMode.Resting,
                    query = query,
                    placeholder = placeholder,
                    onQueryChange = onQueryChange,
                    onOverflowClick = { overflowOpen = true },
                    onOverflowAnchor = { anchor -> overflowAnchor = anchor },
                    onPillClick = onPillClick,
                    fieldModifier = fieldModifier,
                    compact = true,
                )
            }
            if (bottomBar != null) {
                bottomBar()
            }
        }
        CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
            V2OverflowMenuOverlay(
                open = overflowOpen,
                anchor = overflowAnchor,
                actions = overflowActions,
                onDismiss = { overflowOpen = false },
            )
        }
    }
}

/** One circle-and-label action in the quick actions row. */
data class V2QuickAction(val label: String, val glyph: ImageVector)

@Composable
internal fun V2QuickActionsRow(
    actions: List<V2QuickAction>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.quickActionsHeight)
            .padding(horizontal = V2Spacing.quickActionInset),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        actions.forEach { action ->
            V2AppCircle(
                label = action.label,
                surface = V2AppCircleSurface.Glass,
                icon = { tint -> V2Icon(action.glyph, V2Spacing.appIcon, tint) },
            )
        }
    }
}

/** One app in the favourites grid: its label and its glyph or icon painter. */
data class V2GridApp(
    val label: String,
    val glyph: ImageVector? = null,
    val icon: (@Composable (Color) -> Unit)? = null,
)

private const val GridColumns = 5
private const val AllAppsGridColumns = 4
private val GridCellWidth = V2Spacing.appCircle + V2Spacing.stackGap
private val ProfileSwitchWidth = 133.dp

@Composable
internal fun V2FavouritesCard(
    kicker: String,
    apps: List<V2GridApp>,
    modifier: Modifier = Modifier,
    showProfiles: Boolean = true,
    profileOptions: List<String> = listOf("Personal", "Work"),
    selectedProfile: Int = 0,
    onProfileSelect: (Int) -> Unit = {},
    onAppClick: (V2GridApp) -> Unit = {},
    emptyTitle: String? = null,
    emptyHint: String? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    V2GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = LauncherTheme.shapes.card,
        contentPadding = PaddingValues(V2Spacing.pageMargin),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.overviewGap)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(V2Spacing.overviewHeadHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = kicker.uppercase(),
                    style = typography.section,
                    color = colors.text2,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (showProfiles) {
                    V2SegmentedControl(
                        options = profileOptions,
                        selectedIndex = selectedProfile,
                        onSelect = onProfileSelect,
                        compact = true,
                        modifier = Modifier.width(ProfileSwitchWidth),
                    )
                }
            }
            if (apps.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.overviewLabelGap)) {
                    Text(
                        text = emptyTitle ?: stringResource(R.string.launcher_favourites_empty),
                        style = typography.body,
                        color = colors.text2,
                    )
                    if (emptyHint != null) {
                        Text(
                            text = emptyHint,
                            style = typography.subtitle,
                            color = colors.text2,
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth < 360.dp) 4 else GridColumns
                    Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.overviewGap)) {
                        val enter = rememberV2EnterOnce()
                        val rows = apps.chunked(columns)
                        rows.forEachIndexed { rowIndex, rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
                            ) {
                                repeat(columns) { column ->
                                    val app = rowApps.getOrNull(column)
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (app != null) {
                                            val enterKey = "fav-${rowIndex * columns + column}-${app.label}"
                                            V2AppCircle(
                                                modifier = Modifier.v2ListEnter(
                                                    index = enter.indexFor(enterKey),
                                                    state = enter.stateFor(enterKey),
                                                ),
                                                label = app.label,
                                                surface = V2AppCircleSurface.OnGlass,
                                                size = V2Spacing.folderCircle,
                                                iconSize = V2Spacing.overviewIcon,
                                                compactLabel = true,
                                                labelGap = V2Spacing.overviewLabelGap,
                                                onClick = { onAppClick(app) },
                                                icon = { tint ->
                                                    if (app.icon != null) {
                                                        app.icon.invoke(tint)
                                                    } else if (app.glyph != null) {
                                                        V2Icon(app.glyph, V2Spacing.overviewIcon, tint)
                                                    }
                                                },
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
    }
}

/** The 36 dp glass circle holding the pencil that edits tags; one named button node. */
@Composable
internal fun V2EditTagsButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    var editModifier = modifier
        .height(V2Spacing.touchTarget)
        .v2PressScale()
        .clickable(role = Role.Button, onClick = onClick)
    if (description.isNotBlank()) {
        editModifier = editModifier.clearAndSetSemantics {
            contentDescription = description
            role = Role.Button
            onClick(label = description) {
                onClick()
                true
            }
        }
    }
    Box(modifier = editModifier, contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .height(V2Spacing.chipHeight)
                .clip(shape)
                .border(1.dp, colors.line, shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V2Icon(V2Glyphs.Edit, V2Spacing.editGlyph, colors.text)
        }
    }
}

/** The filter chips row: pills followed by the square edit button. */
@Composable
internal fun V2FilterChipsRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onEdit: () -> Unit,
    editDescription: String,
    modifier: Modifier = Modifier,
    showEdit: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                V2Chip(
                    label = label,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }
        if (showEdit) {
            Spacer(Modifier.width(V2Spacing.stackGap))
            V2EditTagsButton(onClick = onEdit, description = editDescription)
        }
    }
}

/** A letter heading row in the A-Z list: 28 high with the letter resting on its lower edge. */
@Composable
internal fun V2LetterHeader(letter: String, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.letterHeaderHeight)
            .padding(start = V2Spacing.letterHeaderStart),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = letter.uppercase(),
            style = LauncherTheme.typography.section,
            color = colors.text2,
            maxLines = 1,
        )
    }
}

/**
 * The real All apps surface: the apps in the Applications section grouped under A-Z letter
 * headings, filterable by the user's tags, with the A-Z rail jumping to each present letter.
 */
private sealed interface AllAppsEntry {
    data class Letter(val letter: String) : AllAppsEntry
    data class App(val result: LauncherResult) : AllAppsEntry
    data class Row(val results: List<LauncherResult>) : AllAppsEntry
}

private const val AllAppsRailNearbyItems = 12

private fun listEntriesFor(apps: List<LauncherResult>): List<AllAppsEntry> {
    val entries = mutableListOf<AllAppsEntry>()
    var current: String? = null
    apps.forEach { result ->
        val letter = alphabetRailLetter(result.title)
        if (letter != current) {
            current = letter
            entries += AllAppsEntry.Letter(letter)
        }
        entries += AllAppsEntry.App(result)
    }
    return entries
}

private fun gridEntriesFor(apps: List<LauncherResult>): List<AllAppsEntry> {
    val entries = mutableListOf<AllAppsEntry>()
    var current: String? = null
    var bucket = mutableListOf<LauncherResult>()
    fun flush() {
        val letter = current ?: return
        entries += AllAppsEntry.Letter(letter)
        bucket.chunked(AllAppsGridColumns).forEach { row -> entries += AllAppsEntry.Row(row) }
        bucket = mutableListOf()
    }
    apps.forEach { result ->
        val letter = alphabetRailLetter(result.title)
        if (letter != current) {
            flush()
            current = letter
        }
        bucket += result
    }
    flush()
    return entries
}

/**
 * The real All apps surface: the apps in the Applications section grouped under A-Z letter
 * headings, filterable by the user's tags, with the A-Z rail jumping to each present letter.
 */
@Composable
internal fun AllAppsScreenV2(
    apps: List<LauncherResult>,
    tags: List<String>,
    appTags: Map<String, List<String>>,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    statusBarInset: Dp? = null,
    navigationBarInset: Dp? = null,
    layout: AllAppsLayout = AllAppsLayout.List,
    overflowActions: List<V2OverflowAction> = emptyList(),
    enter: V2EnterOnce = rememberV2EnterOnce(),
) {
    val density = LocalDensity.current
    val systemBars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val statusTop = statusBarInset ?: with(density) { systemBars.getTop(this).toDp() }
    val navBottom = navigationBarInset ?: with(density) { systemBars.getBottom(this).toDp() }
    val sideInset = with(density) {
        maxOf(systemBars.getLeft(this, LayoutDirection.Ltr), systemBars.getRight(this, LayoutDirection.Ltr)).toDp()
    }
    val allLabel = stringResource(R.string.launcher_filter_all)
    val editLabel = stringResource(R.string.launcher_edit_tags)
    val labels = listOf(allLabel) + tags
    var selectedIndex by remember { mutableStateOf(0) }
    val selectedTag = labels.getOrNull(selectedIndex) ?: allLabel
    val visibleApps = remember(apps, appTags, selectedTag, allLabel) {
        val sorted = apps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, LauncherResult::title))
        if (selectedTag == allLabel) sorted else sorted.filter { result ->
            appTags[(result as? AppResult)?.app?.id].orEmpty().any { tag ->
                tag.equals(selectedTag, ignoreCase = true)
            }
        }
    }
    val railJumps = remember(visibleApps) { alphabetJumps(visibleApps.map(LauncherResult::title)) }
    val descriptions = railJumps.map { jump ->
        jump.letter.first() to stringResource(R.string.launcher_alphabet_rail_description, jump.letter)
    }.toMap()
    // Built on first use for the layout showing, so switching or filtering never pays for both.
    val listEntries by remember(visibleApps) { derivedStateOf { listEntriesFor(visibleApps) } }
    val gridEntries by remember(visibleApps) { derivedStateOf { gridEntriesFor(visibleApps) } }
    val listState = rememberLazyListState()
    val gridState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val railScrollJob = remember { mutableStateOf<Job?>(null) }
    val animationsOff = rememberAnimationsDisabled()
    var railHint by remember { mutableStateOf<String?>(null) }
    var railTouching by remember { mutableStateOf(false) }
    LaunchedEffect(railTouching, railHint) {
        if (!railTouching && railHint != null) {
            delay(600L)
            railHint = null
        }
    }
    fun selectRail(letter: Char) {
        railHint = letter.toString()
        val letterText = letter.toString()
        val entries = if (layout == AllAppsLayout.Grid) gridEntries else listEntries
        val index = entries.indexOfFirst { entry ->
            entry is AllAppsEntry.Letter && entry.letter.equals(letterText, ignoreCase = true)
        }
        if (index < 0) return
        val targetState = if (layout == AllAppsLayout.Grid) gridState else listState
        railScrollJob.value?.cancel()
        railScrollJob.value = scope.launch {
            val nearby = kotlin.math.abs(index - targetState.firstVisibleItemIndex) <= AllAppsRailNearbyItems
            if (nearby && !animationsOff) {
                targetState.animateScrollToItem(index)
            } else {
                targetState.scrollToItem(index)
            }
        }
    }
    val placementSpec = V2Motion.itemPlacementSpring
    AllAppsSurfaceV2(
        title = stringResource(R.string.launcher_title_all_apps),
        countLabel = pluralStringResource(R.plurals.launcher_all_apps_count, visibleApps.size, visibleApps.size),
        placeholder = stringResource(R.string.launcher_search_placeholder_all_apps),
        topInset = statusTop,
        bottomMargin = navBottom,
        horizontalInset = sideInset,
        overflowActions = overflowActions,
        onPillClick = onOpenSearch,
        chips = {
            V2FilterChipsRow(
                labels = labels,
                selectedIndex = selectedIndex,
                onSelect = { index -> selectedIndex = index },
                onEdit = onEditTags,
                editDescription = editLabel,
            )
        },
        rail = {
            V2AZRail(
                activeLetter = railHint?.firstOrNull(),
                showBubble = railTouching,
                letters = railJumps.map { jump -> jump.letter.first() },
                letterDescription = { letter -> descriptions[letter].orEmpty() },
                onSelect = ::selectRail,
                onTouchChange = { touching -> railTouching = touching },
            )
        },
        lazyContent = {
            if (visibleApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(
                            if (selectedIndex == 0) R.string.launcher_all_apps_none else R.string.launcher_all_apps_empty,
                        ),
                        style = LauncherTheme.typography.body,
                        color = LauncherTheme.colors.text2,
                    )
                }
            } else {
            Crossfade(
                targetState = layout,
                animationSpec = V2SurfaceSpecs.enter(animationsOff),
                label = "allAppsLayout",
            ) { shownLayout ->
                val state = if (shownLayout == AllAppsLayout.Grid) gridState else listState
                val entries = if (shownLayout == AllAppsLayout.Grid) gridEntries else listEntries
                LazyColumn(
                    state = state,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = V2Spacing.alphabetRailWidth),
                    contentPadding = PaddingValues(bottom = V2Spacing.searchGap),
                ) {
                    items(
                        count = entries.size,
                        key = { index ->
                            when (val entry = entries[index]) {
                                is AllAppsEntry.Letter -> "letter-${entry.letter}"
                                is AllAppsEntry.App -> entry.result.id
                                is AllAppsEntry.Row -> "grid-row-${entry.results.first().id}"
                            }
                        },
                        contentType = { index ->
                            when (entries[index]) {
                                is AllAppsEntry.Letter -> 0
                                is AllAppsEntry.App -> 1
                                is AllAppsEntry.Row -> 2
                            }
                        },
                    ) { index ->
                        when (val entry = entries[index]) {
                            is AllAppsEntry.Letter -> V2LetterHeader(
                                entry.letter,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(placementSpec = placementSpec),
                            )
                            is AllAppsEntry.App -> {
                                val result = entry.result
                                val enterKey = result.id
                                ProductionResultRow(
                                    result = result,
                                    isHighlighted = false,
                                    topHit = false,
                                    icons = icons,
                                    iconStyleKey = iconStyleKey,
                                    badgeCount = badgeCount(result),
                                    onLaunch = onLaunch,
                                    onShowActions = onShowActions,
                                    modifier = Modifier
                                        .animateItem(placementSpec = placementSpec)
                                        .v2ListEnter(
                                            index = enter.indexFor(enterKey),
                                            state = enter.stateFor(enterKey),
                                        ),
                                )
                            }
                            is AllAppsEntry.Row -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = V2Spacing.gridGap)
                                    .animateItem(placementSpec = placementSpec),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                entry.results.forEach { result ->
                                    val enterKey = result.id
                                    Box(
                                        modifier = Modifier
                                            .width(GridCellWidth)
                                            .v2ListEnter(
                                                index = enter.indexFor(enterKey),
                                                state = enter.stateFor(enterKey),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AllAppsGridCell(
                                            result = result,
                                            icons = icons,
                                            iconStyleKey = iconStyleKey,
                                            badgeCount = badgeCount(result),
                                            onLaunch = onLaunch,
                                            onShowActions = onShowActions,
                                        )
                                    }
                                }
                                repeat(AllAppsGridColumns - entry.results.size) {
                                    Spacer(Modifier.width(GridCellWidth))
                                }
                            }
                        }
                    }
                }
            }
            }
        },
    ) {}
}

/** One app circle in the All apps grid: tap launches, long press opens the actions sheet. */
@Composable
private fun AllAppsGridCell(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val liftState = rememberV2LiftState()
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    var liftJob by remember { mutableStateOf<Job?>(null) }
    Box(
        modifier = modifier
            .v2Lift(liftState, LauncherTheme.shapes.card)
            .v2PressScale()
            .clip(LauncherTheme.shapes.card)
            .combinedClickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClickLabel = openLabel,
                onLongClickLabel = actionsLabel,
                onLongClick = {
                    liftJob?.cancel()
                    liftJob = scope.launch {
                        liftState.animateLifted(true, animationsDisabled)
                        onShowActions(result)
                        liftState.animateLifted(false, animationsDisabled)
                    }
                },
                onClick = { onLaunch(result) },
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(actionsLabel) {
                        onShowActions(result)
                        true
                    },
                )
            },
    ) {
        V2AppCircle(
            label = result.title,
            surface = V2AppCircleSurface.Glass,
            size = V2Spacing.appCircle,
            iconSize = V2Spacing.appIcon,
            badge = if (badgeCount > 0) {
                { IconBadge(count = badgeCount) }
            } else {
                null
            },
        ) { _ ->
            ProductionRowIcon(
                result = result,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = 0,
            )
        }
    }
}

/**
 * The real tags overview: the user's favourite apps (or one tag's apps) as circles in a glass
 * card, with the filter chips row built from Favourites and the app's existing tags.
 */
@Composable
internal fun SearchTagsScreenV2(
    favorites: List<LauncherResult>,
    tagApps: Map<String, List<LauncherResult>>,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    showEditTags: Boolean = true,
    query: String = "",
    onQueryChange: ((String) -> Unit)? = null,
    statusBarInset: Dp? = null,
    navigationBarInset: Dp? = null,
    imeInset: Dp? = null,
    focusReady: Boolean = true,
    overflowActions: List<V2OverflowAction> = emptyList(),
) {
    val density = LocalDensity.current
    val systemBars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val statusTop = statusBarInset ?: with(density) { systemBars.getTop(this).toDp() }
    val imeBottom = imeInset ?: with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val navBottom = navigationBarInset ?: with(density) { systemBars.getBottom(this).toDp() }
    val sideInset = with(density) {
        maxOf(systemBars.getLeft(this, LayoutDirection.Ltr), systemBars.getRight(this, LayoutDirection.Ltr)).toDp()
    }
    val bottomMargin = maxOf(imeBottom, navBottom)
    val bottomPadding = if (imeBottom > 0.dp) V2Spacing.searchPillGap else 0.dp
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val window = LocalActivity.current?.window
    LaunchedEffect(focusReady) {
        if (!focusReady || onQueryChange == null || view.isInEditMode) return@LaunchedEffect
        focusRequester.requestFocus()
        window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.ime()) }
    }
    val favoritesLabel = stringResource(R.string.launcher_section_favorites)
    val editLabel = stringResource(R.string.launcher_edit_tags)
    val labels = listOf(favoritesLabel) + tagApps.keys
    var selectedIndex by remember { mutableStateOf(0) }
    val shown = if (selectedIndex == 0) favorites else tagApps[labels.getOrNull(selectedIndex)].orEmpty()
    val pillMode = if (query.isEmpty()) V2AskPillMode.Idle else V2AskPillMode.Typing
    SearchSurfaceV2(
        modifier = modifier,
        query = query,
        mode = pillMode,
        placeholder = stringResource(R.string.launcher_search_placeholder_tags),
        actionLabel = null,
        onQueryChange = onQueryChange,
        fieldModifier = Modifier.focusRequester(focusRequester),
        overflowActions = overflowActions,
        topInset = statusTop,
        bottomMargin = bottomMargin,
        bottomPadding = bottomPadding,
        horizontalInset = sideInset,
    ) {
        V2FavouritesCard(
            kicker = if (selectedIndex == 0) {
                pluralStringResource(R.plurals.launcher_favourites_card, shown.size, shown.size)
            } else {
                pluralStringResource(R.plurals.launcher_tag_card, shown.size, labels[selectedIndex], shown.size)
            },
            apps = shown.map { result ->
                V2GridApp(
                    label = result.title,
                    icon = {
                        ProductionRowIcon(
                            result = result,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                        )
                    },
                )
            },
            showProfiles = false,
            onAppClick = { app ->
                shown.firstOrNull { it.title == app.label }?.let(onLaunch)
            },
            emptyTitle = if (selectedIndex == 0) {
                stringResource(R.string.launcher_favourites_empty)
            } else {
                stringResource(R.string.launcher_tag_empty)
            },
            emptyHint = if (selectedIndex == 0) stringResource(R.string.launcher_favourites_empty_hint) else null,
        )
        Spacer(Modifier.height(V2Spacing.searchGap))
        V2FilterChipsRow(
            labels = labels,
            selectedIndex = selectedIndex,
            onSelect = { index -> selectedIndex = index },
            onEdit = onEditTags,
            editDescription = editLabel,
            showEdit = showEditTags,
        )
    }
}
