package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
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
import com.vijayabaskar.nlauncher.ui.AllAppsSurfaceV2
import com.vijayabaskar.nlauncher.ui.V2FilterChipsRow
import com.vijayabaskar.nlauncher.ui.V2FavouritesCard
import com.vijayabaskar.nlauncher.ui.V2GridApp
import com.vijayabaskar.nlauncher.ui.V2QuickAction
import com.vijayabaskar.nlauncher.ui.V2LetterHeader
import com.vijayabaskar.nlauncher.ui.V2QuickActionsRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2AnswerCard
import com.vijayabaskar.nlauncher.ui.components.V2AnswerFigureRow
import com.vijayabaskar.nlauncher.ui.components.V2CardHead
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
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
            placeholder = "Search",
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
            FixtureRow("18% of 2,450 = 441", subtitle = "18% of 2,450", kind = "Calculator", glyph = V2Glyphs.Calculator)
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
            placeholder = "Search",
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
                meta = "6 matches",
                metaDetail = "best at the bottom",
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

@Composable
private fun EarlierHistoryCardFixture() {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shapes = LauncherTheme.shapes
    V2GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.card,
        contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 6.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("EARLIER TODAY", style = typography.section, color = colors.text2, maxLines = 1)
                Text("TAP TO REUSE", style = typography.section, color = colors.text2, maxLines = 1)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("18% of 2,450", style = typography.eventTime, color = colors.text2, maxLines = 1)
                Text("441", style = typography.titleStrong, color = colors.text, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("1,299 / 3", style = typography.eventTime, color = colors.text2, maxLines = 1)
                Text("433", style = typography.titleStrong, color = colors.text, maxLines = 1)
            }
        }
    }
}

@Composable
fun SearchCalculatorFixture() {
    LaunchTheme {
        val colors = LauncherTheme.colors
        SearchSurfaceV2(
            query = "400 x 12",
            mode = V2AskPillMode.Typing,
            placeholder = "Search",
            actionLabel = "Copy",
            onQueryChange = null,
            bottomMargin = 279.dp,
            keyboard = { V2Keyboard(showNumberRow = true) },
        ) {
            FixtureRow("Calculator", kind = "App", glyph = V2Glyphs.Calculator)
            Spacer(Modifier.height(8.dp))
            EarlierHistoryCardFixture()
            Spacer(Modifier.height(10.dp))
            V2AnswerCard(
                modifier = Modifier.fillMaxWidth(),
                kicker = "Answer",
                trailing = "400 × 12",
                leading = { V2Icon(V2Glyphs.Calculator, 18.dp, colors.text2) },
                actions = {
                    V2ActionButton(
                        label = "Copy",
                        onClick = {},
                        compact = true,
                        leading = { V2Icon(V2Glyphs.Copy, 16.dp, colors.onInverse) },
                    )
                    V2ActionButton("Save as note", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                    V2ActionButton("History", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                },
            ) {
                V2AnswerFigureRow("4,800")
            }
        }
    }
}

@Composable
fun SearchActionFixture() {
    LaunchTheme {
        val colors = LauncherTheme.colors
        val typography = LauncherTheme.typography
        val shapes = LauncherTheme.shapes
        SearchSurfaceV2(
            query = "text maya 10 min late",
            mode = V2AskPillMode.Typing,
            placeholder = "Search",
            actionLabel = "Send",
            onQueryChange = null,
            bottomMargin = 230.dp,
            keyboard = { V2Keyboard() },
        ) {
            V2SectionLabelRow("Related", modifier = Modifier.fillMaxWidth())
            FixtureRow(
                "Maya Rao",
                subtitle = "Mobile · last message yesterday",
                kind = "Contact",
                glyph = V2Glyphs.Contact,
            )
            FixtureRow(
                "1:1 with Maya",
                subtitle = "Today 16:00 · 30 min",
                kind = "Event",
                glyph = V2Glyphs.Calendar,
            )
            Spacer(Modifier.height(8.dp))
            V2GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.card,
                contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    V2CardHead(
                        kicker = "Message",
                        trailing = "Not sent yet",
                        glyph = { V2AiMark() },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).background(colors.glass2, shapes.pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            V2Icon(V2Glyphs.Contact, 17.dp, colors.text)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("Maya Rao", style = typography.titleStrong, color = colors.text, maxLines = 1)
                            Text("Mobile · Messages", style = typography.subtitle, color = colors.text2, maxLines = 1)
                        }
                        Text("FROM “MAYA”", style = typography.section, color = colors.text2, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.glass2, shapes.bubble)
                            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 14.dp),
                    ) {
                        Text(
                            "Running 10 minutes late. Start without me and I’ll catch up.",
                            style = typography.draftBody,
                            color = colors.text,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        V2ActionButton(
                            label = "Send",
                            onClick = {},
                            compact = true,
                            leading = { V2Icon(V2Glyphs.Send, 16.dp, colors.onInverse) },
                        )
                        V2ActionButton("Edit", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                        V2ActionButton("WhatsApp instead", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTagsFixture() {
    LaunchTheme {
        val apps = listOf(
            V2GridApp("Phone", V2Glyphs.Phone),
            V2GridApp("Messages", V2Glyphs.Message),
            V2GridApp("Browser", V2Glyphs.Globe),
            V2GridApp("Camera", V2Glyphs.Camera),
            V2GridApp("Mail", V2Glyphs.Mail),
            V2GridApp("Calendar", V2Glyphs.Calendar),
            V2GridApp("Notes", V2Glyphs.Note),
            V2GridApp("Music", V2Glyphs.Music),
            V2GridApp("Clock", V2Glyphs.Clock),
            V2GridApp("Files", V2Glyphs.Folder),
            V2GridApp("Calculator", V2Glyphs.Calculator),
            V2GridApp("Contacts", V2Glyphs.Contact),
            V2GridApp("Weather", V2Glyphs.Weather),
            V2GridApp("Maps", V2Glyphs.Map),
            V2GridApp("Settings", V2Glyphs.Settings),
            V2GridApp("Podcasts", V2Glyphs.Podcasts),
            V2GridApp("Gallery", V2Glyphs.Gallery),
            V2GridApp("Drive", V2Glyphs.Cloud),
            V2GridApp("Keep", V2Glyphs.Lightbulb),
            V2GridApp("Store", V2Glyphs.Store),
        )
        SearchSurfaceV2(
            query = "",
            mode = V2AskPillMode.Idle,
            placeholder = "Search apps, actions, tags",
            actionLabel = null,
            onQueryChange = null,
            bottomMargin = 230.dp,
            keyboard = { V2Keyboard() },
        ) {
            V2QuickActionsRow(
                listOf(
                    V2QuickAction("Note", V2Glyphs.Note),
                    V2QuickAction("Scan", V2Glyphs.Scan),
                    V2QuickAction("Timer", V2Glyphs.Timer),
                    V2QuickAction("Record", V2Glyphs.Mic),
                ),
            )
            Spacer(Modifier.height(12.dp))
            V2FavouritesCard(kicker = "Favourites · 20 apps", apps = apps)
            Spacer(Modifier.height(10.dp))
            V2FilterChipsRow(
                labels = listOf("Favourites", "Work", "Games", "Media"),
                selectedIndex = 0,
                onSelect = {},
                onEdit = {},
                editDescription = "Edit tags",
            )
        }
    }
}

@Composable
fun AllAppsFixture() {
    LaunchTheme {
        val colors = LauncherTheme.colors
        val shapes = LauncherTheme.shapes
        AllAppsSurfaceV2(
            title = "All apps",
            countLabel = "64 apps",
            placeholder = "Search apps",
            bottomMargin = 26.dp,
            bottomBar = {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 11.dp)
                        .size(width = 108.dp, height = 4.dp)
                        .background(colors.text3, shapes.pill),
                )
            },
            chips = {
                V2FilterChipsRow(
                    labels = listOf("All", "Work", "Games", "Media"),
                    selectedIndex = 0,
                    onSelect = {},
                    onEdit = {},
                    editDescription = "Edit tags",
                )
            },
            rail = {
                V2AZRail(
                    activeLetter = 'C',
                    showBubble = true,
                    onSelect = {},
                )
            },
        ) {
            V2LetterHeader("A")
            FixtureRow("Authenticator", glyph = V2Glyphs.ShieldCheck)
            V2LetterHeader("B")
            FixtureRow("Bank", glyph = V2Glyphs.Bank)
            FixtureRow("Books", glyph = V2Glyphs.Book)
            V2LetterHeader("C")
            FixtureRow("Calculator", glyph = V2Glyphs.Calculator)
            FixtureRow("Calendar", glyph = V2Glyphs.Calendar)
            FixtureRow("Camera", glyph = V2Glyphs.Camera)
            FixtureRow("Chrome", glyph = V2Glyphs.Chrome)
            FixtureRow("Clock", glyph = V2Glyphs.Clock)
            FixtureRow("Contacts", glyph = V2Glyphs.Contact)
            V2LetterHeader("D")
            FixtureRow("Documents", glyph = V2Glyphs.Folder)
        }
    }
}
