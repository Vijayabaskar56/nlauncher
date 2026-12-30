package com.vijayabaskar.nlauncher.ui.home

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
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
import com.vijayabaskar.nlauncher.ui.home.clock.ClockFaceTap
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import com.vijayabaskar.nlauncher.ui.home.clock.clockBattery
import com.vijayabaskar.nlauncher.ui.home.clock.nextAlarmText
import java.time.Instant
import java.time.LocalTime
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
    fitToPlate: Boolean = false,
    tap: ClockFaceTap? = null,
) {
    val pinned = LocalPinnedClock.current
    if (pinned != null) {
        HomeClockFace(face, pinned, rowHeight, modifier, editFraction, fitToPlate, tap)
        return
    }
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = rememberClockTime(context)
    val alarmAt = if (showNextAlarm) nextAlarm(context) else null
    val is24Hour = DateFormat.is24HourFormat(context)
    val model = remember(now, alarmAt, locale, is24Hour) { clockModel(now, alarmAt, locale, is24Hour) }
    val battery = if (showBattery) batteryNow(context, isShowing()) else null
    HomeClockFace(face, if (battery == null) model else model.withBattery(battery), rowHeight, modifier, editFraction, fitToPlate, tap)
}

/**
 * The Home clock for a preview in Settings. An alarm or battery that is switched on always shows, with
 * a made-up one while the phone has no alarm set, so the switch is seen to do something.
 */
@Composable
internal fun HomeClockPreview(face: ClockFace, showNextAlarm: Boolean, showBattery: Boolean, rowHeight: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val now = rememberClockTime(context)
    val alarmAt = nextAlarm(context) ?: now.plusDays(1).with(SampleAlarm)
    val is24Hour = DateFormat.is24HourFormat(context)
    val model = LocalPinnedClock.current ?: remember(now, alarmAt, locale, is24Hour) { clockModel(now, alarmAt, locale, is24Hour) }
    val battery = batteryNow(context, isShowing = true) ?: SampleBattery
    HomeClockFace(
        face = face,
        model = model.copy(alarm = model.alarm.takeIf { showNextAlarm }, battery = (model.battery ?: battery).takeIf { showBattery }),
        rowHeight = rowHeight,
        modifier = modifier,
    )
}

private val SampleAlarm: LocalTime = LocalTime.of(7, 0)
private val SampleBattery = ClockBattery(percent = 80, charging = false)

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
    val actions = remember { listOf(Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED) }
    return rememberBroadcastValue(context, actions, readTime)
}

/** What [read] gives, read again on each of [actions] and on return to the launcher; nothing is heard while it is hidden. */
@Composable
private fun <T> rememberBroadcastValue(context: Context, actions: List<String>, read: () -> T): T {
    // A plain state, not a delegated var: HotSwan's interpreter drops the accessor a delegated var
    // needs when the receiver below writes it, and the debug build crashed on every minute tick.
    val shown = remember { mutableStateOf(read()) }
    LifecycleStartEffect(context, actions) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                shown.value = read()
            }
        }
        context.registerReceiver(receiver, IntentFilter().apply { actions.forEach(::addAction) })
        // It may have changed between the last read and the registration.
        shown.value = read()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return shown.value
}

/**
 * When the next alarm rings, renewed when the system announces a change, or null when none is
 * set. The alarm clock app reports it through [AlarmManager.getNextAlarmClock].
 */
@Composable
private fun nextAlarm(context: Context): ZonedDateTime? {
    val actions = remember { listOf(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) }
    return rememberBroadcastValue(context, actions) { readNextAlarm(context) }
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
