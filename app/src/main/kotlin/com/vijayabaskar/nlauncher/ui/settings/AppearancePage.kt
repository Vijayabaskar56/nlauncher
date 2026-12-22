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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2FontTile
import com.vijayabaskar.nlauncher.ui.components.V2FontTilesRow
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val TextScaleStep = 0.05f

/** Legacy icon padding moves in steps of this many percent. */
private const val LEGACY_INSET_STEP = 5
private const val PERCENT = 100

private fun Float.toWholePercent(): Float = (this * PERCENT).roundToInt() / PERCENT.toFloat()

/** The Appearance page: theme, accent, monochrome icons, shape, type and the rest of appearance. */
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
) {
    val colors = LauncherTheme.colors
    val theme = settings.theme
    val icons = settings.icons
    val resources = LocalResources.current
    val scrollState = rememberScrollState()
    var chooseShape by rememberSaveable { mutableStateOf(false) }
    var targetY by remember { mutableStateOf<Int?>(null) }
    var didScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(targetY) {
        val target = targetY
        if (initialAnchor != null && !didScroll && target != null) {
            scrollState.scrollTo(target)
            didScroll = true
        }
    }

    SettingsScrollPage(
        title = stringResource(R.string.settings_section_appearance),
        onBack = onBack,
        modifier = modifier,
        scrollState = scrollState,
    ) {
        SettingsSectionLabel(title = stringResource(R.string.settings_page_theme))
        val modes = listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.System)
        V2SegmentedControl(
            options = modes.map { mode -> themeModeLabel(mode) },
            selectedIndex = modes.indexOf(theme.mode).coerceAtLeast(0),
            onSelect = { index -> onThemeChange { current -> current.copy(mode = modes[index]) } },
            modifier = Modifier.fillMaxWidth(),
        )
        SettingsCardGap()
        SettingsCard {
            AccentRow(title = stringResource(R.string.settings_appearance_accent))
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_themed_icons_v2),
                description = stringResource(R.string.settings_themed_icons_description_v2),
                checked = icons.themedIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(themedIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.ThemedIcons) },
            )
            SettingsDivider()
            // Made icons only stand in for missing monochrome ones, so the row waits for that switch.
            SwitchRow(
                label = stringResource(R.string.settings_force_themed_icons),
                description = stringResource(
                    if (icons.themedIcons) R.string.settings_force_themed_icons_description else R.string.settings_force_themed_icons_needs_monochrome,
                ),
                checked = icons.forceThemedIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(forceThemedIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.ForceThemedIcons) },
                modifier = Modifier.alpha(if (icons.themedIcons) 1f else WAITING_ALPHA),
            )
        }
        SettingsSectionLabel(title = stringResource(R.string.settings_page_shape))
        SettingsCard {
            var cornerDrag by remember(theme.cornerRadiusDp) { mutableStateOf<Float?>(null) }
            val shownCorner = cornerDrag ?: theme.cornerRadiusDp.toFloat()
            val maxCorner = ThemeSettings.MAX_CORNER_RADIUS_DP.toFloat()
            // The v2 control shows the visible group corner: 24 dp at the default 16 dp base radius.
            val cornerRatio = 1.5f
            val shownGroupCorner = shownCorner * cornerRatio
            // The drawn slider lights 10 of 13 dots at the default 24 dp; a square-root curve keeps
            // the whole 0..max range while landing the default there.
            V2DotSliderRow(
                title = stringResource(R.string.settings_corner_radius),
                valueLabel = resources.getString(R.string.settings_value_dp, shownGroupCorner.roundToInt()),
                value = sqrt((shownCorner / maxCorner).coerceIn(0f, 1f)),
                leading = { SettingsRowIcon(SettingRow.CornerRadius) },
                onValueChange = { fraction -> cornerDrag = fraction * fraction * maxCorner },
                onValueChangeFinished = { fraction ->
                    val next = (fraction * fraction * maxCorner).roundToInt().coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP)
                    // Here and in the sliders below, the saved value stays up until the store reports it back.
                    cornerDrag = next.toFloat()
                    onThemeChange { current -> current.copy(cornerRadiusDp = next) }
                },
                sliderDescription = stringResource(R.string.settings_corner_radius),
                sliderStateDescription = resources.getString(R.string.settings_value_dp_spoken, shownGroupCorner.roundToInt()),
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsDivider()
            V2SettingsRow(
                title = stringResource(R.string.settings_icon_shape),
                subtitle = stringResource(R.string.settings_subtitle_icon_shape),
                trailing = V2SettingsTrailing.Value,
                value = iconShapeLabel(icons.shape),
                leading = { SettingsRowIcon(SettingRow.IconShape) },
                onClick = { chooseShape = true },
            )
        }
        SettingsSectionLabel(title = stringResource(R.string.settings_page_type))
        V2FontTilesRow(
            tiles = listOf(
                { tileModifier ->
                    V2FontTile(
                        name = stringResource(R.string.settings_font_space_grotesk),
                        sample = "Aa 123",
                        fontFamily = LauncherFonts.ui,
                        selected = theme.font == FontChoice.System,
                        onClick = { onThemeChange { current -> current.copy(font = FontChoice.System) } },
                        modifier = tileModifier,
                    )
                },
                { tileModifier ->
                    V2FontTile(
                        name = stringResource(R.string.settings_font_geist),
                        sample = "Aa 123",
                        fontFamily = LauncherFonts.mono,
                        selected = theme.font == FontChoice.Monospace,
                        onClick = { onThemeChange { current -> current.copy(font = FontChoice.Monospace) } },
                        modifier = tileModifier,
                    )
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        SettingsCardGap()
        SettingsCard {
            val range = ThemeSettings.MIN_TEXT_SCALE..ThemeSettings.MAX_TEXT_SCALE
            var scaleDrag by remember(theme.textScale) { mutableStateOf<Float?>(null) }
            val shownScale = scaleDrag ?: theme.textScale
            val scaleSpan = range.endInclusive - range.start
            V2DotSliderRow(
                title = stringResource(R.string.settings_text_scale),
                valueLabel = stringResource(
                    R.string.settings_value_scale,
                    String.format(Locale.US, "%.1f", shownScale),
                ),
                value = ((shownScale - range.start) / scaleSpan).coerceIn(0f, 1f),
                leading = { SettingsRowIcon(SettingRow.TextSize) },
                onValueChange = { fraction -> scaleDrag = range.start + fraction * scaleSpan },
                onValueChangeFinished = { fraction ->
                    val raw = range.start + fraction * scaleSpan
                    val snapped = (range.start + ((raw - range.start) / TextScaleStep).roundToInt() * TextScaleStep)
                        .coerceIn(range.start, range.endInclusive)
                    scaleDrag = snapped
                    onThemeChange { current -> current.copy(textScale = snapped) }
                },
                sliderDescription = stringResource(R.string.settings_text_scale),
                sliderStateDescription = resources.getString(
                    R.string.settings_value_percent_spoken,
                    (shownScale * PERCENT).roundToInt(),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // The rest of appearance stays reachable below the drawn page.
        SettingsSectionLabel(title = stringResource(R.string.settings_palettes_section))
        SettingsCard {
            val paletteOrder = if (colors.isDark) listOf(true, false) else listOf(false, true)
            paletteOrder.forEachIndexed { index, isDark ->
                if (index > 0) SettingsDivider()
                PalettePickerRow(
                    label = stringResource(if (isDark) R.string.settings_palette_dark else R.string.settings_palette_light),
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
                    V2SettingsRow(
                        title = palette.name,
                        subtitle = stringResource(
                            if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
                        ),
                        leading = {
                            SwatchDots(
                                colors = listOf(palette.colors.background, palette.colors.text, palette.colors.accent),
                                dotSize = 6.dp,
                                gap = 2.dp,
                            )
                        },
                        onClick = { onOpenPalette(palette.id) },
                    )
                    SettingsDivider()
                }
            }
            V2SettingsRow(
                title = stringResource(R.string.settings_import_palette),
                subtitle = stringResource(R.string.settings_import_palette_description),
                trailing = V2SettingsTrailing.None,
                leading = { SettingsRowIcon(SettingRow.ImportPalette) },
                onClick = onImportPalette,
            )
        }
        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_panel),
            modifier = Modifier.onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Panel) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        SettingsCard {
            var opacityDrag by remember(theme.backgroundOpacity) { mutableStateOf<Float?>(null) }
            val shownOpacity = opacityDrag ?: theme.backgroundOpacity
            V2DotSliderRow(
                title = stringResource(R.string.settings_background_opacity),
                subtitle = stringResource(R.string.settings_background_opacity_description),
                valueLabel = resources.getString(R.string.settings_value_percent, (shownOpacity * PERCENT).roundToInt()),
                value = shownOpacity.coerceIn(0f, 1f),
                leading = { SettingsRowIcon(SettingRow.BackgroundOpacity) },
                onValueChange = { next -> opacityDrag = next },
                onValueChangeFinished = { fraction ->
                    val next = fraction.toWholePercent()
                    opacityDrag = next
                    onThemeChange { current -> current.copy(backgroundOpacity = next) }
                },
                sliderDescription = stringResource(R.string.settings_background_opacity),
                sliderStateDescription = resources.getString(
                    R.string.settings_value_percent_spoken,
                    (shownOpacity * PERCENT).roundToInt(),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsDivider()
            val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            var blurDrag by remember(theme.wallpaperBlurDp) { mutableStateOf<Float?>(null) }
            val shownBlur = blurDrag ?: theme.wallpaperBlurDp.toFloat()
            val maxBlur = ThemeSettings.MAX_WALLPAPER_BLUR_DP.toFloat()
            V2DotSliderRow(
                title = stringResource(R.string.settings_wallpaper_blur),
                subtitle = if (blurSupported) null else stringResource(R.string.settings_wallpaper_blur_unsupported),
                valueLabel = if (shownBlur.roundToInt() == 0) {
                    stringResource(R.string.settings_value_off)
                } else {
                    resources.getString(R.string.settings_value_dp, shownBlur.roundToInt())
                },
                value = (shownBlur / maxBlur).coerceIn(0f, 1f),
                leading = { SettingsRowIcon(SettingRow.WallpaperBlur) },
                onValueChange = if (blurSupported) {
                    { fraction -> blurDrag = fraction * maxBlur }
                } else {
                    null
                },
                onValueChangeFinished = if (blurSupported) {
                    { fraction ->
                        val next = (fraction * maxBlur).roundToInt().coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP)
                        blurDrag = next.toFloat()
                        onThemeChange { current -> current.copy(wallpaperBlurDp = next) }
                    }
                } else {
                    null
                },
                sliderDescription = stringResource(R.string.settings_wallpaper_blur),
                sliderStateDescription = resources.getString(R.string.settings_value_dp_spoken, shownBlur.roundToInt()),
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsDivider()
            WallpaperDimRow(
                dimPercent = theme.wallpaperDimPercent,
                onDimChange = { next -> onThemeChange { current -> current.copy(wallpaperDimPercent = next) } },
            )
        }
        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_text),
            modifier = Modifier.onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Text) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        SettingsCard {
            ChoiceRow(
                label = stringResource(R.string.settings_density),
                options = LayoutDensity.entries,
                selected = theme.density,
                optionLabel = { density -> densityLabel(density) },
                onSelect = { density -> onThemeChange { current -> current.copy(density = density) } },
                leading = { SettingsRowIcon(SettingRow.Density) },
            )
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_font),
                options = FontChoice.entries,
                selected = theme.font,
                optionLabel = { font -> fontLabel(font) },
                onSelect = { font -> onThemeChange { current -> current.copy(font = font) } },
                leading = { SettingsRowIcon(SettingRow.Font) },
            )
        }
        SettingsSectionLabel(
            title = stringResource(R.string.settings_section_icons),
            modifier = Modifier.onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Icons) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        SettingsCard {
            SwitchRow(
                label = stringResource(R.string.settings_live_icons),
                description = stringResource(R.string.settings_live_icons_description),
                checked = icons.liveIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(liveIcons = checked) } },
                leading = { SettingsRowIcon(SettingRow.LiveIcons) },
            )
            SettingsDivider()
            val maxInset = IconSettings.MAX_LEGACY_ICON_INSET
            var insetDrag by remember(icons.legacyIconInset) { mutableStateOf<Float?>(null) }
            val shownInset = insetDrag ?: icons.legacyIconInset.toFloat()
            V2DotSliderRow(
                title = stringResource(R.string.settings_legacy_icon_inset),
                subtitle = stringResource(R.string.settings_legacy_icon_inset_description),
                valueLabel = resources.getString(R.string.settings_value_percent, shownInset.roundToInt()),
                value = (shownInset / maxInset).coerceIn(0f, 1f),
                leading = { SettingsRowIcon(SettingRow.LegacyIconInset) },
                onValueChange = { fraction -> insetDrag = fraction * maxInset },
                onValueChangeFinished = { fraction ->
                    val next = ((fraction * maxInset / LEGACY_INSET_STEP).roundToInt() * LEGACY_INSET_STEP).coerceIn(0, maxInset)
                    insetDrag = next.toFloat()
                    onIconsChange { current -> current.copy(legacyIconInset = next) }
                },
                sliderDescription = stringResource(R.string.settings_legacy_icon_inset),
                sliderStateDescription = resources.getString(R.string.settings_value_percent_spoken, shownInset.roundToInt()),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SettingsCardGap()
        SettingsCard {
            val selectedPack = icons.iconPackPackage
            val selectedPackMissing = selectedPack != null && iconPacks.none { pack -> pack.packageName == selectedPack }
            V2SettingsRow(
                title = stringResource(R.string.settings_icon_pack),
                subtitle = if (iconPacks.isEmpty()) stringResource(R.string.settings_icon_pack_empty) else null,
                trailing = V2SettingsTrailing.None,
                leading = { SettingsRowIcon(SettingRow.IconPack) },
            )
            SettingsDivider()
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
        }
    }

    if (chooseShape) {
        IconShapeDialog(
            selected = icons.shape,
            onSelect = { shape ->
                onIconsChange { current -> current.copy(shape = shape) }
                chooseShape = false
            },
            onDismiss = { chooseShape = false },
        )
    }
}

/** "Dim wallpaper": 0 (off) to [ThemeSettings.MAX_WALLPAPER_DIM_PERCENT], saved when the drag ends. */
@Composable
private fun WallpaperDimRow(dimPercent: Int, onDimChange: (Int) -> Unit) {
    val resources = LocalResources.current
    val maxDim = ThemeSettings.MAX_WALLPAPER_DIM_PERCENT.toFloat()
    var dimDrag by remember(dimPercent) { mutableStateOf<Float?>(null) }
    val shownDim = (dimDrag ?: dimPercent.toFloat()).roundToInt()
    V2DotSliderRow(
        title = stringResource(R.string.settings_wallpaper_dim),
        subtitle = stringResource(R.string.settings_wallpaper_dim_description),
        valueLabel = if (shownDim == 0) {
            stringResource(R.string.settings_value_off)
        } else {
            resources.getString(R.string.settings_value_percent, shownDim)
        },
        value = (shownDim / maxDim).coerceIn(0f, 1f),
        leading = { SettingsRowIcon(SettingRow.WallpaperDim) },
        onValueChange = { fraction -> dimDrag = fraction * maxDim },
        onValueChangeFinished = { fraction ->
            val next = (fraction * maxDim).roundToInt().coerceIn(0, ThemeSettings.MAX_WALLPAPER_DIM_PERCENT)
            dimDrag = next.toFloat()
            onDimChange(next)
        },
        sliderDescription = stringResource(R.string.settings_wallpaper_dim),
        sliderStateDescription = resources.getString(R.string.settings_value_percent_spoken, shownDim),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun IconShapeDialog(selected: IconShape, onSelect: (IconShape) -> Unit, onDismiss: () -> Unit) {
    val colors = LauncherTheme.colors
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_icon_shape),
        dismissButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_cancel),
                onClick = onDismiss,
                style = V2ActionStyle.Secondary,
            )
        },
        text = {
            RadioGroup {
                IconShape.entries.forEach { shape ->
                    RadioRow(
                        label = iconShapeLabel(shape),
                        selected = shape == selected,
                        onClick = { onSelect(shape) },
                    )
                }
            }
        },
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
