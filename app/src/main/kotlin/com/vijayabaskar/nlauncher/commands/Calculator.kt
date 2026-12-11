package com.vijayabaskar.nlauncher.commands

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The sum [query] spells, or null when it is not a sum.
 *
 * The same text also searches app names, so this answers only when the whole query parses and
 * applies at least one operator or function: `2048`, `pi`, `7zip`, `mp3` and `12*` are all null.
 * Letters alone are never a sum, even when they spell constants: `e e` and `pi e` are words.
 */
fun calculate(query: String): Calculation? = SumCalculator.calculate(query)

/**
 * Lexer, parser and evaluator for [calculate]. The helper types live inside this object so their
 * class names cannot clash with other parsers in the package.
 */
private object SumCalculator {
    /** Longer input is not a sum anyone types into a launcher; refusing it bounds all the work below. */
    private const val MAX_QUERY_LENGTH = 256

    /**
     * A sum holds a digit, a bracket or a root sign. Without one the query is words, and words made
     * of constant names (`e e`, `pi e`, `e x e`) would otherwise multiply into an answer.
     */
    private const val GROUPING_MARKS = "()√"

    /**
     * How deep parentheses, signs, roots and `^` chains may nest, keeping recursion far from the stack
     * limit. A parenthesis or function call costs two levels, so brackets nest 50 deep.
     */
    private const val MAX_NESTING = 100

    /** Values must stay within 10^±306, the range a Double can carry through the functions. */
    private const val MAX_MAGNITUDE = 306

    /** A sum or difference this many digits below its larger operand is division residue: `1/3*3 - 1` is 0. */
    private const val CANCELLED_DIGITS = 25

    /** 171! no longer fits in a Double; anything larger is refused before it is computed. */
    private const val MAX_FACTORIAL = 170

    /** The largest exponent [BigDecimal.pow] accepts. */
    private const val MAX_INTEGER_EXPONENT = 999_999_999

    /** Precision for every step; display rounds far below it, so `1/3*3` still shows `1`. */
    private val WORKING = MathContext(32, RoundingMode.HALF_EVEN)

    private const val ANSWER_DIGITS = 12

    /** Integers up to this many digits print exactly; scientific notation starts at 10^15. */
    private const val PLAIN_INTEGER_DIGITS = 15
    private const val SMALLEST_PLAIN_EXPONENT = -9

    /** Double's π is inexact, so sin(π) comes out near 1e-16; treat results that small as zero. */
    private const val TRIG_NOISE = 1e-12

    /** tan at an odd multiple of π/2 comes out above this instead of being undefined. */
    private const val TAN_POLE = 1e15

    private val PI = BigDecimal("3.1415926535897932384626433832795")
    private val E = BigDecimal("2.7182818284590452353602874713527")
    private val HUNDRED = BigDecimal(100)

    private val FUNCTIONS = setOf("sqrt", "abs", "round", "floor", "ceil", "ln", "log", "sin", "cos", "tan")
    private val CONSTANTS = mapOf("pi" to PI, "e" to E)
    private const val TIMES_WORD = "x"
    private const val OF_WORD = "of"
    private val WORDS = FUNCTIONS + CONSTANTS.keys + TIMES_WORD + OF_WORD

    /** Thrown on the first sign the query is not a sum. Most keystrokes are app names, so it carries no stack trace. */
    private object NotASum : RuntimeException() {
        private fun readResolve(): Any = NotASum

        override fun fillInStackTrace(): Throwable = this
    }

    private fun fail(): Nothing = throw NotASum

    fun calculate(query: String): Calculation? {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_QUERY_LENGTH) return null
        if (trimmed.none { char -> char.isAsciiDigit() || char in GROUPING_MARKS }) return null
        return try {
            val parser = Parser(tokenize(trimmed))
            val sum = parser.parseWhole()
            Calculation(expression = sum.display, answer = formatAnswer(sum.value))
        } catch (_: NotASum) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    // Lexing

    private enum class Kind { NUMBER, WORD, PLUS, MINUS, TIMES, DIVIDE, POWER, PERCENT, BANG, OPEN, CLOSE, ROOT }

    private class Token(val kind: Kind, val text: String = "", val number: BigDecimal? = null)

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'

    private fun tokenize(text: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                char.isWhitespace() -> index++
                char.isAsciiDigit() || char == '.' -> index = readNumber(text, index, tokens)
                char.isAsciiLetter() -> {
                    val end = text.indexOfFirstFrom(index) { !it.isAsciiLetter() }
                    val word = text.substring(index, end).lowercase()
                    if (word !in WORDS) fail()
                    tokens += Token(Kind.WORD, word)
                    index = end
                }
                else -> {
                    tokens += symbolToken(char)
                    index++
                }
            }
        }
        return tokens
    }

    private fun symbolToken(char: Char): Token = when (char) {
        '+' -> Token(Kind.PLUS)
        '-', '−' -> Token(Kind.MINUS)
        '*', '×' -> Token(Kind.TIMES)
        '/', '÷' -> Token(Kind.DIVIDE)
        '^' -> Token(Kind.POWER)
        '%' -> Token(Kind.PERCENT)
        '!' -> Token(Kind.BANG)
        '(' -> Token(Kind.OPEN)
        ')' -> Token(Kind.CLOSE)
        '√' -> Token(Kind.ROOT)
        'π' -> Token(Kind.WORD, "pi")
        else -> fail()
    }

    private inline fun String.indexOfFirstFrom(start: Int, predicate: (Char) -> Boolean): Int {
        var index = start
        while (index < length && !predicate(this[index])) index++
        return index
    }

    /**
     * Reads a number such as `12`, `1,000.5` or `.5` and returns the index after it. Commas are
     * accepted only as thousands grouping, so `1,5` is not a number here.
     */
    private fun readNumber(text: String, start: Int, tokens: MutableList<Token>): Int {
        var index = text.indexOfFirstFrom(start) { !it.isAsciiDigit() }
        val leadingDigits = index - start
        while (index < text.length && text[index] == ',') {
            val groupEnd = text.indexOfFirstFrom(index + 1) { !it.isAsciiDigit() }
            val isThousandsGroup = leadingDigits in 1..3 && groupEnd - (index + 1) == 3
            if (!isThousandsGroup) fail()
            index = groupEnd
        }
        if (index < text.length && text[index] == '.') {
            val fractionEnd = text.indexOfFirstFrom(index + 1) { !it.isAsciiDigit() }
            if (fractionEnd == index + 1) fail()
            index = fractionEnd
        }
        val typed = text.substring(start, index)
        if (typed == "0" && looksLikeHex(text, index)) fail()
        tokens +=Token(Kind.NUMBER, typed, checked(BigDecimal(typed.replace(",", ""))))
        return index
    }

    /** `0x10` is a hex literal, not `0 × 10`; a zero times anything is never what was meant. */
    private fun looksLikeHex(text: String, afterZero: Int): Boolean {
        val marker = text.getOrNull(afterZero)
        val digit = text.getOrNull(afterZero + 1)
        return (marker == 'x' || marker == 'X') && digit != null && (digit.isAsciiDigit() || digit in 'a'..'f' || digit in 'A'..'F')
    }

    // Parsing and evaluating in one pass

    /**
     * A value with how it is shown. [isPercent] marks a bare `n%`, which `+` and `-` treat as a share
     * of their left operand.
     */
    private class Term(val value: BigDecimal, val display: String, val isPercent: Boolean = false)

    /**
     * Percent rule: `n%` is n/100 (`50%` = 0.5, `200 * 15%` = 30, `50 / 10%` = 500, `20% of 150` = 30),
     * except as the whole right operand of `+` or `-`, where it is that share of the left operand:
     * `150 + 10%` = 165, `150 - 10%` = 135, `150 + 10% - 5` = 160.
     * A `%` directly followed by a number, a name, `(` or `√` is modulo instead: `10 % 3` = 1. A sign
     * after `%` does not start an operand, so `10 % -3` is 10% minus 3 = -2.9 and `50% - 10` = -9.5.
     * Modulo keeps the sign of the left operand, like Kotlin's `%`.
     *
     * Grammar, loosest first:
     * ```
     * sum     = product (('+' | '-') product)*
     * product = signed (('*' | '/' | '%' | 'x' | 'of') signed | implicit power)*
     * signed  = ('+' | '-') signed | power
     * power   = postfix ('^' signed)?
     * postfix = primary ('!' | '%')*
     * primary = number | constant | function '(' sum ')' | '(' sum ')' | '√' postfix
     * ```
     */
    private class Parser(private val tokens: List<Token>) {
        private var position = 0
        private var nesting = 0

        /** A sum must apply an operator or function; a bare `5`, `-5`, `(5)` or `pi` is a search. */
        private var appliedOperation = false

        fun parseWhole(): Term {
            val sum = parseSum()
            if (position != tokens.size || !appliedOperation) fail()
            return sum
        }

        private fun peek(offset: Int = 0): Token? = tokens.getOrNull(position + offset)

        private fun isKind(kind: Kind, offset: Int = 0) = peek(offset)?.kind == kind

        private fun isWord(word: String, offset: Int = 0): Boolean {
            val token = peek(offset)
            return token?.kind == Kind.WORD && token.text == word
        }

        private fun next(): Token = peek()?.also { position++ } ?: fail()

        private fun expect(kind: Kind) {
            if (next().kind != kind) fail()
        }

        private inline fun <T> nested(parse: () -> T): T {
            if (++nesting > MAX_NESTING) fail()
            return parse().also { nesting-- }
        }

        private fun operated(value: BigDecimal, display: String, isPercent: Boolean = false): Term {
            appliedOperation = true
            return Term(checked(value), display, isPercent)
        }

        private fun parseSum(): Term {
            var left = parseProduct()
            while (true) {
                val isAdd = isKind(Kind.PLUS)
                if (!isAdd && !isKind(Kind.MINUS)) return left
                position++
                val right = parseProduct()
                val change = if (right.isPercent) left.value.multiply(right.value, WORKING) else right.value
                left = if (isAdd) {
                    operated(cancelResidue(left.value.add(change, WORKING), left.value, change), "${left.display} + ${right.display}")
                } else {
                    operated(cancelResidue(left.value.subtract(change, WORKING), left.value, change), "${left.display} − ${right.display}")
                }
            }
        }

        private fun parseProduct(): Term {
            var left = parseSigned()
            while (true) {
                left = when {
                    isKind(Kind.TIMES) || isWord(TIMES_WORD) -> {
                        position++
                        val right = parseSigned()
                        operated(left.value.multiply(right.value, WORKING), "${left.display} × ${right.display}")
                    }
                    isKind(Kind.DIVIDE) -> {
                        position++
                        val right = parseSigned()
                        if (right.value.signum() == 0) fail()
                        operated(left.value.divide(right.value, WORKING), "${left.display} ÷ ${right.display}")
                    }
                    isKind(Kind.PERCENT) -> {
                        position++
                        val right = parseSigned()
                        if (right.value.signum() == 0) fail()
                        operated(left.value.remainder(right.value, WORKING), "${left.display} % ${right.display}")
                    }
                    isWord(OF_WORD) && left.isPercent -> {
                        position++
                        val right = parseSigned()
                        operated(left.value.multiply(right.value, WORKING), "${left.display} of ${right.display}")
                    }
                    startsImplicitFactor() -> {
                        val right = parsePower()
                        operated(left.value.multiply(right.value, WORKING), left.display + right.display)
                    }
                    else -> return left
                }
            }
        }

        /** `2(3+4)`, `2pi` and `2√9` multiply; a bare number never does, so `e2e` and `2 3` stay null. */
        private fun startsImplicitFactor(): Boolean {
            val token = peek() ?: return false
            return when (token.kind) {
                Kind.OPEN, Kind.ROOT -> true
                Kind.WORD -> token.text in FUNCTIONS || token.text in CONSTANTS
                else -> false
            }
        }

        private fun parseSigned(): Term = nested {
            when {
                isKind(Kind.MINUS) -> {
                    position++
                    val operand = parseSigned()
                    Term(operand.value.negate(), "−${operand.display}", operand.isPercent)
                }
                isKind(Kind.PLUS) -> {
                    position++
                    val operand = parseSigned()
                    Term(operand.value, "+${operand.display}", operand.isPercent)
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): Term {
            val base = parsePostfix()
            if (!isKind(Kind.POWER)) return base
            position++
            val exponent = parseSigned()
            return operated(power(base.value, exponent.value), "${base.display} ^ ${exponent.display}")
        }

        private fun parsePostfix(): Term {
            var term = parsePrimary()
            while (true) {
                term = when {
                    isKind(Kind.BANG) -> {
                        position++
                        operated(factorial(term.value), "${term.display}!")
                    }
                    isKind(Kind.PERCENT) && !startsOperand(offset = 1) -> {
                        position++
                        operated(term.value.divide(HUNDRED, WORKING), "${term.display}%", isPercent = true)
                    }
                    else -> return term
                }
            }
        }

        private fun startsOperand(offset: Int): Boolean {
            val token = peek(offset) ?: return false
            return when (token.kind) {
                Kind.NUMBER, Kind.OPEN, Kind.ROOT -> true
                Kind.WORD -> token.text in FUNCTIONS || token.text in CONSTANTS
                else -> false
            }
        }

        private fun parsePrimary(): Term = nested {
            val token = next()
            when (token.kind) {
                Kind.NUMBER -> Term(token.number ?: fail(), token.text)
                Kind.OPEN -> {
                    val inner = parseSum()
                    expect(Kind.CLOSE)
                    Term(inner.value, "(${inner.display})", inner.isPercent)
                }
                Kind.ROOT -> {
                    val operand = parsePostfix()
                    operated(squareRoot(operand.value), "√${operand.display}")
                }
                Kind.WORD -> {
                    val constant = CONSTANTS[token.text]
                    when {
                        constant != null -> Term(constant, if (token.text == "pi") "π" else token.text)
                        token.text in FUNCTIONS -> {
                            expect(Kind.OPEN)
                            val argument = parseSum()
                            expect(Kind.CLOSE)
                            operated(applyFunction(token.text, argument.value), "${token.text}(${argument.display})")
                        }
                        else -> fail()
                    }
                }
                else -> fail()
            }
        }
    }

    // Arithmetic

    /** The power of ten [value] sits at: 0 for 1..9, 2 for 100, -3 for 0.001. */
    private fun magnitudeOf(value: BigDecimal): Int = value.precision() - value.scale() - 1

    private fun checked(value: BigDecimal): BigDecimal {
        if (value.signum() != 0 && abs(magnitudeOf(value)) > MAX_MAGNITUDE) fail()
        return value
    }

    private fun cancelResidue(result: BigDecimal, left: BigDecimal, right: BigDecimal): BigDecimal {
        if (result.signum() == 0) return result
        val largest = listOf(left, right).filter { it.signum() != 0 }.maxOfOrNull(::magnitudeOf) ?: return result
        return if (magnitudeOf(result) < largest - CANCELLED_DIGITS) BigDecimal.ZERO else result
    }

    private fun BigDecimal.isWholeNumber(): Boolean = signum() == 0 || stripTrailingZeros().scale() <= 0

    private fun power(base: BigDecimal, exponent: BigDecimal): BigDecimal {
        if (base.signum() == 0) {
            return when (exponent.signum()) {
                0 -> BigDecimal.ONE
                1 -> BigDecimal.ZERO
                else -> fail()
            }
        }
        val isSmallWholeExponent = exponent.isWholeNumber() && exponent.abs() <= BigDecimal(MAX_INTEGER_EXPONENT)
        if (!isSmallWholeExponent) {
            if (base.signum() < 0) fail()
            return fromDouble(base.toDouble().pow(exponent.toDouble()))
        }
        // Estimate the size first so 9^9^9 and 2^999999 are refused before any digit is computed.
        val resultMagnitude = log10(base.abs().toDouble()) * exponent.toDouble()
        if (abs(resultMagnitude) > MAX_MAGNITUDE + 1) fail()
        return base.pow(exponent.intValueExact(), WORKING)
    }

    private fun factorial(value: BigDecimal): BigDecimal {
        if (!value.isWholeNumber() || value.signum() < 0 || value > BigDecimal(MAX_FACTORIAL)) fail()
        var product = BigDecimal.ONE
        for (factor in 2..value.intValueExact()) product = product.multiply(BigDecimal(factor), WORKING)
        return product
    }

    private fun squareRoot(value: BigDecimal): BigDecimal {
        if (value.signum() < 0) fail()
        return fromDouble(sqrt(value.toDouble()))
    }

    private fun applyFunction(name: String, argument: BigDecimal): BigDecimal = when (name) {
        "sqrt" -> squareRoot(argument)
        "abs" -> argument.abs()
        "round" -> argument.setScale(0, RoundingMode.HALF_UP)
        "floor" -> argument.setScale(0, RoundingMode.FLOOR)
        "ceil" -> argument.setScale(0, RoundingMode.CEILING)
        "ln" -> logarithm(argument) { ln(it) }
        "log" -> logarithm(argument) { log10(it) }
        "sin" -> trigonometry(argument) { sin(it) }
        "cos" -> trigonometry(argument) { cos(it) }
        "tan" -> {
            val tangent = trigonometry(argument) { tan(it) }
            if (tangent.abs() > BigDecimal(TAN_POLE)) fail()
            tangent
        }
        else -> fail()
    }

    private inline fun logarithm(argument: BigDecimal, function: (Double) -> Double): BigDecimal {
        if (argument.signum() <= 0) fail()
        return fromDouble(function(argument.toDouble()))
    }

    private inline fun trigonometry(radians: BigDecimal, function: (Double) -> Double): BigDecimal {
        val angle = radians.toDouble()
        val result = function(angle)
        val isNoise = abs(result) < TRIG_NOISE * max(1.0, abs(angle))
        return if (isNoise) BigDecimal.ZERO else fromDouble(result)
    }

    private fun fromDouble(value: Double): BigDecimal {
        if (!value.isFinite()) fail()
        return BigDecimal.valueOf(value)
    }

    // Formatting

    /**
     * Plain text to paste: about 12 significant digits, integers below 10^15 exact, no trailing
     * zeros or grouping, and scientific notation (`1.5e20`, `1e-10`) outside 10^-9..10^15.
     */
    private fun formatAnswer(value: BigDecimal): String {
        if (value.signum() == 0) return "0"
        val integerDigits = magnitudeOf(value) + 1
        val isPlainInteger = integerDigits in ANSWER_DIGITS + 1..PLAIN_INTEGER_DIGITS
        val digits = if (isPlainInteger) integerDigits else ANSWER_DIGITS
        val rounded = value.round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        val magnitude = magnitudeOf(rounded)
        val isPlain = magnitude in SMALLEST_PLAIN_EXPONENT until PLAIN_INTEGER_DIGITS
        if (isPlain) return rounded.toPlainString()
        return "${rounded.movePointLeft(magnitude).toPlainString()}e$magnitude"
    }
}
