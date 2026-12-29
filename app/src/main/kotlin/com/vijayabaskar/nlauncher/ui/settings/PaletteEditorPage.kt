package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.ui.SettingRow
import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.v2ProgressiveBlurEdges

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
    scrollState: ScrollState = rememberScrollState(),
    bigTitle: @Composable () -> Unit = {},
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val colors = LauncherTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .v2ProgressiveBlurEdges(scrollState)
            .verticalScroll(scrollState)
            .padding(horizontal = V2Spacing.pageMargin),
    ) {
        bigTitle()
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageGroupGap)) {
            PalettePreviewPanel(colors = palette.colors)
            PaletteNameField(paletteId = palette.id, name = palette.name, onRename = onRename)
        }

        SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
            val appearance = stringResource(
                if (palette.isDark) R.string.settings_custom_palette_for_dark else R.string.settings_custom_palette_for_light,
            )
            val leading: @Composable () -> Unit = { SettingsRowIcon(SettingRow.UsePalette) }
            if (isInUse) {
                SettingsRow(
                    title = appearance,
                    about = RowAbout.UsePalette,
                    subtitle = stringResource(R.string.settings_custom_palette_in_use),
                    trailing = V2SettingsTrailing.None,
                    leading = leading,
                )
            } else {
                val useLabel = stringResource(
                    if (palette.isDark) R.string.settings_palette_editor_use_dark else R.string.settings_palette_editor_use_light,
                )
                NavigationRow(
                    label = useLabel,
                    about = RowAbout.UsePalette,
                    onClick = onUse,
                    showChevron = false,
                    labelColor = colors.text,
                    leading = leading,
                )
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
                about = RowAbout.SharePalette,
                description = stringResource(R.string.settings_palette_editor_share_description),
                onClick = onShare,
                showChevron = false,
                leading = { SettingsRowIcon(SettingRow.SharePalette) },
            )
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_palette_editor_delete),
                about = RowAbout.DeletePalette,
                onClick = { confirmDelete = true },
                showChevron = false,
                labelColor = colors.accent,
                leading = { SettingsRowIcon(SettingRow.DeletePalette, colors.accent) },
            )
        }
        Spacer(modifier = Modifier.height(V2Spacing.pageTailSection))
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
    val commit = {
        val cleaned = cleanPaletteName(text)
        if (cleaned.isNotEmpty() && cleaned != name) onRename(cleaned)
    }
    val currentCommit by rememberUpdatedState(commit)
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(paletteId) { onDispose { currentCommit() } }
    V2TextField(
        value = text,
        onValueChange = { newText -> text = newText.take(MAX_PALETTE_NAME_LENGTH) },
        label = stringResource(R.string.settings_palette_editor_name),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { state ->
                if (focused && !state.isFocused) commit()
                focused = state.isFocused
            },
        singleLine = true,
        textStyle = LauncherTheme.typography.title,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    )
}

@Composable
private fun ColorRow(role: PaletteRole, argb: Int, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val roleName = paletteRoleName(role)
    val hex = formatHexColor(argb)
    val spoken = stringResource(R.string.settings_palette_editor_edit_color, roleName, hex)
    NavigationRow(
        label = roleName,
        about = RowAbout.of(role),
        description = hex,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = spoken },
        leading = {
            Box(
                modifier = Modifier
                    .size(V2Spacing.pageGlyph)
                    .clip(shape)
                    .background(Color(argb))
                    .border(V2Spacing.hairline, colors.line, shape),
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
    scrollState: ScrollState = rememberScrollState(),
    bigTitle: @Composable () -> Unit = {},
) {
    // Every change is saved as it is made, so this is the way back to the colour the page opened with.
    val initialArgb = rememberSaveable(palette.id, role) { palette.colors.colorFor(role) }
    // Hue lives here rather than being re-derived from RGB, which would snap it to 0 at zero saturation.
    var hsv by remember(palette.id, role) { mutableStateOf(argbToHsv(palette.colors.colorFor(role))) }
    var hexText by rememberSaveable(palette.id, role) { mutableStateOf(formatHexColor(initialArgb)) }
    val workingArgb = hsvToArgb(hsv)
    val previewColors = remember(palette.colors, role, workingArgb) {
        palette.colors.withColor(role, workingArgb)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .v2ProgressiveBlurEdges(scrollState)
            .verticalScroll(scrollState)
            .padding(horizontal = V2Spacing.pageMargin),
    ) {
        bigTitle()
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageGroupGap)) {
            PalettePreviewPanel(colors = previewColors)
            BeforeAndNowSwatch(
                before = initialArgb,
                now = workingArgb,
                onGoBack = {
                    hsv = argbToHsv(initialArgb)
                    hexText = formatHexColor(initialArgb)
                    onColorChange(initialArgb)
                },
            )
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
            Spacer(modifier = Modifier.height(V2Spacing.pageTailSection))
        }
    }
}
