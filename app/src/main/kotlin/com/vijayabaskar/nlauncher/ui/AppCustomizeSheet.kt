package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberV2StateFraction
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val GridCellSize = V2Spacing.resultRowHeight
private val GridIconSize = V2Spacing.leadingPlate

/** The picker is this tall whatever it holds, so the sheet never moves while a pack is read. */
private val PickerHeight = V2Spacing.sheetGridMaxHeight
internal const val IconPickerTag = "customize_icon_picker"

/** Saves the picked icon across rotation; an empty string records the explicit "use app icon" choice. */
private val IconRefSaver = Saver<IconRef?, String>(
    save = { icon -> if (icon == null) "" else "${icon.packPackage}\u0000${icon.drawableName}" },
    restore = { saved ->
        if (saved.isEmpty()) {
            null
        } else {
            val separator = saved.indexOf('\u0000')
            if (separator < 0) null else IconRef(saved.substring(0, separator), saved.substring(separator + 1))
        }
    },
)

/**
 * Lets the user rename [app], pick a replacement icon from an installed pack and keep the app's
 * shortcuts out of Search. [app] must carry
 * the app's own label, not the overridden one, so the sheet can tell a rename from no change.
 * Save reports the normalised override through [onSave], null when nothing differs from the app;
 * Reset reports null. Either way [onDismiss] runs first, on the same tap.
 */
@Composable
fun AppCustomizeSheet(
    app: InstalledApp,
    override: AppOverride?,
    iconPacks: List<IconPack>,
    /** The pack the picker opens on when [override] names none: the one the launcher draws with. */
    preferredPack: String?,
    loadAppIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
    cachedAppIcon: (InstalledApp, Int) -> ImageBitmap?,
    packIcons: suspend (packPackage: String) -> List<IconRef>,
    loadPackIcon: suspend (IconRef, Int) -> ImageBitmap?,
    cachedPackIcon: (IconRef, Int) -> ImageBitmap?,
    onSave: (AppOverride?) -> Unit,
    onDismiss: () -> Unit,
    /** Whether [app] publishes shortcuts, so there is something to keep out of Search. */
    hasShortcuts: Boolean = false,
) {
    var name by rememberSaveable(app.id) { mutableStateOf(override?.label ?: app.label) }
    var chosenIcon by rememberSaveable(app.id, stateSaver = IconRefSaver) { mutableStateOf(override?.icon) }
    var shortcutsInSearch by rememberSaveable(app.id) { mutableStateOf(override?.shortcutsInSearch != false) }

    NameSheet(
        title = stringResource(R.string.customize_title),
        name = name,
        onNameChange = { name = it },
        ownName = app.label,
        icon = {
            val previewIcon = chosenIcon
            AsyncIcon(
                key = previewIcon ?: app.id,
                size = V2Spacing.sheetIcon,
                load = { sizePx ->
                    if (previewIcon != null) loadPackIcon(previewIcon, sizePx) else loadAppIcon(app, sizePx)
                },
                cached = { sizePx ->
                    if (previewIcon != null) cachedPackIcon(previewIcon, sizePx) else cachedAppIcon(app, sizePx)
                },
            )
        },
        onReset = { onSave(null) },
        onSave = { onSave(normalizedOverride(app.label, name, chosenIcon, shortcutsInSearch)) },
        onDismiss = onDismiss,
    ) {
        // Android lists shortcuts only for the Home app, so one turned off keeps its switch without them.
        if (hasShortcuts || override?.shortcutsInSearch == false) {
            V2SettingsGroupCard {
                V2SettingsRow(
                    title = stringResource(R.string.customize_shortcuts_in_search),
                    trailing = V2SettingsTrailing.Switch,
                    checked = shortcutsInSearch,
                    onCheckedChange = { shortcutsInSearch = it },
                )
            }
        }
        SheetSectionLabel(stringResource(R.string.customize_icon_label))
        if (iconPacks.isEmpty()) {
            V2Message(stringResource(R.string.customize_no_icon_packs))
        } else {
            IconPicker(
                app = app,
                loadAppIcon = loadAppIcon,
                cachedAppIcon = cachedAppIcon,
                iconPacks = iconPacks,
                preferredPack = preferredPack,
                chosenIcon = chosenIcon,
                onChoose = { chosenIcon = it },
                packIcons = packIcons,
                loadPackIcon = loadPackIcon,
                cachedPackIcon = cachedPackIcon,
            )
        }
    }
}

/**
 * [AppCustomizeSheet] for a result that is not an app, which has only a name to change. [result]
 * carries its own name and [savedName] the user's. [onSave] gets null for the result's own name.
 */
@Composable
fun ResultRenameSheet(
    result: LauncherResult,
    savedName: String?,
    icons: RowIcons,
    iconStyleKey: Any?,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(result.id) { mutableStateOf(savedName ?: result.title) }
    var isRefused by rememberSaveable(result.id) { mutableStateOf(false) }
    NameSheet(
        title = stringResource(R.string.action_rename),
        name = name,
        onNameChange = {
            name = it
            isRefused = false
        },
        ownName = result.title,
        error = if (isRefused) stringResource(R.string.customize_name_is_number) else null,
        icon = { ResultIcon(result = result, size = V2Spacing.sheetIcon, icons = icons, iconStyleKey = iconStyleKey) },
        onReset = { onSave(null) },
        onSave = { onSave(chosenName(result.title, name)) },
        canSave = { result.acceptsName(chosenName(result.title, name)).also { accepted -> isRefused = !accepted } },
        onDismiss = onDismiss,
    )
}

/** The sheet both share: the item's icon, its name to edit, Reset and Save, and [more] of what can be changed. */
@Composable
private fun NameSheet(
    title: String,
    name: String,
    onNameChange: (String) -> Unit,
    /** Shown while the field is empty, since saving that brings it back. */
    ownName: String,
    icon: @Composable () -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    error: String? = null,
    /** Asked on Save; the sheet stays open on false. */
    canSave: () -> Boolean = { true },
    more: (@Composable ColumnScope.() -> Unit)? = null,
) {
    // No half-open stop: the grid and the Save button both need the full height.
    val sheetState = rememberV2SheetState()
    V2BottomSheet(
        onDismiss = onDismiss,
        state = sheetState,
        title = title,
    ) {
        V2SheetLayout(
            title = title,
            icon = icon,
            buttons = {
                V2ActionButton(
                    label = stringResource(R.string.customize_reset),
                    onClick = { sheetState.closeThen(onReset) },
                    style = V2ActionStyle.Secondary,
                )
                V2ActionButton(
                    label = stringResource(R.string.customize_save),
                    onClick = { if (canSave()) sheetState.closeThen(onSave) },
                )
            },
        ) {
            Column {
                // Alone in the sheet, the field needs no heading.
                if (more != null) SheetSectionLabel(stringResource(R.string.customize_name_label))
                V2TextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = ownName,
                    supportingText = error,
                    isError = error != null,
                    spokenLabel = stringResource(R.string.customize_name_label),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
            }
            more?.invoke(this)
        }
    }
}

@Composable
private fun SheetSectionLabel(title: String) {
    V2SectionLabelRow(title = title, tone = V2SectionTone.Page)
}

@Composable
private fun IconPicker(
    app: InstalledApp,
    loadAppIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
    cachedAppIcon: (InstalledApp, Int) -> ImageBitmap?,
    iconPacks: List<IconPack>,
    preferredPack: String?,
    chosenIcon: IconRef?,
    onChoose: (IconRef?) -> Unit,
    packIcons: suspend (packPackage: String) -> List<IconRef>,
    loadPackIcon: suspend (IconRef, Int) -> ImageBitmap?,
    cachedPackIcon: (IconRef, Int) -> ImageBitmap?,
) {
    val initialPack = iconPacks.firstOrNull { it.packageName == chosenIcon?.packPackage }
        ?: iconPacks.firstOrNull { it.packageName == preferredPack }
        ?: iconPacks.first()
    var selectedPackage by rememberSaveable { mutableStateOf(initialPack.packageName) }
    var filter by rememberSaveable { mutableStateOf("") }

    val gridIconPx = with(LocalDensity.current) { GridIconSize.roundToPx() }
    // Null while the pack is being read, so a slow pack shows a loading line, not "no matches".
    val allIcons by produceState<List<IconRef>?>(initialValue = null, selectedPackage) {
        value = null
        val icons = packIcons(selectedPackage)
        // A pack appears with its first screen drawn, unless that takes longer than a glance.
        val firstScreen = matchingIcons(icons, filter).take(FIRST_SCREEN_CELLS)
        withTimeoutOrNull(FIRST_SCREEN_WAIT_MS) {
            coroutineScope { firstScreen.forEach { icon -> launch { loadPackIcon(icon, gridIconPx) } } }
        }
        value = icons
    }
    // What is typed never waits for icons: a match shows its own as it loads.
    val shownIcons by produceState<List<IconRef>?>(initialValue = null, allIcons, filter) {
        value = allIcons?.let { icons -> matchingIcons(icons, filter) }
    }

    PackChips(
        iconPacks = iconPacks,
        selectedPackage = selectedPackage,
        onSelect = { selectedPackage = it },
    )
    val clearButton: @Composable () -> Unit = {
        V2IconButton(glyph = V2Glyphs.Close, label = stringResource(R.string.customize_clear_filter), onClick = { filter = "" })
    }
    V2TextField(
        value = filter,
        onValueChange = { filter = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = stringResource(R.string.customize_filter_placeholder),
        spokenLabel = stringResource(R.string.customize_filter_label),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        leading = { V2Icon(V2Glyphs.Search, V2Spacing.leadingGlyph, LauncherTheme.colors.text2) },
        trailing = clearButton.takeIf { filter.isNotEmpty() },
    )

    // The sheet scrolls as a whole and pins Save and Reset, so the picker stays bounded in any height.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PickerHeight)
            .testTag(IconPickerTag)
            .clip(LauncherTheme.shapes.group)
            .background(LauncherTheme.colors.tile),
        contentAlignment = Alignment.Center,
    ) {
        val icons = shownIcons
        when {
            icons == null -> V2Message(stringResource(R.string.customize_loading_icons))
            icons.isEmpty() -> V2Message(stringResource(R.string.customize_no_matching_icons, filter.trim()))
            else -> IconGrid(
                app = app,
                icons = icons,
                shownFor = selectedPackage to filter,
                chosenIcon = chosenIcon,
                onChoose = onChoose,
                loadAppIcon = loadAppIcon,
                cachedAppIcon = cachedAppIcon,
                loadPackIcon = loadPackIcon,
                cachedPackIcon = cachedPackIcon,
            )
        }
    }
}

/** A pack can hold more than ten thousand drawables, so filtering them stays off the main thread. */
private suspend fun matchingIcons(icons: List<IconRef>, filter: String): List<IconRef> =
    withContext(Dispatchers.Default) { filterPackIcons(icons, filter) }

@OptIn(ExperimentalFoundationApi::class) // The grid's cache window.
@Composable
private fun IconGrid(
    app: InstalledApp,
    icons: List<IconRef>,
    /** What was asked for; the grid goes back to its top when that changes. */
    shownFor: Any,
    chosenIcon: IconRef?,
    onChoose: (IconRef?) -> Unit,
    loadAppIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
    cachedAppIcon: (InstalledApp, Int) -> ImageBitmap?,
    loadPackIcon: suspend (IconRef, Int) -> ImageBitmap?,
    cachedPackIcon: (IconRef, Int) -> ImageBitmap?,
) {
    // Cells a screen ahead are composed and drawn before they scroll in, so their icons
    // have that long to load.
    val gridState = rememberLazyGridState()
    LaunchedEffect(shownFor) { gridState.scrollToItem(0) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(GridCellSize),
        state = gridState,
        modifier = Modifier.fillMaxSize().selectableGroup(),
        cacheWindow = PickerCacheWindow,
    ) {
        // The app's own icon leads the grid, so going back to it is one more choice, marked like the rest.
        item(key = APP_ICON_CELL_KEY, contentType = "app-icon") {
            IconCell(
                label = stringResource(R.string.customize_use_app_icon),
                isSelected = chosenIcon == null,
                onClick = { onChoose(null) },
                iconKey = app.id,
                loadIcon = { sizePx -> loadAppIcon(app, sizePx) },
                cachedIcon = { sizePx -> cachedAppIcon(app, sizePx) },
            )
        }
        items(icons, key = { icon -> "${icon.packPackage}/${icon.drawableName}" }, contentType = { "pack-icon" }) { icon ->
            IconCell(
                label = icon.drawableName.replace('_', ' '),
                isSelected = icon == chosenIcon,
                onClick = { onChoose(icon) },
                iconKey = icon,
                loadIcon = { sizePx -> loadPackIcon(icon, sizePx) },
                cachedIcon = { sizePx -> cachedPackIcon(icon, sizePx) },
            )
        }
    }
}

@Composable
private fun PackChips(
    iconPacks: List<IconPack>,
    selectedPackage: String,
    onSelect: (String) -> Unit,
) {
    val packGroupLabel = stringResource(R.string.customize_icon_pack_label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = packGroupLabel }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        iconPacks.forEach { pack ->
            V2Chip(
                label = pack.label,
                selected = pack.packageName == selectedPackage,
                onClick = { onSelect(pack.packageName) },
            )
        }
    }
}

private const val APP_ICON_CELL_KEY = "app-icon"

/** A full grid at its tallest on a wide phone: seven columns by six rows. */
private const val FIRST_SCREEN_CELLS = 42
private const val FIRST_SCREEN_WAIT_MS = 250L

@OptIn(ExperimentalFoundationApi::class)
private val PickerCacheWindow = LazyLayoutCacheWindow(ahead = PickerHeight, behind = PickerHeight / 2)

/** One icon to pick: a ring and a check in the corner fade in on the chosen one. */
@Composable
private fun IconCell(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    iconKey: Any,
    loadIcon: suspend (sizePx: Int) -> ImageBitmap?,
    cachedIcon: (sizePx: Int) -> ImageBitmap?,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.row
    val selection = rememberV2StateFraction(isSelected)
    // Composed only while there is something of it to see, since a pack has thousands of cells.
    val hasBadge by remember(selection) { computedStateOf { selection.value > 0f } }
    Box(
        modifier = Modifier
            .v2PressScale()
            .size(GridCellSize)
            .drawBehind {
                val shown = selection.value
                if (shown <= 0f) return@drawBehind
                val ringPx = V2Spacing.paletteSelectedBorder.toPx()
                drawRoundRect(
                    color = colors.text,
                    topLeft = Offset(ringPx / 2f, ringPx / 2f),
                    size = Size(size.width - ringPx, size.height - ringPx),
                    cornerRadius = CornerRadius(shape.topStart.toPx(size, this) - ringPx / 2f),
                    alpha = shown,
                    style = Stroke(width = ringPx),
                )
            }
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = V2FocusRing(shape),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
                role = Role.RadioButton
                semanticsOnClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncIcon(key = iconKey, size = GridIconSize, load = loadIcon, cached = cachedIcon)
        if (hasBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(V2Spacing.paletteSelectedBorder)
                    .graphicsLayer {
                        val shown = selection.value
                        alpha = shown
                        val scale = V2Motion.startScale + (1f - V2Motion.startScale) * shown
                        scaleX = scale
                        scaleY = scale
                    }
                    .size(V2Spacing.iconSmall)
                    .clip(LauncherTheme.shapes.pill)
                    .background(colors.inverse),
                contentAlignment = Alignment.Center,
            ) {
                V2Icon(V2Glyphs.Check, V2Spacing.iconBadge, colors.onInverse)
            }
        }
    }
}
