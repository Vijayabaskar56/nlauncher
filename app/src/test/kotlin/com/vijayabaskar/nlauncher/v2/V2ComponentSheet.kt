package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2DotBar
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Keyboard
import com.vijayabaskar.nlauncher.ui.components.V2ResultRow
import com.vijayabaskar.nlauncher.ui.components.V2ResultSurface
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.components.V2Switch

/** The Components v2 board at 1700 x 937, laid out at the node dump's coordinates. */
@Composable
fun V2ComponentSheet() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
        val colors = LauncherTheme.colors
        val typography = LauncherTheme.typography
        Box(Modifier.fillMaxSize().background(colors.bg)) {
            Column(
                modifier = Modifier.offset(x = 64.dp, y = 64.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("V2 · SEARCH-FIRST, AI-NATIVE", style = typography.section, color = colors.text3)
                Text("Components v2", style = typography.displayTitle, color = colors.text)
            }

            Row(
                modifier = Modifier.offset(x = 64.dp, y = 199.dp),
                horizontalArrangement = Arrangement.spacedBy(56.dp),
                verticalAlignment = Alignment.Top,
            ) {
                V2StatusBar(modifier = Modifier.width(412.dp))
                V2AiMark()
                Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    V2AskPill(
                        modifier = Modifier.fillMaxWidth(),
                        mode = V2AskPillMode.Idle,
                        placeholder = "Search or ask",
                    )
                    V2AskPill(
                        modifier = Modifier.fillMaxWidth(),
                        mode = V2AskPillMode.Typing,
                        query = "ch",
                        actionLabel = "OPEN CHROME",
                    )
                }
                V2Keyboard(Modifier.width(412.dp))
            }

            Row(
                modifier = Modifier.offset(x = 64.dp, y = 485.dp),
                horizontalArrangement = Arrangement.spacedBy(56.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    V2ResultRow(
                        title = "Chromecast",
                        subtitle = "Setting",
                        kind = "Setting",
                        glyph = V2Glyphs.Chromecast,
                        surface = V2ResultSurface.Solid,
                        metaColor = colors.text3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    V2ResultRow(
                        title = "Chrome",
                        kind = "Open",
                        glyph = V2Glyphs.Chrome,
                        topHit = true,
                        surface = V2ResultSurface.Solid,
                        showHint = true,
                        metaColor = colors.text3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                V2AppCircle(
                    label = "Mail",
                    surface = V2AppCircleSurface.Solid,
                    icon = { tint -> V2Icon(V2Glyphs.Mail, 24.dp, tint) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    V2Chip("Shortcuts")
                    V2Chip("Apps", selected = true)
                }
            }

            Row(
                modifier = Modifier.offset(x = 64.dp, y = 665.dp),
                horizontalArrangement = Arrangement.spacedBy(56.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    V2Switch(checked = false, onCheckedChange = {})
                    V2Switch(checked = true, onCheckedChange = {})
                }
                Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    V2SettingsRow(
                        title = "Appearance",
                        subtitle = "Palette, type, icon shape",
                        leading = { V2Icon(V2Glyphs.Palette, 22.dp, colors.text) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    V2SettingsRow(
                        title = "Appearance",
                        subtitle = "Palette, type, icon shape",
                        trailing = V2SettingsTrailing.Switch,
                        checked = true,
                        onCheckedChange = {},
                        leading = { V2Icon(V2Glyphs.Palette, 22.dp, colors.text) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    V2SettingsRow(
                        title = "Appearance",
                        subtitle = "Palette, type, icon shape",
                        trailing = V2SettingsTrailing.Value,
                        value = "Dark",
                        leading = { V2Icon(V2Glyphs.Palette, 22.dp, colors.text) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                V2DotBar(filled = 17, modifier = Modifier.width(200.dp))
            }
        }
    }
}
