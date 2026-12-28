package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.settingsearch.SettingsLink
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val SOURCES = "src/main/kotlin/com/vijayabaskar/nlauncher/ui"

/** Every settings row explains itself: the row functions take a [RowAbout], and these keep a page from going around them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RowAboutTest {
    private val pages = listOf("settings", "tags")
        .flatMap { folder -> File(SOURCES, folder).walkTopDown().filter { file -> file.extension == "kt" } }

    private fun textOf(about: RowAbout): String = RuntimeEnvironment.getApplication().getString(about.text)

    @Test
    fun everyExplanationIsOneOrTwoSentences() {
        RowAbout.entries.forEach { about ->
            val text = textOf(about)
            assertTrue("$about has no explanation", text.isNotBlank())
            assertTrue("$about does not end its sentence: $text", text.endsWith("."))
            val sentences = text.split(Regex("""[.?!](\s|$)""")).count(String::isNotBlank)
            assertTrue("$about takes $sentences sentences: $text", sentences in 1..2)
        }
    }

    @Test
    fun noTwoRowsShareAnExplanation() {
        val texts = RowAbout.entries.groupBy(::textOf).filterValues { rows -> rows.size > 1 }
        assertEquals(emptyMap<String, List<RowAbout>>(), texts)
    }

    @Test
    fun everyRowWithASearchPageNamesARealOne() {
        RowAbout.entries.forEach { about ->
            about.slug?.let { slug -> assertNotNull("$about: $slug", SettingsLink.entryFor(slug)) }
        }
    }

    /** The kit's rows know nothing of explanations, so a page draws them through `SettingsRow` and its kin. */
    @Test
    fun noPageDrawsARowWithoutAnExplanation() {
        assertTrue("no pages found from ${File(".").absolutePath}", pages.isNotEmpty())
        val notSettings = setOf(
            // Where the rows with an explanation are made.
            "SettingsComponents.kt",
            // Things to pick inside a sheet or a dialog, which the row that opened it explains.
            "MusicPlayers.kt",
            "WeatherCityDialog.kt",
        )
        val bare = Regex("""\b(V2SettingsRow|V2DotSliderRow)\(""")
        val violations = pages.filterNot { file -> file.name in notSettings }.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line -> "${file.path}:${index + 1}".takeIf { bare.containsMatchIn(line) } }
        }
        assertTrue("Use SettingsRow, or SliderRow, with a RowAbout:\n" + violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun everyExplanationBelongsToARow() {
        val code = pages.joinToString("\n", transform = File::readText)
        val unused = RowAbout.entries.filterNot { about -> Regex("""(RowAbout\.|-> )$about\b""").containsMatchIn(code) }
        assertEquals(emptyList<RowAbout>(), unused)
    }
}
