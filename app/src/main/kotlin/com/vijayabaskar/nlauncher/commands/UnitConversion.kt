package com.vijayabaskar.nlauncher.commands

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale

/** The conversion [query] asks for, such as `5 km in miles`, or null when it asks for none. */
fun convertUnits(query: String): Conversion? {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || trimmed.length > MAX_QUERY_LENGTH) return null
    val numberMatch = NUMBER.find(trimmed) ?: return null
    val amount = numberMatch.value.replace(",", "").toBigDecimal()
    val words = trimmed.substring(numberMatch.range.last + 1)
        .lowercase(Locale.ROOT)
        .replace(SYMBOL_CONNECTOR, " = ")
        .split(WHITESPACE)
        .filter(String::isNotEmpty)

    // Try each connector from the left, so `12 in in cm` reads its first `in` as inches.
    for ((index, word) in words.withIndex()) {
        if (word !in CONNECTORS) continue
        val sourceName = words.subList(0, index).joinToString(" ")
        val targetName = words.subList(index + 1, words.size).joinToString(" ")
        val (source, target) = sameKindPair(sourceName, targetName) ?: continue
        val converted = target.fromBase(source.toBase(amount))
        return Conversion(
            amount = "${plainAmount(amount)} ${source.symbol}",
            answer = "${roundedAmount(converted)} ${target.symbol}",
        )
    }
    return null
}

/**
 * One unit. An amount `x` in it is `x * factor + offset` in its kind's base unit. Base units are
 * chosen so every factor and offset is a terminating decimal and exact where the definition is.
 */
private class MeasureUnit(
    val kind: MeasureKind,
    val symbol: String,
    val factor: BigDecimal,
    val offset: BigDecimal,
    val names: List<String>,
) {
    fun toBase(amount: BigDecimal): BigDecimal = amount * factor + offset

    fun fromBase(amount: BigDecimal): BigDecimal = (amount - offset).divide(factor, MathContext.DECIMAL128)
}

private enum class MeasureKind { LENGTH, MASS, TEMPERATURE, VOLUME, AREA, SPEED, TIME, DATA, ENERGY }

/**
 * A unit of [kind]. [names] are matched case-insensitively. Words get an `s` plural for free;
 * irregular plurals are listed. Order within a kind does not matter, but across kinds the first
 * unit listed for a shared name is the one picked when the other unit does not settle it.
 */
private fun MeasureKind.unit(symbol: String, factor: String, vararg names: String, offset: String = "0") =
    MeasureUnit(this, symbol, BigDecimal(factor), BigDecimal(offset), listOf(symbol, *names))

private val UNITS: List<MeasureUnit> = with(MeasureKind.LENGTH) {
    // Base: metre.
    listOf(
        unit("mm", "0.001", "millimeter", "millimetre"),
        unit("cm", "0.01", "centimeter", "centimetre"),
        unit("m", "1", "meter", "metre"),
        unit("km", "1000", "kilometer", "kilometre"),
        unit("in", "0.0254", "inch", "inches"),
        unit("ft", "0.3048", "foot", "feet"),
        unit("yd", "0.9144", "yard", "yds"),
        unit("mi", "1609.344", "mile"),
        unit("nmi", "1852", "nautical mile"),
    )
} + with(MeasureKind.MASS) {
    // Base: gram. `oz` is listed here before fluid ounces, so ounces are mass unless the other
    // unit is a volume.
    listOf(
        unit("mg", "0.001", "milligram"),
        unit("g", "1", "gram", "gm"),
        unit("kg", "1000", "kilogram", "kilo"),
        unit("t", "1000000", "tonne", "metric ton"),
        unit("oz", "28.349523125", "ounce"),
        unit("lb", "453.59237", "pound", "lbs"),
        unit("st", "6350.29318", "stone"),
    )
} + with(MeasureKind.TEMPERATURE) {
    // Base: degrees Rankine, so every factor and offset is exact (a Celsius degree is 1.8 of them).
    // `c` means Celsius, never cups, and `k` means kelvin.
    listOf(
        unit("°C", "1.8", "c", "celsius", "degree celsius", "degrees celsius", offset = "491.67"),
        unit("°F", "1", "f", "fahrenheit", "degree fahrenheit", "degrees fahrenheit", offset = "459.67"),
        unit("K", "1.8", "°k", "kelvin"),
    )
} + with(MeasureKind.VOLUME) {
    // Base: millilitre. Cups, spoons, fluid ounces, pints, quarts and gallons are US customary.
    listOf(
        unit("mL", "1", "milliliter", "millilitre"),
        unit("L", "1000", "liter", "litre"),
        unit("tsp", "4.92892159375", "teaspoon"),
        unit("tbsp", "14.78676478125", "tablespoon"),
        unit("cup", "236.5882365"),
        unit("fl oz", "29.5735295625", "floz", "fluid ounce", "oz", "ounce"),
        unit("pt", "473.176473", "pint"),
        unit("qt", "946.352946", "quart"),
        unit("gal", "3785.411784", "gallon"),
    )
} + with(MeasureKind.AREA) {
    // Base: square metre.
    listOf(
        unit("cm²", "0.0001", "cm2", "sq cm", "square centimeter", "square centimetre"),
        unit("m²", "1", "m2", "sq m", "square meter", "square metre"),
        unit("km²", "1000000", "km2", "sq km", "square kilometer", "square kilometre"),
        unit("in²", "0.00064516", "in2", "sq in", "square inch", "square inches"),
        unit("ft²", "0.09290304", "ft2", "sq ft", "square foot", "square feet"),
        unit("yd²", "0.83612736", "yd2", "sq yd", "square yard"),
        unit("mi²", "2589988.110336", "mi2", "sq mi", "square mile"),
        unit("ac", "4046.8564224", "acre"),
        unit("ha", "10000", "hectare"),
    )
} + with(MeasureKind.SPEED) {
    // Base: km/h, so a metre per second (3.6 km/h) is exact.
    listOf(
        unit("m/s", "3.6", "mps", "meter per second", "meters per second", "metre per second", "metres per second"),
        unit("km/h", "1", "kph", "kmh", "kmph", "kilometer per hour", "kilometers per hour", "kilometre per hour", "kilometres per hour"),
        unit("mph", "1.609344", "mile per hour", "miles per hour"),
        unit("kn", "1.852", "knot", "kt"),
    )
} + with(MeasureKind.TIME) {
    // Base: second.
    listOf(
        unit("ms", "0.001", "millisecond"),
        unit("s", "1", "sec", "second"),
        unit("min", "60", "minute"),
        unit("h", "3600", "hr", "hour"),
        unit("d", "86400", "day"),
        unit("wk", "604800", "week"),
    )
} + with(MeasureKind.DATA) {
    // Base: byte. kB to TB are powers of 1000 and KiB to TiB powers of 1024. Names match
    // case-insensitively, so `mb` is megabytes and bits must be spelled out (`bit`, `kbit`).
    listOf(
        unit("bit", "0.125"),
        unit("kbit", "125", "kilobit"),
        unit("Mbit", "125000", "megabit"),
        unit("Gbit", "125000000", "gigabit"),
        unit("B", "1", "byte"),
        unit("kB", "1000", "kilobyte"),
        unit("MB", "1000000", "megabyte"),
        unit("GB", "1000000000", "gigabyte"),
        unit("TB", "1000000000000", "terabyte"),
        unit("KiB", "1024", "kibibyte"),
        unit("MiB", "1048576", "mebibyte"),
        unit("GiB", "1073741824", "gibibyte"),
        unit("TiB", "1099511627776", "tebibyte"),
    )
} + with(MeasureKind.ENERGY) {
    // Base: joule. A calorie is the thermochemical 4.184 J; `kcal` is the food Calorie.
    listOf(
        unit("J", "1", "joule"),
        unit("kJ", "1000", "kilojoule"),
        unit("cal", "4.184", "calorie"),
        unit("kcal", "4184", "kilocalorie"),
        unit("Wh", "3600", "watt hour"),
        unit("kWh", "3600000", "kilowatt hour"),
    )
}

/** Every name a unit answers to, lowercased, mapped to the units it may mean, most common first. */
private val UNITS_BY_NAME: Map<String, List<MeasureUnit>> = buildMap<String, MutableList<MeasureUnit>> {
    for (unit in UNITS) {
        val names = unit.names.map { name -> name.lowercase(Locale.ROOT) }
        val plurals = names.filter { name -> name.length > 2 && !name.endsWith("s") }.map { name -> name + "s" }
        for (name in (names + plurals).distinct()) getOrPut(name) { mutableListOf() }.add(unit)
    }
}

/** The units [sourceName] and [targetName] mean when read as the same kind, or null. */
private fun sameKindPair(sourceName: String, targetName: String): Pair<MeasureUnit, MeasureUnit>? {
    val sources = UNITS_BY_NAME[sourceName] ?: return null
    val targets = UNITS_BY_NAME[targetName] ?: return null
    for (source in sources) {
        val target = targets.firstOrNull { candidate -> candidate.kind == source.kind } ?: continue
        return source to target
    }
    return null
}

/** The amount as typed, without trailing zeros. */
private fun plainAmount(amount: BigDecimal): String =
    if (amount.signum() == 0) "0" else amount.stripTrailingZeros().toPlainString()

/**
 * About [SIGNIFICANT_DIGITS] significant digits, but never fewer than every whole digit, so
 * `1609344` stays whole. Values below one keep [SIGNIFICANT_DIGITS] significant digits, so a
 * tiny value never rounds to zero.
 */
private fun roundedAmount(amount: BigDecimal): String {
    if (amount.signum() == 0) return "0"
    val wholeDigits = amount.precision() - amount.scale()
    val rounded = if (wholeDigits > 0) {
        amount.setScale(maxOf(0, SIGNIFICANT_DIGITS - wholeDigits), RoundingMode.HALF_UP)
    } else {
        amount.round(MathContext(SIGNIFICANT_DIGITS, RoundingMode.HALF_UP))
    }
    return plainAmount(rounded)
}

/** Longer text is a search, not a conversion; the bound keeps every keystroke cheap. */
private const val MAX_QUERY_LENGTH = 80
private const val SIGNIFICANT_DIGITS = 6

/**
 * A leading number: `.` decimals, an optional minus, and commas only in groups of three. ASCII
 * digits only: Android's `\d` also matches other scripts' digits, which BigDecimal would misread.
 */
private val NUMBER = Regex("""^-?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)?(?:\.[0-9]+)?(?<=[0-9])""")
private val SYMBOL_CONNECTOR = Regex("->|→|=")
private val WHITESPACE = Regex("""\s+""")
private val CONNECTORS = setOf("in", "to", "as", "into", "=")
