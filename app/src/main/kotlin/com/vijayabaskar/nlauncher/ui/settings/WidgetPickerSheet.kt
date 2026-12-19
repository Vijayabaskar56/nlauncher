package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2BackdropState
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.widgets.AvailableWidget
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
@Composable
internal fun WidgetPickerSheet(
    host: WidgetHost,
    pageCount: Int,
    initialPage: Int,
    onPick: (AvailableWidget, page: Int) -> Unit,
    onDismiss: () -> Unit,
    /** The surface behind the picker, which blurs while it is open; null keeps the scrim alone. */
    backdrop: V2BackdropState? = null,
) {
    val colors = LauncherTheme.colors
    val pageCountSafe = pageCount.coerceAtLeast(1)
    var selectedPage by rememberSaveable { mutableIntStateOf(initialPage.coerceIn(0, pageCountSafe - 1)) }
    val page = selectedPage.coerceIn(0, pageCountSafe - 1)
    LaunchedEffect(pageCountSafe) {
        if (selectedPage !in 0 until pageCountSafe) selectedPage = pageCountSafe - 1
    }
    var isChoosingPage by rememberSaveable { mutableStateOf(false) }
    val pageRowInset = (V2Spacing.pageMargin - LauncherTheme.metrics.rowHorizontalPadding).coerceAtLeast(0.dp)
    var loadFailed by remember(host) { mutableStateOf(false) }
    val available by produceState<List<AvailableWidget>?>(initialValue = null, host) {
        value = withContext(Dispatchers.IO) {
            try {
                host.availableWidgets()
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
    val disabled = rememberAnimationsDisabled()
    val title = stringResource(R.string.widgets_picker_title)

    CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
        V2BottomSheet(onDismiss = onDismiss, title = title) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = V2Spacing.pageMargin),
            ) {
                Text(
                    text = title,
                    style = LauncherTheme.typography.cardHeader,
                    color = colors.text,
                    modifier = Modifier
                        .padding(horizontal = V2Spacing.pageMargin)
                        .semantics { heading() },
                )
                if (pageCountSafe > 1) {
                    NavigationRow(
                        label = stringResource(R.string.widgets_picker_page),
                        description = stringResource(R.string.widgets_page_of, page + 1, pageCountSafe),
                        onClick = { isChoosingPage = true },
                        modifier = Modifier.padding(horizontal = pageRowInset),
                    )
                }
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        if (disabled) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(V2Motion.surfaceEnterMs, easing = V2Motion.surfaceEasing)) togetherWith
                                fadeOut(tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing))
                        }
                    },
                    label = "widgetPickerContent",
                ) { current ->
                    when (current) {
                        PickerPhase.Loading -> PickerMessage(stringResource(R.string.widgets_picker_loading))
                        PickerPhase.Empty -> PickerMessage(stringResource(R.string.widgets_picker_empty))
                        PickerPhase.Error -> PickerMessage(stringResource(R.string.widgets_picker_error))
                        PickerPhase.Ready -> LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            groups.orEmpty().forEach { (group, widgets) ->
                                item(key = "group:${group.packageName}:${group.userSerial}") {
                                    GroupHeader(group = group, isWork = group.userSerial != personalSerial)
                                }
                                items(
                                    items = widgets,
                                    key = { widget -> "widget:${widget.option.provider}:${widget.option.userSerial}" },
                                ) { widget ->
                                    WidgetOptionRow(host = host, widget = widget, onClick = { onPick(widget, page) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isChoosingPage) {
        SettingsDialog(
            onDismissRequest = { isChoosingPage = false },
            title = stringResource(R.string.widgets_picker_page_title),
            dismissButton = {
                V2ActionButton(
                    label = stringResource(R.string.settings_cancel),
                    onClick = { isChoosingPage = false },
                    style = V2ActionStyle.Secondary,
                )
            },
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
        )
    }
}

@Composable
private fun GroupHeader(group: WidgetGroup, isWork: Boolean) {
    val title = if (isWork) stringResource(R.string.widgets_picker_work, group.appLabel) else group.appLabel
    V2SectionLabelRow(
        title = title,
        tone = V2SectionTone.Page,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = V2Spacing.pageGroupGap),
    )
}

@Composable
private fun WidgetOptionRow(host: WidgetHost, widget: AvailableWidget, onClick: () -> Unit) {
    val option = widget.option
    val cells = cellsFor(option.minWidthDp, option.minHeightDp, option.targetColumns, option.targetRows)
    val sizeText = stringResource(R.string.widgets_picker_cells, cells.columns, cells.rows)
    val spokenSize = stringResource(R.string.widgets_picker_cells_spoken, cells.columns, cells.rows)
    val spoken = "${option.label}, $spokenSize"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .v2PressScale()
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            }
            .padding(horizontal = V2Spacing.pageMargin, vertical = V2Spacing.fieldLabelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetPreview(host = host, widget = widget)
        Spacer(modifier = Modifier.width(V2Spacing.pageMargin))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline * 2)) {
            Text(
                text = option.label,
                style = LauncherTheme.typography.title,
                color = LauncherTheme.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = sizeText,
                style = LauncherTheme.typography.subtitle,
                color = LauncherTheme.colors.text2,
            )
        }
    }
}

/** The provider's preview, scaled to fit the slot; drawn off the main thread, since some are large. */
@Composable
private fun WidgetPreview(host: WidgetHost, widget: AvailableWidget) {
    val density = LocalDensity.current
    val maxWidthPx = with(density) { V2Spacing.widgetPreviewWidth.roundToPx() }
    val maxHeightPx = with(density) { V2Spacing.widgetPreviewHeight.roundToPx() }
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
            alpha.animateTo(1f, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    Box(
        modifier = Modifier.size(width = V2Spacing.widgetPreviewWidth, height = V2Spacing.widgetPreviewHeight),
        contentAlignment = Alignment.Center,
    ) {
        preview?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.graphicsLayer { this.alpha = alpha.value },
            )
        }
    }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.text2,
        modifier = Modifier.padding(horizontal = V2Spacing.pageMargin, vertical = V2Spacing.cardGap),
    )
}
