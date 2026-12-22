package com.vijayabaskar.nlauncher.search

/**
 * True when [label] has a letter in a script other than Latin, such as Cyrillic, Han or
 * Devanagari, so typing Latin letters can find it only through a transliteration. Digits,
 * punctuation and accents belong to every script and never count.
 */
fun needsLatinSpelling(label: String): Boolean {
    var index = 0
    while (index < label.length) {
        val codePoint = label.codePointAt(index)
        if (codePoint >= ASCII_LIMIT && Character.UnicodeScript.of(codePoint) !in scriptsTypedAsIs) return true
        index += Character.charCount(codePoint)
    }
    return false
}

/**
 * The Latin spellings that find [label], from its [transliterated] form: empty when there is none
 * or it reads the same as the label. Apostrophes are dropped: transliteration writes them for signs
 * with no sound of their own (Russian's soft sign, a Devanagari vowel mark), and nobody types them.
 * Han is also spelled with its syllables run together ("weixin" beside "wei xin"), because
 * transliteration spaces every character apart and people type the word whole.
 */
fun latinSpellingsOf(label: String, transliterated: String?): List<String> {
    if (transliterated.isNullOrBlank()) return emptyList()
    val spelling = transliterated.filterNot { char -> char in apostrophes }.trim()
    if (spelling.isEmpty() || FoldedText.of(spelling).text == FoldedText.of(label).text) return emptyList()
    if (!label.hasHan() || ' ' !in spelling) return listOf(spelling)
    return listOf(spelling, spelling.filterNot(Char::isWhitespace))
}

private fun String.hasHan(): Boolean = codePoints().anyMatch { codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN }

private const val ASCII_LIMIT = 0x80

private val scriptsTypedAsIs = setOf(Character.UnicodeScript.LATIN, Character.UnicodeScript.COMMON, Character.UnicodeScript.INHERITED)

/** ASCII's apostrophe, the modifier letter prime and apostrophe, and the right single quote. */
private val apostrophes = setOf('\'', 'ʹ', 'ʼ', '’')
