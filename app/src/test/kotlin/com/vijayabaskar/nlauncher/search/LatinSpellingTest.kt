package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatinSpellingTest {
    private fun candidate(label: String, spellings: List<String> = emptyList(), yieldsToNames: Boolean = false) =
        SearchCandidate(item = label, id = label, label = label, latinSpellings = spellings, yieldsToNames = yieldsToNames)

    private fun find(candidates: List<SearchCandidate<String>>, query: String): List<String> =
        search(candidates, query, UsageHistory(), nowMs = 0L).map { match -> match.item }

    // What needs a spelling

    @Test
    fun aLabelInLatinLettersNeedsNoSpelling() {
        assertFalse(needsLatinSpelling("Google Maps"))
        assertFalse(needsLatinSpelling("Café Ñandú 2"))
        assertFalse(needsLatinSpelling("1Password · Beta!"))
    }

    @Test
    fun aLabelWithAnyLetterInAnotherScriptNeedsOne() {
        for (label in listOf("Яндекс", "微信", "カメラ", "카카오톡", "יוטיוב", "واتساب", "पेटीएम", "Ελλάδα", "Mi 相册")) {
            assertTrue(label, needsLatinSpelling(label))
        }
    }

    // Spellings from a transliteration

    @Test
    fun aTransliterationBecomesTheSpelling() {
        assertEquals(listOf("Yandeks"), latinSpellingsOf("Яндекс", "Yandeks"))
    }

    @Test
    fun noTransliterationOrOneThatChangesNothingGivesNoSpelling() {
        assertEquals(emptyList<String>(), latinSpellingsOf("Google", "Google"))
        assertEquals(emptyList<String>(), latinSpellingsOf("Яндекс", null))
        assertEquals(emptyList<String>(), latinSpellingsOf("Яндекс", "  "))
    }

    @Test
    fun apostrophesForSignsWithNoSoundAreDropped() {
        // Russian's soft sign and Devanagari's vowel marks come out as apostrophes nobody types.
        assertEquals(listOf("Zhizn"), latinSpellingsOf("Жизнь", "Zhizn'"))
        assertEquals(listOf("petiema"), latinSpellingsOf("पेटीएम", "peti'ema"))
    }

    @Test
    fun hanIsAlsoSpelledWithoutTheSpacesBetweenSyllables() {
        // Pinyin comes one syllable per character, but people type "weixin".
        assertEquals(listOf("wei xin", "weixin"), latinSpellingsOf("微信", "wei xin"))
        assertEquals(listOf("Yandeks Karty"), latinSpellingsOf("Яндекс Карты", "Yandeks Karty"))
    }

    // Ranking

    @Test
    fun aSpellingFindsALabelInAnotherScript() {
        val candidates = listOf(candidate("Яндекс", listOf("Yandeks")), candidate("Camera"))

        assertEquals(listOf("Яндекс"), find(candidates, "yand"))
        assertEquals(listOf("微信"), find(listOf(candidate("微信", listOf("wei xin", "weixin"))), "weixin"))
    }

    @Test
    fun aLatinLabelStillMatchesOnlyByItself() {
        val candidates = listOf(candidate("Telegram"), candidate("Camera"))

        assertEquals(listOf("Telegram"), find(candidates, "tele"))
    }

    @Test
    fun theOriginalLabelRanksFirstWhenBothMatch() {
        val candidates = listOf(candidate("Телеграм", listOf("Telegram")), candidate("Telegram X"))

        assertEquals(listOf("Telegram X", "Телеграм"), find(candidates, "telegram"))
    }

    @Test
    fun aSpellingMatchIsNotHighlighted() {
        val match = search(listOf(candidate("Яндекс", listOf("Yandeks"))), "yand", UsageHistory(), nowMs = 0L).single()

        assertEquals(emptyList<IntRange>(), match.labelHighlights)
    }

    @Test
    fun aSpellingThatStartsWithTheQueryHoldsASettingDown() {
        // The app's name is "Kamera" to its user; a settings page named that way still gives way.
        val candidates = listOf(candidate("Kamera settings", yieldsToNames = true), candidate("Камера", listOf("Kamera")))

        assertEquals(listOf("Камера", "Kamera settings"), find(candidates, "kam"))
    }
}
