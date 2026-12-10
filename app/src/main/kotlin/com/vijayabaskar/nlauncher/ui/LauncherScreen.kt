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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.theme.LauncherTheme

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
    val cached: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val lastShown: (InstalledApp) -> ImageBitmap?,
    val load: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
)

/**
 * The launcher's only screen: a search field over a list of apps, laid out like a command palette.
 * The top result is the one the keyboard's Go action and the Open button launch; it is drawn
 * highlighted once the user types.
 */
@Composable
fun LauncherScreen(
    query: String,
    results: List<InstalledApp>,
    onQueryChange: (String) -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    onOpenSettings: () -> Unit,
    onCustomizeApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Home is the bottom of the back stack: back resets the search instead of closing the launcher.
    BackHandler { onQueryChange("") }

    val launchTarget = launchTarget(results)
    val highlighted = highlightedResult(query, results)
    val showNoResults = results.isEmpty() && query.isNotBlank()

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
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (showNoResults) {
                    NoResults(query = query, modifier = Modifier.align(Alignment.Center))
                } else {
                    ResultList(
                        query = query,
                        results = results,
                        highlighted = highlighted,
                        onLaunch = onLaunch,
                        onCustomizeApp = onCustomizeApp,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                    )
                }
            }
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
    results: List<InstalledApp>,
    highlighted: InstalledApp?,
    onLaunch: (InstalledApp) -> Unit,
    onCustomizeApp: (InstalledApp) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
) {
    val listState = rememberLazyListState()
    // A new query reorders the list; the best match must be in view, not wherever the user had scrolled.
    LaunchedEffect(query) { listState.scrollToItem(0) }

    val sectionTitle = stringResource(
        if (query.isBlank()) R.string.launcher_section_applications else R.string.launcher_section_results,
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = RowInset, vertical = RowInset),
    ) {
        item(key = SECTION_HEADER_KEY, contentType = SECTION_HEADER_KEY) {
            SectionHeader(title = sectionTitle)
        }
        items(results, key = { app -> app.id }, contentType = { RESULT_ROW_CONTENT_TYPE }) { app ->
            ResultRow(
                app = app,
                isHighlighted = app == highlighted,
                onLaunch = onLaunch,
                onCustomizeApp = onCustomizeApp,
                icons = icons,
                iconStyleKey = iconStyleKey,
                modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
            )
        }
    }
}

private const val SECTION_HEADER_KEY = "section-header"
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
    app: InstalledApp,
    isHighlighted: Boolean,
    onLaunch: (InstalledApp) -> Unit,
    onCustomizeApp: (InstalledApp) -> Unit,
    icons: RowIcons,
    iconStyleKey: Any?,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val customizeLabel = stringResource(R.string.launcher_customize_app)
    val openLabel = stringResource(R.string.launcher_open)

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
                onLongClickLabel = customizeLabel,
                onLongClick = { onCustomizeApp(app) },
                onClick = { onLaunch(app) },
            )
            .semantics {
                // Only the Go target is marked; "not selected" on every other row would be noise.
                if (isHighlighted) selected = true
                customActions = listOf(
                    CustomAccessibilityAction(customizeLabel) {
                        onCustomizeApp(app)
                        true
                    },
                )
            }
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncIcon(
            key = Pair(app.id, iconStyleKey),
            size = metrics.rowIconSize,
            load = { sizePx -> icons.load(app, sizePx) },
            cached = { sizePx -> icons.cached(app, sizePx) },
            lastShown = { icons.lastShown(app) },
        )
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        Text(
            text = app.label,
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(ItemGap))
        Text(
            text = stringResource(R.string.launcher_kind_application),
            style = LauncherTheme.typography.accessory,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun NoResults(query: String, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.launcher_no_results, query.trim()),
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(horizontal = LauncherTheme.metrics.screenEdgePadding),
    )
}

@Composable
private fun ActionBar(
    launchTarget: InstalledApp?,
    onLaunch: (InstalledApp) -> Unit,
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
        launchTarget?.let { app ->
            OpenAction(app = app, onLaunch = onLaunch, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun OpenAction(
    app: InstalledApp,
    onLaunch: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val description = stringResource(R.string.launcher_open_app, app.label)

    Row(
        modifier = modifier
            .padding(start = ItemGap)
            .heightIn(min = MinTouchTarget)
            .clip(LauncherTheme.shapes.chip)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = { onLaunch(app) },
            )
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.launcher_open),
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(ItemGap))
        Text(
            text = app.label,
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
