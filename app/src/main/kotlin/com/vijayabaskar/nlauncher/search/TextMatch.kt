package com.vijayabaskar.nlauncher.search

/** How a query word matched a text, best first. */
internal enum class MatchClass {
    /** The whole text starts with the word: "ma" in "Maps". */
    LabelPrefix,

    /** A word of the text starts with it: "ma" in "Google Maps". */
    WordPrefix,

    /** Its letters start words of the text, in order: "gm" in "Google Maps", "yt" in "YouTube". */
    Acronym,

    /** It appears inside the text: "me" in "Camera". */
    Substring,

    /** Its letters appear in the text in order: "clc" in "Calculator". */
    Subsequence,

    /** It is one substituted, missing, extra or swapped letter away from the start of a word: "camrea" for "Camera". */
    Typo,
}

/**
 * How one query word matched a [FoldedText]. [foldedRanges] holds the matched parts as pairs of
 * start (inclusive) and end (exclusive) indexes into the folded text.
 */
internal class TextMatch(val matchClass: MatchClass, val foldedRanges: IntArray)

/** Below this many letters a query word gets no typo matches, or every short word would match almost anything. */
internal const val MIN_TYPO_WORD_LENGTH = 4

private const val MAX_TYPOS = 1

/** The best way [word], already folded, matches this text, or null when it does not. */
internal fun FoldedText.match(word: String): TextMatch? {
    if (word.isEmpty()) return null
    val length = word.length

    if (text.startsWith(word)) return TextMatch(MatchClass.LabelPrefix, intArrayOf(0, length))

    for (start in wordStarts) {
        if (text.startsWith(word, start)) return TextMatch(MatchClass.WordPrefix, intArrayOf(start, start + length))
    }

    acronymRanges(word)?.let { ranges -> return TextMatch(MatchClass.Acronym, ranges) }

    val substringStart = text.indexOf(word)
    if (substringStart >= 0) return TextMatch(MatchClass.Substring, intArrayOf(substringStart, substringStart + length))

    subsequenceRanges(word)?.let { ranges -> return TextMatch(MatchClass.Subsequence, ranges) }

    if (length < MIN_TYPO_WORD_LENGTH) return null
    for (start in wordStarts) {
        val end = typoMatchEnd(word, start)
        if (end > start) return TextMatch(MatchClass.Typo, intArrayOf(start, end))
    }
    return null
}

private fun FoldedText.acronymRanges(word: String): IntArray? {
    if (word.length < 2 || word.length > wordStarts.size) return null
    val ranges = IntArray(word.length * 2)
    var wordStartIndex = 0
    for ((letterIndex, letter) in word.withIndex()) {
        while (wordStartIndex < wordStarts.size && text[wordStarts[wordStartIndex]] != letter) wordStartIndex++
        if (wordStartIndex == wordStarts.size) return null
        val position = wordStarts[wordStartIndex++]
        ranges[letterIndex * 2] = position
        ranges[letterIndex * 2 + 1] = position + 1
    }
    return ranges
}

/** The letters of [word] found in order, earliest first, with neighbouring letters joined into one range. */
private fun FoldedText.subsequenceRanges(word: String): IntArray? {
    val positions = IntArray(word.length)
    var searchFrom = 0
    for ((letterIndex, letter) in word.withIndex()) {
        val position = text.indexOf(letter, searchFrom)
        if (position < 0) return null
        positions[letterIndex] = position
        searchFrom = position + 1
    }

    val ranges = ArrayList<Int>(word.length * 2)
    var runStart = positions[0]
    for (index in 1..positions.size) {
        val runContinues = index < positions.size && positions[index] == positions[index - 1] + 1
        if (runContinues) continue
        ranges.add(runStart)
        ranges.add(positions[index - 1] + 1)
        if (index < positions.size) runStart = positions[index]
    }
    return ranges.toIntArray()
}

/**
 * Where a typo match of [word] that begins at [start] ends, or -1 when the text there is more than
 * [MAX_TYPOS] edits away. The edits are substitution, insertion, deletion and swapping two
 * neighbouring letters (optimal string alignment distance). Only the start is anchored: [word] is
 * compared with each prefix of the text from [start] that could be within reach, and the closest
 * wins, preferring the one as long as [word].
 */
private fun FoldedText.typoMatchEnd(word: String, start: Int): Int {
    val wordLength = word.length
    val reach = minOf(text.length - start, wordLength + MAX_TYPOS)
    if (reach < wordLength - MAX_TYPOS) return -1

    var twoRowsBack = IntArray(reach + 1)
    var previousRow = IntArray(reach + 1) { column -> column }
    var currentRow = IntArray(reach + 1)
    for (row in 1..wordLength) {
        currentRow[0] = row
        val wordLetter = word[row - 1]
        for (column in 1..reach) {
            val textLetter = text[start + column - 1]
            val substitution = previousRow[column - 1] + if (wordLetter == textLetter) 0 else 1
            var distance = minOf(previousRow[column] + 1, currentRow[column - 1] + 1, substitution)
            val isSwap = row > 1 && column > 1 &&
                wordLetter == text[start + column - 2] && word[row - 2] == textLetter
            if (isSwap) distance = minOf(distance, twoRowsBack[column - 2] + 1)
            currentRow[column] = distance
        }
        val recycled = twoRowsBack
        twoRowsBack = previousRow
        previousRow = currentRow
        currentRow = recycled
    }

    var bestColumn = -1
    for (column in maxOf(1, wordLength - MAX_TYPOS)..reach) {
        val distance = previousRow[column]
        if (distance > MAX_TYPOS) continue
        val isCloser = bestColumn < 0 || distance < previousRow[bestColumn] ||
            (distance == previousRow[bestColumn] && kotlin.math.abs(column - wordLength) < kotlin.math.abs(bestColumn - wordLength))
        if (isCloser) bestColumn = column
    }
    return if (bestColumn < 0) -1 else start + bestColumn
}
