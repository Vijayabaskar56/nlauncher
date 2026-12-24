package com.vijayabaskar.nlauncher.ui.home

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.ui.home.clock.ClockBattery
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import com.vijayabaskar.nlauncher.ui.home.clock.clockBattery
import com.vijayabaskar.nlauncher.ui.home.clock.nextAlarmText
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Weekday, day and month, in whatever order the locale writes them. */
private const val DATE_SKELETON = "EEEEdMMMM"
private const val SHORT_DATE_SKELETON = "EEEdMMM"
private const val DAY_MONTH_SKELETON = "dMMMM"
private const val TIME_SKELETON_12 = "hm"
private const val TIME_SKELETON_24 = "Hm"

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

/** A fixed clock for screenshots; Home leaves it null and shows the live time. */
internal val LocalPinnedClock = staticCompositionLocalOf<ClockModel?> { null }

/**
 * The Home clock in the chosen [face], fitted into [rowHeight]: the time, the date and, when
 * [showNextAlarm] is on and an alarm is set, the next alarm, all in the phone's own formats. With
 * [showBattery] on it also shows the battery, followed only while [isShowing] says Home is in front.
 */
@Composable
fun HomeClock(
    face: ClockFace,
    showNextAlarm: Boolean,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    showBattery: Boolean = false,
    isShowing: () -> Boolean = { true },
    editFraction: () -> Float = { 0f },
) {
    val pinned = LocalPinnedClock.current
    if (pinned != null) {
        HomeClockFace(face, pinned, rowHeight, modifier, editFraction)
        return
    }
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = rememberClockTime(context)
    val alarmAt = if (showNextAlarm) nextAlarm(context) else null
    val is24Hour = DateFormat.is24HourFormat(context)
    val model = remember(now, alarmAt, locale, is24Hour) { clockModel(now, alarmAt, locale, is24Hour) }
    val battery = if (showBattery) batteryNow(context, isShowing()) else null
    HomeClockFace(face, if (battery == null) model else model.withBattery(battery), rowHeight, modifier, editFraction)
}

/** The clock with [battery] on its date line and at the end of what a screen reader says. */
@Composable
private fun ClockModel.withBattery(battery: ClockBattery): ClockModel {
    val spoken = if (battery.charging) R.string.clock_battery_charging_spoken else R.string.clock_battery_spoken
    return copy(battery = battery, description = stringResource(spoken, description, battery.percent))
}

/** Everything a face shows for [now], with the next alarm when [alarmAt] is set. */
internal fun clockModel(now: ZonedDateTime, alarmAt: ZonedDateTime?, locale: Locale, is24Hour: Boolean): ClockModel {
    val time = formatClockTime(now, locale, is24Hour)
    val alarm = alarmAt?.let { at ->
        nextAlarmText(
            now = now,
            alarm = at,
            time = at.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) TIME_SKELETON_24 else TIME_SKELETON_12), locale)),
            weekday = at.format(DateTimeFormatter.ofPattern("EEE", locale)),
        )
    }
    return ClockModel(
        time = time,
        hour = now.hour,
        minute = now.minute,
        shortDate = now.format(formatterFor(locale, SHORT_DATE_SKELETON)).uppercase(locale),
        weekday = now.format(DateTimeFormatter.ofPattern("EEEE", locale)),
        dayMonth = now.format(formatterFor(locale, DAY_MONTH_SKELETON)),
        alarm = alarm,
        description = "$time, ${now.format(formatterFor(locale, DATE_SKELETON))}",
    )
}

private fun formatterFor(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/**
 * The current time, renewed when the minute, the clock or the time zone changes. The system's
 * tick broadcast drives it, so nothing runs between minutes or while the screen is off.
 */
@Composable
internal fun rememberClockTime(
    context: Context,
    readTime: () -> ZonedDateTime = { ZonedDateTime.now() },
): ZonedDateTime {
    // A plain state, not a delegated var: HotSwan's interpreter drops the accessor a delegated var
    // needs when the receiver below writes it, and the debug build crashed on every minute tick.
    val now = remember { mutableStateOf(readTime()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now.value = readTime()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        // The minute may have turned between the first read and the registration.
        now.value = readTime()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now.value
}

/**
 * When the next alarm rings, renewed when the system announces a change, or null when none is
 * set. The alarm clock app reports it through [AlarmManager.getNextAlarmClock].
 */
@Composable
private fun nextAlarm(context: Context): ZonedDateTime? {
    val alarm = remember { mutableStateOf(readNextAlarm(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                alarm.value = readNextAlarm(context)
            }
        }
        context.registerReceiver(receiver, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED))
        alarm.value = readNextAlarm(context)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return alarm.value
}

/**
 * The battery, renewed by the system's broadcast while Home is in front ([isShowing]) and the
 * launcher is on screen, and by nothing at any other time. The broadcast is sticky, so the level is
 * known the moment the receiver registers. Null on a phone that reports no level.
 */
@Composable
private fun batteryNow(context: Context, isShowing: Boolean): ClockBattery? {
    val battery = remember { mutableStateOf(batteryIn(context.registerReceiver(null, BatteryChanges))) }
    if (isShowing) {
        LifecycleStartEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    battery.value = batteryIn(intent)
                }
            }
            battery.value = batteryIn(context.registerReceiver(receiver, BatteryChanges))
            onStopOrDispose { context.unregisterReceiver(receiver) }
        }
    }
    return battery.value
}

private val BatteryChanges = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

private fun batteryIn(change: Intent?): ClockBattery? {
    if (change == null) return null
    val status = change.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
    return clockBattery(
        level = change.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
        scale = change.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        // Full is reported only while the phone is still plugged in.
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
    )
}

private fun readNextAlarm(context: Context): ZonedDateTime? {
    val manager = context.getSystemService(AlarmManager::class.java) ?: return null
    val trigger = runCatching { manager.nextAlarmClock?.triggerTime }.getOrNull() ?: return null
    return ZonedDateTime.ofInstant(Instant.ofEpochMilli(trigger), ZoneId.systemDefault())
}
