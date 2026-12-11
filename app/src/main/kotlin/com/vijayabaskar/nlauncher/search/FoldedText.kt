package com.vijayabaskar.nlauncher.search

import java.text.Normalizer

/**
 * Text prepared for matching: lowercased, accents stripped, a few letters spelled out ("ß" as "ss")
 * and runs of whitespace collapsed to one space.
 *
 * Folding can change the length of the text, so every folded char remembers which chars of the
 * source it came from. Matches are found in [text] and mapped back with [sourceRange], which is
 * what lets a highlight index the label exactly as the user sees it.
 */
internal class FoldedText private constructor(
    val text: String,
    private val sourceStarts: IntArray,
    private val sourceEnds: IntArray,
    /** Indexes in [text] where a word starts: after a separator, or at a camelCase hump ("Tube" in "YouTube"). */
    val wordStarts: IntArray,
) {
    /** The chars of the source that folded chars [from] until [until] came from. */
    fun sourceRange(from: Int, until: Int): IntRange = sourceStarts[from] until sourceEnds[until - 1]

    companion object {
        fun of(source: String): FoldedText {
            val text = StringBuilder(source.length)
            val sourceStarts = IntList(source.length)
            val sourceEnds = IntList(source.length)
            val wordStarts = IntList(WORD_STARTS_GUESS)
            var previousCodePoint = NO_CODE_POINT
            var index = 0

            fun appendFolded(char: Char, sourceStart: Int, sourceEnd: Int) {
                text.append(char)
                sourceStarts.add(sourceStart)
                sourceEnds.add(sourceEnd)
            }

            while (index < source.length) {
                val codePoint = source.codePointAt(index)
                val next = index + Character.charCount(codePoint)

                if (Character.isWhitespace(codePoint)) {
                    if (text.isNotEmpty() && text.last() != ' ') appendFolded(' ', index, next)
                    previousCodePoint = NO_CODE_POINT
                    index = next
                    continue
                }

                val folded = foldCodePoint(codePoint)
                if (folded.isEmpty()) {
                    // A combining accent written after its letter ("e" then U+0301): it belongs to that
                    // letter, so a highlight on the letter must include it.
                    if (sourceEnds.size > 0 && sourceEnds.last() == index) sourceEnds.setLast(next)
                    index = next
                    continue
                }

                if (startsWord(codePoint, previousCodePoint)) wordStarts.add(text.length)
                for (char in folded) appendFolded(char, index, next)
                previousCodePoint = codePoint
                index = next
            }

            return FoldedText(text.toString(), sourceStarts.toArray(), sourceEnds.toArray(), wordStarts.toArray())
        }

        private fun startsWord(codePoint: Int, previousCodePoint: Int): Boolean {
            if (!Character.isLetterOrDigit(codePoint)) return false
            if (previousCodePoint == NO_CODE_POINT || !Character.isLetterOrDigit(previousCodePoint)) return true
            return Character.isUpperCase(codePoint) && Character.isLowerCase(previousCodePoint)
        }

        /** One code point folded for matching. Empty for a mark that only decorates the letter before it. */
        private fun foldCodePoint(codePoint: Int): String {
            if (codePoint < ASCII_LIMIT) return asciiFolds[codePoint]
            spelledOut[codePoint]?.let { spelling -> return spelling }

            val decomposed = Normalizer.normalize(String(Character.toChars(codePoint)), Normalizer.Form.NFD)
            val folded = StringBuilder(decomposed.length)
            var index = 0
            while (index < decomposed.length) {
                val part = decomposed.codePointAt(index)
                if (!isMark(part)) folded.appendCodePoint(Character.toLowerCase(part))
                index += Character.charCount(part)
            }
            return folded.toString()
        }

        private fun isMark(codePoint: Int): Boolean = when (Character.getType(codePoint)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            -> true
            else -> false
        }

        private const val NO_CODE_POINT = -1
        private const val ASCII_LIMIT = 0x80
        private const val WORD_STARTS_GUESS = 4

        /** Lowercase strings for every ASCII char, so the common case folds without allocating. */
        private val asciiFolds = Array(ASCII_LIMIT) { code -> code.toChar().lowercaseChar().toString() }

        /** Letters that do not decompose into a base letter and an accent, but that people type as plain letters. */
        private val spelledOut: Map<Int, String> = mapOf(
            'ß'.code to "ss", 'ẞ'.code to "ss",
            'æ'.code to "ae", 'Æ'.code to "ae",
            'œ'.code to "oe", 'Œ'.code to "oe",
            'ø'.code to "o", 'Ø'.code to "o",
            'ł'.code to "l", 'Ł'.code to "l",
            'đ'.code to "d", 'Đ'.code to "d",
            'ı'.code to "i",
        )
    }
}

/** A growable [IntArray], so folding does not box every index. */
private class IntList(initialCapacity: Int) {
    private var values = IntArray(maxOf(initialCapacity, 1))
    var size = 0
        private set

    fun add(value: Int) {
        if (size == values.size) values = values.copyOf(values.size * 2)
        values[size++] = value
    }

    fun last(): Int = values[size - 1]

    fun setLast(value: Int) {
        values[size - 1] = value
    }

    fun toArray(): IntArray = values.copyOf(size)
}
