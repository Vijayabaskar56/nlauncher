package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/** Every design value a screen may use. Screens read these through [LauncherTheme], never a raw value. */
@Immutable
data class LauncherTokens(
    val colors: LauncherColors,
    val shapes: LauncherShapes,
    val typography: LauncherTypography,
    val metrics: LauncherMetrics,
)

@Immutable
data class LauncherColors(
    /** The launcher panel over the wallpaper. The background opacity setting is already applied. */
    val background: Color,
    /** Opaque surfaces on top of the panel: fields, cards, sheets. */
    val backgroundSecondary: Color,
    val text: Color,
    val textSecondary: Color,
    /** Placeholders and disabled text. */
    val textTertiary: Color,
    /** Fill of the highlighted or pressed row. */
    val selection: Color,
    val separator: Color,
    val accent: Color,
    /** Text and icons drawn on [accent]. */
    val onAccent: Color,
    val red: Color,
    val orange: Color,
    val yellow: Color,
    val green: Color,
    val blue: Color,
    val purple: Color,
    val magenta: Color,
    val isDark: Boolean,
)

@Immutable
data class LauncherShapes(
    val panel: CornerBasedShape,
    val row: CornerBasedShape,
    val field: CornerBasedShape,
    val chip: CornerBasedShape,
)

@Immutable
data class LauncherTypography(
    /** The text typed into the search field. */
    val query: TextStyle,
    /** A result row's main line. */
    val title: TextStyle,
    /** A result row's second line. */
    val subtitle: TextStyle,
    /** A list section header. */
    val section: TextStyle,
    /** Trailing text on a row, such as the result's kind. */
    val accessory: TextStyle,
    val body: TextStyle,
    /** A screen or sheet title. */
    val heading: TextStyle,
)

@Immutable
data class LauncherMetrics(
    val screenEdgePadding: Dp,
    val searchFieldHeight: Dp,
    val rowHeight: Dp,
    val rowIconSize: Dp,
    val rowHorizontalPadding: Dp,
    /** Space between a row's icon and its text. */
    val rowIconGap: Dp,
    val sectionHeaderHeight: Dp,
)
