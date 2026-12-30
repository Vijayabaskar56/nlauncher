package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.calendar.AgendaDay
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.calendar.agendaDays
import com.vijayabaskar.nlauncher.calendar.fitAgenda
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetFaces
import com.vijayabaskar.nlauncher.localsearch.formatTimeOfDay
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.rememberAccessRequester
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.WeakHashMap
import kotlinx.coroutines.delay

/** Read again this often while Home shows, so an event that ended leaves without a reopen. */
private const val REFRESH_MS = 5 * 60 * 1000L

/** A wait that ends a little before midnight must not turn into a run of reads. */
private const val MIN_REFRESH_MS = 1_000L

/** More than any widget can show, so fitting the height decides what is cut. */
private const val MAX_EVENTS = 24

private val RowHeight = 26.dp
private val DayHeaderHeight = 26.dp

/** The date's figure, seven dots high at a 4 dp pitch, and the gap down to the list. */
private val DateFigureHeight = 28.dp
private val DateHeaderHeight = 44.dp

/** The list ends in rows that carry their own space, so the plate's foot needs less padding. */
private val ListBottomPadding = CompactWidgetPlatePadding

/** The plate's top and bottom padding around the list. */
private val ListChrome = WidgetPlatePadding + ListBottomPadding
private const val MIN_LIST_LINES = 3

/** Tall enough for the big date over the list: two rows at any grid size. */
private val DateHeaderMinHeight = 150.dp

/** How the widget writes times: the device's 12- or 24-hour clock, in its locale and zone. */
internal data class AgendaFormat(val zone: ZoneId, val locale: Locale, val is24Hour: Boolean, val now: Instant)

/** What the Calendar widget shows. */
internal sealed interface CalendarWidgetState {
    data object NoAccess : CalendarWidgetState
    data object Loading : CalendarWidgetState
    data class Ready(val days: List<AgendaDay>) : CalendarWidgetState
}

/**
 * The last events each source gave, so a widget that comes back (Search closed, its page swiped in)
 * draws them at once instead of a blank while it reads again. In memory only, and on the main thread.
 */
private val lastEvents = WeakHashMap<CalendarAgendaSource, List<CalendarEvent>>()

/** How long the agenda stands at [now]: until the next read is due or the day turns, whichever is first. */
internal fun agendaRefreshDelayMs(now: Instant, zone: ZoneId): Long {
    val nextDay = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
    return Duration.between(now, nextDay).toMillis().coerceIn(MIN_REFRESH_MS, REFRESH_MS)
}

/**
 * Today's and the coming week's events. Without calendar access it asks through the same Allow
 * flow Search uses, and reads again once access arrives.
 */
@Composable
internal fun CalendarWidget(
    modifier: Modifier = Modifier,
    shape: WidgetShape = WidgetShape.Auto,
    face: WidgetFace = WidgetFace.CalendarAgenda,
    onCycleFace: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val source = LocalBuiltinWidgets.current?.calendar
    val permissions = remember(context) { Permissions.getInstance(context) }
    val granted by permissions.granted.collectAsStateWithLifecycle()
    val hasAccess = RequiredAccess.Calendar in granted
    val requestAccess = rememberAccessRequester()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var events by remember(source) { mutableStateOf(source?.let(lastEvents::get)) }
    // Held in state and moved with each read, so an event that ended or a new day shows even
    // when the calendar itself did not change.
    var now by remember { mutableStateOf(Instant.now()) }
    // Read when Home comes to the front, every few minutes while it stays there and as the day turns;
    // never behind another app.
    LaunchedEffect(source, hasAccess, lifecycle) {
        if (source == null || !hasAccess) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val read = source.upcoming().orEmpty()
                lastEvents[source] = read
                events = read
                now = Instant.now()
                delay(agendaRefreshDelayMs(now, ZoneId.systemDefault()))
            }
        }
    }
    val format = AgendaFormat(
        zone = ZoneId.systemDefault(),
        locale = LocalConfiguration.current.locales[0],
        is24Hour = DateFormat.is24HourFormat(context),
        now = now,
    )
    val loaded = events
    val state = when {
        !hasAccess -> CalendarWidgetState.NoAccess
        source == null -> CalendarWidgetState.Ready(emptyList())
        loaded == null -> CalendarWidgetState.Loading
        else -> CalendarWidgetState.Ready(agendaDays(loaded, format.now, format.zone, MAX_EVENTS, source.showsAllDay()))
    }
    CalendarWidgetContent(
        state = state,
        format = format,
        onAllow = { requestAccess(RequiredAccess.Calendar) },
        onOpen = { event -> source?.onOpen?.invoke(event) },
        modifier = modifier,
        onOpenDay = { openCalendarAt(context, Instant.now()) },
        shape = shape,
        face = face,
        onCycleFace = onCycleFace,
    )
}

/** Opens the calendar app on the day of [time]; says so when no app takes it. */
internal fun openCalendarAt(context: Context, time: Instant) {
    val day = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
    ContentUris.appendId(day, time.toEpochMilli())
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, day.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.system_action_unavailable, Toast.LENGTH_SHORT).show()
    }
}

/** A tap on the date, or anywhere on a week with nothing in it, runs [onOpenDay]. */
@Composable
internal fun CalendarWidgetContent(
    state: CalendarWidgetState,
    format: AgendaFormat,
    onAllow: () -> Unit,
    onOpen: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDay: () -> Unit = {},
    shape: WidgetShape = WidgetShape.Auto,
    face: WidgetFace = WidgetFace.CalendarAgenda,
    onCycleFace: (() -> Unit)? = null,
) {
    val plateShape = if (shape == WidgetShape.Auto) WidgetShape.RoundedSquare else shape
    val shownFace = BuiltinWidgetFaces.effective(BuiltinWidgetKind.Calendar, face) ?: WidgetFace.CalendarAgenda
    val noAccessTap = if (state == CalendarWidgetState.NoAccess) Modifier.cyclesWidgetFace(onCycleFace) else Modifier
    BuiltinPlate(modifier = modifier, shape = plateShape, padding = PaddingValues(0.dp)) {
        Box(modifier = Modifier.fillMaxSize().then(noAccessTap)) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val width = maxWidth
                val height = maxHeight
                if (state == CalendarWidgetState.NoAccess) {
                    WidgetMessageBody(
                        width = width,
                        height = height,
                        glyph = V2Glyphs.Calendar,
                        title = stringResource(R.string.builtin_calendar_access),
                        hint = stringResource(R.string.builtin_calendar_access_hint),
                        actionLabel = stringResource(R.string.builtin_widget_allow),
                        onAction = onAllow,
                        narrowTitle = stringResource(R.string.builtin_widget_calendar),
                    )
                } else {
                    val today = format.now.atZone(format.zone).toLocalDate()
                    WidgetFaceMorph(face = shownFace, modifier = Modifier.fillMaxSize()) { shown ->
                        if (shown == WidgetFace.CalendarDate) {
                            BigDateContent(today, format, onCycleFace)
                        } else {
                            AgendaContent((state as? CalendarWidgetState.Ready)?.days, format, width, height, onOpen, onOpenDay, onCycleFace)
                        }
                    }
                }
            }
        }
    }
}

/** The date over the list; [days] is null while the first read runs, which leaves the list's place empty. */
@Composable
private fun AgendaContent(
    days: List<AgendaDay>?,
    format: AgendaFormat,
    width: Dp,
    height: Dp,
    onOpen: (CalendarEvent) -> Unit,
    onOpenDay: () -> Unit,
    onCycleFace: (() -> Unit)?,
) {
    val today = format.now.atZone(format.zone).toLocalDate()
    // Too narrow for a time column beside the title: each event takes two lines instead.
    val stacked = width < StackedBelowWidth
    val rowHeight = if (stacked) StackedRowHeight else RowHeight
    // The big date only while the list below it still holds a day and two events.
    val showDate = height >= DateHeaderMinHeight && (height - ListChrome - DateHeaderHeight) / rowHeight >= MIN_LIST_LINES
    val isEmptyWeek = days?.isEmpty() == true
    val openLabel = stringResource(R.string.builtin_calendar_open)
    val nextFaceLabel = stringResource(R.string.builtin_widget_next_face)
    val plateTap = when {
        onCycleFace != null -> Modifier.clickable(role = Role.Button, onClickLabel = nextFaceLabel, onClick = onCycleFace)
        isEmptyWeek -> Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpenDay)
        else -> Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(plateTap)
            .padding(start = WidgetPlatePadding, top = WidgetPlatePadding, end = WidgetPlatePadding, bottom = ListBottomPadding),
    ) {
        if (showDate) {
            val dateTap = if (isEmptyWeek) {
                Modifier
            } else {
                Modifier
                    .v2PressScale()
                    .clickable(
                        interactionSource = null,
                        indication = V2FocusRing(LauncherTheme.shapes.hint),
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onClick = onOpenDay,
                    )
            }
            DateHeader(today, format.locale, dateTap)
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), propagateMinConstraints = true) {
            when {
                days == null -> Unit
                days.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                    val messageTap = if (onCycleFace != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpenDay)
                    } else {
                        Modifier
                    }
                    Text(
                        text = stringResource(R.string.builtin_calendar_empty),
                        style = LauncherTheme.typography.subtitle,
                        color = LauncherTheme.colors.text2,
                        modifier = Modifier.then(messageTap).padding(bottom = WidgetPlatePadding - ListBottomPadding),
                    )
                }
                else -> {
                    val listHeight = height - ListChrome - if (showDate) DateHeaderHeight else 0.dp
                    val lines = (listHeight / rowHeight).toInt()
                    Agenda(fitAgenda(days, lines), today, format, stacked, onOpen)
                }
            }
        }
    }
}

/** Today's date alone, huge in the widget's dot digits, with the weekday and month around it. */
@Composable
private fun BigDateContent(today: LocalDate, format: AgendaFormat, onCycleFace: (() -> Unit)?) {
    val colors = LauncherTheme.colors
    val locale = format.locale
    val dayOfMonth = today.dayOfMonth.toString()
    val art = remember(dayOfMonth) { WeatherDots.text(dayOfMonth) }
    val weekdayFormat = remember(locale) { DateTimeFormatter.ofPattern("EEEE", locale) }
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("MMMM", locale) }
    val nextFaceLabel = stringResource(R.string.builtin_widget_next_face)
    val tap = if (onCycleFace != null) {
        Modifier.clickable(role = Role.Button, onClickLabel = nextFaceLabel, onClick = onCycleFace)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(tap)
            .padding(horizontal = WidgetPlatePadding, vertical = CompactWidgetPlatePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = weekdayFormat.format(today).uppercase(locale),
            style = dotLabelStyle(),
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val aspect = art.columns.toFloat() / art.rows
            val figureHeight = minOf(maxHeight, maxWidth / aspect)
            DotFigure(art = art, color = colors.text, modifier = Modifier.height(figureHeight))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = monthFormat.format(today).uppercase(locale),
            style = dotLabelStyle(),
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DateHeader(today: LocalDate, locale: Locale, tap: Modifier) {
    val colors = LauncherTheme.colors
    val dayOfMonth = today.dayOfMonth.toString()
    val weekdayFormat = remember(locale) { DateTimeFormatter.ofPattern("EEEE", locale) }
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("MMMM", locale) }
    Row(
        modifier = Modifier
            .height(DateHeaderHeight)
            .then(tap)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.Top,
    ) {
        DotFigure(
            art = remember(dayOfMonth) { WeatherDots.text(dayOfMonth) },
            color = colors.text,
            modifier = Modifier.height(DateFigureHeight).semantics { text = AnnotatedString(dayOfMonth) },
        )
        Spacer(Modifier.width(WidgetGap))
        Column {
            Text(
                text = weekdayFormat.format(today).uppercase(locale),
                style = LauncherTheme.typography.section,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = monthFormat.format(today).uppercase(locale),
                style = LauncherTheme.typography.section,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Agenda(days: List<AgendaDay>, today: LocalDate, format: AgendaFormat, stacked: Boolean, onOpen: (CalendarEvent) -> Unit) {
    val timeColumn = if (stacked) 0.dp else timeColumnWidth(days, format)
    Column(modifier = Modifier.fillMaxWidth()) {
        days.forEach { day ->
            key(day.date) {
                val dayLabel = dayLabel(day.date, today, format.locale)
                Text(
                    text = dayLabel.uppercase(format.locale),
                    style = dotLabelStyle(),
                    color = if (day.date == today) LauncherTheme.colors.text else LauncherTheme.colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = DayHeaderHeight)
                        .padding(top = 6.dp)
                        .semantics { heading() },
                )
                day.events.forEach { event ->
                    key(event.eventId, event.begin) {
                        EventRow(event, dayLabel, format, stacked, timeColumn, onOpen)
                    }
                }
            }
        }
    }
}

/**
 * One width for every row's time, so the titles line up: the widest of the times shown, or the
 * usual width when they all fit it. "All day" and large text are wider than a time.
 */
@Composable
private fun timeColumnWidth(days: List<AgendaDay>, format: AgendaFormat): Dp {
    val times = days.flatMap { day -> day.events.map { event -> timeText(event, format) } }.distinct()
    val style = LauncherTheme.typography.data
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(times, style, density) {
        val widestPx = times.maxOfOrNull { time -> measurer.measure(time, style, maxLines = 1).size.width } ?: 0
        with(density) { widestPx.toDp() }
    }
    return maxOf(widest + TimeGap, if (format.is24Hour) TimeColumn24Hour else TimeColumn12Hour)
}

@Composable
private fun timeText(event: CalendarEvent, format: AgendaFormat): String = if (event.isAllDay) {
    stringResource(R.string.builtin_calendar_all_day)
} else {
    formatTimeOfDay(event.begin.atZone(format.zone).toLocalTime(), format.locale, format.is24Hour)
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate, locale: Locale): String {
    val format = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }
    return when (date) {
        today -> stringResource(R.string.relative_day_today)
        today.plusDays(1) -> stringResource(R.string.relative_day_tomorrow)
        else -> format.format(date)
    }
}

@Composable
private fun EventRow(
    event: CalendarEvent,
    dayLabel: String,
    format: AgendaFormat,
    stacked: Boolean,
    timeColumn: Dp,
    onOpen: (CalendarEvent) -> Unit,
) {
    val colors = LauncherTheme.colors
    val time = timeText(event, format)
    val title = event.title.ifBlank { stringResource(R.string.builtin_calendar_untitled) }
    val spoken = stringResource(R.string.builtin_calendar_event_spoken, title, "$dayLabel $time")
    val rowModifier = Modifier
        // The press fill stands clear of the text, which stays in line with the date above.
        .widgetOverhang(start = V2Spacing.stackGap, end = V2Spacing.stackGap)
        .fillMaxWidth()
        .height(if (stacked) StackedRowHeight else RowHeight)
        .clip(LauncherTheme.shapes.hint)
        .clickable(role = Role.Button) { onOpen(event) }
        .clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Button
            onClick {
                onOpen(event)
                true
            }
        }
        .padding(horizontal = V2Spacing.stackGap)
    if (stacked) {
        Column(modifier = rowModifier, verticalArrangement = Arrangement.Center) {
            Text(text = title, style = LauncherTheme.typography.body, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = time, style = LauncherTheme.typography.data, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = time,
            style = LauncherTheme.typography.data,
            color = colors.text2,
            maxLines = 1,
            modifier = Modifier.width(timeColumn),
        )
        Text(
            text = title,
            style = LauncherTheme.typography.body,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Below this a 64 dp time column would leave the title a few letters. */
private val StackedBelowWidth = 180.dp
private val StackedRowHeight = 42.dp

/** Lines the titles up under a day: "23:45" or "12:45 PM" in the mono face, with its gap. */
private val TimeColumn24Hour = 56.dp
private val TimeColumn12Hour = 80.dp
private val TimeGap = V2Spacing.stackGap
