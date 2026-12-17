package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.MAX_PALETTE_NAME_LENGTH
import com.vijayabaskar.nlauncher.settings.PaletteRole
import com.vijayabaskar.nlauncher.settings.argbToHsv
import com.vijayabaskar.nlauncher.settings.cleanPaletteName
import com.vijayabaskar.nlauncher.settings.colorFor
import com.vijayabaskar.nlauncher.settings.formatHexColor
import com.vijayabaskar.nlauncher.settings.hsvToArgb
import com.vijayabaskar.nlauncher.settings.parseHexColor
import com.vijayabaskar.nlauncher.settings.withColor
import com.vijayabaskar.nlauncher.theme.LauncherTheme

private val ColorSwatchSize = 28.dp
private val SwatchBorderWidth = 1.dp

@Composable
internal fun paletteRoleName(role: PaletteRole): String = stringResource(
    when (role) {
        PaletteRole.Background -> R.string.settings_role_background
        PaletteRole.BackgroundSecondary -> R.string.settings_role_background_secondary
        PaletteRole.Text -> R.string.settings_role_text
        PaletteRole.Selection -> R.string.settings_role_selection
        PaletteRole.Accent -> R.string.settings_role_accent
        PaletteRole.Red -> R.string.settings_role_red
        PaletteRole.Orange -> R.string.settings_role_orange
        PaletteRole.Yellow -> R.string.settings_role_yellow
        PaletteRole.Green -> R.string.settings_role_green
        PaletteRole.Blue -> R.string.settings_role_blue
        PaletteRole.Purple -> R.string.settings_role_purple
        PaletteRole.Magenta -> R.string.settings_role_magenta
    },
)

/** Everything about one custom palette: its name, its twelve colours, sharing and deleting it. */
@Composable
internal fun PaletteEditorPage(
    palette: CustomPalette,
    isInUse: Boolean,
    onRename: (String) -> Unit,
    onUse: () -> Unit,
    onEditColor: (PaletteRole) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val metrics = LauncherTheme.metrics

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = metrics.screenEdgePadding),
            verticalArrangement = Arrangement.spacedBy(metrics.rowIconGap),
        ) {
            PalettePreviewPanel(colors = palette.colors)
            PaletteNameField(paletteId = palette.id, name = palette.name, onRename = onRename)
        }

        SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
            val appearance = stringResource(
                if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
            )
            if (isInUse) {
                Box(modifier = Modifier.padding(horizontal = metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
                    RowLabel(label = appearance, description = stringResource(R.string.settings_custom_palette_in_use))
                }
            } else {
                val useLabel = stringResource(
                    if (palette.isDark) R.string.settings_palette_editor_use_dark else R.string.settings_palette_editor_use_light,
                )
                NavigationRow(label = useLabel, onClick = onUse, showChevron = false, labelColor = LauncherTheme.colors.text)
            }
        }

        SettingsSection(title = stringResource(R.string.settings_palette_editor_colors)) {
            PaletteRole.entries.forEachIndexed { index, role ->
                if (index > 0) SettingsDivider()
                ColorRow(role = role, argb = palette.colors.colorFor(role), onClick = { onEditColor(role) })
            }
        }

        SettingsSection(title = stringResource(R.string.settings_section_manage)) {
            NavigationRow(
                label = stringResource(R.string.settings_palette_editor_share),
                description = stringResource(R.string.settings_palette_editor_share_description),
                onClick = onShare,
                showChevron = false,
            )
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_palette_editor_delete),
                onClick = { confirmDelete = true },
                showChevron = false,
                labelColor = LauncherTheme.colors.red,
            )
        }
        Spacer(modifier = Modifier.height(SectionSpacing))
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.settings_palette_editor_delete_title, palette.name),
            message = stringResource(R.string.settings_palette_editor_delete_message),
            confirmLabel = stringResource(R.string.settings_delete_confirm),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/**
 * Keeps its own text while the user types, so the stored name (trimmed, never blank) does not
 * rewrite the field under the cursor.
 */
@Composable
private fun PaletteNameField(paletteId: String, name: String, onRename: (String) -> Unit) {
    var text by rememberSaveable(paletteId) { mutableStateOf(name) }
    val focusManager = LocalFocusManager.current
    val colors = LauncherTheme.colors
    OutlinedTextField(
        value = text,
        onValueChange = { newText ->
            text = newText.take(MAX_PALETTE_NAME_LENGTH)
            val cleaned = cleanPaletteName(text)
            if (cleaned.isNotEmpty()) onRename(cleaned)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.settings_palette_editor_name), style = LauncherTheme.typography.subtitle) },
        singleLine = true,
        textStyle = LauncherTheme.typography.body,
        shape = LauncherTheme.shapes.field,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.inverse,
            unfocusedBorderColor = colors.separator,
            focusedLabelColor = colors.inverse,
            unfocusedLabelColor = colors.textSecondary,
            cursorColor = colors.inverse,
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text,
        ),
    )
}

@Composable
private fun ColorRow(role: PaletteRole, argb: Int, onClick: () -> Unit) {
    val roleName = paletteRoleName(role)
    val hex = formatHexColor(argb)
    val spoken = stringResource(R.string.settings_palette_editor_edit_color, roleName, hex)
    NavigationRow(
        label = roleName,
        description = hex,
        onClick = onClick,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        leading = {
            Box(
                modifier = Modifier
                    .size(ColorSwatchSize)
                    .clip(LauncherTheme.shapes.chip)
                    .background(Color(argb))
                    .border(SwatchBorderWidth, LauncherTheme.colors.separator, LauncherTheme.shapes.chip),
            )
        },
    )
}

/** Holds the picker's own colour so a drag previews live and is written once, on release. */
@Composable
internal fun ColorEditorPage(
    palette: CustomPalette,
    role: PaletteRole,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialArgb = palette.colors.colorFor(role)
    // Hue lives here rather than being re-derived from RGB, which would snap it to 0 at zero saturation.
    var hsv by remember(palette.id, role) { mutableStateOf(argbToHsv(initialArgb)) }
    var hexText by rememberSaveable(palette.id, role) { mutableStateOf(formatHexColor(initialArgb)) }
    val workingArgb = hsvToArgb(hsv)
    val previewColors = remember(palette.colors, role, workingArgb) {
        palette.colors.withColor(role, workingArgb)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LauncherTheme.metrics.screenEdgePadding),
        verticalArrangement = Arrangement.spacedBy(LauncherTheme.metrics.rowIconGap),
    ) {
        PalettePreviewPanel(colors = previewColors)
        ColorPickerControls(
            hsv = hsv,
            hexText = hexText,
            onHsvChange = { newHsv ->
                hsv = newHsv
                hexText = formatHexColor(hsvToArgb(newHsv))
            },
            onHexTextChange = { newText ->
                hexText = newText
                parseHexColor(newText)?.let { parsed ->
                    hsv = argbToHsv(parsed)
                    onColorChange(parsed)
                }
            },
            onGestureFinished = { onColorChange(hsvToArgb(hsv)) },
        )
        Spacer(modifier = Modifier.height(SectionSpacing))
    }
}
