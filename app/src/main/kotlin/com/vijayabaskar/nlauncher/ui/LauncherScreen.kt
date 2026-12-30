package com.vijayabaskar.nlauncher.ui

import android.os.SystemClock
import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2AnswerCard
import com.vijayabaskar.nlauncher.ui.components.V2AnswerFigureRow
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2EdgeDial
import com.vijayabaskar.nlauncher.ui.components.V2EdgeDialState
import com.vijayabaskar.nlauncher.ui.components.V2FillIndication
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.LocalV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.rememberV2EdgeDialState
import com.vijayabaskar.nlauncher.ui.components.rememberV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.awaitV2PressEnd
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.tags.horizontalFadingEdges
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState

private val AppIconSize = V2Spacing.appIcon

/** How long the Copy button says "Copied" before it offers to copy again. */
private const val CopiedMs = 1_200L

/** Longer than any search or web address. A pasted book is cut here: laying it out and matching it would stall every keystroke. */
private const val MaxQueryLength = 4_000

/** Whether the gesture on a result row passed touch slop before lifting. */
private class DragSlopGuard {
    var dragged = false
}

/**
 * A row's rounded clip and its drag-slop guard. The press itself is the `clickable`'s fill, which
 * the clip keeps to the row's rounded shape: a row is as wide as its list, so it never shrinks.
 */
private fun Modifier.resultRowFeedback(dragGuard: DragSlopGuard, shape: Shape): Modifier = this
    .pointerInput(dragGuard) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            dragGuard.dragged = false
            dragGuard.dragged = awaitV2PressEnd(down)
        }
    }
    .clip(shape)

/**
 * Where result rows get their icons: a memory lookup cheap enough to call while composing, the
 * icon a row showed last, and a load for a miss. Build one per icon style, so rows can skip
 * recomposing when nothing about their icon changed. [onCard] is the same for icons lying on a card,
 * whose plates are a shade apart from it.
 */
@Immutable
class RowIcons(
    val cached: (LauncherResult, sizePx: Int) -> ImageBitmap?,
    val lastShown: (LauncherResult) -> ImageBitmap?,
    val load: suspend (LauncherResult, sizePx: Int) -> ImageBitmap?,
    onCard: RowIcons? = null,
) {
    val onCard: RowIcons = onCard ?: this
}

/** Whether [result]'s icon comes with its own plate, so it fills the slot other rows draw a plate in. */
internal fun bringsOwnPlate(result: LauncherResult): Boolean = result is AppResult || result is ShortcutResult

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
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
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
    /** How many notifications a row's app is showing; 0 draws no count. */
    badgeCount: (LauncherResult) -> Int = { 0 },
    /**
     * When false the field does not take focus or open the keyboard yet: the swipe-up transition
     * composes Search while the finger drives it and flips this true only once the commit settles.
     * Back is handled by the hosting activity so it can preview the return with the back gesture.
     */
    focusReady: Boolean = true,
    /** Whether the keyboard comes up with Search; when not, it still comes back after a sheet that lowered it. */
    opensKeyboard: Boolean = true,
    /** A sheet over Search has the keyboard's place (see [SheetKeyboard]); it comes back when this ends. */
    keyboardHeld: Boolean = false,
    /** Pinned tags, shown as chips above the favourites while nothing is typed. */
    tagShelf: TagShelf = TagShelf(),
    /** Hides the row asking for access until Settings → Search turns it back on. */
    onDismissAccessRow: () -> Unit = {},
    /** The query [sections] were built for, when known; an Enter pressed sooner is held until it is [query]. */
    sectionsQuery: String? = null,
    /** This session's filters; [sections] already follow them. */
    filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    /** Null leaves out the filter button, the filter chips and the sheet. */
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
    /** What was just hidden, for the pill that offers Undo until the next keystroke. */
    notices: SearchNotices = remember { SearchNotices() },
    /** Asks for more photos while the phone shares only some; null leaves out the square that offers it. */
    onShareMorePhotos: (() -> Unit)? = null,
    /** Screenshot fixtures open the sheet, or start on a tab, from the first frame. */
    initialFilterSheetOpen: Boolean = false,
    initialProfileTab: ProfileKind? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val window = LocalActivity.current?.window
    fun raiseKeyboard() {
        if (view.isInEditMode) return
        focusRequester.requestFocus()
        window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.ime()) }
    }
    LaunchedEffect(focusReady && opensKeyboard) {
        if (focusReady && opensKeyboard && !keyboardHeld) raiseKeyboard()
    }
    var wasHeld by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardHeld) {
        // It was up before, so it comes back whether or not Search opens with it.
        if (wasHeld && !keyboardHeld && focusReady) raiseKeyboard()
        wasHeld = keyboardHeld
    }

    val requestAccess = rememberAccessListRequester()
    val heldEnter = remember { HeldEnter(SystemClock::uptimeMillis) }
    // The access row asks for its permissions here; the view model has nothing to open for it.
    val onLaunchRow: (LauncherResult, Rect?) -> Unit = remember(onLaunch, requestAccess) {
        { result, icon ->
            // Whatever opens now is what was asked for last.
            heldEnter.drop()
            if (result is AccessResult) requestAccess(result.accesses) else onLaunch(result, icon)
        }
    }
    val listMode = searchListMode(query, sections)
    val target = searchTarget(query, sections, builtFor = sectionsQuery)
    val highlighted = target.shown
    heldEnter.show(query, target.armed, isAnswered = sectionsAnswerQuery(query, sections, sectionsQuery))
    if (heldEnter.isHeld) {
        if (!focusReady) heldEnter.drop()
        SideEffect { heldEnter.takeHeld(view.isKeyboardUp())?.let { result -> onLaunchRow(result, null) } }
    }
    // A press the app is stopped on must not open something when it comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { heldEnter.drop() }
    // Both read [heldEnter] when run, so the field and the Enter button keep one callback across keystrokes.
    val pressEnter = remember(onLaunchRow, view) { { heldEnter.press(view.isKeyboardUp())?.let { result -> onLaunchRow(result, null) }; Unit } }
    val lineChoice = remember { FieldLineChoice() }
    val numberChoice = remember { NumberChoice() }
    // Search stays composed behind Home: coming back must not find an old question.
    LaunchedEffect(focusReady) { if (!focusReady) numberChoice.cancel() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { numberChoice.cancel() }
    val onType: (String) -> Unit = remember(onQueryChange) {
        { typed ->
            val text = typed.take(MaxQueryLength)
            numberChoice.cancel()
            heldEnter.typed(text)
            lineChoice.typed(text)
            onQueryChange(text)
        }
    }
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
    val systemBars = restingSystemBars()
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

    // The shelf over the apps shows one thing at a time: favourites, recents, suggestions or a pinned tag.
    var shelfToken by rememberSaveable { mutableStateOf<String?>(null) }
    val shelf = remember(sections, tagShelf, shelfToken) {
        shownShelf(shelfChoices(sections, tagShelf.tags), shelfToken)
    }
    var chosenProfile by rememberSaveable { mutableStateOf(initialProfileTab) }
    val columns = if (appsLayout == AllAppsLayout.Grid) gridColumns else null
    val browse = remember(sections, listMode, tagShelf, shelf, columns, profileTabs, chosenProfile, filters) {
        if (listMode == SearchListMode.Browse) {
            browseEntries(
                sections,
                tagShelf.tags,
                shelf,
                // A tag's items follow the filters like every other row.
                (shelf as? ShelfChoice.Tag)?.let { tag -> tagShelf.items[tag.name] }.orEmpty()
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
    val dialStops = remember(browse) { dialStops(browse) }
    val dialLetters = remember(dialStops) { dialStops.map(DialStop::letter) }
    val resources = LocalResources.current
    val dialDescriptions = remember(dialLetters, resources) {
        dialLetters.associateWith { letter -> resources.getString(R.string.launcher_alphabet_rail_description, letter.toString()) }
    }
    val browseState = rememberLazyListState()
    val dialState = rememberV2EdgeDialState()
    // One lambda for the screen's life: a new one would recompose every row that reads the local.
    val dialFraction = remember(dialState) { { dialState.fraction } }

    var filterSheetOpen by rememberSaveable { mutableStateOf(initialFilterSheetOpen) }
    // The sheet takes focus and lowers the keyboard; it comes back on close only if it was up.
    var keyboardBeforeSheet by remember { mutableStateOf(false) }
    var keyboardRestores by remember { mutableIntStateOf(0) }
    var fieldFocused by remember { mutableStateOf(false) }
    val openFilterSheet = {
        // Ask the window whether the IME is actually showing: a focused field with a hardware
        // keyboard or a dismissed soft keyboard must not raise it again when the sheet closes.
        val window = view.rootView
        keyboardBeforeSheet = ViewCompat.getRootWindowInsets(window)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        filterSheetOpen = true
    }

    val textLayouts = rememberV2TextLayouts()
    CompositionLocalProvider(LocalV2TextLayouts provides textLayouts, LocalNumberChoice provides numberChoice) {
    SearchSurfaceV2(
        modifier = modifier.then(numberChoice.modifier),
        query = query,
        mode = pillMode,
        placeholder = placeholder,
        actionLabel = actionLabel,
        onQueryChange = onType,
        onEnter = pressEnter,
        onGo = pressEnter,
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
        dial = { list ->
            V2EdgeDial(
                letters = dialLetters,
                letterDescription = { letter -> dialDescriptions[letter].orEmpty() },
                onSelect = { index -> dialStops.getOrNull(index)?.let { stop -> browseState.requestScrollToItem(stop.entry) } },
                state = dialState,
            ) {
                CompositionLocalProvider(LocalDialFraction provides dialFraction, content = list)
            }
        },
        aboveField = if (quickActions.isNotEmpty() || filterActions != null) {
            {
                SearchFieldLine(
                    line = fieldLine(
                        query = query,
                        mode = listMode,
                        hasActions = quickActions.isNotEmpty(),
                        hasFilters = filterActions != null,
                        wantsFilters = lineChoice.wantsFilters(query),
                    ),
                    choice = lineChoice,
                    actions = quickActions,
                    enterTarget = highlighted,
                    onLaunch = onLaunchRow,
                    icons = icons,
                    filters = filters,
                    onlineAvailable = onlineAvailable,
                    filterActions = filterActions,
                    onOpenSheet = openFilterSheet,
                )
            }
        } else {
            null
        },
        notice = if (notices.showsOver(query)) {
            { SearchNoticePill(notices) }
        } else {
            null
        },
        pillActions = if (filterActions != null) {
            { tint -> SearchPillFilterButton(filters = filters, tint = tint, onOpenFilters = openFilterSheet) }
        } else {
            null
        },
        lazyContent = {
            BrowseList(
                shown = browseShown,
                query = keptBrowse.query,
                entries = keptBrowse.entries,
                listState = browseState,
                dial = dialState,
                onSelectShelf = { choice -> shelfToken = choice.token },
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                onLaunch = onLaunchRow,
                onShowActions = onShowActions,
                gridColumns = columns,
                // With tabs the list starts at the top, so a short tab (a locked space) keeps the tabs where the finger was.
                anchorTop = profileTabs.isNotEmpty(),
                onToggleProfile = { shown, kind -> chosenProfile = toggledProfile(profileTabs, shown, kind) },
                onUnlockProfile = onUnlockProfile,
                filtered = filters.isNarrowed,
                onResetFilters = filterActions?.onReset,
            )
            if (!browseShown) {
                TypedQueryList(
                    query = query,
                    builtFor = sectionsQuery ?: query,
                    sections = sections,
                    layout = remember(columns, filters, filterActions != null, onShareMorePhotos != null) {
                        CardLayout(columns, filters, opensKinds = filterActions != null, sharesSomePhotos = onShareMorePhotos != null)
                    },
                    highlighted = highlighted,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount,
                    onLaunch = onLaunchRow,
                    onShowActions = onShowActions,
                    onDismissAccessRow = onDismissAccessRow,
                    onOpenKind = filterActions?.onToggle,
                    onResetFilters = filterActions?.onReset,
                    onShareMorePhotos = onShareMorePhotos,
                    onAllowDocuments = rememberDocumentsAccessAsk(filters, sections),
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
        if (keyboardRestores == 0 || !focusReady) return@LaunchedEffect
        withFrameNanos { }
        runCatching { raiseKeyboard() }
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
    dial: V2EdgeDialState,
    onSelectShelf: (ShelfChoice) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    gridColumns: Int? = null,
    anchorTop: Boolean = false,
    onToggleProfile: (shown: ProfileKind?, tapped: ProfileKind) -> Unit = { _, _ -> },
    onUnlockProfile: (ProfileKind) -> Unit = {},
    /** Whether the filters are narrowed, so an empty list is their doing and says so. */
    filtered: Boolean = false,
    onResetFilters: (() -> Unit)? = null,
) {
    val shownQuery = remember { QueryMark() }
    if (!shown) {
        // Shown again later, it starts at the top, as a list composed afresh would.
        shownQuery.value = null
    } else if (shownQuery.value != query) {
        listState.requestScrollToItem(0)
        shownQuery.value = query
    }
    // A line that arrives above a list resting at its top (the first favourite, a pinned tag) shows, rather
    // than sitting out of sight above the row the list would hold on to.
    val shownTop = remember { QueryMark() }
    val top = entries.firstOrNull()?.key?.toString()
    if (shownTop.value != top) {
        val rests = Snapshot.withoutReadObservation { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
        if (shownTop.value != null && rests) listState.requestScrollToItem(0)
        shownTop.value = top
    }
    val listModifier = Modifier.keptHidden(hidden = !shown).fillMaxSize()
    if (entries.isEmpty() && filtered) {
        Box(modifier = listModifier, contentAlignment = Alignment.BottomCenter) {
            V2Message(
                text = stringResource(R.string.launcher_nothing_filtered),
                actionLabel = stringResource(R.string.filter_reset),
                onAction = onResetFilters,
            )
        }
        return
    }
    val dimmedAlpha = if (gridColumns != null) OtherTilesAlpha else OtherRowsAlpha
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
                    is BrowseEntry.Label -> 0
                    is BrowseEntry.Row -> 1
                    is BrowseEntry.LetterLabel -> 2
                    is BrowseEntry.Shelf -> 3
                    is BrowseEntry.TagEmpty -> 4
                    is BrowseEntry.GridRow -> 5
                    is BrowseEntry.ProfileLocked -> 6
                }
            },
        ) { index ->
            when (val entry = entries[index]) {
                is BrowseEntry.Label -> BrowseSectionLabel(entry.kind, Modifier.dimmedBy(dial, letter = null, dimmedAlpha))
                is BrowseEntry.LetterLabel -> V2SectionLabelRow(
                    title = entry.letter.toString(),
                    modifier = Modifier.fillMaxWidth().dimmedBy(dial, entry.letter, dimmedAlpha),
                )
                is BrowseEntry.Shelf -> BrowseShelfLine(
                    shelf = entry,
                    onSelect = onSelectShelf,
                    onToggleProfile = { kind -> onToggleProfile(entry.profile, kind) },
                )
                is BrowseEntry.TagEmpty -> V2Message(stringResource(R.string.launcher_tag_empty))
                is BrowseEntry.Row -> BrowseRow(
                    entry = entry,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    modifier = Modifier.dimmedBy(dial, dialLetter(entry, entry.result), dimmedAlpha),
                )
                is BrowseEntry.GridRow -> SearchGridLine(
                    results = entry.results,
                    columns = gridColumns ?: SHELF_COLUMNS,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    // A letter's apps can start mid-line and run on to the next, so each tile answers for itself.
                    cellModifier = { result -> Modifier.dimmedBy(dial, dialLetter(entry, result), dimmedAlpha) },
                )
                is BrowseEntry.ProfileLocked -> ProfileLockedNote(kind = entry.kind, onUnlock = { onUnlockProfile(entry.kind) })
            }
        }
    }
}

/** How far the shelf's words fade out at a side with more to scroll to. */
private val ShelfFadeEdge = 24.dp

/** What is left of every other letter's rows while the edge dial is out. */
private const val OtherRowsAlpha = 0.32f

/** What is left of every other tile. Lower than for rows, as a grid has no headings to show where a letter starts. */
private const val OtherTilesAlpha = 0.24f

/** Steps back to [dimmed] while [dial] reads a letter other than [letter], and returns as the dial goes. */
private fun Modifier.dimmedBy(dial: V2EdgeDialState, letter: Char?, dimmed: Float): Modifier = graphicsLayer {
    val reading = dial.letter
    alpha = if (reading == null || reading == letter) 1f else 1f - (1f - dimmed) * dial.fraction.coerceIn(0f, 1f)
}

/** One row of a card, which draws only the corners its place in the card has. */
@Composable
private fun BrowseRow(
    entry: BrowseEntry.Row,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = cardShape(entry.place)
    Box(modifier.background(LauncherTheme.colors.tile, shape).clip(shape)) {
        ProductionResultRow(
            result = entry.result,
            isHighlighted = false,
            topHit = false,
            icons = icons,
            iconStyleKey = iconStyleKey,
            badgeCount = badgeCount(entry.result),
            onLaunch = onLaunch,
            onShowActions = onShowActions,
            // Every row here is an app unless it says otherwise.
            showKind = entry.result !is AppResult,
            swipeShape = shape,
        )
    }
}

@Composable
private fun BrowseSectionLabel(kind: ResultSectionKind, modifier: Modifier = Modifier) {
    val title = when (kind) {
        ResultSectionKind.Applications -> R.string.launcher_section_applications
        ResultSectionKind.Hidden -> R.string.launcher_section_hidden
        else -> return
    }
    V2SectionLabelRow(title = stringResource(title), modifier = modifier.fillMaxWidth())
}

/** The top hit's plate, as [SearchResultRowBody] draws it, for a row body that draws none. */
@Composable
private fun Modifier.topHitPlate(shape: Shape, inCard: Boolean): Modifier {
    val colors = LauncherTheme.colors
    return background(if (inCard) colors.tile2 else colors.glass, shape).border(V2Spacing.hairline, colors.glassLine, shape)
}

/** Whether the keyboard is up or on its way up; false from the moment Back starts to lower it. */
private fun View.isKeyboardUp(): Boolean =
    ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true

/** The query a list last started from; a plain holder, since changing it must not recompose. */
private class QueryMark {
    var value: String? = null
}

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
internal fun Modifier.keptHidden(hidden: Boolean): Modifier {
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

/** The latest window bounds of a row or its icon, read only when a tap launches from it. */
private class RectMark {
    var value: Rect? = null
}

@Composable
internal fun ProductionResultRow(
    result: LauncherResult,
    isHighlighted: Boolean,
    topHit: Boolean,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    highlight: Boolean = topHit,
    showKind: Boolean = true,
    /** What a swiped row is drawn on, opaque, and its place in its card; see [RowSwipe]. */
    swipeGround: Color = LauncherTheme.colors.tile,
    swipeShape: Shape = LauncherTheme.shapes.group,
    /** Set for a row of the typed list's cards, which say the kind over the rows. */
    card: CardRow? = null,
) {
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val kind = if (result is QuickActionResult) quickActionTitle(result.action) else stringResource(kindLabel(result))
    val dragGuard = remember { DragSlopGuard() }
    val shape = if (card != null) LauncherTheme.shapes.group else LauncherTheme.shapes.row
    // Without the kind on its row, an app of another profile still says so to TalkBack; its badge shows it.
    val spokenProfile = kind.takeIf { card != null && result.isFromOtherProfile() }
    val rowActions = LocalResultRowActions.current
    val rowFavorites = LocalRowFavorites.current
    val resources = LocalResources.current
    val rowBounds = remember { RectMark() }
    val iconBounds = remember { RectMark() }
    RowSwipe(result = result, ground = swipeGround, shape = swipeShape) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> rowBounds.value = coordinates.boundsInWindow() }
            .resultRowFeedback(dragGuard, shape)
            // V2ResultRow paints its own top-hit plate; the online bodies have none, so the row does.
            .then(if (highlight && (result is ArticleResult || result is WebsiteResult)) Modifier.topHitPlate(shape, inCard = card != null) else Modifier)
            .combinedClickable(
                interactionSource = null,
                indication = if (card != null && highlight) V2FillIndication(LauncherTheme.colors.tile3) else selectionIndication(),
                role = Role.Button,
                onClickLabel = openLabel,
                onLongClickLabel = actionsLabel,
                onLongClick = { onShowActions(result) },
                onClick = { if (!dragGuard.dragged) onLaunch(result, iconBounds.value ?: rowBounds.value) },
            )
            .semantics {
                if (isHighlighted) selected = true
                if (spokenProfile != null) stateDescription = spokenProfile
                customActions = listOf(
                    CustomAccessibilityAction(actionsLabel) {
                        onShowActions(result)
                        true
                    },
                ) + rowSwipeAccessibilityActions(result, rowFavorites, rowActions, resources)
            },
    ) {
        when {
            result is ArticleResult -> ArticleRowBody(result = result, topHit = topHit, icons = icons, iconStyleKey = iconStyleKey)
            result is WebsiteResult -> WebsiteRowBody(result = result, topHit = topHit, icons = icons, iconStyleKey = iconStyleKey)
            card != null -> CardRowBody(
                result = result,
                topHit = topHit,
                highlight = highlight,
                card = card,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                onLeadingBounds = { bounds -> iconBounds.value = bounds },
            )
            else -> SearchResultRowBody(
                title = result.title,
                subtitle = result.subtitle,
                kind = kind.takeIf { showKind },
                topHit = topHit,
                highlight = highlight,
                drawsPlate = !bringsOwnPlate(result),
                leading = {
                    Box(Modifier.onGloballyPositioned { coordinates -> iconBounds.value = coordinates.boundsInWindow() }) {
                        ProductionRowIcon(
                            result = result,
                            // The lit row is already a shade up, so its icon stands on it as on the page.
                            icons = if (topHit) icons else icons.onCard,
                            iconStyleKey = iconStyleKey,
                            // The count stands at the end of the row, so the icon keeps only its profile mark.
                            badgeCount = 0,
                        )
                    }
                },
                count = badgeCount,
                trailing = null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    }
}

@Composable
internal fun ProductionRowIcon(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    /** The slot an app's own icon fills. */
    plateSize: Dp = V2Spacing.leadingPlate,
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
            Box(modifier = Modifier.size(plateSize)) {
                AsyncIcon(
                    key = Triple(result.id, iconStyleKey, icons),
                    size = plateSize,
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
internal fun ProductionAnswerCard(
    result: LauncherResult,
    command: Command,
    isHighlighted: Boolean,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
) {
    val colors = LauncherTheme.colors
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val dragGuard = remember { DragSlopGuard() }
    val haptics = LocalHapticFeedback.current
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
    // Taps on this answer's Copy. Keyed on the answer, so a keystroke that changes it is back to
    // "Copy" at once. The button cuts between its two states: the answer never moves while typing.
    val copies = remember(answer) { mutableIntStateOf(0) }
    val copied = copies.intValue > 0
    if (copied) {
        LaunchedEffect(copies.intValue) {
            delay(CopiedMs)
            copies.intValue = 0
        }
    }
    val copy = {
        onLaunch(result, null)
        haptics.performV2Haptic(V2HapticType.Drop)
        copies.intValue++
        Unit
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .resultRowFeedback(dragGuard, shape)
            .combinedClickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClickLabel = openLabel,
                onLongClickLabel = actionsLabel,
                onLongClick = { onShowActions(result) },
                onClick = { if (!dragGuard.dragged) copy() },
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
                    label = stringResource(if (copied) R.string.action_copied else R.string.action_copy),
                    onClick = copy,
                    compact = true,
                    leading = { V2Icon(if (copied) V2Glyphs.Check else V2Glyphs.Copy, V2Spacing.actionGlyph, colors.onInverse) },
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

/** Whether [this] is an app or shortcut of a work or private profile. */
internal fun LauncherResult.isFromOtherProfile(): Boolean = when (this) {
    is AppResult -> app.profile != ProfileKind.Personal
    is ShortcutResult -> shortcut.profile != ProfileKind.Personal
    else -> false
}

internal fun kindLabel(result: LauncherResult): Int = when (result) {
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

/**
 * The shelf's choices as words on one scrolling line, or the name of another profile, then a button
 * for each profile besides the owner's: pressed in while it shows, and back from there on a second tap.
 */
@Composable
private fun BrowseShelfLine(
    shelf: BrowseEntry.Shelf,
    onSelect: (ShelfChoice) -> Unit,
    onToggleProfile: (ProfileKind) -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = V2Spacing.touchTarget), verticalAlignment = Alignment.CenterVertically) {
        if (shelf.choices.isEmpty()) {
            val name = shelf.profile?.takeIf { kind -> kind != ProfileKind.Personal }
            Box(Modifier.weight(1f)) {
                if (name != null) V2SectionLabelRow(title = stringResource(profileTabLabel(name)), modifier = Modifier.fillMaxWidth())
            }
        } else {
            ShelfTabs(shelf, onSelect, Modifier.weight(1f))
        }
        for (tab in shelf.tabs) {
            if (tab.kind == ProfileKind.Personal) continue
            val isShown = tab.kind == shelf.profile
            V2IconButton(
                glyph = if (tab.kind == ProfileKind.Private) FilterGlyphs.Lock else ProfileGlyphs.Work,
                label = stringResource(profileTabLabel(tab.kind)),
                onClick = { onToggleProfile(tab.kind) },
                plate = if (isShown) V2IconPlate.Inverse else V2IconPlate.Glass,
                modifier = Modifier.semantics { selected = isShown },
            )
        }
    }
}

/** Each choice as a word, the chosen one in full ink; the icons under them say the rest. */
@Composable
private fun ShelfTabs(shelf: BrowseEntry.Shelf, onSelect: (ShelfChoice) -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val scroll = rememberScrollState()
    Row(modifier.horizontalFadingEdges(scroll, ShelfFadeEdge).horizontalScroll(scroll).selectableGroup()) {
        for (choice in shelf.choices) {
            val isChosen = choice == shelf.chosen
            Box(
                modifier = Modifier
                    .heightIn(min = V2Spacing.touchTarget)
                    .selectable(
                        selected = isChosen,
                        interactionSource = null,
                        indication = V2FocusRing,
                        role = Role.Tab,
                        onClick = { onSelect(choice) },
                    )
                    .padding(horizontal = V2Spacing.resultRowPaddingStart),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = shelfLabel(choice),
                    style = LauncherTheme.typography.body,
                    color = if (isChosen) colors.text else colors.text2,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun shelfLabel(choice: ShelfChoice): String = when (choice) {
    is ShelfChoice.Tag -> choice.name
    is ShelfChoice.Section -> stringResource(
        when (choice.kind) {
            ResultSectionKind.Favorites -> R.string.launcher_section_favorites
            ResultSectionKind.Recent -> R.string.launcher_section_recent
            else -> R.string.launcher_section_suggested
        },
    )
}
