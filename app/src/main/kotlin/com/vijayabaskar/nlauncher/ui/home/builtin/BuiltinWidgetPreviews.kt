package com.vijayabaskar.nlauncher.ui.home.builtin

import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.calendar.AgendaDay
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.widgets.WidgetCells
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean

/** How far through the track the picker's Music preview shows. */
private const val PREVIEW_PROGRESS = 0.38f

/**
 * A built-in widget as the picker shows it, at [cells]. Music and Calendar draw invented content,
 * so the picker looks the same before any access is given; Favourites shows the user's own,
 * since that is what it will hold; Weather draws whatever its widget draws.
 */
@Composable
fun BuiltinWidgetPreview(kind: BuiltinWidgetKind, cells: WidgetCells, modifier: Modifier = Modifier.fillMaxSize()) {
    when (kind) {
        BuiltinWidgetKind.Music -> MusicWidgetContent(
            state = MusicWidgetState.Playing(previewTrack()),
            onAllow = {},
            onOpen = {},
            onCommand = {},
            modifier = modifier,
        )
        BuiltinWidgetKind.Calendar -> {
            val format = previewFormat()
            CalendarWidgetContent(
                state = CalendarWidgetState.Ready(previewAgenda(format)),
                format = format,
                onAllow = {},
                onOpen = {},
                modifier = modifier,
            )
        }
        BuiltinWidgetKind.Favorites -> FavoritesWidget(modifier)
        BuiltinWidgetKind.Weather -> WeatherWidget(modifier, cells.columns, cells.rows)
        BuiltinWidgetKind.Notes -> Unit
    }
}

@Composable
private fun previewTrack() = MusicTrack(
    title = stringResource(R.string.builtin_preview_track),
    subtitle = stringResource(R.string.builtin_preview_artist),
    source = stringResource(R.string.builtin_preview_player),
    artwork = null,
    isPlaying = true,
    controls = MediaControls(previous = true, playPause = true, next = true),
    progress = { PREVIEW_PROGRESS },
)

@Composable
private fun previewFormat(): AgendaFormat {
    val context = LocalContext.current
    return AgendaFormat(
        zone = ZoneId.systemDefault(),
        locale = LocalConfiguration.current.locales[0],
        is24Hour = DateFormat.is24HourFormat(context),
        now = LocalPinnedNow.current ?: remember { Instant.now() },
    )
}

@Composable
private fun previewAgenda(format: AgendaFormat): List<AgendaDay> {
    val names = listOf(
        stringResource(R.string.builtin_preview_event_1),
        stringResource(R.string.builtin_preview_event_2),
        stringResource(R.string.builtin_preview_event_3),
    )
    val today = format.now.atZone(format.zone).toLocalDate()
    fun event(index: Int, dayOffset: Long, time: LocalTime): CalendarEvent {
        val begin = ZonedDateTime.of(today.plusDays(dayOffset), time, format.zone).toInstant()
        return CalendarEvent(
            eventId = index.toLong(),
            calendarId = 0,
            title = names[index],
            location = null,
            description = null,
            begin = begin,
            end = begin.plusSeconds(PREVIEW_EVENT_SECONDS),
            isAllDay = false,
            color = null,
        )
    }
    return listOf(
        AgendaDay(today, listOf(event(0, 0, LocalTime.of(10, 0)), event(1, 0, LocalTime.of(13, 0)))),
        AgendaDay(today.plusDays(1), listOf(event(2, 1, LocalTime.of(7, 30)))),
    )
}

private const val PREVIEW_EVENT_SECONDS = 45 * 60L

/** What adding a built-in widget did, for the picker to report to the user. */
enum class BuiltinAddOutcome { Placed, AlreadyThere, NoRoom }

/** Maps a grid result for a built-in widget to what the user is told about it. */
fun builtinAddOutcome(result: HomeResult): BuiltinAddOutcome = when (result) {
    is HomeResult.Placed -> BuiltinAddOutcome.Placed
    is HomeResult.AlreadyThere -> BuiltinAddOutcome.AlreadyThere
    HomeResult.NoRoom -> BuiltinAddOutcome.NoRoom
}

/**
 * Adds a built-in widget of [kind] to [page] through [updateHome], which may apply its transform
 * off the main thread. [onAlreadyThere] or [onNoRoom] runs once, on the main thread, when the
 * kind is already on Home or no page has room.
 */
fun addBuiltinWidget(
    kind: BuiltinWidgetKind,
    page: Int,
    updateHome: ((HomeSettings) -> HomeSettings) -> Unit,
    onNoRoom: () -> Unit,
    onAlreadyThere: () -> Unit,
) {
    val reported = AtomicBoolean(false)
    updateHome { current ->
        when (val result = HomeGrid.addingBuiltin(current, kind, page)) {
            is HomeResult.Placed -> result.home
            is HomeResult.AlreadyThere -> {
                if (reported.compareAndSet(false, true)) Handler(Looper.getMainLooper()).post(onAlreadyThere)
                current
            }
            HomeResult.NoRoom -> {
                if (reported.compareAndSet(false, true)) Handler(Looper.getMainLooper()).post(onNoRoom)
                current
            }
        }
    }
}
