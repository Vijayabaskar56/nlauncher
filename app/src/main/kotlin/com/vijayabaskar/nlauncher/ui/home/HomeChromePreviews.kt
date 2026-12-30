package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon

private val PreviewWallpaper = Color(0xFF15161C)

@Composable
private fun ChromePreviewFrame(mode: ThemeMode, content: @Composable BoxScope.() -> Unit) {
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Launcher) {
        Box(modifier = Modifier.fillMaxSize().background(PreviewWallpaper)) { content() }
    }
}

@Preview(name = "Home chrome: popup, dark", widthDp = 411, heightDp = 520)
@Composable
private fun ItemPopupPreview() = ChromePreviewFrame(ThemeMode.Dark) {
    Box(
        modifier = Modifier
            .offset(x = 180.dp, y = 300.dp)
            .size(width = 64.dp, height = 64.dp)
            .clip(CircleShape)
            .background(LauncherTheme.colors.tile),
    )
    HomeItemPopup(
        title = "Chrome",
        itemBounds = with(LocalDensity.current) { Rect(180.dp.toPx(), 300.dp.toPx(), 244.dp.toPx(), 364.dp.toPx()) },
        actions = listOf(
            HomePopupAction("App info", V2Glyphs.Info) {},
            HomePopupAction("Edit", V2Glyphs.Edit) {},
            HomePopupAction("Remove", V2Glyphs.CircleMinus) {},
        ),
        shortcuts = listOf(
            HomePopupAction("New tab", V2Glyphs.Shortcut) {},
            HomePopupAction("Incognito tab", V2Glyphs.Shortcut) {},
        ),
        onDismiss = {},
        motion = PopMotion(initialOpen = true),
    )
}

@Preview(name = "Home chrome: edit dock, dark", widthDp = 411, heightDp = 120)
@Composable
private fun EditDockPreview() = ChromePreviewFrame(ThemeMode.Dark) {
    HomeEditDock(
        actions = listOf(
            V2EditBarAction("Widgets", V2Glyphs.Grid),
            V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
            V2EditBarAction("Settings", V2Glyphs.Settings),
        ),
        onAction = {},
        onDone = {},
        doneLabel = "Done",
        modifier = Modifier
            .align(Alignment.Center)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    )
}

@Preview(name = "Home chrome: edit dock, compact light", widthDp = 360, heightDp = 120)
@Composable
private fun EditDockCompactPreview() = ChromePreviewFrame(ThemeMode.Light) {
    HomeEditDock(
        actions = listOf(
            V2EditBarAction("Widgets", V2Glyphs.Grid),
            V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
            V2EditBarAction("Settings", V2Glyphs.Settings),
        ),
        onAction = {},
        onDone = {},
        doneLabel = "Done",
        modifier = Modifier
            .align(Alignment.Center)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    )
}

@Preview(name = "Home chrome: drag states, dark", widthDp = 411, heightDp = 300)
@Composable
private fun DragStatesPreview() = ChromePreviewFrame(ThemeMode.Dark) {
    Row(
        modifier = Modifier.padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Origin placeholder of a lifted tile.
        OriginPlaceholder(shape = CircleShape, modifier = Modifier.size(60.dp))
        // Drop preview of a 1x1 and a 2x1 target.
        DropCellPreview(shape = LauncherTheme.shapes.widget, modifier = Modifier.size(80.dp, 96.dp))
        DropCellPreview(shape = LauncherTheme.shapes.widget, modifier = Modifier.size(176.dp, 96.dp))
    }
    Column(modifier = Modifier.align(Alignment.BottomStart).padding(24.dp)) {
        // An app tile with its attached remove badge, as edit mode draws it.
        Box {
            V2AppCircle(
                surface = V2AppCircleSurface.Glass,
                size = 60.dp,
                iconSize = 24.dp,
                icon = { tint -> V2Icon(V2Glyphs.Globe, 24.dp, tint) },
            )
            val badge = tileRemoveBadge(isCircle = true, shapeSize = 60.dp)
            V2RemoveBadge(itemLabel = "Chrome", onClick = {}, hitSize = badge.hitSize, modifier = Modifier.offset(x = badge.offset, y = badge.offset))
        }
    }
    Box(modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).size(176.dp, 120.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(LauncherTheme.shapes.widget)
                .background(LauncherTheme.colors.tile),
        )
        EditWidgetFrame(Modifier.fillMaxSize())
        val widgetBadge = widgetRemoveBadge(width = 176.dp, height = 120.dp)
        V2RemoveBadge(itemLabel = "Chrome", onClick = {}, hitSize = widgetBadge.hitSize, modifier = Modifier.offset(x = widgetBadge.offset, y = widgetBadge.offset))
    }
}

@Preview(name = "Home chrome: undo, dark", widthDp = 411, heightDp = 100)
@Composable
private fun UndoPreview() = ChromePreviewFrame(ThemeMode.Dark) {
    HomeMessagePill(
        message = "Removed AirSync",
        actionLabel = "Undo",
        modifier = Modifier.align(Alignment.TopCenter),
    )
}

@Preview(name = "Home chrome: notice, dark", widthDp = 411, heightDp = 100)
@Composable
private fun NoticePreview() = ChromePreviewFrame(ThemeMode.Dark) {
    HomeMessagePill(message = "Added to Home", modifier = Modifier.align(Alignment.TopCenter))
}
