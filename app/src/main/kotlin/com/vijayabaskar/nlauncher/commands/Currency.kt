package com.vijayabaskar.nlauncher.commands

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

/**
 * Reference rates for one day, as units of each currency per euro. The euro is always present at
 * one, and a rate that is not positive is dropped, so every rate here can divide.
 */
class ExchangeRates(val date: LocalDate, perEuro: Map<String, BigDecimal>) {
    val perEuro: Map<String, BigDecimal> =
        perEuro.filterValues { rate -> rate.signum() > 0 }.mapKeys { (code, _) -> code.uppercase(Locale.ROOT) } +
            (EURO to BigDecimal.ONE)
}

/** An amount in one currency expressed in another, worked out from cached rates. */
data class CurrencyConversion(
    /** The amount as understood, such as `10 USD`. */
    val amount: String,
    /** The converted amount to its currency's decimals, such as `9.34 EUR`. This is what the user copies. */
    val answer: String,
    /** One unit of the source in the target, such as `1 USD = 0.93423 EUR`. */
    val rate: String,
    /** The day the rates are for. Show it: rates are a day old at best. */
    val rateDate: LocalDate,
) : Command

/**
 * How many days old rates dated [rateDate] are on [today], or null while they are the latest the
 * ECB could have published. It skips weekends and TARGET holidays, so the longest normal gap is
 * Maundy Thursday's rates on Easter Tuesday morning, five days; only older rates are called old.
 */
fun staleRateDays(rateDate: LocalDate, today: LocalDate): Long? {
    val days = ChronoUnit.DAYS.between(rateDate, today)
    return days.takeIf { age -> age > MAX_CURRENT_RATE_AGE_DAYS }
}

/**
 * The currency conversion [query] asks for, using [rates], or null when it asks for none or a
 * currency it names has no rate. A bare amount (`100 jpy`, `£5`) converts to [defaultCurrency].
 *
 * Reads `10 usd to eur`, `€20 in inr`, `20€ in inr`, `eur 20 to inr`, `100 jpy`, `usd eur` and
 * `10 usd eur`, with the connectors unit conversion takes.
 */
fun convertCurrency(query: String, rates: ExchangeRates?, defaultCurrency: String): CurrencyConversion? {
    if (rates == null) return null
    val trimmed = query.trim()
    if (trimmed.isEmpty() || trimmed.length > MAX_QUERY_LENGTH) return null
    val words = trimmed.lowercase(Locale.ROOT)
        .replace(SYMBOL_CONNECTOR, " = ")
        .replace(NUMBER_EDGE, " ")
        .split(WHITESPACE)
        .filter(String::isNotEmpty)
    val default = defaultCurrency.uppercase(Locale.ROOT)
    val lookup = CurrencyLookup(rates, default)

    var index = 0
    var source = words.getOrNull(index)?.let(lookup::codeFor)?.also { index++ }
    val typedAmount = words.getOrNull(index)?.let(::amountOf)?.also { index++ }
    if (source == null) source = words.getOrNull(index)?.let(lookup::codeFor)?.also { index++ }
    if (source == null) return null

    val hasConnector = words.getOrNull(index) in CONNECTORS
    if (hasConnector) index++
    val targetWords = words.drop(index)
    val target = when {
        targetWords.isNotEmpty() -> lookup.codeFor(targetWords.joinToString(" ")) ?: return null
        hasConnector || typedAmount == null -> return null
        else -> default.takeIf { code -> code in rates.perEuro } ?: return null
    }
    if (source == target) return null

    val amount = typedAmount ?: BigDecimal.ONE
    val unitRate = rates.perEuro.getValue(target).divide(rates.perEuro.getValue(source), MathContext.DECIMAL128)
    return CurrencyConversion(
        amount = "${plainAmount(amount)} $source",
        answer = "${moneyAmount(amount * unitRate, target)} $target",
        rate = "1 $source = ${plainAmount(unitRate.round(RATE_PRECISION))} $target",
        rateDate = rates.date,
    )
}

/** The currency of [locale]'s country, or US dollars when it names no country. */
fun defaultCurrencyFor(locale: Locale): String = try {
    Currency.getInstance(locale)?.currencyCode ?: FALLBACK_CURRENCY
} catch (_: IllegalArgumentException) {
    FALLBACK_CURRENCY
}

/** Reads a currency word: an ISO code that has a rate, a symbol or a name. */
private class CurrencyLookup(private val rates: ExchangeRates, private val default: String) {
    fun codeFor(word: String): String? {
        val isoCode = word.uppercase(Locale.ROOT)
        if (isoCode.length == ISO_CODE_LENGTH && isoCode in rates.perEuro) return isoCode
        return aliasFor(word)?.takeIf { code -> code in rates.perEuro }
    }

    private fun aliasFor(word: String): String? = when (word) {
        "$", "dollar", "dollars", "buck", "bucks" -> default.takeIf { code -> code in DOLLAR_CURRENCIES } ?: "USD"
        "¥", "￥" -> if (default == "CNY") "CNY" else "JPY"
        "kr" -> default.takeIf { code -> code in KRONA_CURRENCIES }
        "peso", "pesos" -> if (default == "PHP") "PHP" else "MXN"
        "krone", "kroner" -> if (default == "DKK") "DKK" else "NOK"
        else -> ALIASES[word]
    }
}

private const val EURO = "EUR"
internal const val FALLBACK_CURRENCY = "USD"
private const val ISO_CODE_LENGTH = 3
private const val DEFAULT_DECIMALS = 2
private const val MAX_CURRENT_RATE_AGE_DAYS = 5L

/** Longer text is a search, not a conversion; the bound keeps every keystroke cheap. */
private const val MAX_QUERY_LENGTH = 80

private val RATE_PRECISION = MathContext(6, RoundingMode.HALF_UP)

/** Used when a result rounds to zero at its currency's decimals but is not zero. */
private val TINY_PRECISION = MathContext(2, RoundingMode.HALF_UP)

private val DOLLAR_CURRENCIES = setOf("USD", "AUD", "CAD", "NZD", "SGD", "HKD")
private val KRONA_CURRENCIES = setOf("SEK", "NOK", "DKK", "ISK")

/** Unambiguous symbols and names, lowercased. Ambiguous ones are settled by the default in [CurrencyLookup]. */
private val ALIASES: Map<String, String> = mapOf(
    "€" to "EUR", "euro" to "EUR", "euros" to "EUR",
    "£" to "GBP", "pound" to "GBP", "pounds" to "GBP", "quid" to "GBP",
    "us$" to "USD", "a$" to "AUD", "au$" to "AUD", "c$" to "CAD", "ca$" to "CAD", "nz$" to "NZD",
    "hk$" to "HKD", "s$" to "SGD", "sg$" to "SGD", "r$" to "BRL",
    "yen" to "JPY",
    "yuan" to "CNY", "renminbi" to "CNY", "rmb" to "CNY",
    "₹" to "INR", "rupee" to "INR", "rupees" to "INR",
    "₩" to "KRW", "won" to "KRW",
    "₺" to "TRY", "lira" to "TRY",
    "₱" to "PHP",
    "฿" to "THB", "baht" to "THB",
    "₪" to "ILS", "shekel" to "ILS", "shekels" to "ILS",
    "zł" to "PLN", "zloty" to "PLN",
    "kč" to "CZK", "koruna" to "CZK",
    // Not `ft`: `10 ft` is feet.
    "forint" to "HUF",
    "rp" to "IDR", "rupiah" to "IDR",
    "rm" to "MYR", "ringgit" to "MYR",
    "franc" to "CHF", "francs" to "CHF",
    "rand" to "ZAR",
    "real" to "BRL", "reais" to "BRL",
    "krona" to "SEK", "kronor" to "SEK",
    "leu" to "RON", "lei" to "RON",
)

/** The amount [word] is: digits with an optional `.` fraction, commas only in groups of three. */
private fun amountOf(word: String): BigDecimal? {
    if (!AMOUNT.matches(word)) return null
    return word.replace(",", "").toBigDecimal()
}

/** The amount as typed, without trailing zeros. */
private fun plainAmount(amount: BigDecimal): String =
    if (amount.signum() == 0) "0" else amount.stripTrailingZeros().toPlainString()

/** [amount] to [code]'s usual decimals, or two significant digits when that would round it to zero. */
private fun moneyAmount(amount: BigDecimal, code: String): String {
    // A code from the feed may be newer than the device's currency data.
    val knownDecimals = try {
        Currency.getInstance(code).defaultFractionDigits
    } catch (_: IllegalArgumentException) {
        null
    }
    val decimals = knownDecimals?.takeIf { digits -> digits >= 0 } ?: DEFAULT_DECIMALS
    val rounded = amount.setScale(decimals, RoundingMode.HALF_UP)
    if (rounded.signum() == 0 && amount.signum() != 0) return amount.round(TINY_PRECISION).toPlainString()
    return rounded.toPlainString()
}

/** ASCII digits only: Android's `\d` also matches other scripts' digits, which BigDecimal would misread. */
private val AMOUNT = Regex("""(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]+)?|\.[0-9]+""")

/** Between a number and a symbol or code typed against it, as in `€20`, `20€` or `10usd`. */
private val NUMBER_EDGE = Regex("""(?<=[0-9])(?=[^0-9.,\s])|(?<=[^0-9.,\s-])(?=[0-9.])""")
private val SYMBOL_CONNECTOR = Regex("->|→|=")
private val WHITESPACE = Regex("""\s+""")
private val CONNECTORS = setOf("in", "to", "as", "into", "=")
