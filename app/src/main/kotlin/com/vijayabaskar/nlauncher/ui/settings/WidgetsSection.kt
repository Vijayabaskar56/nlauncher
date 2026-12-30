package com.vijayabaskar.nlauncher.ui.settings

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.GridSpec
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.V2Stepper
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.home.canReadWallpaper
import com.vijayabaskar.nlauncher.ui.rememberAccessRequester
import com.vijayabaskar.nlauncher.widgets.LocalWidgetAdder
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.cellsFor
import kotlin.math.roundToInt

/**
 * The widgets on the home grid, grouped by page: add, resize, move between pages and remove.
 */
@Composable
internal fun WidgetsSection(
    home: HomeSettings,
    onHomeChange: HomeChange,
    showTitle: Boolean = true,
) {
    val messages = LocalSettingsMessages.current
    val undoLabel = stringResource(R.string.home_undo)
    val latestHome by rememberUpdatedState(home)
    val host = LocalWidgetHost.current
    val adder = LocalWidgetAdder.current
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    val missingLabel = stringResource(R.string.widgets_missing)
    val resources = LocalResources.current
    // Keyed on the ids, not the spans, so stepping a span reads no labels.
    val widgetIds = home.widgets.map { widget -> widget.appWidgetId }
    val shown = remember(host, missingLabel, resources) { HashMap<Int, ShownWidget>() }
    remember(shown, widgetIds) {
        // A removed one stays: its row still says what it was while it closes.
        home.widgets.forEach { widget ->
            val id = widget.appWidgetId
            shown[id] = if (widget.isBuiltin) {
                ShownWidget(resources.getString(builtinWidgetLabel(widget.builtinKind)), providerInfo = null)
            } else {
                ShownWidget(host?.labelFor(id) ?: missingLabel, host?.infoFor(id))
            }
        }
    }
    // A second tap on a row's X must not run out the Undo that the first one offers.
    val removing = remember { mutableSetOf<Int>() }
    val pages = remember(home.widgets) {
        home.widgets.groupBy { widget -> widget.page }.toList().sortedBy { (page, _) -> page }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (showTitle) {
            SettingsSectionLabel(title = stringResource(R.string.settings_section_widgets))
        }
        SettingsRowList(
            items = pages,
            key = { (page, _) -> page },
            isCard = false,
            emptyText = stringResource(R.string.widgets_none),
        ) { (page, widgets) ->
            Column {
                // The gap is under each page, not over its label, so it closes with a page that leaves.
                SettingsSectionLabel(title = stringResource(R.string.widgets_page_heading, page + 1), isFirst = true)
                SettingsRowList(items = widgets, key = PlacedWidget::appWidgetId) { widget ->
                    val id = widget.appWidgetId
                    val label = shown[id]?.label ?: missingLabel
                    val removed = stringResource(R.string.home_removed, label)
                    PlacedWidgetRow(
                        widget = widget,
                        label = label,
                        pageCount = home.pageCount,
                        maxColumns = home.layout.columns,
                        maxRows = home.layout.rows,
                        providerInfo = shown[id]?.providerInfo,
                        hasRoomOn = { targetPage -> moveWidgetToPage(home, id, targetPage) != home },
                        onMoveToPage = { targetPage ->
                            onHomeChange { current -> moveWidgetToPage(current, id, targetPage) }
                        },
                        onResizeBy = { columns, rows ->
                            onHomeChange { current ->
                                val stored = current.widgets.firstOrNull { placed -> placed.appWidgetId == id }
                                if (stored == null) current else HomeGrid.resizingWidget(current, id, stored.spanX + columns, stored.spanY + rows)
                            }
                        },
                        onRemove = remove@{
                            if (!removing.add(id)) return@remove
                            // An app widget comes back only by its id, so the host keeps that until the Undo is gone.
                            host?.hold(id)
                            onHomeChange { current -> HomeGrid.removing(current, HomeItemKey.Widget(id)) }
                            messages.show(removed, actionLabel = undoLabel, onExpired = {
                                removing -= id
                                host?.deleteWidget(id)
                            }) {
                                removing -= id
                                // Still listed: the removal is not stored yet, and the restore comes after it.
                                val isListed = latestHome.widgets.any { placed -> placed.appWidgetId == id }
                                if (!isListed && HomeGrid.restoringWidget(latestHome, widget) == latestHome) {
                                    host?.deleteWidget(id)
                                    messages.show(resources.getString(R.string.action_add_to_home_no_room))
                                } else {
                                    onHomeChange { current -> HomeGrid.restoringWidget(current, widget) }
                                }
                            }
                        },
                    )
                }
                SettingsCardGap()
            }
        }
        Column {
            if (pages.isEmpty()) SettingsCardGap()
            SettingsCard {
                AddWidgetRow(onClick = { isPickerOpen = true })
            }
        }
        SettingsCardGap()
        GlassWidgetsCard(home.glassWidgets) { isOn -> onHomeChange { current -> current.copy(glassWidgets = isOn) } }
    }

    if (isPickerOpen) {
        SettingsSheet(onDismiss = { isPickerOpen = false }) {
            WidgetPickerSheet(
                host = host,
                pageCount = home.pageCount,
                initialPage = 0,
                columns = home.layout.columns,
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
                        onNoRoom = { messages.show(resources.getString(R.string.action_add_to_home_no_room)) },
                        onAlreadyThere = {
                            val name = resources.getString(builtinWidgetLabel(kind))
                            messages.show(resources.getString(R.string.action_add_to_home_already_named, name))
                        },
                    )
                },
                onDismiss = { isPickerOpen = false },
            )
        }
    }
}

/** What a widget's row says and shows; neither can be read again once its id is freed. */
private class ShownWidget(val label: String, val providerInfo: AppWidgetProviderInfo?)

/** The "Glass widgets" switch and, while it is on without the access it needs, the row that asks for that. */
@Composable
private fun GlassWidgetsCard(isOn: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val requestAccess = rememberAccessRequester()
    var hasAccess by remember { mutableStateOf(canReadWallpaper(context)) }
    // The user gives access outside this page, so look again whenever they come back.
    LifecycleResumeEffect(context) {
        hasAccess = canReadWallpaper(context)
        onPauseOrDispose {}
    }
    SettingsCard {
        SwitchRow(
            label = stringResource(R.string.widgets_glass),
            about = RowAbout.GlassWidgets,
            description = stringResource(R.string.widgets_glass_description),
            checked = isOn,
            onCheckedChange = onChange,
            waiting = !hasAccess,
            leading = { SettingsRowIcon(SettingRow.GlassWidgets) },
        )
        if (isOn && !hasAccess) {
            SettingsDivider()
            val title = stringResource(R.string.widgets_glass_access)
            SettingsRow(
                title = title,
                about = RowAbout.WallpaperAccess,
                subtitle = stringResource(R.string.widgets_glass_access_description),
                trailing = V2SettingsTrailing.None,
                leading = { SettingsRowIcon(SettingRow.WallpaperAccess) },
                action = {
                    val allow = stringResource(R.string.access_allow)
                    NamedActionButton(
                        label = allow,
                        spokenLabel = "$allow, $title",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                SystemActions(context).openAllFilesAccess()
                            } else {
                                requestAccess(RequiredAccess.Media)
                            }
                        },
                        compact = true,
                    )
                },
            )
        }
    }
}

@Composable
private fun AddWidgetRow(onClick: () -> Unit) {
    NavigationRow(
        label = stringResource(R.string.widgets_add),
        about = RowAbout.AddWidget,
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
    label: String,
    pageCount: Int,
    maxColumns: Int,
    maxRows: Int,
    providerInfo: AppWidgetProviderInfo?,
    hasRoomOn: (page: Int) -> Boolean,
    onMoveToPage: (Int) -> Unit,
    // By how much, not to what: a second tap can come before the first is stored.
    onResizeBy: (columns: Int, rows: Int) -> Unit,
    onRemove: () -> Unit,
) {
    var isChoosingPage by rememberSaveable(widget.appWidgetId) { mutableStateOf(false) }
    val density = LocalResources.current.displayMetrics.density
    val builtinRanges = builtinSpanRanges(widget, maxColumns, maxRows)
    val widthRange = remember(providerInfo, maxColumns, density, builtinRanges) {
        builtinRanges?.first ?: spanRange(maxColumns, providerInfo?.minResizeWidth ?: 0, providerInfo?.maxResizeWidth ?: 0, density)
    }
    val heightRange = remember(providerInfo, maxRows, density, builtinRanges) {
        builtinRanges?.second ?: spanRange(maxRows, providerInfo?.minResizeHeight ?: 0, providerInfo?.maxResizeHeight ?: 0, density)
    }
    // Two widgets from one app share a glyph and often a label; size and spot tell them apart.
    val detail = stringResource(R.string.widgets_placed_detail, widget.spanX, widget.spanY, widget.y + 1, widget.x + 1)
    val spokenDetail = stringResource(R.string.widgets_placed_detail_spoken, widget.spanX, widget.spanY, widget.y + 1, widget.x + 1)

    Column {
        SettingsRow(
            title = label,
            about = RowAbout.PlacedWidget,
            subtitle = detail,
            trailing = V2SettingsTrailing.None,
            leading = {
                if (widget.isBuiltin) {
                    V2Icon(builtinWidgetGlyph(widget.builtinKind), V2Spacing.pageGlyph, LauncherTheme.colors.text)
                } else {
                    WidgetProviderIcon(providerInfo)
                }
            },
            modifier = Modifier.semantics { contentDescription = "$label, $spokenDetail" },
            action = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (pageCount > 1) {
                        NamedActionButton(
                            label = stringResource(R.string.widgets_move_page),
                            spokenLabel = stringResource(R.string.widgets_move_page_spoken, label),
                            onClick = { isChoosingPage = true },
                            compact = true,
                            style = V2ActionStyle.Secondary,
                        )
                    }
                    ListRemoveButton(
                        label = stringResource(R.string.widgets_remove_spoken, label),
                        onRemove = onRemove,
                        modifier = Modifier.rowEndControl(),
                    )
                }
            },
        )
        SpanRow(
            label = stringResource(R.string.widgets_width),
            about = RowAbout.WidgetWidth,
            span = widget.spanX,
            range = widthRange,
            spokenDecrease = stringResource(R.string.widgets_width_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_width_increase_spoken, label),
            onChange = { spanX -> onResizeBy(spanX - widget.spanX, 0) },
        )
        SpanRow(
            label = stringResource(R.string.widgets_height),
            about = RowAbout.WidgetHeight,
            span = widget.spanY,
            range = heightRange,
            spokenDecrease = stringResource(R.string.widgets_height_decrease_spoken, label),
            spokenIncrease = stringResource(R.string.widgets_height_increase_spoken, label),
            onChange = { spanY -> onResizeBy(0, spanY - widget.spanY) },
        )
    }

    if (isChoosingPage) {
        MovePageSheet(
            widgetLabel = label,
            pageCount = pageCount,
            currentPage = widget.page,
            hasRoomOn = hasRoomOn,
            onSelect = { page -> if (page != widget.page) onMoveToPage(page) },
            onDismiss = { isChoosingPage = false },
        )
    }
}

/** A widget's width or height in grid cells, its label under the widget's own. */
@Composable
private fun SpanRow(
    label: String,
    about: RowAbout,
    span: Int,
    range: IntRange,
    spokenDecrease: String,
    spokenIncrease: String,
    onChange: (Int) -> Unit,
) {
    SettingsRow(
        title = label,
        about = about,
        trailing = V2SettingsTrailing.None,
        // Holds the glyph's column open.
        leading = {},
        action = {
            V2Stepper(
                value = span,
                onValueChange = onChange,
                range = range,
                decreaseLabel = spokenDecrease,
                increaseLabel = spokenIncrease,
                spokenValue = pluralStringResource(R.plurals.widgets_cells_spoken, span, span),
            )
        },
    )
}

/** Picks the page a widget moves to. One with no room for it says so and cannot be picked. */
@Composable
private fun MovePageSheet(
    widgetLabel: String,
    pageCount: Int,
    currentPage: Int,
    hasRoomOn: (page: Int) -> Boolean,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.widgets_move_page_title, widgetLabel)
    SettingsSheet(onDismiss = onDismiss) {
        val sheet = rememberV2SheetState()
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            V2SheetLayout(title = title) {
                SettingsCard(Modifier.selectableGroup()) {
                    for (page in 0 until pageCount) {
                        if (page > 0) SettingsDivider()
                        val isOpen = page == currentPage || hasRoomOn(page)
                        V2ChoiceRow(
                            title = stringResource(R.string.widgets_page_option, page + 1),
                            subtitle = if (isOpen) null else stringResource(R.string.widgets_page_full),
                            selected = page == currentPage,
                            enabled = isOpen,
                            onClick = { sheet.closeThen { onSelect(page) } },
                        )
                    }
                }
            }
        }
    }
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
