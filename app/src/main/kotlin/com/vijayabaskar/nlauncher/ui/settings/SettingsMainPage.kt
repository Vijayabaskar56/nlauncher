package com.vijayabaskar.nlauncher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.backup.BackupUi
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.icons.asComposeShape
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.LayoutDensity
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.resetAppearance
import com.vijayabaskar.nlauncher.settings.selectPalette
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import kotlin.math.roundToInt

private const val PERCENT = 100
private const val TEXT_SCALE_STEP = 0.05f
private val ShapeSampleSize = 40.dp
private val ShapeOptionPadding = 4.dp

/** Narrower than the padding above and below, so "Rounded" fits under its sample on a 411dp screen. */
private val ShapeOptionSidePadding = 1.dp
private val ShapeOptionSpacing = 6.dp
private val SelectedShapeBorderWidth = 2.dp

private enum class PendingReset { Appearance, Icons }

/** Stores fractions to whole percent, so a slider never writes a long tail of float noise. */
private fun Float.toWholePercent(): Float = (this * PERCENT).roundToInt() / PERCENT.toFloat()

/** The top level of settings. Stateless about settings: every change goes out through a transform. */
@Composable
internal fun SettingsMainPage(
    settings: LauncherSettings,
    iconPacks: List<IconPack>,
    onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit,
    onIconsChange: (transform: (IconSettings) -> IconSettings) -> Unit,
    onHomeChange: HomeChange,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onDuplicatePalette: (isDark: Boolean, source: PaletteChoice) -> Unit,
    onOpenPalette: (paletteId: String) -> Unit,
    onImportPalette: () -> Unit,
    modifier: Modifier = Modifier,
    hiddenAppCount: Int = 0,
    onOpenHiddenApps: () -> Unit = {},
    initialSection: LauncherSettingsSection? = null,
    backup: BackupUi = BackupUi(),
    onAppListOrderChange: (AppListOrder) -> Unit = {},
    onLearnFromUsageChange: (Boolean) -> Unit = {},
    onClearUsageHistory: () -> Unit = {},
) {
    var pendingReset by rememberSaveable { mutableStateOf<PendingReset?>(null) }
    val scrollState = rememberScrollState()
    val sectionScroll = rememberSectionScroll(initialSection)
    LaunchedEffect(sectionScroll.top) {
        val top = sectionScroll.top ?: return@LaunchedEffect
        scrollState.scrollTo(top)
        sectionScroll.pending = null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing),
    ) {
        SectionAnchor(LauncherSettingsSection.Appearance, sectionScroll) { AppearanceSection(theme = settings.theme, onThemeChange = onThemeChange, onDuplicatePalette = onDuplicatePalette, onOpenPalette = onOpenPalette) }
        CustomPalettesSection(
            palettes = settings.theme.customPalettes,
            onOpenPalette = onOpenPalette,
            onImportPalette = onImportPalette,
        )
        SectionAnchor(LauncherSettingsSection.Panel, sectionScroll) { PanelSection(theme = settings.theme, onThemeChange = onThemeChange) }
        SectionAnchor(LauncherSettingsSection.Text, sectionScroll) { TextSection(theme = settings.theme, onThemeChange = onThemeChange) }
        SectionAnchor(LauncherSettingsSection.Icons, sectionScroll) { IconsSection(icons = settings.icons, iconPacks = iconPacks, onIconsChange = onIconsChange) }
        SectionAnchor(LauncherSettingsSection.Apps, sectionScroll) { AppsSection(hiddenAppCount = hiddenAppCount, onOpenHiddenApps = onOpenHiddenApps) }
        SectionAnchor(LauncherSettingsSection.Home, sectionScroll) { HomeSection(home = settings.home, onHomeChange = onHomeChange) }
        SectionAnchor(LauncherSettingsSection.Widgets, sectionScroll) { WidgetsSection(home = settings.home, onHomeChange = onHomeChange) }
        SectionAnchor(LauncherSettingsSection.Notifications, sectionScroll) { NotificationsSection(home = settings.home, onHomeChange = onHomeChange) }
        SectionAnchor(LauncherSettingsSection.Gestures, sectionScroll) { GesturesSection(home = settings.home, onHomeChange = onHomeChange) }
        SectionAnchor(LauncherSettingsSection.Search, sectionScroll) {
            SearchSection(
                searchEngine = settings.searchEngine,
                appListOrder = settings.appListOrder,
                learnFromUsage = settings.learnFromUsage,
                onSearchEngineChange = onSearchEngineChange,
                onAppListOrderChange = onAppListOrderChange,
                onLearnFromUsageChange = onLearnFromUsageChange,
                onClearUsageHistory = onClearUsageHistory,
            )
        }
        SectionAnchor(LauncherSettingsSection.Backup, sectionScroll) { BackupSection(backup = backup) }
        SettingsSection(title = stringResource(R.string.settings_section_reset)) {
            NavigationRow(
                label = stringResource(R.string.settings_reset_appearance),
                onClick = { pendingReset = PendingReset.Appearance },
                showChevron = false,
                labelColor = LauncherTheme.colors.red,
            )
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_reset_icons),
                onClick = { pendingReset = PendingReset.Icons },
                showChevron = false,
                labelColor = LauncherTheme.colors.red,
            )
        }
        Spacer(modifier = Modifier.height(SectionSpacing))
    }

    when (pendingReset) {
        PendingReset.Appearance -> ConfirmDialog(
            title = stringResource(R.string.settings_reset_appearance_title),
            message = stringResource(R.string.settings_reset_appearance_message),
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            destructive = true,
            onConfirm = {
                pendingReset = null
                onThemeChange { theme -> theme.resetAppearance() }
            },
            onDismiss = { pendingReset = null },
        )
        PendingReset.Icons -> ConfirmDialog(
            title = stringResource(R.string.settings_reset_icons_title),
            message = stringResource(R.string.settings_reset_icons_message),
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            destructive = true,
            onConfirm = {
                pendingReset = null
                onIconsChange { IconSettings() }
            },
            onDismiss = { pendingReset = null },
        )
        null -> Unit
    }
}

@Composable
private fun AppearanceSection(
    theme: ThemeSettings,
    onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit,
    onDuplicatePalette: (isDark: Boolean, source: PaletteChoice) -> Unit,
    onOpenPalette: (paletteId: String) -> Unit,
) {
    SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
        ChoiceRow(
            label = stringResource(R.string.settings_mode),
            options = ThemeMode.entries,
            selected = theme.mode,
            optionLabel = { mode -> themeModeLabel(mode) },
            onSelect = { mode -> onThemeChange { current -> current.copy(mode = mode) } },
        )
        SettingsDivider()
        listOf(true, false).forEachIndexed { index, isDark ->
            if (index > 0) SettingsDivider()
            PalettePickerRow(
                label = stringResource(if (isDark) R.string.settings_palette_dark else R.string.settings_palette_light),
                choices = paletteChoices(theme = theme, isDark = isDark),
                selectedId = if (isDark) theme.darkPaletteId else theme.lightPaletteId,
                onSelect = { paletteId -> onThemeChange { current -> current.selectPalette(isDark, paletteId) } },
                onDuplicate = { source -> onDuplicatePalette(isDark, source) },
                onEdit = onOpenPalette,
            )
        }
    }
}

@Composable
private fun CustomPalettesSection(
    palettes: List<CustomPalette>,
    onOpenPalette: (paletteId: String) -> Unit,
    onImportPalette: () -> Unit,
) {
    SettingsSection(title = stringResource(R.string.settings_section_custom_palettes)) {
        if (palettes.isEmpty()) {
            Box(modifier = Modifier.padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
                Text(
                    text = stringResource(R.string.settings_custom_palettes_empty),
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.textSecondary,
                )
            }
        }
        palettes.forEach { palette ->
            NavigationRow(
                label = palette.name,
                description = stringResource(
                    if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
                ),
                onClick = { onOpenPalette(palette.id) },
                leading = { SwatchDots(colors = listOf(palette.colors.background, palette.colors.text, palette.colors.accent)) },
            )
            SettingsDivider()
        }
        NavigationRow(
            label = stringResource(R.string.settings_import_palette),
            description = stringResource(R.string.settings_import_palette_description),
            onClick = onImportPalette,
            showChevron = false,
        )
    }
}

@Composable
private fun PanelSection(theme: ThemeSettings, onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit) {
    val resources = LocalResources.current
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    SettingsSection(title = stringResource(R.string.settings_section_panel)) {
        SliderRow(
            label = stringResource(R.string.settings_background_opacity),
            description = stringResource(R.string.settings_background_opacity_description),
            value = theme.backgroundOpacity,
            valueRange = 0f..1f,
            steps = 0,
            valueText = { value -> resources.getString(R.string.settings_value_percent, (value * PERCENT).roundToInt()) },
            spokenValue = { value -> resources.getString(R.string.settings_value_percent_spoken, (value * PERCENT).roundToInt()) },
            onValueChangeFinished = { value ->
                onThemeChange { current -> current.copy(backgroundOpacity = value.toWholePercent()) }
            },
        )
        SettingsDivider()
        SliderRow(
            label = stringResource(R.string.settings_wallpaper_blur),
            description = if (blurSupported) null else stringResource(R.string.settings_wallpaper_blur_unsupported),
            enabled = blurSupported,
            value = theme.wallpaperBlurDp.toFloat(),
            valueRange = 0f..ThemeSettings.MAX_WALLPAPER_BLUR_DP.toFloat(),
            steps = ThemeSettings.MAX_WALLPAPER_BLUR_DP - 1,
            valueText = { value -> dpText(resources, value.roundToInt(), spoken = false) },
            spokenValue = { value -> dpText(resources, value.roundToInt(), spoken = true) },
            onValueChangeFinished = { value -> onThemeChange { current -> current.copy(wallpaperBlurDp = value.roundToInt()) } },
        )
        SettingsDivider()
        SliderRow(
            label = stringResource(R.string.settings_corner_radius),
            value = theme.cornerRadiusDp.toFloat(),
            valueRange = 0f..ThemeSettings.MAX_CORNER_RADIUS_DP.toFloat(),
            steps = ThemeSettings.MAX_CORNER_RADIUS_DP - 1,
            valueText = { value -> resources.getString(R.string.settings_value_dp, value.roundToInt()) },
            spokenValue = { value -> resources.getString(R.string.settings_value_dp_spoken, value.roundToInt()) },
            onValueChangeFinished = { value -> onThemeChange { current -> current.copy(cornerRadiusDp = value.roundToInt()) } },
        )
    }
}

private fun dpText(resources: android.content.res.Resources, value: Int, spoken: Boolean): String = when {
    value == 0 -> resources.getString(R.string.settings_value_off)
    spoken -> resources.getString(R.string.settings_value_dp_spoken, value)
    else -> resources.getString(R.string.settings_value_dp, value)
}

@Composable
private fun TextSection(theme: ThemeSettings, onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit) {
    val resources = LocalResources.current
    val textScaleRange = ThemeSettings.MIN_TEXT_SCALE..ThemeSettings.MAX_TEXT_SCALE
    val textScaleSteps = ((textScaleRange.endInclusive - textScaleRange.start) / TEXT_SCALE_STEP).roundToInt() - 1

    SettingsSection(title = stringResource(R.string.settings_section_text)) {
        ChoiceRow(
            label = stringResource(R.string.settings_density),
            options = LayoutDensity.entries,
            selected = theme.density,
            optionLabel = { density -> densityLabel(density) },
            onSelect = { density -> onThemeChange { current -> current.copy(density = density) } },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_font),
            options = FontChoice.entries,
            selected = theme.font,
            optionLabel = { font -> fontLabel(font) },
            onSelect = { font -> onThemeChange { current -> current.copy(font = font) } },
        )
        SettingsDivider()
        SliderRow(
            label = stringResource(R.string.settings_text_scale),
            value = theme.textScale,
            valueRange = textScaleRange,
            steps = textScaleSteps,
            valueText = { value -> resources.getString(R.string.settings_value_percent, (value * PERCENT).roundToInt()) },
            spokenValue = { value -> resources.getString(R.string.settings_value_percent_spoken, (value * PERCENT).roundToInt()) },
            onValueChangeFinished = { value -> onThemeChange { current -> current.copy(textScale = value.toWholePercent()) } },
        )
    }
}

@Composable
private fun IconsSection(
    icons: IconSettings,
    iconPacks: List<IconPack>,
    onIconsChange: (transform: (IconSettings) -> IconSettings) -> Unit,
) {
    val selectedPack = icons.iconPackPackage
    val selectedPackMissing = selectedPack != null && iconPacks.none { pack -> pack.packageName == selectedPack }

    SettingsSection(title = stringResource(R.string.settings_section_icons)) {
        RowLabel(
            label = stringResource(R.string.settings_icon_pack),
            description = if (iconPacks.isEmpty()) stringResource(R.string.settings_icon_pack_empty) else null,
            modifier = Modifier.padding(
                start = LauncherTheme.metrics.rowHorizontalPadding,
                end = LauncherTheme.metrics.rowHorizontalPadding,
                top = RowVerticalPadding,
            ),
        )
        RadioGroup {
            RadioRow(
                label = stringResource(R.string.settings_icon_pack_none),
                description = stringResource(R.string.settings_icon_pack_none_description),
                selected = selectedPack == null,
                onClick = { onIconsChange { current -> current.copy(iconPackPackage = null) } },
            )
            iconPacks.forEach { pack ->
                SettingsDivider()
                RadioRow(
                    label = pack.label,
                    selected = pack.packageName == selectedPack,
                    onClick = { onIconsChange { current -> current.copy(iconPackPackage = pack.packageName) } },
                )
            }
            // A pack uninstalled since it was chosen stays visible, so the user can see why icons look plain.
            if (selectedPackMissing) {
                SettingsDivider()
                RadioRow(
                    label = selectedPack,
                    description = stringResource(R.string.settings_icon_pack_missing),
                    selected = true,
                    onClick = {},
                )
            }
        }
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_themed_icons),
            description = stringResource(R.string.settings_themed_icons_description),
            checked = icons.themedIcons,
            onCheckedChange = { checked -> onIconsChange { current -> current.copy(themedIcons = checked) } },
        )
        SettingsDivider()
        IconShapePicker(
            selected = icons.shape,
            onSelect = { shape -> onIconsChange { current -> current.copy(shape = shape) } },
        )
    }
}

@Composable
private fun AppsSection(hiddenAppCount: Int, onOpenHiddenApps: () -> Unit) {
    SettingsSection(title = stringResource(R.string.hidden_apps_section)) {
        NavigationRow(
            label = stringResource(R.string.hidden_apps_title),
            description = if (hiddenAppCount == 0) {
                stringResource(R.string.hidden_apps_none)
            } else {
                pluralStringResource(R.plurals.hidden_apps_count, hiddenAppCount, hiddenAppCount)
            },
            onClick = onOpenHiddenApps,
        )
    }
}

@Composable
private fun IconShapePicker(selected: IconShape, onSelect: (IconShape) -> Unit) {
    val metrics = LauncherTheme.metrics
    val label = stringResource(R.string.settings_icon_shape)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
        RowLabel(label = label, description = null)
        Spacer(modifier = Modifier.height(ShapeOptionSpacing))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = label },
            horizontalArrangement = Arrangement.spacedBy(ShapeOptionSpacing),
        ) {
            IconShape.entries.forEach { shape ->
                IconShapeOption(
                    shape = shape,
                    selected = shape == selected,
                    onClick = { onSelect(shape) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun IconShapeOption(shape: IconShape, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val optionShape = LauncherTheme.shapes.row
    val selectionBorder = if (selected) {
        Modifier.border(SelectedShapeBorderWidth, colors.inverse, optionShape)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .clip(optionShape)
            .then(selectionBorder)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = ShapeOptionSidePadding, vertical = ShapeOptionPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ShapeOptionSpacing),
    ) {
        val outline = shape.asComposeShape()
        val sampleModifier = Modifier.size(ShapeSampleSize)
        if (outline == null) {
            // System follows the device's mask, which has no outline of its own to draw.
            Box(
                modifier = sampleModifier
                    .clip(LauncherTheme.shapes.chip)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.settings_icon_shape_system_sample),
                    style = LauncherTheme.typography.accessory,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        } else {
            Box(modifier = sampleModifier.clip(outline).background(colors.inverse))
        }
        Text(
            text = iconShapeLabel(shape),
            style = LauncherTheme.typography.accessory,
            color = if (selected) colors.text else colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.System -> R.string.settings_mode_system
        ThemeMode.Light -> R.string.settings_mode_light
        ThemeMode.Dark -> R.string.settings_mode_dark
    },
)

@Composable
private fun densityLabel(density: LayoutDensity): String = stringResource(
    when (density) {
        LayoutDensity.Compact -> R.string.settings_density_compact
        LayoutDensity.Comfortable -> R.string.settings_density_comfortable
        LayoutDensity.Spacious -> R.string.settings_density_spacious
    },
)

@Composable
private fun fontLabel(font: FontChoice): String = stringResource(
    when (font) {
        FontChoice.System -> R.string.settings_font_system
        FontChoice.Monospace -> R.string.settings_font_monospace
        FontChoice.Serif -> R.string.settings_font_serif
    },
)

@Composable
private fun iconShapeLabel(shape: IconShape): String = stringResource(
    when (shape) {
        IconShape.System -> R.string.settings_icon_shape_system
        IconShape.Circle -> R.string.settings_icon_shape_circle
        IconShape.Squircle -> R.string.settings_icon_shape_squircle
        IconShape.RoundedSquare -> R.string.settings_icon_shape_rounded_square
        IconShape.Square -> R.string.settings_icon_shape_square
    },
)

/**
 * The section search asked the page to open at. [pending] survives rotation as null once shown, so the
 * page scrolls there once and never pulls the user back after they scroll away.
 */
private class SectionScroll(pendingState: MutableState<LauncherSettingsSection?>) {
    var pending by pendingState

    /** Where [pending] sits in the scrolled column, once it has been placed. */
    var top by mutableStateOf<Int?>(null)
}

@Composable
private fun rememberSectionScroll(initialSection: LauncherSettingsSection?): SectionScroll {
    val pendingState = rememberSaveable { mutableStateOf(initialSection) }
    return remember(pendingState) { SectionScroll(pendingState) }
}

/** Reports where [section] is placed while it is the one to scroll to. Lays out exactly as [content] alone. */
@Composable
private fun SectionAnchor(section: LauncherSettingsSection, scroll: SectionScroll, content: @Composable () -> Unit) {
    val anchor = if (scroll.pending == section) {
        Modifier.onPlaced { coordinates -> scroll.top = coordinates.positionInParent().y.roundToInt() }
    } else {
        Modifier
    }
    Box(modifier = anchor) { content() }
}
