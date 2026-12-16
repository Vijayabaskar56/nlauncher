package com.vijayabaskar.nlauncher.ui.settings

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.vijayabaskar.nlauncher.widgets.LocalWidgetAdder
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.cellsFor
import kotlin.math.roundToInt

private val SpanValueWidth = 64.dp
private const val MINUS = "\u2212"
private const val PLUS = "+"

/** The app widgets on the home grid, grouped by page: add, resize, move between pages and remove. */
@Composable
internal fun WidgetsSection(home: HomeSettings, onHomeChange: HomeChange) {
    val host = LocalWidgetHost.current
    val adder = LocalWidgetAdder.current
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    val missingLabel = stringResource(R.string.widgets_missing)
    // Keyed on the ids, not the spans, so stepping a span reads no labels.
    val widgetIds = home.widgets.map { widget -> widget.appWidgetId }
    val labels = remember(host, widgetIds, missingLabel) {
        widgetIds.associateWith { id -> host?.labelFor(id) ?: missingLabel }
    }
    val providerInfos = remember(host, widgetIds) {
        widgetIds.associateWith { id -> host?.infoFor(id) }
    }
    val pages = home.widgets.groupBy { widget -> widget.page }.toList().sortedBy { (page, _) -> page }

    SettingsSection(title = stringResource(R.string.settings_section_widgets)) {
        if (home.widgets.isEmpty()) {
            Box(modifier = Modifier.padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
                Text(
                    text = stringResource(R.string.widgets_none),
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.textSecondary,
                )
            }
        }
        pages.forEachIndexed { pageIndex, (page, widgets) ->
            if (pageIndex > 0) SettingsDivider()
            PageHeading(page = page)
            widgets.forEachIndexed { index, widget ->
                if (index > 0) SettingsDivider()
                val id = widget.appWidgetId
                PlacedWidgetRow(
                    widget = widget,
                    label = labels[id] ?: missingLabel,
                    pageCount = home.pageCount,
                    maxColumns = home.layout.columns,
                    maxRows = home.layout.rows,
                    providerInfo = providerInfos[id],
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
        if (home.widgets.isNotEmpty()) SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.widgets_add),
            description = stringResource(R.string.widgets_add_description),
            onClick = { isPickerOpen = true },
            showChevron = false,
        )
    }

    if (isPickerOpen && host != null && adder != null) {
        WidgetPickerSheet(
            host = host,
            pageCount = home.pageCount,
            initialPage = 0,
            onPick = { widget, page ->
                isPickerOpen = false
                adder.add(widget, page)
            },
            onDismiss = { isPickerOpen = false },
        )
    }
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
private fun PageHeading(page: Int) {
    Text(
        text = stringResource(R.string.widgets_page_heading, page + 1),
        style = LauncherTheme.typography.section,
        color = LauncherTheme.colors.textSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = LauncherTheme.metrics.rowHorizontalPadding,
                end = LauncherTheme.metrics.rowHorizontalPadding,
                top = RowVerticalPadding,
                bottom = RowVerticalPadding / 2,
            )
            .semantics { heading() },
    )
}

@Composable
private fun PlacedWidgetRow(
    widget: PlacedWidget,
    label: String,
    pageCount: Int,
    maxColumns: Int,
    maxRows: Int,
    providerInfo: AppWidgetProviderInfo?,
    onMoveToPage: (Int) -> Unit,
    onResize: (spanX: Int, spanY: Int) -> Unit,
    onRemove: () -> Unit,
) {
    var isChoosingPage by rememberSaveable(widget.appWidgetId) { mutableStateOf(false) }
    val resources = LocalResources.current
    val density = resources.displayMetrics.density
    val widthRange = remember(providerInfo, maxColumns, density) {
        spanRange(maxColumns, providerInfo?.minResizeWidth ?: 0, providerInfo?.maxResizeWidth ?: 0, density)
    }
    val heightRange = remember(providerInfo, maxRows, density) {
        spanRange(maxRows, providerInfo?.minResizeHeight ?: 0, providerInfo?.maxResizeHeight ?: 0, density)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LauncherTheme.metrics.rowHorizontalPadding, top = RowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.End) {
                if (pageCount > 1) {
                    WidgetAction(
                        text = stringResource(R.string.widgets_move_page),
                        spoken = stringResource(R.string.widgets_move_page_spoken, label),
                        onClick = { isChoosingPage = true },
                    )
                }
                WidgetAction(
                    text = stringResource(R.string.widgets_remove),
                    spoken = stringResource(R.string.widgets_remove_spoken, label),
                    onClick = onRemove,
                    isDestructive = true,
                )
            }
        }
        SpanStepper(
            label = stringResource(R.string.widgets_width),
            value = widget.spanX,
            range = widthRange,
            valueText = { value -> resources.getString(R.string.widgets_cells, value) },
            spokenValue = { value -> resources.getString(R.string.widgets_cells_spoken, value) },
            spokenDecrease = stringResource(R.string.widgets_width_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_width_increase_spoken, label),
            onChange = { spanX -> onResize(spanX, widget.spanY) },
        )
        SpanStepper(
            label = stringResource(R.string.widgets_height),
            value = widget.spanY,
            range = heightRange,
            valueText = { value -> resources.getString(R.string.widgets_cells, value) },
            spokenValue = { value -> resources.getString(R.string.widgets_cells_spoken, value) },
            spokenDecrease = stringResource(R.string.widgets_height_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_height_increase_spoken, label),
            onChange = { spanY -> onResize(widget.spanX, spanY) },
        )
    }

    if (isChoosingPage) {
        MovePageDialog(
            widgetLabel = label,
            pageCount = pageCount,
            currentPage = widget.page,
            onSelect = { page ->
                isChoosingPage = false
                onMoveToPage(page)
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
            .padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLabel(label = label, description = null, modifier = Modifier.weight(1f))
        StepperButton(
            text = MINUS,
            spoken = spokenDecrease,
            enabled = value > range.first,
            onClick = { onChange(value - 1) },
        )
        Text(
            text = valueText(value),
            style = LauncherTheme.typography.body,
            color = LauncherTheme.colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = SpanValueWidth)
                .clearAndSetSemantics { contentDescription = spokenValue(value) },
        )
        StepperButton(
            text = PLUS,
            spoken = spokenIncrease,
            enabled = value < range.last,
            onClick = { onChange(value + 1) },
        )
    }
}

@Composable
private fun StepperButton(text: String, spoken: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = spoken },
    ) {
        Text(
            text = text,
            // The button speaks [spoken], which names the axis and the widget.
            modifier = Modifier.clearAndSetSemantics {},
            style = LauncherTheme.typography.title,
            color = if (enabled) colors.accent else colors.textTertiary,
        )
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
    val colors = LauncherTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_cancel),
                    style = LauncherTheme.typography.title,
                    color = colors.textSecondary,
                )
            }
        },
        title = { Text(text = stringResource(R.string.widgets_move_page_title, widgetLabel), style = LauncherTheme.typography.heading) },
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
        shape = LauncherTheme.shapes.panel,
        containerColor = colors.backgroundSecondary,
        titleContentColor = colors.text,
        textContentColor = colors.textSecondary,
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

@Composable
private fun WidgetAction(text: String, spoken: String, onClick: () -> Unit, enabled: Boolean = true, isDestructive: Boolean = false) {
    val colors = LauncherTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = spoken },
    ) {
        Text(
            text = text,
            // The button speaks [spoken], which names the widget; the bare verb would repeat it.
            modifier = Modifier.clearAndSetSemantics {},
            style = LauncherTheme.typography.accessory,
            color = when {
                !enabled -> colors.textTertiary
                isDestructive -> colors.red
                else -> colors.accent
            },
        )
    }
}
