package com.vijayabaskar.nlauncher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.LayoutDensity
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2AccentRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2FontTile
import com.vijayabaskar.nlauncher.ui.components.V2FontTilesRow
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageHeader
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val TextScaleStep = 0.05f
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
    extraThemeRows: (@Composable ColumnScope.() -> Unit)? = null,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
    ) {
        V2PageHeader(
            title = stringResource(R.string.settings_section_appearance),
            onBack = onBack,
            backDescription = stringResource(R.string.settings_back),
        )
        Spacer(Modifier.height(V2Spacing.pageTitleGap))
        V2SectionLabelRow(
            title = stringResource(R.string.settings_page_theme),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
        val modes = listOf(ThemeMode.Light, ThemeMode.Dark, ThemeMode.System)
        V2SegmentedControl(
            options = modes.map { mode -> themeModeLabel(mode) },
            selectedIndex = modes.indexOf(theme.mode).coerceAtLeast(0),
            onSelect = { index -> onThemeChange { current -> current.copy(mode = modes[index]) } },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(V2Spacing.pageTitleGap))
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            V2AccentRow(title = stringResource(R.string.settings_appearance_accent))
            V2SettingsDivider()
            V2SettingsRow(
                title = stringResource(R.string.settings_themed_icons_v2),
                subtitle = stringResource(R.string.settings_themed_icons_description_v2),
                trailing = V2SettingsTrailing.Switch,
                checked = icons.themedIcons,
                onCheckedChange = { checked -> onIconsChange { current -> current.copy(themedIcons = checked) } },
                leading = { V2Icon(V2Glyphs.Monochrome, V2Spacing.pageGlyph, colors.text) },
            )
            if (extraThemeRows != null) {
                V2SettingsDivider()
                extraThemeRows()
            }
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_page_shape),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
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
                leading = { V2Icon(V2Glyphs.CornerRadius, V2Spacing.pageGlyph, colors.text) },
                onValueChange = { fraction -> cornerDrag = fraction * fraction * maxCorner },
                onValueChangeFinished = { fraction ->
                    cornerDrag = null
                    val next = (fraction * fraction * maxCorner).roundToInt().coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP)
                    onThemeChange { current -> current.copy(cornerRadiusDp = next) }
                },
                sliderDescription = stringResource(R.string.settings_corner_radius),
                sliderStateDescription = resources.getString(R.string.settings_value_dp_spoken, shownGroupCorner.roundToInt()),
                modifier = Modifier.fillMaxWidth(),
            )
            V2SettingsDivider()
            V2SettingsRow(
                title = stringResource(R.string.settings_icon_shape),
                subtitle = stringResource(R.string.settings_subtitle_placeholder),
                trailing = V2SettingsTrailing.Value,
                value = iconShapeLabel(icons.shape),
                leading = { V2Icon(V2Glyphs.ShapeCircle, V2Spacing.pageGlyph, colors.text) },
                onClick = { chooseShape = true },
            )
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_page_type),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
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
        Spacer(Modifier.height(V2Spacing.pageGroupGap))
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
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
                leading = { V2Icon(V2Glyphs.TypeGlyph, V2Spacing.pageGlyph, colors.text) },
                onValueChange = { fraction -> scaleDrag = range.start + fraction * scaleSpan },
                onValueChangeFinished = { fraction ->
                    scaleDrag = null
                    val raw = range.start + fraction * scaleSpan
                    val snapped = (range.start + ((raw - range.start) / TextScaleStep).roundToInt() * TextScaleStep)
                        .coerceIn(range.start, range.endInclusive)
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
        // In the design fixture the rest of appearance sits below the drawn page's tail space;
        // in the shipping page it follows the type controls directly.
        if (extraThemeRows != null) Spacer(Modifier.height(V2Spacing.pageTailAppearance))

        // The rest of appearance stays reachable below the drawn page.
        V2SectionLabelRow(
            title = stringResource(R.string.settings_palettes_section),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            val paletteOrder = if (colors.isDark) listOf(true, false) else listOf(false, true)
            paletteOrder.forEachIndexed { index, isDark ->
                if (index > 0) V2SettingsDivider()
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
                )
            }
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_custom_palettes),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            if (theme.customPalettes.isEmpty()) {
                SettingsNote(stringResource(R.string.settings_custom_palettes_empty))
                V2SettingsDivider()
            } else {
                theme.customPalettes.forEach { palette ->
                    V2SettingsRow(
                        title = palette.name,
                        subtitle = stringResource(
                            if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
                        ),
                        leading = { SwatchDots(colors = listOf(palette.colors.background, palette.colors.text, palette.colors.accent)) },
                        onClick = { onOpenPalette(palette.id) },
                    )
                    V2SettingsDivider()
                }
            }
            V2SettingsRow(
                title = stringResource(R.string.settings_import_palette),
                subtitle = stringResource(R.string.settings_import_palette_description),
                trailing = V2SettingsTrailing.None,
                leading = { V2Icon(V2Glyphs.Cloud, V2Spacing.pageGlyph, colors.text) },
                onClick = onImportPalette,
            )
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_panel),
            tone = V2SectionTone.Page,
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Panel) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            var opacityDrag by remember(theme.backgroundOpacity) { mutableStateOf<Float?>(null) }
            val shownOpacity = opacityDrag ?: theme.backgroundOpacity
            V2DotSliderRow(
                title = stringResource(R.string.settings_background_opacity),
                subtitle = stringResource(R.string.settings_background_opacity_description),
                valueLabel = resources.getString(R.string.settings_value_percent, (shownOpacity * PERCENT).roundToInt()),
                value = shownOpacity.coerceIn(0f, 1f),
                leading = { V2Icon(V2Glyphs.Gallery, V2Spacing.pageGlyph, colors.text) },
                onValueChange = { next -> opacityDrag = next },
                onValueChangeFinished = { next ->
                    opacityDrag = null
                    onThemeChange { current -> current.copy(backgroundOpacity = next.toWholePercent()) }
                },
                sliderDescription = stringResource(R.string.settings_background_opacity),
                sliderStateDescription = resources.getString(
                    R.string.settings_value_percent_spoken,
                    (shownOpacity * PERCENT).roundToInt(),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            V2SettingsDivider()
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
                leading = { V2Icon(V2Glyphs.Gallery, V2Spacing.pageGlyph, colors.text) },
                onValueChange = if (blurSupported) {
                    { fraction -> blurDrag = fraction * maxBlur }
                } else {
                    null
                },
                onValueChangeFinished = if (blurSupported) {
                    { fraction ->
                        blurDrag = null
                        val next = (fraction * maxBlur).roundToInt().coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP)
                        onThemeChange { current -> current.copy(wallpaperBlurDp = next) }
                    }
                } else {
                    null
                },
                sliderDescription = stringResource(R.string.settings_wallpaper_blur),
                sliderStateDescription = resources.getString(R.string.settings_value_dp_spoken, shownBlur.roundToInt()),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_text),
            tone = V2SectionTone.Page,
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Text) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            ChoiceRow(
                label = stringResource(R.string.settings_density),
                options = LayoutDensity.entries,
                selected = theme.density,
                optionLabel = { density -> densityLabel(density) },
                onSelect = { density -> onThemeChange { current -> current.copy(density = density) } },
            )
            V2SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_font),
                options = FontChoice.entries,
                selected = theme.font,
                optionLabel = { font -> fontLabel(font) },
                onSelect = { font -> onThemeChange { current -> current.copy(font = font) } },
            )
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_icons),
            tone = V2SectionTone.Page,
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { coordinates ->
                    if (initialAnchor == LauncherSettingsSection.Icons) targetY = coordinates.positionInParent().y.roundToInt()
                },
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            val selectedPack = icons.iconPackPackage
            val selectedPackMissing = selectedPack != null && iconPacks.none { pack -> pack.packageName == selectedPack }
            V2SettingsRow(
                title = stringResource(R.string.settings_icon_pack),
                subtitle = if (iconPacks.isEmpty()) stringResource(R.string.settings_icon_pack_empty) else null,
                trailing = V2SettingsTrailing.None,
                leading = { V2Icon(V2Glyphs.Widgets, V2Spacing.pageGlyph, colors.text) },
            )
            V2SettingsDivider()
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
        Spacer(Modifier.height(SectionSpacing))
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
