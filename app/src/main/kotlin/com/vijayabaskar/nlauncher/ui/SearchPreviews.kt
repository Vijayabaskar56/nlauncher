package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay

private const val PREVIEW_WIDTH_DP = 412
private const val PREVIEW_HEIGHT_DP = 915

private val previewIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

private fun previewApp(label: String): AppResult = AppResult(
    InstalledApp(
        component = ComponentName("preview.${label.lowercase()}", "Main"),
        user = Process.myUserHandle(),
        userSerial = 0L,
        label = label,
    ),
)

private fun previewSetting(title: String): SettingResult = SettingResult(
    SettingDestination(
        id = "setting:$title",
        title = title,
        keywords = emptyList(),
        target = SettingTarget.Launcher(LauncherSettingsSection.Search),
        category = SettingCategory.System,
    ),
)

private val browseSections = listOf(
    ResultSection(ResultSectionKind.Favorites, listOf(previewApp("Aloha"))),
    ResultSection(ResultSectionKind.Recent, listOf(previewApp("Bitwarden"), previewApp("Play Store"))),
    ResultSection(ResultSectionKind.Suggested, listOf(previewApp("Safety"), previewApp("Camera"))),
    ResultSection(
        ResultSectionKind.Applications,
        listOf("Calendar", "Chrome", "Clock", "Files", "Maps").map(::previewApp),
    ),
)

@Composable
private fun SearchPreview(query: String, sections: List<ResultSection>) {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            LauncherScreen(
                query = query,
                sections = sections,
                onQueryChange = {},
                onLaunch = {},
                icons = previewIcons,
                iconStyleKey = 0,
                onOpenSettings = {},
                onShowActions = {},
                onClose = {},
                statusBarInset = 36.dp,
                navigationBarInset = 24.dp,
                imeInset = 0.dp,
                focusReady = false,
            )
        }
    }
}

@Preview(name = "Search / browse", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun SearchBrowsePreview() {
    SearchPreview(query = "", sections = browseSections)
}

@Preview(name = "Search / matches", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun SearchMatchesPreview() {
    SearchPreview(
        query = "ch",
        sections = listOf(ResultSection(ResultSectionKind.Results, listOf(previewApp("Chrome"), previewSetting("Charging")))),
    )
}

@Preview(name = "Overflow popup", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun OverflowPopupPreview() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            SearchPreview(query = "", sections = browseSections)
            V2OverflowMenuOverlay(
                open = true,
                anchor = Rect(352f, 836f, 400f, 884f),
                actions = listOf(
                    V2OverflowAction("Settings", V2Glyphs.Settings) {},
                    V2OverflowAction("All apps", V2Glyphs.Grid) {},
                    V2OverflowAction("Wallpaper", V2Glyphs.Gallery) {},
                    V2OverflowAction("Hidden apps", V2Glyphs.Labels) {},
                    V2OverflowAction("Tags", V2Glyphs.Tag) {},
                ),
                onDismiss = {},
            )
        }
    }
}
