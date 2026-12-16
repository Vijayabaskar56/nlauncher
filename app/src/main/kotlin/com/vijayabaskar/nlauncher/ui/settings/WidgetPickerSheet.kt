package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.widgets.AvailableWidget
import com.vijayabaskar.nlauncher.widgets.WidgetGroup
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import com.vijayabaskar.nlauncher.widgets.cellsFor
import com.vijayabaskar.nlauncher.widgets.groupWidgetOptions
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SCRIM_ALPHA = 0.5f
private val SheetPadding = 16.dp
private val SectionGap = 12.dp
private val PreviewWidth = 96.dp
private val PreviewHeight = 64.dp
private val PreviewGap = 16.dp

/** Material tints raised surfaces with its primary colour; the sheet keeps the theme's own fill. */
private val SheetTonalElevation = 0.dp
private val DragHandleWidth = 32.dp
private val DragHandleHeight = 4.dp

/** Every widget the phone's apps offer, in every profile, grouped by app. Picking one starts the add. */
@Composable
internal fun WidgetPickerSheet(host: WidgetHost, onPick: (AvailableWidget) -> Unit, onDismiss: () -> Unit) {
    WidgetPickerSheet(
        host = host,
        pageCount = 1,
        initialPage = 0,
        onPick = { widget, _ -> onPick(widget) },
        onDismiss = onDismiss,
    )
}

/**
 * Picks a widget and the home page to add it to. The page survives the picker, so the add lands
 * on the page the user chose.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetPickerSheet(
    host: WidgetHost,
    pageCount: Int,
    initialPage: Int,
    onPick: (AvailableWidget, page: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pageCountSafe = pageCount.coerceAtLeast(1)
    var selectedPage by rememberSaveable { mutableIntStateOf(initialPage.coerceIn(0, pageCountSafe - 1)) }
    val page = selectedPage.coerceIn(0, pageCountSafe - 1)
    var isChoosingPage by rememberSaveable { mutableStateOf(false) }
    val pageRowInset = (SheetPadding - LauncherTheme.metrics.rowHorizontalPadding).coerceAtLeast(0.dp)
    val available by produceState<List<AvailableWidget>?>(initialValue = null, host) {
        value = withContext(Dispatchers.IO) { host.availableWidgets() }
    }
    val groups = available?.let { widgets ->
        val byProvider = widgets.associateBy { widget -> widget.option.provider to widget.option.userSerial }
        groupWidgetOptions(widgets.map { widget -> widget.option }).map { group ->
            group to group.options.map { option -> byProvider.getValue(option.provider to option.userSerial) }
        }
    }
    val personalSerial = available?.minOfOrNull { widget -> widget.option.userSerial }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = LauncherTheme.shapes.panel,
        containerColor = colors.backgroundSecondary,
        contentColor = colors.text,
        tonalElevation = SheetTonalElevation,
        scrimColor = colors.background.copy(alpha = SCRIM_ALPHA),
        dragHandle = { DragHandle() },
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SheetPadding)) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.widgets_picker_title),
                    style = LauncherTheme.typography.heading,
                    color = colors.text,
                    modifier = Modifier.padding(horizontal = SheetPadding).semantics { heading() },
                )
            }
            if (pageCountSafe > 1) {
                item(key = "page") {
                    NavigationRow(
                        label = stringResource(R.string.widgets_picker_page),
                        description = stringResource(R.string.widgets_page_of, page + 1, pageCountSafe),
                        onClick = { isChoosingPage = true },
                        modifier = Modifier.padding(horizontal = pageRowInset),
                    )
                }
            }
            when {
                groups == null -> item(key = "loading") { PickerMessage(stringResource(R.string.widgets_picker_loading)) }
                groups.isEmpty() -> item(key = "empty") { PickerMessage(stringResource(R.string.widgets_picker_empty)) }
                else -> groups.forEach { (group, widgets) ->
                    item(key = "group:${group.packageName}:${group.userSerial}") {
                        GroupHeader(group = group, isWork = group.userSerial != personalSerial)
                    }
                    items(items = widgets, key = { widget -> "widget:${widget.option.provider}:${widget.option.userSerial}" }) { widget ->
                        WidgetOptionRow(host = host, widget = widget, onClick = { onPick(widget, page) })
                    }
                }
            }
        }
    }

    if (isChoosingPage) {
        AlertDialog(
            onDismissRequest = { isChoosingPage = false },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { isChoosingPage = false }) {
                    Text(
                        text = stringResource(R.string.settings_cancel),
                        style = LauncherTheme.typography.title,
                        color = colors.textSecondary,
                    )
                }
            },
            title = { Text(text = stringResource(R.string.widgets_picker_page_title), style = LauncherTheme.typography.heading) },
            text = {
                RadioGroup {
                    for (index in 0 until pageCountSafe) {
                        RadioRow(
                            label = stringResource(R.string.widgets_page_option, index + 1),
                            selected = index == page,
                            onClick = {
                                selectedPage = index
                                isChoosingPage = false
                            },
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
}

@Composable
private fun GroupHeader(group: WidgetGroup, isWork: Boolean) {
    val title = if (isWork) stringResource(R.string.widgets_picker_work, group.appLabel) else group.appLabel
    Text(
        text = title,
        style = LauncherTheme.typography.section,
        color = LauncherTheme.colors.textSecondary,
        modifier = Modifier
            .padding(horizontal = SheetPadding)
            .padding(top = SectionGap * 2, bottom = SectionGap / 2)
            .semantics { heading() },
    )
}

@Composable
private fun WidgetOptionRow(host: WidgetHost, widget: AvailableWidget, onClick: () -> Unit) {
    val option = widget.option
    val cells = cellsFor(option.minWidthDp, option.minHeightDp, option.targetColumns, option.targetRows)
    val sizeText = stringResource(R.string.widgets_picker_cells, cells.columns, cells.rows)
    val spokenSize = stringResource(R.string.widgets_picker_cells_spoken, cells.columns, cells.rows)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = SheetPadding, vertical = SectionGap / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetPreview(host = host, widget = widget)
        Spacer(modifier = Modifier.width(PreviewGap))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = option.label, style = LauncherTheme.typography.body, color = LauncherTheme.colors.text)
            Text(
                text = sizeText,
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.textSecondary,
                modifier = Modifier.semantics { contentDescription = spokenSize },
            )
        }
    }
}

/** The provider's preview, scaled to fit the slot; drawn off the main thread, since some are large. */
@Composable
private fun WidgetPreview(host: WidgetHost, widget: AvailableWidget) {
    val density = LocalDensity.current
    val maxWidthPx = with(density) { PreviewWidth.roundToPx() }
    val maxHeightPx = with(density) { PreviewHeight.roundToPx() }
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
    Box(modifier = Modifier.size(width = PreviewWidth, height = PreviewHeight), contentAlignment = Alignment.Center) {
        preview?.let { bitmap ->
            Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = SheetPadding, vertical = SectionGap),
    )
}

@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier
            .padding(vertical = SectionGap)
            .size(width = DragHandleWidth, height = DragHandleHeight)
            .clip(CircleShape)
            .background(LauncherTheme.colors.textTertiary),
    )
}
