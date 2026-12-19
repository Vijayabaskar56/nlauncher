package com.vijayabaskar.nlauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.DOT_LINE_HEIGHT_EM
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

/**
 * The locale's time pattern for the home clock. The figure draws only the time, never a day
 * period, so a 12-hour locale gets "h:mm" rather than "h:mm a".
 */
internal fun clockTimePattern(locale: Locale, is24Hour: Boolean): String {
    val skeleton = if (is24Hour) TIME_SKELETON_24 else TIME_SKELETON_12
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return if (is24Hour) pattern else stripDayPeriod(pattern)
}

/** [pattern] with its unquoted day-period letters (`a`, `A`, `B`) and one adjoining space removed. */
internal fun stripDayPeriod(pattern: String): String {
    val out = StringBuilder()
    var quoted = false
    var index = 0
    while (index < pattern.length) {
        val char = pattern[index]
        when {
            char == '\'' -> {
                quoted = !quoted
                out.append(char)
            }
            !quoted && (char == 'a' || char == 'A' || char == 'B') -> {
                if (out.isNotEmpty() && out.last().isPatternSpace()) out.setLength(out.length - 1)
                while (index + 1 < pattern.length && pattern[index + 1].isPatternSpace()) index++
            }
            else -> out.append(char)
        }
        index++
    }
    return out.toString().trim()
}

private fun Char.isPatternSpace(): Boolean = this == ' ' || this == '\u00A0' || this == '\u202F'

/** The home clock's time without a day period, in the phone's 12/24-hour preference. */
internal fun formatClockTime(now: ZonedDateTime, locale: Locale, is24Hour: Boolean): String =
    now.format(DateTimeFormatter.ofPattern(clockTimePattern(locale, is24Hour), locale))

/** The time and the date, in the phone's own format, lined up with the grid below. */
@Composable
fun HomeClock(
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    editFraction: (() -> Float)? = null,
) {
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = currentMinute(context)
    val is24Hour = DateFormat.is24HourFormat(context)
    val time = remember(now, locale, is24Hour) { formatClockTime(now, locale, is24Hour) }
    val date = remember(now.toLocalDate(), locale) { now.format(formatterFor(locale, DATE_SKELETON)) }
    val shortDate = remember(now.toLocalDate(), locale) {
        now.format(formatterFor(locale, SHORT_DATE_SKELETON)).uppercase(locale)
    }
    HomeClockHeader(
        time = time,
        dateLine = if (editing && editFraction == null) editingDateLine() else shortDate,
        editingDateLine = editingDateLine(),
        editFraction = editFraction,
        semanticsLabel = "$time, $date",
        dimmed = editing && editFraction == null,
        modifier = modifier,
    )
}

/**
 * The home clock as designed: the tracked mono date line and the Doto figure, with an optional
 * dimmed state for edit mode. Fixtures pass the design's own strings. [editFraction] drives the
 * dim and the date/heading crossfade from draw-phase reads so toggling edit mode never recomposes.
 */
@Composable
fun HomeClockHeader(
    time: String,
    dateLine: String,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    semanticsLabel: String? = "$time, $dateLine",
    editingDateLine: String? = null,
    editFraction: (() -> Float)? = null,
) {
    val typography = LauncherTheme.typography
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val fraction: () -> Float = editFraction ?: { if (dimmed) 1f else 0f }
    // Doto's natural line box is taller than the design's 1.05 line height. Compose pins the
    // baseline to the ascent when that happens, while the design centres the leading; lift the
    // figure by the half-leading so its dots sit where the node dump places them.
    val clockLift = with(density) {
        ((typography.clock.fontSize.value * DOT_LINE_HEIGHT_EM - typography.clock.lineHeight.value) / 2f)
            .sp
            .toDp()
    }
    var columnModifier = modifier
        .fillMaxWidth()
        .graphicsLayer {
            val f = fraction().coerceIn(0f, 1f)
            alpha = 1f - (1f - 0.35f) * f
            // Doto's first dots sit left of the text box; an offscreen alpha layer would cut
            // them at the column's edge, so fade each draw instead of the layer.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
    if (semanticsLabel != null) {
        columnModifier = columnModifier.clearAndSetSemantics { contentDescription = semanticsLabel }
    }
    Column(modifier = columnModifier) {
        if (editingDateLine != null) {
            Box {
                Text(
                    text = dateLine,
                    style = typography.section,
                    color = colors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        val f = fraction().coerceIn(0f, 1f)
                        alpha = 1f - f
                        translationY = -f * 4.dp.toPx()
                    },
                )
                Text(
                    text = editingDateLine,
                    style = typography.section,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        val f = fraction().coerceIn(0f, 1f)
                        alpha = f
                        translationY = (1f - f) * 4.dp.toPx()
                    },
                )
            }
        } else {
            Text(
                text = dateLine,
                style = typography.section,
                color = colors.text2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = time,
            style = typography.clock,
            color = colors.text,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier.offset(y = -clockLift),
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
