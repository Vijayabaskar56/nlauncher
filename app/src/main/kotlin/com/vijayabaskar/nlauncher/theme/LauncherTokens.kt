package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    /** A quieter surface for chips, badges, unit symbols and inactive circles. */
    val surfaceVariant: Color,
    /** Fill of a selected chip, a switch that is on, the active page dot. */
    val inverse: Color,
    /** Text and icons drawn on [inverse]. */
    val onInverse: Color,
    /**
     * Glass for chrome that floats over blur: the search pill, the action bar, widget tiles and
     * folders. Draw it through `Modifier.glass`, which falls back to [glassStrong] where nothing
     * behind is blurred, so text on it stays readable.
     */
    val glass: Color,
    /** Strong glass: app circles, lenses, sheets, and the twin of [glass] without blur behind. */
    val glassStrong: Color,
    /** A faint glass wash over blur. */
    val glassLite: Color,
    /** The accent at a low alpha, behind an accent glyph or a "needs attention" row. */
    val accentSoft: Color,
    /** Dims what is behind a sheet or menu. */
    val scrim: Color,
    /** A lighter dim, behind an open folder over Home. */
    val scrimSoft: Color,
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
    /** Shadow under labels drawn over the wallpaper. */
    val iconLabelShadow: LauncherShadow,
)

/** The panel colour at full opacity, for surfaces that cover the panel completely. */
val LauncherColors.panelOpaque: Color get() = background.copy(alpha = 1f)

/** A text shadow in design units, converted to pixels where density is known. */
@Immutable
data class LauncherShadow(
    val color: Color,
    val offsetY: Dp,
    val blurRadius: Dp,
) {
    fun toShadow(density: Density): Shadow = with(density) {
        Shadow(color = color, offset = Offset(0f, offsetY.toPx()), blurRadius = blurRadius.toPx())
    }
}

@Immutable
data class LauncherShapes(
    /** Cards, widget tiles, folders and settings groups. */
    val panel: CornerBasedShape,
    /** A highlighted row and small cards. */
    val row: CornerBasedShape,
    /** Text fields, including the search field: a pill. */
    val field: CornerBasedShape,
    /** Chips and small buttons: a pill. */
    val chip: CornerBasedShape,
    /** Bottom sheets and the open folder, rounded at the top only. */
    val sheet: CornerBasedShape,
    /** Fully rounded ends: bars, chips, 2x1 widgets, switches. Square when corners are 0. */
    val pill: CornerBasedShape,
    /** Unit-symbol badges and keycaps. */
    val badge: CornerBasedShape,
)

@Immutable
data class LauncherTypography(
    /** The text typed into the search field. */
    val query: TextStyle,
    /** A result row's main line. */
    val title: TextStyle,
    /** A result row's second line. */
    val subtitle: TextStyle,
    /** A list section header: small tracked mono, written in capitals by the caller. */
    val section: TextStyle,
    /** Trailing text on a row, such as the result's kind. */
    val accessory: TextStyle,
    val body: TextStyle,
    /** A screen or sheet title. */
    val heading: TextStyle,
    /** An app name under a home grid icon. */
    val iconLabel: TextStyle,
    /** The home clock's time, in the dot face. */
    val clock: TextStyle,
    /** A notification count on an icon. */
    val badge: TextStyle,
    /** A settings page's title, in the serif. */
    val pageTitle: TextStyle,
    /** The header of a result card or an open folder, in the serif. */
    val cardHeader: TextStyle,
    /** A widget's title, in the serif. */
    val widgetTitle: TextStyle,
    /** The value of a calculator answer or a countdown, in the dot face. */
    val answerValue: TextStyle,
    /** Figures to compare: conversion values, expressions. Mono with tabular figures. */
    val data: TextStyle,
    /** Small mono notes: captions, keycaps, sizes. */
    val caption: TextStyle,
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
