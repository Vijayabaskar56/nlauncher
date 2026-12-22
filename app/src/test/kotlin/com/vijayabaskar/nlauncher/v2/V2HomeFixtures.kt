package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2BatteryPill
import com.vijayabaskar.nlauncher.ui.components.V2BriefCard
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2EditBar
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2FocusTile
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill
import com.vijayabaskar.nlauncher.ui.components.V2PageDots
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import com.vijayabaskar.nlauncher.ui.home.V2RemoveBadge
import com.vijayabaskar.nlauncher.ui.home.sampleRemoveBadgeOffset
import com.vijayabaskar.nlauncher.ui.home.V2ResizeHandle
import com.vijayabaskar.nlauncher.ui.home.V2SelectedTileFrame

/** The sample wallpaper and its dim, drawn inside the fixture so menus can blur all of it. */
@Composable
internal fun FixtureWallpaper() {
    val light = LocalLightWallpaper.current
    val mixed = LocalMixedWallpaper.current
    val bitmap: ImageBitmap? = remember(light, mixed) { fixtureWallpaper(light, mixed)?.asImageBitmap() }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
    Box(Modifier.fillMaxSize().background(LauncherTheme.colors.wallpaperDim))
}

@Composable
private fun V2HomeFixtureRoot(content: @Composable BoxScope.() -> Unit) {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Box(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
private fun At(
    x: Dp,
    y: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(Modifier.offset(x = x, y = y).then(modifier), content = content)
}

@Composable
private fun FixtureStatusBar() {
    V2StatusBar(modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FixtureGestureBar() {
    Box(
        Modifier
            .offset(x = 152.dp, y = 900.dp)
            .size(width = 108.dp, height = 4.dp)
            .background(LauncherTheme.colors.text3, CircleShape),
    )
}

@Composable
private fun GlassGlyphCircle(x: Dp, y: Dp, glyph: ImageVector) {
    V2GlassCard(
        modifier = Modifier.offset(x = x, y = y).size(64.dp),
        shape = LauncherTheme.shapes.pill,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            V2Icon(glyph, 27.dp, LauncherTheme.colors.text)
        }
    }
}

@Composable
private fun SuggestedHeader(y: Dp, reason: String, dimmed: Boolean, x: Dp = 24.dp) {
    val colors = LauncherTheme.colors
    var rowModifier = Modifier.offset(x = x, y = y).width(364.dp)
    if (dimmed) rowModifier = rowModifier.graphicsLayer { alpha = 0.35f }
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("SUGGESTED NOW", style = LauncherTheme.typography.section, color = colors.text2, maxLines = 1)
        Text(reason, style = LauncherTheme.typography.section, color = colors.text2, maxLines = 1)
    }
}

@Composable
private fun DockRow(y: Dp, dimmed: Boolean) {
    var rowModifier = Modifier.offset(x = 24.dp, y = y).width(364.dp)
    if (dimmed) rowModifier = rowModifier.graphicsLayer { alpha = 0.35f }
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val apps = listOf(
            "Maps" to V2Glyphs.Map,
            "Calendar" to V2Glyphs.Calendar,
            "Notes" to V2Glyphs.Note,
            "Camera" to V2Glyphs.Camera,
        )
        for ((label, glyph) in apps) {
            V2AppCircle(
                label = label,
                surface = V2AppCircleSurface.Glass,
                size = 64.dp,
                iconSize = 24.dp,
                icon = { tint -> V2Icon(glyph, 24.dp, tint) },
            )
        }
    }
}

@Composable
private fun FolderTileGlass() {
    val apps: List<@Composable (Color) -> Unit> = listOf(
        { tint -> V2Icon(V2Glyphs.Mail, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Calendar, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Note, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Music, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Map, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Timer, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Folder, 17.dp, tint) },
        { tint -> V2Icon(V2Glyphs.Calculator, 17.dp, tint) },
    )
    V2FolderTile(apps = apps, size = V2FolderSize.TwoByTwo, showMore = true)
}

/** The design frame's clock: Thursday 17 December at 12:45. */
internal val FixtureClock = ClockModel(
    time = "12:45",
    hour = 12,
    minute = 45,
    shortDate = "THU 17 DEC",
    weekday = "Thursday",
    dayMonth = "17 December",
    alarm = "7:00",
    description = "12:45, Thursday 17 December",
)

/** The home surface as the design's reference frame lays it out. */
@Composable
private fun HomeSurfaceContent() {
    FixtureStatusBar()
    At(24.dp, 46.dp, Modifier.width(364.dp)) {
        HomeClockFace(face = ClockFace.DotDigital, model = FixtureClock, rowHeight = 120.dp)
    }
    At(24.dp, 178.dp, Modifier.width(364.dp)) {
        V2BriefCard(
            title = "Design review in 15 min",
            detail = "Leave by 12:52 · 8 min walk to Studio",
            actionIcon = { tint -> V2Icon(V2Glyphs.Walk, 17.dp, tint) },
        )
    }
    At(24.dp, 262.dp) { FolderTileGlass() }
    At(212.dp, 262.dp) {
        V2FocusTile(title = "Focus", time = "25:00", caption = "Session 2 of 4")
    }
    At(24.dp, 450.dp) { V2BatteryPill(percent = 85, filled = 17, count = 20) }
    GlassGlyphCircle(221.dp, 459.dp, V2Glyphs.Gallery)
    GlassGlyphCircle(315.dp, 459.dp, V2Glyphs.Flashlight)
    At(0.dp, 612.dp, Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            V2PageDots(count = 3, activeIndex = 0)
        }
    }
    SuggestedHeader(y = 698.dp, reason = "BEFORE A MEETING", dimmed = false)
    DockRow(y = 724.dp, dimmed = false)
    At(24.dp, 829.dp, Modifier.width(364.dp)) {
        V2AskPill(
            modifier = Modifier.fillMaxWidth(),
            mode = V2AskPillMode.Resting,
            placeholder = "Search",
        )
    }
    FixtureGestureBar()
}

/** Home: the clock, brief, tiles, dots, dock and bottom search pill over the wallpaper. */
@Composable
fun V2HomeFixture() {
    V2HomeFixtureRoot {
        FixtureWallpaper()
        HomeSurfaceContent()
    }
}

/** Home - Clock: an empty later page with only its dots and the search pill. */
@Composable
fun V2HomeClockFixture() {
    V2HomeFixtureRoot {
        FixtureWallpaper()
        FixtureStatusBar()
        At(0.dp, 809.dp, Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                V2PageDots(count = 3, activeIndex = 1)
            }
        }
        At(24.dp, 829.dp, Modifier.width(364.dp)) {
            V2AskPill(
                modifier = Modifier.fillMaxWidth(),
                mode = V2AskPillMode.Resting,
                placeholder = "Search",
            )
        }
        FixtureGestureBar()
    }
}

/** Home - Edit: dimmed header and dock, remove badges, selected tile frame and the edit bar. */
@Composable
fun V2HomeEditFixture() {
    V2HomeFixtureRoot {
        FixtureWallpaper()
        FixtureStatusBar()
        At(24.dp, 46.dp, Modifier.width(364.dp)) {
            HomeClockFace(
                face = ClockFace.DotDigital,
                model = FixtureClock,
                rowHeight = 120.dp,
                editFraction = { 1f },
            )
        }
        At(24.dp, 178.dp, Modifier.width(364.dp).graphicsLayer { alpha = 0.35f }) {
            V2BriefCard(
                title = "Design review in 15 min",
                detail = "Leave by 12:52 · 8 min walk to Studio",
                actionIcon = { tint -> V2Icon(V2Glyphs.Walk, 17.dp, tint) },
            )
        }
        At(24.dp, 262.dp) {
            Box {
                FolderTileGlass()
                V2RemoveBadge(
                    onClick = {},
                    modifier = Modifier.align(Alignment.TopStart).offset(x = sampleRemoveBadgeOffset(6.dp), y = sampleRemoveBadgeOffset(6.dp)),
                )
            }
        }
        At(212.dp, 262.dp) {
            Box {
                V2FocusTile(title = "Focus", time = "25:00", caption = "Session 2 of 4")
                V2SelectedTileFrame(Modifier.size(176.dp))
                V2RemoveBadge(
                    onClick = {},
                    modifier = Modifier.align(Alignment.TopStart).offset(x = sampleRemoveBadgeOffset(6.dp), y = sampleRemoveBadgeOffset(6.dp)),
                )
                V2ResizeHandle(
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 6.dp),
                )
            }
        }
        At(24.dp, 450.dp) {
            Box {
                V2BatteryPill(percent = 85, filled = 17, count = 20)
                V2RemoveBadge(
                    onClick = {},
                    modifier = Modifier.align(Alignment.TopStart).offset(x = sampleRemoveBadgeOffset(6.dp), y = sampleRemoveBadgeOffset(6.dp)),
                )
            }
        }
        At(221.dp, 459.dp) {
            Box {
                V2GlassCard(
                    modifier = Modifier.size(64.dp),
                    shape = LauncherTheme.shapes.pill,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        V2Icon(V2Glyphs.Gallery, 27.dp, LauncherTheme.colors.text)
                    }
                }
                V2RemoveBadge(
                    onClick = {},
                    modifier = Modifier.align(Alignment.TopStart).offset(x = sampleRemoveBadgeOffset(6.dp), y = sampleRemoveBadgeOffset(6.dp)),
                )
            }
        }
        At(315.dp, 459.dp) {
            Box {
                V2GlassCard(
                    modifier = Modifier.size(64.dp),
                    shape = LauncherTheme.shapes.pill,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        V2Icon(V2Glyphs.Flashlight, 27.dp, LauncherTheme.colors.text)
                    }
                }
                V2RemoveBadge(
                    onClick = {},
                    modifier = Modifier.align(Alignment.TopStart).offset(x = sampleRemoveBadgeOffset(6.dp), y = sampleRemoveBadgeOffset(6.dp)),
                )
            }
        }
        At(0.dp, 610.dp, Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                V2PageDots(count = 3, activeIndex = 0)
            }
        }
        SuggestedHeader(y = 694.dp, reason = "LOCKED · ASSISTANT FILLS THIS", dimmed = true)
        DockRow(y = 720.dp, dimmed = true)
        At(24.dp, 825.dp, Modifier.width(364.dp)) {
            V2EditBar(
                actions = listOf(
                    V2EditBarAction("Widgets", V2Glyphs.Grid),
                    V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
                    V2EditBarAction("Settings", V2Glyphs.Settings),
                ),
                onAction = {},
                onDone = {},
            )
        }
        FixtureGestureBar()
    }
}

/** Home - Long press: the app menu pills and lifted tile over the blurred, dimmed home. */
@Composable
fun V2HomeLongPressFixture() {
    V2HomeFixtureRoot {
        Box(Modifier.fillMaxSize().blur(22.dp)) {
            FixtureWallpaper()
            HomeSurfaceContent()
        }
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.scrimGlass))
        Column(
            modifier = Modifier.offset(x = 24.dp, y = 416.dp).width(300.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V2MenuItemPill(
                label = "Why is this here?",
                note = "13:00 STUDIO",
                leading = { V2AiMark() },
                leadingSize = 18.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            V2MenuItemPill(
                label = "Remove from suggestions",
                leading = { V2Icon(V2Glyphs.CircleMinus, 20.dp, LauncherTheme.colors.text) },
                modifier = Modifier.fillMaxWidth(),
            )
            V2MenuItemPill(
                label = "App info",
                leading = { V2Icon(V2Glyphs.Info, 20.dp, LauncherTheme.colors.text) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            V2MenuItemPill(
                label = "Search nearby",
                leading = { V2Icon(V2Glyphs.Search, 20.dp, LauncherTheme.colors.text) },
                modifier = Modifier.fillMaxWidth(),
            )
            V2MenuItemPill(
                label = "Navigate to Studio",
                note = "8 MIN",
                highlighted = true,
                leading = { V2Icon(V2Glyphs.Navigation, 20.dp, LauncherTheme.colors.text) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        V2AppCircle(
            label = "Maps",
            surface = V2AppCircleSurface.Glass,
            selected = true,
            modifier = Modifier.offset(x = 24.dp, y = 724.dp),
            icon = { tint -> V2Icon(V2Glyphs.Map, 24.dp, tint) },
        )
    }
}

/** Folder - Open: the folder card over the blurred home, with its hint pill. */
@Composable
fun V2FolderOpenFixture() {
    V2HomeFixtureRoot {
        Box(Modifier.fillMaxSize().blur(22.dp)) {
            FixtureWallpaper()
            HomeSurfaceContent()
        }
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.scrimGlass))
        FolderCardFixture()
        FolderHintFixture()
    }
}

@Composable
private fun FolderCardFixture() {
    val colors = LauncherTheme.colors
    val apps = listOf(
        "Mail" to V2Glyphs.Mail,
        "Calendar" to V2Glyphs.Calendar,
        "Notes" to V2Glyphs.Note,
        "Drive" to V2Glyphs.Cloud,
        "Docs" to V2Glyphs.Document,
        "Sheets" to V2Glyphs.Sheet,
        "Slack" to V2Glyphs.Chat,
        "Zoom" to V2Glyphs.Video,
        "Maps" to V2Glyphs.Map,
        "Keep" to V2Glyphs.Bulb,
    )
    V2GlassCard(
        modifier = Modifier.offset(x = 16.dp, y = 285.dp).width(380.dp),
        shape = LauncherTheme.shapes.widget,
        contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Work", style = LauncherTheme.typography.folderTitle, color = colors.text, maxLines = 1)
                V2Icon(V2Glyphs.Edit, 18.dp, colors.text2)
                Spacer(Modifier.weight(1f))
                Text("10 APPS", style = LauncherTheme.typography.section, color = colors.text2, maxLines = 1)
            }
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                for (row in apps.chunked(4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        for (column in 0 until 4) {
                            val entry = row.getOrNull(column)
                            if (entry == null) {
                                Spacer(Modifier.width(72.dp))
                            } else {
                                V2AppCircle(
                                    label = entry.first,
                                    surface = V2AppCircleSurface.OnGlass,
                                    size = 64.dp,
                                    iconSize = 24.dp,
                                    icon = { tint -> V2Icon(entry.second, 24.dp, tint) },
                                )
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                V2Chip(label = "Rename")
                V2Chip(label = "Resize 1×1 / 2×2")
                V2Chip(
                    label = "Add apps",
                    leading = { V2Icon(V2Glyphs.Plus, 16.dp, colors.text2) },
                )
            }
        }
    }
}

@Composable
private fun FolderHintFixture() {
    val colors = LauncherTheme.colors
    V2GlassCard(
        modifier = Modifier.offset(x = 16.dp, y = 763.dp).width(380.dp).height(52.dp),
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(start = 18.dp, end = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2AiMark()
            Text(
                text = "Docs and Sheets are usually opened together",
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                modifier = Modifier.weight(1f),
            )
            V2Chip(
                label = "Pair",
                leading = { V2Icon(V2Glyphs.Check, 16.dp, colors.text2) },
            )
        }
    }
}
