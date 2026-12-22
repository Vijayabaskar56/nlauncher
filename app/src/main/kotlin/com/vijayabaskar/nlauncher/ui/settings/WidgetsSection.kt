package com.vijayabaskar.nlauncher.ui.settings

import android.content.Context
import android.widget.Toast
import com.vijayabaskar.nlauncher.ui.home.builtin.addBuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinSpanRanges
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetGlyph
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.runtime.produceState
import androidx.compose.foundation.Image
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.GridSpec
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PlacementState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2PlacementState
import com.vijayabaskar.nlauncher.ui.components.v2AnimatePlacement
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.widgets.LocalWidgetAdder
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.cellsFor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The app widgets on the home grid, grouped by page: add, resize, move between pages and remove. */
@Composable
internal fun WidgetsSection(home: HomeSettings, onHomeChange: HomeChange, showTitle: Boolean = true) {
    val host = LocalWidgetHost.current
    val adder = LocalWidgetAdder.current
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    val missingLabel = stringResource(R.string.widgets_missing)
    val resources = LocalResources.current
    // Keyed on the ids, not the spans, so stepping a span reads no labels.
    val widgetIds = home.widgets.map { widget -> widget.appWidgetId }
    val builtinKinds = home.widgets.filter(PlacedWidget::isBuiltin).associate { widget -> widget.appWidgetId to widget.builtinKind }
    val labels = remember(host, widgetIds, missingLabel, resources) {
        widgetIds.associateWith { id ->
            if (id in builtinKinds) resources.getString(builtinWidgetLabel(builtinKinds[id])) else host?.labelFor(id) ?: missingLabel
        }
    }
    val providerInfos = remember(host, widgetIds) {
        widgetIds.associateWith { id -> host?.infoFor(id) }
    }
    val pages = home.widgets.groupBy { widget -> widget.page }.toList().sortedBy { (page, _) -> page }
    val placement = rememberV2PlacementState()

    Column(modifier = Modifier.fillMaxWidth()) {
        if (showTitle) {
            SettingsSectionLabel(title = stringResource(R.string.settings_section_widgets))
        }
        if (home.widgets.isEmpty()) {
            SettingsCard {
                SettingsNote(stringResource(R.string.widgets_none))
                SettingsDivider()
                AddWidgetRow(onClick = { isPickerOpen = true })
            }
        } else {
            // Keyed, so a row or page that takes over a removed one's place never takes its faded-out state.
            pages.forEach { (page, widgets) ->
                key(page) {
                    SettingsSectionLabel(title = stringResource(R.string.widgets_page_heading, page + 1))
                    SettingsCard {
                        widgets.forEachIndexed { index, widget ->
                            val id = widget.appWidgetId
                            key(id) {
                                if (index > 0) SettingsDivider()
                                PlacedWidgetRow(
                                    widget = widget,
                                    placement = placement,
                                    label = labels[id] ?: missingLabel,
                                    pageCount = home.pageCount,
                                    maxColumns = home.layout.columns,
                                    maxRows = home.layout.rows,
                                    providerInfo = providerInfos[id],
                                    hasRoomOn = { targetPage -> moveWidgetToPage(home, id, targetPage) != home },
                                    onMoveToPage = { targetPage ->
                                        onHomeChange { current -> moveWidgetToPage(current, id, targetPage) }
                                    },
                                    onResize = { spanX, spanY ->
                                        onHomeChange { current -> HomeGrid.resizingWidget(current, id, spanX, spanY) }
                                    },
                                    onRemove = {
                                        onHomeChange { current -> HomeGrid.removing(current, HomeItemKey.Widget(id)) }
                                        host?.deleteWidget(id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            SettingsCardGap()
            SettingsCard {
                AddWidgetRow(onClick = { isPickerOpen = true })
            }
        }
    }

    if (isPickerOpen) {
        val context = LocalContext.current
        SettingsSheet(onDismiss = { isPickerOpen = false }) {
            WidgetPickerSheet(
                host = host,
                pageCount = home.pageCount,
                initialPage = 0,
                onPick = { widget, page ->
                    isPickerOpen = false
                    adder?.add(widget, page)
                },
                onPickBuiltin = { kind, page ->
                    isPickerOpen = false
                    addBuiltinWidget(
                        kind = kind,
                        page = page,
                        updateHome = onHomeChange,
                        onNoRoom = { showNoRoom(context) },
                        onAlreadyThere = {
                            val name = context.getString(builtinWidgetLabel(kind))
                            Toast.makeText(
                                context,
                                context.getString(R.string.action_add_to_home_already_named, name),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                },
                onDismiss = { isPickerOpen = false },
            )
        }
    }
}

private fun showNoRoom(context: Context) {
    Toast.makeText(context, R.string.action_add_to_home_no_room, Toast.LENGTH_SHORT).show()
}

@Composable
private fun AddWidgetRow(onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    NavigationRow(
        label = stringResource(R.string.widgets_add),
        description = stringResource(R.string.widgets_add_description),
        onClick = onClick,
        showChevron = false,
        leading = { SettingsRowIcon(SettingRow.AddWidget) },
    )
}

/** Moves a widget to the first free spot on [page], leaving it where it is when the page is full. */
private fun moveWidgetToPage(home: HomeSettings, appWidgetId: Int, page: Int): HomeSettings {
    val widget = home.widgets.firstOrNull { candidate -> candidate.appWidgetId == appWidgetId } ?: return home
    if (page == widget.page || page !in 0 until home.pageCount) return home
    val spec = GridSpec.of(home)
    val occupied = HomeGrid.occupants(home, page).mapTo(mutableSetOf()) { occupant -> occupant.placement.rect }
    val spot = HomeGrid.firstFreeSpot(spec, occupied, page, widget.spanX, widget.spanY) ?: return home
    return HomeGrid.moving(home, HomeItemKey.Widget(appWidgetId), page, spot.x, spot.y)
}

@Composable
private fun PlacedWidgetRow(
    widget: PlacedWidget,
    placement: V2PlacementState,
    label: String,
    pageCount: Int,
    maxColumns: Int,
    maxRows: Int,
    providerInfo: AppWidgetProviderInfo?,
    hasRoomOn: (page: Int) -> Boolean,
    onMoveToPage: (Int) -> Unit,
    onResize: (spanX: Int, spanY: Int) -> Unit,
    onRemove: () -> Unit,
) {
    var isChoosingPage by rememberSaveable(widget.appWidgetId) { mutableStateOf(false) }
    val resources = LocalResources.current
    val density = resources.displayMetrics.density
    val colors = LauncherTheme.colors
    val builtinRanges = builtinSpanRanges(widget, maxColumns, maxRows)
    val widthRange = remember(providerInfo, maxColumns, density, builtinRanges) {
        builtinRanges?.first ?: spanRange(maxColumns, providerInfo?.minResizeWidth ?: 0, providerInfo?.maxResizeWidth ?: 0, density)
    }
    val heightRange = remember(providerInfo, maxRows, density, builtinRanges) {
        builtinRanges?.second ?: spanRange(maxRows, providerInfo?.minResizeHeight ?: 0, providerInfo?.maxResizeHeight ?: 0, density)
    }
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val exit = remember { Animatable(0f) }
    var leaving by remember(widget.appWidgetId) { mutableStateOf(false) }
    fun leave(then: () -> Unit) {
        if (leaving) return
        if (disabled) {
            then()
        } else {
            leaving = true
            scope.launch {
                // The write runs even when leaving the page cancels the exit animation.
                try {
                    exit.animateTo(1f, tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing))
                } finally {
                    then()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .v2AnimatePlacement(widget.appWidgetId, placement)
            .graphicsLayer {
                val p = exit.value
                alpha = 1f - p
                scaleX = 1f - 0.03f * p
                scaleY = 1f - 0.03f * p
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = V2Spacing.pageRowPadding,
                    end = V2Spacing.pageRowPadding,
                    top = V2Spacing.pageNotePadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
        ) {
            if (widget.isBuiltin) {
                V2Icon(builtinWidgetGlyph(widget.builtinKind), V2Spacing.pageGlyph, colors.text)
            } else {
                WidgetProviderIcon(providerInfo)
            }
            // Two widgets from one app share a glyph and often a label; size and spot tell them apart.
            val detail = stringResource(R.string.widgets_placed_detail, widget.spanX, widget.spanY, widget.y + 1, widget.x + 1)
            val spokenDetail = stringResource(R.string.widgets_placed_detail_spoken, widget.spanX, widget.spanY, widget.y + 1, widget.x + 1)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
            ) {
                Text(
                    text = label,
                    style = LauncherTheme.typography.title,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = spokenDetail },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                if (pageCount > 1) {
                    NamedActionButton(
                        label = stringResource(R.string.widgets_move_page),
                        spokenLabel = stringResource(R.string.widgets_move_page_spoken, label),
                        onClick = { isChoosingPage = true },
                        compact = true,
                        style = V2ActionStyle.Secondary,
                    )
                }
                NamedActionButton(
                    label = stringResource(R.string.widgets_remove),
                    spokenLabel = stringResource(R.string.widgets_remove_spoken, label),
                    onClick = { leave(onRemove) },
                    compact = true,
                    style = V2ActionStyle.Secondary,
                    destructive = true,
                )
            }
        }
        SpanStepper(
            label = stringResource(R.string.widgets_width),
            value = widget.spanX,
            range = widthRange,
            valueText = { value -> resources.getQuantityString(R.plurals.widgets_cells, value, value) },
            spokenValue = { value -> resources.getQuantityString(R.plurals.widgets_cells_spoken, value, value) },
            spokenDecrease = stringResource(R.string.widgets_width_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_width_increase_spoken, label),
            onChange = { spanX -> onResize(spanX, widget.spanY) },
        )
        SpanStepper(
            label = stringResource(R.string.widgets_height),
            value = widget.spanY,
            range = heightRange,
            valueText = { value -> resources.getQuantityString(R.plurals.widgets_cells, value, value) },
            spokenValue = { value -> resources.getQuantityString(R.plurals.widgets_cells_spoken, value, value) },
            spokenDecrease = stringResource(R.string.widgets_height_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_height_increase_spoken, label),
            onChange = { spanY -> onResize(widget.spanX, spanY) },
        )
        Spacer(Modifier.height(V2Spacing.pageNotePadding))
    }

    if (isChoosingPage) {
        val context = LocalContext.current
        MovePageDialog(
            widgetLabel = label,
            pageCount = pageCount,
            currentPage = widget.page,
            onSelect = { page ->
                isChoosingPage = false
                // The row fades out only for a move that will happen; nothing would bring it back.
                when {
                    page == widget.page -> Unit
                    hasRoomOn(page) -> leave { onMoveToPage(page) }
                    else -> showNoRoom(context)
                }
            },
            onDismiss = { isChoosingPage = false },
        )
    }
}

@Composable
private fun SpanStepper(
    label: String,
    value: Int,
    range: IntRange,
    valueText: (Int) -> String,
    spokenValue: (Int) -> String,
    spokenDecrease: String,
    spokenIncrease: String,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.touchTarget)
            .padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(V2Spacing.pageGlyph + V2Spacing.pageRowGap))
        RowLabel(label = label, description = null, modifier = Modifier.weight(1f))
        StepperButton(
            glyph = V2Glyphs.Remove,
            spoken = spokenDecrease,
            enabled = value > range.first,
            onClick = { onChange(value - 1) },
        )
        Text(
            text = valueText(value),
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = V2Spacing.spanValueWidth)
                .clearAndSetSemantics { contentDescription = spokenValue(value) },
        )
        StepperButton(
            glyph = V2Glyphs.Plus,
            spoken = spokenIncrease,
            enabled = value < range.last,
            onClick = { onChange(value + 1) },
        )
    }
}

@Composable
private fun StepperButton(glyph: ImageVector, spoken: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = Modifier
            .size(V2Spacing.touchTarget)
            .clip(shape)
            .v2PressScale(enabled = enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                if (!enabled) disabled()
                onClick {
                    if (enabled) {
                        onClick()
                        true
                    } else {
                        false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.smallIcon)
                .clip(shape)
                .border(V2Spacing.hairline, colors.line, shape),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(glyph, V2Spacing.iconSmall, if (enabled) colors.text else colors.text3)
        }
    }
}

@Composable
private fun MovePageDialog(
    widgetLabel: String,
    pageCount: Int,
    currentPage: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.widgets_move_page_title, widgetLabel),
        dismissButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_cancel),
                onClick = onDismiss,
                style = V2ActionStyle.Secondary,
            )
        },
        text = {
            RadioGroup {
                for (page in 0 until pageCount) {
                    RadioRow(
                        label = stringResource(R.string.widgets_page_option, page + 1),
                        selected = page == currentPage,
                        onClick = { onSelect(page) },
                    )
                }
            }
        },
    )
}

/** The span limits in cells: the grid's, and on Android 12+ the provider's own resize limits. */
private fun spanRange(maxCells: Int, minPx: Int, maxPx: Int, density: Float): IntRange {
    val max = maxCells.coerceAtLeast(1)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || density <= 0f) return 1..max
    val minCells = if (minPx > 0) cellsForDp(minPx, density) else 1
    val maxCellsFromProvider = if (maxPx > 0) cellsForDp(maxPx, density) else max
    val lower = minCells.coerceIn(1, max)
    val upper = maxCellsFromProvider.coerceIn(lower, max)
    return lower..upper
}

private fun cellsForDp(px: Int, density: Float): Int {
    val dp = (px / density).roundToInt()
    return cellsFor(dp, 0).columns
}

/**
 * A placed widget's own mark: its provider's icon in grey, so each row reads as its widget
 * rather than all sharing one glyph. The widget glyph shows while it loads, or when the
 * provider is gone or has no icon.
 */
@Composable
private fun WidgetProviderIcon(providerInfo: AppWidgetProviderInfo?) {
    val context = LocalContext.current
    val colors = LauncherTheme.colors
    val sizePx = with(LocalDensity.current) { V2Spacing.pageGlyph.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, providerInfo, sizePx) {
        val info = providerInfo ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                info.loadIcon(context, context.resources.displayMetrics.densityDpi)
                    ?.toBitmap(width = sizePx, height = sizePx)
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
        val loaded = icon
        if (loaded == null) {
            V2Icon(V2Glyphs.Widgets, V2Spacing.pageGlyph, colors.text)
        } else {
            Image(
                bitmap = loaded,
                // The row's label names the widget.
                contentDescription = null,
                colorFilter = GreyscaleFilter,
                modifier = Modifier.size(V2Spacing.pageGlyph),
            )
        }
    }
}

/** Drops colour from a provider's icon so it sits with the monochrome row glyphs. */
private val GreyscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
