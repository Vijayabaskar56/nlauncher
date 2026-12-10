package com.vijayabaskar.nlauncher.ui.settings

import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteIds
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.resolvePalette

private val PaletteCardWidth = 104.dp
private val PaletteThumbnailHeight = 64.dp
private val PaletteThumbnailPadding = 8.dp
private val PaletteCardSpacing = 10.dp
private val PaletteCardLabelSpacing = 6.dp
private val SelectedBorderWidth = 2.dp
private val UnselectedBorderWidth = 1.dp
private val AccentBarWidth = 20.dp
private val AccentBarHeight = 4.dp
private val SwatchDotSize = 8.dp
private val SwatchDotSpacing = 3.dp
private val PreviewPadding = 12.dp
private val PreviewItemSpacing = 6.dp
private val PreviewFieldHeight = 36.dp
private val PreviewRowHeight = 36.dp
private val PreviewIconSize = 20.dp
private const val PREVIEW_PLACEHOLDER_ALPHA = 0.45f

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
) {
    val metrics = LauncherTheme.metrics
    // An id that no longer exists shows as its appearance's built-in palette, as the theme does.
    val selected = choices.firstOrNull { choice -> choice.id == selectedId } ?: choices.first()

    Column(modifier = modifier.fillMaxWidth().padding(vertical = RowVerticalPadding)) {
        RowLabel(
            label = label,
            description = null,
            modifier = Modifier.padding(horizontal = metrics.rowHorizontalPadding),
        )
        Spacer(modifier = Modifier.height(PaletteCardLabelSpacing))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = label },
            contentPadding = PaddingValues(horizontal = metrics.rowHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(PaletteCardSpacing),
        ) {
            items(choices, key = { choice -> choice.id }) { choice ->
                PaletteCard(choice = choice, selected = choice.id == selected.id, onClick = { onSelect(choice.id) })
            }
        }
        Row(modifier = Modifier.padding(horizontal = metrics.rowHorizontalPadding - PaletteCardLabelSpacing)) {
            val duplicateDescription = stringResource(R.string.settings_palette_duplicate_description, selected.name)
            TextButton(
                onClick = { onDuplicate(selected) },
                modifier = Modifier.semantics { contentDescription = duplicateDescription },
            ) {
                Text(
                    text = stringResource(R.string.settings_palette_duplicate),
                    style = LauncherTheme.typography.title,
                    color = LauncherTheme.colors.accent,
                )
            }
            if (selected.isCustom) {
                val editDescription = stringResource(R.string.settings_palette_edit_description, selected.name)
                TextButton(
                    onClick = { onEdit(selected.id) },
                    modifier = Modifier.semantics { contentDescription = editDescription },
                ) {
                    Text(
                        text = stringResource(R.string.settings_palette_edit),
                        style = LauncherTheme.typography.title,
                        color = LauncherTheme.colors.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteCard(choice: PaletteChoice, selected: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    Column(
        modifier = Modifier
            .width(PaletteCardWidth)
            .clip(LauncherTheme.shapes.row)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(PaletteCardLabelSpacing / 2),
        verticalArrangement = Arrangement.spacedBy(PaletteCardLabelSpacing),
    ) {
        PaletteThumbnail(colors = choice.colors, selected = selected)
        Column {
            Text(
                text = choice.name,
                style = LauncherTheme.typography.subtitle,
                color = if (selected) colors.text else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (choice.note != null) {
                Text(
                    text = choice.note,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PaletteThumbnail(colors: PaletteColors, selected: Boolean) {
    val shape = LauncherTheme.shapes.row
    val border = if (selected) {
        Modifier.border(SelectedBorderWidth, LauncherTheme.colors.accent, shape)
    } else {
        Modifier.border(UnselectedBorderWidth, LauncherTheme.colors.separator, shape)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(PaletteThumbnailHeight)
            .clip(shape)
            .background(Color(colors.background))
            .then(border)
            .padding(PaletteThumbnailPadding)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.settings_palette_sample),
                style = LauncherTheme.typography.title,
                color = Color(colors.text),
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(width = AccentBarWidth, height = AccentBarHeight)
                    .clip(CircleShape)
                    .background(Color(colors.accent)),
            )
        }
        SwatchDots(colors = colors.hues())
    }
}

@Composable
internal fun SwatchDots(colors: List<Int>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(SwatchDotSpacing)) {
        colors.forEach { argb ->
            Box(
                modifier = Modifier
                    .size(SwatchDotSize)
                    .clip(CircleShape)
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
            .clip(shapes.panel)
            .background(Color(colors.background))
            .border(UnselectedBorderWidth, LauncherTheme.colors.separator, shapes.panel)
            .padding(PreviewPadding)
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(PreviewItemSpacing),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PreviewFieldHeight)
                .clip(shapes.field)
                .background(Color(colors.backgroundSecondary))
                .padding(horizontal = PreviewPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.settings_palette_preview_search),
                style = LauncherTheme.typography.subtitle,
                color = text.copy(alpha = PREVIEW_PLACEHOLDER_ALPHA),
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
            fill = Color.Transparent,
        )
        SwatchDots(colors = colors.hues(), modifier = Modifier.padding(horizontal = PreviewItemSpacing))
    }
}

@Composable
private fun PreviewRow(label: String, iconColor: Color, textColor: Color, fill: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PreviewRowHeight)
            .clip(LauncherTheme.shapes.row)
            .background(fill)
            .padding(horizontal = PreviewItemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(PreviewIconSize)
                .clip(LauncherTheme.shapes.chip)
                .background(iconColor),
        )
        Spacer(modifier = Modifier.width(PreviewPadding))
        Text(text = label, style = LauncherTheme.typography.subtitle, color = textColor)
    }
}
