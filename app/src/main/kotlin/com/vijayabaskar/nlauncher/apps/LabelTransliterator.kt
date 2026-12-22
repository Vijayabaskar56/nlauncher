package com.vijayabaskar.nlauncher.apps

import android.icu.text.Transliterator
import android.os.Build
import com.vijayabaskar.nlauncher.search.latinSpellingsOf
import com.vijayabaskar.nlauncher.search.needsLatinSpelling
import java.util.concurrent.ConcurrentHashMap

/**
 * Spells labels written in another script in Latin letters, so typing "yand" finds "Яндекс".
 * Each label is transliterated once and kept, never per keystroke, and a Latin label skips ICU
 * altogether. Call it off the main thread: the first label in each script loads ICU's rules for
 * it, which takes hundreds of milliseconds on a cold JVM.
 */
object LabelTransliterator {
    /**
     * ICU's general Any-Latin turns Cyrillic into ISO 9 ("Andeks" for "Яндекс"), which nobody
     * types, so Russian's BGN romanization goes first ("Yandeks", "Soobshcheniya"). Greek's UNGEGN
     * spells φ as "f", as Greeks type it ("Fotografies", not "Photographies"). Each touches only its
     * own script. Latin-ASCII then drops the tone marks of pinyin and other accents.
     */
    private const val TRANSLITERATOR_ID = "Russian-Latin/BGN; Greek-Latin/UNGEGN; Any-Latin; Latin-ASCII"

    private val spellingsByLabel = ConcurrentHashMap<String, List<String>>()

    /** Built on first use. Null before Android 10, which has no `android.icu.text.Transliterator`. */
    private val transliterator: Transliterator? by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@lazy null
        runCatching { Transliterator.getInstance(TRANSLITERATOR_ID) }.getOrNull()
    }

    /** The Latin spellings of each of [labels] that has any. Empty when every label is in Latin letters. */
    fun latinSpellingsByLabel(labels: Iterable<String>): Map<String, List<String>> =
        labels.asSequence()
            .distinct()
            .mapNotNull { label -> latinSpellings(label).takeIf(List<String>::isNotEmpty)?.let { spellings -> label to spellings } }
            .toMap()

    /** [label]'s Latin spellings; empty for a label already in Latin letters. */
    fun latinSpellings(label: String): List<String> {
        if (!needsLatinSpelling(label)) return emptyList()
        return spellingsByLabel.getOrPut(label) { latinSpellingsOf(label, transliterate(label)) }
    }

    // A Transliterator is not safe to share between threads, and two candidate lists build at once.
    @Synchronized
    private fun transliterate(label: String): String? = transliterator?.transliterate(label)
}
