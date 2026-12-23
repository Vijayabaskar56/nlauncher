package com.vijayabaskar.nlauncher.commands

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * What a typed query is, for the quick actions it offers: something to call, mail, open, wake up
 * at, time, put in the calendar or find on a map, or else plain text. Plain Kotlin, so the rules
 * run in JVM unit tests.
 */
sealed interface QueryKind {
    /** A phone number as typed, formatting kept, so the dialler shows what the user wrote. */
    data class PhoneNumber(val number: String) : QueryKind

    data class EmailAddress(val address: String) : QueryKind

    data class Link(val link: OpenLink) : QueryKind

    /** A time on the clock, [hour] 0..23. */
    data class TimeOfDay(val hour: Int, val minute: Int) : QueryKind

    /** A span of time for a timer, 1 second to a day. */
    data class Duration(val seconds: Int) : QueryKind

    /** A day, with the words typed around it as a title, such as `dinner` in `dinner tomorrow`. */
    data class Day(val date: LocalDate, val title: String?) : QueryKind

    data class Coordinates(val latitude: Double, val longitude: Double) : QueryKind

    data class Text(val text: String) : QueryKind
}

/**
 * What [query] is, or null when it is blank. [today] anchors relative days (`tomorrow`, `friday`,
 * `24 dec`); [dayFirst] reads `3/2` as 3 February, as most locales do, or as March 2 when false.
 * The checks run from the most to the least specific, so a date or a time is never read as a
 * phone number and a sum or a decimal never is either.
 */
fun classifyQuery(query: String, today: LocalDate, dayFirst: Boolean = true): QueryKind? {
    val text = query.trim()
    if (text.isEmpty() || text.length > MAX_QUERY_LENGTH) return if (text.isEmpty()) null else QueryKind.Text(text)
    linkIn(text)?.let { link -> return QueryKind.Link(link) }
    if (EMAIL.matches(text)) return QueryKind.EmailAddress(text)
    return coordinatesIn(text)
        ?: timeIn(text)
        ?: durationIn(text)
        ?: dayIn(text, today, dayFirst)
        ?: phoneNumberIn(text)
        ?: QueryKind.Text(text)
}

/** Whether [dayFirst] suits [locale]: false only where dates are written month first. */
fun readsDayFirst(locale: Locale): Boolean = locale.country !in MONTH_FIRST_COUNTRIES

private const val MAX_QUERY_LENGTH = 256
private val MONTH_FIRST_COUNTRIES = setOf("US", "PH", "FM", "MH", "PW", "BZ")
private val WHITESPACE = Regex("\\s+")

private val EMAIL = Regex("[A-Za-z0-9._%+\\-]+@(?:[A-Za-z0-9](?:[A-Za-z0-9\\-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}")

// Phone numbers.

private const val MIN_PHONE_DIGITS = 5
private const val MAX_PHONE_DIGITS = 15

/**
 * Digits with the usual formatting: spaces, dashes, brackets, dots between groups and a leading
 * `+`. Five digits or more, fifteen at most (the international limit), so a year or a small sum
 * is not a number. One dot reads as a decimal, so a dotted number needs two or more.
 */
private fun phoneNumberIn(text: String): QueryKind.PhoneNumber? {
    val body = text.removePrefix("+")
    if (body.any { character -> character !in PHONE_CHARACTERS }) return null
    // Null while only the + is typed.
    val first = body.firstOrNull() ?: return null
    if (!first.isDigit() && first != '(') return null
    val digits = body.count(Char::isDigit)
    if (digits !in MIN_PHONE_DIGITS..MAX_PHONE_DIGITS) return null
    if (body.count { character -> character == '.' } == 1) return null
    // Shaped like a date that does not exist, such as month 13: a typo, not a number to call.
    if (ISO_DATE.matches(text)) return null
    return QueryKind.PhoneNumber(text)
}

private const val PHONE_CHARACTERS = "0123456789 -().\u00A0"

// Coordinates.

// ASCII digits only, here and below: Android's `\d` also matches other scripts' digits ("١٠"), which toDouble refuses.
private val COORDINATES = Regex("(?:geo:)?(-?[0-9]{1,2}\\.[0-9]+)\\s*(?:,\\s*|\\s+)(-?[0-9]{1,3}\\.[0-9]+)", RegexOption.IGNORE_CASE)
private const val MAX_LATITUDE = 90.0
private const val MAX_LONGITUDE = 180.0

/** Two decimals, latitude then longitude, as maps apps copy them. Whole numbers are too likely to be something else. */
private fun coordinatesIn(text: String): QueryKind.Coordinates? {
    val match = COORDINATES.matchEntire(text) ?: return null
    val latitude = match.groupValues[1].toDouble()
    val longitude = match.groupValues[2].toDouble()
    if (kotlin.math.abs(latitude) > MAX_LATITUDE || kotlin.math.abs(longitude) > MAX_LONGITUDE) return null
    return QueryKind.Coordinates(latitude, longitude)
}

// Times of day.

private val TIME = Regex("(?:at\\s+)?([0-9]{1,2})(?:([:.])([0-9]{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?", RegexOption.IGNORE_CASE)
private const val HOURS_PER_HALF_DAY = 12
private const val LAST_HOUR = 23
private const val LAST_MINUTE = 59

/**
 * `7am`, `7:30 pm`, `7.30 a.m.` or the 24-hour `16:30`. Without am or pm it needs a colon, so a
 * bare number or a decimal such as `7.30` is not a time.
 */
private fun timeIn(text: String): QueryKind.TimeOfDay? {
    val match = TIME.matchEntire(text) ?: return null
    val (hourText, separator, minuteText, meridiemText) = match.destructured
    val hour = hourText.toInt()
    val minute = minuteText.ifEmpty { "0" }.toInt()
    if (minute > LAST_MINUTE) return null
    val meridiem = meridiemText.lowercase(Locale.ROOT).replace(".", "")
    return when {
        meridiem.isEmpty() -> if (separator == ":" && hour <= LAST_HOUR) QueryKind.TimeOfDay(hour, minute) else null
        hour !in 1..HOURS_PER_HALF_DAY -> null
        else -> {
            val morningHour = hour % HOURS_PER_HALF_DAY
            QueryKind.TimeOfDay(if (meridiem == "pm") morningHour + HOURS_PER_HALF_DAY else morningHour, minute)
        }
    }
}

// Durations.

private const val SECONDS_PER_DAY = 86_400
private val DURATION_PART = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*([a-z]*)")
private val TIMER_WORD = Regex("^timer\\s+|\\s+timer$")

/** Seconds in one of each unit, by every way it is typed. */
private val DURATION_UNITS: Map<String, Int> = buildMap {
    listOf("h", "hr", "hrs", "hour", "hours").forEach { name -> put(name, 3_600) }
    listOf("m", "min", "mins", "minute", "minutes").forEach { name -> put(name, 60) }
    listOf("s", "sec", "secs", "second", "seconds").forEach { name -> put(name, 1) }
}

/**
 * `10 min`, `1h30`, `1 hr 30 min 30 sec`, with an optional `timer` before or after. Units go from
 * hours down, each once; a bare number after hours counts minutes, after minutes seconds. Up to a
 * day, as the clock app's timer takes.
 */
private fun durationIn(text: String): QueryKind.Duration? {
    val spoken = text.lowercase(Locale.ROOT).replace(TIMER_WORD, "")
    var position = 0
    var total = 0.0
    var lastUnit = Int.MAX_VALUE
    while (position < spoken.length) {
        if (spoken[position].isWhitespace()) {
            position++
            continue
        }
        val part = DURATION_PART.matchAt(spoken, position) ?: return null
        val (amountText, unitText) = part.destructured
        val unit = when {
            unitText.isNotEmpty() -> DURATION_UNITS[unitText] ?: return null
            lastUnit == 3_600 -> 60
            lastUnit == 60 -> 1
            else -> return null
        }
        if (unit >= lastUnit) return null
        total += amountText.toDouble() * unit
        lastUnit = unit
        position = part.range.last + 1
    }
    val seconds = total.toInt()
    return if (lastUnit != Int.MAX_VALUE && seconds in 1..SECONDS_PER_DAY) QueryKind.Duration(seconds) else null
}

// Days.

private val ISO_DATE = Regex("([0-9]{4})-([0-9]{1,2})-([0-9]{1,2})")
private val SLASH_DATE = Regex("([0-9]{1,2})/([0-9]{1,2})(?:/([0-9]{4}))?")
private val DOTTED_DATE = Regex("([0-9]{1,2})\\.([0-9]{1,2})\\.([0-9]{4})")
private val DAY_OF_MONTH = Regex("([0-9]{1,2})(?:st|nd|rd|th)?")
private val YEAR = Regex("[0-9]{4}")
private const val MAX_DATE_WORDS = 3
private val TITLE_JOINERS = setOf("on", "at")

private val MONTHS: Map<String, Int> = buildMap {
    val names = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )
    names.forEachIndexed { index, name ->
        put(name, index + 1)
        put(name.take(3), index + 1)
    }
    put("sept", 9)
}

/** Full names only: `sun`, `sat` and `wed` are ordinary words too often. */
private val WEEKDAYS: Map<String, DayOfWeek> = DayOfWeek.entries.associateBy { day -> day.name.lowercase(Locale.ROOT) }

/**
 * A day typed alone, or at either end of the query with the other words as a title (`dinner
 * tomorrow`, `party on 24 dec`). The longest reading wins, at the end before the start.
 */
private fun dayIn(text: String, today: LocalDate, dayFirst: Boolean): QueryKind.Day? {
    val words = text.split(WHITESPACE)
    for (length in minOf(MAX_DATE_WORDS, words.size) downTo 1) {
        dateOf(words.takeLast(length), today, dayFirst)?.let { date ->
            return QueryKind.Day(date, titleOf(words.dropLast(length)))
        }
        if (length < words.size) {
            dateOf(words.take(length), today, dayFirst)?.let { date ->
                return QueryKind.Day(date, titleOf(words.drop(length)))
            }
        }
    }
    return null
}

private fun titleOf(words: List<String>): String? {
    val kept = words.toMutableList()
    while (kept.isNotEmpty() && kept.last().lowercase(Locale.ROOT) in TITLE_JOINERS) kept.removeAt(kept.lastIndex)
    while (kept.isNotEmpty() && kept.first().lowercase(Locale.ROOT) in TITLE_JOINERS) kept.removeAt(0)
    return kept.joinToString(" ").ifEmpty { null }
}

private fun dateOf(phrase: List<String>, today: LocalDate, dayFirst: Boolean): LocalDate? {
    val words = phrase.map { word -> word.lowercase(Locale.ROOT).trimEnd(',') }
    return when (words.size) {
        1 -> singleWordDate(words.single(), today, dayFirst)
        2 -> dayAndMonth(words[0], words[1], year = null, today) ?: dayAndMonth(words[1], words[0], year = null, today)
        3 -> {
            val year = words[2].takeIf(YEAR::matches)?.toInt() ?: return null
            dayAndMonth(words[0], words[1], year, today) ?: dayAndMonth(words[1], words[0], year, today)
        }
        else -> null
    }
}

private fun singleWordDate(word: String, today: LocalDate, dayFirst: Boolean): LocalDate? {
    when (word) {
        "today" -> return today
        "tomorrow" -> return today.plusDays(1)
    }
    WEEKDAYS[word]?.let { weekday -> return today.with(TemporalAdjusters.nextOrSame(weekday)) }
    ISO_DATE.matchEntire(word)?.let { match ->
        val (year, month, day) = match.destructured
        return dateOrNull(year.toInt(), month.toInt(), day.toInt())
    }
    SLASH_DATE.matchEntire(word)?.let { match ->
        val (first, second, year) = match.destructured
        val (day, month) = if (dayFirst) first.toInt() to second.toInt() else second.toInt() to first.toInt()
        return if (year.isEmpty()) nextDate(month, day, today) else dateOrNull(year.toInt(), month, day)
    }
    DOTTED_DATE.matchEntire(word)?.let { match ->
        val (day, month, year) = match.destructured
        return dateOrNull(year.toInt(), month.toInt(), day.toInt())
    }
    return null
}

private fun dayAndMonth(dayWord: String, monthWord: String, year: Int?, today: LocalDate): LocalDate? {
    val month = MONTHS[monthWord] ?: return null
    val day = DAY_OF_MONTH.matchEntire(dayWord)?.groupValues?.get(1)?.toInt() ?: return null
    return if (year == null) nextDate(month, day, today) else dateOrNull(year, month, day)
}

/** [month] [day] this year, or next year once this year's has passed. */
private fun nextDate(month: Int, day: Int, today: LocalDate): LocalDate? {
    val thisYear = dateOrNull(today.year, month, day)
    return when {
        thisYear == null -> dateOrNull(today.year + 1, month, day)
        thisYear.isBefore(today) -> dateOrNull(today.year + 1, month, day)
        else -> thisYear
    }
}

private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? = try {
    LocalDate.of(year, month, day)
} catch (_: DateTimeException) {
    null
}
