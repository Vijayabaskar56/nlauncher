package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.V2SurfaceSpecs
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.tags.horizontalFadingEdges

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

/** The funnel's dot, where V2IconButton draws its own: this far from the glyph's centre. */
private val FilterDotOffset = 7.dp
private val FilterDotSize = 6.dp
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
    ResultFilter.Actions -> R.string.filter_actions
}

/**
 * The funnel after the typed chips, which opens the sheet. Drawn here and not by V2IconButton: that
 * one fades its dot, and this one stands in the typed chip line, where nothing may animate.
 */
@Composable
private fun ChipLineFunnel(narrowed: Boolean, description: String, onClick: () -> Unit) {
    val tint = LauncherTheme.colors.text
    Box(
        modifier = Modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = onClick)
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
        V2Icon(FilterGlyphs.Filter, V2Spacing.askPillCompactGlyph, tint)
        if (narrowed) {
            Box(
                Modifier
                    .offset(x = FilterDotOffset, y = FilterDotOffset)
                    .size(FilterDotSize)
                    .background(tint, CircleShape),
            )
        }
    }
}

/**
 * The eye and filter buttons the pill shows beside ⋯ while nothing is typed. The pill leaves its
 * content gap before ⋯; the row gives that gap up, so the three glyphs stand evenly apart.
 */
@Composable
internal fun SearchPillFilterButtons(
    filters: SearchFilters,
    tint: Color,
    onShowHidden: (Boolean) -> Unit,
    onOpenFilters: () -> Unit,
) {
    Row(
        modifier = Modifier.layout { measurable, constraints ->
            val row = measurable.measure(constraints)
            layout(row.width - V2Spacing.askPillCompactContentGap.roundToPx(), row.height) { row.placeRelative(0, 0) }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V2IconButton(
            glyph = if (filters.showHidden) FilterGlyphs.Eye else FilterGlyphs.EyeOff,
            label = stringResource(if (filters.showHidden) R.string.filter_hide_hidden else R.string.filter_show_hidden),
            tint = tint,
            dot = filters.showHidden,
            onClick = { onShowHidden(!filters.showHidden) },
        )
        V2IconButton(
            glyph = FilterGlyphs.Filter,
            label = stringResource(if (filters.isNarrowed) R.string.filter_button_narrowed else R.string.filter_button),
            tint = tint,
            dot = filters.isNarrowed,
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
    onToggleOnline: () -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = V2Spacing.searchMargin, end = V2Spacing.searchMargin / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scroll, ChipLineFade)
                .horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onlineAvailable) {
                V2Chip(
                    label = stringResource(R.string.filter_online),
                    selected = filters.picksOnline,
                    leading = { V2Icon(V2Glyphs.Globe, V2Spacing.iconSmall, androidx.compose.material3.LocalContentColor.current) },
                    onClick = onToggleOnline,
                    isCheckbox = true,
                )
                Box(Modifier.width(V2Spacing.hairline).height(V2Spacing.askPillCompactGlyph).background(colors.line))
            }
            QuickFilterKinds.forEach { filter ->
                V2Chip(
                    label = stringResource(filterLabel(filter)),
                    selected = filters.picks(filter),
                    onClick = { onToggle(filter) },
                    isCheckbox = true,
                )
            }
        }
        ChipLineFunnel(narrowed = filters.isNarrowed, description = stringResource(R.string.filter_more), onClick = onOpenSheet)
    }
}

/** The line fades over twice its margin, about half a short chip. */
private val ChipLineFade = V2Spacing.searchMargin * 2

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
    onToggleOnline: () -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.filter_sheet_title)
    V2BottomSheet(onDismiss = onDismiss, title = title) {
        FilterSheetContent(filters, onlineAvailable, onToggle, onToggleOnline, onShowHidden, onReset)
    }
}

/** The sheet's body, apart from the sheet so a screenshot can draw it in place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheetContent(
    filters: SearchFilters,
    onlineAvailable: Boolean,
    onToggle: (ResultFilter) -> Unit,
    onToggleOnline: () -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val animationsDisabled = rememberAnimationsDisabled()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = V2Spacing.sheetPadding, end = V2Spacing.sheetPadding, bottom = V2Spacing.cardGap),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.cardGap),
    ) {
        V2SheetHeader(
            title = stringResource(R.string.filter_sheet_title),
            horizontalPadding = 0.dp,
            // As high as Reset makes it, so the chips stay put when Reset comes and goes.
            modifier = Modifier.heightIn(min = V2Spacing.touchTarget + V2Spacing.pageRowGap),
            action = {
                AnimatedVisibility(
                    visible = filters.isNarrowed || filters.showHidden,
                    enter = fadeIn(V2SurfaceSpecs.enter(animationsDisabled)),
                    exit = fadeOut(V2SurfaceSpecs.exit(animationsDisabled)),
                ) {
                    V2ActionButton(
                        label = stringResource(R.string.filter_sheet_reset),
                        onClick = onReset,
                        compact = true,
                        style = V2ActionStyle.Secondary,
                    )
                }
            },
        )
        FilterGroup {
            if (onlineAvailable) {
                FilterChip(
                    label = stringResource(R.string.filter_online_results),
                    glyph = V2Glyphs.Globe,
                    selected = filters.picksOnline,
                    onClick = onToggleOnline,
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
    // Not a selectable group: that is one choice of many, and any number of these can be on.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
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
        isCheckbox = true,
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

private val GridLineGap = V2Spacing.searchGap
private val GridTilePadding = PaddingValues(horizontal = V2Spacing.hairline * 2, vertical = V2Spacing.stackGap / 2)

/**
 * A result drawn as an icon with its name under it: a tap opens it, a long press opens its actions
 * at once while the tile lifts and settles. The whole tile is one button; [content] only draws.
 */
@Composable
internal fun ResultTile(
    result: LauncherResult,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    val shape = LauncherTheme.shapes.card
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val lift = rememberLongPressLift()
    val animationsDisabled = rememberAnimationsDisabled()
    Box(
        modifier = modifier
            .v2Lift(lift.state, shape)
            .v2PressScale()
            .combinedClickable(
                interactionSource = null,
                indication = V2FocusRing(shape),
                role = Role.Button,
                onClickLabel = stringResource(launchVerb(result)),
                onLongClickLabel = actionsLabel,
                onLongClick = {
                    onShowActions(result)
                    lift.play(animationsDisabled)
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
            .padding(contentPadding),
    ) { content() }
}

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
    val fillsCircle = result is AppResult || result is ShortcutResult
    ResultTile(result = result, onLaunch = onLaunch, onShowActions = onShowActions, contentPadding = GridTilePadding) {
        V2AppCircle(
            label = result.title,
            surface = V2AppCircleSurface.Glass,
            size = TileCircle,
            iconSize = if (fillsCircle) TileCircle else V2Spacing.leadingGlyph,
            compactLabel = true,
            labelGap = V2Spacing.overviewLabelGap,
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
