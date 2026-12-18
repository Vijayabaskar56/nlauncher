package com.vijayabaskar.nlauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val HOME_CLOCK_KEY = "home:clock"

/** Weekday, day and month, in whatever order the locale writes them. */
private const val DATE_SKELETON = "EEEEdMMMM"
private const val SHORT_DATE_SKELETON = "EEEdMMM"
private const val TIME_SKELETON_12 = "hm"
private const val TIME_SKELETON_24 = "Hm"

/** The editing heading replaces the date line while Home is arranged. */
@Composable
private fun editingDateLine(): String = stringResource(R.string.home_edit_heading)

/** The time and the date, in the phone's own format, lined up with the grid below. */
@Composable
fun HomeClock(modifier: Modifier = Modifier, editing: Boolean = false) {
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = currentMinute(context)
    val is24Hour = DateFormat.is24HourFormat(context)
    val time = remember(now, locale, is24Hour) {
        now.format(formatterFor(locale, if (is24Hour) TIME_SKELETON_24 else TIME_SKELETON_12))
    }
    val date = remember(now.toLocalDate(), locale) { now.format(formatterFor(locale, DATE_SKELETON)) }
    val shortDate = remember(now.toLocalDate(), locale) {
        now.format(formatterFor(locale, SHORT_DATE_SKELETON)).uppercase(locale)
    }
    HomeClockHeader(
        time = time,
        dateLine = if (editing) editingDateLine() else shortDate,
        semanticsLabel = "$time, $date",
        dimmed = editing,
        modifier = modifier,
    )
}

/**
 * The home clock as designed: the tracked mono date line and the Doto figure, with an optional
 * dimmed state for edit mode. Fixtures pass the design's own strings.
 */
@Composable
fun HomeClockHeader(
    time: String,
    dateLine: String,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    semanticsLabel: String? = "$time, $dateLine",
) {
    val typography = LauncherTheme.typography
    val colors = LauncherTheme.colors
    var columnModifier = modifier
        .fillMaxWidth()
    if (dimmed) columnModifier = columnModifier.graphicsLayer { alpha = 0.35f }
    if (semanticsLabel != null) {
        columnModifier = columnModifier.clearAndSetSemantics { contentDescription = semanticsLabel }
    }
    Column(modifier = columnModifier) {
        Text(
            text = dateLine,
            style = typography.section,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = time,
            style = typography.clock,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

private fun formatterFor(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/**
 * The current time, renewed when the minute, the clock or the time zone changes. The system's
 * tick broadcast drives it, so nothing runs between minutes or while the screen is off.
 */
@Composable
private fun currentMinute(context: Context): ZonedDateTime {
    // A plain state, not a delegated var: HotSwan's interpreter drops the accessor a delegated var
    // needs when the receiver below writes it, and the debug build crashed on every minute tick.
    val now = remember { mutableStateOf(ZonedDateTime.now()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now.value = ZonedDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        // The minute may have turned between the first read and the registration.
        now.value = ZonedDateTime.now()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now.value
}
