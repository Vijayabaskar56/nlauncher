package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.home.HomeItem
import com.vijayabaskar.nlauncher.ui.home.IconBadge
import com.vijayabaskar.nlauncher.ui.home.gestureAccessibilityActions
import com.vijayabaskar.nlauncher.ui.home.homeGestures

/** Gap between a result row's fill and the screen edge. */
private val RowInset = 8.dp
private val ActionBarHeight = 56.dp
private val ActionBarPadding = 4.dp
private val KeycapPadding = 4.dp
private val KeycapGlyphSize = 14.dp
private val ItemGap = 8.dp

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
 * The launcher's only screen: a search field over a list of apps, shortcuts, settings and
 * commands, laid out like a command palette. The top result is the one the keyboard's Go action
 * and the launch button run; it is drawn highlighted once the user types.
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
    modifier: Modifier = Modifier,
    /** Shown above the sections while nothing is typed: the clock, the media card and app widgets. */
    homeItems: List<HomeItem> = emptyList(),
    /** How many notifications a row's app is showing; 0 draws no badge. */
    badgeCount: (LauncherResult) -> Int = { 0 },
    onGesture: (HomeGesture) -> Unit = {},
    /** The gestures that do something, with what they do. Those missing here get no detector. */
    gestureActions: Map<HomeGesture, GestureAction> = emptyMap(),
) {
    // Home is the bottom of the back stack: back resets the search instead of closing the launcher.
    BackHandler { onQueryChange("") }

    val topResults = sections.firstOrNull()?.results.orEmpty()
    val launchTarget = launchTarget(topResults)
    val highlighted = highlightedResult(query, topResults)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.background),
    ) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                onGo = { launchTarget?.let(onLaunch) },
            )
            Separator()
            ResultList(
                query = query,
                sections = sections,
                homeItems = homeItems,
                highlighted = highlighted,
                onLaunch = onLaunch,
                onShowActions = onShowActions,
                icons = icons,
                iconStyleKey = iconStyleKey,
                badgeCount = badgeCount,
                gestureActions = gestureActions,
                onGesture = onGesture,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Separator()
            ActionBar(launchTarget = launchTarget, onLaunch = onLaunch, onOpenSettings = onOpenSettings)
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onGo: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val searchLabel = stringResource(R.string.launcher_search_label)

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.searchFieldHeight)
            .semantics { hintText = searchLabel },
        singleLine = true,
        textStyle = LauncherTheme.typography.query.copy(color = colors.text),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxSize().padding(start = RowInset + metrics.rowHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Centred on the row icons below so the field and the list share one column.
                Box(modifier = Modifier.size(metrics.rowIconSize), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = LauncherGlyphs.Search,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(GlyphSize),
                    )
                }
                Spacer(modifier = Modifier.width(metrics.rowIconGap))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.launcher_search_placeholder),
                            style = LauncherTheme.typography.query,
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            // The field announces its label as a hint; this visible copy would be read twice.
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    GlyphButton(
                        glyph = LauncherGlyphs.Clear,
                        contentDescription = stringResource(R.string.launcher_clear_query),
                        onClick = { onQueryChange("") },
                        modifier = Modifier.padding(end = ActionBarPadding),
                    )
                } else {
                    Spacer(modifier = Modifier.width(metrics.rowHorizontalPadding))
                }
            }
        },
    )
}

@Composable
private fun ResultList(
    query: String,
    sections: List<ResultSection>,
    homeItems: List<HomeItem>,
    highlighted: LauncherResult?,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // A new query reorders the list; the best match must be in view, not wherever the user had scrolled.
    LaunchedEffect(query) { listState.scrollToItem(0) }

    // A lazy list keeps its first visible row in place, so rows added above it (a new favourite)
    // would be laid out above the screen. A list resting at its top stays at its top.
    Snapshot.withoutReadObservation {
        val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (isAtTop) listState.requestScrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.homeGestures(
            gestures = gestureActions.keys,
            isAtTop = { !listState.canScrollBackward },
            accessibilityActions = gestureAccessibilityActions(gestureActions, onGesture),
            onGesture = onGesture,
        ),
        contentPadding = PaddingValues(horizontal = RowInset, vertical = RowInset),
    ) {
        // Home belongs to the resting screen; a typed query is about its results.
        if (query.isBlank()) {
            items(items = homeItems, key = { item -> item.key }, contentType = { item -> item.key }) { item ->
                item.content()
            }
        }
        sections.forEach { section ->
            item(key = section.kind, contentType = SECTION_HEADER_CONTENT_TYPE) {
                SectionHeader(title = stringResource(sectionTitle(section.kind)))
            }
            // A favourite is also in the full list, so a row's key names its section as well.
            items(
                items = section.results,
                key = { result -> "${section.kind.name}:${result.id}" },
                contentType = { RESULT_ROW_CONTENT_TYPE },
            ) { result ->
                ResultRow(
                    result = result,
                    isHighlighted = result == highlighted,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    badgeCount = badgeCount(result),
                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                )
            }
        }
    }
}

private fun sectionTitle(kind: ResultSectionKind): Int = when (kind) {
    ResultSectionKind.Favorites -> R.string.launcher_section_favorites
    ResultSectionKind.Suggested -> R.string.launcher_section_suggested
    ResultSectionKind.Applications -> R.string.launcher_section_applications
    ResultSectionKind.Answer -> R.string.launcher_section_answer
    ResultSectionKind.Results -> R.string.launcher_section_results
    ResultSectionKind.Web -> R.string.launcher_section_web
}

private const val SECTION_HEADER_CONTENT_TYPE = "section-header"
private const val RESULT_ROW_CONTENT_TYPE = "result-row"

@Composable
private fun SectionHeader(title: String) {
    val metrics = LauncherTheme.metrics
    Text(
        text = title,
        style = LauncherTheme.typography.section,
        color = LauncherTheme.colors.textSecondary,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.sectionHeaderHeight)
            .padding(horizontal = metrics.rowHorizontalPadding)
            .wrapContentHeight(Alignment.CenterVertically)
            .semantics { heading() },
    )
}

@Composable
private fun ResultRow(
    result: LauncherResult,
    isHighlighted: Boolean,
    onLaunch: (LauncherResult) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(launchVerb(result))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(metrics.rowHeight)
            .clip(LauncherTheme.shapes.row)
            .then(if (isHighlighted) Modifier.background(colors.selection) else Modifier)
            .combinedClickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClickLabel = openLabel,
                onLongClickLabel = actionsLabel,
                onLongClick = { onShowActions(result) },
                onClick = { onLaunch(result) },
            )
            .semantics {
                // Only the Go target is marked; "not selected" on every other row would be noise.
                if (isHighlighted) selected = true
                customActions = listOf(
                    CustomAccessibilityAction(actionsLabel) {
                        onShowActions(result)
                        true
                    },
                )
            }
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ResultIcon(result = result, size = metrics.rowIconSize, icons = icons, iconStyleKey = iconStyleKey)
            IconBadge(count = badgeCount, modifier = Modifier.align(Alignment.TopEnd))
        }
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = highlightedTitle(result.title, result.titleHighlights, colors.accent),
                style = LauncherTheme.typography.title,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            result.subtitle?.let { subtitle ->
                Spacer(modifier = Modifier.width(ItemGap))
                Text(
                    text = subtitle,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        Spacer(modifier = Modifier.width(ItemGap))
        Text(
            text = stringResource(kindLabel(result)),
            style = LauncherTheme.typography.accessory,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

private fun kindLabel(result: LauncherResult): Int = when (result) {
    is AppResult -> R.string.launcher_kind_application
    is ShortcutResult -> R.string.launcher_kind_shortcut
    is SettingResult -> R.string.launcher_kind_setting
    is CommandResult -> when (result.command) {
        is Calculation -> R.string.launcher_kind_calculator
        is Conversion -> R.string.launcher_kind_conversion
        is WebSearch -> R.string.launcher_kind_web_search
        is OpenLink -> R.string.launcher_kind_link
    }
}

/** The word for what tapping a row does: an answer is copied and a web search searched, the rest are opened. */
private fun launchVerb(result: LauncherResult): Int = when ((result as? CommandResult)?.command) {
    is Calculation, is Conversion -> R.string.launcher_copy
    is WebSearch -> R.string.launcher_search_web
    is OpenLink, null -> R.string.launcher_open
}

/** What the launch button does to [result], in full, for a screen reader. */
@Composable
private fun launchDescription(result: LauncherResult): String = when (val command = (result as? CommandResult)?.command) {
    is Calculation, is Conversion -> stringResource(R.string.launcher_copy_answer, result.title)
    is WebSearch -> stringResource(R.string.launcher_search_web_for, command.engineName, command.terms)
    is OpenLink, null -> stringResource(R.string.launcher_open_app, result.title)
}

/** [title] with the parts the query matched picked out in [highlightColor]. */
private fun highlightedTitle(title: String, highlights: List<IntRange>, highlightColor: Color): AnnotatedString {
    if (highlights.isEmpty()) return AnnotatedString(title)
    return buildAnnotatedString {
        append(title)
        val highlightStyle = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)
        highlights.forEach { range ->
            // A range past the end would throw; the title can differ from the label the ranges were made for.
            val start = range.first.coerceIn(0, title.length)
            val end = (range.last + 1).coerceIn(start, title.length)
            addStyle(highlightStyle, start, end)
        }
    }
}

@Composable
private fun ActionBar(
    launchTarget: LauncherResult?,
    onLaunch: (LauncherResult) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ActionBarHeight)
            .padding(horizontal = ActionBarPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        GlyphButton(
            glyph = LauncherGlyphs.Settings,
            contentDescription = stringResource(R.string.launcher_settings),
            onClick = onOpenSettings,
        )
        // Nothing is shown when nothing would open, so the bar never offers a dead button.
        launchTarget?.let { result ->
            OpenAction(result = result, onLaunch = onLaunch, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun OpenAction(
    result: LauncherResult,
    onLaunch: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val description = launchDescription(result)

    Row(
        modifier = modifier
            .padding(start = ItemGap)
            .heightIn(min = MinTouchTarget)
            .clip(LauncherTheme.shapes.chip)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = { onLaunch(result) },
            )
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(launchVerb(result)),
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(ItemGap))
        Text(
            text = result.title,
            style = LauncherTheme.typography.accessory,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(ItemGap))
        Box(
            modifier = Modifier
                .clip(LauncherTheme.shapes.chip)
                .background(colors.backgroundSecondary)
                .padding(KeycapPadding),
        ) {
            Icon(
                imageVector = LauncherGlyphs.Return,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(KeycapGlyphSize),
            )
        }
    }
}
