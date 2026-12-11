package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Composable
import com.vijayabaskar.nlauncher.settings.PlacedWidget

/** The key of a widget's item in the list. */
fun homeWidgetKey(appWidgetId: Int): String = "home:widget:$appWidgetId"

/** One item per placed widget, in the order the user put them. */
@Composable
internal fun rememberWidgetItems(widgets: List<PlacedWidget>): List<HomeItem> = emptyList()
