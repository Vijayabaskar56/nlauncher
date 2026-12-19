package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2AnswerCard
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2BatteryPill
import com.vijayabaskar.nlauncher.ui.components.V2BriefCard
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2EditBar
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2FocusTile
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill
import com.vijayabaskar.nlauncher.ui.components.V2PageCard
import com.vijayabaskar.nlauncher.ui.components.V2PageDots
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2ResultRow
import com.vijayabaskar.nlauncher.ui.components.V2ResultSurface
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2Switch

/** Fixture covering the launcher components that are not on the component sheet. */
@Composable
fun V2LauncherComponentsSample() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        val colors = LauncherTheme.colors
        Column(
            modifier = Modifier.fillMaxSize().background(colors.bg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2AskPill(Modifier.fillMaxWidth(), mode = V2AskPillMode.Resting)
            V2SectionLabelRow(
                "Results",
                meta = "6 matches",
                metaDetail = "best at the bottom",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                V2PageDots(count = 3, activeIndex = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                V2Chip("Shortcuts", leading = { V2Icon(V2Glyphs.Star, 16.dp, colors.text2) })
                V2Chip(
                    "Apps",
                    selected = true,
                    leading = { V2Icon(V2Glyphs.Grid, 16.dp, colors.onInverse) },
                )
            }
            V2MenuItemPill(
                label = "App info",
                leading = { V2Icon(V2Glyphs.Info, 20.dp, colors.text) },
                modifier = Modifier.width(300.dp),
            )
            V2MenuItemPill(
                label = "Navigate to Studio",
                note = "8 min",
                highlighted = true,
                leading = { V2Icon(V2Glyphs.Tag, 20.dp, colors.text) },
                modifier = Modifier.width(300.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                V2ActionButton("Done", onClick = {})
                V2ActionButton(
                    "Copy",
                    onClick = {},
                    compact = true,
                    leading = { V2Icon(V2Glyphs.Copy, 16.dp, colors.onInverse) },
                )
                V2ActionButton(
                    "Send",
                    onClick = {},
                    compact = true,
                    leading = { V2Icon(V2Glyphs.Send, 16.dp, colors.onInverse) },
                )
                V2ActionButton("Edit", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
            }
            V2AnswerCard(
                kicker = "Answer",
                trailing = "400 × 12",
                leading = { V2Icon(V2Glyphs.Calculator, 18.dp, colors.text2) },
                actions = {
                    V2ActionButton(
                        "Copy",
                        onClick = {},
                        compact = true,
                        leading = { V2Icon(V2Glyphs.Copy, 16.dp, colors.onInverse) },
                    )
                    V2ActionButton("Save as note", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("=", style = LauncherTheme.typography.answerValue, color = colors.text2)
                    Text("4,800", style = LauncherTheme.typography.answerValue, color = colors.text)
                }
            }
            V2ResultRow(
                title = "Chrome",
                kind = "Open",
                topHit = true,
                surface = V2ResultSurface.Glass,
                glyph = V2Glyphs.Chrome,
                modifier = Modifier.fillMaxWidth(),
            )
            V2EditBar(
                actions = listOf(
                    V2EditBarAction("Widgets", V2Glyphs.Grid),
                    V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
                    V2EditBarAction("Settings", V2Glyphs.Settings),
                ),
                onAction = {},
                onDone = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Fixture covering the home tiles: brief, folder tiles 2x2 and 1x1, focus, battery, app circles. */
@Composable
fun V2HomeTilesSample() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        val colors = LauncherTheme.colors
        val folderApps: List<@Composable (androidx.compose.ui.graphics.Color) -> Unit> = listOf(
            { tint -> V2Icon(V2Glyphs.Mail, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Calendar, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Note, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Timer, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Globe, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Folder, 17.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Calculator, 17.dp, tint) },
        )
        val smallApps: List<@Composable (androidx.compose.ui.graphics.Color) -> Unit> = listOf(
            { tint -> V2Icon(V2Glyphs.Mail, 13.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Calendar, 13.dp, tint) },
            { tint -> V2Icon(V2Glyphs.Note, 13.dp, tint) },
        )
        Column(
            modifier = Modifier.fillMaxSize().background(colors.bg).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2BriefCard(
                title = "Design review in 15 min",
                detail = "Leave by 12:52 · 8 min walk to Studio",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2FolderTile(apps = folderApps, showMore = true, size = V2FolderSize.TwoByTwo)
                V2FocusTile(title = "Focus", time = "25:00", caption = "Session 2 of 4")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                V2BatteryPill()
                V2AppCircle(
                    label = "Mail",
                    surface = V2AppCircleSurface.Glass,
                    icon = { tint -> V2Icon(V2Glyphs.Mail, 24.dp, tint) },
                )
                V2AppCircle(
                    label = "Calendar",
                    surface = V2AppCircleSurface.Glass,
                    selected = true,
                    icon = { tint -> V2Icon(V2Glyphs.Calendar, 24.dp, tint) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                V2FolderTile(apps = smallApps, showMore = true, size = V2FolderSize.OneByOne)
                V2AppCircle(
                    label = "On glass",
                    surface = V2AppCircleSurface.OnGlass,
                    icon = { tint -> V2Icon(V2Glyphs.Note, 24.dp, tint) },
                )
            }
        }
    }
}

/** Fixture covering the page components: title, group card, segmented controls, dot slider. */
@Composable
fun V2PageComponentsSample() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
        val colors = LauncherTheme.colors
        Column(
            modifier = Modifier.fillMaxSize().background(colors.bg).padding(top = 8.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            V2PageTitle("Appearance", modifier = Modifier.padding(horizontal = 8.dp))
            V2SectionLabelRow("Theme", tone = V2SectionTone.Page, modifier = Modifier.fillMaxWidth())
            V2SegmentedControl(
                options = listOf("Light", "Dark", "System"),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.fillMaxWidth(),
            )
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = "Appearance",
                    subtitle = "Theme, type, icon shape",
                    leading = { V2Icon(V2Glyphs.Palette, 22.dp, colors.text) },
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = "Monochrome icons",
                    subtitle = "Palette, type, icon shape",
                    trailing = V2SettingsTrailing.Switch,
                    checked = true,
                    onCheckedChange = {},
                    leading = { V2Icon(V2Glyphs.Palette, 22.dp, colors.text) },
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = "Icon shape",
                    subtitle = "Palette, type, icon shape",
                    trailing = V2SettingsTrailing.Value,
                    value = "Circle",
                    leading = { V2Icon(V2Glyphs.Settings, 22.dp, colors.text) },
                )
            }
            V2SectionLabelRow("Shape", tone = V2SectionTone.Page, modifier = Modifier.fillMaxWidth())
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2DotSliderRow(
                    title = "Corner radius",
                    valueLabel = "24 DP",
                    value = 10f / 13f,
                    leading = { V2Icon(V2Glyphs.Settings, 22.dp, colors.text) },
                )
                V2SettingsDivider()
                V2DotSliderRow(
                    title = "Text size",
                    valueLabel = "1.0×",
                    value = 6f / 13f,
                    leading = { V2Icon(V2Glyphs.Note, 22.dp, colors.text) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2Switch(checked = false, onCheckedChange = {})
                V2Switch(checked = true, onCheckedChange = {})
                V2SegmentedControl(
                    options = listOf("Personal", "Work"),
                    selectedIndex = 0,
                    onSelect = {},
                    compact = true,
                )
            }
            V2PageCard(Modifier.fillMaxWidth()) {
                Text("Status card", style = LauncherTheme.typography.titleStrong, color = colors.text)
            }
        }
    }
}

@Composable
fun V2AZRailSample() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().background(LauncherTheme.colors.bg).padding(40.dp),
        ) {
            V2AZRail(activeLetter = 'C', showBubble = true)
        }
    }
}
