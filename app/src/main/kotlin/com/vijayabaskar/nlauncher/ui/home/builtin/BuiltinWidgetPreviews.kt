package com.vijayabaskar.nlauncher.ui.home.builtin

import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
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
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.ProvideHomeInk
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import com.vijayabaskar.nlauncher.ui.home.clockModel
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherCondition
import com.vijayabaskar.nlauncher.weather.WeatherGlyph
import com.vijayabaskar.nlauncher.weather.WeatherNow
import com.vijayabaskar.nlauncher.weather.WeatherReport
import com.vijayabaskar.nlauncher.weather.WeatherSymbol
import com.vijayabaskar.nlauncher.weather.WeatherWidgetState
import com.vijayabaskar.nlauncher.weather.temperatureUnitFor
import com.vijayabaskar.nlauncher.widgets.WidgetCells
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean

/** How far through the track the picker's Music preview shows. */
private const val PREVIEW_PROGRESS = 0.38f

/**
 * A built-in widget as the picker shows it, at [cells]. Music, Calendar and Weather draw invented
 * content, so the picker looks the same before any access is given and fetches nothing; Favourites
 * shows the user's own, since that is what it will hold.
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
        BuiltinWidgetKind.Weather -> {
            val format = previewFormat()
            WeatherWidgetContent(
                state = remember(format.now) { previewWeather(format.now) },
                unit = temperatureUnitFor(format.locale),
                spanW = cells.columns,
                spanH = cells.rows,
                format = WeatherFormat(format.locale, format.zone, format.is24Hour),
                actions = WeatherActions(),
                modifier = modifier,
            )
        }
        BuiltinWidgetKind.Notes -> NotesWidgetPicture(modifier)
        BuiltinWidgetKind.Clock -> {
            val format = previewFormat()
            val model = remember(format.now) { clockModel(format.now.atZone(format.zone), alarmAt = null, format.locale, format.is24Hour) }
            // On the picker's card rather than the wallpaper, so its ink follows the card.
            val tone = if (LauncherTheme.colors.background.luminance() > 0.5f) WallpaperTone.Light else WallpaperTone.Dark
            ProvideHomeInk(tone) {
                BoxWithConstraints(modifier) { HomeClockFace(ClockFace.DotDigital, model, rowHeight = maxHeight) }
            }
        }
    }
}

/** A mild day with some sun. Without hours or days, which the default span has no room for. */
private fun previewWeather(now: Instant) = WeatherWidgetState.Ready(
    report = WeatherReport(
        now = WeatherNow(now, temperatureC = 21.0, symbol = WeatherSymbol(WeatherCondition.PartlyCloudy, WeatherGlyph.PartSun)),
        todayHighC = 24.0,
        todayLowC = 16.0,
        hours = emptyList(),
        days = emptyList(),
    ),
    cell = WeatherCell.of(0.0, 0.0),
    placeName = null,
    age = null,
)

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
