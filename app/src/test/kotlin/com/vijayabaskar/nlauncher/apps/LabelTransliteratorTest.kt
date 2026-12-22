package com.vijayabaskar.nlauncher.apps

import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.search
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ICU's real output under Robolectric, and what spelling labels costs when candidates are built. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LabelTransliteratorTest {
    @Test
    fun eachScriptIsSpelledAsPeopleTypeIt() {
        val expected = mapOf(
            "Яндекс" to listOf("Yandeks"),
            "Сообщения" to listOf("Soobshcheniya"),
            "Жизнь" to listOf("Zhizn"),
            "微信" to listOf("wei xin", "weixin"),
            "カメラ" to listOf("kamera"),
            "카카오톡" to listOf("kakaotog"),
            "Ελλάδα" to listOf("Ellada"),
            "Φωτογραφίες" to listOf("Fotografies"),
            "واتساب" to listOf("watsab"),
            "தமிழ்" to listOf("tamil"),
        )
        for ((label, spellings) in expected) assertEquals(label, spellings, LabelTransliterator.latinSpellings(label))
        assertEquals(emptyList<String>(), LabelTransliterator.latinSpellings("Google Maps"))
    }

    @Test
    fun typingLatinFindsTheApp() {
        val candidates = listOf("Яндекс Карты", "微信", "Камера", "Camera").map { label ->
            SearchCandidate(item = label, id = label, label = label, latinSpellings = LabelTransliterator.latinSpellings(label))
        }

        assertEquals(listOf("Яндекс Карты"), find(candidates, "yandeks kar"))
        assertEquals(listOf("微信"), find(candidates, "weix"))
        assertEquals("Камера", find(candidates, "kamera").first())
        assertEquals("Camera", find(candidates, "camera").first())
    }

    /**
     * Prints what spelling costs on the JVM, step by step: the first label of each script, which
     * builds the transliterator and loads that script's rules; ~300 Latin labels, which only take a
     * script check; ~300 new labels in scripts already loaded; the same again from the cache; and
     * building ~300 candidates with and without spellings, then searching them once, which folds
     * every name. Run it alone (`--tests '*LabelTransliteratorTest.reports*' --rerun`) for cold numbers.
     */
    @Test
    fun reportsTheCostOfSpellingThreeHundredLabels() {
        val firstPerScriptMs = timeMs { otherScriptLabels.forEach(LabelTransliterator::latinSpellings) }
        val latin = (1..LABELS).map { index -> "Latin App $index" }
        val others = (1..LABELS).map { index -> "${otherScriptLabels[index % otherScriptLabels.size]} $index" }

        val latinMs = timeMs { LabelTransliterator.latinSpellingsByLabel(latin) }
        val othersMs = timeMs { LabelTransliterator.latinSpellingsByLabel(others) }
        val cachedMs = timeMs { LabelTransliterator.latinSpellingsByLabel(others) }

        val (plain, buildPlainMs) = timed { others.map { label -> SearchCandidate(item = label, id = label, label = label) } }
        val spellings = LabelTransliterator.latinSpellingsByLabel(others)
        val (spelled, buildSpelledMs) = timed {
            others.map { label -> SearchCandidate(item = label, id = label, label = label, latinSpellings = spellings[label].orEmpty()) }
        }
        val firstSearchPlainMs = timeMs { search(plain, "ka", UsageHistory(), nowMs = 0L) }
        val firstSearchSpelledMs = timeMs { search(spelled, "ka", UsageHistory(), nowMs = 0L) }

        println(
            "LabelTransliterator JVM cost: first label of ${otherScriptLabels.size} scripts=${firstPerScriptMs.ms()}, " +
                "$LABELS latin=${latinMs.ms()}, $LABELS new in loaded scripts=${othersMs.ms()}, cached=${cachedMs.ms()}, " +
                "build $LABELS candidates plain=${buildPlainMs.ms()} spelled=${buildSpelledMs.ms()}, " +
                "first search plain=${firstSearchPlainMs.ms()} spelled=${firstSearchSpelledMs.ms()}",
        )
        assertTrue(spelled.all { candidate -> candidate.latinSpellings.isNotEmpty() })
    }

    private fun find(candidates: List<SearchCandidate<String>>, query: String): List<String> =
        search(candidates, query, UsageHistory(), nowMs = 0L).map { match -> match.item }

    private fun Double.ms(): String = "%.1fms".format(this)

    private inline fun timeMs(block: () -> Unit): Double = timed(block).second

    private inline fun <T> timed(block: () -> T): Pair<T, Double> {
        val start = System.nanoTime()
        val value = block()
        return value to (System.nanoTime() - start) / NANOS_PER_MS
    }

    private companion object {
        const val LABELS = 300
        const val NANOS_PER_MS = 1_000_000.0
        val otherScriptLabels = listOf("Яндекс", "Сообщения", "微信", "支付宝", "カメラ", "카카오톡", "Ελλάδα", "واتساب", "यूट्यूब", "ไลน์")
    }
}
