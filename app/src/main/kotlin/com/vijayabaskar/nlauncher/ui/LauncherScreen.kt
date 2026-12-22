package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.metricsFor
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2AnswerCard
import com.vijayabaskar.nlauncher.ui.components.V2AnswerFigureRow
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2ResultRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.LocalV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.rememberV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.V2HighlightState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberV2PressState
import com.vijayabaskar.nlauncher.ui.components.V2PressState
import com.vijayabaskar.nlauncher.ui.components.v2ListEnter
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.tags.TagChipsLine
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState

private const val AlphabetHintVisibleMs = 600L
private val SuggestedGap = V2Spacing.suggestedGap
private val AppIconSize = V2Spacing.appIcon
/** Suggested icons fill their circle; at the 24 dp glyph size they read as empty circles. */
private val SuggestionIconSize = V2Spacing.folderCircle

/** Columns in the Suggested row; the view model suggests no more than this. */
private const val SuggestedColumns = 5

/** Whether the gesture on a result row passed touch slop before lifting. */
private class DragSlopGuard {
    var dragged = false
}

/**
 * A row's long-press lift, press scale and rounded clip on one layer, and its drag-slop guard and
 * press tracking in one pointer handler. Split, they cost each new row three layers and two
 * handlers. Reads its states only in the draw and pointer phases, so it never recomposes the row.
 */
private fun Modifier.resultRowFeedback(
    lift: V2LiftState,
    press: V2PressState,
    dragGuard: DragSlopGuard,
    shape: Shape,
): Modifier = this
    .pointerInput(press) {
        coroutineScope {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                dragGuard.dragged = false
                launch { press.press() }
                val touchSlop = viewConfiguration.touchSlop
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > touchSlop) dragGuard.dragged = true
                        if (!change.pressed) break
                    }
                } finally {
                    launch { press.release() }
                }
            }
        }
    }
    .graphicsLayer {
        val scale = lift.scale * press.scale
        scaleX = scale
        scaleY = scale
        alpha = press.alpha
        shadowElevation = V2Motion.dragLiftElevation.toPx() * lift.fraction
        this.shape = shape
        // The pressed fill follows the row's rounded shape, never a square edge.
        clip = true
    }

/** Holds the result a typed row last drew; a plain holder, since swapping it must not recompose. */
private class RowResult(var value: LauncherResult)

/**
 * [result], or the instance this row drew before when the new one draws the same. Typing further
 * re-ranks every match with new highlights, which no row shows, so a row that stays keeps equal
 * parameters and skips recomposing.
 */
@Composable
private fun rememberRowResult(result: LauncherResult): LauncherResult {
    val held = remember { RowResult(result) }
    if (!held.value.drawsSameAs(result)) held.value = result
    return held.value
}

/**
 * Where result rows get their icons: a memory lookup cheap enough to call while composing, the
 * icon a row showed last, and a load for a miss. Build one per icon style, so rows can skip
 * recomposing when nothing about their icon changed.
 */
@Immutable
class RowIcons(
    val cached: (LauncherResult, sizePx: Int) -> ImageBitmap?,
    val lastShown: (LauncherResult) -> ImageBitmap?,
    val load: suspend (LauncherResult, sizePx: Int) -> ImageBitmap?,
)

/**
 * The Search surface: a v2 pill at the bottom above the keyboard, with the results, answers and
 * actions stacked upward from it. The top result (nearest the pill) is what the keyboard's Go
 * action and the Enter button run.
 */
@Composable
fun LauncherScreen(
    query: String,
    sections: List<ResultSection>,
    onQueryChange: (String) -> Unit,
    onLaunch: (LauncherResult) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    onOpenSettings: () -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAllApps: () -> Unit = {},
    onOpenWallpaper: (() -> Unit)? = null,
    onOpenHiddenApps: (() -> Unit)? = null,
    onOpenTags: (() -> Unit)? = null,
    /** Overrides for screenshot fixtures; production reads the window insets. */
    statusBarInset: Dp? = null,
    navigationBarInset: Dp? = null,
    imeInset: Dp? = null,
    /** How many notifications a row's app is showing; 0 draws no badge. */
    badgeCount: (LauncherResult) -> Int = { 0 },
    /**
     * When false the field does not take focus or open the keyboard yet: the swipe-up transition
     * composes Search while the finger drives it and flips this true only once the commit settles.
     * Back is handled by the hosting activity so it can preview the return with the back gesture.
     */
    focusReady: Boolean = true,
    /** Per-open entrance tracker; share one to keep the first-open stagger from replaying. */
    enter: V2EnterOnce = rememberV2EnterOnce(),
    /** Pinned tags, shown as chips above the favourites while nothing is typed. */
    tagShelf: TagShelf = TagShelf(),
    /** Opens the tag manager from the chips row's edit button; null leaves the button out. */
    onManageTags: (() -> Unit)? = null,
    /** Hides the row asking for access until Settings → Search turns it back on. */
    onDismissAccessRow: () -> Unit = {},
    /** The query [sections] were built for, when known; Enter waits until it is [query]. */
    sectionsQuery: String? = null,
    /** This session's filters; [sections] already follow them. */
    filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    /** Null leaves out the eye, the filter button, the chip line and the sheet. */
    filterActions: SearchFilterActions? = null,
    /** Whether online results are on, so the Online chip has something to turn off. */
    onlineAvailable: Boolean = false,
    /** Rows or icon tiles for the browse view, and how many tiles to a line. */
    appsLayout: AllAppsLayout = AllAppsLayout.List,
    gridColumns: Int = LauncherSettings.DEFAULT_APP_GRID_COLUMNS,
    /** Flips [appsLayout] from the ⋯ menu; null leaves the item out. */
    onToggleAppsLayout: (() -> Unit)? = null,
    /** Tabs over the app list; see [profileTabs]. */
    profileTabs: List<ProfileTab> = emptyList(),
    /** Unlocks a private space or resumes work apps from the tab's note. */
    onUnlockProfile: (ProfileKind) -> Unit = {},
    /** Screenshot fixtures open the sheet, or start on a tab, from the first frame. */
    initialFilterSheetOpen: Boolean = false,
    initialProfileTab: ProfileKind? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val window = LocalActivity.current?.window
    LaunchedEffect(focusReady) {
        if (!focusReady) return@LaunchedEffect
        if (view.isInEditMode) return@LaunchedEffect
        focusRequester.requestFocus()
        window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.ime()) }
    }

    val requestAccess = rememberAccessListRequester()
    // The access row asks for its permissions here; the view model has nothing to open for it.
    val onLaunchRow: (LauncherResult) -> Unit = remember(onLaunch, requestAccess) {
        { result -> if (result is AccessResult) requestAccess(result.accesses) else onLaunch(result) }
    }
    val listMode = searchListMode(query, sections)
    val target = searchTarget(query, sections, builtFor = sectionsQuery)
    val launchTarget = target.armed
    val highlighted = target.shown
    // Read when run, so the field and the Enter button keep one callback across keystrokes.
    val currentLaunchTarget by rememberUpdatedState(launchTarget)
    val runLaunchTarget = remember(onLaunchRow) { { currentLaunchTarget?.let(onLaunchRow); Unit } }
    val searchLabel = stringResource(R.string.launcher_search_label)
    val settingsLabel = stringResource(R.string.launcher_settings)
    val allAppsLabel = stringResource(R.string.launcher_title_all_apps)
    val wallpaperLabel = stringResource(R.string.home_edit_wallpaper)
    val hiddenAppsLabel = stringResource(R.string.hidden_apps_title)
    val tagsLabel = stringResource(R.string.launcher_tags)
    val placeholder = stringResource(R.string.launcher_search_placeholder)
    val actionLabel = enterActionLabel(highlighted)
    val enterDescription = highlighted?.let { result -> launchDescription(result) }
    val layoutLabel = stringResource(if (appsLayout == AllAppsLayout.Grid) R.string.launcher_show_as_list else R.string.launcher_show_as_grid)
    val overflowActions = listOfNotNull(
        V2OverflowAction(settingsLabel, V2Glyphs.Settings) { onOpenSettings() },
        onToggleAppsLayout?.let { toggle ->
            V2OverflowAction(layoutLabel, if (appsLayout == AllAppsLayout.Grid) FilterGlyphs.List else FilterGlyphs.Grid, toggle)
        },
        V2OverflowAction(allAppsLabel, V2Glyphs.Grid, onOpenAllApps),
        onOpenWallpaper?.let { V2OverflowAction(wallpaperLabel, V2Glyphs.Gallery, it) },
        onOpenHiddenApps?.let { V2OverflowAction(hiddenAppsLabel, SettingRowGlyphs.Hidden, it) },
        onOpenTags?.let { V2OverflowAction(tagsLabel, V2Glyphs.Tag, it) },
    )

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
    val pillMode = when {
        query.isNotEmpty() -> V2AskPillMode.Typing
        imeBottom > 0.dp -> V2AskPillMode.Idle
        else -> V2AskPillMode.Resting
    }

    val quickActions = if (listMode == SearchListMode.Matches) {
        sections.firstOrNull { section -> section.kind == ResultSectionKind.QuickActions }?.results?.filterIsInstance<QuickActionResult>().orEmpty()
    } else {
        emptyList()
    }

    // Kvaesitso-style: Favourites and the pinned tags as chips; a tag's chip shows its items where the favourites were.
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    val shownTag = selectedTag?.takeIf { tag -> tag in tagShelf.tags }
    var chosenProfile by rememberSaveable { mutableStateOf(initialProfileTab) }
    val columns = if (appsLayout == AllAppsLayout.Grid) gridColumns else null
    val browse = remember(sections, listMode, tagShelf, shownTag, columns, profileTabs, chosenProfile, filters) {
        if (listMode == SearchListMode.Browse) {
            browseEntries(
                sections,
                tagShelf.tags,
                shownTag,
                // A tag's items follow the filters like every other row.
                shownTag?.let { tag -> tagShelf.items[tag] }.orEmpty()
                    .filter { result -> resultFilterOf(result)?.let(filters::allows) ?: true },
                gridColumns = columns,
                profileTabs = profileTabs,
                profileTab = chosenProfile,
            )
        } else {
            emptyList()
        }
    }
    // While a query lists matches, the browse list stays composed but hidden with what it last
    // showed, so clearing the field places rows that already exist instead of composing them.
    val browseShown = listMode == SearchListMode.Browse
    val keptBrowse = remember { KeptBrowse() }
    if (browseShown) {
        keptBrowse.entries = browse
        keptBrowse.query = query
    }
    val shownApps = remember(browse) { shownApplications(browse) }
    val railJumps = remember(shownApps) { alphabetJumps(shownApps.map(LauncherResult::title)) }
    val railDescriptions = railJumps.map { jump ->
        jump.letter.first() to stringResource(R.string.launcher_alphabet_rail_description, jump.letter)
    }.toMap()
    var railHint by remember { mutableStateOf<String?>(null) }
    var railTouching by remember { mutableStateOf(false) }
    LaunchedEffect(railTouching, railHint) {
        if (!railTouching && railHint != null) {
            delay(AlphabetHintVisibleMs)
            railHint = null
        }
    }
    val scope = rememberCoroutineScope()
    val animationsOff = rememberAnimationsDisabled()
    val browseState = rememberLazyListState()
    val railScrollJob = remember { mutableStateOf<Job?>(null) }

    fun selectRail(letter: Char) {
        railHint = letter.toString()
        val jump = railJumps.firstOrNull { jump ->
            jump.letter.firstOrNull()?.uppercaseChar() == letter.uppercaseChar()
        } ?: return
        val index = applicationsEntryIndex(browse, jump.rowIndex)
        if (index < 0) return
        railScrollJob.value?.cancel()
        railScrollJob.value = scope.launch {
            val nearby = kotlin.math.abs(index - browseState.firstVisibleItemIndex) <= RailNearbyItems
            if (nearby && !animationsOff) {
                browseState.animateScrollToItem(index)
            } else {
                browseState.scrollToItem(index)
            }
        }
    }

    val railContent: (@Composable () -> Unit)? = if (railJumps.isNotEmpty()) {
        {
            V2AZRail(
                activeLetter = railHint?.firstOrNull(),
                showBubble = railTouching,
                letters = railJumps.map { jump -> jump.letter.first() },
                letterDescription = { letter -> railDescriptions[letter].orEmpty() },
                onSelect = ::selectRail,
                onTouchChange = { touching -> railTouching = touching },
            )
        }
    } else {
        null
    }

    var filterSheetOpen by rememberSaveable { mutableStateOf(initialFilterSheetOpen) }
    // The sheet takes focus and lowers the keyboard; it comes back on close only if it was up.
    var keyboardBeforeSheet by remember { mutableStateOf(false) }
    var keyboardRestores by remember { mutableIntStateOf(0) }
    var fieldFocused by remember { mutableStateOf(false) }
    val openFilterSheet = {
        keyboardBeforeSheet = fieldFocused || imeBottom > 0.dp
        filterSheetOpen = true
    }
    val showFilterChips = filterActions != null && query.isNotBlank()
    val chipsScroll = rememberScrollState()
    LaunchedEffect(showFilterChips) {
        // Shown again, the chips start at the first one, as a line composed afresh would.
        if (!showFilterChips) chipsScroll.scrollTo(0)
    }

    val textLayouts = rememberV2TextLayouts()
    CompositionLocalProvider(LocalV2TextLayouts provides textLayouts) {
    SearchSurfaceV2(
        modifier = modifier,
        query = query,
        mode = pillMode,
        placeholder = placeholder,
        actionLabel = actionLabel,
        onQueryChange = onQueryChange,
        onEnter = runLaunchTarget,
        onGo = runLaunchTarget,
        overflowActions = overflowActions,
        fieldModifier = Modifier
            .focusRequester(focusRequester)
            .onFocusChanged { state -> fieldFocused = state.hasFocus }
            .semantics { hintText = searchLabel },
        enterContentDescription = enterDescription,
        topInset = statusTop,
        bottomMargin = bottomMargin,
        bottomPadding = bottomPadding,
        horizontalInset = sideInset,
        railWidth = if (railContent != null) V2Spacing.alphabetRailWidth else 0.dp,
        rail = railContent,
        aboveField = if (quickActions.isNotEmpty() || filterActions != null) {
            {
                Column {
                    if (quickActions.isNotEmpty()) QuickActionPills(actions = quickActions, enterTarget = highlighted, onLaunch = onLaunchRow, icons = icons)
                    if (filterActions != null) {
                        // Kept composed while nothing is typed, so the first letter places the
                        // chips instead of composing them; hidden, the line takes no height.
                        FilterChipsLine(
                            filters = filters,
                            onlineAvailable = onlineAvailable,
                            onToggle = filterActions.onToggle,
                            onToggleOnline = filterActions.onToggleOnline,
                            onOpenSheet = openFilterSheet,
                            scroll = chipsScroll,
                            modifier = Modifier.keptHidden(hidden = !showFilterChips),
                        )
                    }
                }
            }
        } else {
            null
        },
        pillActions = filterActions?.let { actions ->
            { tint ->
                SearchPillFilterButtons(
                    filters = filters,
                    tint = tint,
                    onShowHidden = actions.onShowHidden,
                    onOpenFilters = openFilterSheet,
                )
            }
        },
        lazyContent = {
            BrowseList(
                shown = browseShown,
                query = keptBrowse.query,
                entries = keptBrowse.entries,
                listState = browseState,
                tags = tagShelf.tags,
                shownTag = shownTag,
                onSelectTag = { tag -> selectedTag = tag },
                onManageTags = onManageTags,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                onLaunch = onLaunchRow,
                onShowActions = onShowActions,
                enter = enter,
                gridColumns = columns,
                // With tabs the list starts at the top, so a short tab (a locked space) keeps the tabs where the finger was.
                anchorTop = profileTabs.isNotEmpty(),
                onSelectProfile = { kind -> chosenProfile = kind },
                onUnlockProfile = onUnlockProfile,
                emptyText = if (filters.isNarrowed) stringResource(R.string.launcher_nothing_filtered) else null,
            )
            if (!browseShown) {
                TypedQueryList(
                    query = query,
                    builtFor = sectionsQuery ?: query,
                    sections = sections,
                    highlighted = highlighted,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount,
                    onLaunch = onLaunchRow,
                    onShowActions = onShowActions,
                    onDismissAccessRow = onDismissAccessRow,
                    filtered = filters.isNarrowed,
                )
            }
        },
    ) {}
    }
    if (filterSheetOpen && filterActions != null) {
        FilterSheet(
            filters = filters,
            onlineAvailable = onlineAvailable,
            onToggle = filterActions.onToggle,
            onToggleOnline = filterActions.onToggleOnline,
            onShowHidden = filterActions.onShowHidden,
            onReset = filterActions.onReset,
            onDismiss = {
                filterSheetOpen = false
                if (keyboardBeforeSheet) keyboardRestores++
            },
        )
    }
    // After the sheet has left the composition, which takes its focus with it.
    // A count, not a flag: an effect that reset its own key would cancel itself.
    LaunchedEffect(keyboardRestores) {
        if (keyboardRestores == 0 || !focusReady || view.isInEditMode) return@LaunchedEffect
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
        window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.ime()) }
    }
}

/** What the filter controls do; one value so [LauncherScreen] takes them together or not at all. */
@Immutable
class SearchFilterActions(
    val onToggle: (ResultFilter) -> Unit,
    val onToggleOnline: () -> Unit,
    val onShowHidden: (Boolean) -> Unit,
    val onReset: () -> Unit,
)

/** How many rows away a rail jump may be and still scroll there smoothly instead of at once. */
private const val RailNearbyItems = 12

/**
 * The browse view: favourites, recents, suggestions and every app, top down and lazily, so
 * opening Search composes only the rows on screen. A new query starts it at the top again.
 */
@Composable
private fun BrowseList(
    /** False while a query lists matches: the list stays composed with what it last showed, but is not drawn. */
    shown: Boolean,
    query: String,
    entries: List<BrowseEntry>,
    listState: LazyListState,
    tags: List<String>,
    shownTag: String?,
    onSelectTag: (String?) -> Unit,
    onManageTags: (() -> Unit)?,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    enter: V2EnterOnce,
    gridColumns: Int? = null,
    anchorTop: Boolean = false,
    onSelectProfile: (ProfileKind) -> Unit = {},
    onUnlockProfile: (ProfileKind) -> Unit = {},
    /** Shown in place of an empty list, such as when the filters leave nothing. */
    emptyText: String? = null,
) {
    val shownQuery = remember { QueryMark() }
    if (!shown) {
        // Shown again later, it starts at the top, as a list composed afresh would.
        shownQuery.value = null
    } else if (shownQuery.value != query) {
        listState.requestScrollToItem(0)
        shownQuery.value = query
    }
    val listModifier = Modifier.keptHidden(hidden = !shown).fillMaxSize()
    if (entries.isEmpty() && emptyText != null) {
        Box(modifier = listModifier, contentAlignment = Alignment.BottomStart) { FilteredEmptyLine(emptyText) }
        return
    }
    LazyColumn(
        state = listState,
        modifier = listModifier,
        verticalArrangement = if (anchorTop) Arrangement.Top else Arrangement.Bottom,
    ) {
        items(
            count = entries.size,
            key = { index -> entries[index].key },
            contentType = { index ->
                when (entries[index]) {
                    is BrowseEntry.Label, is BrowseEntry.TagLabel -> 0
                    is BrowseEntry.Row, is BrowseEntry.TagRow -> 1
                    is BrowseEntry.Suggested -> 2
                    BrowseEntry.TagChips -> 3
                    is BrowseEntry.TagEmpty -> 4
                    is BrowseEntry.GridRow -> 5
                    is BrowseEntry.ProfileTabs -> 6
                    is BrowseEntry.ProfileLocked -> 7
                }
            },
        ) { index ->
            when (val entry = entries[index]) {
                is BrowseEntry.Label -> BrowseSectionLabel(entry.kind)
                BrowseEntry.TagChips -> TagChipsRow(tags = tags, selected = shownTag, onSelect = onSelectTag, onManageTags = onManageTags)
                is BrowseEntry.TagLabel -> V2SectionLabelRow(title = entry.tag, modifier = Modifier.fillMaxWidth())
                is BrowseEntry.TagEmpty -> Text(
                    text = stringResource(R.string.launcher_tag_empty),
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.text2,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.sectionPadding, vertical = V2Spacing.stackGap),
                )
                is BrowseEntry.Suggested -> Column {
                    Spacer(Modifier.height(SuggestedGap))
                    ProductionSuggestedRow(
                        apps = entry.apps,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        onLaunch = onLaunch,
                        enter = enter,
                        enterNamespace = "Suggested",
                    )
                }
                is BrowseEntry.Row -> BrowseRow(entry.result, entry.key.toString(), icons, iconStyleKey, badgeCount, onLaunch, onShowActions, enter)
                is BrowseEntry.TagRow -> BrowseRow(entry.result, entry.key.toString(), icons, iconStyleKey, badgeCount, onLaunch, onShowActions, enter)
                is BrowseEntry.GridRow -> SearchGridLine(
                    results = entry.results,
                    columns = gridColumns ?: entry.results.size,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    modifier = Modifier.v2ListEnter(index = enter.indexFor(entry.key.toString()), state = enter.stateFor(entry.key.toString())),
                )
                is BrowseEntry.ProfileTabs -> ProfileTabsRow(tabs = entry.tabs, selected = entry.selected, onSelect = onSelectProfile)
                is BrowseEntry.ProfileLocked -> ProfileLockedNote(kind = entry.kind, onUnlock = { onUnlockProfile(entry.kind) })
            }
        }
    }
}

@Composable
private fun BrowseRow(
    result: LauncherResult,
    enterKey: String,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    enter: V2EnterOnce,
) {
    ProductionResultRow(
        result = result,
        isHighlighted = false,
        topHit = false,
        icons = icons,
        iconStyleKey = iconStyleKey,
        badgeCount = badgeCount(result),
        onLaunch = onLaunch,
        onShowActions = onShowActions,
        modifier = Modifier.v2ListEnter(index = enter.indexFor(enterKey), state = enter.stateFor(enterKey)),
    )
}

@Composable
private fun BrowseSectionLabel(kind: ResultSectionKind) {
    val modifier = Modifier.fillMaxWidth()
    when (kind) {
        ResultSectionKind.Favorites -> V2SectionLabelRow(title = stringResource(R.string.launcher_section_favorites), modifier = modifier)
        ResultSectionKind.Recent -> V2SectionLabelRow(
            title = stringResource(R.string.launcher_section_recent),
            drawnTitle = stringResource(R.string.launcher_section_continue),
            modifier = modifier,
        )
        ResultSectionKind.Suggested -> V2SectionLabelRow(
            title = stringResource(R.string.launcher_section_suggested),
            drawnTitle = stringResource(R.string.launcher_section_suggested_now),
            modifier = modifier,
        )
        ResultSectionKind.Applications -> V2SectionLabelRow(title = stringResource(R.string.launcher_section_applications), modifier = modifier)
        ResultSectionKind.Hidden -> V2SectionLabelRow(title = stringResource(R.string.launcher_section_hidden), modifier = modifier)
        else -> Unit
    }
}

/**
 * The matches, drawn up from the field: lazily, so a one-letter query with a hundred matches
 * composes only the rows on screen, and keyed by result, so a re-rank moves rows instead of
 * rebuilding them. A new query starts at the field again rather than following the old top row.
 */
@Composable
private fun TypedQueryList(
    query: String,
    builtFor: String,
    sections: List<ResultSection>,
    highlighted: LauncherResult?,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onDismissAccessRow: () -> Unit,
    filtered: Boolean = false,
) {
    val entries = remember(sections) { typedEntries(sections) }
    val listState = rememberLazyListState()
    val shownQuery = remember { QueryMark() }
    val shownEntries = remember { EntriesMark() }
    if (shownQuery.value != builtFor) {
        // Before the measure that sees the new rows, so the list does not keep the old top row in view.
        listState.requestScrollToItem(0)
        shownQuery.value = builtFor
    } else if (shownEntries.value !== entries && Snapshot.withoutReadObservation { listState.restsAtField() }) {
        // A section that lands late (rates, an article, a site's card) joins below the rows in view; a
        // keyed list would keep following the old bottom row and leave it under the fold. Only while
        // the list still rests at the field: one the user scrolled stays where they left it.
        listState.requestScrollToItem(0)
    }
    shownEntries.value = entries
    val animationsOff = rememberAnimationsDisabled()
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
            Text(
                text = stringResource(if (filtered) R.string.launcher_no_results_filtered else R.string.launcher_no_results, query),
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V2Spacing.cardGap, vertical = V2Spacing.cardGap),
            )
        }
        return
    }
    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            count = entries.size,
            key = { index -> entries[index].key },
            contentType = { index ->
                when (val entry = entries[index]) {
                    is TypedEntry.Row -> if (entry.result is AccessResult) 1 else 0
                    is TypedEntry.Label -> 2
                    is TypedEntry.Gap -> 3
                }
            },
        ) { index ->
            val itemModifier = if (animationsOff) {
                Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
            } else {
                Modifier.animateItem(placementSpec = V2Motion.itemPlacementSpring)
            }
            when (val entry = entries[index]) {
                is TypedEntry.Label -> Box(itemModifier) { TypedSectionLabel(entry.section) }
                is TypedEntry.Gap -> Spacer(itemModifier.height(V2Spacing.searchGap))
                is TypedEntry.Row -> {
                    // The fresh result: the Enter target carries this keystroke's highlights.
                    val isTarget = entry.result == highlighted
                    val result = rememberRowResult(entry.result)
                    val command = (result as? CommandResult)?.command
                    when {
                        command is Calculation || command is Conversion || command is CurrencyConversion -> Box(itemModifier) {
                            ProductionAnswerCard(
                                result = result,
                                command = command,
                                isHighlighted = isTarget,
                                onLaunch = onLaunch,
                                onShowActions = onShowActions,
                            )
                        }
                        result is AccessResult -> ProductionAccessRow(
                            result = result,
                            onAllow = { onLaunch(result) },
                            onDismiss = onDismissAccessRow,
                            modifier = itemModifier,
                        )
                        else -> ProductionResultRow(
                            result = result,
                            isHighlighted = isTarget,
                            topHit = isTarget,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                            modifier = itemModifier,
                        )
                    }
                }
            }
        }
    }
}

/** The top hit's glass plate, as [V2ResultRow] draws it, for a row body that draws none. */
@Composable
private fun Modifier.topHitPlate(shape: Shape): Modifier {
    val colors = LauncherTheme.colors
    return background(colors.glass, shape).border(V2Spacing.hairline, colors.glassLine, shape)
}

/** The query a typed list last started from; a plain holder, since changing it must not recompose. */
private class QueryMark {
    var value: String? = null
}

/** The entries a typed list last drew, held the same way as [QueryMark]. */
private class EntriesMark {
    var value: List<TypedEntry>? = null
}

/** Whether a reversed list sits at its anchor, the field: its first row whole at the bottom, and no finger on it. */
private fun LazyListState.restsAtField(): Boolean =
    !isScrollInProgress && firstVisibleItemScrollOffset == 0 && shouldKeepScrollAnchor(firstVisibleItemIndex, previousAnchor = 0)

/** The browse list's state while a query lists matches; see [BrowseList]'s `shown`. */
private class KeptBrowse {
    var entries: List<BrowseEntry> = emptyList()
    var query: String = ""
}

/**
 * While [hidden], keeps the content composed but neither placed nor drawn, out of semantics and
 * touch, and measured with the constraints it last had while shown, so the field's chip line or
 * the rail coming and going does not remeasure it.
 */
@Composable
private fun Modifier.keptHidden(hidden: Boolean): Modifier {
    val shownConstraints = remember { ConstraintsMark() }
    return this
        .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
        .layout { measurable, constraints ->
            if (!hidden) shownConstraints.value = constraints
            val placeable = measurable.measure(if (hidden) shownConstraints.value ?: constraints else constraints)
            if (hidden) {
                layout(constraints.minWidth, constraints.minHeight) {}
            } else {
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        }
}

private class ConstraintsMark {
    var value: Constraints? = null
}

/** The label over one typed-query section: its name, and for the matches how many there are. */
@Composable
private fun TypedSectionLabel(section: ResultSection) {
    when (section.kind) {
        ResultSectionKind.Results -> V2SectionLabelRow(
            title = stringResource(R.string.launcher_section_results),
            meta = pluralStringResource(R.plurals.launcher_section_results_count, section.results.size, section.results.size),
            metaDetail = stringResource(R.string.launcher_section_results_detail),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        ResultSectionKind.Web -> V2SectionLabelRow(
            title = stringResource(R.string.launcher_section_web),
            modifier = Modifier.fillMaxWidth(),
        )
        else -> providerSectionTitle(section.kind)?.let { title ->
            V2SectionLabelRow(title = stringResource(title), modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The Suggested row: up to [SuggestedColumns] app icons, each filling its circle, laid out as
 * fixed columns from the start so two suggestions sit together rather than at either edge.
 */
@Composable
private fun ProductionSuggestedRow(
    apps: List<AppResult>,
    icons: RowIcons,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult) -> Unit,
    enter: V2EnterOnce? = null,
    enterNamespace: String = "Suggested",
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(V2Spacing.quickActionsHeight)
            .padding(horizontal = V2Spacing.quickActionInset),
    ) {
        apps.take(SuggestedColumns).forEach { appResult ->
            val enterModifier = if (enter != null) {
                val enterKey = "$enterNamespace-${appResult.id}"
                Modifier.v2ListEnter(index = enter.indexFor(enterKey), state = enter.stateFor(enterKey))
            } else {
                Modifier
            }
            Box(modifier = Modifier.weight(1f).then(enterModifier), contentAlignment = Alignment.TopCenter) {
                V2AppCircle(
                    label = appResult.app.label,
                    surface = V2AppCircleSurface.Glass,
                    size = SuggestionIconSize,
                    iconSize = SuggestionIconSize,
                    icon = {
                        AsyncIcon(
                            key = Pair(appResult.id, iconStyleKey),
                            size = SuggestionIconSize,
                            load = { sizePx -> icons.load(appResult, sizePx) },
                            cached = { sizePx -> icons.cached(appResult, sizePx) },
                            lastShown = { icons.lastShown(appResult) },
                            placeholder = { V2Icon(V2Glyphs.Grid, V2Spacing.leadingGlyph, colors.text) },
                        )
                    },
                    onClick = { onLaunch(appResult) },
                )
            }
        }
        repeat(SuggestedColumns - apps.size.coerceAtMost(SuggestedColumns)) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
internal fun ProductionResultRow(
    result: LauncherResult,
    isHighlighted: Boolean,
    topHit: Boolean,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = topHit,
) {
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val kind = if (result is QuickActionResult) quickActionTitle(result.action) else stringResource(kindLabel(result))
    val dragGuard = remember { DragSlopGuard() }
    val liftState = rememberV2LiftState()
    val pressState = rememberV2PressState()
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    var liftJob by remember { mutableStateOf<Job?>(null) }
    val shape = if (result is WebsiteResult) LauncherTheme.shapes.card else LauncherTheme.shapes.row
    Box(
        modifier = modifier
            .fillMaxWidth()
            .resultRowFeedback(liftState, pressState, dragGuard, shape)
            // V2ResultRow paints its own top-hit plate; the online bodies have none, so the row does.
            .then(if (highlight && (result is ArticleResult || result is WebsiteResult)) Modifier.topHitPlate(shape) else Modifier)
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
                onClick = { if (!dragGuard.dragged) onLaunch(result) },
            )
            .semantics {
                if (isHighlighted) selected = true
                customActions = listOf(
                    CustomAccessibilityAction(actionsLabel) {
                        onShowActions(result)
                        true
                    },
                )
            },
    ) {
        when (result) {
            is ArticleResult -> ArticleRowBody(result = result, icons = icons, iconStyleKey = iconStyleKey)
            is WebsiteResult -> WebsiteCardBody(result = result, icons = icons, iconStyleKey = iconStyleKey)
            else -> SearchResultRowBody(
                title = result.title,
                subtitle = result.subtitle,
                kind = kind,
                topHit = topHit,
                highlight = highlight,
                leading = {
                    ProductionRowIcon(
                        result = result,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount,
                    )
                },
                // A contact with no number or email has no buttons, so a top hit shows its Enter hint.
                trailing = if (result is ContactResult && contactRowButtons(result.contact).isNotEmpty()) {
                    { ContactRowActions(result = result, onLaunch = onLaunch) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun ProductionRowIcon(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
) {
    val colors = LauncherTheme.colors
    when (result) {
        is SettingResult -> V2Icon(SettingGlyphs.forCategory(result.setting.category), V2Spacing.leadingGlyph, colors.text)
        is CommandResult -> V2Icon(CommandGlyphs.forCommand(result.command), V2Spacing.leadingGlyph, colors.text)
        is AccessResult -> V2Icon(V2Glyphs.ShieldCheck, V2Spacing.leadingGlyph, colors.text)
        is ProviderResult -> {
            val glyph = providerGlyph(result)
            if (result.hasImage) {
                AsyncIcon(
                    key = Pair(result.id, iconStyleKey),
                    size = AppIconSize,
                    load = { sizePx -> icons.load(result, sizePx) },
                    // A loader hands back a square picture; the row crops it to its round plate.
                    modifier = Modifier.clip(CircleShape),
                    cached = { sizePx -> icons.cached(result, sizePx) },
                    placeholder = { Box(Modifier.size(AppIconSize), contentAlignment = Alignment.Center) { V2Icon(glyph, V2Spacing.leadingGlyph, colors.text) } },
                )
            } else {
                V2Icon(glyph, V2Spacing.leadingGlyph, colors.text)
            }
        }
        is AppResult, is ShortcutResult -> {
            Box(modifier = Modifier.size(AppIconSize)) {
                AsyncIcon(
                    key = Pair(result.id, iconStyleKey),
                    size = AppIconSize,
                    load = { sizePx -> icons.load(result, sizePx) },
                    cached = { sizePx -> icons.cached(result, sizePx) },
                    lastShown = { icons.lastShown(result) },
                )
                if (badgeCount > 0) {
                    IconBadge(count = badgeCount, modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

@Composable
private fun ProductionAnswerCard(
    result: LauncherResult,
    command: Command,
    isHighlighted: Boolean,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
) {
    val colors = LauncherTheme.colors
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val dragGuard = remember { DragSlopGuard() }
    val liftState = rememberV2LiftState()
    val pressState = rememberV2PressState()
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    var liftJob by remember { mutableStateOf<Job?>(null) }
    val shape = LauncherTheme.shapes.card
    val expression = when (command) {
        is Calculation -> command.expression
        is Conversion -> command.amount
        is CurrencyConversion -> command.amount
        else -> result.title
    }
    val answer = when (command) {
        is Calculation -> command.answer
        is Conversion -> command.answer
        is CurrencyConversion -> command.answer
        else -> result.title
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .resultRowFeedback(liftState, pressState, dragGuard, shape)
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
                onClick = { if (!dragGuard.dragged) onLaunch(result) },
            )
            .semantics {
                if (isHighlighted) selected = true
                customActions = listOf(
                    CustomAccessibilityAction(actionsLabel) {
                        onShowActions(result)
                        true
                    },
                )
            },
    ) {
        V2AnswerCard(
            modifier = Modifier.fillMaxWidth(),
            kicker = stringResource(R.string.launcher_section_answer),
            trailing = expression,
            uppercaseTrailing = false,
            leading = { V2Icon(CommandGlyphs.forCommand(command), V2Spacing.answerLeadingGlyph, colors.text2) },
            actions = {
                V2ActionButton(
                    label = stringResource(R.string.action_copy),
                    onClick = { onLaunch(result) },
                    compact = true,
                    leading = { V2Icon(V2Glyphs.Copy, V2Spacing.actionGlyph, colors.onInverse) },
                )
            },
        ) {
            V2AnswerFigureRow(value = answer)
            if (command is CurrencyConversion) CurrencyRateNote(command)
        }
    }
}

@Composable
private fun launchDescription(result: LauncherResult): String = when (result) {
    is QuickActionResult -> quickActionDescription(result)
    else -> commandLaunchDescription(result)
}

@Composable
private fun commandLaunchDescription(result: LauncherResult): String = when (val command = (result as? CommandResult)?.command) {
    is Calculation, is Conversion, is CurrencyConversion -> stringResource(R.string.launcher_copy_answer, result.title)
    is WebSearch -> stringResource(R.string.launcher_search_web_for, command.engineName, command.terms)
    is OpenLink, null -> stringResource(R.string.launcher_open_app, result.title)
}

@Composable
private fun enterActionLabel(result: LauncherResult?): String? {
    if (result == null) return null
    // The verb alone: the pill row shows the action, and a long number or address would crowd out the typed text.
    if (result is QuickActionResult) return quickActionTitle(result.action)
    return when (val command = (result as? CommandResult)?.command) {
        is Calculation, is Conversion, is CurrencyConversion -> stringResource(R.string.action_copy)
        is WebSearch -> stringResource(R.string.launcher_search_web)
        is OpenLink, null -> stringResource(R.string.launcher_open_app, result.title)
    }
}

private fun kindLabel(result: LauncherResult): Int = when (result) {
    // A work or private app names its profile, so the same app in two profiles reads as two rows.
    is AppResult -> when (result.app.profile) {
        ProfileKind.Personal -> R.string.launcher_kind_application
        ProfileKind.Work -> R.string.launcher_kind_work_application
        ProfileKind.Private -> R.string.launcher_kind_private_application
    }
    is ShortcutResult -> when (result.shortcut.profile) {
        ProfileKind.Personal -> R.string.launcher_kind_shortcut
        ProfileKind.Work -> R.string.launcher_kind_work_shortcut
        ProfileKind.Private -> R.string.launcher_kind_private_shortcut
    }
    is SettingResult -> R.string.launcher_kind_setting
    is ProviderResult -> providerKindLabel(result)
    is AccessResult -> R.string.access_allow
    is CommandResult -> when (result.command) {
        is Calculation -> R.string.launcher_kind_calculator
        is Conversion -> R.string.launcher_kind_conversion
        is CurrencyConversion -> R.string.launcher_kind_currency
        is WebSearch -> R.string.launcher_kind_web_search
        is OpenLink -> R.string.launcher_kind_link
    }
}

internal fun launchVerb(result: LauncherResult): Int = when (result) {
    is QuickActionResult -> when (result.action) {
        // The row already names the app or the user's action; the verb is the plain one.
        is QuickAction.SearchInApp, is QuickAction.CustomIntent -> R.string.launcher_open
        else -> quickActionLabel(result.action.kind)
    }
    is AccessResult -> R.string.access_allow
    else -> when ((result as? CommandResult)?.command) {
        is Calculation, is Conversion, is CurrencyConversion -> R.string.launcher_copy
        is WebSearch -> R.string.launcher_search_web
        is OpenLink, null -> R.string.launcher_open
    }
}

/** Favourites, then each pinned tag, as filter chips on one scrolling line; the end button opens the tag manager. */
@Composable
private fun TagChipsRow(
    tags: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onManageTags: (() -> Unit)?,
) {
    val labels = listOf(stringResource(R.string.launcher_section_favorites)) + tags
    TagChipsLine(
        labels = labels,
        selectedIndex = if (selected == null) 0 else tags.indexOf(selected) + 1,
        onSelect = { index -> onSelect(tags.getOrNull(index - 1)) },
        onEdit = { onManageTags?.invoke() },
        editDescription = stringResource(R.string.tags_chips_manage),
        showEdit = onManageTags != null,
        modifier = Modifier.padding(horizontal = V2Spacing.sectionPadding),
    )
}
