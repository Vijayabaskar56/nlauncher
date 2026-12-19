package com.vijayabaskar.nlauncher.ui.settings

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteIds
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.resolvePalette
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2ListEnterIndex
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.components.v2SettingsEnter

/** One palette the user can pick, with its colours already resolved for the appearance. */
internal data class PaletteChoice(
    val id: String,
    val name: String,
    val colors: PaletteColors,
    val isCustom: Boolean,
    /** Shown under the name when the palette cannot work on this device, such as Wallpaper before Android 12. */
    val note: String? = null,
)

/** The seven accent colours, in the order a palette card shows them. */
internal fun PaletteColors.hues(): List<Int> = listOf(red, orange, yellow, green, blue, purple, magenta)

@Composable
internal fun builtInPaletteName(id: String): String = when (id) {
    PaletteIds.DARK -> stringResource(R.string.settings_palette_name_dark)
    PaletteIds.LIGHT -> stringResource(R.string.settings_palette_name_light)
    PaletteIds.BLACK -> stringResource(R.string.settings_palette_name_black)
    PaletteIds.WALLPAPER -> stringResource(R.string.settings_palette_name_wallpaper)
    else -> id
}

/** Built-in palettes that fit [isDark] (Wallpaper fits both), then the user's own for it. */
@Composable
internal fun paletteChoices(theme: ThemeSettings, isDark: Boolean): List<PaletteChoice> {
    val context = LocalContext.current
    val builtIns = BuiltInPalettes.all.filter { palette -> palette.isDark == null || palette.isDark == isDark }
    val wallpaperNote = stringResource(R.string.settings_palette_needs_android_12)
    val names = builtIns.associate { palette -> palette.id to builtInPaletteName(palette.id) }
    return remember(context, theme.customPalettes, isDark, names, wallpaperNote) {
        val wallpaperUnsupported = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        val builtInChoices = builtIns.map { palette ->
            PaletteChoice(
                id = palette.id,
                name = names.getValue(palette.id),
                colors = resolvePalette(context, palette.id, theme.customPalettes, isDark),
                isCustom = false,
                note = wallpaperNote.takeIf { palette.id == PaletteIds.WALLPAPER && wallpaperUnsupported },
            )
        }
        val customChoices = theme.customPalettes
            .filter { palette -> palette.isDark == isDark }
            .map { palette -> palette.toChoice(context, theme) }
        builtInChoices + customChoices
    }
}

private fun CustomPalette.toChoice(context: Context, theme: ThemeSettings) = PaletteChoice(
    id = id,
    name = name,
    colors = resolvePalette(context, id, theme.customPalettes, isDark),
    isCustom = true,
)

/** A row of palette cards to pick from, with actions to copy or edit the one in use. */
@Composable
internal fun PalettePickerRow(
    label: String,
    choices: List<PaletteChoice>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDuplicate: (PaletteChoice) -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    glyph: SettingRow? = null,
) {
    // An id that no longer exists shows as its appearance's built-in palette, as the theme does.
    val selected = choices.firstOrNull { choice -> choice.id == selectedId } ?: choices.first()
    val enterIndex = rememberV2ListEnterIndex()

    Column(
        modifier = modifier
            .v2SettingsEnter(enterIndex)
            .fillMaxWidth()
            .padding(top = V2Spacing.pageNotePadding, bottom = V2Spacing.pageNotePadding),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = V2Spacing.pageRowPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
        ) {
            if (glyph != null) SettingsRowIcon(glyph)
            RowLabel(label = label, description = null)
        }
        Spacer(Modifier.height(V2Spacing.paletteCardLabelSpacing))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = label },
            contentPadding = PaddingValues(horizontal = V2Spacing.pageRowPadding),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.paletteCardSpacing),
        ) {
            items(choices, key = { choice -> choice.id }) { choice ->
                PaletteCard(choice = choice, selected = choice.id == selected.id, onClick = { onSelect(choice.id) })
            }
        }
        Spacer(Modifier.height(V2Spacing.fieldLabelGap))
        Row(
            modifier = Modifier.padding(horizontal = V2Spacing.pageRowPadding),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
        ) {
            val duplicateDescription = stringResource(R.string.settings_palette_duplicate_description, selected.name)
            NamedActionButton(
                label = stringResource(R.string.settings_palette_duplicate),
                spokenLabel = duplicateDescription,
                onClick = { onDuplicate(selected) },
                compact = true,
                style = V2ActionStyle.Secondary,
            )
            if (selected.isCustom) {
                val editDescription = stringResource(R.string.settings_palette_edit_description, selected.name)
                NamedActionButton(
                    label = stringResource(R.string.settings_palette_edit),
                    spokenLabel = editDescription,
                    onClick = { onEdit(selected.id) },
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            }
        }
    }
}

@Composable
private fun PaletteCard(choice: PaletteChoice, selected: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    Column(
        modifier = Modifier
            .width(V2Spacing.paletteCardWidth)
            .clip(LauncherTheme.shapes.row)
            .v2PressScale()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(V2Spacing.paletteCardLabelSpacing / 2f),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.paletteCardLabelSpacing),
    ) {
        PaletteThumbnail(colors = choice.colors, selected = selected)
        Column {
            Text(
                text = choice.name,
                style = LauncherTheme.typography.subtitle,
                color = if (selected) colors.text else colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (choice.note != null) {
                Text(
                    text = choice.note,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Animates a selection ring's colour and width in the draw phase: the ring grows and brightens
 * when [selected] changes, using the shared small-state spring/tween tokens.
 */
@Composable
internal fun Modifier.v2SelectionRing(
    selected: Boolean,
    shape: Shape,
    selectedColor: Color = LauncherTheme.colors.inverse,
    unselectedColor: Color = LauncherTheme.colors.line,
): Modifier {
    val disabled = rememberAnimationsDisabled()
    val progress = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, disabled) {
        val target = if (selected) 1f else 0f
        if (disabled) {
            progress.snapTo(target)
        } else {
            progress.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    return this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val minWidth = V2Spacing.hairline.toPx()
        val maxWidth = V2Spacing.paletteSelectedBorder.toPx()
        onDrawWithContent {
            drawContent()
            val p = progress.value
            drawOutline(
                outline = outline,
                color = lerp(unselectedColor, selectedColor, p),
                style = Stroke(width = minWidth + (maxWidth - minWidth) * p),
            )
        }
    }
}

@Composable
private fun PaletteThumbnail(colors: PaletteColors, selected: Boolean) {
    val shape = LauncherTheme.shapes.row
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(V2Spacing.paletteThumbnailHeight)
            .clip(shape)
            .background(Color(colors.background))
            .v2SelectionRing(selected = selected, shape = shape)
            .padding(V2Spacing.paletteThumbnailPadding)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.settings_palette_sample),
                style = LauncherTheme.typography.title,
                color = Color(colors.text),
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(width = V2Spacing.paletteAccentBarWidth, height = V2Spacing.paletteAccentBarHeight)
                    .clip(LauncherTheme.shapes.pill)
                    .background(Color(colors.accent)),
            )
        }
        SwatchDots(colors = colors.hues())
    }
}

@Composable
internal fun SwatchDots(colors: List<Int>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(V2Spacing.paletteDotGap)) {
        colors.forEach { argb ->
            Box(
                modifier = Modifier
                    .size(V2Spacing.paletteDotSize)
                    .clip(LauncherTheme.shapes.pill)
                    .background(Color(argb)),
            )
        }
    }
}

/**
 * A miniature launcher drawn in [colors]: a search field and two rows. It shows a palette while it
 * is being edited, even when the palette is for the appearance the screen is not in.
 */
@Composable
internal fun PalettePreviewPanel(colors: PaletteColors, modifier: Modifier = Modifier) {
    val shapes = LauncherTheme.shapes
    val text = Color(colors.text)
    val description = stringResource(R.string.settings_palette_preview_description)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.group)
            .background(Color(colors.background))
            .border(V2Spacing.hairline, LauncherTheme.colors.line, shapes.group)
            .padding(V2Spacing.palettePreviewPadding)
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(V2Spacing.palettePreviewItemGap),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(V2Spacing.palettePreviewFieldHeight)
                .clip(shapes.pill)
                .background(Color(colors.backgroundSecondary))
                .padding(horizontal = V2Spacing.palettePreviewPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.settings_palette_preview_search),
                style = LauncherTheme.typography.subtitle,
                color = text.copy(alpha = V2Spacing.palettePreviewPlaceholderAlpha),
            )
        }
        PreviewRow(
            label = stringResource(R.string.settings_palette_preview_selected_row),
            iconColor = Color(colors.accent),
            textColor = text,
            fill = Color(colors.selection),
        )
        PreviewRow(
            label = stringResource(R.string.settings_palette_preview_row),
            iconColor = Color(colors.blue),
            textColor = text,
            // Transparent sentinel: the unselected row shows its card ground.
            fill = Color.Transparent,
        )
        SwatchDots(
            colors = colors.hues(),
            modifier = Modifier.padding(horizontal = V2Spacing.palettePreviewItemGap),
        )
    }
}

@Composable
private fun PreviewRow(label: String, iconColor: Color, textColor: Color, fill: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(V2Spacing.palettePreviewRowHeight)
            .clip(LauncherTheme.shapes.row)
            .background(fill)
            .padding(horizontal = V2Spacing.palettePreviewItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.palettePreviewIconSize)
                .clip(LauncherTheme.shapes.pill)
                .background(iconColor),
        )
        Spacer(Modifier.width(V2Spacing.palettePreviewPadding))
        Text(text = label, style = LauncherTheme.typography.subtitle, color = textColor)
    }
}
