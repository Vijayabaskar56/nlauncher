package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.SearchSurfaceV2
import com.vijayabaskar.nlauncher.ui.V2QuickAction
import com.vijayabaskar.nlauncher.ui.V2QuickActionsRow
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Keyboard
import com.vijayabaskar.nlauncher.ui.components.V2ResultRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow

@Composable
private fun LaunchTheme(content: @Composable () -> Unit) {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher, content = content)
}

@Composable
private fun FixtureRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    kind: String? = null,
    glyph: ImageVector? = null,
    mark: Boolean = false,
    topHit: Boolean = false,
) {
    val colors = LauncherTheme.colors
    V2ResultRow(
        title = title,
        subtitle = subtitle,
        kind = kind,
        topHit = topHit,
        glyph = null,
        leading = when {
            mark -> { { V2AiMark() } }
            glyph != null -> { { V2Icon(glyph, 20.dp, colors.text) } }
            else -> null
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SearchEmptyFixture() {
    LaunchTheme {
        SearchSurfaceV2(
            query = "",
            mode = V2AskPillMode.Idle,
            placeholder = "Search or ask",
            actionLabel = null,
            onQueryChange = null,
            bottomMargin = 230.dp,
            keyboard = { V2Keyboard() },
        ) {
            V2SectionLabelRow("Try asking", meta = "For right now", modifier = Modifier.fillMaxWidth())
            FixtureRow("How long to walk to Studio?", subtitle = "Design review starts at 13:00", kind = "Setting", mark = true)
            FixtureRow("Move my 1:1 to tomorrow", subtitle = "With Maya · today 16:00", kind = "Setting", mark = true)
            FixtureRow("Summarise unread messages", subtitle = "7 unread in 3 chats", kind = "Setting", mark = true)
            V2SectionLabelRow("Continue", modifier = Modifier.fillMaxWidth())
            FixtureRow("Wi-Fi", subtitle = "Network and internet", kind = "Setting", glyph = V2Glyphs.Wifi)
            FixtureRow("18% of 2,450 = 441", subtitle = "Setting", kind = "Calc", glyph = V2Glyphs.Calculator)
            V2SectionLabelRow("Suggested now", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            V2QuickActionsRow(
                listOf(
                    V2QuickAction("Maps", V2Glyphs.Map),
                    V2QuickAction("Calendar", V2Glyphs.Calendar),
                    V2QuickAction("Notes", V2Glyphs.Note),
                    V2QuickAction("Camera", V2Glyphs.Camera),
                ),
            )
        }
    }
}

@Composable
fun SearchResultsFixture() {
    LaunchTheme {
        SearchSurfaceV2(
            query = "ch",
            mode = V2AskPillMode.Typing,
            placeholder = "Search or ask",
            actionLabel = "Open Chrome",
            onQueryChange = null,
            bottomMargin = 230.dp,
            keyboard = { V2Keyboard() },
        ) {
            V2SectionLabelRow("Ask", modifier = Modifier.fillMaxWidth())
            FixtureRow(
                "Ask “ch”",
                subtitle = "Answered on this phone",
                kind = "Assistant",
                mark = true,
            )
            FixtureRow(
                "Search the web for “ch”",
                kind = "Web",
                glyph = V2Glyphs.Search,
            )
            V2SectionLabelRow(
                "Results",
                meta = "6 matches · best at the bottom",
                modifier = Modifier.fillMaxWidth(),
            )
            FixtureRow("Charging", subtitle = "Battery", kind = "Setting", glyph = V2Glyphs.Charging)
            FixtureRow("New incognito tab", subtitle = "Chrome", kind = "Shortcut", glyph = V2Glyphs.Incognito)
            FixtureRow("Chromecast", subtitle = "Connected devices", kind = "Setting", glyph = V2Glyphs.Chromecast)
            FixtureRow(
                "Chloe Martin",
                subtitle = "Mobile · last called Tuesday",
                kind = "Contact",
                glyph = V2Glyphs.Contact,
            )
            FixtureRow("Chess", kind = "App", glyph = V2Glyphs.Chess)
            FixtureRow("Chrome", glyph = V2Glyphs.Chrome, topHit = true)
        }
    }
}
