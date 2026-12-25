package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetSpecs
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LocalWallpaperGlass
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropState
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberV2StateFraction
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetPreview
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetSummary
import com.vijayabaskar.nlauncher.widgets.AvailableWidget
import com.vijayabaskar.nlauncher.widgets.WidgetCells
import com.vijayabaskar.nlauncher.widgets.WidgetGroup
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import com.vijayabaskar.nlauncher.widgets.cellsFor
import com.vijayabaskar.nlauncher.widgets.groupWidgetOptions
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class PickerPhase { Loading, Empty, Ready, Error }

/** The well a preview sits in: as tall as a two-row widget drawn a little small. */
private val PreviewWellHeight = 168.dp
private val PreviewWellPadding = 14.dp

/** One home cell as the previews draw it: about a 4-column grid on a phone. */
private val PreviewCellWidth = 80.dp
private val PreviewCellHeight = 84.dp
private val PreviewCellGap = 12.dp

/**
 * Picks a widget and the home page it lands on. Built-in widgets come first, drawn live; then
 * each app's widgets, folded under the app so the list stays short. One tap on a card adds it
 * to the page the chips show, which starts as the page Home was on.
 */
@Composable
internal fun WidgetPickerSheet(
    host: WidgetHost?,
    pageCount: Int,
    initialPage: Int,
    /** The grid's width: a built-in widget's size is shown, and drawn, no wider. */
    columns: Int,
    onPick: (AvailableWidget, page: Int) -> Unit,
    onPickBuiltin: (BuiltinWidgetKind, page: Int) -> Unit,
    onDismiss: () -> Unit,
    /** The surface behind the picker, which blurs while it is open; null keeps the scrim alone. */
    backdrop: V2BackdropState? = null,
) {
    val pageCountSafe = pageCount.coerceAtLeast(1)
    var selectedPage by rememberSaveable { mutableIntStateOf(initialPage.coerceIn(0, pageCountSafe - 1)) }
    val page = selectedPage.coerceIn(0, pageCountSafe - 1)
    LaunchedEffect(pageCountSafe) {
        if (selectedPage !in 0 until pageCountSafe) selectedPage = pageCountSafe - 1
    }
    var loadFailed by remember(host) { mutableStateOf(false) }
    val available by produceState<List<AvailableWidget>?>(initialValue = null, host) {
        val widgetHost = host ?: return@produceState run { value = emptyList() }
        value = withContext(Dispatchers.IO) {
            try {
                widgetHost.availableWidgets()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        if (value == null) loadFailed = true
    }
    val groups = available?.let { widgets ->
        val byProvider = widgets.associateBy { widget -> widget.option.provider to widget.option.userSerial }
        groupWidgetOptions(widgets.map { widget -> widget.option }).mapNotNull { group ->
            val options = group.options.mapNotNull { option -> byProvider[option.provider to option.userSerial] }
            if (options.isEmpty()) null else group to options
        }
    }
    val personalSerial = available?.minOfOrNull { widget -> widget.option.userSerial }
    val phase = when {
        loadFailed -> PickerPhase.Error
        groups == null -> PickerPhase.Loading
        groups.isEmpty() -> PickerPhase.Empty
        else -> PickerPhase.Ready
    }
    // Any number at once: closing one as another opens would pull the tapped row from under the finger.
    var openGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val title = stringResource(R.string.widgets_picker_title)
    val sheet = rememberV2SheetState()

    CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            val list = rememberLazyListState()
            val pageChips: @Composable () -> Unit = {
                PageChips(pageCount = pageCountSafe, selected = page, onSelect = { selectedPage = it })
            }
            V2SheetLayout(title = title, scroll = list, pinned = pageChips.takeIf { pageCountSafe > 1 }) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    state = list,
                    contentPadding = PaddingValues(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin),
                ) {
                    item(key = "label:builtin", contentType = "label") {
                        SectionLabel(stringResource(R.string.widgets_picker_builtin))
                    }
                    items(
                        items = BuiltinWidgetSpecs.offered,
                        key = { kind -> "builtin:${kind.token}" },
                        contentType = { "builtin" },
                    ) { kind ->
                        BuiltinCard(kind = kind, columns = columns, page = page, onClick = { sheet.closeThen { onPickBuiltin(kind, page) } })
                    }
                    item(key = "label:apps", contentType = "label") {
                        SectionLabel(stringResource(R.string.widgets_picker_apps))
                    }
                    when (phase) {
                        PickerPhase.Loading -> item(key = "message", contentType = "message") {
                            V2Message(stringResource(R.string.widgets_picker_loading))
                        }
                        PickerPhase.Empty -> item(key = "message", contentType = "message") {
                            V2Message(stringResource(R.string.widgets_picker_empty))
                        }
                        PickerPhase.Error -> item(key = "message", contentType = "message") {
                            V2Message(stringResource(R.string.widgets_picker_error))
                        }
                        PickerPhase.Ready -> itemsIndexed(
                            items = groups.orEmpty(),
                            key = { _, (group, _) -> "group:${groupKey(group)}" },
                            contentType = { _, _ -> "group" },
                        ) { index, (group, widgets) ->
                            val key = groupKey(group)
                            V2SettingsGroupPart(isFirst = index == 0, isLast = index == groups.orEmpty().lastIndex) {
                                AppGroup(
                                    group = group,
                                    isWork = group.userSerial != personalSerial,
                                    widgets = widgets,
                                    host = host,
                                    page = page,
                                    expanded = key in openGroups,
                                    onToggle = { openGroups = if (key in openGroups) openGroups - key else openGroups + key },
                                    onPick = { widget -> sheet.closeThen { onPick(widget, page) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun groupKey(group: WidgetGroup): String = "${group.packageName}:${group.userSerial}"

/** The pages as chips: the page an add lands on is one tap away, never behind a dialog. */
@Composable
private fun PageChips(pageCount: Int, selected: Int, onSelect: (Int) -> Unit) {
    // A far page starts in view, with the chip before it: item 0 is the label, so item N is page N - 1.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = if (selected < FirstScrolledPage) 0 else selected)
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = V2Spacing.pageMargin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        item(key = "label") {
            Text(
                text = stringResource(R.string.widgets_picker_to_page),
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.text2,
            )
        }
        items(pageCount, key = { index -> index }) { index ->
            V2Chip(
                label = stringResource(R.string.widgets_page_option, index + 1),
                selected = index == selected,
                onClick = { onSelect(index) },
            )
        }
    }
}

/** The label and this many chips fit the narrowest phone without a scroll. */
private const val FirstScrolledPage = 3

@Composable
private fun SectionLabel(title: String) {
    V2SectionLabelRow(title = title, tone = V2SectionTone.Page, modifier = Modifier.fillMaxWidth())
}

/**
 * A card that adds its widget in one tap: the preview in its well, then the name, a line on what
 * it shows and its size. The preview draws but never takes a touch; the whole card is the button.
 * [inGroup] is for one that lies on its app's card.
 */
@Composable
private fun PickerCard(
    name: String,
    summary: String?,
    cells: WidgetCells,
    page: Int,
    onClick: () -> Unit,
    inGroup: Boolean = false,
    preview: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    val sizeText = stringResource(R.string.widgets_picker_cells, cells.columns, cells.rows)
    val spokenSize = stringResource(R.string.widgets_picker_cells_spoken, cells.columns, cells.rows)
    val spoken = stringResource(R.string.widgets_picker_add_spoken, name, spokenSize, page + 1)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (inGroup) V2Spacing.pageMargin else 0.dp, vertical = V2Spacing.cardGap / 2)
            .v2PressScale(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LauncherTheme.shapes.group)
                .background(if (inGroup) colors.tile2 else colors.tile),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PreviewWellHeight)
                    .padding(PreviewWellPadding)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                preview()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.pageRowPadding, bottom = V2Spacing.pageRowVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
                    Text(
                        text = name,
                        style = LauncherTheme.typography.title,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (summary != null) {
                        Text(
                            text = summary,
                            style = LauncherTheme.typography.subtitle,
                            color = colors.text2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(V2Spacing.pageRowGap))
                Text(text = sizeText, style = LauncherTheme.typography.accessory, color = colors.text2)
                Spacer(Modifier.width(V2Spacing.pageRowGap))
                V2Icon(V2Glyphs.Plus, V2Spacing.leadingGlyph, colors.text)
            }
        }
        // On top of the preview, so its buttons never see the tap; a drag still scrolls the list.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = null,
                    indication = V2FocusRing(LauncherTheme.shapes.group),
                    role = Role.Button,
                    onClick = onClick,
                )
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    onClick {
                        onClick()
                        true
                    }
                },
        )
    }
}

@Composable
private fun BuiltinCard(kind: BuiltinWidgetKind, columns: Int, page: Int, onClick: () -> Unit) {
    val default = BuiltinWidgetSpecs.of(kind).default
    val cells = default.copy(columns = minOf(default.columns, columns))
    PickerCard(
        name = stringResource(builtinWidgetLabel(kind)),
        summary = builtinWidgetSummary(kind)?.let { summary -> stringResource(summary) },
        cells = cells,
        page = page,
        onClick = onClick,
    ) {
        // The sheet covers the wallpaper, so no glass here, even when it opens over Home.
        CompositionLocalProvider(LocalWallpaperGlass provides null) {
            ScaledToFit(cells) { BuiltinWidgetPreview(kind, cells) }
        }
    }
}

/** Draws [content] at the size a widget of [cells] has on Home, then scales it down to fit the well. */
@Composable
private fun ScaledToFit(cells: WidgetCells, content: @Composable () -> Unit) {
    val naturalWidth = PreviewCellWidth * cells.columns + PreviewCellGap * (cells.columns - 1)
    val naturalHeight = PreviewCellHeight * cells.rows + PreviewCellGap * (cells.rows - 1)
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val scale = min(1f, min(maxWidth / naturalWidth, maxHeight / naturalHeight))
        Box(
            modifier = Modifier
                .layout { measurable, _ ->
                    val placeable = measurable.measure(
                        Constraints.fixed(naturalWidth.roundToPx(), naturalHeight.roundToPx()),
                    )
                    val width = (placeable.width * scale).roundToInt()
                    val height = (placeable.height * scale).roundToInt()
                    layout(width, height) {
                        placeable.placeWithLayer(0, 0) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                    }
                },
        ) {
            content()
        }
    }
}

/** One app's widgets, folded until its row is tapped, so many apps still leave a short list. */
@Composable
private fun AppGroup(
    group: WidgetGroup,
    isWork: Boolean,
    widgets: List<AvailableWidget>,
    host: WidgetHost?,
    page: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPick: (AvailableWidget) -> Unit,
) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val title = if (isWork) stringResource(R.string.widgets_picker_work, group.appLabel) else group.appLabel
    val count = pluralStringResource(R.plurals.widgets_picker_app_count, widgets.size, widgets.size)
    val turn = rememberV2StateFraction(expanded)
    val stateText = stringResource(if (expanded) R.string.widgets_picker_open else R.string.widgets_picker_closed)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = V2Spacing.rowHeightTwoLines)
                .clickable(role = Role.Button, onClick = onToggle)
                .clearAndSetSemantics {
                    contentDescription = "$title, $count"
                    stateDescription = stateText
                    role = Role.Button
                    onClick {
                        onToggle()
                        true
                    }
                }
                .padding(horizontal = V2Spacing.pageRowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
                Text(text = title, style = LauncherTheme.typography.title, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = count, style = LauncherTheme.typography.subtitle, color = colors.text2)
            }
            V2Icon(
                V2Glyphs.ChevronRight,
                V2Spacing.leadingGlyph,
                colors.text2,
                modifier = Modifier.graphicsLayer { rotationZ = turn.value * ChevronOpenDegrees },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (disabled) {
                EnterTransition.None
            } else {
                fadeIn(V2Motion.enter()) + expandVertically(V2Motion.settleSize)
            },
            exit = if (disabled) {
                ExitTransition.None
            } else {
                fadeOut(V2Motion.fast()) + shrinkVertically(V2Motion.settleSize)
            },
        ) {
            Column(if (expanded) Modifier else Modifier.outOfReach()) {
                widgets.forEach { widget ->
                    val option = widget.option
                    val cells = cellsFor(option.minWidthDp, option.minHeightDp, option.targetColumns, option.targetRows)
                    PickerCard(name = option.label, summary = null, cells = cells, page = page, onClick = { onPick(widget) }, inGroup = true) {
                        if (host != null) ProviderPreview(host = host, widget = widget)
                    }
                }
            }
        }
    }
}

private const val ChevronOpenDegrees = 90f

/** The provider's own preview image, fitted to the well; drawn off the main thread, since some are large. */
@Composable
private fun ProviderPreview(host: WidgetHost, widget: AvailableWidget) {
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val maxHeightPx = with(density) { maxHeight.roundToPx() }
        val preview by produceState<ImageBitmap?>(initialValue = null, widget, maxWidthPx, maxHeightPx) {
            value = withContext(Dispatchers.IO) {
                val drawable = host.previewFor(widget) ?: return@withContext null
                val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxWidthPx
                val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxHeightPx
                val scale = min(maxWidthPx.toFloat() / width, maxHeightPx.toFloat() / height)
                drawable.toBitmap(
                    width = (width * scale).roundToInt().coerceAtLeast(1),
                    height = (height * scale).roundToInt().coerceAtLeast(1),
                ).asImageBitmap()
            }
        }
        val disabled = rememberAnimationsDisabled()
        val alpha = remember { Animatable(0f) }
        LaunchedEffect(preview != null, disabled) {
            if (preview == null) {
                alpha.snapTo(0f)
            } else if (disabled) {
                alpha.snapTo(1f)
            } else {
                alpha.animateTo(1f, V2Motion.enter())
            }
        }
        val loaded = preview
        if (loaded == null) {
            V2Icon(V2Glyphs.Widgets, 32.dp, LauncherTheme.colors.text3)
        } else {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.graphicsLayer { this.alpha = alpha.value },
            )
        }
    }
}
