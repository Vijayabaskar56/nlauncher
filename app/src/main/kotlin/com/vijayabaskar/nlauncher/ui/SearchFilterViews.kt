package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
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
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.currentV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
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
    ResultFilter.Notes -> R.string.filter_notes
}

/**
 * The filter button the pill shows beside ⋯ while nothing is typed. Its dot says the filters are
 * narrowed or hidden items show. The pill leaves its content gap before ⋯; the button gives that gap
 * up, so the two stand side by side.
 */
@Composable
internal fun SearchPillFilterButton(filters: SearchFilters, tint: Color, onOpenFilters: () -> Unit) {
    val label = when {
        filters.isNarrowed && filters.showHidden -> R.string.filter_button_narrowed_hidden
        filters.isNarrowed -> R.string.filter_button_narrowed
        filters.showHidden -> R.string.filter_button_hidden
        else -> R.string.filter_button
    }
    V2IconButton(
        glyph = FilterGlyphs.Filter,
        label = stringResource(label),
        tint = tint,
        dot = filters.isNarrowed || filters.showHidden,
        onClick = onOpenFilters,
        modifier = Modifier.layout { measurable, constraints ->
            val button = measurable.measure(constraints)
            layout(button.width - V2Spacing.askPillCompactContentGap.roundToPx(), button.height) { button.placeRelative(0, 0) }
        },
    )
}

/**
 * The quick filters on the line above the field ([SearchFieldLine]): Online (only while online results
 * are on), a hairline, the common kinds, then a chip that opens the sheet with every kind. They
 * scroll sideways.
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
            .horizontalFadingEdges(scroll, FieldLineFade)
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
        V2Chip(label = stringResource(R.string.filter_all), onClick = onOpenSheet)
    }
}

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
    V2SheetLayout(
        title = stringResource(R.string.filter_sheet_title),
        action = {
            AnimatedVisibility(
                visible = filters.isNarrowed || filters.showHidden,
                enter = if (animationsDisabled) EnterTransition.None else fadeIn(V2Motion.enter()),
                exit = if (animationsDisabled) ExitTransition.None else fadeOut(V2Motion.fast()),
            ) {
                V2ActionButton(
                    label = stringResource(R.string.filter_sheet_reset),
                    onClick = onReset,
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            }
        },
    ) {
        FilterCard {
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
        FilterCard(hint = stringResource(R.string.filter_sheet_hint)) {
            val (online, onPhone) = filters.kinds.partition(ResultFilter::online)
            onPhone.forEach { filter -> KindChip(filter, filters, onToggle) }
            if (onlineAvailable) online.forEach { filter -> KindChip(filter, filters, onToggle) }
        }
        FilterCard {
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
private fun FilterCard(hint: String? = null, content: @Composable () -> Unit) {
    V2SettingsGroupCard {
        Column(Modifier.padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.stackGap)) {
            if (hint != null) {
                Text(
                    text = hint,
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.text2,
                    modifier = Modifier.padding(vertical = V2Spacing.stackGap),
                )
            }
            // Not a selectable group: that is one choice of many, and any number of these can be on.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            ) { content() }
        }
    }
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

@StringRes
internal fun profileTabLabel(kind: ProfileKind): Int = when (kind) {
    ProfileKind.Personal -> R.string.profile_tab_personal
    ProfileKind.Work -> R.string.profile_tab_work
    ProfileKind.Private -> R.string.profile_tab_private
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
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    /** Goes around a result's whole cell, such as the edge dial's dimming. */
    cellModifier: (LauncherResult) -> Modifier = { Modifier },
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GridLineGap / 2),
        verticalAlignment = Alignment.Top,
    ) {
        results.forEach { result ->
            Box(Modifier.weight(1f).then(cellModifier(result)), contentAlignment = Alignment.TopCenter) {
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
 * at once. The whole tile is one button; [content] only draws.
 */
@Composable
internal fun ResultTile(
    result: LauncherResult,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    val shape = LauncherTheme.shapes.card
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val iconBounds = remember { mutableStateOf<Rect?>(null) }
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates -> iconBounds.value = coordinates.boundsInWindow() }
            .v2PressScale()
            .combinedClickable(
                interactionSource = null,
                indication = V2FocusRing(shape),
                role = Role.Button,
                onClickLabel = stringResource(launchVerb(result)),
                onLongClickLabel = actionsLabel,
                onLongClick = { onShowActions(result) },
                onClick = { onLaunch(result, iconBounds.value) },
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
internal fun SearchGridTile(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    /** The one Enter opens, on a plate of its own. */
    lit: Boolean = false,
    /** For a typed match: what the query matched in the name, drawn heavier; see [TitleMarks]. */
    titleMarks: State<List<IntRange>>? = null,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.row
    val spokenProfile = if (titleMarks != null && result.isFromOtherProfile()) stringResource(kindLabel(result)) else null
    val said = if (lit || spokenProfile != null) {
        Modifier.semantics {
            if (lit) selected = true
            if (spokenProfile != null) stateDescription = spokenProfile
        }
    } else {
        Modifier
    }
    ResultTile(result = result, onLaunch = onLaunch, onShowActions = onShowActions, modifier = said) {
        Column(
            modifier = (if (lit) Modifier.background(colors.tile2, shape).border(V2Spacing.hairline, colors.glassLine, shape) else Modifier).padding(GridTilePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TileFace(result, icons, iconStyleKey, badgeCount, showLabel = titleMarks == null)
            if (titleMarks != null) {
                val typography = LauncherTheme.typography
                Box(
                    modifier = Modifier.padding(top = V2Spacing.overviewLabelGap).width(TileCircle + V2Spacing.stackGap),
                    contentAlignment = Alignment.Center,
                ) {
                    RowText(result.title, typography.smallLabel, if (lit) colors.text else colors.text2, ellipsis = true, currentV2TextLayouts(TileTextLayouts), titleMarks)
                }
            }
        }
    }
}

private const val TileTextLayouts = 12

/** A tile's circle, with its name under it unless the tile draws its own. */
@Composable
private fun TileFace(result: LauncherResult, icons: RowIcons, iconStyleKey: Any?, badgeCount: Int, showLabel: Boolean) {
    val colors = LauncherTheme.colors
    val fillsCircle = bringsOwnPlate(result)
    V2AppCircle(
        label = result.title,
        showLabel = showLabel,
        surface = if (fillsCircle) V2AppCircleSurface.None else V2AppCircleSurface.Glass,
        size = TileCircle,
        iconSize = if (fillsCircle) TileCircle else V2Spacing.leadingGlyph,
        compactLabel = true,
        labelGap = V2Spacing.overviewLabelGap,
        badge = if (badgeCount > 0) {
            { TileCount(count = badgeCount) }
        } else {
            null
        },
    ) { _ ->
        if (fillsCircle) {
            AsyncIcon(
                key = Triple(result.id, iconStyleKey, icons),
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
