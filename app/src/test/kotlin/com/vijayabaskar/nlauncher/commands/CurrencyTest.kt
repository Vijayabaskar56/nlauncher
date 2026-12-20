package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

class CurrencyTest {
    private val date = LocalDate.of(2026, 12, 18)

    /** Euro-based, as the ECB publishes them, from the 2026-12-18 feed. */
    private val rates = ExchangeRates(
        date = date,
        perEuro = mapOf(
            "USD" to "1.0704", "JPY" to "172.87", "GBP" to "0.83648", "INR" to "98.8130", "CNY" to "7.1757",
            "AUD" to "1.6548", "CAD" to "1.5453", "SEK" to "11.2830", "NOK" to "10.7000", "IDR" to "19717.36",
            "TRY" to "55.0372", "CHF" to "0.9293",
        ).mapValues { (_, rate) -> BigDecimal(rate) },
    )

    private fun convert(query: String, default: String = "USD") = convertCurrency(query, rates, default)

    private fun assertConverts(query: String, amount: String, answer: String, default: String = "USD") {
        val conversion = convert(query, default)
        assertEquals(query, amount, conversion?.amount)
        assertEquals(query, answer, conversion?.answer)
    }

    private fun assertNotACurrency(query: String, default: String = "USD") {
        assertNull(query, convert(query, default))
    }

    // Query forms

    @Test
    fun convertsCodeToCode() {
        assertConverts("10 usd to eur", amount = "10 USD", answer = "9.34 EUR")
    }

    @Test
    fun acceptsEveryConnector() {
        listOf("10 usd in eur", "10 usd to eur", "10 usd as eur", "10 usd into eur", "10 usd = eur", "10 usd -> eur", "10 usd → eur")
            .forEach { query -> assertEquals(query, "9.34 EUR", convert(query)?.answer) }
    }

    @Test
    fun needsNoSpacesBetweenNumberAndCode() {
        assertEquals("9.34 EUR", convert("10usd to eur")?.answer)
        assertEquals("9.34 EUR", convert("10usd=eur")?.answer)
    }

    @Test
    fun readsAPrefixSymbol() {
        assertConverts("€20 in inr", amount = "20 EUR", answer = "1976.26 INR")
    }

    @Test
    fun readsASuffixSymbol() {
        assertConverts("20€ in inr", amount = "20 EUR", answer = "1976.26 INR")
    }

    @Test
    fun readsTheCodeBeforeTheNumber() {
        assertConverts("eur 20 to inr", amount = "20 EUR", answer = "1976.26 INR")
    }

    @Test
    fun aBareAmountConvertsToTheDefaultCurrency() {
        assertConverts("100 jpy", amount = "100 JPY", answer = "0.62 USD")
        assertConverts("100 jpy", amount = "100 JPY", answer = "57.16 INR", default = "INR")
    }

    @Test
    fun aBareSymbolAmountConvertsToTheDefaultCurrency() {
        assertConverts("£5", amount = "5 GBP", answer = "6.40 USD")
    }

    @Test
    fun twoCodesConvertOneUnit() {
        val conversion = convert("usd eur")!!

        assertEquals("1 USD", conversion.amount)
        assertEquals("0.93 EUR", conversion.answer)
    }

    @Test
    fun anAmountAndTwoCodesNeedNoConnector() {
        assertEquals("9.34 EUR", convert("10 usd eur")?.answer)
    }

    @Test
    fun readsNames() {
        assertConverts("10 dollars in rupees", amount = "10 USD", answer = "923.14 INR")
        assertConverts("5 euros to yen", amount = "5 EUR", answer = "864 JPY")
        assertConverts("3 pounds in euro", amount = "3 GBP", answer = "3.59 EUR")
    }

    @Test
    fun ignoresCaseAndSurroundingSpace() {
        assertEquals("9.34 EUR", convert("  10 USD TO Eur ")?.answer)
    }

    @Test
    fun readsGroupedAndDecimalAmounts() {
        assertConverts("1,000.50 usd to eur", amount = "1000.5 USD", answer = "934.70 EUR")
    }

    // Ambiguous symbols

    @Test
    fun dollarMeansTheDefaultCurrencyWhenThatIsADollar() {
        assertEquals("10 AUD", convert("$10 to eur", default = "AUD")?.amount)
        assertEquals("10 CAD", convert("10 dollars to eur", default = "CAD")?.amount)
    }

    @Test
    fun dollarMeansUsDollarsOtherwise() {
        assertEquals("10 USD", convert("$10 to eur", default = "INR")?.amount)
    }

    @Test
    fun prefixedDollarsNameTheirCountry() {
        assertEquals("10 AUD", convert("A$10 to eur")?.amount)
        assertEquals("10 CAD", convert("C$10 to eur")?.amount)
        assertEquals("10 USD", convert("US$10 to eur", default = "AUD")?.amount)
    }

    @Test
    fun yenSymbolIsYuanOnlyForAChineseDefault() {
        assertEquals("100 JPY", convert("¥100 to eur")?.amount)
        assertEquals("100 CNY", convert("¥100 to eur", default = "CNY")?.amount)
    }

    @Test
    fun kronaNeedsANordicDefault() {
        assertEquals("100 SEK", convert("100 kr to eur", default = "SEK")?.amount)
        assertEquals("100 NOK", convert("100 kr to eur", default = "NOK")?.amount)
        assertNotACurrency("100 kr to eur", default = "USD")
    }

    // Formatting

    @Test
    fun usesEachCurrencysDecimals() {
        assertEquals("1615 JPY", convert("10 usd to jpy")?.answer)
        assertEquals("9.34 EUR", convert("10 usd to eur")?.answer)
    }

    @Test
    fun keepsTrailingZerosToTheCurrencysDecimals() {
        assertEquals("10.00 USD", convertCurrency("10 eur to usd", rates.copyWith("USD" to "1"), "USD")?.answer)
    }

    @Test
    fun aCodeTheDeviceDoesNotKnowGetsTwoDecimals() {
        val withNewCode = rates.copyWith("XQQ" to "3")

        assertEquals("30.00 XQQ", convertCurrency("10 eur to xqq", withNewCode, "USD")?.answer)
    }

    @Test
    fun aTinyResultKeepsSignificantDigitsInsteadOfRoundingToZero() {
        assertEquals("0.000054 USD", convert("1 idr to usd")?.answer)
    }

    @Test
    fun reportsTheRateAndItsDate() {
        val conversion = convert("10 usd to eur")!!

        assertEquals("1 USD = 0.93423 EUR", conversion.rate)
        assertEquals(date, conversion.rateDate)
    }

    @Test
    fun isACommandOfItsOwn() {
        val command: Command? = convert("10 usd to eur")

        assertEquals(CurrencyConversion("10 USD", "9.34 EUR", "1 USD = 0.93423 EUR", date), command)
    }

    // How old the rates are

    @Test
    fun ratesFromTheLastWorkingDayAreNotCalledOld() {
        // Friday's rates on Monday morning, before the ECB publishes.
        assertNull(staleRateDays(LocalDate.of(2026, 12, 18), today = LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun ratesOverALongHolidayAreNotCalledOld() {
        // Maundy Thursday's rates on Easter Tuesday morning: Good Friday and Easter Monday have none.
        assertNull(staleRateDays(LocalDate.of(2026, 4, 2), today = LocalDate.of(2026, 4, 7)))
    }

    @Test
    fun ratesPastAWorkingWeekAreCalledOldByDays() {
        assertEquals(8L, staleRateDays(LocalDate.of(2026, 12, 10), today = LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun ratesDatedAfterTodayAreNotCalledOld() {
        assertNull(staleRateDays(LocalDate.of(2026, 12, 19), today = LocalDate.of(2026, 12, 18)))
    }

    // Not a currency query

    @Test
    fun noRatesNoAnswer() {
        assertNull(convertCurrency("10 usd to eur", rates = null, defaultCurrency = "USD"))
    }

    @Test
    fun aCurrencyWithoutARateIsNotConverted() {
        assertNotACurrency("10 usd to kwd")
        assertNotACurrency("10 kwd")
    }

    @Test
    fun aSourceEqualToTheTargetIsNotConverted() {
        assertNotACurrency("10 usd to usd")
        assertNotACurrency("10 usd", default = "USD")
    }

    @Test
    fun aDefaultWithoutARateLeavesBareAmountsAlone() {
        assertNotACurrency("100 jpy", default = "KWD")
    }

    @Test
    fun leavesOtherQueriesAlone() {
        listOf(
            "", "usd", "100", "eur to", "10 usd to", "10 usd to banana", "10 km to mi", "5 pounds to kg", "10 ft",
            "10 apples", "chrome", "1 + 2", "10,50 eur", "-5 usd to eur", "10 usd to eur please",
        ).forEach(::assertNotACurrency)
    }

    @Test
    fun ordinaryThreeLetterWordsAreNotCodes() {
        // `for`, `the` and `and` are no currency, so a number before one is not a conversion.
        assertNotACurrency("100 for")
        assertNotACurrency("2 the")
    }

    @Test
    fun ignoresAVeryLongQuery() {
        assertNotACurrency("1".repeat(81) + " usd")
    }

    // Default currency

    @Test
    fun theDefaultCurrencyComesFromTheLocalesCountry() {
        assertEquals("INR", defaultCurrencyFor(Locale.forLanguageTag("en-IN")))
        assertEquals("EUR", defaultCurrencyFor(Locale.GERMANY))
        assertEquals("JPY", defaultCurrencyFor(Locale.JAPAN))
    }

    @Test
    fun aLocaleWithoutACountryFallsBackToUsDollars() {
        assertEquals("USD", defaultCurrencyFor(Locale.ENGLISH))
    }

    // Rates

    @Test
    fun theEuroIsAlwaysPresentAtOne() {
        assertEquals(BigDecimal.ONE, rates.perEuro["EUR"])
    }

    @Test
    fun nonPositiveRatesAreDropped() {
        val odd = ExchangeRates(date, mapOf("USD" to BigDecimal.ZERO, "GBP" to BigDecimal("-1"), "JPY" to BigDecimal("170")))

        assertEquals(setOf("EUR", "JPY"), odd.perEuro.keys)
    }

    private fun ExchangeRates.copyWith(vararg overrides: Pair<String, String>) =
        ExchangeRates(date, perEuro + overrides.associate { (code, rate) -> code to BigDecimal(rate) })
}
