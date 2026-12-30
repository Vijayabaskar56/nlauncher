package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** The line's dot, where V2IconButton draws its own: this far from the glyph's centre. */
private val FilterDotOffset = 7.dp
private val FilterDotSize = 6.dp

/** The line fades over twice its margin, about half a short chip. */
internal val FieldLineFade = V2Spacing.searchMargin * 2

/**
 * The one line between the results and the field while typing: what the query can do, or the quick
 * filters, with a button at the end that swaps them. Both have the same height and the swap is a
 * cut, so the results above never move.
 */
@Composable
internal fun SearchFieldLine(
    line: FieldLine,
    choice: FieldLineChoice,
    actions: List<QuickActionResult>,
    enterTarget: LauncherResult?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    icons: RowIcons,
    filters: SearchFilters,
    onlineAvailable: Boolean,
    /** Null shows the actions alone, with no button. */
    filterActions: SearchFilterActions?,
    onOpenSheet: () -> Unit,
) {
    val showsFilters = line == FieldLine.Filters
    Row(
        modifier = Modifier
            .keptHidden(hidden = line == FieldLine.Hidden)
            .fillMaxWidth()
            .height(V2Spacing.touchTarget)
            .padding(start = V2Spacing.searchMargin, end = if (filterActions == null) V2Spacing.searchMargin else V2Spacing.searchMargin / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (filterActions != null) {
                val scroll = rememberScrollState()
                LaunchedEffect(showsFilters) {
                    // Shown again, the chips start at the first one, as a line composed afresh would.
                    if (!showsFilters) scroll.scrollTo(0)
                }
                val onToggle = remember(filterActions, choice) {
                    { filter: ResultFilter ->
                        choice.showFilters()
                        filterActions.onToggle(filter)
                    }
                }
                val onToggleOnline = remember(filterActions, choice) {
                    {
                        choice.showFilters()
                        filterActions.onToggleOnline()
                    }
                }
                // Kept composed while the actions show or nothing is typed, so showing the chips
                // places them instead of composing them.
                FilterChipsLine(
                    filters = filters,
                    onlineAvailable = onlineAvailable,
                    onToggle = onToggle,
                    onToggleOnline = onToggleOnline,
                    onOpenSheet = onOpenSheet,
                    scroll = scroll,
                    modifier = Modifier.keptHidden(hidden = !showsFilters),
                )
            }
            if (line == FieldLine.Actions) {
                QuickActionPills(actions = actions, enterTarget = enterTarget, onLaunch = onLaunch, icons = icons)
            }
        }
        if (filterActions != null) {
            val button = fieldLineButton(line, hasActions = actions.isNotEmpty())
            LineEndButton(
                button = button,
                narrowed = filters.isNarrowed,
                onClick = when (button) {
                    FieldLineButton.ShowFilters -> choice::showFilters
                    FieldLineButton.ShowActions -> choice::showActions
                    FieldLineButton.OpenSheet -> onOpenSheet
                },
            )
        }
    }
}

/**
 * The funnel after the actions or the filters, or the bolt that brings the actions back. Drawn here
 * and not by V2IconButton: that one fades its dot, and nothing on this line may animate while typing.
 */
@Composable
private fun LineEndButton(button: FieldLineButton, narrowed: Boolean, onClick: () -> Unit) {
    val tint = LauncherTheme.colors.text
    val description = stringResource(
        when (button) {
            FieldLineButton.ShowFilters -> if (narrowed) R.string.filter_line_show_narrowed else R.string.filter_line_show
            FieldLineButton.ShowActions -> R.string.filter_line_show_actions
            FieldLineButton.OpenSheet -> if (narrowed) R.string.filter_all_narrowed else R.string.filter_all
        },
    )
    val showsBolt = button == FieldLineButton.ShowActions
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
        V2Icon(if (showsBolt) SettingRowGlyphs.Bolt else FilterGlyphs.Filter, V2Spacing.askPillCompactGlyph, tint)
        if (narrowed && !showsBolt) {
            Box(
                Modifier
                    .offset(x = FilterDotOffset, y = FilterDotOffset)
                    .size(FilterDotSize)
                    .background(tint, CircleShape),
            )
        }
    }
}
