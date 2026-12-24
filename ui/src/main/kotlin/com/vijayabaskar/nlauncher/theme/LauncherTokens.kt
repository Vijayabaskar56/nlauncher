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
    val surface: V2Surface = V2Surface.Page,
)

@Immutable
data class LauncherColors(
    /** v2-bg: page ground. */
    val bg: Color,
    /** v2-tile: tile, card, sheet on a page. */
    val tile: Color,
    /** v2-tile-2: top hit, nested tile. */
    val tile2: Color,
    /** v2-tile-3: plate on tile-2, switch track off. */
    val tile3: Color,
    /** v2-line: hairline, chip outline. */
    val line: Color,
    /** v2-text: primary text and glyphs, lit dot. */
    val text: Color,
    /** v2-text-2: secondary text. */
    val text2: Color,
    /** v2-text-3: labels, meta, hints. */
    val text3: Color,
    /** v2-dot-off: unlit dot. */
    val dotOff: Color,
    /** v2-accent: the one signal. */
    val accent: Color,
    /** v2-on-accent: glyph on the accent. */
    val onAccent: Color,
    /** v2-inverse: typing pill, selected chip, switch on. */
    val inverse: Color,
    /** v2-on-inverse: text on inverse. */
    val onInverse: Color,
    /** v2-on-inverse-2: hint on inverse. */
    val onInverse2: Color,
    /** v2-on-inverse-dot: unlit dot on inverse. */
    val onInverseDot: Color,
    /** v2-control-off: switch track when off, the same grey in both modes as on Nothing OS. */
    val controlOff: Color,
    /** v2-scrim: dim over a solid page. */
    val scrim: Color,
    /** v2-glass: glass tile, card, resting pill, app circle. */
    val glass: Color,
    /** v2-glass-2: circle or plate sitting on glass. */
    val glass2: Color,
    /** v2-glass-line: 1 px inner edge of a glass tile. */
    val glassLine: Color,
    /** v2-scrim-glass: backdrop behind an overlay. */
    val scrimGlass: Color,
    /** v2-wallpaper-dim: laid over the wallpaper first. */
    val wallpaperDim: Color,
    /** Sample keyboard ground. */
    val kbd: Color,
    /** Sample keyboard letter key. */
    val key: Color,
    /** Sample keyboard modifier key. */
    val key2: Color,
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
    /** The background opacity setting, applied only to the legacy [background] alias. */
    val backgroundOpacity: Float = 1f,
) {
    /** The edge dial's line beside the finger: yellow in dark, ink in light, where yellow would not show. */
    val dialMark: Color get() = if (isDark) DialYellow else text

    /** Legacy alias kept for existing screens; v2 screens use [bg]. */
    val background: Color get() = bg.copy(alpha = backgroundOpacity)

    /** Legacy alias: solid tile surface. */
    val backgroundSecondary: Color get() = tile

    /** Legacy alias: nested/top-hit tile. */
    val surfaceVariant: Color get() = tile2

    /** Legacy alias: selected row fill. */
    val selection: Color get() = tile2

    /** Legacy alias: hairline separator. */
    val separator: Color get() = line

    /** Legacy alias. */
    val textSecondary: Color get() = text2

    /** Legacy alias. */
    val textTertiary: Color get() = text3

    /** Legacy alias. */
    val glassStrong: Color get() = glass2

    /** Legacy alias. */
    val glassLite: Color get() = glass

    /** Legacy alias: low-alpha accent wash. */
    val accentSoft: Color get() = accent.copy(alpha = 0.15f)

    /** Legacy alias. */
    val scrimSoft: Color get() = scrimGlass
}

/** The ground colour at full opacity, for surfaces that cover the ground completely. */
val LauncherColors.panelOpaque: Color get() = bg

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
    /** Widget tile and folder: 18 dp. */
    val widget: CornerBasedShape,
    /** Card and square widget: 18 dp. */
    val card: CornerBasedShape,
    /** Draft bubble inside an action card: 14 dp. */
    val bubble: CornerBasedShape,
    /** Brief, settings group, picker plate: 16 dp. */
    val group: CornerBasedShape,
    /** Legacy panel shape: the settings group radius. */
    val panel: CornerBasedShape,
    /** Result row and row container: 12 dp. */
    val row: CornerBasedShape,
    /** Key: 8 dp. */
    val key: CornerBasedShape,
    /** Enter hint: 6 dp. */
    val hint: CornerBasedShape,
    /** Text fields, including the search field: a pill. */
    val field: CornerBasedShape,
    /** Chips and small buttons: a pill. */
    val chip: CornerBasedShape,
    /** Bottom sheets, rounded 28 dp at the top only. */
    val sheet: CornerBasedShape,
    /** Dialogs: the sheet's 28 dp on all four corners, since a dialog floats clear of the edges. */
    val dialog: CornerBasedShape,
    /** Fully rounded ends: bars, chips, 2x1 widgets, switches. Square when corners are 0. */
    val pill: CornerBasedShape,
    /** Unit-symbol badges and keycaps. */
    val badge: CornerBasedShape,
)

@Immutable
data class LauncherTypography(
    /** The text typed into the search field, and its placeholder: ui 18. */
    val query: TextStyle,
    /** The typed query while Enter has something to run: ui 18 medium. */
    val queryActive: TextStyle,
    /** A result or settings row's main line: ui 18 400. */
    val title: TextStyle,
    /** The leading line of a card or the top hit: ui 18 500. */
    val titleStrong: TextStyle,
    /** A row's second line: ui 14. */
    val subtitle: TextStyle,
    /** A settings or menu option: ui 14. */
    val option: TextStyle,
    /** Selected option: ui 14 500. */
    val optionSelected: TextStyle,
    /** Long-press menu item: ui 15. */
    val menuItem: TextStyle,
    /** Highlighted menu item: ui 15 500. */
    val menuItemStrong: TextStyle,
    /** A paragraph or detail line: ui 15. */
    val body: TextStyle,
    /** A pill button label such as Done: ui 15 500. */
    val button: TextStyle,
    /** A small label: ui 11. */
    val smallLabel: TextStyle,
    /** A list section header: Geist Mono 11, tracked 1, written in capitals by the caller. */
    val section: TextStyle,
    /** Trailing text on a row, metal value: Geist Mono 11, tracked 1. */
    val accessory: TextStyle,
    /** Screen or sheet title: Instrument Serif 42. */
    val heading: TextStyle,
    /** An app name under a home grid icon: ui 12, 15 line height. */
    val iconLabel: TextStyle,
    /** Keyboard key label: ui 17, 22 line height. */
    val key: TextStyle,
    /** The home clock's time, in the dot face: Doto 800 112, tracked -2, 1.05 line height. */
    val clock: TextStyle,
    /** The full-height clock page figure: Doto 800 216. */
    val clockPage: TextStyle,
    /** A notification count on an icon. */
    val badge: TextStyle,
    /** A page's title, in capitals on round dots: Doto 900 36. */
    val pageTitle: TextStyle,
    /** A launcher page's title, in capitals on round dots: Doto 900 30. */
    val pageTitleCompact: TextStyle,
    /** A page's title in its bar once the big title has scrolled away: Doto 900 18. */
    val pageBarTitle: TextStyle,
    /** A folder title: ui 24. */
    val folderTitle: TextStyle,
    /** A sheet or dialog title: ui 24. */
    val sheetTitle: TextStyle,
    /** A card or widget header: ui 20. */
    val cardHeader: TextStyle,
    /** A widget's title: ui 20. */
    val widgetTitle: TextStyle,
    /** A title in a small tile: ui 18. */
    val smallTitle: TextStyle,
    /** The "=" beside a calculator answer: Space Grotesk 40 normal. */
    val answerEquals: TextStyle,
    /** A message draft line: Space Grotesk 16 normal, 1.4 line height. */
    val draftBody: TextStyle,
    /** The value of a calculator answer: Doto 800 60, tracked -1. */
    val answerValue: TextStyle,
    /** A figure inside an answer card: Doto 800 44, tracked -1. */
    val answerFigure: TextStyle,
    /** A status figure: Doto 800 64, 1.0 line height. */
    val statusValue: TextStyle,
    /** A widget figure: Doto 800 40. */
    val widgetFigure: TextStyle,
    /** A compact figure: Doto 800 30. */
    val compactFigure: TextStyle,
    /** A mini figure: Doto 800 24. */
    val miniFigure: TextStyle,
    /** Figures to compare: Geist Mono 13 with tabular figures. */
    val data: TextStyle,
    /** Small mono notes such as keycaps and captions: Geist Mono 10, tracked 0.6. */
    val caption: TextStyle,
    /** A-Z rail letter: Geist Mono 10. */
    val railLetter: TextStyle,
    /** Event time or calculator expression: Geist Mono 13, not uppercase. */
    val eventTime: TextStyle,
    /** Status bar clock: ui 13 500. */
    val statusClock: TextStyle,
    /** Chip label: ui 13 400. */
    val chipLabel: TextStyle,
    /** Selected chip label: ui 13 500. */
    val chipLabelSelected: TextStyle,
    /** Compact segmented option: ui 12 400. */
    val compactOption: TextStyle,
    /** Selected compact segmented option: ui 12 500. */
    val compactOptionSelected: TextStyle,
    /** Board or showcase title, on round dots: Doto 900 40. */
    val displayTitle: TextStyle,
    /** A page paragraph or preview explanation: ui 14, 1.4 line height. */
    val paragraph: TextStyle,
    /** A font sample tile's sample line: ui 28, 36 line height. */
    val fontSample: TextStyle,
    /** The mini home preview's clock: Doto 800 20, 24 line height. */
    val previewFigure: TextStyle,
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

private val DialYellow = Color(0xFFFFD60A)
