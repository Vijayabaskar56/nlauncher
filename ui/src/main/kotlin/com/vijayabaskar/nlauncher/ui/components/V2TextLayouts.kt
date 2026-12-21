package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Text layouts shared by Search's result rows and A-Z rail. Every row repeats its kind
 * ("Application") and separator, the rail draws the same letters each time the browse view
 * returns, and typing back over a query shows titles laid out a keystroke ago, so one cache spares
 * most of their text measuring. Null outside Search; a component then keeps its own.
 */
val LocalV2TextLayouts = staticCompositionLocalOf<TextMeasurer?> { null }

/** Enough for a screen of rows in both lists, the rail's letters and the rows of the last few queries. */
private const val SharedTextLayouts = 160

@Composable
fun rememberV2TextLayouts(): TextMeasurer = rememberTextMeasurer(cacheSize = SharedTextLayouts)

/** [LocalV2TextLayouts], or a cache of [cacheSize] for this component alone outside Search. */
@Composable
fun currentV2TextLayouts(cacheSize: Int): TextMeasurer =
    LocalV2TextLayouts.current ?: rememberTextMeasurer(cacheSize = cacheSize)
