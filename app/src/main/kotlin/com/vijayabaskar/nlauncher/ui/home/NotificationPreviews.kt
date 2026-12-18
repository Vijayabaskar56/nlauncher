package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

private const val PREVIEW_WIDTH_DP = 411
private val PreviewSpacing = V2Spacing.pageMargin

@Composable
private fun PreviewPanel(mode: ThemeMode, content: @Composable () -> Unit) {
    NLauncherTheme(ThemeSettings(mode = mode)) {
        Box(modifier = Modifier.fillMaxWidth().background(LauncherTheme.colors.background).padding(V2Spacing.stackGap)) {
            content()
        }
    }
}

@Composable
private fun MediaCards() {
    Column(verticalArrangement = Arrangement.spacedBy(PreviewSpacing)) {
        MediaCard(
            title = "A made-up song with a title long enough to cut off",
            subtitle = "Example Artist",
            artwork = null,
            isPlaying = true,
            controls = MediaControls(previous = true, playPause = true, next = true),
            openLabel = "Open Player",
            onOpen = {},
            onCommand = {},
        )
        MediaCard(
            title = "Paused podcast",
            subtitle = null,
            artwork = null,
            isPlaying = false,
            controls = MediaControls(playPause = true),
            openLabel = "Open Player",
            onOpen = {},
            onCommand = {},
        )
    }
}

@Preview(name = "Media card, dark", widthDp = PREVIEW_WIDTH_DP)
@Composable
private fun MediaCardDarkPreview() = PreviewPanel(ThemeMode.Dark) { MediaCards() }

@Preview(name = "Media card, light", widthDp = PREVIEW_WIDTH_DP)
@Composable
private fun MediaCardLightPreview() = PreviewPanel(ThemeMode.Light) { MediaCards() }

@Composable
private fun BadgedIcons() {
    Row(horizontalArrangement = Arrangement.spacedBy(PreviewSpacing), modifier = Modifier.padding(PreviewSpacing)) {
        listOf(0, 1, 9, 42).forEach { count ->
            Box {
                Box(
                    modifier = Modifier
                        .size(LauncherTheme.metrics.rowIconSize)
                        .clip(LauncherTheme.shapes.chip)
                        .background(LauncherTheme.colors.tile2),
                )
                IconBadge(count = count, modifier = Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Preview(name = "Badges, dark")
@Composable
private fun BadgeDarkPreview() = PreviewPanel(ThemeMode.Dark) { BadgedIcons() }

@Preview(name = "Badges, light")
@Composable
private fun BadgeLightPreview() = PreviewPanel(ThemeMode.Light) { BadgedIcons() }
