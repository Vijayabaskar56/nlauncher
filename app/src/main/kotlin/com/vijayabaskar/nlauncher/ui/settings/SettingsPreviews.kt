package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import com.vijayabaskar.nlauncher.theme.V2Spacing
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PaletteRole
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme

private const val PREVIEW_WIDTH_DP = 411
private const val PREVIEW_HEIGHT_DP = 2400
private const val EDITOR_HEIGHT_DP = 1400
private const val HIDDEN_APPS_HEIGHT_DP = 600

private val previewDarkPalette = CustomPalette(
    id = "custom:preview-dark",
    name = "Ocean",
    isDark = true,
    colors = BuiltInPalettes.Dark.colors.copy(
        background = 0xFF0B1320.toInt(),
        backgroundSecondary = 0xFF13203A.toInt(),
        selection = 0xFF1C2C4A.toInt(),
        accent = 0xFF3FB6FF.toInt(),
    ),
)

private val previewLightPalette = CustomPalette(
    id = "custom:preview-light",
    name = "Paper",
    isDark = false,
    colors = BuiltInPalettes.Light.colors.copy(accent = 0xFF0A66D8.toInt()),
)

private val previewPacks = listOf(
    IconPack(packageName = "com.example.lines", label = "Lines"),
    IconPack(packageName = "com.example.pastel", label = "Pastel"),
)

private fun previewSettings(mode: ThemeMode) = LauncherSettings(
    theme = ThemeSettings(
        mode = mode,
        darkPaletteId = previewDarkPalette.id,
        customPalettes = listOf(previewDarkPalette, previewLightPalette),
    ),
    icons = IconSettings(iconPackPackage = previewPacks.first().packageName, shape = IconShape.Squircle),
)

@Composable
private fun SettingsScreenPreview(mode: ThemeMode) {
    val settings = previewSettings(mode)
    NLauncherTheme(settings.theme) {
        SettingsScreen(settings = settings, iconPacks = previewPacks, onSettingsChange = {}, onBack = {})
    }
}

/** The same page ground the settings screen uses, so these previews match it. */
@Composable
private fun PreviewPage(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
        content()
    }
}

@Composable
private fun PaletteEditorPreview(mode: ThemeMode, palette: CustomPalette) {
    val settings = previewSettings(mode)
    NLauncherTheme(settings.theme) {
        PreviewPage {
            Column {
                SettingsPageHeader(title = palette.name, onBack = {}, modifier = Modifier.padding(horizontal = V2Spacing.pageMargin))
                PaletteEditorPage(
                    palette = palette,
                    isInUse = settings.theme.darkPaletteId == palette.id,
                    onRename = {},
                    onUse = {},
                    onEditColor = {},
                    onShare = {},
                    onDelete = {},
                )
            }
        }
    }
}

@Preview(name = "Settings, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun SettingsDarkPreview() = SettingsScreenPreview(ThemeMode.Dark)

@Preview(name = "Settings, light", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun SettingsLightPreview() = SettingsScreenPreview(ThemeMode.Light)

@Preview(name = "Settings, no icon packs", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun SettingsNoPacksPreview() {
    val settings = LauncherSettings(theme = ThemeSettings(mode = ThemeMode.Dark))
    NLauncherTheme(settings.theme) {
        SettingsScreen(settings = settings, iconPacks = emptyList(), onSettingsChange = {}, onBack = {})
    }
}

@Preview(name = "Palette editor, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = EDITOR_HEIGHT_DP)
@Composable
private fun PaletteEditorDarkPreview() = PaletteEditorPreview(ThemeMode.Dark, previewDarkPalette)

@Preview(name = "Palette editor, light", widthDp = PREVIEW_WIDTH_DP, heightDp = EDITOR_HEIGHT_DP)
@Composable
private fun PaletteEditorLightPreview() = PaletteEditorPreview(ThemeMode.Light, previewLightPalette)

@Preview(name = "Colour picker, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = EDITOR_HEIGHT_DP)
@Composable
private fun ColorEditorDarkPreview() {
    val settings = previewSettings(ThemeMode.Dark)
    NLauncherTheme(settings.theme) {
        PreviewPage {
            ColorEditorPage(palette = previewDarkPalette, role = PaletteRole.Accent, onColorChange = {})
        }
    }
}

@Preview(name = "Colour picker, light", widthDp = PREVIEW_WIDTH_DP, heightDp = EDITOR_HEIGHT_DP)
@Composable
private fun ColorEditorLightPreview() {
    val settings = previewSettings(ThemeMode.Light)
    NLauncherTheme(settings.theme) {
        PreviewPage {
            ColorEditorPage(palette = previewLightPalette, role = PaletteRole.Accent, onColorChange = {})
        }
    }
}

private val previewHiddenApps = listOf("Camera", "Maps", "Chrome")

@Composable
private fun HiddenAppsPreview(mode: ThemeMode, labels: List<String>) {
    val settings = previewSettings(mode)
    NLauncherTheme(settings.theme) {
        PreviewPage {
            Column {
                SettingsPageHeader(title = stringResource(R.string.hidden_apps_title), onBack = {}, modifier = Modifier.padding(horizontal = V2Spacing.pageMargin))
                HiddenAppsList(
                    items = labels,
                    key = { label -> label },
                    label = { label -> label },
                    icon = { PreviewAppIcon() },
                    onUnhide = {},
                )
            }
        }
    }
}

/** Stands in for an app icon, which previews cannot load. */
@Composable
private fun PreviewAppIcon() {
    Box(
        modifier = Modifier
            .size(com.vijayabaskar.nlauncher.theme.V2Spacing.leadingPlate)
            .clip(LauncherTheme.shapes.pill)
            .background(LauncherTheme.colors.tile3),
    )
}

@Preview(name = "Hidden apps, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = HIDDEN_APPS_HEIGHT_DP)
@Composable
private fun HiddenAppsDarkPreview() = HiddenAppsPreview(ThemeMode.Dark, previewHiddenApps)

@Preview(name = "Hidden apps, light", widthDp = PREVIEW_WIDTH_DP, heightDp = HIDDEN_APPS_HEIGHT_DP)
@Composable
private fun HiddenAppsLightPreview() = HiddenAppsPreview(ThemeMode.Light, previewHiddenApps)

@Preview(name = "Hidden apps, none", widthDp = PREVIEW_WIDTH_DP, heightDp = HIDDEN_APPS_HEIGHT_DP)
@Composable
private fun HiddenAppsEmptyPreview() = HiddenAppsPreview(ThemeMode.Dark, emptyList())
