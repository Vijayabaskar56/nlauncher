package com.vijayabaskar.nlauncher.online.rates

import com.vijayabaskar.nlauncher.commands.ExchangeRates
import java.math.BigDecimal
import java.time.LocalDate

/**
 * The rates in the ECB's daily reference feed (`eurofxref-daily.xml`), or null when the text holds
 * no dated set of rates. Plain Kotlin: the feed is one fixed shape of `Cube` elements, a dated one
 * holding one per currency, so its attributes are read without an XML parser.
 */
fun parseEcbRates(xml: String): ExchangeRates? {
    var date: LocalDate? = null
    val rates = mutableMapOf<String, BigDecimal>()
    for (tag in CUBE_TAG.findAll(xml)) {
        val attributes = ATTRIBUTE.findAll(tag.value).associate { match -> match.groupValues[1] to match.groupValues[2] }
        val time = attributes["time"]
        if (time != null) {
            // The daily feed has one dated set; a longer history feed lists the newest first.
            if (date != null) break
            date = runCatching { LocalDate.parse(time) }.getOrNull() ?: return null
            continue
        }
        val currency = attributes["currency"]?.takeIf { code -> CURRENCY_CODE.matches(code) } ?: continue
        val rate = attributes["rate"]?.toBigDecimalOrNull()?.takeIf { value -> value.signum() > 0 } ?: continue
        if (date != null) rates[currency] = rate
    }
    if (date == null || rates.isEmpty()) return null
    return ExchangeRates(date, rates)
}

private val CUBE_TAG = Regex("""<Cube\b[^>]*>""")
private val ATTRIBUTE = Regex("""(\w+)\s*=\s*['"]([^'"]*)['"]""")
private val CURRENCY_CODE = Regex("[A-Z]{3}")
