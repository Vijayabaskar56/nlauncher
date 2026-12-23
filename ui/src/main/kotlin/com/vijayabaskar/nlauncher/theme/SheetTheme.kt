package com.vijayabaskar.nlauncher.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

/** How far a card in a dark sheet leans from the sheet's ground toward `tile2`. */
private const val SheetCardMix = 0.6f

/** How far a plate on such a card leans from `tile2` toward `tile3`. */
private const val SheetNestedMix = 0.5f

/**
 * These colours for what lies in a sheet or dialog: a ground with cards on it, like a page. In light
 * mode that is the page itself, grey with white cards. A dark page is black, which would not stand out
 * from what a sheet covers, so there every tone moves one step up.
 */
fun LauncherColors.inSheet(): LauncherColors = if (!isDark) {
    this
} else {
    copy(
        bg = tile,
        tile = mixSrgb(tile, tile2, SheetCardMix),
        tile2 = mixSrgb(tile2, tile3, SheetNestedMix),
    )
}

/**
 * The theme inside a sheet or dialog. Its parts are a page's: `bg` is the ground, `tile` a card and
 * `tile2` what lies on a card, whichever surface it opened over.
 */
@Composable
fun V2SheetTheme(content: @Composable () -> Unit) {
    val tokens = LocalLauncherTokens.current
    val inSheet = remember(tokens) { tokens.copy(colors = tokens.colors.inSheet(), surface = V2Surface.Page) }
    CompositionLocalProvider(LocalLauncherTokens provides inSheet, content = content)
}
