package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/** The icon of a setting's row: a line glyph on a plate, drawn in theme colours so it needs no loading. */
@Composable
internal fun SettingRowIcon(setting: SettingDestination, size: Dp, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(LauncherTheme.shapes.chip)
            .background(colors.backgroundSecondary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = LauncherGlyphs.Settings,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(GlyphSize),
        )
    }
}
