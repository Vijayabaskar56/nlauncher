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

    /**
     * Its letters appear in order, either all inside one word ("ma" in "Camera") or starting a
     * word and keeping each later letter in its word or at a word start ("clc" in "Calculator",
     * "gmaps" in "Google Maps"). Letters never land midway into another word.
     */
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

/**
 * The best way [word], already folded, matches this text, or null when it does not. Without
 * [scattered], a word inside another word ([MatchClass.Substring]) and letters in order
 * ([MatchClass.Subsequence]) do not count, which keeps a settings page from answering almost any
 * short query.
 */
internal fun FoldedText.match(word: String, scattered: Boolean = true): TextMatch? {
    if (word.isEmpty()) return null
    val length = word.length

    if (text.startsWith(word)) return TextMatch(MatchClass.LabelPrefix, intArrayOf(0, length))

    for (start in wordStarts) {
        if (text.startsWith(word, start)) return TextMatch(MatchClass.WordPrefix, intArrayOf(start, start + length))
    }

    acronymRanges(word)?.let { ranges -> return TextMatch(MatchClass.Acronym, ranges) }

    if (scattered) scatteredMatch(word)?.let { match -> return match }

    if (length < MIN_TYPO_WORD_LENGTH) return null
    for (start in wordStarts) {
        val end = typoMatchEnd(word, start)
        if (end > start) return TextMatch(MatchClass.Typo, intArrayOf(start, end))
    }
    return null
}

private fun FoldedText.scatteredMatch(word: String): TextMatch? {
    val substringStart = text.indexOf(word)
    if (substringStart >= 0) return TextMatch(MatchClass.Substring, intArrayOf(substringStart, substringStart + word.length))
    return subsequenceRanges(word)?.let { ranges -> TextMatch(MatchClass.Subsequence, ranges) }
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

/**
 * The letters of [word] found in order, with neighbouring letters joined into one range.
 *
 * A match starts at a word start, and each later letter either continues its word or starts a
 * word, so "gmaps" matches "Google Maps". A match wholly inside one word may begin anywhere in
 * it, so "ma" still matches "Camera". Every alignment is searched rather than taking the
 * earliest matching letter, because that letter can strand the rest: "caple" in "Cat Apple"
 * must skip the "a" in "Cat" to reach "Apple".
 */
private fun FoldedText.subsequenceRanges(word: String): IntArray? {
    // Most labels lack the letters in any order; rule them out before building the alignment tables.
    var searchFrom = 0
    for (letter in word) {
        searchFrom = text.indexOf(letter, searchFrom) + 1
        if (searchFrom == 0) return null
    }

    val atWordStart = BooleanArray(text.length)
    for (start in wordStarts) atWordStart[start] = true
    val wordOf = IntArray(text.length) { NO_WORD }
    var wordIndex = NO_WORD
    for (position in text.indices) {
        if (atWordStart[position]) wordIndex++
        if (text[position].isLetterOrDigit()) wordOf[position] = wordIndex
    }

    val positions = alignPositions(word, wordOf, atWordStart, startAtWordStart = true, jumpToWordStarts = true)
        ?: alignPositions(word, wordOf, atWordStart, startAtWordStart = false, jumpToWordStarts = false)
        ?: return null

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
 * Where each letter of [word] can go in this text, earliest first, or null when no alignment
 * finishes. [canFinish] marks the positions from which the remaining letters still match; the
 * first position is then the earliest that can finish, and each next one the earliest that can.
 */
private fun FoldedText.alignPositions(
    word: String,
    wordOf: IntArray,
    atWordStart: BooleanArray,
    startAtWordStart: Boolean,
    jumpToWordStarts: Boolean,
): IntArray? {
    val lastLetter = word.length - 1
    val canFinish = Array(word.length) { BooleanArray(text.length) }
    val lastRow = canFinish[lastLetter]
    for (position in text.indices) {
        lastRow[position] = wordOf[position] != NO_WORD && text[position] == word[lastLetter]
    }
    for (letterIndex in lastLetter - 1 downTo 0) {
        val letter = word[letterIndex]
        val nextRow = canFinish[letterIndex + 1]
        val row = canFinish[letterIndex]
        for (position in text.indices) {
            if (wordOf[position] == NO_WORD || text[position] != letter) continue
            for (nextPosition in position + 1 until text.length) {
                if (!nextRow[nextPosition]) continue
                if (allowsStep(position, nextPosition, wordOf, atWordStart, jumpToWordStarts)) {
                    row[position] = true
                    break
                }
            }
        }
    }

    val firstRow = canFinish[0]
    var firstPosition = NO_WORD
    for (position in text.indices) {
        if (firstRow[position] && (!startAtWordStart || atWordStart[position])) {
            firstPosition = position
            break
        }
    }
    if (firstPosition == NO_WORD) return null

    val positions = IntArray(word.length)
    positions[0] = firstPosition
    for (letterIndex in 1..lastLetter) {
        val previous = positions[letterIndex - 1]
        val row = canFinish[letterIndex]
        var nextPosition = NO_WORD
        for (position in previous + 1 until text.length) {
            if (row[position] && allowsStep(previous, position, wordOf, atWordStart, jumpToWordStarts)) {
                nextPosition = position
                break
            }
        }
        if (nextPosition == NO_WORD) return null
        positions[letterIndex] = nextPosition
    }
    return positions
}

private fun allowsStep(
    previous: Int,
    next: Int,
    wordOf: IntArray,
    atWordStart: BooleanArray,
    jumpToWordStarts: Boolean,
): Boolean {
    if (jumpToWordStarts && atWordStart[next]) return true
    return wordOf[next] == wordOf[previous]
}

private const val NO_WORD = -1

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
