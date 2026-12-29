package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetSpecs
import com.vijayabaskar.nlauncher.notes.NotesViewModel
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.WallpaperPlate
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** Below this height a widget lays out as one row: a 1-row span at any grid size. */
internal val CompactHeight = 140.dp

/** Below this width a one-row widget keeps only what reads: no artwork, no side controls. */
internal val TinyWidth = 150.dp

/** Inside the plate, so text never meets its rounded edge. */
internal val WidgetPlatePadding = 16.dp
internal val CompactWidgetPlatePadding = 12.dp

/**
 * The launcher's rows and actions the Favourites widget needs. [rows] is read only inside a
 * placed Favourites widget, so with none on Home nothing looks marked items up.
 */
@Stable
class FavoritesSource(
    val rows: @Composable () -> List<LauncherResult>,
    val icons: RowIcons,
    val iconStyleKey: Any?,
    /** Opens a favourite; `icon` is where its tapped icon is in the window. */
    val onLaunch: (LauncherResult, icon: Rect?) -> Unit,
)

/** Reads and opens calendar events for the Calendar widget. */
@Stable
class CalendarAgendaSource(
    /** Events from the start of yesterday on; null while calendar access is not granted. */
    val upcoming: suspend () -> List<CalendarEvent>?,
    val onOpen: (CalendarEvent) -> Unit,
    /** Whether the widget lists all-day events. Read while it composes, so a change shows at once. */
    val showsAllDay: () -> Boolean = { true },
)

/** The notes on the Notes widget's pad, and the way to their own screens. */
@Stable
class NotesSource(
    viewModel: () -> NotesViewModel,
    /** Opens Notes at the note [id], or where it was left when that is null. */
    val onOpen: (id: String?) -> Unit,
) {
    /** Made when a widget first asks, so a Home without the widget reads no notes. */
    val viewModel: NotesViewModel by lazy(LazyThreadSafetyMode.NONE, viewModel)

    /** Takes the caret out of the widget's note and hides the keyboard; null while the caret is not in it. */
    var stopWriting: (() -> Unit)? by mutableStateOf(null)

    /** Whether the caret is in the widget's note. A long press there then selects words, and is not Home's. */
    val isWriting: Boolean get() = stopWriting != null

    /** Whether the touch that is down landed on the pad; see `endsNoteWriting`. */
    internal var touchIsOnPad = false

    /** The widget that shows the pad: its one field cannot be in two. */
    internal var shownBy: Any? by mutableStateOf(null)
}

/** What built-in widgets read from the activity. Null in previews, where they draw their empty states. */
@Stable
class BuiltinWidgetEnvironment(
    val favorites: FavoritesSource?,
    val calendar: CalendarAgendaSource?,
    val notes: NotesSource? = null,
)

val LocalBuiltinWidgets = staticCompositionLocalOf<BuiltinWidgetEnvironment?> { null }

/**
 * Bitmaps of built-in widgets, taken when a long press arms one, so its lifted copy under the
 * finger shows what it showed. Hosted widgets are captured by the widget host instead.
 */
class BuiltinWidgetSnapshots {
    private val bitmaps = HashMap<Int, ImageBitmap>()

    fun put(appWidgetId: Int, bitmap: ImageBitmap) {
        bitmaps[appWidgetId] = bitmap
    }

    operator fun get(appWidgetId: Int): ImageBitmap? = bitmaps[appWidgetId]
}

val LocalBuiltinWidgetSnapshots = staticCompositionLocalOf<BuiltinWidgetSnapshots?> { null }

/** The widget's name, which TalkBack reads and the menus and Settings show. */
@StringRes
fun builtinWidgetLabel(kind: BuiltinWidgetKind?): Int = when (kind) {
    BuiltinWidgetKind.Music -> R.string.builtin_widget_music
    BuiltinWidgetKind.Calendar -> R.string.builtin_widget_calendar
    BuiltinWidgetKind.Favorites -> R.string.builtin_widget_favorites
    BuiltinWidgetKind.Weather -> R.string.builtin_widget_weather
    BuiltinWidgetKind.Notes -> R.string.builtin_widget_notes
    BuiltinWidgetKind.Clock -> R.string.builtin_widget_clock
    null -> R.string.home_widget_placeholder
}

/** A line under the name in the picker. */
@StringRes
internal fun builtinWidgetSummary(kind: BuiltinWidgetKind): Int? = when (kind) {
    BuiltinWidgetKind.Music -> R.string.builtin_widget_music_summary
    BuiltinWidgetKind.Calendar -> R.string.builtin_widget_calendar_summary
    BuiltinWidgetKind.Favorites -> R.string.builtin_widget_favorites_summary
    BuiltinWidgetKind.Weather -> R.string.builtin_widget_weather_summary
    BuiltinWidgetKind.Notes -> R.string.builtin_widget_notes_summary
    BuiltinWidgetKind.Clock -> R.string.builtin_widget_clock_summary
}

fun builtinWidgetGlyph(kind: BuiltinWidgetKind?): ImageVector = when (kind) {
    BuiltinWidgetKind.Music -> V2Glyphs.Music
    BuiltinWidgetKind.Calendar -> V2Glyphs.Calendar
    BuiltinWidgetKind.Favorites -> V2Glyphs.Star
    BuiltinWidgetKind.Weather -> V2Glyphs.Weather
    BuiltinWidgetKind.Notes -> V2Glyphs.Note
    BuiltinWidgetKind.Clock -> V2Glyphs.Clock
    null -> V2Glyphs.Widgets
}

/**
 * The columns and rows a built-in widget may span on a [columns] x [rows] grid, for the resize
 * frame and Settings; null for an app widget, whose provider sets its own. A kind from a newer
 * build may take any span the grid has.
 */
fun builtinSpanRanges(widget: PlacedWidget, columns: Int, rows: Int): Pair<IntRange, IntRange>? {
    if (!widget.isBuiltin) return null
    val spec = widget.builtinKind?.let(BuiltinWidgetSpecs::of) ?: return (1..columns) to (1..rows)
    return spec.columnRange(columns) to spec.rowRange(rows)
}

/** One placed built-in widget, filling the cells it spans. The page draws a clock through [clock]. */
@Composable
internal fun BuiltinWidget(widget: PlacedWidget, modifier: Modifier = Modifier, clock: @Composable () -> Unit) {
    when (val kind = widget.builtinKind) {
        BuiltinWidgetKind.Music -> MusicWidget(modifier)
        BuiltinWidgetKind.Calendar -> CalendarWidget(modifier)
        BuiltinWidgetKind.Favorites -> FavoritesWidget(modifier)
        BuiltinWidgetKind.Weather -> WeatherWidget(modifier, widget.spanX, widget.spanY)
        BuiltinWidgetKind.Clock -> clock()
        BuiltinWidgetKind.Notes -> NotesWidget(modifier)
        null -> UnknownBuiltinWidget(kind, modifier)
    }
}

/**
 * The widget plate: the same theme plate as folders and the dock, so it is white in light mode
 * and dark glass in dark mode on any wallpaper, with its text in the plate's ink. With "Glass
 * widgets" on it is frosted glass over the wallpaper instead, so read colours inside [content].
 */
@Composable
internal fun BuiltinPlate(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(WidgetPlatePadding),
    content: @Composable BoxScope.() -> Unit,
) {
    WallpaperPlate(LauncherTheme.shapes.widget, modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().padding(padding), content = content)
    }
}

/** Dot type for small headers on a widget: the page title's round-dot face at label size. */
@Composable
internal fun dotLabelStyle(size: Int = DotLabelSize): TextStyle =
    LauncherTheme.typography.pageTitleCompact.copy(fontSize = size.sp, lineHeight = (size + 2).sp, letterSpacing = 0.6.sp)

private const val DotLabelSize = 15

/** A line glyph on a round plate, the size of a small icon. */
@Composable
internal fun WidgetGlyph(glyph: ImageVector, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(LauncherTheme.shapes.pill)
            .glass(LauncherTheme.shapes.pill, solid = true),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = glyph, contentDescription = null, tint = colors.text, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun UnknownBuiltinWidget(kind: BuiltinWidgetKind?, modifier: Modifier) {
    BuiltinPlate(modifier = modifier, padding = PaddingValues(CompactWidgetPlatePadding)) {
        val colors = LauncherTheme.colors
        Column(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(builtinWidgetLabel(kind)),
                style = LauncherTheme.typography.titleStrong,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.builtin_widget_unknown),
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
