package com.vijayabaskar.nlauncher.ui.home.builtin

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import com.vijayabaskar.nlauncher.localsearch.formatTimeOfDay
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.rememberAccessRequester
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** Read again this often while Home shows, so an event that ended leaves without a reopen. */
private const val REFRESH_MS = 5 * 60 * 1000L

/** More than any widget can show, so fitting the height decides what is cut. */
private const val MAX_EVENTS = 24

private val RowHeight = 26.dp
private val DayHeaderHeight = 26.dp
private val DateHeaderHeight = 52.dp

/** The plate's top and bottom padding around the list. */
private val ListChrome = 24.dp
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
 * Today's and the coming week's events. Without calendar access it asks through the same Allow
 * flow Search uses, and reads again once access arrives.
 */
@Composable
internal fun CalendarWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val source = LocalBuiltinWidgets.current?.calendar
    val permissions = remember(context) { Permissions.getInstance(context) }
    val granted by permissions.granted.collectAsStateWithLifecycle()
    val hasAccess = RequiredAccess.Calendar in granted
    val requestAccess = rememberAccessRequester()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var events by remember { mutableStateOf<List<CalendarEvent>?>(null) }
    // Held in state and moved with each read, so an event that ended or a new day shows even
    // when the calendar itself did not change.
    var now by remember { mutableStateOf(Instant.now()) }
    // Read when Home comes to the front and every few minutes while it stays there; never behind another app.
    LaunchedEffect(source, hasAccess, lifecycle) {
        if (source == null || !hasAccess) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                events = source.upcoming().orEmpty()
                now = Instant.now()
                delay(REFRESH_MS)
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
        else -> CalendarWidgetState.Ready(agendaDays(loaded, format.now, format.zone, MAX_EVENTS))
    }
    CalendarWidgetContent(
        state = state,
        format = format,
        onAllow = { requestAccess(RequiredAccess.Calendar) },
        onOpen = { event -> source?.onOpen?.invoke(event) },
        modifier = modifier,
    )
}

@Composable
internal fun CalendarWidgetContent(
    state: CalendarWidgetState,
    format: AgendaFormat,
    onAllow: () -> Unit,
    onOpen: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state == CalendarWidgetState.NoAccess) {
        WidgetMessage(
            glyph = V2Glyphs.Calendar,
            title = stringResource(R.string.builtin_calendar_access),
            hint = stringResource(R.string.builtin_calendar_access_hint),
            actionLabel = stringResource(R.string.builtin_widget_allow),
            onAction = onAllow,
            narrowTitle = stringResource(R.string.builtin_widget_calendar),
            modifier = modifier,
        )
        return
    }
    val today = format.now.atZone(format.zone).toLocalDate()
    BoxWithConstraints(modifier = modifier) {
        val height = maxHeight
        // Too narrow for a time column beside the title: each event takes two lines instead.
        val stacked = maxWidth < StackedBelowWidth
        val rowHeight = if (stacked) StackedRowHeight else RowHeight
        // The big date only while the list below it still holds a day and two events.
        val showDate = height >= DateHeaderMinHeight && (height - ListChrome - DateHeaderHeight) / rowHeight >= MIN_LIST_LINES
        BuiltinPlate(padding = PaddingValues(start = WidgetPlatePadding, end = 8.dp, top = 14.dp, bottom = 10.dp)) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (showDate) DateHeader(today, format.locale)
                val days = (state as? CalendarWidgetState.Ready)?.days
                when {
                    days == null -> Unit
                    days.isEmpty() -> Text(
                        text = stringResource(R.string.builtin_calendar_empty),
                        style = LauncherTheme.typography.subtitle,
                        color = LauncherTheme.colors.text2,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    else -> {
                        val listHeight = height - ListChrome - if (showDate) DateHeaderHeight else 0.dp
                        val lines = (listHeight / rowHeight).toInt()
                        Agenda(fitAgenda(days, lines), today, format, stacked, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateHeader(today: LocalDate, locale: Locale) {
    val colors = LauncherTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().height(DateHeaderHeight).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = today.dayOfMonth.toString(),
            style = LauncherTheme.typography.widgetFigure,
            color = colors.text,
            maxLines = 1,
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = DateTimeFormatter.ofPattern("EEEE", locale).format(today).uppercase(locale),
                style = LauncherTheme.typography.section,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = DateTimeFormatter.ofPattern("MMMM", locale).format(today).uppercase(locale),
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
                        EventRow(event, dayLabel, format, stacked, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate, locale: Locale): String = when (date) {
    today -> stringResource(R.string.relative_day_today)
    today.plusDays(1) -> stringResource(R.string.relative_day_tomorrow)
    else -> DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)
}

@Composable
private fun EventRow(event: CalendarEvent, dayLabel: String, format: AgendaFormat, stacked: Boolean, onOpen: (CalendarEvent) -> Unit) {
    val colors = LauncherTheme.colors
    val time = if (event.isAllDay) {
        stringResource(R.string.builtin_calendar_all_day)
    } else {
        formatTimeOfDay(event.begin.atZone(format.zone).toLocalTime(), format.locale, format.is24Hour)
    }
    val title = event.title.ifBlank { stringResource(R.string.builtin_calendar_untitled) }
    val spoken = stringResource(R.string.builtin_calendar_event_spoken, title, "$dayLabel $time")
    val rowModifier = Modifier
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
    if (stacked) {
        Column(modifier = rowModifier, verticalArrangement = Arrangement.Center) {
            Text(text = title, style = LauncherTheme.typography.body, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = time, style = LauncherTheme.typography.data, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        // A minimum, not a width: "10:00 AM" and "All day" grow it rather than run into the title.
        Text(
            text = time,
            style = LauncherTheme.typography.data,
            color = colors.text2,
            maxLines = 1,
            modifier = Modifier.widthIn(min = if (format.is24Hour) TimeColumn24Hour else TimeColumn12Hour).padding(end = 8.dp),
        )
        Text(
            text = title,
            style = LauncherTheme.typography.body,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
    }
}

/** Below this a 64 dp time column would leave the title a few letters. */
private val StackedBelowWidth = 180.dp
private val StackedRowHeight = 42.dp

/** Lines the titles up under a day: "23:45" or "12:45 PM" in the mono face, with its gap. */
private val TimeColumn24Hour = 56.dp
private val TimeColumn12Hour = 80.dp
