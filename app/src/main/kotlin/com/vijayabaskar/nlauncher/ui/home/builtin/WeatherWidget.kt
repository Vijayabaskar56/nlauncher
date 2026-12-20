package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/**
 * Placeholder until the weather worker's file replaces this one. Keep the signature: the
 * built-in widget registry calls it with the placed span.
 */
@Composable
fun WeatherWidget(modifier: Modifier, spanW: Int, spanH: Int) {
    WidgetMessage(
        glyph = V2Glyphs.Weather,
        title = stringResource(R.string.builtin_widget_weather),
        hint = stringResource(R.string.builtin_weather_pending),
        modifier = modifier,
    )
}
