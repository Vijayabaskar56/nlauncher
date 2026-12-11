package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CalculatorTest {
    private fun answerOf(query: String): String? = calculate(query)?.answer

    private fun expressionOf(query: String): String? = calculate(query)?.expression

    private fun assertAnswer(expected: String, query: String) {
        assertEquals("answer for \"$query\"", expected, answerOf(query))
    }

    private fun assertNotASum(query: String) {
        assertNull("\"$query\" should not be a sum", calculate(query))
    }

    // Not a sum

    @Test
    fun blankInputIsNotASum() {
        listOf("", " ", "\t ").forEach(::assertNotASum)
    }

    @Test
    fun bareNumbersAndConstantsAreNotSums() {
        listOf("2048", "3.14", "-5", "+5", "−5", "--5", "(5)", "1,000", "pi", "π", "e", "-pi", "PI").forEach(::assertNotASum)
    }

    @Test
    fun appNamesWithDigitsOrSymbolsAreNotSums() {
        listOf(
            "7zip", "3d", "c++", "a-b", "x", "1password", "mp3", "2 player", "pie", "e2e", "1e5", "2e3",
            "0x10", "Chrome", "sin", "log", "of", "x2", "2 x", "f(x)",
        ).forEach(::assertNotASum)
    }

    @Test
    fun wordsMadeOfConstantAndFunctionNamesAreNotSums() {
        listOf(
            "ee", "pie", "e e", "pi e", "epi", "pipe", "eee", "log", "sin", "abs", "ln", "tan", "cos", "sqrt", "round",
            "floor", "ceil", "sine", "logs", "x", "xe", "exe", "e x e", "pixel", "e!", "pi!", "e%", "π e",
        ).forEach(::assertNotASum)
    }

    @Test
    fun bracketsAndRootsMakeASumWithoutADigit() {
        assertAnswer("0", "sin(pi)")
        assertAnswer("1", "ln(e)")
    }

    @Test
    fun incompleteInputIsNotASum() {
        listOf("12*", "(3+4", "1 +", "sqrt(", "sqrt", "5.", "20% of", "3+4)", "2^", "√", "()", "2 ()").forEach(::assertNotASum)
    }

    @Test
    fun commasAreOnlyThousandsGrouping() {
        assertAnswer("1001", "1,000 + 1")
        assertAnswer("2000000.5", "1,000,000 * 2 + .5")
        listOf("1,5 + 2", "1,0000 + 1", "1,000,00 + 1", "1000,000 + 1", "1, 000 + 1", "1 , 2").forEach(::assertNotASum)
    }

    // Arithmetic

    @Test
    fun basicOperatorsFollowPrecedence() {
        assertAnswer("14", "2 + 3 * 4")
        assertAnswer("20", "(2 + 3) * 4")
        assertAnswer("1", "5 - 4")
        assertAnswer("2.5", "5 / 2")
        assertAnswer("1", "10 - 4 - 5")
        assertAnswer("1", "8 / 4 / 2")
    }

    @Test
    fun decimalsAreExact() {
        assertAnswer("0.3", "0.1 + 0.2")
        assertAnswer("3.3", "1.1 * 3")
        assertAnswer("1", ".5 + .5")
        assertAnswer("0", "0.3 - 0.1 - 0.2")
    }

    @Test
    fun powerIsRightAssociativeAndBindsTighterThanUnaryMinus() {
        assertAnswer("1024", "2^10")
        assertAnswer("512", "2^3^2")
        assertAnswer("-4", "-2^2")
        assertAnswer("4", "(-2)^2")
        assertAnswer("0.5", "2^-1")
        assertAnswer("3", "9^0.5")
        assertAnswer("1", "0^0")
    }

    @Test
    fun unaryMinusWorksInsideSums() {
        assertAnswer("5", "2 - -3")
        assertAnswer("-6", "-2 * 3")
        assertAnswer("-1", "−(3 − 2)")
    }

    @Test
    fun unicodeAndLetterOperatorsMultiplyDivideAndSubtract() {
        assertAnswer("6", "2×3")
        assertAnswer("4", "8÷2")
        assertAnswer("3", "5−2")
        assertAnswer("6", "2x3")
        assertAnswer("6", "2 x 3")
        assertAnswer("6", "2 X 3")
        assertAnswer("14", "2x(3+4)")
    }

    @Test
    fun implicitMultiplication() {
        assertAnswer("14", "2(3+4)")
        assertAnswer("21", "(1+2)(3+4)")
        assertAnswer("6.28318530718", "2pi")
        assertAnswer("6.28318530718", "2π")
        assertAnswer("6", "2 sqrt(9)")
        assertAnswer("5.43656365692", "2e")
    }

    @Test
    fun functionsAndConstants() {
        assertAnswer("3", "sqrt(9)")
        assertAnswer("3", "√9")
        assertAnswer("3", "√(4 + 5)")
        assertAnswer("5", "abs(-5)")
        assertAnswer("3", "round(2.5)")
        assertAnswer("-3", "round(-2.5)")
        assertAnswer("2", "floor(2.7)")
        assertAnswer("-2", "ceil(-2.7)")
        assertAnswer("1", "ln(e)")
        assertAnswer("3", "log(1000)")
        assertAnswer("1", "sin(pi/2)")
        assertAnswer("-1", "cos(π)")
        assertAnswer("1", "tan(pi/4)")
        assertAnswer("3", "SQRT(9)")
        assertAnswer("3.14159265359", "pi * 1")
    }

    @Test
    fun floatingPointNoiseIsRoundedAway() {
        assertAnswer("1", "1/3*3")
        assertAnswer("2", "sqrt(2)^2")
        assertAnswer("0", "sin(pi)")
        assertAnswer("0", "cos(pi/2)")
        assertAnswer("0", "1/3*3 - 1")
        assertAnswer("0", "1 - 1/3 - 1/3 - 1/3")
    }

    @Test
    fun limitsMatchWhatTheyClaim() {
        assertAnswer("7.25741561531e306", "170!")
        assertNotASum("171!")
        val nested = "(".repeat(40) + "1+1" + ")".repeat(40)
        assertAnswer("2", nested)
    }

    @Test
    fun factorial() {
        assertAnswer("120", "5!")
        assertAnswer("1", "0!")
        assertAnswer("720", "3!!")
        assertAnswer("121", "5! + 1")
        assertAnswer("36", "3!^2")
        listOf("5.5!", "(-1)!").forEach(::assertNotASum)
    }

    // Percent and modulo

    @Test
    fun percentSignBetweenTwoOperandsIsModulo() {
        assertAnswer("1", "10 % 3")
        assertAnswer("1", "10%3")
        assertAnswer("2", "10 % (4 * 2)")
        assertNotASum("10 % 0")
    }

    @Test
    fun percentAfterANumberIsAPercentage() {
        assertAnswer("30", "20% of 150")
        assertAnswer("165", "150 + 10%")
        assertAnswer("135", "150 - 10%")
        assertAnswer("30", "200 * 15%")
        assertAnswer("0.5", "50%")
        assertAnswer("-9.5", "50% - 10")
        assertAnswer("160", "150 + 10% - 5")
        assertAnswer("500", "50 / 10%")
        assertAnswer("181.5", "150 + 10% + 10%")
        assertAnswer("-2.9", "10 % -3")
        assertAnswer("155", "150 + 10% of 50")
        assertNotASum("50 of 100")
    }

    // Errors and bounds

    @Test
    fun undefinedResultsAreNotSums() {
        listOf("1/0", "1 / (2 - 2)", "sqrt(-1)", "√-4", "ln(0)", "log(-1)", "0^-1", "(-8)^0.5", "tan(pi/2)").forEach(::assertNotASum)
    }

    @Test
    fun hostileInputReturnsQuickly() {
        val hostile = listOf(
            "9^9^9",
            "99999!",
            "2^999999",
            "0.5^999999999",
            "2^2^2^2^2^2",
            "9!!!",
            "1.0000001^999999999",
            "1+".repeat(250) + "1",
            "(".repeat(200) + "1+1" + ")".repeat(200),
            "-".repeat(200) + "5 + 1",
            "√".repeat(200) + "9 + 1",
            "2^".repeat(100) + "2",
            "170! * 170!",
            "10^300 * 10^300",
        )
        calculate("1 + 1")
        hostile.forEach { query ->
            val start = System.nanoTime()
            calculate(query)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            assertTrue("\"${query.take(30)}…\" took $elapsedMs ms", elapsedMs < 50)
        }
        listOf("9^9^9", "99999!", "2^999999", "(".repeat(200) + "1+1" + ")".repeat(200)).forEach(::assertNotASum)
    }

    // Answer formatting

    @Test
    fun answersAreTrimmedToAboutTwelveSignificantDigits() {
        assertAnswer("3.33333333333", "10 / 3")
        assertAnswer("2.5", "2.50 * 1")
        assertAnswer("4", "2.0 + 2.0")
        assertAnswer("0", "-0 * 5")
        assertAnswer("0", "1 - 1")
        assertAnswer("100", "10 * 10")
    }

    @Test
    fun integersBelowTheScientificThresholdArePrintedExactly() {
        assertAnswer("1099511627776", "2^40")
        assertAnswer("1524074060205", "123456789 * 12345")
    }

    @Test
    fun veryLargeAndVerySmallAnswersUseScientificNotation() {
        assertAnswer("1e15", "10^15")
        assertAnswer("999999999999999", "10^15 - 1")
        assertAnswer("1.5e20", "1.5 * 10^20")
        assertAnswer("1.12589990684e15", "2^50")
        assertAnswer("2.43290200818e18", "20!")
        assertAnswer("0.000000001", "1 / 10^9")
        assertAnswer("1e-10", "1 / 10^10")
        assertAnswer("-1.23e-12", "-1.23 / 10^12")
    }

    @Test
    fun theDeviceLocaleDoesNotChangeTheResult() {
        val original = Locale.getDefault()
        try {
            listOf(Locale.forLanguageTag("tr-TR"), Locale.GERMANY, Locale.forLanguageTag("ar-EG")).forEach { locale ->
                Locale.setDefault(locale)
                assertAnswer("1001.5", "1,000 + 1.5")
                assertAnswer("3", "SQRT(9)")
                assertAnswer("1", "SIN(PI/2)")
            }
        } finally {
            Locale.setDefault(original)
        }
    }

    // Expression display

    @Test
    fun expressionIsTidiedForDisplay() {
        assertEquals("12 × 4", expressionOf("12*4"))
        assertEquals("12 × 4", expressionOf("  12   x 4 "))
        assertEquals("8 ÷ 2", expressionOf("8/2"))
        assertEquals("5 − 2", expressionOf("5-2"))
        assertEquals("1,000 + .5", expressionOf("1,000+.5"))
        assertEquals("2 ^ 10", expressionOf("2^10"))
        assertEquals("10 % 3", expressionOf("10%3"))
        assertEquals("150 + 10%", expressionOf("150+10%"))
        assertEquals("20% of 150", expressionOf("20%  of 150"))
        assertEquals("2(3 + 4)", expressionOf("2(3+4)"))
        assertEquals("2π", expressionOf("2pi"))
        assertEquals("−2 ^ 2", expressionOf("-2^2"))
        assertEquals("√9", expressionOf("√9"))
        assertEquals("sqrt(9) + 5!", expressionOf("SQRT(9)+5!"))
    }
}
