package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetFaces
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetShapes
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetSpecs
import com.vijayabaskar.nlauncher.notes.NotesViewModel
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.WallpaperPlate
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Below this height a widget lays out as one row: a 1-row span at any grid size. */
internal val CompactHeight = 140.dp

/** Below this width a one-row widget keeps only what reads: no artwork, no side controls. */
internal val TinyWidth = 150.dp

/** Inside the plate, so text never meets its rounded edge. */
internal val WidgetPlatePadding = 16.dp
internal val CompactWidgetPlatePadding = 12.dp

/** The square inside a circle that content may use, with a margin inside the inscribed square. */
internal const val CircleContentShare = 0.68f

/** How far a pill's content stands in from its round ends. */
internal val PillEndPadding = 12.dp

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

/** The outline a [WidgetShape] draws, with Auto and RoundedSquare on the theme's widget shape. */
@Composable
internal fun WidgetShape.plateShape(): Shape = when (this) {
    WidgetShape.Circle -> CircleShape
    WidgetShape.Pill -> LauncherTheme.shapes.pill
    WidgetShape.Auto, WidgetShape.RoundedSquare -> LauncherTheme.shapes.widget
}

/**
 * Keeps a shaped plate's content inside what the outline holds: a circle keeps its inscribed
 * square, and a pill keeps clear of its round ends. Everything else fills the plate.
 */
@Composable
internal fun WidgetShapeContent(
    shape: WidgetShape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val inner = when (shape) {
            WidgetShape.Circle -> Modifier.fillMaxSize(CircleContentShare)
            WidgetShape.Pill -> Modifier.fillMaxSize().padding(horizontal = PillEndPadding)
            WidgetShape.Auto, WidgetShape.RoundedSquare -> Modifier.fillMaxSize()
        }
        Box(modifier = inner, contentAlignment = Alignment.Center, content = content)
    }
}

/** Cycles the widget's face when tapped, with the next face named for a screen reader. */
@Composable
internal fun Modifier.cyclesWidgetFace(onCycleFace: (() -> Unit)?): Modifier {
    if (onCycleFace == null) return this
    val label = stringResource(R.string.builtin_widget_next_face)
    return clickable(role = Role.Button, onClickLabel = label, onClick = onCycleFace)
}

/**
 * A tap observer for a surface that must not take touches from the page's own double tap: it
 * never consumes an event. With [waitMs] above zero a single tap waits out the double-tap window
 * and is dropped if another press arrives or the page consumed the release; zero cycles at once.
 */
@Composable
internal fun Modifier.cyclesClockFace(onCycleFace: (() -> Unit)?, waitMs: Long): Modifier {
    if (onCycleFace == null) return this
    val label = stringResource(R.string.builtin_widget_next_face)
    val currentOnCycle by rememberUpdatedState(onCycleFace)
    val currentWait by rememberUpdatedState(waitMs)
    return this
        .semantics {
            role = Role.Button
            onClick(label = label) {
                currentOnCycle()
                true
            }
        }
        .pointerInput(Unit) {
            coroutineScope {
                var pending: Job? = null
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        pending?.cancel()
                        pending = null
                        var moved = false
                        var consumed = false
                        var lifted = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { id -> id.id == down.id } ?: break
                            if (change.isConsumed) consumed = true
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (!change.pressed) {
                                lifted = true
                                break
                            }
                        }
                        if (moved || consumed || !lifted) return@awaitEachGesture
                        val wait = currentWait
                        if (wait <= 0L) {
                            currentOnCycle()
                        } else {
                            pending = launch {
                                delay(wait)
                                currentOnCycle()
                            }
                        }
                    }
                } finally {
                    pending?.cancel()
                }
            }
        }
}

/** One placed built-in widget, filling the cells it spans. The page draws a clock through [clock]. */
@Composable
internal fun BuiltinWidget(
    widget: PlacedWidget,
    modifier: Modifier = Modifier,
    clock: @Composable (ClockFace, Boolean) -> Unit,
    clockDefault: ClockFace = ClockFace.DotDigital,
    onCycleFace: () -> Unit = {},
    clockTapWaitsForDoubleTap: Boolean = false,
) {
    val kind = widget.builtinKind
    val storedShape = BuiltinWidgetShapes.sanitized(widget.shape, widget.spanX, widget.spanY)
    val shape = BuiltinWidgetShapes.resolved(kind, widget.shape, widget.spanX, widget.spanY)
    val face = BuiltinWidgetFaces.effective(kind, widget.face, clockDefault) ?: WidgetFace.Auto
    val cycle = onCycleFace.takeIf { BuiltinWidgetFaces.hasMultiple(kind) }
    when (kind) {
        BuiltinWidgetKind.Music -> MusicWidget(modifier, shape, face, cycle)
        BuiltinWidgetKind.Calendar -> CalendarWidget(modifier, shape, face, cycle)
        BuiltinWidgetKind.Favorites -> FavoritesWidget(modifier, shape)
        BuiltinWidgetKind.Weather -> WeatherWidget(modifier, widget.spanX, widget.spanY, shape, face, cycle)
        BuiltinWidgetKind.Clock -> {
            val clockFace = BuiltinWidgetFaces.clockFaceOf(face) ?: clockDefault
            val doubleTapWait = if (clockTapWaitsForDoubleTap) {
                LocalViewConfiguration.current.doubleTapTimeoutMillis
            } else {
                0L
            }
            val tapModifier = Modifier.cyclesClockFace(cycle, doubleTapWait)
            if (storedShape == WidgetShape.Auto) {
                Box(modifier.fillMaxSize().then(tapModifier)) {
                    WidgetFaceMorph(face = clockFace, modifier = Modifier.fillMaxSize()) { shown ->
                        clock(shown as ClockFace, false)
                    }
                }
            } else {
                val clockPadding = when (shape) {
                    WidgetShape.Circle -> PaddingValues(0.dp)
                    WidgetShape.Pill -> PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                    WidgetShape.Auto, WidgetShape.RoundedSquare -> PaddingValues(horizontal = 4.dp, vertical = 10.dp)
                }
                BuiltinPlate(
                    modifier = modifier.then(tapModifier),
                    shape = shape,
                    padding = clockPadding,
                ) {
                    WidgetFaceMorph(face = clockFace, modifier = Modifier.fillMaxSize()) { shown ->
                        clock(shown as ClockFace, true)
                    }
                }
            }
        }
        BuiltinWidgetKind.Notes -> NotesWidget(modifier, shape)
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
    shape: WidgetShape = WidgetShape.Auto,
    padding: PaddingValues = PaddingValues(WidgetPlatePadding),
    insetContent: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    if (shape == WidgetShape.Circle) {
        BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            WallpaperPlate(shape.plateShape(), Modifier.size(side)) {
                if (insetContent) {
                    WidgetShapeContent(shape) {
                        Box(modifier = Modifier.fillMaxSize().padding(padding), content = content)
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize().padding(padding), content = content)
                }
            }
        }
        return
    }
    WallpaperPlate(shape.plateShape(), modifier.fillMaxSize()) {
        if (insetContent) {
            WidgetShapeContent(shape) {
                Box(modifier = Modifier.fillMaxSize().padding(padding), content = content)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding), content = content)
        }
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
