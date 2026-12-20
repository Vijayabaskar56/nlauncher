package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.vijayabaskar.nlauncher.ui.components.V2HighlightState
import com.vijayabaskar.nlauncher.ui.components.V2PlacementState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.rememberV2HighlightState
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberV2PlacementState
import com.vijayabaskar.nlauncher.ui.components.v2AnimatePlacement
import com.vijayabaskar.nlauncher.ui.components.v2HighlightPlate
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import com.vijayabaskar.nlauncher.ui.components.v2ListEnter
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.tags.TagChipsLine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    val topResults = if (sectionsAnswerQuery(query, sections)) enterCandidates(sections) else emptyList()
    val launchTarget = launchTarget(topResults)
    val highlighted = highlightedResult(query, topResults)
    val searchLabel = stringResource(R.string.launcher_search_label)
    val settingsLabel = stringResource(R.string.launcher_settings)
    val allAppsLabel = stringResource(R.string.launcher_title_all_apps)
    val wallpaperLabel = stringResource(R.string.home_edit_wallpaper)
    val hiddenAppsLabel = stringResource(R.string.hidden_apps_title)
    val tagsLabel = stringResource(R.string.launcher_tags)
    val placeholder = stringResource(R.string.launcher_search_placeholder)
    val actionLabel = enterActionLabel(launchTarget)
    val enterDescription = launchTarget?.let { result -> launchDescription(result) }
    val overflowActions = listOfNotNull(
        V2OverflowAction(settingsLabel, V2Glyphs.Settings) { onOpenSettings() },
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

    val appsSection = if (listMode == SearchListMode.Browse) {
        sections.firstOrNull { section -> section.kind == ResultSectionKind.Applications }
    } else {
        null
    }
    val railJumps = remember(appsSection?.results) {
        appsSection?.results?.let { results -> alphabetJumps(results.map(LauncherResult::title)) }.orEmpty()
    }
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
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val animationsOff = rememberAnimationsDisabled()
    val appRowOffsets = remember { mutableStateMapOf<String, Int>() }
    val railScrollJob = remember { mutableStateOf<Job?>(null) }
    val railNearThresholdPx = with(density) { V2Spacing.railNearThreshold.toPx() }
    val placement = rememberV2PlacementState()

    fun selectRail(letter: Char) {
        railHint = letter.toString()
        val jump = railJumps.firstOrNull { jump ->
            jump.letter.firstOrNull()?.uppercaseChar() == letter.uppercaseChar()
        } ?: return
        val result = appsSection?.results?.getOrNull(jump.rowIndex) ?: return
        val offset = appRowOffsets[result.id] ?: return
        railScrollJob.value?.cancel()
        railScrollJob.value = scope.launch {
            val nearby = kotlin.math.abs(offset - scrollState.value) <= railNearThresholdPx
            if (nearby && !animationsOff) {
                scrollState.animateScrollTo(offset, tween(V2Motion.pageChangeMs, easing = V2Motion.pageChangeEasing))
            } else {
                scrollState.scrollTo(offset)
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

    SearchSurfaceV2(
        modifier = modifier,
        query = query,
        mode = pillMode,
        placeholder = placeholder,
        actionLabel = actionLabel,
        onQueryChange = onQueryChange,
        onEnter = { launchTarget?.let(onLaunchRow) },
        onGo = { launchTarget?.let(onLaunchRow) },
        overflowActions = overflowActions,
        fieldModifier = Modifier
            .focusRequester(focusRequester)
            .semantics { hintText = searchLabel },
        enterContentDescription = enterDescription,
        topInset = statusTop,
        bottomMargin = bottomMargin,
        bottomPadding = bottomPadding,
        horizontalInset = sideInset,
        railWidth = if (railContent != null) V2Spacing.alphabetRailWidth else 0.dp,
        autoScrollKey = query,
        scrollToBottom = listMode == SearchListMode.Matches,
        scrollState = scrollState,
        rail = railContent,
        aboveField = if (quickActions.isNotEmpty()) {
            { QuickActionPills(actions = quickActions, enterTarget = launchTarget, onLaunch = onLaunchRow) }
        } else {
            null
        },
    ) {
        if (listMode == SearchListMode.Browse) {
            BlankQueryContent(
                sections = sections,
                tagShelf = tagShelf,
                onManageTags = onManageTags,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                onLaunch = onLaunchRow,
                onShowActions = onShowActions,
                enter = enter,
                appRowModifier = { result ->
                    Modifier.onGloballyPositioned { coordinates ->
                        appRowOffsets[result.id] = coordinates.positionInParent().y.toInt()
                    }
                },
            )
        } else {
            TypedQueryContent(
                query = query,
                sections = sections,
                highlighted = highlighted,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                onLaunch = onLaunchRow,
                onShowActions = onShowActions,
                placement = placement,
                onDismissAccessRow = onDismissAccessRow,
            )
        }
    }
}

@Composable
private fun ColumnScope.BlankQueryContent(
    sections: List<ResultSection>,
    tagShelf: TagShelf,
    onManageTags: (() -> Unit)?,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    enter: V2EnterOnce,
    appRowModifier: (LauncherResult) -> Modifier,
) {
    // Kvaesitso-style: Favourites and the pinned tags as chips; a tag's chip shows its items where the favourites were.
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    val shownTag = selectedTag?.takeIf { tag -> tag in tagShelf.tags }
    if (tagShelf.tags.isNotEmpty()) {
        TagChipsRow(
            tags = tagShelf.tags,
            selected = shownTag,
            onSelect = { tag -> selectedTag = tag },
            onManageTags = onManageTags,
        )
    }
    if (shownTag != null) {
        val tagged = tagShelf.items[shownTag].orEmpty()
        V2SectionLabelRow(title = shownTag, modifier = Modifier.fillMaxWidth())
        if (tagged.isEmpty()) {
            Text(
                text = stringResource(R.string.launcher_tag_empty),
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.text2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.sectionPadding, vertical = V2Spacing.stackGap),
            )
        }
        tagged.forEach { result ->
            ProductionResultRow(
                result = result,
                isHighlighted = false,
                topHit = false,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount(result),
                onLaunch = onLaunch,
                onShowActions = onShowActions,
                modifier = Modifier.v2ListEnter(index = enter.indexFor("Tag-" + result.id), state = enter.stateFor("Tag-" + result.id)),
            )
        }
    }
    sections.forEach { section ->
        when (section.kind) {
            ResultSectionKind.Favorites -> {
                if (section.results.isNotEmpty() && shownTag == null) {
                    V2SectionLabelRow(
                        title = stringResource(R.string.launcher_section_favorites),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    section.results.forEach { result ->
                        ProductionResultRow(
                            result = result,
                            isHighlighted = false,
                            topHit = false,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                            modifier = Modifier.v2ListEnter(index = enter.indexFor("Favorites-" + result.id), state = enter.stateFor("Favorites-" + result.id)),
                        )
                    }
                }
            }
            ResultSectionKind.Recent -> {
                if (section.results.isNotEmpty()) {
                    V2SectionLabelRow(
                        title = stringResource(R.string.launcher_section_recent),
                        drawnTitle = stringResource(R.string.launcher_section_continue),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    section.results.forEach { result ->
                        ProductionResultRow(
                            result = result,
                            isHighlighted = false,
                            topHit = false,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                            modifier = Modifier.v2ListEnter(index = enter.indexFor("Recent-" + result.id), state = enter.stateFor("Recent-" + result.id)),
                        )
                    }
                }
            }
            ResultSectionKind.Suggested -> {
                val suggestedApps = section.results.filterIsInstance<AppResult>()
                if (suggestedApps.isNotEmpty()) {
                    V2SectionLabelRow(
                        title = stringResource(R.string.launcher_section_suggested),
                        drawnTitle = stringResource(R.string.launcher_section_suggested_now),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(SuggestedGap))
                    ProductionSuggestedRow(
                        apps = suggestedApps,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        onLaunch = onLaunch,
                        enter = enter,
                        enterNamespace = "Suggested",
                    )
                }
            }
            ResultSectionKind.Applications -> {
                if (section.results.isNotEmpty()) {
                    V2SectionLabelRow(
                        title = stringResource(R.string.launcher_section_applications),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    section.results.forEach { result ->
                        ProductionResultRow(
                            result = result,
                            isHighlighted = false,
                            topHit = false,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                            modifier = Modifier.v2ListEnter(index = enter.indexFor("Applications-" + result.id), state = enter.stateFor("Applications-" + result.id)).then(appRowModifier(result)),
                        )
                    }
                }
            }
            ResultSectionKind.Answer, ResultSectionKind.Results, ResultSectionKind.Web,
            ResultSectionKind.QuickActions, ResultSectionKind.Contacts, ResultSectionKind.Events, ResultSectionKind.Files,
            ResultSectionKind.Places, ResultSectionKind.Articles, ResultSectionKind.Websites,
            -> Unit
        }
    }
}

@Composable
private fun ColumnScope.TypedQueryContent(
    query: String,
    sections: List<ResultSection>,
    highlighted: LauncherResult?,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    placement: V2PlacementState,
    onDismissAccessRow: () -> Unit,
) {
    // Bottom up: the list is anchored at the search field, so the first section sits nearest it.
    // Quick actions are drawn as pills by the field, not as rows.
    val drawn = sections.filter { section ->
        section.results.isNotEmpty() && section.kind !in BrowseKinds && section.kind != ResultSectionKind.QuickActions
    }

    val highlightState = rememberV2HighlightState()
    val rowRects = remember { mutableStateMapOf<String, Rect>() }
    val disabled = rememberAnimationsDisabled()
    val highlightedId = highlighted?.id
    val targetRect = highlightedId?.let { rowRects[it] }
    LaunchedEffect(highlightedId, targetRect, disabled) {
        if (highlightedId == null || targetRect == null) {
            highlightState.hide(animate = !disabled)
        } else {
            highlightState.show(targetRect, animate = !disabled)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().v2HighlightPlate(highlightState)) {
        drawn.asReversed().forEach { section ->
            val onlyAsksForAccess = section.results.all { result -> result is AccessResult }
            if (section.kind == ResultSectionKind.Answer || onlyAsksForAccess) {
                // The access row speaks for several sources, so no one section's label goes over it.
                if (drawn.size > 1) Spacer(Modifier.height(V2Spacing.searchGap))
            } else {
                TypedSectionLabel(section)
            }
            val rows = if (section.kind == ResultSectionKind.Answer) section.results else section.results.asReversed()
            rows.forEach { result ->
                val command = (result as? CommandResult)?.command
                val rowModifier = Modifier
                    .v2AnimatePlacement(result.id, placement, anchorBottom = true)
                    .onGloballyPositioned { coordinates ->
                        rowRects[result.id] = coordinates.boundsInParent()
                    }
                when {
                    section.kind == ResultSectionKind.Answer && (command is Calculation || command is Conversion || command is CurrencyConversion) -> ProductionAnswerCard(
                        result = result,
                        command = command,
                        isHighlighted = result == highlighted,
                        onLaunch = onLaunch,
                        onShowActions = onShowActions,
                    )
                    result is AccessResult -> ProductionAccessRow(
                        result = result,
                        onAllow = { onLaunch(result) },
                        onDismiss = onDismissAccessRow,
                        modifier = rowModifier,
                    )
                    else -> ProductionResultRow(
                        result = result,
                        isHighlighted = result == highlighted,
                        topHit = result == highlighted,
                        highlight = false,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount(result),
                        onLaunch = onLaunch,
                        onShowActions = onShowActions,
                        modifier = rowModifier,
                    )
                }
            }
        }
        if (drawn.isEmpty()) {
            Text(
                text = stringResource(R.string.launcher_no_results, query),
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V2Spacing.cardGap, vertical = V2Spacing.cardGap),
            )
        }
    }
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
    val kind = stringResource(kindLabel(result))
    val dragGuard = remember { DragSlopGuard() }
    val liftState = rememberV2LiftState()
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    var liftJob by remember { mutableStateOf<Job?>(null) }
    val shape = if (result is WebsiteResult) LauncherTheme.shapes.card else LauncherTheme.shapes.row
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragGuard.dragged = false
                    val touchSlop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > touchSlop) dragGuard.dragged = true
                        if (!change.pressed) break
                    }
                }
            }
            .v2Lift(liftState, shape)
            .v2PressScale()
            // The pressed fill follows the row's rounded shape, never a square edge.
            .clip(shape)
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
            else -> V2ResultRow(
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
                trailing = if (result is ContactResult) {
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
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragGuard.dragged = false
                    val touchSlop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > touchSlop) dragGuard.dragged = true
                        if (!change.pressed) break
                    }
                }
            }
            .v2Lift(liftState, shape)
            .v2PressScale()
            // The pressed fill follows the row's rounded shape, never a square edge.
            .clip(shape)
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
private fun quickActionDescription(result: QuickActionResult): String =
    stringResource(R.string.quick_action_description, stringResource(quickActionLabel(result.action.kind)), result.display)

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
    if (result is QuickActionResult) return stringResource(quickActionLabel(result.action.kind))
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
    is QuickActionResult -> quickActionLabel(result.action.kind)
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
