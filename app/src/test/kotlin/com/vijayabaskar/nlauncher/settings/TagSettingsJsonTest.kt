package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class TagSettingsJsonTest {
    @Test
    fun tagListAndSavedResultsRoundTrip() {
        val settings = LauncherSettings(
            home = HomeSettings(tiles = emptyList()),
            tagList = listOf(TagEntry("Work"), TagEntry("People", pinned = false)),
            favoriteResults = listOf("1:contact:k1"),
            savedResults = mapOf(
                "1:contact:k1" to SavedResult(title = "Ada Lovelace", subtitle = "+44 20 0000 0000", uri = "content://contacts/k1"),
            ),
        )

        assertEquals(settings, SettingsJson.decode(SettingsJson.encode(settings)))
    }

    @Test
    fun badEntriesCostOnlyThemselves() {
        val settings = SettingsJson.decode(
            """
            {"theme":{"backgroundOpacity":"lots"},
             "tagList":[{"name":"Work"},{"pinned":true},{"name":"Chat","pinned":"yes"}],
             "favoriteResults":["1:contact:k1","1:file:f"],
             "savedResults":{"1:contact:k1":{"title":"Ada"},"1:file:f":{"subtitle":"no title"}}}
            """.trimIndent(),
        )

        assertEquals(listOf(TagEntry("Work")), settings.tagList)
        assertEquals(mapOf("1:contact:k1" to SavedResult(title = "Ada")), settings.savedResults)
    }

    @Test
    fun tagNamesAreTrimmedAndKeptOnceWhateverTheirCase() {
        val settings = LauncherSettings(tagList = listOf(TagEntry(" Work "), TagEntry("work", pinned = false), TagEntry(" "))).sanitized()

        assertEquals(listOf(TagEntry("Work")), settings.tagList)
    }

    @Test
    fun savedResultsNothingMarksAreDropped() {
        val saved = SavedResult(title = "x")
        val settings = LauncherSettings(
            favoriteResults = listOf("1:file:a"),
            resultTags = mapOf("1:contact:b" to listOf("work")),
            hiddenResults = setOf("1:event:c@1"),
            savedResults = mapOf("1:file:a" to saved, "1:contact:b" to saved, "1:event:c@1" to saved, "1:file:gone" to saved),
        ).sanitized()

        assertEquals(setOf("1:file:a", "1:contact:b", "1:event:c@1"), settings.savedResults.keys)
    }
}
