package com.vijayabaskar.nlauncher.notes.text

import java.text.Normalizer

private val LineBreaks = Regex("[\\r\\n]+")

/** Pasted lines as one, since a search field shows only its first. */
fun String.onOneLine(): String = replace(LineBreaks, " ")

/** Where [query] stands in [text], in order and not overlapping, whatever the case and accents. */
fun findMatches(text: String, query: String): List<IntRange> {
    if (query.isBlank()) return emptyList()
    val folded = text.foldedByLetter()
    val wanted = query.foldedByLetter()
    return generateSequence(folded.indexOf(wanted).takeIf { it >= 0 }) { found ->
        folded.indexOf(wanted, found + wanted.length).takeIf { it >= 0 }
    }.map { found -> found until found + wanted.length }.toList()
}

/** The first match at or after [offset], or the first of all. */
fun firstMatchFrom(matches: List<IntRange>, offset: Int): Int =
    matches.indexOfFirst { match -> match.first >= offset }.coerceAtLeast(0)

/** Without case and accents, letter for letter, so a place in the result is the same place in the text. A Hangul syllable has no accents, though it comes apart like a letter that has. */
private fun String.foldedByLetter(): String {
    val folded = CharArray(length) { index ->
        val char = this[index]
        val parts = if (char.code < 0x80 || char.isSurrogate()) "" else Normalizer.normalize(char.toString(), Normalizer.Form.NFD)
        val isAccented = parts.length > 1 && parts.drop(1).all { part -> part.category == CharCategory.NON_SPACING_MARK }
        (if (isAccented) parts[0] else char).lowercaseChar()
    }
    return folded.concatToString()
}
