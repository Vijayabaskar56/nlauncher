package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val SheetPadding = V2Spacing.pageMargin
private val SectionGap = V2Spacing.cardGap
private val PreviewIconSize = V2Spacing.touchTarget
private val FieldHeight = V2Spacing.touchTarget
private val GridCellSize = V2Spacing.resultRowHeight
private val GridIconSize = V2Spacing.leadingPlate
private val GridMaxHeight = V2Spacing.sheetGridMaxHeight
private val SelectedBorderWidth = V2Spacing.paletteSelectedBorder
private val SelectedBadgeSize = V2Spacing.iconSmall
private val SelectedBadgeGlyphSize = V2Spacing.iconBadge
private val ChipGap = V2Spacing.stackGap
private val ChipOutlineWidth = V2Spacing.hairline
private val ButtonGap = V2Spacing.stackGap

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
 * Lets the user rename [app] and pick a replacement icon from an installed pack. [app] must carry
 * the app's own label, not the overridden one, so the sheet can tell a rename from no change.
 * Save reports the normalised override through [onSave], null when nothing differs from the app;
 * Reset reports null. Either way the sheet then hides and calls [onDismiss].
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
) {
    val colors = LauncherTheme.colors
    // No half-open stop: the grid and the Save button both need the full height.
    val sheetState = rememberV2SheetState()

    val title = stringResource(R.string.customize_title)
    var name by rememberSaveable(app.id) { mutableStateOf(override?.label ?: app.label) }
    var chosenIcon by rememberSaveable(app.id, stateSaver = IconRefSaver) { mutableStateOf(override?.icon) }

    fun finish(result: AppOverride?) {
        onSave(result)
        sheetState.requestClose()
    }

    V2BottomSheet(
        onDismiss = onDismiss,
        state = sheetState,
        title = title,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetPadding),
        ) {
            Text(
                text = title,
                style = LauncherTheme.typography.cardHeader,
                color = colors.text,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(SectionGap))
            SheetSectionHeader(stringResource(R.string.customize_name_label))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val previewIcon = chosenIcon
                AsyncIcon(
                    key = previewIcon ?: app.id,
                    size = PreviewIconSize,
                    load = { sizePx ->
                        if (previewIcon != null) loadPackIcon(previewIcon, sizePx) else loadAppIcon(app, sizePx)
                    },
                    cached = { sizePx ->
                        if (previewIcon != null) cachedPackIcon(previewIcon, sizePx) else cachedAppIcon(app, sizePx)
                    },
                )
                Spacer(modifier = Modifier.width(SectionGap))
                SheetTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = app.label,
                    accessibilityLabel = stringResource(R.string.customize_name_label),
                    imeAction = ImeAction.Done,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(SectionGap))
            if (iconPacks.isEmpty()) {
                SheetSectionHeader(stringResource(R.string.customize_icon_label))
                Text(
                    text = stringResource(R.string.customize_no_icon_packs),
                    style = LauncherTheme.typography.body,
                    color = colors.textSecondary,
                )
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
        Spacer(modifier = Modifier.height(SectionGap))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SheetPadding)
                .padding(bottom = SheetPadding),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap, Alignment.End),
        ) {
            SheetButton(
                text = stringResource(R.string.customize_reset),
                isPrimary = false,
                onClick = { finish(null) },
            )
            SheetButton(
                text = stringResource(R.string.customize_save),
                isPrimary = true,
                onClick = { finish(normalizedOverride(app.label, name, chosenIcon)) },
            )
        }
    }
}


/** Material tints raised surfaces with its primary colour; the sheet keeps the theme's own fill. */
@Composable
private fun SheetSectionHeader(title: String, modifier: Modifier = Modifier) {
    V2SectionLabelRow(
        title = title,
        tone = V2SectionTone.Page,
        modifier = modifier.padding(bottom = ChipGap),
    )
}

@OptIn(ExperimentalFoundationApi::class) // The grid's cache window.
@Composable
private fun ColumnScope.IconPicker(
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
    val colors = LauncherTheme.colors
    val initialPack = iconPacks.firstOrNull { it.packageName == chosenIcon?.packPackage }
        ?: iconPacks.firstOrNull { it.packageName == preferredPack }
        ?: iconPacks.first()
    var selectedPackage by rememberSaveable { mutableStateOf(initialPack.packageName) }
    var filter by rememberSaveable { mutableStateOf("") }

    // Null while the pack is being read, so a slow pack shows a loading line, not "no matches".
    val allIcons by produceState<List<IconRef>?>(initialValue = null, selectedPackage) {
        value = null
        value = packIcons(selectedPackage)
    }
    val gridIconPx = with(LocalDensity.current) { GridIconSize.roundToPx() }
    val shownIcons by produceState<List<IconRef>?>(initialValue = null, allIcons, filter) {
        val icons = allIcons
        if (icons == null) {
            value = null
            return@produceState
        }
        // A pack can hold more than ten thousand drawables; filtering them stays off the main thread.
        val matching = withContext(Dispatchers.Default) { filterPackIcons(icons, filter) }
        // The grid appears with its first screen drawn, unless that takes longer than a glance.
        withTimeoutOrNull(FIRST_SCREEN_WAIT_MS) {
            coroutineScope {
                matching.take(FIRST_SCREEN_CELLS).forEach { icon -> launch { loadPackIcon(icon, gridIconPx) } }
            }
        }
        value = matching
    }

    SheetSectionHeader(stringResource(R.string.customize_icon_label))
    PackChips(
        iconPacks = iconPacks,
        selectedPackage = selectedPackage,
        onSelect = { selectedPackage = it },
    )
    Spacer(modifier = Modifier.height(ChipGap))
    SheetTextField(
        value = filter,
        onValueChange = { filter = it },
        placeholder = stringResource(R.string.customize_filter_placeholder),
        accessibilityLabel = stringResource(R.string.customize_filter_label),
        imeAction = ImeAction.Search,
        clearLabel = stringResource(R.string.customize_clear_filter),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(ChipGap))

    val icons = shownIcons
    // The sheet scrolls as a whole and pins Save/Reset, so the grid stays bounded in any height.
    val gridModifier = Modifier.fillMaxWidth().height(GridMaxHeight)
    when {
        icons == null -> PickerMessage(stringResource(R.string.customize_loading_icons))
        icons.isEmpty() -> PickerMessage(stringResource(R.string.customize_no_matching_icons, filter.trim()))
        else -> {
            // Cells a screen ahead are composed and drawn before they scroll in, so their icons
            // have that long to load.
            val gridState = rememberLazyGridState(cacheWindow = PickerCacheWindow)
            LaunchedEffect(selectedPackage, filter) { gridState.scrollToItem(0) }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(GridCellSize),
                state = gridState,
                modifier = gridModifier
                    .clip(LauncherTheme.shapes.panel)
                    .background(colors.background)
                    .selectableGroup(),
            ) {
                // The app's own icon leads the grid, so going back to it is one more choice, marked like the rest.
                item(key = APP_ICON_CELL_KEY) {
                    IconCell(
                        label = stringResource(R.string.customize_use_app_icon),
                        isSelected = chosenIcon == null,
                        onClick = { onChoose(null) },
                        iconKey = app.id,
                        loadIcon = { sizePx -> loadAppIcon(app, sizePx) },
                        cachedIcon = { sizePx -> cachedAppIcon(app, sizePx) },
                    )
                }
                items(icons, key = { icon -> "${icon.packPackage}/${icon.drawableName}" }) { icon ->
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
    }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.textSecondary,
        modifier = Modifier.fillMaxWidth().padding(vertical = SectionGap),
    )
}

@Composable
private fun PackChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val fill = remember { Animatable(if (isSelected) 1f else 0f) }
    LaunchedEffect(isSelected, disabled) {
        val target = if (isSelected) 1f else 0f
        if (disabled) fill.snapTo(target) else fill.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
    }
    Box(
        modifier = Modifier
            .heightIn(min = MinTouchTarget)
            .clip(LauncherTheme.shapes.chip)
            .drawBehind {
                val progress = fill.value
                val radius = CornerRadius(size.height / 2f)
                drawRoundRect(
                    color = colors.surfaceVariant,
                    cornerRadius = radius,
                    alpha = 1f - progress,
                )
                if (progress > 0f) {
                    drawRoundRect(
                        color = colors.inverse,
                        cornerRadius = radius,
                        alpha = progress,
                    )
                }
                drawRoundRect(
                    color = colors.separator,
                    topLeft = androidx.compose.ui.geometry.Offset(ChipOutlineWidth.toPx() / 2f, ChipOutlineWidth.toPx() / 2f),
                    size = Size(size.width - ChipOutlineWidth.toPx(), size.height - ChipOutlineWidth.toPx()),
                    cornerRadius = radius,
                    style = Stroke(width = ChipOutlineWidth.toPx()),
                )
            }
            .v2PressScale()
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = SectionGap),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = LauncherTheme.typography.subtitle,
            color = if (isSelected) colors.onInverse else colors.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun PackChips(
    iconPacks: List<IconPack>,
    selectedPackage: String,
    onSelect: (String) -> Unit,
) {
    val colors = LauncherTheme.colors
    val packGroupLabel = stringResource(R.string.customize_icon_pack_label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = packGroupLabel }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
    ) {
        iconPacks.forEach { pack ->
            val isSelected = pack.packageName == selectedPackage
            PackChip(
                label = pack.label,
                isSelected = isSelected,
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
private val PickerCacheWindow = LazyLayoutCacheWindow(ahead = GridMaxHeight, behind = GridMaxHeight / 2)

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
    Box(
        modifier = Modifier
            .size(GridCellSize)
            .clip(LauncherTheme.shapes.row)
            .then(
                if (isSelected) {
                    Modifier
                        .background(colors.selection)
                        .border(SelectedBorderWidth, colors.text, LauncherTheme.shapes.row)
                } else {
                    Modifier
                },
            )
            .v2PressScale()
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = selectionIndication(),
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
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SelectedBorderWidth)
                    .size(SelectedBadgeSize)
                    .clip(CircleShape)
                    .background(colors.inverse),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LauncherGlyphs.Check,
                    contentDescription = null,
                    tint = colors.onInverse,
                    modifier = Modifier.size(SelectedBadgeGlyphSize),
                )
            }
        }
    }
}

@Composable
private fun SheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accessibilityLabel: String,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    clearLabel: String? = null,
) {
    val colors = LauncherTheme.colors
    val textStyle: TextStyle = LauncherTheme.typography.body
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .height(FieldHeight)
            .semantics { hintText = accessibilityLabel },
        singleLine = true,
        textStyle = textStyle.copy(color = colors.text),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(LauncherTheme.shapes.field)
                    .background(colors.background)
                    .padding(start = SectionGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle,
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            // The field announces its label as a hint; this visible copy would be read twice.
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
                if (clearLabel != null && value.isNotEmpty()) {
                    GlyphButton(glyph = LauncherGlyphs.Clear, contentDescription = clearLabel, onClick = { onValueChange("") })
                } else {
                    Spacer(modifier = Modifier.width(SectionGap))
                }
            }
        },
    )
}

@Composable
private fun SheetButton(text: String, isPrimary: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    Box(
        modifier = Modifier
            .heightIn(min = MinTouchTarget)
            .clip(LauncherTheme.shapes.field)
            .then(
                if (isPrimary) {
                    Modifier.background(colors.inverse)
                } else {
                    Modifier.border(ChipOutlineWidth, colors.separator, LauncherTheme.shapes.field)
                },
            )
            .v2PressScale()
            .clickable(
                interactionSource = null,
                // The selection fill would hide the inverse fill, so the primary button darkens instead.
                indication = if (isPrimary) FillIndication(colors.separator) else selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = SheetPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = LauncherTheme.typography.title,
            color = if (isPrimary) colors.onInverse else colors.text,
            maxLines = 1,
        )
    }
}
