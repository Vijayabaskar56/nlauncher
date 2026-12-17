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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.core.os.ConfigurationCompat
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val HOME_CLOCK_KEY = "home:clock"

/** Weekday, day and month, in whatever order the locale writes them. */
private const val DATE_SKELETON = "EEEEdMMMM"
private const val TIME_SKELETON_12 = "hm"
private const val TIME_SKELETON_24 = "Hm"

/** The time and the date, in the phone's own format, lined up with the grid below. */
@Composable
fun HomeClock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = currentMinute(context)
    val is24Hour = DateFormat.is24HourFormat(context)
    val time = remember(now, locale, is24Hour) {
        now.format(formatterFor(locale, if (is24Hour) TIME_SKELETON_24 else TIME_SKELETON_12))
    }
    val date = remember(now.toLocalDate(), locale) { now.format(formatterFor(locale, DATE_SKELETON)) }
    val typography = LauncherTheme.typography
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val shadow = remember(colors, density) { colors.iconLabelShadow.toShadow(density) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = HomeMetrics.labelGap)
            // Read as one phrase, not as two unrelated texts.
            .clearAndSetSemantics { contentDescription = "$time, $date" },
    ) {
        Text(
            text = time,
            style = typography.clock.copy(shadow = shadow),
            color = colors.text,
            maxLines = 1,
        )
        Text(
            text = date,
            style = typography.widgetTitle.copy(shadow = shadow),
            color = colors.textSecondary,
            maxLines = 1,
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
