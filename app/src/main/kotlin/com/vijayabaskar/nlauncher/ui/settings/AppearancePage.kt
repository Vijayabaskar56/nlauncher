package com.vijayabaskar.nlauncher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.LayoutDensity
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2FontTile
import com.vijayabaskar.nlauncher.ui.components.V2FontTilesRow
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val PERCENT = 100

/** Text size and legacy icon padding move in steps of this many percent. */
private const val PERCENT_STEP = 5

/** The number shown for corners is the visible group corner: 24 dp at the default 16 dp base radius. */
private const val GROUP_CORNER_RATIO = 1.5f

/** The stops between the ends of a whole-number range that moves by [step]. */
private fun stopsBetween(range: Int, step: Int = 1): Int = range / step - 1

private fun Float.toPercent(): Int = (this * PERCENT).roundToInt()

/** The Appearance page: a live preview that stays in sight, theme, monochrome icons, shape, text, palettes, panel and icons. */
@Composable
internal fun SettingsAppearancePage(
    settings: LauncherSettings,
    iconPacks: List<IconPack>,
    onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit,
    onIconsChange: (transform: (IconSettings) -> IconSettings) -> Unit,
    onDuplicatePalette: (isDark: Boolean, source: PaletteChoice) -> Unit,
    onOpenPalette: (paletteId: String) -> Unit,
    onImportPalette: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialAnchor: LauncherSettingsSection? = null,
    preview: HomePreviewSource = HomePreviewSource.None,
) {
    val theme = settings.theme
    // The theme as the sliders have it under the finger, which the preview follows before it is saved.
    val shownTheme = remember(theme) { mutableStateOf(theme) }
    val icons = settings.icons
    val resources = LocalResources.current
    val scrollState = rememberScrollState()
    val pin = remember(scrollState) { SettingsPin(scrollState) }
    var chooseShape by rememberSaveable { mutableStateOf(false) }
    var chooseIconPack by rememberSaveable { mutableStateOf(false) }
    var targetY by remember { mutableStateOf<Int?>(null) }
    var didScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(targetY) {
        val target = targetY
        if (initialAnchor != null && !didScroll && target != null) {
            scrollState.scrollTo(target - pin.coveredHeight)
            didScroll = true
        }
    }

    fun percentText(percent: Float) = resources.getString(R.string.settings_value_percent, percent.roundToInt())
    fun percentSpoken(percent: Float) = resources.getString(R.string.settings_value_percent_spoken, percent.roundToInt())
    fun dpText(dp: Float) = resources.getString(R.string.settings_value_dp, dp.roundToInt())
    fun dpSpoken(dp: Float) = resources.getString(R.string.settings_value_dp_spoken, dp.roundToInt())
    fun offOr(value: Float, text: (Float) -> String) =
        if (value.roundToInt() == 0) resources.getString(R.string.settings_value_off) else text(value)

    /** Marks the section a settings search opened this page at. */
    fun Modifier.anchor(section: LauncherSettingsSection) = onPlaced { coordinates ->
        if (initialAnchor == section) targetY = coordinates.positionInParent().y.roundToInt()
    }

    SettingsScrollPage(
        title = stringResource(R.string.settings_section_appearance),
        onBack = onBack,
        modifier = modifier,
        scrollState = scrollState,
        pin = pin,
    ) {
        SettingsAppearancePreview(
            home = settings.home,
            theme = { shownTheme.value },
            source = preview,
            modifier = Modifier.pinned(pin),
        )
        val themeTitle = stringResource(R.string.settings_page_theme)
        val themeHold = rememberRowHold(themeTitle, RowAbout.Theme, textStart = 0.dp)
        SettingsSectionLabel(title = themeTitle, modifier = Modifier.rowActions(themeHold))
        val modes = listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.System)
        V2SegmentedControl(
            options = modes.map { mode -> themeModeLabel(mode) },
            selectedIndex = modes.indexOf(theme.mode).coerceAtLeast(0),
            onSelect = { index -> onThemeChange { current -> current.copy(mode = modes[index]) } },
            modifier = Modifier.fillMaxWidth().heldOverControls(themeHold),
        )
        SettingsCardGap()
        SettingsCard {
            SwitchRow(
                label = stringResource(R.string.settings_themed_icons_v2),
                about = RowAbout.MonochromeIcons,
                description = stringResource(R.string.settings_themed_icons_description_v2),
                checked = icons.themedIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(themedIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.ThemedIcons) },
            )
            SettingsDivider()
            // Made icons only stand in for missing monochrome ones, so the row waits for that switch.
            SwitchRow(
                label = stringResource(R.string.settings_force_themed_icons),
                about = RowAbout.ForceMonochromeIcons,
                description = stringResource(
                    if (icons.themedIcons) R.string.settings_force_themed_icons_description else R.string.settings_force_themed_icons_needs_monochrome,
                ),
                checked = icons.forceThemedIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(forceThemedIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.ForceThemedIcons) },
                waiting = !icons.themedIcons,
            )
        }

        SettingsSectionLabel(title = stringResource(R.string.settings_page_shape))
        SettingsCard {
            // A square-root scale: it keeps the whole 0..max range, and the default lights 10 of 13 dots.
            fun shownCorner(root: Float) = (root * root).roundToInt() * GROUP_CORNER_RATIO
            fun savedCorner(root: Float) = (root * root).roundToInt().coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP)
            SliderRow(
                label = stringResource(R.string.settings_corner_radius),
                about = RowAbout.CornerRadius,
                value = sqrt(theme.cornerRadiusDp.toFloat()),
                valueRange = 0f..sqrt(ThemeSettings.MAX_CORNER_RADIUS_DP.toFloat()),
                steps = 0,
                valueText = { root -> dpText(shownCorner(root)) },
                spokenValue = { root -> dpSpoken(shownCorner(root)) },
                onValueChange = { root -> shownTheme.value = theme.copy(cornerRadiusDp = savedCorner(root)) },
                onValueChangeFinished = { root ->
                    onThemeChange { current -> current.copy(cornerRadiusDp = savedCorner(root)) }
                },
                leading = { SettingsRowIcon(SettingRow.CornerRadius) },
            )
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_icon_shape),
                about = RowAbout.IconShape,
                description = iconShapeLabel(icons.shape),
                onClick = { chooseShape = true },
                showChevron = false,
                leading = { SettingsRowIcon(SettingRow.IconShape) },
            )
        }

        val fontHold = rememberRowHold(stringResource(R.string.settings_font), RowAbout.Font, textStart = 0.dp)
        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_text),
            modifier = Modifier.anchor(LauncherSettingsSection.Text).rowActions(fontHold),
        )
        V2FontTilesRow(
            tiles = FontChoice.entries.map { font ->
                { tileModifier ->
                    V2FontTile(
                        name = fontLabel(font),
                        sample = stringResource(R.string.settings_font_sample),
                        fontFamily = fontSampleFamily(font),
                        selected = theme.font == font,
                        onClick = { onThemeChange { current -> current.copy(font = font) } },
                        modifier = tileModifier,
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().heldOverControls(fontHold),
        )
        SettingsCardGap()
        SettingsCard(link = "launcher-text") {
            val minPercent = ThemeSettings.MIN_TEXT_SCALE.toPercent()
            val maxPercent = ThemeSettings.MAX_TEXT_SCALE.toPercent()
            SliderRow(
                label = stringResource(R.string.settings_text_scale),
                about = RowAbout.TextSize,
                value = theme.textScale.toPercent().toFloat(),
                valueRange = minPercent.toFloat()..maxPercent.toFloat(),
                steps = stopsBetween(maxPercent - minPercent, PERCENT_STEP),
                valueText = ::percentText,
                spokenValue = ::percentSpoken,
                onValueChange = { percent -> shownTheme.value = theme.copy(textScale = percent.roundToInt() / PERCENT.toFloat()) },
                onValueChangeFinished = { percent ->
                    onThemeChange { current -> current.copy(textScale = percent.roundToInt() / PERCENT.toFloat()) }
                },
                leading = { SettingsRowIcon(SettingRow.TextSize) },
            )
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_density),
                about = RowAbout.Density,
                options = LayoutDensity.entries,
                selected = theme.density,
                optionLabel = { density -> densityLabel(density) },
                onSelect = { density -> onThemeChange { current -> current.copy(density = density) } },
                leading = { SettingsRowIcon(SettingRow.Density) },
            )
        }

        SettingsSectionLabel(title = stringResource(R.string.settings_palettes_section))
        SettingsCard {
            val paletteOrder = if (LauncherTheme.colors.isDark) listOf(true, false) else listOf(false, true)
            paletteOrder.forEachIndexed { index, isDark ->
                if (index > 0) SettingsDivider()
                PalettePickerRow(
                    label = stringResource(if (isDark) R.string.settings_palette_dark else R.string.settings_palette_light),
                    about = if (isDark) RowAbout.PaletteDark else RowAbout.PaletteLight,
                    choices = paletteChoices(theme = theme, isDark = isDark),
                    selectedId = if (isDark) theme.darkPaletteId else theme.lightPaletteId,
                    onSelect = { paletteId ->
                        onThemeChange { current ->
                            if (isDark) current.copy(darkPaletteId = paletteId) else current.copy(lightPaletteId = paletteId)
                        }
                    },
                    onDuplicate = { source -> onDuplicatePalette(isDark, source) },
                    onEdit = onOpenPalette,
                    glyph = if (isDark) SettingRow.PaletteDark else SettingRow.PaletteLight,
                )
            }
        }

        SettingsSectionLabel(title = stringResource(R.string.settings_section_custom_palettes))
        SettingsCard {
            if (theme.customPalettes.isEmpty()) {
                SettingsNote(stringResource(R.string.settings_custom_palettes_empty))
                SettingsDivider()
            } else {
                theme.customPalettes.forEach { palette ->
                    SettingsRow(
                        title = palette.name,
                        about = RowAbout.CustomPalette,
                        subtitle = stringResource(
                            if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
                        ),
                        leading = {
                            // Three of these and their gaps fill the icon slot exactly.
                            SwatchDots(
                                colors = listOf(palette.colors.background, palette.colors.text, palette.colors.accent),
                                dotSize = V2Spacing.radioDotInner,
                                gap = (V2Spacing.pageGlyph - V2Spacing.radioDotInner * 3) / 2,
                            )
                        },
                        onClick = { onOpenPalette(palette.id) },
                    )
                    SettingsDivider()
                }
            }
            NavigationRow(
                label = stringResource(R.string.settings_import_palette),
                about = RowAbout.ImportPalette,
                description = stringResource(R.string.settings_import_palette_description),
                onClick = onImportPalette,
                showChevron = false,
                leading = { SettingsRowIcon(SettingRow.ImportPalette) },
            )
        }

        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_panel),
            modifier = Modifier.anchor(LauncherSettingsSection.Panel),
        )
        SettingsCard(link = "launcher-panel") {
            SliderRow(
                label = stringResource(R.string.settings_background_opacity),
                about = RowAbout.BackgroundOpacity,
                description = stringResource(R.string.settings_background_opacity_description),
                value = theme.backgroundOpacity.toPercent().toFloat(),
                valueRange = 0f..PERCENT.toFloat(),
                steps = stopsBetween(PERCENT),
                valueText = ::percentText,
                spokenValue = ::percentSpoken,
                onValueChangeFinished = { percent ->
                    onThemeChange { current -> current.copy(backgroundOpacity = percent.roundToInt() / PERCENT.toFloat()) }
                },
                leading = { SettingsRowIcon(SettingRow.BackgroundOpacity) },
            )
            SettingsDivider()
            val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            SliderRow(
                label = stringResource(R.string.settings_wallpaper_blur),
                about = RowAbout.WallpaperBlur,
                description = if (blurSupported) null else stringResource(R.string.settings_wallpaper_blur_unsupported),
                value = theme.wallpaperBlurDp.toFloat(),
                valueRange = 0f..ThemeSettings.MAX_WALLPAPER_BLUR_DP.toFloat(),
                steps = stopsBetween(ThemeSettings.MAX_WALLPAPER_BLUR_DP),
                valueText = { dp -> offOr(dp, ::dpText) },
                spokenValue = { dp -> offOr(dp, ::dpSpoken) },
                onValueChangeFinished = { dp ->
                    onThemeChange { current -> current.copy(wallpaperBlurDp = dp.roundToInt()) }
                },
                enabled = blurSupported,
                leading = { SettingsRowIcon(SettingRow.WallpaperBlur) },
            )
            SettingsDivider()
            SliderRow(
                label = stringResource(R.string.settings_wallpaper_dim),
                about = RowAbout.WallpaperDim,
                description = stringResource(R.string.settings_wallpaper_dim_description),
                value = theme.wallpaperDimPercent.toFloat(),
                valueRange = 0f..ThemeSettings.MAX_WALLPAPER_DIM_PERCENT.toFloat(),
                steps = stopsBetween(ThemeSettings.MAX_WALLPAPER_DIM_PERCENT),
                valueText = { percent -> offOr(percent, ::percentText) },
                spokenValue = { percent -> offOr(percent, ::percentSpoken) },
                onValueChange = { percent -> shownTheme.value = theme.copy(wallpaperDimPercent = percent.roundToInt()) },
                onValueChangeFinished = { percent ->
                    onThemeChange { current -> current.copy(wallpaperDimPercent = percent.roundToInt()) }
                },
                leading = { SettingsRowIcon(SettingRow.WallpaperDim) },
            )
        }

        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_icons),
            modifier = Modifier.anchor(LauncherSettingsSection.Icons),
        )
        SettingsCard(link = "launcher-icons") {
            // With no pack to pick, only a pack that has since been removed is worth opening the list for.
            val canChoosePack = iconPacks.isNotEmpty() || icons.iconPackPackage != null
            NavigationRow(
                label = stringResource(R.string.settings_icon_pack),
                about = RowAbout.IconPack,
                description = if (canChoosePack) {
                    iconPackLabel(icons.iconPackPackage, iconPacks)
                } else {
                    stringResource(R.string.settings_icon_pack_empty)
                },
                onClick = { chooseIconPack = true },
                showChevron = false,
                enabled = canChoosePack,
                leading = { SettingsRowIcon(SettingRow.IconPack) },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_live_icons),
                about = RowAbout.LiveIcons,
                description = stringResource(R.string.settings_live_icons_description),
                checked = icons.liveIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(liveIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.LiveIcons) },
            )
            SettingsDivider()
            SliderRow(
                label = stringResource(R.string.settings_legacy_icon_inset),
                about = RowAbout.LegacyIconInset,
                description = stringResource(R.string.settings_legacy_icon_inset_description),
                value = icons.legacyIconInset.toFloat(),
                valueRange = 0f..IconSettings.MAX_LEGACY_ICON_INSET.toFloat(),
                steps = stopsBetween(IconSettings.MAX_LEGACY_ICON_INSET, PERCENT_STEP),
                valueText = ::percentText,
                spokenValue = ::percentSpoken,
                onValueChangeFinished = { percent ->
                    onIconsChange { current -> current.copy(legacyIconInset = percent.roundToInt()) }
                },
                leading = { SettingsRowIcon(SettingRow.LegacyIconInset) },
            )
        }
    }

    if (chooseShape) {
        SettingsPickerSheet(
            title = stringResource(R.string.settings_icon_shape),
            choices = IconShape.entries.map { shape ->
                SettingsChoice(
                    title = iconShapeLabel(shape),
                    selected = shape == icons.shape,
                    onPick = { onIconsChange { current -> current.copy(shape = shape) } },
                )
            },
            onDismiss = { chooseShape = false },
        )
    }
    if (chooseIconPack) {
        IconPackSheet(
            selectedPackage = icons.iconPackPackage,
            iconPacks = iconPacks,
            onPick = { packageName -> onIconsChange { current -> current.copy(iconPackPackage = packageName) } },
            onDismiss = { chooseIconPack = false },
        )
    }
}

/** What the icon pack row says is in use. A pack that was uninstalled has no name left to show. */
@Composable
private fun iconPackLabel(selectedPackage: String?, iconPacks: List<IconPack>): String =
    if (selectedPackage == null) {
        stringResource(R.string.settings_icon_pack_none)
    } else {
        iconPacks.firstOrNull { pack -> pack.packageName == selectedPackage }?.label
            ?: stringResource(R.string.settings_icon_pack_missing)
    }

@Composable
private fun IconPackSheet(
    selectedPackage: String?,
    iconPacks: List<IconPack>,
    onPick: (packageName: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val none = SettingsChoice(
        title = stringResource(R.string.settings_icon_pack_none),
        subtitle = stringResource(R.string.settings_icon_pack_none_description),
        selected = selectedPackage == null,
        onPick = { onPick(null) },
    )
    val installed = iconPacks.map { pack ->
        SettingsChoice(title = pack.label, selected = pack.packageName == selectedPackage, onPick = { onPick(pack.packageName) })
    }
    val missing = if (selectedPackage == null || iconPacks.any { pack -> pack.packageName == selectedPackage }) {
        null
    } else {
        SettingsChoice(
            title = selectedPackage,
            subtitle = stringResource(R.string.settings_icon_pack_missing),
            selected = true,
            onPick = {},
        )
    }
    SettingsPickerSheet(
        title = stringResource(R.string.settings_icon_pack),
        choices = listOfNotNull(none, missing) + installed,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.System -> R.string.settings_mode_system
        ThemeMode.Light -> R.string.settings_mode_light
        ThemeMode.Dark -> R.string.settings_mode_dark
    },
)

@Composable
internal fun densityLabel(density: LayoutDensity): String = stringResource(
    when (density) {
        LayoutDensity.Compact -> R.string.settings_density_compact
        LayoutDensity.Comfortable -> R.string.settings_density_comfortable
        LayoutDensity.Spacious -> R.string.settings_density_spacious
    },
)

@Composable
internal fun fontLabel(font: FontChoice): String = stringResource(
    when (font) {
        FontChoice.System -> R.string.settings_font_system
        FontChoice.Monospace -> R.string.settings_font_monospace
        FontChoice.Serif -> R.string.settings_font_serif
    },
)

private fun fontSampleFamily(font: FontChoice): FontFamily = when (font) {
    FontChoice.System -> LauncherFonts.ui
    FontChoice.Monospace -> LauncherFonts.mono
    FontChoice.Serif -> FontFamily.Serif
}

@Composable
internal fun iconShapeLabel(shape: IconShape): String = stringResource(
    when (shape) {
        IconShape.System -> R.string.settings_icon_shape_system
        IconShape.Circle -> R.string.settings_icon_shape_circle
        IconShape.Squircle -> R.string.settings_icon_shape_squircle
        IconShape.RoundedSquare -> R.string.settings_icon_shape_rounded_square
        IconShape.Square -> R.string.settings_icon_shape_square
    },
)
