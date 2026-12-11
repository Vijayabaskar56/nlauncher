package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UnitConversionTest {
    private fun assertConverts(query: String, amount: String, answer: String) {
        assertEquals(query, Conversion(amount, answer), convertUnits(query))
    }

    private fun answerTo(query: String): String? = convertUnits(query)?.answer

    private fun assertNotAConversion(query: String) {
        assertNull(query, convertUnits(query))
    }

    // Query form

    @Test
    fun convertsBetweenLengths() {
        assertConverts("5 km in miles", amount = "5 km", answer = "3.10686 mi")
    }

    @Test
    fun acceptsEveryConnector() {
        listOf("5 km in mi", "5 km to mi", "5 km as mi", "5 km into mi", "5 km = mi", "5 km -> mi", "5 km → mi")
            .forEach { query -> assertEquals(query, "3.10686 mi", answerTo(query)) }
    }

    @Test
    fun symbolConnectorsNeedNoSpaces() {
        assertEquals("3.10686 mi", answerTo("5km=mi"))
        assertEquals("3.10686 mi", answerTo("5km->mi"))
        assertEquals("3.10686 mi", answerTo("5km→mi"))
    }

    @Test
    fun numberAndUnitNeedNoSpace() {
        assertConverts("5km to mi", amount = "5 km", answer = "3.10686 mi")
        assertConverts("70f in c", amount = "70 °F", answer = "21.1111 °C")
        assertConverts("70°F to °C", amount = "70 °F", answer = "21.1111 °C")
    }

    @Test
    fun unitNamesIgnoreCaseAndAcceptSymbolSingularAndPlural() {
        listOf("5 km in mi", "5 KM IN MI", "5 kilometer in mile", "5 kilometre in miles", "5 Kilometers to Miles")
            .forEach { query -> assertEquals(query, "3.10686 mi", answerTo(query)) }
    }

    @Test
    fun surroundingAndRepeatedSpacesAreIgnored() {
        assertConverts("  5   km   in   mi  ", amount = "5 km", answer = "3.10686 mi")
    }

    @Test
    fun multiWordUnitsAreRead() {
        assertEquals("29.5735 mL", answerTo("1 fl oz in ml"))
        assertEquals("1852 m", answerTo("1 nautical mile in m"))
        assertEquals("10.7639 ft²", answerTo("1 square meter in square feet"))
        assertEquals("1.60934 km/h", answerTo("1 mile per hour in kilometers per hour"))
    }

    // The word "in"

    @Test
    fun inchesCanBeTheSourceOrTheTarget() {
        assertConverts("12 in in cm", amount = "12 in", answer = "30.48 cm")
        assertConverts("12 in to cm", amount = "12 in", answer = "30.48 cm")
        assertConverts("12 inches in cm", amount = "12 in", answer = "30.48 cm")
        assertConverts("5 ft in in", amount = "5 ft", answer = "60 in")
        assertConverts("30 cm in in", amount = "30 cm", answer = "11.811 in")
        assertConverts("12in in cm", amount = "12 in", answer = "30.48 cm")
    }

    @Test
    fun aConversionToTheSameUnitIsAllowed() {
        assertEquals("5 in", answerTo("5 in in in"))
    }

    // Numbers

    @Test
    fun readsDecimalsNegativesAndThousandsGroups() {
        assertConverts(".5 km in m", amount = "0.5 km", answer = "500 m")
        assertConverts("-40 c in f", amount = "-40 °C", answer = "-40 °F")
        assertConverts("1,000 m in km", amount = "1000 m", answer = "1 km")
        assertConverts("1,234,567.5 m in km", amount = "1234567.5 m", answer = "1234.57 km")
        assertConverts("2.50 km in m", amount = "2.5 km", answer = "2500 m")
    }

    @Test
    fun commasOutsideGroupsOfThreeAreNotNumbers() {
        assertNotAConversion("1,00 km in m")
        assertNotAConversion("1,0000 km in m")
        assertNotAConversion("1,5 km in m")
        assertNotAConversion("٥ km in m")
    }

    @Test
    fun theDevicesLocaleDoesNotChangeTheResult() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("3.10686 mi", answerTo("5 KM IN MILES"))
            Locale.setDefault(Locale.GERMANY)
            assertConverts("1,000.5 m in km", amount = "1000.5 m", answer = "1.0005 km")
        } finally {
            Locale.setDefault(original)
        }
    }

    // Output

    @Test
    fun exactDefinitionsGiveExactAnswers() {
        assertEquals("1000 m", answerTo("1 km in m"))
        assertEquals("2.54 cm", answerTo("1 in in cm"))
        assertEquals("0.453592 kg", answerTo("1 lb in kg"))
        assertEquals("45359237 mg", answerTo("100 lb in mg"))
        assertEquals("1609344 mm", answerTo("1 mi in mm"))
        assertEquals("1099511627776 B", answerTo("1 TiB in B"))
    }

    @Test
    fun tinyValuesKeepEnoughDigitsToShowSomething() {
        assertEquals("0.000001 km", answerTo("1 mm in km"))
        assertEquals("0.000000000000125 TB", answerTo("1 bit in TB"))
    }

    @Test
    fun largeValuesKeepEveryWholeDigitWithoutScientificNotation() {
        assertEquals("8000000000000 bit", answerTo("1 TB in bits"))
        assertEquals("123457 km", answerTo("123456789 m in km"))
    }

    @Test
    fun zeroIsNeverNegative() {
        assertConverts("-0 km in m", amount = "0 km", answer = "0 m")
        assertEquals("0 °C", answerTo("32 f in c"))
    }

    // Kinds

    @Test
    fun convertsMass() {
        assertEquals("2.20462 lb", answerTo("1 kg in lb"))
        assertEquals("14 lb", answerTo("1 stone in pounds"))
        assertEquals("1000 kg", answerTo("1 t in kg"))
        assertEquals("28.3495 g", answerTo("1 oz in g"))
        assertEquals("1000 mg", answerTo("1 gram in milligrams"))
    }

    @Test
    fun convertsTemperatureWithOffsets() {
        assertEquals("212 °F", answerTo("100 celsius in fahrenheit"))
        assertEquals("273.15 K", answerTo("0 °c in k"))
        assertEquals("-273.15 °C", answerTo("0 kelvin to c"))
        assertEquals("21.1111 °C", answerTo("70 °f in °c"))
    }

    @Test
    fun convertsUsCustomaryVolume() {
        assertEquals("3.78541 L", answerTo("1 gallon in liters"))
        assertEquals("3 tsp", answerTo("1 tbsp in tsp"))
        assertEquals("16 tbsp", answerTo("1 cup in tbsp"))
        assertEquals("2 pt", answerTo("1 quart in pints"))
        assertEquals("1000 mL", answerTo("1 l in ml"))
    }

    @Test
    fun convertsArea() {
        assertEquals("2.47105 ac", answerTo("1 ha in acres"))
        assertEquals("10.7639 ft²", answerTo("1 m² in ft2"))
        assertEquals("1000000 m²", answerTo("1 sq km in sq m"))
        assertEquals("9 ft²", answerTo("1 sq yd in sq ft"))
        assertEquals("640 ac", answerTo("1 sq mi in acres"))
        assertEquals("1 ha", answerTo("10000 m2 in hectares"))
    }

    @Test
    fun convertsSpeed() {
        assertEquals("27.7778 m/s", answerTo("100 km/h in m/s"))
        assertEquals("62.1371 mph", answerTo("100 kph in mph"))
        assertEquals("1.852 km/h", answerTo("1 knot in kmh"))
        assertEquals("1 kn", answerTo("1.852 km/h in kn"))
    }

    @Test
    fun convertsTime() {
        assertEquals("1.5 h", answerTo("90 min in hours"))
        assertEquals("604800 s", answerTo("1 week in seconds"))
        assertEquals("1000 ms", answerTo("1 s in ms"))
        assertEquals("2 wk", answerTo("14 days in weeks"))
    }

    @Test
    fun convertsDataInDecimalAndBinaryPowers() {
        assertEquals("1000 MB", answerTo("1 GB in MB"))
        assertEquals("1024 MiB", answerTo("1 GiB in MiB"))
        assertEquals("0.931323 GiB", answerTo("1 gb in gib"))
        assertEquals("8 bit", answerTo("1 byte in bits"))
        assertEquals("1000 kB", answerTo("1 mb in kb"))
    }

    @Test
    fun convertsEnergy() {
        assertEquals("4.184 kJ", answerTo("1 kcal in kJ"))
        assertEquals("3600 kJ", answerTo("1 kWh in kj"))
        assertEquals("4.184 J", answerTo("1 cal in J"))
        assertEquals("1000 Wh", answerTo("1 kwh in wh"))
    }

    @Test
    fun ouncesFollowTheOtherUnitsKind() {
        assertEquals("236.588 mL", answerTo("8 oz in ml"))
        assertEquals("226.796 g", answerTo("8 oz in g"))
        assertEquals("0.5 lb", answerTo("8 ounces in lb"))
    }

    // Not a conversion

    @Test
    fun unitsOfDifferentKindsAreNotAConversion() {
        assertNotAConversion("5 km in kg")
        assertNotAConversion("1 c in cups")
    }

    @Test
    fun incompleteOrUnknownQueriesAreNotAConversion() {
        listOf("5 km", "5 km in", "5 in", "5 in in", "km in miles", "5 furlongs in m", "5 km in parsecs", "5 = km", "5")
            .forEach(::assertNotAConversion)
    }

    @Test
    fun trailingTextIsNotAConversion() {
        assertNotAConversion("5 km in miles please")
        assertNotAConversion("5 km in miles 3")
    }

    @Test
    fun ordinaryPhrasesAreNotAConversion() {
        listOf("7 up in hd", "2 player games", "sign in to google", "log in", "3 in a row", "1 to 1", "24 hours in a day")
            .forEach(::assertNotAConversion)
    }

    @Test
    fun blankQueriesAreNotAConversion() {
        assertNotAConversion("")
        assertNotAConversion("   ")
    }

    // Speed

    @Test
    fun hostileInputReturnsQuickly() {
        convertUnits("5 km in mi")
        val hostile = listOf(
            "1".repeat(500) + " km in mi",
            "1,000".repeat(100),
            "5 " + "in ".repeat(160) + "cm",
            "1,000".repeat(10) + " km",
            "5 " + "in ".repeat(20) + "cm",
            "-".repeat(70),
            "9".repeat(60) + " km in mm",
        )

        hostile.forEach { query ->
            val startNs = System.nanoTime()
            convertUnits(query)
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000
            assertTrue("$elapsedMs ms for ${query.take(20)}…", elapsedMs < 50)
        }
    }
}
