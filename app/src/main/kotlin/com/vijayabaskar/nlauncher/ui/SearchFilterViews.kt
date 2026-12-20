package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.tags.horizontalFadingEdges
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The kinds the chip line above the keyboard offers, most asked for first. The sheet lists them all. */
private val QuickFilterKinds = listOf(
    ResultFilter.Apps,
    ResultFilter.Contacts,
    ResultFilter.Shortcuts,
    ResultFilter.Files,
    ResultFilter.Events,
    ResultFilter.Settings,
    ResultFilter.Actions,
)

/** The kinds in the sheet: on the phone first, then the online ones under the Online chip. */
private val LocalFilterKinds = ResultFilter.entries.filterNot(ResultFilter::online)
private val OnlineFilterKinds = ResultFilter.entries.filter(ResultFilter::online)

/** How far the filter button's dot sits from the funnel's centre. */
private val FilterDotOffset = 7.dp
private val FilterDotSize = 6.dp
private val SheetHorizontalPadding = 20.dp
private val TileCircle = V2Spacing.folderCircle

@StringRes
internal fun filterLabel(filter: ResultFilter): Int = when (filter) {
    ResultFilter.Apps -> R.string.filter_apps
    ResultFilter.Shortcuts -> R.string.filter_shortcuts
    ResultFilter.Contacts -> R.string.filter_contacts
    ResultFilter.Events -> R.string.filter_events
    ResultFilter.Files -> R.string.filter_files
    ResultFilter.Settings -> R.string.filter_settings
    ResultFilter.Articles -> R.string.filter_articles
    ResultFilter.Websites -> R.string.filter_websites
    ResultFilter.Places -> R.string.filter_places
    ResultFilter.Actions -> R.string.filter_actions
}

/** A chip reads as chosen only once the session is narrowed: at the defaults nothing is picked out. */
private fun SearchFilters.picks(filter: ResultFilter): Boolean = isNarrowed && allows(filter)

/**
 * One glyph button on the search pill, such as the eye or the filter button: a 44 dp target with
 * the glyph in [tint], and a dot when [active] says it changes what Search shows.
 */
@Composable
internal fun PillGlyphButton(
    glyph: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget - 4.dp)
            .clip(CircleShape)
            .v2PressScale()
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(glyph, V2Spacing.askPillCompactGlyph, tint)
        if (active) {
            Box(
                Modifier
                    .offset(x = FilterDotOffset, y = FilterDotOffset)
                    .size(FilterDotSize)
                    .background(tint, CircleShape),
            )
        }
    }
}

/** The eye and filter buttons the pill shows beside ⋯ while nothing is typed. */
@Composable
internal fun SearchPillFilterButtons(
    filters: SearchFilters,
    tint: Color,
    onShowHidden: (Boolean) -> Unit,
    onOpenFilters: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PillGlyphButton(
            glyph = if (filters.showHidden) FilterGlyphs.Eye else FilterGlyphs.EyeOff,
            description = stringResource(if (filters.showHidden) R.string.filter_hide_hidden else R.string.filter_show_hidden),
            tint = tint,
            active = filters.showHidden,
            onClick = { onShowHidden(!filters.showHidden) },
        )
        PillGlyphButton(
            glyph = FilterGlyphs.Filter,
            description = stringResource(if (filters.isNarrowed) R.string.filter_button_narrowed else R.string.filter_button),
            tint = tint,
            active = filters.isNarrowed,
            onClick = onOpenFilters,
        )
    }
}

/**
 * The quick filters above the keyboard while typing: Online (only while online results are on),
 * a hairline, then the common kinds, on one line that scrolls sideways; the funnel at the end opens
 * the sheet with every kind.
 */
@Composable
internal fun FilterChipsLine(
    filters: SearchFilters,
    onlineAvailable: Boolean,
    onToggle: (ResultFilter) -> Unit,
    onSetOnline: (Boolean) -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val scroll = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = V2Spacing.searchMargin, end = V2Spacing.searchMargin - 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scroll, ChipLineFade)
                .horizontalScroll(scroll)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onlineAvailable) {
                V2Chip(
                    label = stringResource(R.string.filter_online),
                    selected = filters.showsOnline,
                    leading = { V2Icon(V2Glyphs.Globe, V2Spacing.iconSmall, androidx.compose.material3.LocalContentColor.current) },
                    onClick = { onSetOnline(!filters.showsOnline) },
                )
                Box(Modifier.width(V2Spacing.hairline).height(20.dp).background(colors.line))
            }
            QuickFilterKinds.forEach { filter ->
                V2Chip(
                    label = stringResource(filterLabel(filter)),
                    selected = filters.picks(filter),
                    onClick = { onToggle(filter) },
                )
            }
        }
        PillGlyphButton(
            glyph = FilterGlyphs.Filter,
            description = stringResource(R.string.filter_more),
            tint = colors.text,
            active = filters.isNarrowed,
            onClick = onOpenSheet,
        )
    }
}

private val ChipLineFade = 24.dp

/**
 * The filter sheet: an opaque panel that closes with a pull down, Back or a tap outside. Online
 * results on top (or where to turn them on), every kind with its glyph, then hidden items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    filters: SearchFilters,
    onlineAvailable: Boolean,
    onToggle: (ResultFilter) -> Unit,
    onSetOnline: (Boolean) -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.filter_sheet_title)
    V2BottomSheet(onDismiss = onDismiss, title = title) {
        FilterSheetContent(filters, onlineAvailable, onToggle, onSetOnline, onShowHidden, onReset)
    }
}

/** The sheet's body, apart from the sheet so a screenshot can draw it in place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheetContent(
    filters: SearchFilters,
    onlineAvailable: Boolean,
    onToggle: (ResultFilter) -> Unit,
    onSetOnline: (Boolean) -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SheetHorizontalPadding, end = SheetHorizontalPadding, bottom = V2Spacing.cardGap),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.cardGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = V2Spacing.touchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.filter_sheet_title),
                style = typography.sheetTitle,
                color = colors.text,
                modifier = Modifier.weight(1f),
            )
            if (filters.isNarrowed || filters.showHidden) {
                V2ActionButton(
                    label = stringResource(R.string.filter_sheet_reset),
                    onClick = onReset,
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            }
        }
        FilterGroup {
            if (onlineAvailable) {
                FilterChip(
                    label = stringResource(R.string.filter_online_results),
                    glyph = V2Glyphs.Globe,
                    selected = filters.showsOnline,
                    onClick = { onSetOnline(!filters.showsOnline) },
                )
            } else {
                Text(
                    text = stringResource(R.string.filter_sheet_online_off),
                    style = typography.subtitle,
                    color = colors.text2,
                    modifier = Modifier.padding(vertical = V2Spacing.stackGap),
                )
            }
        }
        SheetHairline()
        Text(
            text = stringResource(R.string.filter_sheet_hint),
            style = typography.subtitle,
            color = colors.text2,
        )
        FilterGroup {
            LocalFilterKinds.forEach { filter -> KindChip(filter, filters, onToggle) }
            if (onlineAvailable) OnlineFilterKinds.forEach { filter -> KindChip(filter, filters, onToggle) }
        }
        SheetHairline()
        FilterGroup {
            FilterChip(
                label = stringResource(R.string.filter_hidden),
                glyph = if (filters.showHidden) FilterGlyphs.Eye else FilterGlyphs.EyeOff,
                selected = filters.showHidden,
                onClick = { onShowHidden(!filters.showHidden) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) { content() }
}

@Composable
private fun KindChip(filter: ResultFilter, filters: SearchFilters, onToggle: (ResultFilter) -> Unit) {
    FilterChip(
        label = stringResource(filterLabel(filter)),
        glyph = FilterGlyphs.of(filter),
        selected = filters.picks(filter),
        onClick = { onToggle(filter) },
    )
}

@Composable
private fun FilterChip(label: String, glyph: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    V2Chip(
        label = label,
        selected = selected,
        leading = { V2Icon(glyph, V2Spacing.iconSmall, androidx.compose.material3.LocalContentColor.current) },
        onClick = onClick,
    )
}

@Composable
private fun SheetHairline() {
    Box(Modifier.fillMaxWidth().height(V2Spacing.hairline).background(LauncherTheme.colors.line))
}

@StringRes
private fun profileTabLabel(kind: ProfileKind): Int = when (kind) {
    ProfileKind.Personal -> R.string.profile_tab_personal
    ProfileKind.Work -> R.string.profile_tab_work
    ProfileKind.Private -> R.string.profile_tab_private
}

/** Personal / Work / Private over the app list. */
@Composable
internal fun ProfileTabsRow(
    tabs: List<ProfileTab>,
    selected: ProfileKind,
    onSelect: (ProfileKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = tabs.map { tab -> stringResource(profileTabLabel(tab.kind)) }
    V2SegmentedControl(
        options = labels,
        selectedIndex = tabs.indexOfFirst { tab -> tab.kind == selected }.coerceAtLeast(0),
        onSelect = { index -> tabs.getOrNull(index)?.let { tab -> onSelect(tab.kind) } },
        compact = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = V2Spacing.stackGap),
    )
}

/** A locked private space or paused work profile: what it means, and the button that opens it. */
@Composable
internal fun ProfileLockedNote(kind: ProfileKind, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val isPrivate = kind == ProfileKind.Private
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.sectionPadding, vertical = V2Spacing.cardGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.cardGap),
    ) {
        V2Icon(if (isPrivate) FilterGlyphs.Lock else ProfileGlyphs.Work, V2Spacing.leadingGlyph, colors.text)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(if (isPrivate) R.string.profile_tab_locked_title else R.string.profile_tab_paused_title),
                style = typography.body,
                color = colors.text,
            )
            if (isPrivate) {
                Text(text = stringResource(R.string.profile_tab_locked_hint), style = typography.subtitle, color = colors.text2)
            }
        }
        V2ActionButton(
            label = stringResource(if (isPrivate) R.string.profile_tab_unlock else R.string.profile_tab_resume),
            onClick = onUnlock,
            compact = true,
        )
    }
}

/**
 * One line of the grid: [results] as icon tiles with labels, [columns] to a line, so a short last
 * line keeps its tiles under the ones above. Apps fill their circle like the Suggested row; other
 * kinds draw their glyph or picture on a glass circle.
 */
@Composable
internal fun SearchGridLine(
    results: List<LauncherResult>,
    columns: Int,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = GridLineGap / 2),
        verticalAlignment = Alignment.Top,
    ) {
        results.forEach { result ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                SearchGridTile(result, icons, iconStyleKey, badgeCount(result), onLaunch, onShowActions)
            }
        }
        repeat(columns - results.size) { Spacer(Modifier.weight(1f)) }
    }
}

private val GridLineGap: Dp = 10.dp

@Composable
private fun SearchGridTile(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
) {
    val colors = LauncherTheme.colors
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))
    val liftState = rememberV2LiftState()
    val scope = rememberCoroutineScope()
    val animationsDisabled = rememberAnimationsDisabled()
    var liftJob by remember { mutableStateOf<Job?>(null) }
    val fillsCircle = result is AppResult || result is ShortcutResult
    Box(
        modifier = Modifier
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
            }
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        V2AppCircle(
            label = result.title,
            surface = V2AppCircleSurface.Glass,
            size = TileCircle,
            iconSize = if (fillsCircle) TileCircle else V2Spacing.leadingGlyph,
            compactLabel = true,
            labelGap = 6.dp,
            badge = if (badgeCount > 0) {
                { IconBadge(count = badgeCount) }
            } else {
                null
            },
        ) { _ ->
            if (fillsCircle) {
                AsyncIcon(
                    key = Pair(result.id, iconStyleKey),
                    size = TileCircle,
                    load = { sizePx -> icons.load(result, sizePx) },
                    cached = { sizePx -> icons.cached(result, sizePx) },
                    lastShown = { icons.lastShown(result) },
                    placeholder = { V2Icon(V2Glyphs.Grid, V2Spacing.leadingGlyph, colors.text) },
                )
            } else {
                ProductionRowIcon(result = result, icons = icons, iconStyleKey = iconStyleKey, badgeCount = 0)
            }
        }
    }
}

/** The empty line a filtered list shows in place of rows. */
@Composable
internal fun FilteredEmptyLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.text2,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.cardGap, vertical = V2Spacing.cardGap)
            .semantics { stateDescription = text },
    )
}
