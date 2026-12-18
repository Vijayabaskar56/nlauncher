package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import kotlinx.coroutines.flow.collectLatest

private val ListMargin = V2Spacing.listMargin
private val StatusInsetDefault = V2Spacing.statusBarHeight

/**
 * The shared shell of every v2 Search screen: the dimmed backdrop, a bottom-anchored stack of
 * content above the ask pill, the pilled search field itself, an optional overlay for the A-Z
 * rail, and optional keyboard and bottom-bar slots for screenshot fixtures.
 */
@Composable
internal fun SearchSurfaceV2(
    query: String,
    mode: V2AskPillMode,
    placeholder: String,
    actionLabel: String?,
    onQueryChange: ((String) -> Unit)?,
    onEnter: () -> Unit = {},
    onGo: (() -> Unit)? = null,
    onTrailingClick: (() -> Unit)? = null,
    fieldModifier: Modifier = Modifier,
    enterContentDescription: String? = null,
    trailingContentDescription: String? = null,
    topInset: Dp = StatusInsetDefault,
    bottomMargin: Dp = 0.dp,
    bottomPadding: Dp = V2Spacing.cardGap,
    railWidth: Dp = 0.dp,
    autoScrollKey: Any? = null,
    scrollToBottom: Boolean = false,
    keyboard: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    rail: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val scrollState = rememberScrollState()
    if (autoScrollKey != null) {
        LaunchedEffect(autoScrollKey, scrollToBottom) {
            snapshotFlow { scrollState.maxValue }.collectLatest { max ->
                if (scrollToBottom) scrollState.scrollTo(max) else scrollState.scrollTo(0)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrimGlass),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset, bottom = bottomMargin),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val viewportHeight = maxHeight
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
            Spacer(Modifier.height(V2Spacing.searchGap))
            V2AskPill(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ListMargin),
                mode = mode,
                query = query,
                placeholder = placeholder,
                actionLabel = actionLabel,
                onEnterClick = onEnter,
                onTrailingClick = onTrailingClick,
                onQueryChange = onQueryChange,
                onGo = onGo,
                fieldModifier = fieldModifier,
                enterContentDescription = enterContentDescription,
                trailingContentDescription = trailingContentDescription,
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
    onTrailingClick: (() -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    chips: @Composable () -> Unit,
    rail: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrimGlass),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset, bottom = bottomMargin),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ListMargin, end = ListMargin, top = V2Spacing.stackGap),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(V2Spacing.pageTitleCompactLineHeight)
                        .padding(horizontal = V2Spacing.stackGap),
                ) {
                    V2PageTitle(
                        title = title,
                        compact = true,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                    Text(
                        text = countLabel.uppercase(),
                        style = typography.section,
                        color = colors.text2,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.BottomEnd),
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = V2Spacing.alphabetRailWidth)
                            .verticalScroll(scrollState)
                            .heightIn(min = viewportHeight),
                    ) {
                        content()
                    }
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) { rail() }
                }
            }
            Spacer(Modifier.height(V2Spacing.searchGap))
            V2AskPill(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ListMargin),
                mode = V2AskPillMode.Resting,
                query = query,
                placeholder = placeholder,
                onQueryChange = onQueryChange,
                onTrailingClick = onTrailingClick,
                fieldModifier = fieldModifier,
            )
        }
        if (bottomBar != null) {
            bottomBar()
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
                icon = { tint -> V2Icon(action.glyph, 24.dp, tint) },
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

private val GridColumns = 5
private val GridCellGap = 0.dp

@Composable
internal fun V2FavouritesCard(
    kicker: String,
    apps: List<V2GridApp>,
    modifier: Modifier = Modifier,
    profileOptions: List<String> = listOf("Personal", "Work"),
    selectedProfile: Int = 0,
    onProfileSelect: (Int) -> Unit = {},
    onAppClick: (V2GridApp) -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    V2GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = LauncherTheme.shapes.card,
        contentPadding = PaddingValues(V2Spacing.listMargin),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.overviewGap)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = kicker.uppercase(),
                    style = typography.section,
                    color = colors.text2,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                V2SegmentedControl(
                    options = profileOptions,
                    selectedIndex = selectedProfile,
                    onSelect = onProfileSelect,
                    compact = true,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.overviewGap)) {
                val rows = apps.chunked(GridColumns)
                rows.forEach { rowApps ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        repeat(GridColumns) { column ->
                            val app = rowApps.getOrNull(column)
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (app != null) {
                                    V2AppCircle(
                                        label = app.label,
                                        surface = V2AppCircleSurface.OnGlass,
                                        size = V2Spacing.folderCircle,
                                        iconSize = 20.dp,
                                        compactLabel = true,
                                        labelGap = 6.dp,
                                        onClick = { onAppClick(app) },
                                        icon = { tint ->
                                            if (app.icon != null) {
                                                app.icon.invoke(tint)
                                            } else if (app.glyph != null) {
                                                V2Icon(app.glyph, 20.dp, tint)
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

/** The 36 dp glass circle holding the pencil that edits tags. */
@Composable
internal fun V2EditTagsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = "",
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = modifier
            .size(V2Spacing.chipHeight)
            .clip(shape)
            .background(colors.glass, shape)
            .border(V2Spacing.hairline, colors.glassLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(V2Glyphs.Edit, 15.dp, colors.text)
    }
}

/** The filter chips row: pills followed by the square edit button. */
@Composable
internal fun V2FilterChipsRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    editDescription: String = "",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.chipHeight),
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
        V2EditTagsButton(onClick = onEdit, description = editDescription)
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
